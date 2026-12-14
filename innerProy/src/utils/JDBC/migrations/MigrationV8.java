package utils.JDBC.migrations;

import utils.JDBC.DBManager;
import utils.JDBC.DatabaseMigrationManager;

import java.sql.SQLException;

/**
 * Represents the migration v8.
 * Implements <code>DatabaseMigrationManager.Migration</code>.
 */
public final class MigrationV8
        implements DatabaseMigrationManager.Migration {

    /**
     * Returns the result of the version operation.
     *
     * @return the resulting <code>int</code> value
     */
    @Override
    public int version() {

        return 8;
    }

    /**
     * Returns the result of the description operation.
     *
     * @return the resulting <code>String</code> value
     */
    @Override
    public String description() {

        return "Persist authoritative network match statistics";
    }

    /**
     * Applies the value or state handled by this method.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    @Override
    public void apply(DBManager db)
            throws SQLException {

        createNetworkMatchStatisticsTable(db);

        createStatisticsTrigger(db);
    }

    // NETWORK MATCH RECEIPTS

    /**
     * Creates the network match statistics table.
     * Delegates to <code>db.execute</code>.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    private void createNetworkMatchStatisticsTable(
            DBManager db
    ) throws SQLException {

        db.execute("""
                CREATE TABLE IF NOT EXISTS network_match_statistics (

                    match_id TEXT NOT NULL,

                    player_id TEXT NOT NULL,

                    won INTEGER NOT NULL
                        CHECK(won IN (0, 1)),

                    finished_at INTEGER NOT NULL
                        CHECK(finished_at >= 0),

                    duration_millis INTEGER NOT NULL
                        CHECK(duration_millis >= 0),

                    correct_accusations INTEGER NOT NULL
                        CHECK(correct_accusations >= 0),

                    incorrect_accusations INTEGER NOT NULL
                        CHECK(incorrect_accusations >= 0),

                    points INTEGER NOT NULL
                        CHECK(points >= 0),

                    PRIMARY KEY(match_id, player_id),

                    FOREIGN KEY(player_id)
                        REFERENCES players(player_id)
                        ON DELETE CASCADE
                )
                """);
    }

    // AUTOMATIC STATISTICS UPDATE

    /**
     * Creates the statistics trigger.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    private void createStatisticsTrigger(
            DBManager db
    ) throws SQLException {

        try (var statement =
                     db.getConnection().prepareStatement("""

                CREATE TRIGGER IF NOT EXISTS
                    trg_network_match_statistics

                AFTER INSERT ON network_match_statistics

                BEGIN

                    INSERT INTO player_statistics (

                        player_id,

                        games_played,

                        wins,

                        losses,

                        accusations_made,

                        correct_accusations,

                        incorrect_accusations,

                        current_win_streak,

                        best_win_streak,

                        total_game_duration_millis,

                        total_points

                    ) VALUES (

                        NEW.player_id,

                        1,

                        NEW.won,

                        1 - NEW.won,

                        NEW.correct_accusations
                            + NEW.incorrect_accusations,

                        NEW.correct_accusations,

                        NEW.incorrect_accusations,

                        NEW.won,

                        NEW.won,

                        NEW.duration_millis,

                        NEW.points
                    )

                    ON CONFLICT(player_id) DO UPDATE SET

                        games_played =
                            player_statistics.games_played + 1,

                        wins =
                            player_statistics.wins
                            + excluded.wins,

                        losses =
                            player_statistics.losses
                            + excluded.losses,

                        accusations_made =
                            player_statistics.accusations_made
                            + excluded.accusations_made,

                        correct_accusations =
                            player_statistics.correct_accusations
                            + excluded.correct_accusations,

                        incorrect_accusations =
                            player_statistics.incorrect_accusations
                            + excluded.incorrect_accusations,

                        current_win_streak = CASE

                            WHEN excluded.wins = 1

                            THEN player_statistics.current_win_streak + 1

                            ELSE 0

                        END,

                        best_win_streak = MAX(

                            player_statistics.best_win_streak,

                            CASE

                                WHEN excluded.wins = 1

                                THEN player_statistics.current_win_streak + 1

                                ELSE 0

                            END
                        ),

                        total_game_duration_millis =
                            player_statistics.total_game_duration_millis
                            + excluded.total_game_duration_millis,

                        total_points =
                            player_statistics.total_points
                            + excluded.total_points;

                END;
                """)) {

            statement.executeUpdate();
        }
    }

    // VERIFICATION

    /**
     * Performs the verify operation.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    @Override
    public void verify(DBManager db)
            throws SQLException {

        if (!db.tableExists("network_match_statistics")) {

            throw new SQLException(
                    "Missing network statistics table."
            );
        }

        try (var rs = db.executeQuery("""
                SELECT name
                FROM sqlite_master
                WHERE type = 'trigger'
                  AND name = 'trg_network_match_statistics'
                  AND tbl_name = 'network_match_statistics'
                """)) {

            if (!rs.next()) {

                throw new SQLException(
                        "Missing network statistics trigger. Restore a complete backup before replaying results."
                );
            }
        }
    }
}