
package utils.JDBC;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;

import utils.JDBC.migrations.*;

/**
 * Represents the database migration manager.
 */
public final class DatabaseMigrationManager {

    /** Logger stored as <code>Logger</code>. */
    private static final Logger LOGGER =
            Logger.getLogger(
                    DatabaseMigrationManager.class.getName()
            );

    /** Base version stored as <code>int</code>. */
    private static final int BASE_VERSION = 1;

    /** Db stored as <code>DBManager</code>. */
    private final DBManager db;

    /** Migrations stored as <code>List&lt;Migration&gt;</code>. */
    private final List<Migration> migrations;

    // MIGRATION INTERFACE

    /**
     * Defines the contract for migration.
     */
    public interface Migration {

        /**
         * Returns the result of the version operation.
         *
         * @return the resulting <code>int</code> value
         */
        int version();

        /**
         * Returns the result of the description operation.
         *
         * @return the resulting <code>String</code> value
         */
        String description();

        /**
         * Applies the value or state handled by this method.
         *
         * @param db db (<code>DBManager</code>)
         * @throws SQLException if a database operation fails
         */
        void apply(DBManager db) throws SQLException;

        /**
         * Performs the verify operation.
         *
         * @param db db (<code>DBManager</code>)
         * @throws SQLException if a database operation fails
         */
        void verify(DBManager db) throws SQLException;
    }

    // CONSTRUCTORS

    /**
     * Creates a new <code>DatabaseMigrationManager</code>.
     *
     * @param db db (<code>DBManager</code>)
     */
    public DatabaseMigrationManager(DBManager db) {

        this(db, registeredMigrations());
    }

    /**
     * Creates a new <code>DatabaseMigrationManager</code>.
     *
     * @param db db (<code>DBManager</code>)
     * @param migrations migrations (<code>List&lt;Migration&gt;</code>)
     */
    public DatabaseMigrationManager(
            DBManager db,
            List<Migration> migrations
    ) {

        this.db = Objects.requireNonNull(db, "db");

        List<Migration> sorted =
                new ArrayList<>(
                        Objects.requireNonNull(migrations)
                );

        sorted.sort(
                Comparator.comparingInt(Migration::version)
        );

        this.migrations = List.copyOf(sorted);

        validateMigrations();
    }

    // REGISTERED MIGRATIONS

    /**
     * Returns the result of <code>List.of</code>.
     *
     * @return the resulting <code>List&lt;Migration&gt;</code> value
     */
    private static List<Migration> registeredMigrations() {

        return List.of(
                new MigrationV2(),
                new MigrationV3(),
                new MigrationV4(),
                new MigrationV5(),
                new MigrationV6(),
                new MigrationV7(),
                new MigrationV8(),
                new MigrationV9()
        );
    }

    /**
     * Validates the migrations.
     */
    private void validateMigrations() {

        int expectedVersion = BASE_VERSION + 1;

        for (Migration migration : migrations) {

            if (migration.version() != expectedVersion) {

                throw new IllegalArgumentException(
                        "Expected migration version "
                                + expectedVersion
                                + ", found "
                                + migration.version()
                );
            }

            expectedVersion++;
        }
    }

    // VERSION MANAGEMENT

    /**
     * Returns the latest version.
     *
     * @return the latest version
     */
    public int getLatestVersion() {

        if (migrations.isEmpty()) {
            return BASE_VERSION;
        }

        return migrations.getLast().version();
    }

    /**
     * Returns the current version.
     *
     * @return the current version
     * @throws SQLException if a database operation fails
     */
    public int getCurrentVersion()
            throws SQLException {

        if (!db.tableExists("schema_version")) {
            return 0;
        }

        try (ResultSet rs = db.executeQuery("""
                SELECT version
                FROM schema_version
                WHERE id = 1
                """)) {

            return rs.next()
                    ? rs.getInt("version")
                    : 0;
        }
    }

    /**
     * Returns the result of the needs migration operation.
     *
     * @return the result of the check
     * @throws SQLException if a database operation fails
     */
    public boolean needsMigration()
            throws SQLException {

        return getCurrentVersion() < getLatestVersion();
    }

    // MIGRATION EXECUTION

    /**
     * Performs the migrate operation.
     * Execution is synchronized on the method's monitor.
     *
     * @throws SQLException if a database operation fails
     */
    public synchronized void migrate()
            throws SQLException {

        int currentVersion = getCurrentVersion();

        int latestVersion = getLatestVersion();

        if (currentVersion == 0) {

            throw new SQLException(
                    "Database must be initialized "
                            + "before applying migrations."
            );
        }

        if (currentVersion > latestVersion) {

            throw new SQLException(
                    "Database version " + currentVersion
                            + " is newer than supported version "
                            + latestVersion
            );
        }

        // An imported schema can carry the version number without its triggers.
        for (Migration migration : migrations) {
            if (migration.version() <= currentVersion && migration.version() >= 7) {
                migration.verify(db);
            }
        }

        if (currentVersion == latestVersion) {

            LOGGER.info(
                    "Database schema is up to date. Version: "
                            + currentVersion
            );

            return;
        }

        for (Migration migration : migrations) {

            if (migration.version() <= currentVersion) {
                continue;
            }

            applyMigration(
                    migration,
                    currentVersion
            );

            currentVersion = migration.version();
        }

        LOGGER.info(
                "All migrations completed. Schema version: "
                        + currentVersion
        );
    }

    /**
     * Applies the migration.
     *
     * @param migration migration (<code>Migration</code>)
     * @param previousVersion previous version (<code>int</code>)
     * @throws SQLException if a database operation fails
     */
    private void applyMigration(
            Migration migration,
            int previousVersion
    ) throws SQLException {

        LOGGER.info(
                "Applying migration V"
                        + migration.version()
                        + ": "
                        + migration.description()
        );

        boolean transactional = db.isSQLite();

        if (transactional) {
            db.beginTransaction();
        }

        try {

            // Apply the schema changes.

            migration.apply(db);

            // Verify that the schema is correct.

            migration.verify(db);

            // Only update the version after verification.

            updateVersion(
                    previousVersion,
                    migration.version()
            );

            if (transactional) {
                db.commit();
            }

            LOGGER.info(
                    "Migration V"
                            + migration.version()
                            + " completed successfully."
            );

        } catch (SQLException | RuntimeException e) {

            if (transactional) {

                try {
                    db.rollback();

                } catch (SQLException rollbackError) {

                    e.addSuppressed(rollbackError);
                }
            }

            LOGGER.severe(
                    "Migration V"
                            + migration.version()
                            + " failed: "
                            + e.getMessage()
            );

            throw e;
        }
    }

    /**
     * Updates the version.
     *
     * @param previousVersion previous version (<code>int</code>)
     * @param newVersion new version (<code>int</code>)
     * @throws SQLException if a database operation fails
     */
    private void updateVersion(
            int previousVersion,
            int newVersion
    ) throws SQLException {

        db.executeUpdate("""
                UPDATE schema_version
                SET version = ?,
                    updated_at = ?
                WHERE id = 1
                  AND version = ?
                """,

                newVersion,
                System.currentTimeMillis(),
                previousVersion
        );

        if (getCurrentVersion() != newVersion) {

            throw new SQLException(
                    "Failed to update schema version to "
                            + newVersion
            );
        }
    }

    // MIGRATION UTILITIES

    /**
     * Returns the result of the column exists operation.
     *
     * @param db db (<code>DBManager</code>)
     * @param tableName table name (<code>String</code>)
     * @param columnName column name (<code>String</code>)
     * @return the result of the check
     * @throws SQLException if a database operation fails
     */
    public static boolean columnExists(
            DBManager db,
            String tableName,
            String columnName
    ) throws SQLException {

        Objects.requireNonNull(tableName);
        Objects.requireNonNull(columnName);

        if (!tableName.matches(
                "[a-zA-Z_][a-zA-Z0-9_]*"
        )) {

            throw new IllegalArgumentException(
                    "Invalid table name: " + tableName
            );
        }

        try (ResultSet rs = db.executeQuery(
                "PRAGMA table_info(\"" + tableName + "\")"
        )) {

            while (rs.next()) {

                if (columnName.equalsIgnoreCase(
                        rs.getString("name")
                )) {

                    return true;
                }
            }
        }

        return false;
    }
}
