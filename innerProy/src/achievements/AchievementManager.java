package achievements;

import game.statistics.StatisticsSnapshot;

import utils.JDBC.DAO.AchievementDAO;
import utils.JDBC.DAO.AchievementDefinition;
import utils.JDBC.DAO.StatisticsDAO;
import utils.JDBC.DatabaseService;

import java.io.IOException;
import java.util.*;
import java.util.function.ToLongFunction;

public final class AchievementManager {

    // ==============================
    // DEPENDENCIES
    // ==============================

    private final AchievementDAO achievementDAO;
    private final StatisticsDAO statisticsDAO;

    private final AchievementEvaluator evaluator =
            new AchievementEvaluator();

    private AchievementCatalogue catalogue;

    // ==============================
    // STATISTICS-BASED ACHIEVEMENTS
    // ==============================

    private static final Map<
            AchievementType,
            ToLongFunction<StatisticsSnapshot>
            > STATISTICS_MAPPINGS = Map.of(

            AchievementType.WIN_GAMES,
            StatisticsSnapshot::wins,

            AchievementType.CONSECUTIVE_WINS,
            StatisticsSnapshot::bestWinStreak,

            AchievementType.MAKE_INCORRECT_FINAL_ACCUSATIONS,
            StatisticsSnapshot::incorrectAccusations,

            AchievementType.TOTAL_COMPLETED_MATCHES,
            StatisticsSnapshot::gamesPlayed,

            AchievementType.TOTAL_FINAL_ACCUSATIONS,
            StatisticsSnapshot::accusationsMade
    );

    // ==============================
    // ACHIEVEMENT UNLOCK EVENT
    // ==============================

    public record AchievementUnlock(

            UUID playerId,
            String achievementCode,
            String achievementName,
            String previousLevel,
            String newLevel,
            long progress

    ) {

        public AchievementLevel getPreviousLevel() {

            return AchievementLevel.valueOf(
                    previousLevel
            );
        }

        public AchievementLevel getNewLevel() {

            return AchievementLevel.valueOf(
                    newLevel
            );
        }
    }

    // ==============================
    // MATCH PROGRESS PLAN
    // ==============================

    public record MatchProgressPlan(

            UUID matchId,
            UUID playerId,

            Map<String, Long> incrementalProgress,

            Map<String, Long> absoluteProgress

    ) {

        public MatchProgressPlan {

            Objects.requireNonNull(matchId);
            Objects.requireNonNull(playerId);

            incrementalProgress =
                    Map.copyOf(incrementalProgress);

            absoluteProgress =
                    Map.copyOf(absoluteProgress);

            if (!Collections.disjoint(

                    incrementalProgress.keySet(),

                    absoluteProgress.keySet()

            )) {

                throw new IllegalArgumentException(
                        "Achievement cannot receive both "
                                + "incremental and absolute progress."
                );
            }
        }
    }

    // ==============================
    // CONSTRUCTORS
    // ==============================

    public AchievementManager() {

        this(DatabaseService.getInstance());
    }

    public AchievementManager(DatabaseService database) {

        Objects.requireNonNull(database);

        this.achievementDAO =
                new AchievementDAO(database);

        this.statisticsDAO =
                new StatisticsDAO(database);
    }

    // ==============================
    // ACHIEVEMENT CATALOGUE
    // ==============================

    public synchronized AchievementCatalogue
    getCatalogue() throws IOException {

        if (catalogue == null) {

            catalogue = new AchievementCatalogue();
        }

        return catalogue;
    }

    // ==============================
    // INITIALIZE ACHIEVEMENTS
    // ==============================

    public synchronized void initializeAchievements()
            throws Exception {

        Map<String, AchievementDefinition> existing =
                new HashMap<>();

        for (AchievementDefinition definition :
                achievementDAO.getAllAchievements()) {

            existing.put(
                    definition.code(),
                    definition
            );
        }

        for (AchievementCatalogue.Entry entry :
                getCatalogue().getAll()) {

            AchievementDefinition expected =
                    entry.toDefinition();

            AchievementDefinition stored =
                    existing.get(expected.code());

            if (stored == null) {

                achievementDAO.registerAchievement(
                        expected
                );

            } else {

                verifyRequirements(stored, expected);
            }
        }
    }

    // ==============================
    // DATABASE DEFINITION VALIDATION
    // ==============================

    private void verifyRequirements(

            AchievementDefinition stored,
            AchievementDefinition expected

    ) {

        if (stored.hidden() != expected.hidden()) {

            throw new IllegalStateException(
                    "Conflicting achievement visibility: "
                            + stored.code()
            );
        }

        for (AchievementLevel level :
                AchievementLevel.values()) {

            Long storedRequirement =
                    stored.getRequirement(level.name());

            Long expectedRequirement =
                    expected.getRequirement(level.name());

            if (!Objects.equals(
                    storedRequirement,
                    expectedRequirement
            )) {

                throw new IllegalStateException(
                        "Conflicting achievement requirement: "
                                + stored.code()
                                + " at level "
                                + level
                );
            }
        }

        // Existing display metadata is preserved.
        // The catalogue supplies the new UI metadata.
    }

    // ==============================
    // SYNCHRONIZE STATISTICS
    // ==============================

    public synchronized List<AchievementUnlock>
    synchronizeStatistics(UUID playerId)
            throws Exception {

        Objects.requireNonNull(playerId);

        StatisticsSnapshot statistics =
                statisticsDAO.getOrCreateStatistics(
                        playerId
                );

        List<AchievementUnlock> unlocks =
                new ArrayList<>();

        for (var mapping :
                STATISTICS_MAPPINGS.entrySet()) {

            AchievementType type = mapping.getKey();

            long progress = mapping.getValue()
                    .applyAsLong(statistics);

            updateAchievement(

                    playerId,

                    type.getCode(),

                    progress

            ).ifPresent(unlocks::add);
        }

        // Luck of the Gods is intentionally no longer
        // evaluated using ordinary winning streaks.

        return List.copyOf(unlocks);
    }

    // ==============================
    // PREPARE COMPLETED MATCH
    //
    // This method does NOT write to the database.
    // ==============================

    public MatchProgressPlan planCompletedMatch(

            MatchAchievementTracker.MatchSnapshot match,

            UUID playerId,

            List<AchievementEvaluator.CareerMatch> history

    ) {

        Objects.requireNonNull(match);
        Objects.requireNonNull(playerId);

        return planCompletedMatch(

                AchievementEvaluator.CareerMatch.from(
                        match,
                        playerId
                ),

                evaluator.evaluateMatch(
                        match,
                        playerId
                ),

                history
        );
    }

    public MatchProgressPlan planCompletedMatch(

            AchievementEvaluator.CareerMatch current,

            Map<String, Long> matchProgress,

            List<AchievementEvaluator.CareerMatch> history

    ) {

        Objects.requireNonNull(current);
        Objects.requireNonNull(matchProgress);

        UUID playerId = current.playerId();

        history = List.copyOf(history);

        if (history.isEmpty()
                || !history.getLast().equals(current)) {

            throw new IllegalArgumentException(
                    "Career history must end with "
                            + "the current completed match."
            );
        }

        Map<String, Long> incremental =
                new LinkedHashMap<>(matchProgress);

        Map<String, Long> absolute =
                new LinkedHashMap<>(
                        evaluator.evaluateCareer(
                                playerId,
                                history
                        )
                );

        // StatisticsDAO remains authoritative for these
        // achievements. Never award them twice.

        for (AchievementType type :
                STATISTICS_MAPPINGS.keySet()) {

            incremental.remove(type.getCode());

            absolute.remove(type.getCode());
        }

        return new MatchProgressPlan(

                current.matchId(),

                playerId,

                incremental,

                absolute
        );
    }

    // ==============================
    // PREPARE ALL MATCH PARTICIPANTS
    // ==============================

    public List<MatchProgressPlan> planCompletedMatch(

            MatchAchievementTracker.MatchSnapshot match,

            Map<
                    UUID,
                    List<AchievementEvaluator.CareerMatch>
                    > histories

    ) {

        Objects.requireNonNull(match);
        Objects.requireNonNull(histories);

        List<MatchProgressPlan> plans =
                new ArrayList<>();

        for (UUID playerId : match.players().keySet()) {

            List<AchievementEvaluator.CareerMatch> history =
                    histories.get(playerId);

            if (history == null) {

                throw new IllegalArgumentException(
                        "Missing career history for: "
                                + playerId
                );
            }

            plans.add(
                    planCompletedMatch(
                            match,
                            playerId,
                            history
                    )
            );
        }

        return List.copyOf(plans);
    }

    // ==============================
    // UPDATE ABSOLUTE PROGRESS
    // ==============================

    public synchronized Optional<AchievementUnlock>
    updateAchievement(

            UUID playerId,

            String achievementCode,

            long progress

    ) throws Exception {

        Objects.requireNonNull(playerId);
        Objects.requireNonNull(achievementCode);

        AchievementDAO.AchievementProgress previous =
                achievementDAO.getProgress(

                        playerId,
                        achievementCode

                ).orElseThrow(() ->

                        new IllegalArgumentException(
                                "Unknown player or achievement: "
                                        + achievementCode
                        )
                );

        achievementDAO.updateProgress(

                playerId,

                achievementCode,

                progress
        );

        AchievementDAO.AchievementProgress updated =
                achievementDAO.evaluateAndUnlock(

                        playerId,

                        achievementCode
                );

        return detectUnlock(previous, updated);
    }

    // ==============================
    // UPDATE ABSOLUTE PROGRESS
    // ENUM OVERLOAD
    // ==============================

    public synchronized Optional<AchievementUnlock>
    updateAchievement(

            UUID playerId,

            AchievementType type,

            long progress

    ) throws Exception {

        return updateAchievement(

                playerId,

                type.getCode(),

                progress
        );
    }

    // ==============================
    // INCREMENT EVENT PROGRESS
    // ==============================

    public synchronized Optional<AchievementUnlock>
    incrementAchievement(

            UUID playerId,

            AchievementType type,

            long amount

    ) throws Exception {

        Objects.requireNonNull(type);

        return incrementAchievement(

                playerId,

                type.getCode(),

                amount
        );
    }

    public synchronized Optional<AchievementUnlock>
    incrementAchievement(

            UUID playerId,

            String achievementCode,

            long amount

    ) throws Exception {

        Objects.requireNonNull(playerId);

        getCatalogue().require(achievementCode);

        if (requiresAbsoluteProgress(achievementCode)) {

            throw new IllegalArgumentException(

                    "Achievement requires absolute progression: "
                            + achievementCode
            );
        }

        AchievementDAO.AchievementProgress previous =
                achievementDAO.getProgress(

                        playerId,

                        achievementCode

                ).orElseThrow();

        achievementDAO.incrementProgress(

                playerId,

                achievementCode,

                amount
        );

        AchievementDAO.AchievementProgress updated =
                achievementDAO.evaluateAndUnlock(

                        playerId,

                        achievementCode
                );

        return detectUnlock(previous, updated);
    }

    // ==============================
    // PROGRESSION MODE
    // ==============================

    public boolean requiresAbsoluteProgress(String code) {

        Objects.requireNonNull(code);

        for (AchievementType type :
                STATISTICS_MAPPINGS.keySet()) {

            if (type.getCode().equals(code)) {
                return true;
            }
        }

        return switch (code) {

            case "CONSECUTIVE_LOSSES",
                 "DEFEAT_THE_SAME_OPPONENT",
                 "DEFEAT_THE_PREVIOUS_MATCH_WINNER",
                 "DISTINCT_OPPONENTS_PLAYED_AGAINST",
                 "TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED",
                 "LUCK_OF_THE_GODS" -> true;

            default -> false;
        };
    }

    // ==============================
    // DETECT ACHIEVEMENT UNLOCK
    // ==============================

    private Optional<AchievementUnlock> detectUnlock(

            AchievementDAO.AchievementProgress previous,

            AchievementDAO.AchievementProgress updated

    ) throws IOException {

        AchievementLevel previousLevel =
                AchievementLevel.valueOf(
                        previous.level()
                );

        AchievementLevel updatedLevel =
                AchievementLevel.valueOf(
                        updated.level()
                );

        if (!updatedLevel.isHigherThan(previousLevel)) {

            return Optional.empty();
        }

        String achievementName = getCatalogue()

                .find(updated.definition().code())

                .map(AchievementCatalogue.Entry::name)

                .orElse(updated.definition().name());

        return Optional.of(

                new AchievementUnlock(

                        updated.playerId(),

                        updated.definition().code(),

                        achievementName,

                        previous.level(),

                        updated.level(),

                        updated.progress()
                )
        );
    }

    // ==============================
    // GET ACHIEVEMENT MODELS
    // ==============================

    public List<Achievement> getAchievementModels(
            UUID playerId
    ) throws Exception {

        AchievementCatalogue catalogue =
                getCatalogue();

        return achievementDAO
                .getPlayerAchievements(playerId)
                .stream()

                .filter(progress ->
                        catalogue.find(
                                progress.definition().code()
                        ).isPresent()
                )

                .map(progress ->
                        Achievement.fromProgress(
                                progress,
                                catalogue
                        )
                )

                .toList();
    }

    public List<Achievement> getVisibleAchievementModels(
            UUID playerId
    ) throws Exception {

        return getAchievementModels(playerId)
                .stream()
                .filter(Achievement::isVisible)
                .toList();
    }

    public List<Achievement> getUnlockedAchievementModels(
            UUID playerId
    ) throws Exception {

        return getAchievementModels(playerId)
                .stream()
                .filter(Achievement::isUnlocked)
                .toList();
    }

    public List<Achievement> getCompletedAchievementModels(
            UUID playerId
    ) throws Exception {

        return getAchievementModels(playerId)
                .stream()
                .filter(Achievement::isCompleted)
                .toList();
    }

    public Optional<Achievement> getAchievementModel(

            UUID playerId,

            String achievementCode

    ) throws Exception {

        AchievementCatalogue catalogue =
                getCatalogue();

        return achievementDAO

                .getProgress(
                        playerId,
                        achievementCode
                )

                .filter(progress ->
                        catalogue.find(
                                progress.definition().code()
                        ).isPresent()
                )

                .map(progress ->
                        Achievement.fromProgress(
                                progress,
                                catalogue
                        )
                );
    }

    // ==============================
    // ACHIEVEMENT COLLECTOR
    //
    // Calculates progress without writing it.
    // ==============================

    public long calculateCollectorProgress(
            UUID playerId
    ) throws Exception {

        Map<String, AchievementLevel> levels =
                new HashMap<>();

        for (Achievement achievement :
                getAchievementModels(playerId)) {

            levels.put(

                    achievement.getCode(),

                    achievement.getLevel()
            );
        }

        return evaluator.evaluateCollector(

                getCatalogue(),

                levels
        );
    }

    // ==============================
    // LEGACY DAO API
    //
    // Preserved for existing services and tests.
    // ==============================

    public List<AchievementDAO.AchievementProgress>
    getPlayerAchievements(UUID playerId)
            throws Exception {

        return achievementDAO
                .getPlayerAchievements(playerId);
    }

    public List<AchievementDAO.AchievementProgress>
    getVisibleAchievements(UUID playerId)
            throws Exception {

        return achievementDAO
                .getVisibleAchievements(playerId);
    }

    public List<AchievementDAO.AchievementProgress>
    getUnlockedAchievements(UUID playerId)
            throws Exception {

        return achievementDAO
                .getUnlockedAchievements(playerId);
    }

    public List<AchievementDAO.AchievementProgress>
    getCompletedAchievements(UUID playerId)
            throws Exception {

        return getPlayerAchievements(playerId)
                .stream()

                .filter(
                        AchievementDAO
                                .AchievementProgress::isCompleted
                )

                .toList();
    }

    // ==============================
    // ACHIEVEMENT STATISTICS
    // ==============================

    public double getCompletionPercentage(
            UUID playerId
    ) throws Exception {

        return achievementDAO
                .getCompletionPercentage(playerId);
    }

    public double getMasteryPercentage(
            UUID playerId
    ) throws Exception {

        return achievementDAO
                .getMasteryPercentage(playerId);
    }

    public double getMilestoneCompletionPercentage(
            UUID playerId
    ) throws Exception {

        List<Achievement> achievements =
                getAchievementModels(playerId);

        long unlocked = achievements.stream()

                .mapToLong(
                        Achievement::getUnlockedMilestones
                )

                .sum();

        return 100.0 * unlocked
                / getCatalogue().getMilestoneCount();
    }

    // ==============================
    // UNLOCK STATUS
    // ==============================

    public boolean isUnlocked(

            UUID playerId,

            AchievementType type

    ) throws Exception {

        return isUnlocked(

                playerId,

                type.getCode()
        );
    }

    public boolean isUnlocked(

            UUID playerId,

            String achievementCode

    ) throws Exception {

        return achievementDAO.isUnlocked(

                playerId,

                achievementCode
        );
    }
}