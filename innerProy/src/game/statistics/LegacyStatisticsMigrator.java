package game.statistics;

import achievements.AchievementManager;

import utils.JDBC.DatabaseService;
import utils.JDBC.DAO.StatisticsDAO;

import java.io.IOException;
import java.io.InputStream;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.Objects;
import java.util.Properties;
import java.util.UUID;

import java.util.logging.Logger;

/**
 * Represents the legacy statistics migrator.
 */
public final class LegacyStatisticsMigrator {

    /** Logger stored as <code>Logger</code>. */
    private static final Logger LOGGER =
            Logger.getLogger(
                    LegacyStatisticsMigrator.class.getName()
            );

    /** Default path stored as <code>Path</code>. */
    private static final Path DEFAULT_PATH = Path.of(

            System.getProperty("user.home"),

            ".deustoCluedo",

            "statistics.properties"
    );

    /**
     * Enumerates the supported migration result.
     */
    public enum MigrationResult {

        /** Enumeration value for imported. */
        IMPORTED,

        /** Enumeration value for already imported. */
        ALREADY_IMPORTED,

        /** Enumeration value for no legacy file. */
        NO_LEGACY_FILE
    }

    /** Statistics DAO stored as <code>StatisticsDAO</code>. */
    private final StatisticsDAO statisticsDAO;

    /** Achievement manager stored as <code>AchievementManager</code>. */
    private final AchievementManager achievementManager;

    /** Legacy file stored as <code>Path</code>. */
    private final Path legacyFile;

    // CONSTRUCTORS

    /**
     * Creates a new <code>LegacyStatisticsMigrator</code>.
     */
    public LegacyStatisticsMigrator() {

        this(
                DatabaseService.getInstance(),
                DEFAULT_PATH
        );
    }

    /**
     * Creates a new <code>LegacyStatisticsMigrator</code>.
     *
     * @param database database (<code>DatabaseService</code>)
     */
    public LegacyStatisticsMigrator(
            DatabaseService database
    ) {

        this(database, DEFAULT_PATH);
    }

    /**
     * Creates a new <code>LegacyStatisticsMigrator</code>.
     *
     * @param database database (<code>DatabaseService</code>)
     * @param legacyFile legacy file (<code>Path</code>)
     */
    public LegacyStatisticsMigrator(

            DatabaseService database,

            Path legacyFile

    ) {

        Objects.requireNonNull(database);

        this.legacyFile =
                Objects.requireNonNull(legacyFile);

        this.statisticsDAO =
                new StatisticsDAO(database);

        this.achievementManager =
                new AchievementManager(database);
    }

    // MIGRATE EXISTING STATISTICS

    /**
     * Returns the result of the migrate operation.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>MigrationResult</code> value
     * @throws Exception if the operation reports this exception
     */
    public MigrationResult migrate(
            UUID playerId
    ) throws Exception {

        Objects.requireNonNull(playerId);

        if (statisticsDAO.hasImportedLegacyStatistics(
                playerId
        )) {

            achievementManager.initializeAchievements();

            achievementManager.synchronizeStatistics(
                    playerId
            );

            return MigrationResult.ALREADY_IMPORTED;
        }

        if (Files.notExists(legacyFile)) {

            LOGGER.info(
                    "No legacy statistics file found."
            );

            return MigrationResult.NO_LEGACY_FILE;
        }

        if (!Files.isRegularFile(legacyFile)) {

            throw new IOException(
                    "Legacy statistics path is not a file."
            );
        }

        LegacyStatisticsSnapshot legacy =
                readLegacyStatistics();

        boolean imported =
                statisticsDAO.importLegacyStatistics(

                        playerId,

                        legacy
                );

        // Achievement synchronization is repeatable.
        // If it fails, the statistics will not be
        // imported again.

        achievementManager.initializeAchievements();

        achievementManager.synchronizeStatistics(
                playerId
        );

        if (imported) {

            LOGGER.info(
                    "Legacy statistics imported successfully."
            );

            return MigrationResult.IMPORTED;
        }

        return MigrationResult.ALREADY_IMPORTED;
    }

    // READ LEGACY FILE

    /**
     * Reads the legacy statistics.
     *
     * @return the resulting <code>LegacyStatisticsSnapshot</code> value
     * @throws IOException if an input or output operation fails
     */
    public LegacyStatisticsSnapshot readLegacyStatistics()
            throws IOException {

        Properties properties = new Properties();

        try (InputStream input =
                     Files.newInputStream(legacyFile)) {

            properties.load(input);
        }

        try {

            return new LegacyStatisticsSnapshot(

                    properties.getProperty(
                            "playerName",
                            "Player"
                    ),

                    readLong(
                            properties,
                            "gamesPlayed"
                    ),

                    readLong(
                            properties,
                            "wins"
                    ),

                    readLong(
                            properties,
                            "losses"
                    ),

                    readLong(
                            properties,
                            "accusationsMade"
                    ),

                    readLong(
                            properties,
                            "correctAccusations"
                    ),

                    readLong(
                            properties,
                            "incorrectAccusations"
                    ),

                    readLong(
                            properties,
                            "totalGameDurationMillis"
                    )
            );

        } catch (IllegalArgumentException e) {

            throw new IOException(

                    "Invalid legacy statistics file: "

                            + legacyFile,

                    e
            );
        }
    }

    /**
     * Reads the long.
     *
     * @param properties properties (<code>Properties</code>)
     * @param key key (<code>String</code>)
     * @return the resulting <code>long</code> value
     */
    private static long readLong(

            Properties properties,

            String key

    ) {

        String value = properties.getProperty(key);

        if (value == null) {

            throw new IllegalArgumentException(
                    "Missing legacy statistic: " + key
            );
        }

        return Long.parseLong(value.trim());
    }

    /**
     * Returns the legacy file.
     * Reads <code>legacyFile</code>.
     *
     * @return the legacy file
     */
    public Path getLegacyFile() {

        return legacyFile;
    }
}