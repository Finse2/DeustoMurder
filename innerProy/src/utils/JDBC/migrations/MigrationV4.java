package utils.JDBC.migrations;

import utils.JDBC.DBManager;
import utils.JDBC.DatabaseMigrationManager;

import java.sql.SQLException;

/**
 * Represents the migration v4.
 * Implements <code>DatabaseMigrationManager.Migration</code>.
 */
public final class MigrationV4
        implements DatabaseMigrationManager.Migration {

    /**
     * Returns the result of the version operation.
     *
     * @return the resulting <code>int</code> value
     */
    @Override
    public int version() {
        return 4;
    }

    /**
     * Returns the result of the description operation.
     *
     * @return the resulting <code>String</code> value
     */
    @Override
    public String description() {
        return "Add persistent legacy statistics import marker";
    }

    /**
     * Applies the value or state handled by this method.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    @Override
    public void apply(DBManager db) throws SQLException {

        if (!DatabaseMigrationManager.columnExists(
                db,
                "player_statistics",
                "legacy_imported"
        )) {

            db.execute("""
                    ALTER TABLE player_statistics

                    ADD COLUMN legacy_imported INTEGER

                    NOT NULL DEFAULT 0

                    CHECK (legacy_imported IN (0, 1))
                    """);
        }
    }

    /**
     * Performs the verify operation.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    @Override
    public void verify(DBManager db) throws SQLException {

        if (!DatabaseMigrationManager.columnExists(
                db,
                "player_statistics",
                "legacy_imported"
        )) {

            throw new SQLException(
                    "Missing legacy_imported column."
            );
        }
    }
}