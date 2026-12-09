package mockClasses;

import achievements.AchievementEvent;

import java.util.UUID;

import static achievements.AchievementEvent.*;

/**
 * Represents the achievement event mock.
 */
public final class AchievementEventMock {

    /**
     * Entry point for <code>AchievementEventMock</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {

        System.out.println(
                "=== ACHIEVEMENT EVENT TEST ==="
        );

        UUID playerId = UUID.randomUUID();
        UUID matchId = UUID.randomUUID();

        // TEST 1: DOUBLE SIXES

        DiceRolled sixes = new DiceRolled(
                playerId, 6, 6
        );

        check(sixes.isDouble(), "Double detected");
        check(sixes.isDoubleSix(), "Double six detected");
        check(sixes.total() == 12, "Dice total");

        // TEST 2: DOUBLE ONES

        DiceRolled ones = new DiceRolled(
                playerId, 1, 1
        );

        check(ones.isDoubleOne(), "Double one detected");
        check(ones.total() == 2, "Minimum dice total");

        // TEST 3: TOTAL SEVEN

        DiceRolled seven = new DiceRolled(
                playerId, 3, 4
        );

        check(seven.total() == 7, "Seven detected");
        check(!seven.isDouble(), "Non-double detected");

        // TEST 4: ACCUSATION ACCURACY

        Combination solution = new Combination(
                "Garaizar", "Teclado", "Library"
        );

        Combination partial = new Combination(
                "Garaizar", "Teclado", "Office"
        );

        Combination wrong = new Combination(
                "Luka", "Tiza", "Office"
        );

        check(solution.countMatches(solution) == 3,
                "Correct accusation");

        check(partial.countMatches(solution) == 2,
                "Two correct cards");

        check(wrong.countMatches(solution) == 0,
                "All cards incorrect");

        check(solution.getCards().size() == 3,
                "Combination card conversion");

        // TEST 5: EVENT IDENTITY

        AchievementEvent event = new AchievementEvent(
                matchId,
                1,
                sixes
        );

        check(event.matchId().equals(matchId),
                "Match identity preserved");

        check(event.sequence() == 1,
                "Event sequence preserved");

        check(event.getType() == Type.DICE_ROLLED,
                "Correct event type");

        // TEST 6: MATCH WITHOUT WINNER

        MatchCompleted completed =
                new MatchCompleted(null, 35);

        check(!completed.hasWinner(),
                "Match without winner supported");

        // TEST 7: INVALID DATA

        expectFailure(
                () -> new DiceRolled(playerId, 7, 2),
                "Invalid dice rejected"
        );

        expectFailure(
                () -> new PlayerMoved(playerId, -1),
                "Negative movement rejected"
        );

        expectFailure(
                () -> new AchievementEvent(
                        matchId, 0, sixes
                ),
                "Invalid sequence rejected"
        );

        expectFailure(
                () -> new CardRevealed(
                        playerId,
                        playerId,
                        new CardKey(
                                CardType.WEAPON, "Tiza"
                        )
                ),
                "Self-reveal rejected"
        );

        System.out.println(
                "\nALL ACHIEVEMENT EVENT TESTS PASSED"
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
            throw new AssertionError("[FAIL] " + message);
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

        } catch (IllegalArgumentException e) {

            System.out.println("[PASS] " + message);
            return;
        }

        throw new AssertionError("[FAIL] " + message);
    }
}