package mockClasses;

import achievements.*;

import java.util.*;

import static achievements.AchievementEvent.*;
import static achievements.AchievementType.*;

/**
 * Represents the achievement manager mock.
 */
public final class AchievementManagerMock {

    /**
     * Entry point for <code>AchievementManagerMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args)
            throws Exception {

        System.out.println(
                "=== ACHIEVEMENT MANAGER TEST ==="
        );

        AchievementManager manager =
                new AchievementManager();

        UUID playerId = UUID.randomUUID();

        UUID opponentId = UUID.randomUUID();

        UUID matchId = UUID.randomUUID();

        Combination solution = new Combination(

                "Luka",

                "Teclado",

                "Library"
        );

        MatchAchievementTracker tracker =
                new MatchAchievementTracker();

        // ==============================
        // CREATE MATCH
        // ==============================

        List<Payload> events = List.of(

                new MatchStarted(

                        playerId,

                        List.of(

                                new PlayerStart(
                                        playerId,
                                        "Luka",
                                        Set.of()
                                ),

                                new PlayerStart(
                                        opponentId,
                                        "David",
                                        Set.of()
                                )
                        ),

                        solution,

                        Set.of("Library", "Office"),

                        2
                ),

                new TurnStarted(playerId, 1),

                new DiceRolled(playerId, 6, 6),

                new PlayerMoved(playerId, 12),

                new RoomEntered(playerId, "Library"),

                new AccusationMade(playerId, solution),

                new MatchCompleted(playerId, 1)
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

        // ==============================
        // CREATE CAREER HISTORY
        // ==============================

        var careerMatch =
                AchievementEvaluator.CareerMatch.from(

                        snapshot,

                        playerId
                );

        // ==============================
        // GENERATE MATCH PLAN
        // ==============================

        var plan = manager.planCompletedMatch(

                snapshot,

                playerId,

                List.of(careerMatch)
        );

        check(

                plan.matchId().equals(matchId),

                "Match identity preserved"
        );

        check(

                plan.playerId().equals(playerId),

                "Player identity preserved"
        );

        // ==============================
        // INCREMENTAL PROGRESSION
        // ==============================

        check(

                plan.incrementalProgress()
                        .getOrDefault(
                                ROLL_DOUBLE_SIXES.getCode(),
                                0L
                        ) == 1,

                "Double six incremental progress"
        );

        check(

                plan.incrementalProgress()
                        .getOrDefault(
                                TOTAL_TILES_MOVES.getCode(),
                                0L
                        ) == 12,

                "Movement incremental progress"
        );

        // ==============================
        // DUPLICATE PROGRESS PREVENTION
        // ==============================

        check(

                !plan.incrementalProgress()
                        .containsKey(WIN_GAMES.getCode()),

                "Victory delegated to statistics"
        );

        check(

                !plan.incrementalProgress()
                        .containsKey(
                                TOTAL_COMPLETED_MATCHES.getCode()
                        ),

                "Completed matches delegated to statistics"
        );

        check(

                !plan.incrementalProgress()
                        .containsKey(
                                TOTAL_FINAL_ACCUSATIONS.getCode()
                        ),

                "Accusations delegated to statistics"
        );

        check(

                !plan.absoluteProgress()
                        .containsKey(
                                CONSECUTIVE_WINS.getCode()
                        ),

                "Winning streak delegated to statistics"
        );

        // ==============================
        // CAREER PROGRESSION
        // ==============================

        check(

                plan.absoluteProgress()
                        .getOrDefault(
                                AchievementCatalogue.LUCK_OF_THE_GODS,
                                0L
                        ) == 1,

                "Blind victory streak calculated"
        );

        check(

                plan.absoluteProgress()
                        .getOrDefault(
                                DISTINCT_OPPONENTS_PLAYED_AGAINST
                                        .getCode(),
                                0L
                        ) == 1,

                "Distinct opponent progression"
        );

        check(

                Collections.disjoint(

                        plan.incrementalProgress().keySet(),

                        plan.absoluteProgress().keySet()
                ),

                "Progression modes do not overlap"
        );

        // ==============================
        // PROGRESSION MODE VALIDATION
        // ==============================

        check(

                manager.requiresAbsoluteProgress(
                        WIN_GAMES.getCode()
                ),

                "Statistics achievement requires absolute progress"
        );

        check(

                manager.requiresAbsoluteProgress(
                        AchievementCatalogue.LUCK_OF_THE_GODS
                ),

                "Blind streak requires absolute progress"
        );

        check(

                !manager.requiresAbsoluteProgress(
                        ROLL_DOUBLE_SIXES.getCode()
                ),

                "Dice achievement supports increments"
        );

        // ==============================
        // CATALOGUE
        // ==============================

        check(

                manager.getCatalogue()
                        .getFamilyCount() == 44,

                "All achievement families available"
        );

        check(

                manager.getCatalogue()
                        .getMilestoneCount() == 164,

                "All achievement milestones available"
        );

        // ==============================
        // INVALID CAREER HISTORY
        // ==============================

        expectFailure(

                () -> manager.planCompletedMatch(

                        snapshot,

                        playerId,

                        List.of()
                ),

                "Missing current career match rejected"
        );

        expectFailure(

                () -> manager.planCompletedMatch(

                        snapshot,

                        playerId,

                        List.of(careerMatch, careerMatch)
                ),

                "Duplicate career match rejected"
        );

        System.out.println(
                "\nALL ACHIEVEMENT MANAGER TESTS PASSED"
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

        System.out.println("[PASS] " + message);
    }

    /**
     * Performs the expect failure operation.
     *
     * @param action action (<code>Runnable</code>)
     * @param message message (<code>String</code>)
     */
    private static void expectFailure(

            Runnable action,

            String message

    ) {

        try {

            action.run();

        } catch (IllegalArgumentException
                 | IllegalStateException e) {

            System.out.println("[PASS] " + message);

            return;
        }

        throw new AssertionError(
                "[FAIL] " + message
        );
    }
}