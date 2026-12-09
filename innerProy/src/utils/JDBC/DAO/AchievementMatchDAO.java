package utils.JDBC.DAO;

import achievements.AchievementCatalogue;
import achievements.AchievementEvaluator;
import achievements.AchievementLevel;
import achievements.AchievementManager;
import achievements.MatchAchievementTracker;
import Networking.match.NetworkAchievementResult;

import utils.JDBC.DBManager;
import utils.JDBC.DatabaseService;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Represents the achievement match DAO.
 */
public final class AchievementMatchDAO {

    /** Database stored as <code>DatabaseService</code>. */
    private final DatabaseService database;

    /** Manager stored as <code>AchievementManager</code>. */
    private final AchievementManager manager;

    // ==============================
    // INTERNAL DATABASE MODELS
    // ==============================

    /**
     * Represents the data record for stored award.
     * @param careerMatch career match (<code>AchievementEvaluator.CareerMatch</code>)
     * @param finishedAt finished at (<code>long</code>)
     * @param incrementalJson incremental JSON (<code>String</code>)
     * @param absoluteJson absolute JSON (<code>String</code>)
     */
    private record StoredAward(

            AchievementEvaluator.CareerMatch careerMatch,

            long finishedAt,

            String incrementalJson,

            String absoluteJson

    ) {}

    /**
     * Represents the data record for progress state.
     * @param level level (<code>AchievementLevel</code>)
     * @param progress progress (<code>long</code>)
     */
    private record ProgressState(

            AchievementLevel level,

            long progress

    ) {}

    // ==============================
    // AWARD PROCESSING RESULT
    // ==============================

    /**
     * Represents the data record for award result.
     * @param matchId match ID (<code>UUID</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param applied applied (<code>boolean</code>)
     * @param unlocks unlocks (<code>List&lt;AchievementManager.AchievementUnlock&gt;</code>)
     */
    public record AwardResult(

            UUID matchId,

            UUID playerId,

            boolean applied,

            List<AchievementManager.AchievementUnlock> unlocks

    ) {

        /**
         * Creates a new <code>AwardResult</code>.
         * Updates <code>unlocks</code>.
         *
         * @param matchId match ID (<code>UUID</code>)
         * @param playerId player ID (<code>UUID</code>)
         * @param applied applied (<code>boolean</code>)
         * @param unlocks unlocks (<code>List&lt;AchievementManager.AchievementUnlock&gt;</code>)
         */
        public AwardResult {

            unlocks = List.copyOf(unlocks);
        }

        /**
         * Reports whether duplicate applies.
         *
         * @return whether duplicate applies
         */
        public boolean isDuplicate() {
            return !applied;
        }
    }

    // ==============================
    // CONSTRUCTORS
    // ==============================

    /**
     * Creates a new <code>AchievementMatchDAO</code>.
     */
    public AchievementMatchDAO() {

        this(DatabaseService.getInstance());
    }

    /**
     * Creates a new <code>AchievementMatchDAO</code>.
     *
     * @param database database (<code>DatabaseService</code>)
     */
    public AchievementMatchDAO(DatabaseService database) {

        this.database = Objects.requireNonNull(database);

        this.manager = new AchievementManager(database);
    }

    // ==============================
    // APPLY COMPLETED MATCH
    // ==============================

    /**
     * Applies the completed match.
     *
     * @param match match (<code>MatchAchievementTracker.MatchSnapshot</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param finishedAt finished at (<code>long</code>)
     * @return the resulting <code>AwardResult</code> value
     * @throws Exception if the operation reports this exception
     */
    public AwardResult applyCompletedMatch(

            MatchAchievementTracker.MatchSnapshot match,

            UUID playerId,

            long finishedAt

    ) throws Exception {

        Objects.requireNonNull(match);
        Objects.requireNonNull(playerId);

        return applyCompletedMatch(

                NetworkAchievementResult.from(
                        match,
                        playerId
                ),

                finishedAt
        );
    }

    /**
     * Applies the completed match.
     *
     * @param evidence evidence (<code>NetworkAchievementResult</code>)
     * @param finishedAt finished at (<code>long</code>)
     * @return the resulting <code>AwardResult</code> value
     * @throws Exception if the operation reports this exception
     */
    public AwardResult applyCompletedMatch(

            NetworkAchievementResult evidence,

            long finishedAt

    ) throws Exception {

        Objects.requireNonNull(evidence);

        UUID playerId = evidence.playerId();

        if (finishedAt < 0) {

            throw new IllegalArgumentException(
                    "Invalid match completion timestamp."
            );
        }

        AchievementCatalogue catalogue =
                manager.getCatalogue();

        AwardResult result = database.execute(db ->

                processMatch(

                        db,

                        catalogue,

                        evidence,

                        finishedAt
                )
        );

        List<AchievementManager.AchievementUnlock> unlocks =
                new ArrayList<>(result.unlocks());

        // Collector progression can safely be recalculated
        // even after a duplicate match submission.

        long collectorProgress =
                manager.calculateCollectorProgress(playerId);

        manager.updateAchievement(

                playerId,

                "TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED",

                collectorProgress

        ).ifPresent(unlocks::add);

        return new AwardResult(

                result.matchId(),

                result.playerId(),

                result.applied(),

                unlocks
        );
    }

    // ==============================
    // PROCESS ALL PARTICIPANTS
    // ==============================

    /**
     * Applies the completed match.
     *
     * @param match match (<code>MatchAchievementTracker.MatchSnapshot</code>)
     * @param finishedAt finished at (<code>long</code>)
     * @return the resulting <code>List&lt;AwardResult&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
    public List<AwardResult> applyCompletedMatch(

            MatchAchievementTracker.MatchSnapshot match,

            long finishedAt

    ) throws Exception {

        Objects.requireNonNull(match);

        List<AwardResult> results =
                new ArrayList<>();

        List<UUID> playerIds =
                new ArrayList<>(match.players().keySet());

        playerIds.sort(
                Comparator.comparing(UUID::toString)
        );

        for (UUID playerId : playerIds) {

            results.add(

                    applyCompletedMatch(

                            match,

                            playerId,

                            finishedAt
                    )
            );
        }

        return List.copyOf(results);
    }

    // ==============================
    // INTERNAL MATCH PROCESSING
    // ==============================
    /**
     * Processes the match.
     *
     * @param db db (<code>DBManager</code>)
     * @param catalogue catalogue (<code>AchievementCatalogue</code>)
     * @param evidence evidence (<code>NetworkAchievementResult</code>)
     * @param finishedAt finished at (<code>long</code>)
     * @return the resulting <code>AwardResult</code> value
     * @throws SQLException if a database operation fails
     */
    private AwardResult processMatch(

            DBManager db,

            AchievementCatalogue catalogue,

            NetworkAchievementResult evidence,

            long finishedAt

    ) throws SQLException {

        AchievementEvaluator.CareerMatch current =
                evidence.careerMatch();

        UUID playerId = current.playerId();

        List<StoredAward> history =
                readHistory(db, playerId);

        List<AchievementEvaluator.CareerMatch> career =
                new ArrayList<>();

        // DUPLICATE PROTECTION

        for (StoredAward stored : history) {

            career.add(stored.careerMatch());

            if (stored.careerMatch().matchId()
                    .equals(current.matchId())) {

                verifyDuplicate(

                        stored,

                        evidence,

                        current,

                        career,

                        finishedAt
                );

                return new AwardResult(

                        current.matchId(),

                        playerId,

                        false,

                        List.of()
                );
            }
        }

        // CHRONOLOGICAL VALIDATION

        if (!history.isEmpty()) {

            StoredAward latest = history.getLast();

            boolean older =
                    finishedAt < latest.finishedAt();

            boolean invalidTie =

                    finishedAt == latest.finishedAt()

                            && current.matchId()
                            .toString()
                            .compareTo(

                                    latest.careerMatch()
                                            .matchId()
                                            .toString()

                            ) <= 0;

            if (older || invalidTie) {

                throw new IllegalStateException(
                        "Matches must be processed "
                                + "in chronological order."
                );
            }
        }

        career.add(current);

        // GENERATE PROGRESSION PLAN

        AchievementManager.MatchProgressPlan plan =
                manager.planCompletedMatch(

                        current,

                        evidence.incrementalProgress(),

                        career
                );

        validatePlan(catalogue, plan);

        Map<String, ProgressState> previous =
                readProgress(db, playerId);

        // APPLY ATOMIC DATABASE AWARD

        int affected = insertAward(

                db,

                current,

                plan,

                finishedAt
        );

        if (affected != 1) {

            throw new SQLException(
                    "Match award was not inserted. "
                            + "Retry the same completed match."
            );
        }

        // READ UPDATED PROGRESSION

        Map<String, ProgressState> updated =
                readProgress(db, playerId);

        List<AchievementManager.AchievementUnlock> unlocks =
                detectUnlocks(

                        catalogue,

                        playerId,

                        previous,

                        updated
                );

        return new AwardResult(

                current.matchId(),

                playerId,

                true,

                unlocks
        );
    }

    /**
     * Validates the plan.
     *
     * @param catalogue catalogue (<code>AchievementCatalogue</code>)
     * @param plan plan (<code>AchievementManager.MatchProgressPlan</code>)
     */
    private void validatePlan(

            AchievementCatalogue catalogue,

            AchievementManager.MatchProgressPlan plan

    ) {

        for (var entry :
                plan.incrementalProgress().entrySet()) {

            catalogue.require(entry.getKey());

            if (entry.getValue() < 0

                    || manager.requiresAbsoluteProgress(
                    entry.getKey()
            )) {

                throw new IllegalArgumentException(
                        "Invalid incremental achievement: "
                                + entry.getKey()
                );
            }
        }

        for (var entry :
                plan.absoluteProgress().entrySet()) {

            catalogue.require(entry.getKey());

            if (entry.getValue() < 0

                    || !manager.requiresAbsoluteProgress(
                    entry.getKey()
            )) {

                throw new IllegalArgumentException(
                        "Invalid absolute achievement: "
                                + entry.getKey()
                );
            }
        }
    }

    // ==============================
    // INSERT AWARD
    // ==============================

    /**
     * Returns the result of the insert award operation.
     * Delegates to <code>db.executeUpdate</code>.
     *
     * @param db db (<code>DBManager</code>)
     * @param career career (<code>AchievementEvaluator.CareerMatch</code>)
     * @param plan plan (<code>AchievementManager.MatchProgressPlan</code>)
     * @param finishedAt finished at (<code>long</code>)
     * @return the resulting <code>int</code> value
     * @throws SQLException if a database operation fails
     */
    private int insertAward(

            DBManager db,

            AchievementEvaluator.CareerMatch career,

            AchievementManager.MatchProgressPlan plan,

            long finishedAt

    ) throws SQLException {

        return db.executeUpdate("""
                INSERT INTO achievement_match_awards (

                    match_id,

                    player_id,

                    winner_id,

                    finished_at,

                    first_turn_blind_victory,

                    opponents_json,

                    incremental_json,

                    absolute_json,

                    applied_at
                )

                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)

                ON CONFLICT(match_id, player_id)

                DO NOTHING
                """,

                career.matchId().toString(),

                career.playerId().toString(),

                career.winnerId() == null

                        ? null

                        : career.winnerId().toString(),

                finishedAt,

                career.firstTurnBlindVictory() ? 1 : 0,

                encodeOpponents(career.opponents()),

                encodeProgress(plan.incrementalProgress()),

                encodeProgress(plan.absoluteProgress()),

                System.currentTimeMillis()
        );
    }

    // ==============================
    // VERIFY DUPLICATE SUBMISSION
    // ==============================

    /**
     * Performs the verify duplicate operation.
     *
     * @param stored stored (<code>StoredAward</code>)
     * @param evidence evidence (<code>NetworkAchievementResult</code>)
     * @param current current (<code>AchievementEvaluator.CareerMatch</code>)
     * @param history history (<code>List&lt;AchievementEvaluator.CareerMatch&gt;</code>)
     * @param finishedAt finished at (<code>long</code>)
     */
    private void verifyDuplicate(

            StoredAward stored,

            NetworkAchievementResult evidence,

            AchievementEvaluator.CareerMatch current,

            List<AchievementEvaluator.CareerMatch> history,

            long finishedAt

    ) {

        AchievementManager.MatchProgressPlan expected =
                manager.planCompletedMatch(

                        current,

                        evidence.incrementalProgress(),

                        history
                );

        boolean identical =

                stored.careerMatch().equals(current)

                        && stored.finishedAt() == finishedAt

                        && stored.incrementalJson().equals(

                        encodeProgress(
                                expected.incrementalProgress()
                        )
                )

                        && stored.absoluteJson().equals(

                        encodeProgress(
                                expected.absoluteProgress()
                        )
                );

        if (!identical) {

            throw new IllegalStateException(

                    "Conflicting achievement award for match: "
                            + current.matchId()
            );
        }
    }
    // ==============================
    // RETRIEVE CAREER HISTORY
    // ==============================

    /**
     * Returns the career history.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the career history
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementEvaluator.CareerMatch>
    getCareerHistory(UUID playerId)
            throws Exception {

        Objects.requireNonNull(playerId);

        return database.execute(db ->

                readHistory(db, playerId)

                        .stream()

                        .map(StoredAward::careerMatch)

                        .toList()
        );
    }

    /**
     * Reads the history.
     *
     * @param db db (<code>DBManager</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>List&lt;StoredAward&gt;</code> value
     * @throws SQLException if a database operation fails
     */
    private List<StoredAward> readHistory(

            DBManager db,

            UUID playerId

    ) throws SQLException {

        List<StoredAward> history =
                new ArrayList<>();

        try (ResultSet rs = db.executeQuery("""
                SELECT

                    a.*,

                    (
                        SELECT group_concat(value, ',')

                        FROM json_each(a.opponents_json)

                    ) AS opponent_ids

                FROM achievement_match_awards a

                WHERE a.player_id = ?

                ORDER BY

                    a.finished_at ASC,

                    a.match_id ASC
                """,

                playerId.toString()

        )) {

            while (rs.next()) {

                String winnerId =
                        rs.getString("winner_id");

                AchievementEvaluator.CareerMatch career =
                        new AchievementEvaluator.CareerMatch(

                                UUID.fromString(
                                        rs.getString("match_id")
                                ),

                                playerId,

                                winnerId == null

                                        ? null

                                        : UUID.fromString(
                                        winnerId
                                ),

                                decodeOpponents(

                                        rs.getString(
                                                "opponent_ids"
                                        )
                                ),

                                rs.getInt(
                                        "first_turn_blind_victory"
                                ) == 1
                        );

                history.add(

                        new StoredAward(

                                career,

                                rs.getLong("finished_at"),

                                rs.getString("incremental_json"),

                                rs.getString("absolute_json")
                        )
                );
            }
        }

        return List.copyOf(history);
    }

    // ==============================
    // READ ACHIEVEMENT PROGRESS
    // ==============================

    /**
     * Reads the progress.
     *
     * @param db db (<code>DBManager</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>Map&lt;String, ProgressState&gt;</code> value
     * @throws SQLException if a database operation fails
     */
    private Map<String, ProgressState> readProgress(

            DBManager db,

            UUID playerId

    ) throws SQLException {

        Map<String, ProgressState> result =
                new LinkedHashMap<>();

        try (ResultSet rs = db.executeQuery("""
                SELECT

                    a.achievement_code,

                    COALESCE(pa.progress, 0)
                        AS player_progress,

                    COALESCE(pa.level, 'LOCKED')
                        AS player_level

                FROM achievements a

                CROSS JOIN players p

                LEFT JOIN player_achievements pa

                    ON pa.player_id = p.player_id

                    AND pa.achievement_code =
                        a.achievement_code

                WHERE p.player_id = ?
                """,

                playerId.toString()

        )) {

            while (rs.next()) {

                result.put(

                        rs.getString("achievement_code"),

                        new ProgressState(

                                AchievementLevel.valueOf(
                                        rs.getString(
                                                "player_level"
                                        )
                                ),

                                rs.getLong("player_progress")
                        )
                );
            }
        }

        if (result.isEmpty()) {

            throw new SQLException(
                    "Unknown player or empty achievement catalogue."
            );
        }

        return result;
    }

    // ==============================
    // DETECT NEW UNLOCKS
    // ==============================

    /**
     * Returns the result of the detect unlocks operation.
     *
     * @param catalogue catalogue (<code>AchievementCatalogue</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param previous previous (<code>Map&lt;String, ProgressState&gt;</code>)
     * @param updated updated (<code>Map&lt;String, ProgressState&gt;</code>)
     * @return the resulting <code>List&lt;AchievementManager.AchievementUnlock&gt;</code> value
     */
    private List<AchievementManager.AchievementUnlock>
    detectUnlocks(

            AchievementCatalogue catalogue,

            UUID playerId,

            Map<String, ProgressState> previous,

            Map<String, ProgressState> updated

    ) {

        List<AchievementManager.AchievementUnlock> unlocks =
                new ArrayList<>();

        for (AchievementCatalogue.Entry entry :
                catalogue.getAll()) {

            ProgressState before = previous.getOrDefault(

                    entry.code(),

                    new ProgressState(
                            AchievementLevel.LOCKED,
                            0
                    )
            );

            ProgressState after = updated.getOrDefault(

                    entry.code(),

                    before
            );

            if (!after.level().isHigherThan(
                    before.level()
            )) {

                continue;
            }

            unlocks.add(

                    new AchievementManager.AchievementUnlock(

                            playerId,

                            entry.code(),

                            entry.name(),

                            before.level().name(),

                            after.level().name(),

                            after.progress()
                    )
            );
        }

        return List.copyOf(unlocks);
    }

    // ==============================
    // CHECK PROCESSING STATUS
    // ==============================

    /**
     * Reports whether the processed match is present.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @return whether the processed match is present
     * @throws Exception if the operation reports this exception
     */
    public boolean hasProcessedMatch(

            UUID matchId,

            UUID playerId

    ) throws Exception {

        Objects.requireNonNull(matchId);
        Objects.requireNonNull(playerId);

        return database.execute(db -> {

            try (ResultSet rs = db.executeQuery("""
                    SELECT 1

                    FROM achievement_match_awards

                    WHERE match_id = ?

                      AND player_id = ?
                    """,

                    matchId.toString(),

                    playerId.toString()

            )) {

                return rs.next();
            }
        });
    }

    /**
     * Returns the processed match count.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the processed match count
     * @throws Exception if the operation reports this exception
     */
    public long getProcessedMatchCount(UUID playerId)
            throws Exception {

        Objects.requireNonNull(playerId);

        return database.execute(db -> {

            try (ResultSet rs = db.executeQuery("""
                    SELECT COUNT(*) AS total

                    FROM achievement_match_awards

                    WHERE player_id = ?
                    """,

                    playerId.toString()

            )) {

                if (!rs.next()) {

                    throw new SQLException(
                            "Could not count processed matches."
                    );
                }

                return rs.getLong("total");
            }
        });
    }

    // ==============================
    // JSON SERIALIZATION
    //
    // Only UUIDs, validated achievement
    // identifiers and integer values.
    // ==============================

    /**
     * Returns the result of the encode opponents operation.
     *
     * @param opponents opponents (<code>Set&lt;UUID&gt;</code>)
     * @return the resulting <code>String</code> value
     */
    private String encodeOpponents(Set<UUID> opponents) {

        return opponents.stream()

                .map(UUID::toString)

                .sorted()

                .map(value -> "\"" + value + "\"")

                .collect(
                        Collectors.joining(",", "[", "]")
                );
    }

    /**
     * Returns the result of the encode progress operation.
     *
     * @param progress progress (<code>Map&lt;String, Long&gt;</code>)
     * @return the resulting <code>String</code> value
     */
    private String encodeProgress(
            Map<String, Long> progress
    ) {

        return progress.entrySet()

                .stream()

                .sorted(Map.Entry.comparingByKey())

                .map(entry -> {

                    String code = entry.getKey();

                    if (!code.matches("[A-Z0-9_]+")) {

                        throw new IllegalArgumentException(
                                "Invalid achievement code: "
                                        + code
                        );
                    }

                    if (entry.getValue() < 0) {

                        throw new IllegalArgumentException(
                                "Negative achievement progress."
                        );
                    }

                    return "\"" + code + "\":"
                            + entry.getValue();
                })

                .collect(
                        Collectors.joining(",", "{", "}")
                );
    }

    /**
     * Returns the result of the decode opponents operation.
     *
     * @param values values (<code>String</code>)
     * @return the resulting <code>Set&lt;UUID&gt;</code> value
     */
    private Set<UUID> decodeOpponents(String values) {

        if (values == null || values.isBlank()) {

            return Set.of();
        }

        Set<UUID> result = new HashSet<>();

        for (String value : values.split(",")) {

            result.add(
                    UUID.fromString(value.trim())
            );
        }

        return Set.copyOf(result);
    }
}