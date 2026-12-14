
package utils.JDBC.migrations;

import utils.JDBC.DBManager;
import utils.JDBC.DatabaseMigrationManager;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import java.util.logging.Logger;

/**
 * Represents the migration v2.
 * Implements <code>DatabaseMigrationManager.Migration</code>.
 */
public final class MigrationV2
        implements DatabaseMigrationManager.Migration {

    /** Logger stored as <code>Logger</code>. */
    private static final Logger LOGGER =
            Logger.getLogger(
                    MigrationV2.class.getName()
            );

    // MIGRATION INFORMATION

    /**
     * Returns the result of the version operation.
     *
     * @return the resulting <code>int</code> value
     */
    @Override
    public int version() {
        return 2;
    }

    /**
     * Returns the result of the description operation.
     *
     * @return the resulting <code>String</code> value
     */
    @Override
    public String description() {

        return "Update achievement hierarchy to "
                + "Bronze, Gold, Diamond and Champ";
    }

    // APPLY MIGRATION

    /**
     * Applies the value or state handled by this method.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    @Override
    public void apply(DBManager db)
            throws SQLException {

        LOGGER.info(
                "Updating achievement schema..."
        );

        snapshotLegacyData(db);

        migrateAchievementDefinitions(db);

        migratePlayerAchievements(db);

        recreateIndexes(db);

        LOGGER.info(
                "Achievement schema updated."
        );
    }

    // rqlite applies individual DDL statements. Each step must be safe to repeat
    // after a process exit, including between dropping and renaming the tables.
    private void snapshotLegacyData(DBManager db) throws SQLException {
        if (!db.tableExists("achievements")) throw new SQLException("Missing achievements table.");
        if (hasRows(db, "achievements")) {
            db.execute("""
                    CREATE TABLE IF NOT EXISTS achievements_v1_backup AS SELECT * FROM achievements
                    """);
        }
        if (db.tableExists("player_achievements") && !hasCorrectLevelConstraint(db)
                && hasRows(db, "player_achievements")) {
            db.execute("""
                    CREATE TABLE IF NOT EXISTS player_achievements_v1_backup AS
                    SELECT player_id, achievement_code, progress, level, unlocked_at, updated_at
                    FROM player_achievements
                    """);
            verifyCopy(db, "SELECT player_id, achievement_code, progress, level, unlocked_at, updated_at"
                    + " FROM player_achievements", "player_achievements_v1_backup");
        }
    }

    private boolean hasRows(DBManager db, String table) throws SQLException {
        try (ResultSet rs = db.executeQuery("SELECT 1 FROM " + table + " LIMIT 1")) {
            return rs.next();
        }
    }

    private static final String MAPPED_PROGRESS = """
            SELECT player_id, achievement_code, progress,
                   CASE level
                       WHEN 'LOCKED' THEN 'LOCKED'
                       WHEN 'BRONZE' THEN 'BRONZE'
                       WHEN 'SILVER' THEN 'GOLD'
                       WHEN 'GOLD' THEN 'DIAMOND'
                       WHEN 'PLATINUM' THEN 'CHAMP'
                   END AS level, unlocked_at, updated_at
            FROM player_achievements_v1_backup
            """;

    // All identifiers here are private constants. Compare every column including
    // nullable timestamps. Never replace the legacy table on an incomplete copy.
    private void verifyCopy(DBManager db, String original, String copy) throws SQLException {
        String sql = "WITH original AS (" + original + ") "
                + "SELECT (SELECT COUNT(*) FROM original) = (SELECT COUNT(*) FROM " + copy + ")"
                + " AND NOT EXISTS (SELECT * FROM original EXCEPT SELECT * FROM " + copy + ")"
                + " AND NOT EXISTS (SELECT * FROM " + copy + " EXCEPT SELECT * FROM original) AS matched";
        try (ResultSet rows = db.executeQuery(sql)) {
            if (!rows.next() || rows.getInt("matched") != 1) {
                throw new SQLException("Legacy progress does not match " + copy + ". Keep the original data.");
            }
        }
    }

    // UPDATE ACHIEVEMENT REQUIREMENTS

    /**
     * Performs the migrate achievement definitions operation.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    private void migrateAchievementDefinitions(
            DBManager db
    ) throws SQLException {

        LOGGER.info(
                "Updating achievement requirement columns..."
        );

        // Gold must be renamed first because the
        // old silver column will become gold.

        renameColumnIfRequired(
                db,
                "achievements",
                "gold_requirement",
                "diamond_requirement"
        );

        renameColumnIfRequired(
                db,
                "achievements",
                "silver_requirement",
                "gold_requirement"
        );

        renameColumnIfRequired(
                db,
                "achievements",
                "platinum_requirement",
                "champ_requirement"
        );
    }

    /**
     * Performs the rename column if required operation.
     *
     * @param db db (<code>DBManager</code>)
     * @param table table (<code>String</code>)
     * @param oldColumn old column (<code>String</code>)
     * @param newColumn new column (<code>String</code>)
     * @throws SQLException if a database operation fails
     */
    private void renameColumnIfRequired(
            DBManager db,
            String table,
            String oldColumn,
            String newColumn
    ) throws SQLException {

        boolean oldExists =
                DatabaseMigrationManager.columnExists(
                        db, table, oldColumn
                );

        boolean newExists =
                DatabaseMigrationManager.columnExists(
                        db, table, newColumn
                );

        // Already migrated.

        if (newExists) {
            return;
        }

        if (!oldExists) {

            throw new SQLException(
                    "Neither " + oldColumn
                            + " nor " + newColumn
                            + " exists in " + table
            );
        }

        db.execute(
                "ALTER TABLE " + table
                        + " RENAME COLUMN "
                        + oldColumn
                        + " TO "
                        + newColumn
        );

        LOGGER.info(
                "Renamed " + oldColumn
                        + " to " + newColumn
        );
    }

    // UPDATE PLAYER ACHIEVEMENT LEVELS

    /**
     * Performs the migrate player achievements operation.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    private void migratePlayerAchievements(
            DBManager db
    ) throws SQLException {

        LOGGER.info(
                "Updating player achievement constraints..."
        );

        boolean existing = db.tableExists("player_achievements");
        if (existing && hasCorrectLevelConstraint(db)) return;

        db.execute("""
                CREATE TABLE IF NOT EXISTS
                player_achievements_v2 (

                    player_id TEXT NOT NULL,

                    achievement_code TEXT NOT NULL,

                    progress INTEGER NOT NULL DEFAULT 0
                        CHECK (progress >= 0),

                    level TEXT NOT NULL DEFAULT 'LOCKED'
                        CHECK (
                            level IN (
                                'LOCKED',
                                'BRONZE',
                                'GOLD',
                                'DIAMOND',
                                'CHAMP'
                            )
                        ),

                    unlocked_at INTEGER,

                    updated_at INTEGER NOT NULL,

                    PRIMARY KEY (
                        player_id,
                        achievement_code
                    ),

                    FOREIGN KEY (player_id)
                        REFERENCES players(player_id)
                        ON DELETE CASCADE,

                    FOREIGN KEY (achievement_code)
                        REFERENCES achievements(
                            achievement_code
                        )
                        ON DELETE CASCADE
                )
                """);

        if (db.tableExists("player_achievements_v1_backup")) {
            db.execute("INSERT INTO player_achievements_v2 "
                    + MAPPED_PROGRESS + " WHERE 1 ON CONFLICT(player_id, achievement_code) DO NOTHING");
            verifyCopy(db, MAPPED_PROGRESS, "player_achievements_v2");
        } else if (hasRows(db, "player_achievements_v2")) {
            throw new SQLException("Unexpected staged progress without v1 backup.");
        }
        if (existing) db.execute("DROP TABLE player_achievements");
        db.execute("ALTER TABLE player_achievements_v2 RENAME TO player_achievements");
    }

    // RECREATE INDEXES

    /**
     * Performs the recreate indexes operation.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    private void recreateIndexes(
            DBManager db
    ) throws SQLException {

        db.execute("""
                CREATE INDEX IF NOT EXISTS
                idx_player_achievements_code

                ON player_achievements(
                    achievement_code
                )
                """);

        db.execute("""
                CREATE INDEX IF NOT EXISTS
                idx_player_achievements_level

                ON player_achievements(level)
                """);
    }

    // VERIFY MIGRATION

    /**
     * Performs the verify operation.
     *
     * @param db db (<code>DBManager</code>)
     * @throws SQLException if a database operation fails
     */
    @Override
    public void verify(DBManager db)
            throws SQLException {

        LOGGER.info(
                "Verifying achievement migration..."
        );

        String[] requiredColumns = {

                "bronze_requirement",
                "gold_requirement",
                "diamond_requirement",
                "champ_requirement"
        };

        for (String column : requiredColumns) {

            if (!DatabaseMigrationManager.columnExists(
                    db,
                    "achievements",
                    column
            )) {

                throw new SQLException(
                        "Missing achievement column: "
                                + column
                );
            }
        }

        String[] obsoleteColumns = {

                "silver_requirement",
                "platinum_requirement"
        };

        for (String column : obsoleteColumns) {

            if (DatabaseMigrationManager.columnExists(
                    db,
                    "achievements",
                    column
            )) {

                throw new SQLException(
                        "Obsolete achievement column: "
                                + column
                );
            }
        }

        if (!db.tableExists("player_achievements")) {

            throw new SQLException(
                    "Missing player_achievements table."
            );
        }

        if (!hasCorrectLevelConstraint(db)) {

            throw new SQLException(
                    "Incorrect achievement level constraint."
            );
        }

        if (db.tableExists("player_achievements_v1_backup")) {
            verifyCopy(db, MAPPED_PROGRESS, "player_achievements");
        }

        LOGGER.info(
                "Achievement migration verified successfully."
        );
    }

    // INTERNAL UTILITIES

    /**
     * Reports whether the correct level constraint is present.
     *
     * @param db db (<code>DBManager</code>)
     * @return whether the correct level constraint is present
     * @throws SQLException if a database operation fails
     */
    private boolean hasCorrectLevelConstraint(
            DBManager db
    ) throws SQLException {

        try (ResultSet rs = db.executeQuery("""
                SELECT sql
                FROM sqlite_master
                WHERE type = 'table'
                  AND name = 'player_achievements'
                """)) {

            if (!rs.next()) {
                return false;
            }

            String sql = rs.getString("sql");

            if (sql == null) {
                return false;
            }

            String normalized = sql
                    .toUpperCase(Locale.ROOT)
                    .replaceAll("\\s+", "");

            return normalized.contains(
                    "CHECK(LEVELIN("
                            + "'LOCKED',"
                            + "'BRONZE',"
                            + "'GOLD',"
                            + "'DIAMOND',"
                            + "'CHAMP'))"
            );
        }
    }

}
