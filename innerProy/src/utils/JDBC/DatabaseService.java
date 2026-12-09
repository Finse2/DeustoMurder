
package utils.JDBC;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Represents the database service.
 * Implements <code>AutoCloseable</code>.
 */
public final class DatabaseService
        implements AutoCloseable {

    /** Logger stored as <code>Logger</code>. */
    private static final Logger LOGGER =
            Logger.getLogger(
                    DatabaseService.class.getName()
            );

    /** Config stored as <code>DatabaseConfig</code>. */
    private final DatabaseConfig config;

    /** Initialized stored as <code>boolean</code>. */
    private boolean initialized;

    // DATABASE OPERATIONS

    /**
     * Defines the contract for database operation.
     * @param <T> type parameter used by this declaration
     */
    @FunctionalInterface
    public interface DatabaseOperation<T> {

        /**
         * Executes the value or state handled by this method.
         *
         * @param db db (<code>DBManager</code>)
         * @return the resulting <code>T</code> value
         * @throws SQLException if a database operation fails
         */
        T execute(DBManager db) throws SQLException;
    }

    // SINGLETON

    /**
     * Represents the holder.
     */
    private static class Holder {

        /** Instance stored as <code>DatabaseService</code>. */
        private static final DatabaseService INSTANCE =
                new DatabaseService();
    }

    /**
     * Returns the instance.
     * Reads <code>Holder.INSTANCE</code>.
     *
     * @return the instance
     */
    public static DatabaseService getInstance() {
        return Holder.INSTANCE;
    }

    /**
     * Creates a new <code>DatabaseService</code>.
     * Updates <code>this.config</code>.
     */
    private DatabaseService() {

        this.config = DatabaseConfig.getInstance();
    }

    // INITIALIZATION

    /**
     * Initializes the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @throws Exception if the operation reports this exception
     */
    public synchronized void initialize()
            throws Exception {

        if (initialized) {

            LOGGER.fine(
                    "Database service is already initialized."
            );

            return;
        }

        LOGGER.info("Starting database service...");

        try (DBManager db = createConnection()) {

            DatabaseInitializer initializer =
                    new DatabaseInitializer(db);

            DatabaseMigrationManager migrationManager =
                    new DatabaseMigrationManager(db);

            int currentVersion =
                    migrationManager.getCurrentVersion();

            // Initialize a new database.

            if (currentVersion == 0) {

                initializer.initialize();
            }

            // Upgrade existing databases if necessary.

            migrationManager.migrate();

            // Verify required tables.

            initializer.verifySchema();

            LOGGER.info(
                    "Database schema version: "
                            + migrationManager.getCurrentVersion()
            );
        }

        initialized = true;

        LOGGER.info(
                "Database service initialized successfully."
        );
    }

    // CONNECTION MANAGEMENT

    /**
     * Creates the connection.
     *
     * @return the resulting <code>DBManager</code> value
     * @throws Exception if the operation reports this exception
     */
    private DBManager createConnection()
            throws Exception {

        DBManager db = new DBManager(config);

        try {

            if (!db.isConnected()) {

                throw new SQLException(
                        "Database connection failed."
                );
            }

            // SQLite foreign keys must be enabled
            // separately for each connection.

            if (db.isSQLite()) {

                db.execute("PRAGMA foreign_keys = ON");

                try (ResultSet rs = db.executeQuery(
                        "PRAGMA foreign_keys"
                )) {

                    if (!rs.next() || rs.getInt(1) != 1) {

                        throw new SQLException(
                                "Could not enable foreign keys."
                        );
                    }
                }
            }

            return db;

        } catch (Exception e) {

            try {
                db.close();

            } catch (SQLException closeError) {

                e.addSuppressed(closeError);
            }

            throw e;
        }
    }

    /**
     * Ensures the initialized.
     */
    private void ensureInitialized() {

        if (!initialized) {

            throw new IllegalStateException(
                    "Database service has not been initialized."
            );
        }
    }

    // EXECUTE DATABASE OPERATIONS

    /**
     * Executes the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @param <T> type parameter used by this method
     * @param operation operation (<code>DatabaseOperation&lt;T&gt;</code>)
     * @return the resulting <code>T</code> value
     * @throws Exception if the operation reports this exception
     */
    public synchronized <T> T execute(
            DatabaseOperation<T> operation
    ) throws Exception {

        Objects.requireNonNull(
                operation,
                "operation"
        );

        ensureInitialized();

        try (DBManager db = createConnection()) {

            return operation.execute(db);
        }
    }

    // SQLITE TRANSACTIONS

    /**
     * Executes the transaction.
     * Execution is synchronized on the method's monitor.
     *
     * @param <T> type parameter used by this method
     * @param operation operation (<code>DatabaseOperation&lt;T&gt;</code>)
     * @return the resulting <code>T</code> value
     * @throws Exception if the operation reports this exception
     */
    public synchronized <T> T executeTransaction(
            DatabaseOperation<T> operation
    ) throws Exception {

        Objects.requireNonNull(
                operation,
                "operation"
        );

        ensureInitialized();

        if (!config.isSQLite()) {

            throw new SQLException(
                    "JDBC transactions require SQLite. "
                            + "Use backend-specific atomic "
                            + "operations for rqlite."
            );
        }

        try (DBManager db = createConnection()) {

            db.beginTransaction();

            try {

                T result = operation.execute(db);

                db.commit();

                return result;

            } catch (SQLException | RuntimeException e) {

                try {
                    db.rollback();

                } catch (SQLException rollbackError) {

                    e.addSuppressed(rollbackError);
                }

                throw e;
            }
        }
    }

    // SERVICE STATUS

    /**
     * Reports whether initialized applies.
     * Reads <code>initialized</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether initialized applies
     */
    public synchronized boolean isInitialized() {

        return initialized;
    }

    /**
     * Reports whether healthy applies.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether healthy applies
     */
    public synchronized boolean isHealthy() {

        if (!initialized) {
            return false;
        }

        try (DBManager db = createConnection();
             ResultSet rs = db.executeQuery(
                     "SELECT 1 AS result"
             )) {

            return rs.next()
                    && rs.getInt("result") == 1;

        } catch (Exception e) {

            LOGGER.warning(
                    "Database health check failed: "
                            + e.getMessage()
            );

            return false;
        }
    }

    /**
     * Returns the schema version.
     * Delegates to <code>execute</code>.
     *
     * @return the schema version
     * @throws Exception if the operation reports this exception
     */
    public int getSchemaVersion()
            throws Exception {

        return execute(db -> {

            DatabaseMigrationManager manager =
                    new DatabaseMigrationManager(db);

            return manager.getCurrentVersion();
        });
    }

    /**
     * Returns the config.
     * Reads <code>config</code>.
     *
     * @return the config
     */
    public DatabaseConfig getConfig() {

        return config;
    }

    // SHUTDOWN

    /**
     * Performs the shutdown operation.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void shutdown() {

        LOGGER.info("Shutting down database service...");

        initialized = false;

        if (config.isManagedRqlite()) {

            JDBCDependencyHandler.stopServer();
        }

        LOGGER.info("Database service stopped.");
    }

    /**
     * Closes the resources managed by this object.
     * Delegates to <code>shutdown</code>.
     */
    @Override
    public void close() {

        shutdown();
    }
}
