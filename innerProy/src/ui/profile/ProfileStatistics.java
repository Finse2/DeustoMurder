package ui.profile;

import app.ApplicationContext;
import game.statistics.StatisticsSnapshot;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.Objects;
import java.util.UUID;

/** Real online profile plus a separate, idempotent local case ledger. */
public final class ProfileStatistics {
    /**
     * Enumerates the supported outcome.
     */
    public enum Outcome { /** Enumeration value for win. */ WIN, /** Enumeration value for loss. */ LOSS, /** Enumeration value for draw. */ DRAW }
    /**
     * Represents the data record for counts.
     * @param played played (<code>int</code>)
     * @param wins wins (<code>int</code>)
     * @param losses losses (<code>int</code>)
     */
    public record Counts(int played, int wins, int losses) {}
    /** Home stored as <code>Path</code>. */
    private static final Path HOME = Path.of(System.getProperty("user.home"), ".deustoCluedo");
    /**
     * Creates a new <code>ProfileStatistics</code>.
     */
    private ProfileStatistics() {}

    /**
     * Returns the result of the current key operation.
     *
     * @return the resulting <code>String</code> value
     */
    public static String currentKey() {
        ApplicationContext context = ApplicationContext.getInstance();
        return context.isInitialized() ? context.getLocalPlayerId().toString() : "standalone";
    }

    /**
     * Returns the result of the directory operation.
     *
     * @param key key (<code>String</code>)
     * @return the resulting <code>Path</code> value
     */
    private static Path directory(String key) {
        Objects.requireNonNull(key);
        if (!key.equals("standalone")) key = UUID.fromString(key).toString();
        return HOME.resolve("offline-results-v1").resolve(key);
    }

    /**
     * Records the offline.
     * Delegates to <code>record</code>.
     *
     * @param profile profile (<code>String</code>)
     * @param matchId match ID (<code>UUID</code>)
     * @param outcome outcome (<code>Outcome</code>)
     * @throws IOException if an input or output operation fails
     */
    public static void recordOffline(String profile, UUID matchId, Outcome outcome) throws IOException {
        record(directory(profile), matchId, outcome);
    }

    /**
     * Records the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @param dir dir (<code>Path</code>)
     * @param matchId match ID (<code>UUID</code>)
     * @param outcome outcome (<code>Outcome</code>)
     * @throws IOException if an input or output operation fails
     */
    static synchronized void record(Path dir, UUID matchId, Outcome outcome) throws IOException {
        Objects.requireNonNull(matchId);
        Objects.requireNonNull(outcome);
        Files.createDirectories(dir);
        Path target = dir.resolve(matchId + ".result");
        try (FileChannel channel = FileChannel.open(dir.resolve(".lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             var lock = channel.lock()) {
            if (Files.exists(target)) return; // first completed result wins, including save replay
            Path temp = Files.createTempFile(dir, "result-", ".tmp");
            try {
                Files.writeString(temp, outcome.name());
                try (FileChannel file = FileChannel.open(temp, StandardOpenOption.WRITE)) { file.force(true); }
                try { Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE); }
                catch (AtomicMoveNotSupportedException ex) { Files.move(temp, target); }
            } finally { Files.deleteIfExists(temp); }
        }
    }

    /**
     * Reads the value or state handled by this method.
     *
     * @param dir dir (<code>Path</code>)
     * @return the resulting <code>Counts</code> value
     * @throws IOException if an input or output operation fails
     */
    static Counts read(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) return new Counts(0, 0, 0);
        int played = 0, wins = 0, losses = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*.result")) {
            for (Path file : files) {
                if (!Files.isRegularFile(file)) continue;
                Outcome outcome;
                try { outcome = Outcome.valueOf(Files.readString(file).strip()); }
                catch (IllegalArgumentException ex) { throw new IOException("Invalid local result: " + file.getFileName(), ex); }
                played = Math.incrementExact(played);
                if (outcome == Outcome.WIN) wins = Math.incrementExact(wins);
                if (outcome == Outcome.LOSS) losses = Math.incrementExact(losses);
            }
        }
        return new Counts(played, wins, losses);
    }

    /** Call on a worker; never replace unavailable database counts with invented zeroes. */
    public static ProfileData load(String fallbackName) throws Exception {
        ApplicationContext context = ApplicationContext.getInstance();
        if (!context.isInitialized()) {
            Counts local = read(directory("standalone"));
            return new ProfileData(fallbackName, local.played(), local.wins(), local.losses(), 0);
        }
        UUID id = context.getLocalPlayerId();
        Counts local = read(directory(id.toString()));
        StatisticsSnapshot online = context.getStatisticsService().getStatistics(id);
        String name = context.getProfileService().getDisplayName();
        return new ProfileData(name,
                Math.toIntExact(Math.addExact(online.gamesPlayed(), local.played())),
                Math.toIntExact(Math.addExact(online.wins(), local.wins())),
                Math.toIntExact(Math.addExact(online.losses(), local.losses())),
                Math.toIntExact(online.totalPoints()));
    }

    /**
     * Loads the portrait.
     *
     * @return the resulting <code>BufferedImage</code> value
     */
    public static BufferedImage loadPortrait() {
        for (Path path : new Path[]{HOME.resolve("profile.png"), utils.AppPaths.resolve("innerProy", "ressources", "DefaultProfile.jpg"), utils.AppPaths.resolve("ressources", "DefaultProfile.jpg")}) {
            try {
                if (Files.isRegularFile(path)) {
                    BufferedImage image = ImageIO.read(path.toFile());
                    if (image != null) return image;
                }
            } catch (IOException ignored) { }
        }
        return null;
    }
}
