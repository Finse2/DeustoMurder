
package utils.JDBC.migrations;

import utils.JDBC.DBManager;
import utils.JDBC.DatabaseMigrationManager;

import java.sql.SQLException;

/**
 * Represents the migration v5.
 * Implements <code>DatabaseMigrationManager.Migration</code>.
 */
public final class MigrationV5
        implements DatabaseMigrationManager.Migration {

    /**
     * Returns the result of the version operation.
     *
     * @return the resulting <code>int</code> value
     */
    @Override
    public int version() {

        return 5;
    }

    /**
     * Returns the result of the description operation.
     *
     * @return the resulting <code>String</code> value
     */
    @Override
    public String description() {

        return "Add persistent player lore discoveries";
    }

    /**
     * Applies the value or state handled by this method.
     * Delegates to <code>db.execute</code>.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    @Override
    public void apply(DBManager db)
            throws SQLException {

        db.execute("""

                CREATE TABLE IF NOT EXISTS player_lore_discoveries (

                    player_id TEXT NOT NULL,

                    discovery_id TEXT NOT NULL,

                    discovered_at INTEGER NOT NULL,

                    PRIMARY KEY (
                        player_id,
                        discovery_id
                    ),

                    FOREIGN KEY (player_id)

                        REFERENCES players(player_id)

                        ON DELETE CASCADE
                )

                """);
    }

    /**
     * Performs the verify operation.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    @Override
    public void verify(DBManager db)
            throws SQLException {

        if (!db.tableExists(
                "player_lore_discoveries"
        )) {

            throw new SQLException(
                    "Missing player_lore_discoveries table."
            );
        }

        String[] requiredColumns = {

                "player_id",

                "discovery_id",

                "discovered_at"
        };

        for (String column : requiredColumns) {

            if (!DatabaseMigrationManager.columnExists(

                    db,

                    "player_lore_discoveries",

                    column
            )) {

                throw new SQLException(
                        "Missing lore column: "
                                + column
                );
            }
        }
    }
}
