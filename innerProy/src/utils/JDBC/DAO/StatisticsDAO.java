
package utils.JDBC.DAO;

import game.statistics.StatisticsSnapshot;
import utils.JDBC.DBManager;
import utils.JDBC.DatabaseService;
import game.statistics.LegacyStatisticsSnapshot;
import Networking.match.NetworkMatchResult;

import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;


/**
 * Represents the statistics DAO.
 */
public final class StatisticsDAO {

    /** Database stored as <code>DatabaseService</code>. */
    private final DatabaseService database;

    // MATCH OUTCOMES

    /**
     * Enumerates the supported match result.
     */
    public enum MatchResult {

        /** Enumeration value for win. */
        WIN,
        /** Enumeration value for loss. */
        LOSS,
        /** Enumeration value for draw. */
        DRAW
    }

    // LEADERBOARD MODEL

    /**
     * Represents the data record for leaderboard entry.
     * @param position position (<code>int</code>)
     * @param displayName display name (<code>String</code>)
     * @param statistics statistics (<code>StatisticsSnapshot</code>)
     */
    public record LeaderboardEntry(

            int position,
            String displayName,
            StatisticsSnapshot statistics

    ) {}

    // CONSTRUCTORS

    /**
     * Creates a new <code>StatisticsDAO</code>.
     */
    public StatisticsDAO() {

        this(DatabaseService.getInstance());
    }

    /**
     * Creates a new <code>StatisticsDAO</code>.
     * Updates <code>this.database</code>.
     *
     * @param database database (<code>DatabaseService</code>)
     */
    public StatisticsDAO(DatabaseService database) {

        this.database = Objects.requireNonNull(
                database, "database"
        );
    }

    // INITIALIZE STATISTICS

    /**
     * Initializes the statistics.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @throws Exception if the operation reports this exception
     */
    public void initializeStatistics(
            UUID playerId
    ) throws Exception {

        Objects.requireNonNull(playerId);

        database.execute(db -> {

            initializeStatistics(db, playerId);

            return null;
        });
    }

    /**
     * Initializes the statistics.
     *
     * @param db db (<code>DBManager</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @throws SQLException if a database operation fails
     */
    private void initializeStatistics(
            DBManager db,
            UUID playerId
    ) throws SQLException {

        db.executeUpdate("""
                INSERT INTO player_statistics (
                    player_id
                )
                SELECT player_id
                FROM players
                WHERE player_id = ?
                ON CONFLICT(player_id) DO NOTHING
                """,

                playerId.toString()
        );

        if (findStatistics(db, playerId).isEmpty()) {

            throw new SQLException(
                    "Cannot initialize statistics "
                            + "for unknown player: "
                            + playerId
            );
        }
    }

    // GET STATISTICS

    /**
     * Returns the statistics.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the statistics
     * @throws Exception if the operation reports this exception
     */
    public Optional<StatisticsSnapshot> getStatistics(
            UUID playerId
    ) throws Exception {

        Objects.requireNonNull(playerId);

        return database.execute(
                db -> findStatistics(db, playerId)
        );
    }

    /**
     * Finds the statistics.
     *
     * @param db db (<code>DBManager</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>Optional&lt;StatisticsSnapshot&gt;</code> value
     * @throws SQLException if a database operation fails
     */
    private Optional<StatisticsSnapshot> findStatistics(
            DBManager db,
            UUID playerId
    ) throws SQLException {

        try (ResultSet rs = db.executeQuery("""
                SELECT *
                FROM player_statistics
                WHERE player_id = ?
                """,

                playerId.toString()
        )) {

            if (rs.next()) {

                return Optional.of(
                        mapStatistics(rs)
                );
            }

            return Optional.empty();
        }
    }

    // GET OR CREATE

    /**
     * Returns the or create statistics.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the or create statistics
     * @throws Exception if the operation reports this exception
     */
    public StatisticsSnapshot getOrCreateStatistics(
            UUID playerId
    ) throws Exception {

        Objects.requireNonNull(playerId);

        return database.execute(db -> {

            initializeStatistics(db, playerId);

            return findStatistics(db, playerId)
                    .orElseThrow(() ->
                            new SQLException(
                                    "Statistics not found."
                            )
                    );
        });
    }

    // RECORD WIN

    /**
     * Records the win.
     * Delegates to <code>recordMatchResult</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param durationMillis duration millis (<code>long</code>)
     * @param points points (<code>long</code>)
     * @throws Exception if the operation reports this exception
     */
    public void recordWin(
            UUID playerId,
            long durationMillis,
            long points
    ) throws Exception {

        recordMatchResult(

                playerId,
                MatchResult.WIN,
                durationMillis,
                points
        );
    }

    // RECORD LOSS

    /**
     * Records the loss.
     * Delegates to <code>recordMatchResult</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param durationMillis duration millis (<code>long</code>)
     * @param points points (<code>long</code>)
     * @throws Exception if the operation reports this exception
     */
    public void recordLoss(
            UUID playerId,
            long durationMillis,
            long points
    ) throws Exception {

        recordMatchResult(

                playerId,
                MatchResult.LOSS,
                durationMillis,
                points
        );
    }

    // RECORD DRAW

    /**
     * Records the draw.
     * Delegates to <code>recordMatchResult</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param durationMillis duration millis (<code>long</code>)
     * @param points points (<code>long</code>)
     * @throws Exception if the operation reports this exception
     */
    public void recordDraw(
            UUID playerId,
            long durationMillis,
            long points
    ) throws Exception {

        recordMatchResult(

                playerId,
                MatchResult.DRAW,
                durationMillis,
                points
        );
    }

    // RECORD MATCH RESULT

    /**
     * Records the match result.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param result result (<code>MatchResult</code>)
     * @param durationMillis duration millis (<code>long</code>)
     * @param points points (<code>long</code>)
     * @throws Exception if the operation reports this exception
     */
    public void recordMatchResult(
            UUID playerId,
            MatchResult result,
            long durationMillis,
            long points
    ) throws Exception {

        Objects.requireNonNull(playerId);
        Objects.requireNonNull(result);

        validateNonNegative(
                durationMillis, "durationMillis"
        );

        validateNonNegative(
                points, "points"
        );

        int win = result == MatchResult.WIN ? 1 : 0;

        int loss = result == MatchResult.LOSS ? 1 : 0;

        database.execute(db -> {

            int affected = db.executeUpdate("""
                    INSERT INTO player_statistics (

                        player_id,
                        games_played,
                        wins,
                        losses,
                        current_win_streak,
                        best_win_streak,
                        total_game_duration_millis,
                        total_points

                    )

                    SELECT
                        player_id,
                        1,
                        ?,
                        ?,
                        ?,
                        ?,
                        ?,
                        ?

                    FROM players

                    WHERE player_id = ?

                    ON CONFLICT(player_id) DO UPDATE SET

                        games_played =
                            player_statistics.games_played + 1,

                        wins =
                            player_statistics.wins
                            + excluded.wins,

                        losses =
                            player_statistics.losses
                            + excluded.losses,

                        current_win_streak =
                            CASE
                                WHEN excluded.wins = 1
                                THEN player_statistics.current_win_streak + 1
                                ELSE 0
                            END,

                        best_win_streak =
                            MAX(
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
                            + excluded.total_points
                    """,

                    win,
                    loss,
                    win,
                    win,
                    durationMillis,
                    points,
                    playerId.toString()
            );

            if (affected != 1) {

                throw new SQLException(
                        "Could not record match result "
                                + "for player: "
                                + playerId
                );
            }

            return null;
        });
    }

    // RECORD ACCUSATION

    /**
     * Records the accusation.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param correct correct (<code>boolean</code>)
     * @throws Exception if the operation reports this exception
     */
    public void recordAccusation(
            UUID playerId,
            boolean correct
    ) throws Exception {

        Objects.requireNonNull(playerId);

        int correctCount = correct ? 1 : 0;

        int incorrectCount = correct ? 0 : 1;

        database.execute(db -> {

            int affected = db.executeUpdate("""
                    INSERT INTO player_statistics (

                        player_id,
                        accusations_made,
                        correct_accusations,
                        incorrect_accusations
                    )

                    SELECT
                        player_id,
                        1,
                        ?,
                        ?

                    FROM players

                    WHERE player_id = ?

                    ON CONFLICT(player_id) DO UPDATE SET

                        accusations_made =
                            player_statistics.accusations_made + 1,

                        correct_accusations =
                            player_statistics.correct_accusations
                            + excluded.correct_accusations,

                        incorrect_accusations =
                            player_statistics.incorrect_accusations
                            + excluded.incorrect_accusations
                    """,

                    correctCount,
                    incorrectCount,
                    playerId.toString()
            );

            if (affected != 1) {

                throw new SQLException(
                        "Could not record accusation "
                                + "for player: "
                                + playerId
                );
            }

            return null;
        });
    }

    // GET ALL STATISTICS

    /**
     * Returns the all statistics.
     * Delegates to <code>database.execute</code>.
     *
     * @return the all statistics
     * @throws Exception if the operation reports this exception
     */
    public List<StatisticsSnapshot> getAllStatistics()
            throws Exception {

        return database.execute(db -> {

            List<StatisticsSnapshot> statistics =
                    new ArrayList<>();

            try (ResultSet rs = db.executeQuery("""
                    SELECT *
                    FROM player_statistics
                    ORDER BY
                        wins DESC,
                        player_id ASC
                    """)) {

                while (rs.next()) {

                    statistics.add(
                            mapStatistics(rs)
                    );
                }
            }

            return List.copyOf(statistics);
        });
    }

    // LEADERBOARD

    /**
     * Returns the leaderboard.
     *
     * @param limit limit (<code>int</code>)
     * @return the leaderboard
     * @throws Exception if the operation reports this exception
     */
    public List<LeaderboardEntry> getLeaderboard(
            int limit
    ) throws Exception {

        if (limit <= 0) {

            throw new IllegalArgumentException(
                    "Leaderboard limit must be positive."
            );
        }

        return database.execute(db -> {

            List<LeaderboardEntry> entries =
                    new ArrayList<>();

            try (ResultSet rs = db.executeQuery("""
                    SELECT
                        p.display_name,
                        s.*
                    FROM player_statistics s

                    INNER JOIN players p
                        ON p.player_id = s.player_id

                    WHERE s.games_played > 0

                    ORDER BY
                        s.wins DESC,
                        (1.0 * s.wins / s.games_played) DESC,
                        s.total_points DESC,
                        s.player_id ASC

                    LIMIT ?
                    """,

                    limit
            )) {

                int position = 1;

                while (rs.next()) {

                    entries.add(

                            new LeaderboardEntry(

                                    position++,

                                    rs.getString(
                                            "display_name"
                                    ),

                                    mapStatistics(rs)
                            )
                    );
                }
            }

            return List.copyOf(entries);
        });
    }

    // RESULT SET MAPPING

    /**
     * Returns the result of the map statistics operation.
     *
     * @param rs rs (<code>ResultSet</code>)
     * @return the resulting <code>StatisticsSnapshot</code> value
     * @throws SQLException if a database operation fails
     */
    private StatisticsSnapshot mapStatistics(
            ResultSet rs
    ) throws SQLException {

        return new StatisticsSnapshot(

                UUID.fromString(
                        rs.getString("player_id")
                ),

                rs.getLong("games_played"),

                rs.getLong("wins"),

                rs.getLong("losses"),

                rs.getLong("accusations_made"),

                rs.getLong("correct_accusations"),

                rs.getLong("incorrect_accusations"),

                rs.getLong("current_win_streak"),

                rs.getLong("best_win_streak"),

                rs.getLong(
                        "total_game_duration_millis"
                ),

                rs.getLong("total_points")
        );
    }

    // VALIDATION

    /**
     * Validates the non negative.
     *
     * @param value value (<code>long</code>)
     * @param field field (<code>String</code>)
     */
    private static void validateNonNegative(
            long value,
            String field
    ) {

        if (value < 0) {

            throw new IllegalArgumentException(
                    field + " cannot be negative."
            );
        }
    }
    // CHECK LEGACY IMPORT STATUS

    /**
     * Reports whether the imported legacy statistics is present.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return whether the imported legacy statistics is present
     * @throws Exception if the operation reports this exception
     */
    public boolean hasImportedLegacyStatistics(
            UUID playerId
    ) throws Exception {

        Objects.requireNonNull(playerId);

        return database.execute(db -> {

            try (ResultSet rs = db.executeQuery("""
                SELECT legacy_imported

                FROM player_statistics

                WHERE player_id = ?
                """,

                    playerId.toString()
            )) {

                return rs.next()
                        && rs.getInt("legacy_imported") == 1;
            }
        });
    }
    // IMPORT LEGACY STATISTICS EXACTLY ONCE

    /**
     * Returns the result of the import legacy statistics operation.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param legacy legacy (<code>LegacyStatisticsSnapshot</code>)
     * @return the result of the check
     * @throws Exception if the operation reports this exception
     */
    public boolean importLegacyStatistics(

            UUID playerId,

            LegacyStatisticsSnapshot legacy

    ) throws Exception {

        Objects.requireNonNull(playerId);
        Objects.requireNonNull(legacy);

        initializeStatistics(playerId);

        return database.execute(db -> {

            int affected = db.executeUpdate("""
                UPDATE player_statistics

                SET

                    games_played =
                        games_played + ?,

                    wins =
                        wins + ?,

                    losses =
                        losses + ?,

                    accusations_made =
                        accusations_made + ?,

                    correct_accusations =
                        correct_accusations + ?,

                    incorrect_accusations =
                        incorrect_accusations + ?,

                    total_game_duration_millis =
                        total_game_duration_millis + ?,

                    legacy_imported = 1

                WHERE player_id = ?

                  AND legacy_imported = 0
                """,

                    legacy.gamesPlayed(),

                    legacy.wins(),

                    legacy.losses(),

                    legacy.accusationsMade(),

                    legacy.correctAccusations(),

                    legacy.incorrectAccusations(),

                    legacy.totalGameDurationMillis(),

                    playerId.toString()
            );

            return affected == 1;
        });
    }

    /**
     * Records the network match.
     *
     * @param result result (<code>NetworkMatchResult</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @return the result of the check
     * @throws Exception if the operation reports this exception
     */
    public boolean recordNetworkMatch(

            NetworkMatchResult result,

            UUID playerId

    ) throws Exception {

        Objects.requireNonNull(result);
        Objects.requireNonNull(playerId);

        var player = result.getPlayer(playerId)

                .orElseThrow(() ->

                        new IllegalArgumentException(
                                "Local player did not participate."
                        )
                );

        return database.execute(db -> {

            int won = player.hasWon() ? 1 : 0;

            int inserted = db.executeUpdate("""

                INSERT INTO network_match_statistics (

                    match_id,

                    player_id,

                    won,

                    finished_at,

                    duration_millis,

                    correct_accusations,

                    incorrect_accusations,

                    points

                )
                SELECT ?, ?, ?, ?, ?, ?, ?, ?
                WHERE EXISTS (
                    SELECT 1 FROM sqlite_master WHERE type = 'trigger'
                    AND name = 'trg_network_match_statistics'
                    AND tbl_name = 'network_match_statistics'
                )

                ON CONFLICT(match_id, player_id)

                DO NOTHING
                """,

                    result.matchId().toString(),

                    playerId.toString(),

                    won,

                    result.finishedAt(),

                    result.durationMillis(),

                    player.correctAccusations(),

                    player.incorrectAccusations(),

                    player.pointsEarned()
            );

            if (inserted == 1) {

                return true;
            }

            // DUPLICATE OR CONFLICTING RESULT

            try (var rs = db.executeQuery("""

                SELECT *
                FROM network_match_statistics

                WHERE match_id = ?

                  AND player_id = ?

                """,

                    result.matchId().toString(),

                    playerId.toString()
            )) {

                if (!rs.next()

                        || rs.getInt("won") != won

                        || rs.getLong("finished_at")
                        != result.finishedAt()

                        || rs.getLong("duration_millis")
                        != result.durationMillis()

                        || rs.getLong("correct_accusations")
                        != player.correctAccusations()

                        || rs.getLong("incorrect_accusations")
                        != player.incorrectAccusations()

                        || rs.getLong("points")
                        != player.pointsEarned()) {

                    throw new SQLException(

                            "Conflicting network match statistics."
                    );
                }
            }

            return false;
        });
    }

}
