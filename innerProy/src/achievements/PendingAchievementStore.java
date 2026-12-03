package achievements;

import Networking.match.NetworkAchievementResult;
import Networking.match.NetworkMatchResult;
import Networking.match.NetworkPlayerResult;
import utils.JDBC.DatabaseConfig;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * One file per (profile, match), independent of JDBC. A versioned binary format
 * avoids Java object deserialization. Intended for one application process per database.
 */
public final class PendingAchievementStore {
    private static final int MAGIC = 0x444D4157; // DMAW
    private static final int VERSION = 1;
    private static final int MAX_BYTES = 256 * 1024;
    private static final int HASH_BYTES = 32;
    private final Path directory;

    public PendingAchievementStore(Path directory) {
        this.directory = Objects.requireNonNull(directory).toAbsolutePath().normalize();
    }

    public static PendingAchievementStore forDatabase(DatabaseConfig config) {
        // Separate production, test and remote database queues.
        String identity = config.isManagedRqlite()
                ? "managed:" + config.getRqliteDirectory()
                : config.isSQLite() ? "sqlite:" + config.getSQLiteFile()
                : "remote:" + config.getRemoteUrl();
        String namespace = HexFormat.of().formatHex(hash(identity.getBytes(StandardCharsets.UTF_8)));
        return new PendingAchievementStore(Path.of(System.getProperty("user.home"),
                ".deustomurder", "pending-achievements", namespace));
    }

    public synchronized void enqueue(PendingAchievementResult pending) throws IOException {
        Path target = path(pending.playerId(), pending.matchId());
        Files.createDirectories(target.getParent());
        if (Files.exists(target)) {
            if (!read(target).equals(pending)) {
                throw new IOException("Conflicting pending result: " + pending.matchId());
            }
            return;
        }
        byte[] body = encode(pending);
        if (body.length + HASH_BYTES > MAX_BYTES) throw new IOException("Pending result too large.");
        Path temp = Files.createTempFile(target.getParent(), ".pending-", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                writeFully(channel, ByteBuffer.wrap(body));
                writeFully(channel, ByteBuffer.wrap(hash(body)));
                channel.force(true);
            }
            // Fail closed on filesystems that cannot perform an atomic rename.
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
            forceDirectory(target.getParent());
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public synchronized List<PendingAchievementResult> list(UUID playerId) throws IOException {
        Objects.requireNonNull(playerId);
        Path profile = directory.resolve(playerId.toString());
        if (Files.notExists(profile)) return List.of();
        List<PendingAchievementResult> results = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(profile, "*.pending")) {
            for (Path file : files) {
                PendingAchievementResult pending = read(file);
                if (!pending.playerId().equals(playerId)
                        || !file.getFileName().toString().equals(pending.matchId() + ".pending")) {
                    throw new IOException("Pending result filename/identity mismatch: " + file);
                }
                results.add(pending);
            }
        }
        results.sort(Comparator.comparingLong(PendingAchievementResult::finishedAt)
                .thenComparing(p -> p.matchId().toString()));
        return List.copyOf(results);
    }

    public synchronized void remove(PendingAchievementResult pending) throws IOException {
        Path target = path(pending.playerId(), pending.matchId());
        if (Files.notExists(target)) return;
        if (!read(target).equals(pending)) throw new IOException("Pending result changed: " + target);
        Files.delete(target);
        forceDirectory(target.getParent());
    }

    private Path path(UUID player, UUID match) {
        return directory.resolve(player.toString()).resolve(match + ".pending");
    }

    private static void writeFully(FileChannel channel, ByteBuffer buffer) throws IOException {
        while (buffer.hasRemaining()) channel.write(buffer);
    }

    private static void forceDirectory(Path directory) {
        // Windows generally cannot open directory handles through FileChannel.
        // File contents are forced and rename is atomic; directory forcing is best effort.
        try (FileChannel channel = FileChannel.open(directory, StandardOpenOption.READ)) {
            channel.force(true);
        } catch (IOException | UnsupportedOperationException ignored) { }
    }

    private static byte[] hash(byte[] bytes) {
        try { return MessageDigest.getInstance("SHA-256").digest(bytes); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private static PendingAchievementResult read(Path path) throws IOException {
        byte[] all;
        try (InputStream input = Files.newInputStream(path)) {
            all = input.readNBytes(MAX_BYTES + 1);
        }
        if (all.length <= HASH_BYTES || all.length > MAX_BYTES) {
            throw new IOException("Invalid pending result size: " + path);
        }
        byte[] body = Arrays.copyOf(all, all.length - HASH_BYTES);
        byte[] checksum = Arrays.copyOfRange(all, body.length, all.length);
        if (!MessageDigest.isEqual(hash(body), checksum)) {
            throw new IOException("Pending result checksum mismatch: " + path);
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(body))) {
            if (in.readInt() != MAGIC || in.readInt() != VERSION) {
                throw new IOException("Unsupported pending result format: " + path);
            }
            UUID playerId = uuid(in);
            int sessionId = in.readInt();
            UUID matchId = uuid(in), hostId = uuid(in), winnerId = nullableUuid(in);
            long started = in.readLong(), finished = in.readLong(), duration = in.readLong();
            String murderer = nullableString(in), weapon = nullableString(in), room = nullableString(in);
            int count = bounded(in.readInt(), 2, 4, "players");
            List<NetworkPlayerResult> players = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                players.add(new NetworkPlayerResult(in.readInt(), uuid(in), in.readUTF(),
                        nullableString(in), NetworkPlayerResult.Result.valueOf(in.readUTF()),
                        in.readLong(), in.readLong(), in.readLong(), in.readLong(),
                        in.readLong(), in.readLong(), in.readLong()));
            }
            NetworkMatchResult match = new NetworkMatchResult(matchId, hostId, winnerId,
                    started, finished, duration, murderer, weapon, room, players);
            NetworkAchievementResult evidence = null;
            if (in.readBoolean()) {
                boolean blind = in.readBoolean();
                int entries = bounded(in.readInt(), 0, 44, "achievement entries");
                Map<String, Long> progress = new HashMap<>();
                for (int i = 0; i < entries; i++) {
                    if (progress.put(in.readUTF(), in.readLong()) != null) {
                        throw new IOException("Duplicate achievement code.");
                    }
                }
                Set<UUID> opponents = new HashSet<>();
                for (var player : players) if (!player.profileId().equals(playerId)) {
                    opponents.add(player.profileId());
                }
                evidence = new NetworkAchievementResult(matchId, playerId, winnerId,
                        opponents, blind, progress);
            }
            if (in.read() != -1) throw new IOException("Unexpected trailing pending data.");
            return new PendingAchievementResult(match, evidence, playerId, sessionId);
        } catch (RuntimeException error) {
            throw new IOException("Invalid pending result: " + path, error);
        }
    }

    private static byte[] encode(PendingAchievementResult pending) throws IOException {
        var match = pending.match();
        bounded(match.players().size(), 2, 4, "players");
        var buffer = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            out.writeInt(MAGIC); out.writeInt(VERSION);
            uuid(out, pending.playerId()); out.writeInt(pending.sessionId());
            uuid(out, match.matchId()); uuid(out, match.hostId()); nullableUuid(out, match.winnerId());
            out.writeLong(match.startedAt()); out.writeLong(match.finishedAt()); out.writeLong(match.durationMillis());
            nullableString(out, match.murderer()); nullableString(out, match.weapon()); nullableString(out, match.room());
            out.writeInt(match.players().size());
            for (var p : match.players()) {
                out.writeInt(p.sessionId()); uuid(out, p.profileId()); out.writeUTF(p.displayName());
                nullableString(out, p.characterName()); out.writeUTF(p.result().name());
                out.writeLong(p.turnsPlayed()); out.writeLong(p.diceRolls()); out.writeLong(p.movesMade());
                out.writeLong(p.suggestionsMade()); out.writeLong(p.correctAccusations());
                out.writeLong(p.incorrectAccusations()); out.writeLong(p.pointsEarned());
            }
            var evidence = pending.evidence();
            out.writeBoolean(evidence != null);
            if (evidence != null) {
                out.writeBoolean(evidence.firstTurnBlindVictory());
                out.writeInt(evidence.incrementalProgress().size());
                for (var entry : new TreeMap<>(evidence.incrementalProgress()).entrySet()) {
                    out.writeUTF(entry.getKey()); out.writeLong(entry.getValue());
                }
            }
        }
        return buffer.toByteArray();
    }

    private static int bounded(int n, int min, int max, String field) throws IOException {
        if (n < min || n > max) throw new IOException("Invalid " + field + ": " + n);
        return n;
    }
    private static void uuid(DataOutputStream out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
    }
    private static UUID uuid(DataInputStream in) throws IOException {
        return new UUID(in.readLong(), in.readLong());
    }
    private static void nullableUuid(DataOutputStream out, UUID id) throws IOException {
        out.writeBoolean(id != null); if (id != null) uuid(out, id);
    }
    private static UUID nullableUuid(DataInputStream in) throws IOException {
        return in.readBoolean() ? uuid(in) : null;
    }
    private static void nullableString(DataOutputStream out, String s) throws IOException {
        out.writeBoolean(s != null); if (s != null) out.writeUTF(s);
    }
    private static String nullableString(DataInputStream in) throws IOException {
        return in.readBoolean() ? in.readUTF() : null;
    }
}
