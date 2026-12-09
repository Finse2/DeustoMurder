package achievements;

import game.statistics.StatisticsSnapshot;

import utils.JDBC.DAO.AchievementDAO;
import utils.JDBC.DAO.AchievementDefinition;
import utils.JDBC.DAO.StatisticsDAO;
import utils.JDBC.DatabaseService;

import java.io.IOException;
import java.util.*;
import java.util.function.ToLongFunction;

/**
 * Represents the achievement manager.
 */
public final class AchievementManager {

    // DEPENDENCIES


    /** Achievement DAO stored as <code>AchievementDAO</code>. */
    private final AchievementDAO achievementDAO;
    /** Statistics DAO stored as <code>StatisticsDAO</code>. */
    private final StatisticsDAO statisticsDAO;

    /** Evaluator stored as <code>AchievementEvaluator</code>. */
    private final AchievementEvaluator evaluator =
            new AchievementEvaluator();

    /** Catalogue stored as <code>AchievementCatalogue</code>. */
    private AchievementCatalogue catalogue;


    // STATISTICS-BASED ACHIEVEMENTS


    /** Statistics mappings stored as <code>Map&lt;AchievementType, ToLongFunction&lt;StatisticsSnapshot&gt;&gt;</code>. */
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


    // ACHIEVEMENT UNLOCK EVENT


    /**
     * Represents the data record for achievement unlock.
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @param achievementName achievement name (<code>String</code>)
     * @param previousLevel previous level (<code>String</code>)
     * @param newLevel new level (<code>String</code>)
     * @param progress progress (<code>long</code>)
     */
    public record AchievementUnlock(

            UUID playerId,
            String achievementCode,
            String achievementName,
            String previousLevel,
            String newLevel,
            long progress

    ) {

        /**
         * Returns the previous level.
         * Delegates to <code>AchievementLevel.valueOf</code>.
         *
         * @return the previous level
         */
        public AchievementLevel getPreviousLevel() {
            return AchievementLevel.valueOf(
                    previousLevel);
        }

        /**
         * Returns the new level.
         * Delegates to <code>AchievementLevel.valueOf</code>.
         *
         * @return the new level
         */
        public AchievementLevel getNewLevel() {

            return AchievementLevel.valueOf(
                    newLevel
            );
        }
    }
    // MATCH PROGRESS PLAN


    /**
     * Represents the data record for match progress plan.
     * @param matchId match ID (<code>UUID</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param incrementalProgress incremental progress (<code>Map&lt;String, Long&gt;</code>)
     * @param absoluteProgress absolute progress (<code>Map&lt;String, Long&gt;</code>)
     */
    public record MatchProgressPlan(

            UUID matchId,
            UUID playerId,

            Map<String, Long> incrementalProgress,

            Map<String, Long> absoluteProgress

    ) {
        /**
         * Creates a new <code>MatchProgressPlan</code>.
         *
         * @param matchId match ID (<code>UUID</code>)
         * @param playerId player ID (<code>UUID</code>)
         * @param incrementalProgress incremental progress (<code>Map&lt;String, Long&gt;</code>)
         * @param absoluteProgress absolute progress (<code>Map&lt;String, Long&gt;</code>)
         */
        public MatchProgressPlan {

            Objects.requireNonNull(matchId);
            Objects.requireNonNull(playerId);

            incrementalProgress = Map.copyOf(incrementalProgress);

            absoluteProgress = Map.copyOf(absoluteProgress);

            if (!Collections.disjoint(

                    incrementalProgress.keySet(),

                    absoluteProgress.keySet()

            )) {
                throw new IllegalArgumentException(
                        "Achievement cannot receive both " + "incremental and absolute progress."
                );
            }
        }
    }


    // CONSTRUCTORS


    /**
     * Creates a new <code>AchievementManager</code>.
     */
    public AchievementManager() {
        this(DatabaseService.getInstance());
    }

    /**
     * Creates a new <code>AchievementManager</code>.
     *
     * @param database database (<code>DatabaseService</code>)
     */
    public AchievementManager(DatabaseService database) {
        Objects.requireNonNull(database);

        this.achievementDAO = new AchievementDAO(database);

        this.statisticsDAO = new StatisticsDAO(database);
    }


    // ACHIEVEMENT CATALOGUE


    /**
     * Returns the catalogue.
     * Execution is synchronized on the method's monitor.
     *
     * @return the catalogue
     * @throws IOException if an input or output operation fails
     */
    public synchronized AchievementCatalogue
    getCatalogue() throws IOException {
        if (catalogue == null) {
            catalogue = new AchievementCatalogue();
        }
        return catalogue;
    }


    // INITIALIZE ACHIEVEMENTS


    /**
     * Initializes the achievements.
     * Execution is synchronized on the method's monitor.
     *
     * @throws Exception if the operation reports this exception
     */
    public synchronized void initializeAchievements()
            throws Exception {

        Map<String, AchievementDefinition> existing =
                new HashMap<>();
        for (AchievementDefinition definition : achievementDAO.getAllAchievements()) {
            existing.put(
                    definition.code(),
                    definition
            );
        }

        for (AchievementCatalogue.Entry entry : getCatalogue().getAll()) {
            AchievementDefinition expected = entry.toDefinition();

            AchievementDefinition stored = existing.get(expected.code());

            if (stored == null) {
                achievementDAO.registerAchievement(expected);

            } else {
                verifyRequirements(stored, expected);
            }
        }
    }

    // DATABASE DEFINITION VALIDATION

    /**
     * Performs the verify requirements operation.
     *
     * @param stored stored (<code>AchievementDefinition</code>)
     * @param expected expected (<code>AchievementDefinition</code>)
     */
    private void verifyRequirements(

            AchievementDefinition stored,
            AchievementDefinition expected

    ) {

        if (stored.hidden() != expected.hidden()) {

            throw new IllegalStateException(
                    "Conflicting achievement visibility: "
                            + stored.code());
        }

        for (AchievementLevel level : AchievementLevel.values()) {

            Long storedRequirement = stored.getRequirement(level.name());

            Long expectedRequirement = expected.getRequirement(level.name());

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

    // SYNCHRONIZE STATISTICS


    /**
     * Returns the result of the synchronize statistics operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>List&lt;AchievementUnlock&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
    public synchronized List<AchievementUnlock>
    synchronizeStatistics(UUID playerId)
            throws Exception {

        Objects.requireNonNull(playerId);

        StatisticsSnapshot statistics =
                statisticsDAO.getOrCreateStatistics(
                        playerId
                );

        List<AchievementUnlock> unlocks = new ArrayList<>();

        for (var mapping : STATISTICS_MAPPINGS.entrySet()) {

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


    // PREPARE COMPLETED MATCH

    // This method does NOT write to the database.


    /**
     * Returns the result of the plan completed match operation.
     *
     * @param match match (<code>MatchAchievementTracker.MatchSnapshot</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param history history (<code>List&lt;AchievementEvaluator.CareerMatch&gt;</code>)
     * @return the resulting <code>MatchProgressPlan</code> value
     */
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

    /**
     * Returns the result of the plan completed match operation.
     *
     * @param current current (<code>AchievementEvaluator.CareerMatch</code>)
     * @param matchProgress match progress (<code>Map&lt;String, Long&gt;</code>)
     * @param history history (<code>List&lt;AchievementEvaluator.CareerMatch&gt;</code>)
     * @return the resulting <code>MatchProgressPlan</code> value
     */
    public MatchProgressPlan planCompletedMatch(
            AchievementEvaluator.CareerMatch current,
            Map<String, Long> matchProgress,
            List<AchievementEvaluator.CareerMatch> history

    ) {
        Objects.requireNonNull(current);
        Objects.requireNonNull(matchProgress);

        UUID playerId = current.playerId();
        history = List.copyOf(history);

        if (history.isEmpty() || !history.getLast().equals(current)) {

            throw new IllegalArgumentException(
                    "Career history must end with "
                            + "the current completed match."
            );
        }

        Map<String, Long> incremental = new LinkedHashMap<>(matchProgress);

        Map<String, Long> absolute = new LinkedHashMap<>(
                evaluator.evaluateCareer(
                        playerId,
                        history));

        // StatisticsDAO remains authoritative for these
        // achievements. Never award them twice.

        for (AchievementType type : STATISTICS_MAPPINGS.keySet()) {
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

    // PREPARE ALL MATCH PARTICIPANTS


    /**
     * Returns the result of the plan completed match operation.
     *
     * @param match match (<code>MatchAchievementTracker.MatchSnapshot</code>)
     * @param histories histories (<code>Map&lt;UUID, List&lt;AchievementEvaluator.CareerMatch&gt;&gt;</code>)
     * @return the resulting <code>List&lt;MatchProgressPlan&gt;</code> value
     */
    public List<MatchProgressPlan> planCompletedMatch(
            MatchAchievementTracker.MatchSnapshot match,
            Map<
                    UUID,
                    List<AchievementEvaluator.CareerMatch>
                    > histories
    ) {

        Objects.requireNonNull(match);
        Objects.requireNonNull(histories);

        List<MatchProgressPlan> plans = new ArrayList<>();

        for (UUID playerId : match.players().keySet()) {
            List<AchievementEvaluator.CareerMatch> history =
                    histories.get(playerId);
            if (history == null) {
                throw new IllegalArgumentException("Missing career history for: " + playerId);
            }
            plans.add(
                    planCompletedMatch(
                            match,
                            playerId,
                            history)
            );
        }
        return List.copyOf(plans);
    }


    // UPDATE ABSOLUTE PROGRESS


    /**
     * Updates the achievement.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @param progress progress (<code>long</code>)
     * @return the resulting <code>Optional&lt;AchievementUnlock&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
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
                                "Unknown player or achievement: " + achievementCode)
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


    // UPDATE ABSOLUTE PROGRESS
    // ENUM OVERLOAD


    /**
     * Updates the achievement.
     * Delegates to <code>updateAchievement</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param type type (<code>AchievementType</code>)
     * @param progress progress (<code>long</code>)
     * @return the resulting <code>Optional&lt;AchievementUnlock&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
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

    // INCREMENT EVENT PROGRESS

    /**
     * Returns the result of the increment achievement operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param type type (<code>AchievementType</code>)
     * @param amount amount (<code>long</code>)
     * @return the resulting <code>Optional&lt;AchievementUnlock&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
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

    /**
     * Returns the result of the increment achievement operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @param amount amount (<code>long</code>)
     * @return the resulting <code>Optional&lt;AchievementUnlock&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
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
                    "Achievement requires absolute progression: " + achievementCode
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

    // PROGRESSION MODE

    /**
     * Returns the result of the requires absolute progress operation.
     *
     * @param code code (<code>String</code>)
     * @return the result of the check
     */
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
    // DETECT ACHIEVEMENT UNLOCK

    /**
     * Returns the result of the detect unlock operation.
     *
     * @param previous previous (<code>AchievementDAO.AchievementProgress</code>)
     * @param updated updated (<code>AchievementDAO.AchievementProgress</code>)
     * @return the resulting <code>Optional&lt;AchievementUnlock&gt;</code> value
     * @throws IOException if an input or output operation fails
     */
    private Optional<AchievementUnlock> detectUnlock(

            AchievementDAO.AchievementProgress previous,
            AchievementDAO.AchievementProgress updated

    ) throws IOException {
        AchievementLevel previousLevel =
                AchievementLevel.valueOf(previous.level());
        AchievementLevel updatedLevel =
                AchievementLevel.valueOf(updated.level());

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


    // GET ACHIEVEMENT MODELS


    /**
     * Returns the achievement models.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the achievement models
     * @throws Exception if the operation reports this exception
     */
    public List<Achievement> getAchievementModels(
            UUID playerId
    ) throws Exception {

        AchievementCatalogue catalogue = getCatalogue();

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
    /**
     * Returns the visible achievement models.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the visible achievement models
     * @throws Exception if the operation reports this exception
     */
    public List<Achievement> getVisibleAchievementModels(
            UUID playerId
    ) throws Exception {
        return getAchievementModels(playerId)
                .stream()
                .filter(Achievement::isVisible)
                .toList();
    }
    /**
     * Returns the unlocked achievement models.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the unlocked achievement models
     * @throws Exception if the operation reports this exception
     */
    public List<Achievement> getUnlockedAchievementModels(
            UUID playerId
    ) throws Exception {
        return getAchievementModels(playerId)
                .stream()
                .filter(Achievement::isUnlocked)
                .toList();
    }
    /**
     * Returns the completed achievement models.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the completed achievement models
     * @throws Exception if the operation reports this exception
     */
    public List<Achievement> getCompletedAchievementModels(
            UUID playerId
    ) throws Exception {
        return getAchievementModels(playerId)
                .stream()
                .filter(Achievement::isCompleted)
                .toList();
    }

    /**
     * Returns the achievement model.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param achievementCode achievement code (<code>String</code>)
     * @return the achievement model
     * @throws Exception if the operation reports this exception
     */
    public Optional<Achievement> getAchievementModel(

            UUID playerId,
            String achievementCode

    ) throws Exception {

        AchievementCatalogue catalogue = getCatalogue();

        return achievementDAO

                .getProgress(
                        playerId,
                        achievementCode)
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


    // ACHIEVEMENT COLLECTOR

    // Calculates progress without writing it.


    /**
     * Calculates the collector progress.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>long</code> value
     * @throws Exception if the operation reports this exception
     */
    public long calculateCollectorProgress(
            UUID playerId
    ) throws Exception {

        Map<String, AchievementLevel> levels = new HashMap<>();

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


    // LEGACY DAO API
    // Preserved for existing services and tests.


    /**
     * Returns the player achievements.
     * Delegates to <code>achievementDAO.getPlayerAchievements</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the player achievements
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementDAO.AchievementProgress>
    getPlayerAchievements(UUID playerId) throws Exception {
        return achievementDAO
                .getPlayerAchievements(playerId);
    }

    /**
     * Returns the visible achievements.
     * Delegates to <code>achievementDAO.getVisibleAchievements</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the visible achievements
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementDAO.AchievementProgress>
    getVisibleAchievements(UUID playerId)
            throws Exception {
        return achievementDAO.getVisibleAchievements(playerId);
    }

    /**
     * Returns the unlocked achievements.
     * Delegates to <code>achievementDAO.getUnlockedAchievements</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the unlocked achievements
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementDAO.AchievementProgress>
    getUnlockedAchievements(UUID playerId) throws Exception {
        return achievementDAO
                .getUnlockedAchievements(playerId);
    }

    /**
     * Returns the completed achievements.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the completed achievements
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementDAO.AchievementProgress>
    getCompletedAchievements(UUID playerId)
            throws Exception {

        return getPlayerAchievements(playerId)
                .stream()
                .filter(AchievementDAO.AchievementProgress::isCompleted).toList();
    }

    // ACHIEVEMENT STATISTICS


    /**
     * Returns the completion percentage.
     * Delegates to <code>achievementDAO.getCompletionPercentage</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the completion percentage
     * @throws Exception if the operation reports this exception
     */
    public double getCompletionPercentage(
            UUID playerId
    ) throws Exception {
        return achievementDAO.getCompletionPercentage(playerId);
    }
    /**
     * Returns the mastery percentage.
     * Delegates to <code>achievementDAO.getMasteryPercentage</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the mastery percentage
     * @throws Exception if the operation reports this exception
     */
    public double getMasteryPercentage(
            UUID playerId
    ) throws Exception {
        return achievementDAO.getMasteryPercentage(playerId);
    }

    /**
     * Returns the milestone completion percentage.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the milestone completion percentage
     * @throws Exception if the operation reports this exception
     */
    public double getMilestoneCompletionPercentage(
            UUID playerId
    ) throws Exception {

        List<Achievement> achievements = getAchievementModels(playerId);

        long unlocked = achievements.stream()
                .mapToLong(
                        Achievement::getUnlockedMilestones)
                .sum();

        return 100.0 * unlocked / getCatalogue().getMilestoneCount();
    }

    // UNLOCK STATUS


    /**
     * Reports whether unlocked applies.
     * Delegates to <code>isUnlocked</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param type type (<code>AchievementType</code>)
     * @return whether unlocked applies
     * @throws Exception if the operation reports this exception
     */
    public boolean isUnlocked(
            UUID playerId,
            AchievementType type

    ) throws Exception {
        return isUnlocked(
                playerId,
                type.getCode()
        );
    }

    /**
     * Reports whether unlocked applies.
     * Delegates to <code>achievementDAO.isUnlocked</code>.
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
        return achievementDAO.isUnlocked(
                playerId,
                achievementCode
        );
    }
}