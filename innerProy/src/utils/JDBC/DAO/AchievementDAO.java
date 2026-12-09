
package utils.JDBC.DAO;

import utils.JDBC.DBManager;
import utils.JDBC.DatabaseService;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Represents the achievement DAO.
 */
public final class AchievementDAO {

    /** Database stored as <code>DatabaseService</code>. */
    private final DatabaseService database;

    // ACHIEVEMENT PROGRESSION MODEL

    /**
     * Represents the data record for achievement progress.
     * @param playerId player ID (<code>UUID</code>)
     * @param definition definition (<code>AchievementDefinition</code>)
     * @param progress progress (<code>long</code>)
     * @param level level (<code>String</code>)
     * @param unlockedAt unlocked at (<code>Long</code>)
     * @param updatedAt updated at (<code>Long</code>)
     */
    public record AchievementProgress(

            UUID playerId,
            AchievementDefinition definition,
            long progress,
            String level,
            Long unlockedAt,
            Long updatedAt

    ) {

        /**
         * Reports whether unlocked applies.
         *
         * @return whether unlocked applies
         */
        public boolean isUnlocked() {
            return !"LOCKED".equals(level);
        }

        /**
         * Reports whether completed applies.
         * Delegates to <code>level.equals</code>.
         *
         * @return whether completed applies
         */
        public boolean isCompleted() {
            return level.equals(definition.getHighestLevel());
        }

        /**
         * Returns the next level.
         *
         * @return the next level
         */
        public String getNextLevel() {

            String[] levels = {
                    "BRONZE",
                    "GOLD",
                    "DIAMOND",
                    "CHAMP"
            };

            for (String candidate : levels) {

                if (rank(candidate) > rank(level)
                        && definition.getRequirement(candidate) != null) {

                    return candidate;
                }
            }

            return null;
        }

        /**
         * Returns the next requirement.
         *
         * @return the next requirement
         */
        public Long getNextRequirement() {

            String nextLevel = getNextLevel();

            if (nextLevel == null) {
                return null;
            }

            return definition.getRequirement(nextLevel);
        }

        /**
         * Returns the progress percentage.
         *
         * @return the progress percentage
         */
        public double getProgressPercentage() {

            Long requirement = getNextRequirement();

            if (requirement == null) {
                return 100.0;
            }

            return Math.min(
                    100.0,
                    100.0 * progress / requirement
            );
        }
    }

    // CONSTRUCTORS

    /**
     * Creates a new <code>AchievementDAO</code>.
     */
    public AchievementDAO() {
        this(DatabaseService.getInstance());
    }

    /**
     * Creates a new <code>AchievementDAO</code>.
     * Updates <code>this.database</code>.
     *
     * @param database database (<code>DatabaseService</code>)
     */
    public AchievementDAO(DatabaseService database) {

        this.database = Objects.requireNonNull(
                database, "database"
        );
    }

    // REGISTER ACHIEVEMENT

    /**
     * Registers the achievement.
     *
     * @param definition definition (<code>AchievementDefinition</code>)
     * @throws Exception if the operation reports this exception
     */
    public void registerAchievement(
            AchievementDefinition definition
    ) throws Exception {

        Objects.requireNonNull(definition);

        database.execute(db -> {

            db.executeUpdate("""
                    INSERT INTO achievements (

                        achievement_code,
                        name,
                        description,
                        hidden,

                        bronze_requirement,
                        gold_requirement,
                        diamond_requirement,
                        champ_requirement,

                        icon_path

                    )

                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)

                    ON CONFLICT(achievement_code)
                    DO NOTHING
                    """,

                    definition.code(),
                    definition.name(),
                    definition.description(),

                    definition.hidden() ? 1 : 0,

                    definition.bronzeRequirement(),
                    definition.goldRequirement(),
                    definition.diamondRequirement(),
                    definition.champRequirement(),

                    definition.iconPath()
            );

            AchievementDefinition existing =
                    findAchievement(
                            db,
                            definition.code()
                    ).orElseThrow(() ->
                            new SQLException(
                                    "Achievement registration failed."
                            )
                    );

            // Prevent silently changing an existing
            // achievement's requirements.

            if (!existing.equals(definition)) {

                throw new SQLException(
                        "Conflicting achievement definition: "
                                + definition.code()
                );
            }

            return null;
        });
    }

    // GET ACHIEVEMENT

    /**
     * Returns the achievement.
     *
     * @param achievementCode achievement code (<code>String</code>)
     * @return the achievement
     * @throws Exception if the operation reports this exception
     */
    public Optional<AchievementDefinition> getAchievement(
            String achievementCode
    ) throws Exception {

        Objects.requireNonNull(achievementCode);

        return database.execute(db ->
                findAchievement(db, achievementCode)
        );
    }

    /**
     * Finds the achievement.
     *
     * @param db db (<code>DBManager</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @return the resulting <code>Optional&lt;AchievementDefinition&gt;</code> value
     * @throws SQLException if a database operation fails
     */
    private Optional<AchievementDefinition> findAchievement(
            DBManager db,
            String achievementCode
    ) throws SQLException {

        try (ResultSet rs = db.executeQuery("""
                SELECT *
                FROM achievements
                WHERE achievement_code = ?
                """,

                achievementCode
        )) {

            if (rs.next()) {
                return Optional.of(mapDefinition(rs));
            }

            return Optional.empty();
        }
    }

    // GET ALL ACHIEVEMENTS

    /**
     * Returns the all achievements.
     * Delegates to <code>database.execute</code>.
     *
     * @return the all achievements
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementDefinition> getAllAchievements()
            throws Exception {

        return database.execute(db -> {

            List<AchievementDefinition> definitions =
                    new ArrayList<>();

            try (ResultSet rs = db.executeQuery("""
                    SELECT *
                    FROM achievements

                    ORDER BY
                        hidden ASC,
                        name COLLATE NOCASE,
                        achievement_code
                    """)) {

                while (rs.next()) {
                    definitions.add(mapDefinition(rs));
                }
            }

            return List.copyOf(definitions);
        });
    }

    // GET PLAYER PROGRESS

    /**
     * Returns the progress.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @return the progress
     * @throws Exception if the operation reports this exception
     */
    public Optional<AchievementProgress> getProgress(
            UUID playerId,
            String achievementCode
    ) throws Exception {

        Objects.requireNonNull(playerId);
        Objects.requireNonNull(achievementCode);

        return database.execute(db ->
                findProgress(
                        db,
                        playerId,
                        achievementCode
                )
        );
    }

    /**
     * Finds the progress.
     *
     * @param db db (<code>DBManager</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @return the resulting <code>Optional&lt;AchievementProgress&gt;</code> value
     * @throws SQLException if a database operation fails
     */
    private Optional<AchievementProgress> findProgress(
            DBManager db,
            UUID playerId,
            String achievementCode
    ) throws SQLException {

        try (ResultSet rs = db.executeQuery("""
                SELECT

                    a.*,

                    p.player_id AS profile_id,

                    COALESCE(pa.progress, 0)
                        AS player_progress,

                    COALESCE(pa.level, 'LOCKED')
                        AS player_level,

                    pa.unlocked_at,
                    pa.updated_at

                FROM players p

                CROSS JOIN achievements a

                LEFT JOIN player_achievements pa

                    ON pa.player_id = p.player_id

                    AND pa.achievement_code =
                        a.achievement_code

                WHERE p.player_id = ?

                  AND a.achievement_code = ?
                """,

                playerId.toString(),
                achievementCode
        )) {

            if (rs.next()) {
                return Optional.of(mapProgress(rs));
            }

            return Optional.empty();
        }
    }

    // UPDATE ABSOLUTE PROGRESS

    /**
     * Updates the progress.
     * Delegates to <code>saveProgress</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @param progress progress (<code>long</code>)
     * @return the resulting <code>AchievementProgress</code> value
     * @throws Exception if the operation reports this exception
     */
    public AchievementProgress updateProgress(
            UUID playerId,
            String achievementCode,
            long progress
    ) throws Exception {

        return saveProgress(
                playerId,
                achievementCode,
                progress,
                false
        );
    }

    // INCREMENT PROGRESS

    /**
     * Returns the result of the increment progress operation.
     * Delegates to <code>saveProgress</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @param amount amount (<code>long</code>)
     * @return the resulting <code>AchievementProgress</code> value
     * @throws Exception if the operation reports this exception
     */
    public AchievementProgress incrementProgress(
            UUID playerId,
            String achievementCode,
            long amount
    ) throws Exception {

        return saveProgress(
                playerId,
                achievementCode,
                amount,
                true
        );
    }

    // SHARED PROGRESS UPDATE

    /**
     * Saves the progress.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @param amount amount (<code>long</code>)
     * @param increment increment (<code>boolean</code>)
     * @return the resulting <code>AchievementProgress</code> value
     * @throws Exception if the operation reports this exception
     */
    private AchievementProgress saveProgress(
            UUID playerId,
            String achievementCode,
            long amount,
            boolean increment
    ) throws Exception {

        Objects.requireNonNull(playerId);
        Objects.requireNonNull(achievementCode);

        if (amount < 0) {

            throw new IllegalArgumentException(
                    "Achievement progress cannot be negative."
            );
        }

        return database.execute(db -> {

            long now = System.currentTimeMillis();

            int affected = db.executeUpdate("""
                    INSERT INTO player_achievements (

                        player_id,
                        achievement_code,
                        progress,
                        level,
                        updated_at
                    )

                    SELECT

                        p.player_id,
                        a.achievement_code,
                        ?,
                        'LOCKED',
                        ?

                    FROM players p

                    CROSS JOIN achievements a

                    WHERE p.player_id = ?

                      AND a.achievement_code = ?

                    ON CONFLICT(
                        player_id,
                        achievement_code
                    )

                    DO UPDATE SET

                        progress = CASE

                            WHEN ? = 1 THEN

                                player_achievements.progress
                                + excluded.progress

                            ELSE MAX(

                                player_achievements.progress,
                                excluded.progress
                            )

                        END,

                        updated_at = MAX(
                            player_achievements.updated_at,
                            excluded.updated_at
                        )
                    """,

                    amount,
                    now,

                    playerId.toString(),
                    achievementCode,

                    increment ? 1 : 0
            );

            if (affected != 1) {

                throw new SQLException(
                        "Unknown player or achievement."
                );
            }

            return requireProgress(
                    db,
                    playerId,
                    achievementCode
            );
        });
    }

    // EVALUATE AND UNLOCK ELIGIBLE LEVEL

    /**
     * Returns the result of the evaluate and unlock operation.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @return the resulting <code>AchievementProgress</code> value
     * @throws Exception if the operation reports this exception
     */
    public AchievementProgress evaluateAndUnlock(
            UUID playerId,
            String achievementCode
    ) throws Exception {

        AchievementProgress current =
                getProgress(playerId, achievementCode)

                        .orElseThrow(() ->
                                new SQLException(
                                        "Unknown player or achievement."
                                )
                        );

        String earnedLevel =
                current.definition().evaluateLevel(
                        current.progress()
                );

        if (rank(earnedLevel) <= rank(current.level())) {

            return current;
        }

        return unlockLevel(
                playerId,
                achievementCode,
                earnedLevel
        );
    }

    // UNLOCK ACHIEVEMENT LEVEL

    /**
     * Returns the result of the unlock level operation.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @param level level (<code>String</code>)
     * @return the resulting <code>AchievementProgress</code> value
     * @throws Exception if the operation reports this exception
     */
    public AchievementProgress unlockLevel(
            UUID playerId,
            String achievementCode,
            String level
    ) throws Exception {

        Objects.requireNonNull(playerId);
        Objects.requireNonNull(achievementCode);
        Objects.requireNonNull(level);

        int targetRank = rank(level);

        if (targetRank == 0) {

            throw new IllegalArgumentException(
                    "Cannot unlock the LOCKED level."
            );
        }

        return database.execute(db -> {

            AchievementProgress current =
                    requireProgress(
                            db,
                            playerId,
                            achievementCode
                    );

            Long requirement =
                    current.definition()
                            .getRequirement(level);

            if (requirement == null) {

                throw new IllegalArgumentException(
                        "Achievement does not support level: "
                                + level
                );
            }

            // Never downgrade an existing achievement.

            if (rank(current.level()) >= targetRank) {
                return current;
            }

            if (current.progress() < requirement) {

                throw new IllegalStateException(
                        "Achievement requirement not satisfied."
                );
            }

            long now = System.currentTimeMillis();

            // The SQL condition prevents a downgrade
            // if another operation unlocks a higher
            // level before this update is executed.

            db.executeUpdate("""
                    UPDATE player_achievements

                    SET

                        level = ?,

                        unlocked_at = COALESCE(
                            unlocked_at,
                            ?
                        ),

                        updated_at = MAX(
                            updated_at,
                            ?
                        )

                    WHERE player_id = ?

                      AND achievement_code = ?

                      AND progress >= ?

                      AND (

                          CASE level

                              WHEN 'LOCKED' THEN 0
                              WHEN 'BRONZE' THEN 1
                              WHEN 'GOLD' THEN 2
                              WHEN 'DIAMOND' THEN 3
                              WHEN 'CHAMP' THEN 4

                          END

                      ) < ?
                    """,

                    level,
                    now,
                    now,

                    playerId.toString(),
                    achievementCode,

                    requirement,
                    targetRank
            );

            AchievementProgress updated =
                    requireProgress(
                            db,
                            playerId,
                            achievementCode
                    );

            if (rank(updated.level()) < targetRank) {

                throw new SQLException(
                        "Achievement level could not be unlocked."
                );
            }

            return updated;
        });
    }

    // COMPATIBILITY WITH EXISTING ENUM

    /**
     * Returns the result of the unlock level operation.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @param level level (<code>Enum&lt;?&gt;</code>)
     * @return the resulting <code>AchievementProgress</code> value
     * @throws Exception if the operation reports this exception
     */
    public AchievementProgress unlockLevel(
            UUID playerId,
            String achievementCode,
            Enum<?> level
    ) throws Exception {

        Objects.requireNonNull(level);

        return unlockLevel(
                playerId,
                achievementCode,
                level.name()
        );
    }

    // GET ALL PLAYER ACHIEVEMENTS

    /**
     * Returns the player achievements.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the player achievements
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementProgress> getPlayerAchievements(
            UUID playerId
    ) throws Exception {

        Objects.requireNonNull(playerId);

        return database.execute(db -> {

            List<AchievementProgress> achievements =
                    new ArrayList<>();

            try (ResultSet rs = db.executeQuery("""
                    SELECT

                        a.*,

                        p.player_id AS profile_id,

                        COALESCE(pa.progress, 0)
                            AS player_progress,

                        COALESCE(pa.level, 'LOCKED')
                            AS player_level,

                        pa.unlocked_at,
                        pa.updated_at

                    FROM players p

                    CROSS JOIN achievements a

                    LEFT JOIN player_achievements pa

                        ON pa.player_id = p.player_id

                        AND pa.achievement_code =
                            a.achievement_code

                    WHERE p.player_id = ?

                    ORDER BY

                        a.hidden ASC,

                        a.name COLLATE NOCASE,

                        a.achievement_code
                    """,

                    playerId.toString()
            )) {

                while (rs.next()) {
                    achievements.add(mapProgress(rs));
                }
            }

            return List.copyOf(achievements);
        });
    }

    // GET UNLOCKED ACHIEVEMENTS

    /**
     * Returns the unlocked achievements.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the unlocked achievements
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementProgress> getUnlockedAchievements(
            UUID playerId
    ) throws Exception {

        return getPlayerAchievements(playerId)
                .stream()
                .filter(AchievementProgress::isUnlocked)
                .toList();
    }

    // GET VISIBLE ACHIEVEMENTS

    /**
     * Returns the visible achievements.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the visible achievements
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementProgress> getVisibleAchievements(
            UUID playerId
    ) throws Exception {

        return getPlayerAchievements(playerId)
                .stream()
                .filter(achievement ->
                        !achievement.definition().hidden()
                                || achievement.isUnlocked()
                )
                .toList();
    }

    // CHECK IF ACHIEVEMENT IS UNLOCKED

    /**
     * Reports whether unlocked applies.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @return whether unlocked applies
     * @throws Exception if the operation reports this exception
     */
    public boolean isUnlocked(
            UUID playerId,
            String achievementCode
    ) throws Exception {

        return getProgress(
                playerId,
                achievementCode
        )
                .map(AchievementProgress::isUnlocked)
                .orElse(false);
    }

    // ACHIEVEMENT COMPLETION

    /**
     * Returns the completion percentage.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the completion percentage
     * @throws Exception if the operation reports this exception
     */
    public double getCompletionPercentage(
            UUID playerId
    ) throws Exception {

        List<AchievementProgress> achievements =
                getPlayerAchievements(playerId);

        if (achievements.isEmpty()) {
            return 0.0;
        }

        long unlocked = achievements.stream()
                .filter(AchievementProgress::isUnlocked)
                .count();

        return 100.0 * unlocked / achievements.size();
    }

    // ACHIEVEMENT MASTERY

    /**
     * Returns the mastery percentage.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the mastery percentage
     * @throws Exception if the operation reports this exception
     */
    public double getMasteryPercentage(
            UUID playerId
    ) throws Exception {

        List<AchievementProgress> achievements =
                getPlayerAchievements(playerId);

        if (achievements.isEmpty()) {
            return 0.0;
        }

        long completed = achievements.stream()
                .filter(AchievementProgress::isCompleted)
                .count();

        return 100.0 * completed / achievements.size();
    }

    // RESULT SET MAPPING

    /**
     * Returns the result of the map definition operation.
     *
     * @param rs rs (<code>ResultSet</code>)
     * @return the resulting <code>AchievementDefinition</code> value
     * @throws SQLException if a database operation fails
     */
    private AchievementDefinition mapDefinition(
            ResultSet rs
    ) throws SQLException {

        return new AchievementDefinition(

                rs.getString("achievement_code"),

                rs.getString("name"),

                rs.getString("description"),

                rs.getInt("hidden") == 1,

                nullableLong(rs, "bronze_requirement"),

                nullableLong(rs, "gold_requirement"),

                nullableLong(rs, "diamond_requirement"),

                nullableLong(rs, "champ_requirement"),

                rs.getString("icon_path")
        );
    }

    /**
     * Returns the result of the map progress operation.
     *
     * @param rs rs (<code>ResultSet</code>)
     * @return the resulting <code>AchievementProgress</code> value
     * @throws SQLException if a database operation fails
     */
    private AchievementProgress mapProgress(
            ResultSet rs
    ) throws SQLException {

        return new AchievementProgress(

                UUID.fromString(
                        rs.getString("profile_id")
                ),

                mapDefinition(rs),

                rs.getLong("player_progress"),

                rs.getString("player_level"),

                nullableLong(rs, "unlocked_at"),

                nullableLong(rs, "updated_at")
        );
    }

    /**
     * Returns the result of the nullable long operation.
     *
     * @param rs rs (<code>ResultSet</code>)
     * @param column column (<code>String</code>)
     * @return the resulting <code>Long</code> value
     * @throws SQLException if a database operation fails
     */
    private static Long nullableLong(
            ResultSet rs,
            String column
    ) throws SQLException {

        long value = rs.getLong(column);

        return rs.wasNull() ? null : value;
    }

    // INTERNAL UTILITIES

    /**
     * Returns the result of the require progress operation.
     *
     * @param db db (<code>DBManager</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @return the resulting <code>AchievementProgress</code> value
     * @throws SQLException if a database operation fails
     */
    private AchievementProgress requireProgress(
            DBManager db,
            UUID playerId,
            String achievementCode
    ) throws SQLException {

        return findProgress(
                db,
                playerId,
                achievementCode

        ).orElseThrow(() ->

                new SQLException(
                        "Unknown player or achievement."
                )
        );
    }

    /**
     * Returns the result of the rank operation.
     *
     * @param level level (<code>String</code>)
     * @return the resulting <code>int</code> value
     */
    private static int rank(String level) {

        return switch (level) {

            case "LOCKED" -> 0;
            case "BRONZE" -> 1;
            case "GOLD" -> 2;
            case "DIAMOND" -> 3;
            case "CHAMP" -> 4;

            default -> throw new IllegalArgumentException(
                    "Unknown achievement level: " + level
            );
        };
    }
}
