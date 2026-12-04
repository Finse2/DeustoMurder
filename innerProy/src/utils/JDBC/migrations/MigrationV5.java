
package utils.JDBC.migrations;

import utils.JDBC.DBManager;
import utils.JDBC.DatabaseMigrationManager;

import java.sql.SQLException;

public final class MigrationV5
        implements DatabaseMigrationManager.Migration {

    @Override
    public int version() {

        return 5;
    }

    @Override
    public String description() {

        return "Add persistent player lore discoveries";
    }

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
