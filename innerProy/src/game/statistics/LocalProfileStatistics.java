
package game.statistics;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Represents the local profile statistics.
 */
public final class LocalProfileStatistics {

    /** Local profile ID stored as <code>int</code>. */
    private static final int LOCAL_PROFILE_ID = 0;

    /** Default path stored as <code>Path</code>. */
    private static final Path DEFAULT_PATH = Path.of(
            System.getProperty("user.home"),
            ".deustoCluedo",
            "statistics.properties"
    );

    /** Instance stored as <code>LocalProfileStatistics</code>. */
    private static final LocalProfileStatistics INSTANCE =
            new LocalProfileStatistics(DEFAULT_PATH);

    /** Manager stored as <code>StatisticsManager</code>. */
    private final StatisticsManager manager = new StatisticsManager();
    /** File stored as <code>Path</code>. */
    private final Path file;

    /** Listeners stored as <code>List&lt;Runnable&gt;</code>. */
    private final List<Runnable> listeners =
            new CopyOnWriteArrayList<>();

    /**
     * Returns the instance.
     * Reads <code>INSTANCE</code>.
     *
     * @return the instance
     */
    public static LocalProfileStatistics getInstance() {
        return INSTANCE;
    }

    /**
     * Creates a new <code>LocalProfileStatistics</code>.
     *
     * @param file file (<code>Path</code>)
     */
    public LocalProfileStatistics(Path file) {
        this.file = Objects.requireNonNull(file);
        load();
    }

    /**
     * Returns the result of the snapshot operation.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>PlayerStatistics</code> value
     */
    public synchronized PlayerStatistics snapshot() {

        PlayerStatistics stats =
                manager.getOrCreate(LOCAL_PROFILE_ID, null);

        return PlayerStatistics.fromPersisted(
                stats.getPlayerId(),
                stats.getPlayerName(),
                stats.getGamesPlayed(),
                stats.getWins(),
                stats.getLosses(),
                stats.getAccusationsMade(),
                stats.getCorrectAccusations(),
                stats.getIncorrectAccusations(),
                stats.getTotalGameDurationMillis()
        );
    }

    /**
     * Records the finished match.
     *
     * @param playerName player name (<code>String</code>)
     * @param won won (<code>boolean</code>)
     * @param durationMillis duration millis (<code>long</code>)
     */
    public void recordFinishedMatch(
            String playerName,
            boolean won,
            long durationMillis
    ) {
        synchronized (this) {

            String name = playerName == null ||
                    playerName.isBlank()
                    ? "Local Player"
                    : playerName.trim();

            manager.recordGameFinished(
                    LOCAL_PROFILE_ID,
                    name,
                    won,
                    durationMillis
            );

            // Winning a Cluedo game means a correct accusation.
            if (won) {
                manager.recordAccusation(
                        LOCAL_PROFILE_ID,
                        name,
                        true
                );
            }

            save();
        }

        for (Runnable listener : listeners) {
            listener.run();
        }
    }

    /**
     * Adds the change listener.
     * Delegates to <code>listeners.add</code>.
     *
     * @param listener listener to use for notifications
     */
    public void addChangeListener(Runnable listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    /**
     * Removes the change listener.
     * Delegates to <code>listeners.remove</code>.
     *
     * @param listener listener to use for notifications
     */
    public void removeChangeListener(Runnable listener) {
        listeners.remove(listener);
    }

    /**
     * Loads the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     */
    private synchronized void load() {

        if (!Files.isRegularFile(file)) {
            return;
        }

        Properties properties = new Properties();

        try (InputStream input = Files.newInputStream(file)) {

            properties.load(input);

            PlayerStatistics stats = PlayerStatistics.fromPersisted(
                    LOCAL_PROFILE_ID,
                    properties.getProperty("playerName", "Local Player"),
                    Integer.parseInt(properties.getProperty("gamesPlayed", "0")),
                    Integer.parseInt(properties.getProperty("wins", "0")),
                    Integer.parseInt(properties.getProperty("losses", "0")),
                    Integer.parseInt(properties.getProperty("accusationsMade", "0")),
                    Integer.parseInt(properties.getProperty("correctAccusations", "0")),
                    Integer.parseInt(properties.getProperty("incorrectAccusations", "0")),
                    Long.parseLong(properties.getProperty("totalGameDurationMillis", "0"))
            );

            manager.restoreStatistics(stats);

        } catch (IOException | IllegalArgumentException exception) {
            System.err.println(
                    "Cannot load profile statistics: " +
                            exception.getMessage()
            );
        }
    }

    /**
     * Saves the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     */
    private synchronized void save() {

        PlayerStatistics stats =
                manager.getOrCreate(LOCAL_PROFILE_ID, null);

        Properties properties = new Properties();

        properties.setProperty("playerName", stats.getPlayerName());
        properties.setProperty("gamesPlayed",
                Integer.toString(stats.getGamesPlayed()));
        properties.setProperty("wins",
                Integer.toString(stats.getWins()));
        properties.setProperty("losses",
                Integer.toString(stats.getLosses()));
        properties.setProperty("accusationsMade",
                Integer.toString(stats.getAccusationsMade()));
        properties.setProperty("correctAccusations",
                Integer.toString(stats.getCorrectAccusations()));
        properties.setProperty("incorrectAccusations",
                Integer.toString(stats.getIncorrectAccusations()));
        properties.setProperty("totalGameDurationMillis",
                Long.toString(stats.getTotalGameDurationMillis()));

        Path temp = null;

        try {
            Path parent = file.toAbsolutePath().getParent();
            Files.createDirectories(parent);

            temp = Files.createTempFile(
                    parent,
                    "deusto-stats-",
                    ".tmp"
            );

            try (OutputStream output = Files.newOutputStream(temp)) {
                properties.store(
                        output,
                        "Deusto Cluedo player statistics"
                );
            }

            try {
                Files.move(
                        temp,
                        file,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING
                );
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(
                        temp,
                        file,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

        } catch (IOException exception) {
            System.err.println(
                    "Cannot save profile statistics: " +
                            exception.getMessage()
            );
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                }
            }
        }
    }
}
