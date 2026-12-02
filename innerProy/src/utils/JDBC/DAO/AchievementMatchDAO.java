package utils.JDBC.DAO;

import achievements.AchievementCatalogue;
import achievements.AchievementEvaluator;
import achievements.AchievementLevel;
import achievements.AchievementManager;
import achievements.MatchAchievementTracker;

import utils.JDBC.DBManager;
import utils.JDBC.DatabaseService;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.stream.Collectors;

public final class AchievementMatchDAO {

    private final DatabaseService database;

    private final AchievementManager manager;

    // ==============================
    // INTERNAL DATABASE MODELS
    // ==============================

    private record StoredAward(

            AchievementEvaluator.CareerMatch careerMatch,

            long finishedAt,

            String incrementalJson,

            String absoluteJson

    ) {}

    private record ProgressState(

            AchievementLevel level,

            long progress

    ) {}

    // ==============================
    // AWARD PROCESSING RESULT
    // ==============================

    public record AwardResult(

            UUID matchId,

            UUID playerId,

            boolean applied,

            List<AchievementManager.AchievementUnlock> unlocks

    ) {

        public AwardResult {

            unlocks = List.copyOf(unlocks);
        }

        public boolean isDuplicate() {
            return !applied;
        }
    }

    // ==============================
    // CONSTRUCTORS
    // ==============================

    public AchievementMatchDAO() {

        this(DatabaseService.getInstance());
    }

    public AchievementMatchDAO(DatabaseService database) {

        this.database = Objects.requireNonNull(database);

        this.manager = new AchievementManager(database);
    }

    // ==============================
    // APPLY COMPLETED MATCH
    // ==============================

    public AwardResult applyCompletedMatch(

            MatchAchievementTracker.MatchSnapshot match,

            UUID playerId,

            long finishedAt

    ) throws Exception {

        Objects.requireNonNull(match);
        Objects.requireNonNull(playerId);

        if (finishedAt < 0) {

            throw new IllegalArgumentException(
                    "Invalid match completion timestamp."
            );
        }

        match.requirePlayer(playerId);

        AchievementCatalogue catalogue =
                manager.getCatalogue();

        // DatabaseService serializes these operations
        // inside the current application process.

        AwardResult result = database.execute(db ->

                processMatch(
                        db,
                        catalogue,
                        match,
                        playerId,
                        finishedAt
                )
        );

        // Collector progression is absolute and therefore
        // safe to recalculate after a duplicate submission.

        List<AchievementManager.AchievementUnlock> unlocks =
                new ArrayList<>(result.unlocks());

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

    private AwardResult processMatch(

            DBManager db,

            AchievementCatalogue catalogue,

            MatchAchievementTracker.MatchSnapshot match,

            UUID playerId,

            long finishedAt

    ) throws SQLException {

        AchievementEvaluator.CareerMatch current =
                AchievementEvaluator.CareerMatch.from(

                        match,

                        playerId
                );

        List<StoredAward> history =
                readHistory(db, playerId);

        List<AchievementEvaluator.CareerMatch> career =
                new ArrayList<>();

        // ==============================
        // DUPLICATE PROTECTION
        // ==============================

        for (StoredAward stored : history) {

            career.add(stored.careerMatch());

            if (stored.careerMatch().matchId()
                    .equals(match.matchId())) {

                verifyDuplicate(

                        stored,

                        match,

                        current,

                        career,

                        finishedAt
                );

                return new AwardResult(

                        match.matchId(),

                        playerId,

                        false,

                        List.of()
                );
            }
        }

        // ==============================
        // CHRONOLOGICAL VALIDATION
        // ==============================

        if (!history.isEmpty()) {

            StoredAward latest = history.getLast();

            boolean older =
                    finishedAt < latest.finishedAt();

            boolean invalidTie =

                    finishedAt == latest.finishedAt()

                            && match.matchId().toString().compareTo(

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

        // ==============================
        // GENERATE PROGRESSION PLAN
        // ==============================

        AchievementManager.MatchProgressPlan plan =
                manager.planCompletedMatch(

                        match,

                        playerId,

                        career
                );

        validatePlan(catalogue, plan);

        Map<String, ProgressState> previous =
                readProgress(db, playerId);

        // ==============================
        // APPLY ATOMIC DATABASE AWARD
        // ==============================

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

        // The SQL trigger has now applied progress
        // and evaluated the resulting achievement levels.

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

                match.matchId(),

                playerId,

                true,

                unlocks
        );
    }

    // ==============================
    // VALIDATE PROGRESSION PLAN
    // ==============================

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

    private void verifyDuplicate(

            StoredAward stored,

            MatchAchievementTracker.MatchSnapshot match,

            AchievementEvaluator.CareerMatch current,

            List<AchievementEvaluator.CareerMatch> history,

            long finishedAt

    ) {

        AchievementManager.MatchProgressPlan expected =
                manager.planCompletedMatch(

                        match,

                        current.playerId(),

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

    private String encodeOpponents(Set<UUID> opponents) {

        return opponents.stream()

                .map(UUID::toString)

                .sorted()

                .map(value -> "\"" + value + "\"")

                .collect(
                        Collectors.joining(",", "[", "]")
                );
    }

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