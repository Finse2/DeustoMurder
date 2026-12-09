package mockClasses;

import achievements.*;

import java.util.*;

import static achievements.AchievementEvent.*;
import static achievements.AchievementType.*;
import static achievements.AchievementCatalogue.*;

/**
 * Represents the achievement evaluator mock.
 */
public final class AchievementEvaluatorMock {

    /** Player stored as <code>UUID</code>. */
    private static final UUID PLAYER =
            UUID.randomUUID();

    /** Opponent stored as <code>UUID</code>. */
    private static final UUID OPPONENT =
            UUID.randomUUID();

    /** Other opponent stored as <code>UUID</code>. */
    private static final UUID OTHER_OPPONENT =
            UUID.randomUUID();

    /** Solution stored as <code>Combination</code>. */
    private static final Combination SOLUTION =
            new Combination(
                    "Luka",
                    "Teclado",
                    "Library"
            );

    /** Evaluator stored as <code>AchievementEvaluator</code>. */
    private static final AchievementEvaluator evaluator =
            new AchievementEvaluator();

    /**
     * Entry point for <code>AchievementEvaluatorMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args)
            throws Exception {

        System.out.println(
                "=== ACHIEVEMENT EVALUATOR TEST ==="
        );

        testMatchEvaluation();

        testCareerEvaluation();

        testBrokenStreak();

        testAchievementCollector();

        testCatalogueCoverage();

        System.out.println(
                "\nALL ACHIEVEMENT EVALUATOR TESTS PASSED"
        );
    }

    // ==============================
    // MATCH EVALUATION
    // ==============================

    /**
     * Tests the match evaluation.
     */
    private static void testMatchEvaluation() {

        UUID matchId = UUID.randomUUID();

        MatchAchievementTracker tracker =
                new MatchAchievementTracker();

        List<Payload> events = List.of(

                new MatchStarted(

                        PLAYER,

                        List.of(

                                new PlayerStart(
                                        PLAYER,
                                        "Luka",
                                        Set.of(
                                                new CardKey(
                                                        CardType.ACTOR,
                                                        "David"
                                                ),

                                                new CardKey(
                                                        CardType.WEAPON,
                                                        "Tiza"
                                                ),

                                                new CardKey(
                                                        CardType.ROOM,
                                                        "Office"
                                                )
                                        )
                                ),

                                new PlayerStart(
                                        OPPONENT,
                                        "David",
                                        Set.of()
                                )
                        ),

                        SOLUTION,

                        Set.of("Library", "Office"),

                        2
                ),

                new TurnStarted(PLAYER, 1),

                new DiceRolled(PLAYER, 6, 6),

                new PlayerMoved(PLAYER, 10),

                new RoomEntered(PLAYER, "Library"),

                new SuggestionMade(PLAYER, SOLUTION),

                new AccusationMade(PLAYER, SOLUTION),

                new MatchCompleted(PLAYER, 1)
        );

        long sequence = 0;

        for (Payload payload : events) {

            tracker.accept(
                    new AchievementEvent(
                            matchId,
                            ++sequence,
                            payload
                    )
            );
        }

        var snapshot =
                tracker.requireCompletedSnapshot();

        Map<String, Long> progress =
                evaluator.evaluateMatch(snapshot, PLAYER);

        checkProgress(
                progress, WIN_GAMES, 1,
                "Victory progress"
        );

        checkProgress(
                progress, FIRST_ROUND_WIN, 1,
                "First-turn blind victory"
        );

        checkProgress(
                progress, WIN_WITHIN_5_TURNS, 1,
                "Speed Detective"
        );

        checkProgress(
                progress,
                WIN_WITH_NO_MORE_THAN_3_SUGGESTIONS,
                1,
                "Sharp Deduction"
        );

        checkProgress(
                progress, TOTAL_TILES_MOVES, 10,
                "Movement progress"
        );

        checkProgress(
                progress, ROLL_DOUBLE_SIXES, 1,
                "Double six progress"
        );

        checkProgress(
                progress, HOST_COMPLETED_GAMES, 1,
                "Host achievement"
        );

        checkProgress(
                progress, PLAY_MATCHES_WITH_A_FULL_LOBBY, 1,
                "Full lobby achievement"
        );

        checkProgress(
                progress, WIN_WITHOUT_REVEALING_ANY_CARDS, 1,
                "Silent Winner"
        );

        checkProgress(
                progress, MIND_READER, 1,
                "Mind Reader"
        );

        checkProgress(
                progress, ONE_ROOM_WONDER, 1,
                "One Room Wonder"
        );

        checkProgress(
                progress, THE_IMPOSTOR, 1,
                "The Impostor"
        );

        checkProgress(
                progress, PERFECTLY_BALANCED, 1,
                "Perfectly Balanced"
        );

        checkProgress(
                progress, SELF_INCRIMINATION, 1,
                "Self-incrimination"
        );

        check(
                progress.getOrDefault(
                        THE_ULTIMATE_BETRAYAL, 0L
                ) == 1,

                "The Ultimate Betrayal"
        );

        checkProgress(
                progress, TOTAL_COMPLETED_MATCHES, 1,
                "Completed match progress"
        );

        checkProgress(
                progress, TOTAL_FINAL_ACCUSATIONS, 1,
                "Final accusation progress"
        );

        check(
                !progress.containsKey(
                        ROLL_DOUBLE_ONES.getCode()
                ),

                "Unsatisfied condition not awarded"
        );

        Map<UUID, Map<String, Long>> all =
                evaluator.evaluateMatch(snapshot);

        check(all.size() == 2,
                "All participants evaluated");

        check(
                !all.get(OPPONENT)
                        .containsKey(WIN_GAMES.getCode()),

                "Defeated opponent receives no victory"
        );
    }

    // ==============================
    // CAREER EVALUATION
    // ==============================

    /**
     * Tests the career evaluation.
     */
    private static void testCareerEvaluation() {

        List<AchievementEvaluator.CareerMatch> history =
                new ArrayList<>();

        // Initial defeat.

        history.add(
                careerMatch(
                        OPPONENT,
                        false,
                        Set.of(OPPONENT, OTHER_OPPONENT)
                )
        );

        // Five consecutive blind victories.

        for (int i = 0; i < 5; i++) {

            history.add(
                    careerMatch(
                            PLAYER,
                            true,
                            Set.of(OPPONENT)
                    )
            );
        }

        Map<String, Long> progress =
                evaluator.evaluateCareer(
                        PLAYER, history
                );

        checkProgress(
                progress, CONSECUTIVE_WINS, 5,
                "Best winning streak"
        );

        checkProgress(
                progress, CONSECUTIVE_LOSSES, 1,
                "Best losing streak"
        );

        checkProgress(
                progress, DEFEAT_THE_SAME_OPPONENT, 5,
                "Recurring Rival"
        );

        checkProgress(
                progress, DEFEAT_THE_PREVIOUS_MATCH_WINNER, 1,
                "Revenge Victory"
        );

        checkProgress(
                progress, DISTINCT_OPPONENTS_PLAYED_AGAINST, 2,
                "Distinct opponents"
        );

        check(
                progress.get(LUCK_OF_THE_GODS) == 5L,
                "Luck of the Gods satisfied"
        );
    }

    // ==============================
    // BROKEN BLIND VICTORY STREAK
    // ==============================

    /**
     * Tests the broken streak.
     */
    private static void testBrokenStreak() {

        List<AchievementEvaluator.CareerMatch> history =
                List.of(

                        careerMatch(PLAYER, true),

                        careerMatch(PLAYER, true),

                        careerMatch(PLAYER, false),

                        careerMatch(PLAYER, true),

                        careerMatch(PLAYER, true)
                );

        Map<String, Long> progress =
                evaluator.evaluateCareer(
                        PLAYER, history
                );

        checkProgress(
                progress, CONSECUTIVE_WINS, 5,
                "Five ordinary consecutive victories"
        );

        check(
                progress.get(LUCK_OF_THE_GODS) == 2L,
                "Normal victory breaks blind streak"
        );

        // Duplicate match protection.

        try {

            evaluator.evaluateCareer(
                    PLAYER,
                    List.of(history.getFirst(), history.getFirst())
            );

            throw new AssertionError(
                    "Duplicate career match accepted"
            );

        } catch (IllegalArgumentException expected) {

            System.out.println(
                    "[PASS] Duplicate career match rejected"
            );
        }
    }

    // ==============================
    // ACHIEVEMENT COLLECTOR
    // ==============================

    /**
     * Tests the achievement collector.
     *
     * @throws Exception if the operation reports this exception
     */
    private static void testAchievementCollector()
            throws Exception {

        AchievementCatalogue catalogue =
                new AchievementCatalogue();

        Map<String, AchievementLevel> levels =
                new HashMap<>();

        // Two milestones.

        levels.put(
                WIN_GAMES.getCode(),
                AchievementLevel.GOLD
        );

        // Single-level achievement: one milestone.

        levels.put(
                LUCK_OF_THE_GODS,
                AchievementLevel.CHAMP
        );

        // Collector's own milestones must not count.

        levels.put(
                TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED
                        .getCode(),

                AchievementLevel.CHAMP
        );

        long milestones =
                evaluator.evaluateCollector(
                        catalogue, levels
                );

        check(milestones == 3,
                "Collector counts actual milestones");

        // Test full completion.

        for (AchievementCatalogue.Entry entry :
                catalogue.getAll()) {

            levels.put(
                    entry.code(),
                    entry.getHighestLevel()
            );
        }

        check(
                evaluator.evaluateCollector(
                        catalogue, levels
                ) == 160,

                "All 160 collectible milestones counted"
        );
    }

    // ==============================
    // CATALOGUE COVERAGE
    // ==============================

    /**
     * Tests the catalogue coverage.
     *
     * @throws Exception if the operation reports this exception
     */
    private static void testCatalogueCoverage()
            throws Exception {

        AchievementCatalogue catalogue =
                new AchievementCatalogue();

        Set<String> codes = new HashSet<>();

        for (AchievementType type :
                AchievementType.values()) {

            codes.add(type.getCode());
        }

        codes.add(ITS_BEEN_84_YEARS);
        codes.add(THE_ULTIMATE_BETRAYAL);
        codes.add(PROBABILITY_HAS_LEFT_THE_CHAT);
        codes.add(LUCK_OF_THE_GODS);

        check(
                catalogue.getAll().stream()
                        .allMatch(entry ->
                                codes.contains(entry.code())
                        ),

                "All catalogue identifiers recognized"
        );

        check(
                codes.size() == 44,
                "44 achievement families recognized"
        );
    }

    // ==============================
    // HELPERS
    // ==============================

    /**
     * Returns the result of the career match operation.
     * Delegates to <code>careerMatch</code>.
     *
     * @param winner winner (<code>UUID</code>)
     * @param blind blind (<code>boolean</code>)
     * @return the resulting <code>AchievementEvaluator.CareerMatch</code> value
     */
    private static AchievementEvaluator.CareerMatch
    careerMatch(UUID winner, boolean blind) {

        return careerMatch(
                winner,
                blind,
                Set.of(OPPONENT)
        );
    }

    /**
     * Returns the result of the career match operation.
     *
     * @param winner winner (<code>UUID</code>)
     * @param blind blind (<code>boolean</code>)
     * @param opponents opponents (<code>Set&lt;UUID&gt;</code>)
     * @return the resulting <code>AchievementEvaluator.CareerMatch</code> value
     */
    private static AchievementEvaluator.CareerMatch
    careerMatch(

            UUID winner,
            boolean blind,
            Set<UUID> opponents

    ) {

        return new AchievementEvaluator.CareerMatch(

                UUID.randomUUID(),

                PLAYER,

                winner,

                opponents,

                blind
        );
    }

    /**
     * Checks the progress.
     * Delegates to <code>check</code>.
     *
     * @param progress progress (<code>Map&lt;String, Long&gt;</code>)
     * @param type type (<code>AchievementType</code>)
     * @param expected expected (<code>long</code>)
     * @param message message (<code>String</code>)
     */
    private static void checkProgress(

            Map<String, Long> progress,

            AchievementType type,

            long expected,

            String message

    ) {

        check(

                progress.getOrDefault(
                        type.getCode(), 0L
                ) == expected,

                message
        );
    }

    /**
     * Checks the value or state handled by this method.
     *
     * @param condition condition (<code>boolean</code>)
     * @param message message (<code>String</code>)
     */
    private static void check(
            boolean condition,
            String message
    ) {

        if (!condition) {

            throw new AssertionError(
                    "[FAIL] " + message
            );
        }

        System.out.println(
                "[PASS] " + message
        );
    }
}