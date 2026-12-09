package utils.JDBC.migrations;

import utils.JDBC.DBManager;
import utils.JDBC.DatabaseMigrationManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Represents the migration v7.
 * Implements <code>DatabaseMigrationManager.Migration</code>.
 */
public final class MigrationV7
        implements DatabaseMigrationManager.Migration {

    // ==============================
    // MIGRATION INFORMATION
    // ==============================

    /**
     * Returns the result of the version operation.
     *
     * @return the resulting <code>int</code> value
     */
    @Override
    public int version() {
        return 7;
    }

    /**
     * Returns the result of the description operation.
     *
     * @return the resulting <code>String</code> value
     */
    @Override
    public String description() {

        return "Add persistent achievement match history "
                + "and duplicate-safe achievement processing";
    }

    // ==============================
    // APPLY MIGRATION
    // ==============================

    /**
     * Applies the value or state handled by this method.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    @Override
    public void apply(DBManager db)
            throws SQLException {

        verifyJsonSupport(db);

        createMatchAwardsTable(db);

        createIndexes(db);

        createValidationTrigger(db);

        createAwardTrigger(db);
    }

    // ==============================
    // MATCH ACHIEVEMENT HISTORY
    // ==============================

    /**
     * Creates the match awards table.
     * Delegates to <code>db.execute</code>.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    private void createMatchAwardsTable(DBManager db)
            throws SQLException {

        db.execute("""
                CREATE TABLE IF NOT EXISTS
                achievement_match_awards (

                    match_id TEXT NOT NULL,

                    player_id TEXT NOT NULL,

                    winner_id TEXT,

                    finished_at INTEGER NOT NULL
                        CHECK (finished_at >= 0),

                    first_turn_blind_victory INTEGER NOT NULL
                        CHECK (
                            first_turn_blind_victory IN (0, 1)
                        ),

                    opponents_json TEXT NOT NULL
                        CHECK (
                            json_valid(opponents_json)
                            AND json_type(opponents_json) = 'array'
                        ),

                    incremental_json TEXT NOT NULL
                        CHECK (
                            json_valid(incremental_json)
                            AND json_type(incremental_json) = 'object'
                        ),

                    absolute_json TEXT NOT NULL
                        CHECK (
                            json_valid(absolute_json)
                            AND json_type(absolute_json) = 'object'
                        ),

                    applied_at INTEGER NOT NULL
                        CHECK (applied_at >= 0),

                    PRIMARY KEY (
                        match_id,
                        player_id
                    ),

                    FOREIGN KEY (player_id)
                        REFERENCES players(player_id)
                        ON DELETE CASCADE,

                    CHECK (
                        first_turn_blind_victory = 0

                        OR (
                            winner_id IS NOT NULL
                            AND winner_id = player_id
                        )
                    )
                )
                """);
    }

    // ==============================
    // INDEXES
    // ==============================

    /**
     * Creates the indexes.
     * Delegates to <code>db.execute</code>.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    private void createIndexes(DBManager db)
            throws SQLException {

        db.execute("""
                CREATE INDEX IF NOT EXISTS
                idx_achievement_match_history

                ON achievement_match_awards (

                    player_id,

                    finished_at,

                    match_id
                )
                """);
    }

    // ==============================
    // VALIDATE ACHIEVEMENT AWARDS
    // ==============================

    /**
     * Creates the validation trigger.
     * Delegates to <code>executeTrigger</code>.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    private void createValidationTrigger(DBManager db)
            throws SQLException {

        executeTrigger(db, """
                CREATE TRIGGER IF NOT EXISTS
                trg_validate_achievement_match_award

                BEFORE INSERT ON achievement_match_awards

                BEGIN

                    SELECT CASE

                        WHEN NOT EXISTS (

                            SELECT 1

                            FROM players

                            WHERE player_id = NEW.player_id
                        )

                        THEN RAISE(
                            ABORT,
                            'Unknown achievement player'
                        )

                    END;


                    SELECT CASE

                        WHEN EXISTS (

                            SELECT key

                            FROM (

                                SELECT key
                                FROM json_each(NEW.incremental_json)

                                UNION ALL

                                SELECT key
                                FROM json_each(NEW.absolute_json)
                            )

                            GROUP BY key

                            HAVING COUNT(*) > 1
                        )

                        THEN RAISE(
                            ABORT,
                            'Duplicate achievement progression'
                        )

                    END;


                    SELECT CASE

                        WHEN EXISTS (

                            SELECT 1

                            FROM (

                                SELECT key, value, type

                                FROM json_each(
                                    NEW.incremental_json
                                )

                                UNION ALL

                                SELECT key, value, type

                                FROM json_each(
                                    NEW.absolute_json
                                )

                            ) p

                            LEFT JOIN achievements a

                                ON a.achievement_code = p.key

                            WHERE a.achievement_code IS NULL

                               OR p.type != 'integer'

                               OR p.value < 0
                        )

                        THEN RAISE(
                            ABORT,
                            'Invalid achievement award'
                        )

                    END;


                    SELECT CASE

                        WHEN json_array_length(
                            NEW.opponents_json
                        ) < 1

                        OR EXISTS (

                            SELECT 1

                            FROM json_each(NEW.opponents_json) o

                            WHERE o.type != 'text'

                               OR o.value = NEW.player_id

                               OR trim(o.value) = ''
                        )

                        OR (

                            SELECT COUNT(DISTINCT value)

                            FROM json_each(NEW.opponents_json)

                        ) != json_array_length(
                            NEW.opponents_json
                        )

                        OR (

                            NEW.winner_id IS NOT NULL

                            AND NEW.winner_id != NEW.player_id

                            AND NOT EXISTS (

                                SELECT 1

                                FROM json_each(NEW.opponents_json)

                                WHERE value = NEW.winner_id
                            )
                        )

                        THEN RAISE(
                            ABORT,
                            'Invalid career opponents'
                        )

                    END;

                END;
                """);
    }

    // ==============================
    // APPLY ACHIEVEMENT PROGRESSION
    // ==============================

    /**
     * Creates the award trigger.
     * Delegates to <code>executeTrigger</code>.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    private void createAwardTrigger(DBManager db)
            throws SQLException {

        executeTrigger(db, """
                CREATE TRIGGER IF NOT EXISTS
                trg_apply_achievement_match_award

                AFTER INSERT ON achievement_match_awards

                BEGIN

                    -- INCREMENTAL PROGRESSION

                    INSERT INTO player_achievements (

                        player_id,
                        achievement_code,
                        progress,
                        level,
                        updated_at
                    )

                    SELECT

                        NEW.player_id,

                        key,

                        value,

                        'LOCKED',

                        NEW.applied_at

                    FROM json_each(NEW.incremental_json)

                    WHERE 1

                    ON CONFLICT(
                        player_id,
                        achievement_code
                    )

                    DO UPDATE SET

                        progress =
                            player_achievements.progress
                            + excluded.progress,

                        updated_at = MAX(

                            player_achievements.updated_at,

                            excluded.updated_at
                        );


                    -- ABSOLUTE PROGRESSION

                    INSERT INTO player_achievements (

                        player_id,
                        achievement_code,
                        progress,
                        level,
                        updated_at
                    )

                    SELECT

                        NEW.player_id,

                        key,

                        value,

                        'LOCKED',

                        NEW.applied_at

                    FROM json_each(NEW.absolute_json)

                    WHERE 1

                    ON CONFLICT(
                        player_id,
                        achievement_code
                    )

                    DO UPDATE SET

                        progress = MAX(

                            player_achievements.progress,

                            excluded.progress
                        ),

                        updated_at = MAX(

                            player_achievements.updated_at,

                            excluded.updated_at
                        );


                    -- EVALUATE ACHIEVEMENT LEVELS

                    UPDATE player_achievements

                    SET level = CASE

                        WHEN level = 'CHAMP'

                        OR progress >= (

                            SELECT champ_requirement

                            FROM achievements

                            WHERE achievement_code =
                                player_achievements.achievement_code
                        )

                        THEN 'CHAMP'


                        WHEN level = 'DIAMOND'

                        OR progress >= (

                            SELECT diamond_requirement

                            FROM achievements

                            WHERE achievement_code =
                                player_achievements.achievement_code
                        )

                        THEN 'DIAMOND'


                        WHEN level = 'GOLD'

                        OR progress >= (

                            SELECT gold_requirement

                            FROM achievements

                            WHERE achievement_code =
                                player_achievements.achievement_code
                        )

                        THEN 'GOLD'


                        WHEN level = 'BRONZE'

                        OR progress >= (

                            SELECT bronze_requirement

                            FROM achievements

                            WHERE achievement_code =
                                player_achievements.achievement_code
                        )

                        THEN 'BRONZE'


                        ELSE 'LOCKED'

                    END

                    WHERE player_id = NEW.player_id

                      AND achievement_code IN (

                          SELECT key

                          FROM json_each(NEW.incremental_json)

                          UNION

                          SELECT key

                          FROM json_each(NEW.absolute_json)
                      );


                    -- SAVE FIRST UNLOCK TIMESTAMP

                    UPDATE player_achievements

                    SET unlocked_at = COALESCE(

                        unlocked_at,

                        NEW.applied_at
                    )

                    WHERE player_id = NEW.player_id

                      AND level != 'LOCKED'

                      AND achievement_code IN (

                          SELECT key

                          FROM json_each(NEW.incremental_json)

                          UNION

                          SELECT key

                          FROM json_each(NEW.absolute_json)
                      );

                END;
                """);
    }

    // ==============================
    // VERIFY JSON SUPPORT
    // ==============================

    /**
     * Performs the verify JSON support operation.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    private void verifyJsonSupport(DBManager db)
            throws SQLException {

        try (ResultSet rs = db.executeQuery("""
                SELECT COUNT(*) AS total

                FROM json_each('[1, 2, 3]')
                """)) {

            if (!rs.next()
                    || rs.getInt("total") != 3) {

                throw new SQLException(
                        "Database JSON functions unavailable."
                );
            }
        }
    }

    // ==============================
    // VERIFY MIGRATION
    // ==============================

    /**
     * Performs the verify operation.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    @Override
    public void verify(DBManager db)
            throws SQLException {

        verifyJsonSupport(db);

        if (!db.tableExists("achievement_match_awards")) {

            throw new SQLException(
                    "Missing achievement_match_awards table."
            );
        }

        String[] requiredColumns = {

                "match_id",
                "player_id",
                "winner_id",
                "finished_at",
                "first_turn_blind_victory",
                "opponents_json",
                "incremental_json",
                "absolute_json",
                "applied_at"
        };

        for (String column : requiredColumns) {

            if (!DatabaseMigrationManager.columnExists(

                    db,

                    "achievement_match_awards",

                    column
            )) {

                throw new SQLException(
                        "Missing achievement match column: "
                                + column
                );
            }
        }

        verifyDatabaseObject(
                db,
                "trigger",
                "trg_validate_achievement_match_award"
        );

        verifyDatabaseObject(
                db,
                "trigger",
                "trg_apply_achievement_match_award"
        );

        verifyDatabaseObject(
                db,
                "index",
                "idx_achievement_match_history"
        );
    }

    // ==============================
    // INTERNAL UTILITIES
    // ==============================

    /**
     * Executes the trigger.
     *
     * @param db db (<code>DBManager</code>)
     * @param sql SQL (<code>String</code>)
     * @throws SQLException if a database operation fails
     */
    private void executeTrigger(
            DBManager db,
            String sql
    ) throws SQLException {

        try (PreparedStatement statement =
                     db.getConnection().prepareStatement(sql)) {

            statement.executeUpdate();
        }
    }

    /**
     * Performs the verify database object operation.
     *
     * @param db db (<code>DBManager</code>)
     * @param type type (<code>String</code>)
     * @param name name (<code>String</code>)
     * @throws SQLException if a database operation fails
     */
    private void verifyDatabaseObject(

            DBManager db,
            String type,
            String name

    ) throws SQLException {

        try (ResultSet rs = db.executeQuery("""
                SELECT name

                FROM sqlite_master

                WHERE type = ?

                  AND name = ?
                """,

                type,

                name
        )) {

            if (!rs.next()) {

                throw new SQLException(
                        "Missing database "
                                + type
                                + ": "
                                + name
                );
            }
        }
    }
}