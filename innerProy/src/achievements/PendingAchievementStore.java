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
    /** Magic stored as <code>int</code>. */
    private static final int MAGIC = 0x444D4157; // DMAW
    /** Version stored as <code>int</code>. */
    private static final int VERSION = 2;

    // Legacy files occupy bucket zero in their original deterministic order.
    private record Receipt(long order, PendingAchievementResult result) { }
    /** Max bytes stored as <code>int</code>. */
    private static final int MAX_BYTES = 256 * 1024;
    /** Hash bytes stored as <code>int</code>. */
    private static final int HASH_BYTES = 32;
    /** Directory stored as <code>Path</code>. */
    private final Path directory;
    /** Log stored as <code>Logger</code>. */
    private static final java.util.logging.Logger LOG =
            java.util.logging.Logger.getLogger(PendingAchievementStore.class.getName());

    /**
     * Creates a new <code>PendingAchievementStore</code>.
     * Updates <code>this.directory</code>.
     *
     * @param directory directory (<code>Path</code>)
     */
    public PendingAchievementStore(Path directory) {
        this.directory = Objects.requireNonNull(directory).toAbsolutePath().normalize();
    }

    /**
     * Returns the result of the for database operation.
     *
     * @param config config (<code>DatabaseConfig</code>)
     * @return the resulting <code>PendingAchievementStore</code> value
     */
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

    /**
     * Performs the enqueue operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param pending pending (<code>PendingAchievementResult</code>)
     * @throws IOException if an input or output operation fails
     */
    public synchronized void enqueue(PendingAchievementResult pending) throws IOException {
        Path target = path(pending.playerId(), pending.matchId());
        Files.createDirectories(target.getParent());
        if (Files.exists(target)) {
            if (!read(target).result().equals(pending)) {
                throw new IOException("Conflicting pending result: " + pending.matchId());}
            return;
        }
        // A separate, durable counter lets new matches be journaled even if
        // recovery is blocked by a damaged older receipt. Gaps after a crash are safe.
        Path counter = target.resolveSibling("receipt.order");
        long last = Math.max(readCounter(counter), highestOrder(target.getParent()));
        if (last == Long.MAX_VALUE) throw new IOException("Receipt counter exhausted");
        long order = last + 1;
        byte[] body = encode(pending, order);
        if (body.length + HASH_BYTES > MAX_BYTES) throw new IOException("Pending result too large.");
        writeAtomic(counter, ByteBuffer.allocate(Long.BYTES).putLong(order).array());
        writeAtomic(target, body);
    }

    /**
     * Reads the durable receipt counter. A missing or damaged counter counts as zero
     * instead of blocking every later receipt; the caller combines it with
     * {@link #highestOrder(Path)} so a rebuilt counter never reorders the queue.
     *
     * @param counter counter file (<code>Path</code>)
     * @return the last order written, or 0 when unavailable
     */
    private static long readCounter(Path counter) {
        if (Files.notExists(counter)) return 0;
        try {
            byte[] data = checkedBody(counter);
            long last = data.length == Long.BYTES ? ByteBuffer.wrap(data).getLong() : -1;
            if (last >= 0) return last;
        } catch (IOException damaged) {
            // Fall through: rebuilt from the receipts that remain.
        }
        LOG.warning(() -> "Damaged receipt counter rebuilt from existing receipts: " + counter);
        return 0;
    }

    /**
     * Returns the highest order among the readable receipts of one profile.
     * Unreadable receipts are skipped here; {@link #list(UUID)} still reports them
     * and blocks recovery until they are inspected.
     *
     * @param profile profile directory (<code>Path</code>)
     * @return the highest order found, or 0
     * @throws IOException if the directory cannot be listed
     */
    private static long highestOrder(Path profile) throws IOException {
        long highest = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(profile, "*.pending")) {
            for (Path file : files) {
                try {
                    highest = Math.max(highest, read(file).order());
                } catch (IOException unreadable) {
                    // Its order is unknown; recovery stops at it anyway.
                }
            }
        }
        return highest;
    }

    private static void writeAtomic(Path target, byte[] body) throws IOException {
        Path temp = Files.createTempFile(target.getParent(), ".pending-", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                writeFully(channel, ByteBuffer.wrap(body));
                writeFully(channel, ByteBuffer.wrap(hash(body)));
                channel.force(true);
            }
            // Fail closed on filesystems that cannot perform an atomic rename.
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            forceDirectory(target.getParent());
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * Returns the result of the list operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>List&lt;PendingAchievementResult&gt;</code> value
     * @throws IOException if an input or output operation fails
     */
    public synchronized List<PendingAchievementResult> list(UUID playerId) throws IOException {
        Objects.requireNonNull(playerId);
        Path profile = directory.resolve(playerId.toString());
        if (Files.notExists(profile)) return List.of();
        List<Receipt> results = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(profile, "*.pending")) {
            for (Path file : files) {
                Receipt receipt = read(file);
                PendingAchievementResult pending = receipt.result();
                if (!pending.playerId().equals(playerId)
                        || !file.getFileName().toString().equals(pending.matchId() + ".pending")) {
                    throw new IOException("Pending result filename/identity mismatch: " + file);
                }
                results.add(receipt);
            }
        }
        results.sort(Comparator.comparingLong(Receipt::order)
                .thenComparingLong(r -> r.result().finishedAt())
                .thenComparing(r -> r.result().matchId().toString()));
        return results.stream().map(Receipt::result).toList();
    }

    /**
     * Removes the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @param pending pending (<code>PendingAchievementResult</code>)
     * @throws IOException if an input or output operation fails
     */
    public synchronized void remove(PendingAchievementResult pending) throws IOException {
        Path target = path(pending.playerId(), pending.matchId());
        if (Files.notExists(target)) return;
        if (!read(target).result().equals(pending)) throw new IOException("Pending result changed: " + target);
        Files.delete(target);
        forceDirectory(target.getParent());
    }

    /**
     * Returns the result of the path operation.
     *
     * @param player player (<code>UUID</code>)
     * @param match match (<code>UUID</code>)
     * @return the resulting <code>Path</code> value
     */
    private Path path(UUID player, UUID match) {
        return directory.resolve(player.toString()).resolve(match + ".pending");
    }

    /**
     * Writes the fully.
     *
     * @param channel channel (<code>FileChannel</code>)
     * @param buffer buffer (<code>ByteBuffer</code>)
     * @throws IOException if an input or output operation fails
     */
    private static void writeFully(FileChannel channel, ByteBuffer buffer) throws IOException {
        while (buffer.hasRemaining()) channel.write(buffer);
    }

    /**
     * Performs the force directory operation.
     *
     * @param directory directory (<code>Path</code>)
     */
    private static void forceDirectory(Path directory) {
        // Windows generally cannot open directory handles through FileChannel.
        // File contents are forced and rename is atomic; directory forcing is best effort.
        try (FileChannel channel = FileChannel.open(directory, StandardOpenOption.READ)) {
            channel.force(true);
        } catch (IOException | UnsupportedOperationException ignored) { }
    }

    /**
     * Returns the result of the hash operation.
     *
     * @param bytes bytes (<code>byte[]</code>)
     * @return the resulting <code>byte[]</code> value
     */
    private static byte[] hash(byte[] bytes) {
        try { return MessageDigest.getInstance("SHA-256").digest(bytes); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    /**
     * Reads the value or state handled by this method.
     *
     * @param path path (<code>Path</code>)
     * @return the verified payload without its checksum
     * @throws IOException if an input or output operation fails
     */
    private static byte[] checkedBody(Path path) throws IOException {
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
        return body;
    }

    private static Receipt read(Path path) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(checkedBody(path)))) {
            int magic = in.readInt(), version = in.readInt();
            if (magic != MAGIC || (version != 1 && version != VERSION)) {
                throw new IOException("Unsupported pending result format: " + path);
            }
            long order = version == 1 ? 0 : in.readLong();
            if (version == VERSION && order <= 0) throw new IOException("Invalid receipt order");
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
            return new Receipt(order, new PendingAchievementResult(match, evidence, playerId, sessionId));
        } catch (RuntimeException error) {
            throw new IOException("Invalid pending result: " + path, error);
        }
    }

    /**
     * Returns the result of the encode operation.
     *
     * @param pending pending (<code>PendingAchievementResult</code>)
     * @param order durable local receipt sequence for this profile
     * @return the encoded payload
     * @throws IOException if an input or output operation fails
     */
    private static byte[] encode(PendingAchievementResult pending, long order) throws IOException {
        var match = pending.match();
        bounded(match.players().size(), 2, 4, "players");
        var buffer = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            out.writeInt(MAGIC); out.writeInt(VERSION); out.writeLong(order);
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
    /**
     * Returns the result of the bounded operation.
     *
     * @param n n (<code>int</code>)
     * @param min min (<code>int</code>)
     * @param max max (<code>int</code>)
     * @param field field (<code>String</code>)
     * @return the resulting <code>int</code> value
     * @throws IOException if an input or output operation fails
     */
    private static int bounded(int n, int min, int max, String field) throws IOException {
        if (n < min || n > max) throw new IOException("Invalid " + field + ": " + n);
        return n;
    }
    /**
     * Performs the UUID operation.
     *
     * @param out out (<code>DataOutputStream</code>)
     * @param id ID (<code>UUID</code>)
     * @throws IOException if an input or output operation fails
     */
    private static void uuid(DataOutputStream out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
    }
    /**
     * Returns the result of the UUID operation.
     *
     * @param in in (<code>DataInputStream</code>)
     * @return the resulting <code>UUID</code> value
     * @throws IOException if an input or output operation fails
     */
    private static UUID uuid(DataInputStream in) throws IOException {
        return new UUID(in.readLong(), in.readLong());
    }
    /**
     * Performs the nullable UUID operation.
     *
     * @param out out (<code>DataOutputStream</code>)
     * @param id ID (<code>UUID</code>)
     * @throws IOException if an input or output operation fails
     */
    private static void nullableUuid(DataOutputStream out, UUID id) throws IOException {
        out.writeBoolean(id != null); if (id != null) uuid(out, id);
    }
    /**
     * Returns the result of the nullable UUID operation.
     *
     * @param in in (<code>DataInputStream</code>)
     * @return the resulting <code>UUID</code> value
     * @throws IOException if an input or output operation fails
     */
    private static UUID nullableUuid(DataInputStream in) throws IOException {
        return in.readBoolean() ? uuid(in) : null;
    }
    /**
     * Performs the nullable string operation.
     *
     * @param out out (<code>DataOutputStream</code>)
     * @param s s (<code>String</code>)
     * @throws IOException if an input or output operation fails
     */
    private static void nullableString(DataOutputStream out, String s) throws IOException {
        out.writeBoolean(s != null); if (s != null) out.writeUTF(s);
    }
    /**
     * Returns the result of the nullable string operation.
     *
     * @param in in (<code>DataInputStream</code>)
     * @return the resulting <code>String</code> value
     * @throws IOException if an input or output operation fails
     */
    private static String nullableString(DataInputStream in) throws IOException {
        return in.readBoolean() ? in.readUTF() : null;
    }
}
