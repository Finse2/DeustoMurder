package mockClasses;

import Networking.match.NetworkAchievementTracker;

import achievements.MatchAchievementTracker;

import java.util.*;

import static achievements.AchievementEvent.*;

/**
 * Represents the network achievement tracker mock.
 */
public final class NetworkAchievementTrackerMock {

    /**
     * Entry point for <code>NetworkAchievementTrackerMock</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {

        System.out.println(
                "=== NETWORK ACHIEVEMENT TRACKER TEST ==="
        );

        UUID player = UUID.randomUUID();
        UUID opponent = UUID.randomUUID();

        NetworkAchievementTracker tracker =
                new NetworkAchievementTracker(

                        UUID.randomUUID(),

                        new MatchStarted(

                                player,

                                List.of(

                                        new PlayerStart(
                                                player,
                                                "Luka",
                                                Set.of()
                                        ),

                                        new PlayerStart(
                                                opponent,
                                                "David",
                                                Set.of()
                                        )
                                ),

                                new Combination(
                                        "Luka",
                                        "Teclado",
                                        "Library"
                                ),

                                Set.of(
                                        "Library",
                                        "Office"
                                ),

                                2
                        ),

                        Map.of(
                                10, player,
                                20, opponent
                        ),

                        List.of(10, 20)
                );

        // FIRST TURN

        tracker.recordTurn(10);

        check(

                tracker.getCurrentRound() == 1,

                "First round initialized"
        );

        tracker.recordDiceRoll(10, 6, 6);

        tracker.recordMovement(
                10, 12, null, "Library"
        );

        tracker.recordMovement(
                10, 1, "Library", "Library"
        );

        var snapshot = tracker
                .getPlayerSnapshot(10)
                .orElseThrow();

        check(

                snapshot.playerId().equals(player),

                "Session resolved to persistent profile"
        );

        check(

                snapshot.doubleSixes() == 1,

                "Dice result tracked"
        );

        check(

                snapshot.tilesMoved() == 13,

                "Movement tracked"
        );

        check(

                snapshot.roomVisits().get("Library") == 1,

                "Same-room movement not counted as entry"
        );

        // SECOND PLAYER

        tracker.recordTurn(20);

        check(

                tracker.getCurrentRound() == 1,

                "Opponent turn remains in first round"
        );

        tracker.recordDiceRoll(20, 1, 1);

        // NEXT ROUND

        tracker.recordTurn(10);

        check(

                tracker.getCurrentRound() == 2,

                "Round advances when turn order wraps"
        );

        tracker.recordDiceRoll(10, 6, 6);

        tracker.recordMovement(
                10, 5, "Library", "Office"
        );

        snapshot = tracker
                .getPlayerSnapshot(10)
                .orElseThrow();

        check(

                snapshot.doubleSixes() == 2,

                "Consecutive dice results tracked"
        );

        check(

                snapshot.distinctRoomsVisited() == 2,

                "Distinct room entries tracked"
        );

        // INVALID SESSION

        expectFailure(

                () -> tracker.recordDiceRoll(99, 6, 6),

                "Unknown session rejected"
        );

        // UNVERIFIED WINNER

        expectFailure(

                () -> tracker.completeMatch(10),

                "Unverified victory rejected"
        );

        // VERIFIED ACCUSATION

        tracker.recordAccusation(

                10,

                "Luka",

                "Teclado",

                "Library"
        );

        var completed = tracker.completeMatch(10);

        check(

                completed.isWinner(player),

                "Verified winner recorded"
        );

        check(

                completed.totalRounds() == 2,

                "Final round count preserved"
        );

        check(

                completed.visitedEveryRoom(player),

                "Room exploration achievement supported"
        );

        check(

                tracker.getState()
                        == MatchAchievementTracker.State.COMPLETED,

                "Tracker completed"
        );

        check(

                tracker.completeMatch(10).equals(completed),

                "Duplicate completion returns existing result"
        );

        expectFailure(

                () -> tracker.completeMatch(20),

                "Conflicting winner rejected"
        );

        tracker.cancelMatch("Game closed");

        check(

                tracker.getCompletedSnapshot().isPresent(),

                "Completed result survives game closure"
        );

        System.out.println(
                "\nALL NETWORK ACHIEVEMENT TRACKER TESTS PASSED"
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
                 | IllegalStateException expected) {

            System.out.println("[PASS] " + message);

            return;
        }

        throw new AssertionError(
                "[FAIL] " + message
        );
    }
}