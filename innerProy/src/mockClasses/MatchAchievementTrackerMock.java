package mockClasses;

import achievements.AchievementEvent;
import achievements.MatchAchievementTracker;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static achievements.AchievementEvent.*;

public final class MatchAchievementTrackerMock {

    private static final UUID PLAYER =
            UUID.randomUUID();

    private static final UUID OPPONENT =
            UUID.randomUUID();

    private static final Combination SOLUTION =
            new Combination(
                    "Garaizar",
                    "Teclado",
                    "Library"
            );

    private static final Combination SUGGESTION =
            new Combination(
                    "Luka",
                    "Tiza",
                    "Office"
            );

    private final UUID matchId =
            UUID.randomUUID();

    private final MatchAchievementTracker tracker =
            new MatchAchievementTracker();

    private long sequence;

    public static void main(String[] args) {

        System.out.println(
                "=== MATCH ACHIEVEMENT TRACKER TEST ==="
        );

        new MatchAchievementTrackerMock()
                .testCompletedMatch();

        new MatchAchievementTrackerMock()
                .testBlindVictory();

        new MatchAchievementTrackerMock()
                .testCancelledMatch();

        new MatchAchievementTrackerMock()
                .testUnsolvedMatch();

        System.out.println(
                "\nALL MATCH ACHIEVEMENT TRACKER TESTS PASSED"
        );
    }

    // ==============================
    // TEST COMPLETED MATCH
    // ==============================

    private void testCompletedMatch() {

        startMatch();

        check(
                tracker.getState()
                        == MatchAchievementTracker.State.IN_PROGRESS,
                "Match started"
        );

        // FIRST TURN

        emit(new TurnStarted(PLAYER, 1));

        AchievementEvent diceEvent =
                emit(new DiceRolled(PLAYER, 6, 6));

        check(
                !tracker.accept(diceEvent),
                "Duplicate event ignored"
        );

        expectFailure(
                () -> tracker.accept(
                        new AchievementEvent(
                                matchId,
                                diceEvent.sequence(),
                                new DiceRolled(PLAYER, 1, 1)
                        )
                ),
                "Conflicting duplicate rejected"
        );

        emit(new PlayerMoved(PLAYER, 12));

        emit(new RoomEntered(PLAYER, "Office"));

        emit(new SuggestionMade(PLAYER, SUGGESTION));

        // OPPONENT TURN

        emit(new TurnStarted(OPPONENT, 1));

        emit(new SuggestionMade(
                OPPONENT,
                SUGGESTION
        ));

        emit(new CardRevealed(
                PLAYER,
                OPPONENT,
                new CardKey(CardType.WEAPON, "Tiza")
        ));

        // SECOND TURN

        emit(new TurnStarted(PLAYER, 2));

        emit(new DiceRolled(PLAYER, 6, 6));

        emit(new PlayerMoved(PLAYER, 8));

        emit(new RoomEntered(PLAYER, "Library"));

        emit(new SuggestionMade(PLAYER, SUGGESTION));

        // THIRD TURN

        emit(new TurnStarted(OPPONENT, 2));

        emit(new TurnStarted(PLAYER, 3));

        emit(new DiceRolled(PLAYER, 6, 6));

        emit(new SuggestionMade(PLAYER, SUGGESTION));

        var player = tracker
                .getPlayerSnapshot(PLAYER)
                .orElseThrow();

        check(player.doubleSixes() == 3,
                "Three double sixes tracked");

        check(player.tripleDoubleSixes(),
                "Probability Has Left the Chat condition");

        check(player.diceRolls() == 3,
                "Duplicate roll not counted");

        check(player.tilesMoved() == 20,
                "Cumulative movement");

        check(player.distinctRoomsVisited() == 2,
                "Distinct rooms tracked");

        check(player.suggestionsMade() == 3,
                "Suggestion count");

        check(player.hasRepeatedSuggestion(),
                "Broken Record condition");

        check(player.selfIncriminations() == 3,
                "Self-incrimination count");

        check(player.worstSuggestions() == 3,
                "Worst Suggestion condition");

        check(player.cardsRevealed() == 1,
                "Cards revealed");

        check(player.hasBalancedStartingHand(),
                "Perfectly Balanced condition");

        var opponent = tracker
                .getPlayerSnapshot(OPPONENT)
                .orElseThrow();

        check(opponent.copiedSuggestions() == 1,
                "The Parrot condition");

        check(opponent.cluesReceived() == 1,
                "Received clues tracked");

        check(player.suspectedBy().contains(OPPONENT),
                "Distinct suspecting opponent tracked");

        // TEST CONSECUTIVE SEVENS

        for (int round = 4; round <= 6; round++) {

            emit(new TurnStarted(OPPONENT, round - 1));

            emit(new TurnStarted(PLAYER, round));

            emit(new DiceRolled(PLAYER, 3, 4));
        }

        player = tracker
                .getPlayerSnapshot(PLAYER)
                .orElseThrow();

        check(player.sevenStreaks() == 1,
                "Three consecutive sevens");

        check(player.tripleDoubleSixes(),
                "Earned condition survives streak reset");

        // FINAL ACCUSATION

        emit(new AccusationMade(PLAYER, SOLUTION));

        emit(new MatchCompleted(PLAYER, 6));

        var result = tracker.requireCompletedSnapshot();

        check(tracker.isCompleted(),
                "Match completed");

        check(result.isWinner(PLAYER),
                "Winner recorded");

        check(result.isHost(PLAYER),
                "Host recorded");

        check(result.isFullLobby(),
                "Full lobby detected");

        check(result.visitedEveryRoom(PLAYER),
                "Every room visited");

        check(result.requirePlayer(PLAYER)
                        .correctAccusations() == 1,
                "Correct final accusation");

        check(result.requirePlayer(PLAYER)
                        .winningAccusationTurn() == 6,
                "Winning turn recorded");

        check(!result.isFirstTurnBlindVictory(PLAYER),
                "Later-turn victory not considered blind victory");

        check(result.getOpponents(PLAYER)
                        .equals(Set.of(OPPONENT)),
                "Opponent identities preserved");

        expectFailure(
                () -> emit(new DiceRolled(PLAYER, 6, 6)),
                "Completed match rejects new events"
        );
    }

    // ==============================
    // TEST FIRST-TURN BLIND VICTORY
    // ==============================

    private void testBlindVictory() {

        startMatch();

        emit(new TurnStarted(PLAYER, 1));

        emit(new SuggestionMade(PLAYER, SOLUTION));

        emit(new AccusationMade(PLAYER, SOLUTION));

        emit(new MatchCompleted(PLAYER, 1));

        var result = tracker.requireCompletedSnapshot();

        check(result.isFirstTurnBlindVictory(PLAYER),
                "First-turn blind victory detected");

        check(result.requirePlayer(PLAYER)
                        .firstSuggestionCorrect(),
                "Mind Reader condition");
    }

    // ==============================
    // TEST CANCELLED MATCH
    // ==============================

    private void testCancelledMatch() {

        startMatch();

        emit(new TurnStarted(PLAYER, 1));

        emit(new DiceRolled(PLAYER, 6, 6));

        emit(new MatchCancelled(
                "Host disconnected"
        ));

        check(tracker.isCancelled(),
                "Cancellation detected");

        check(tracker.getCompletedSnapshot().isEmpty(),
                "Cancelled match produces no result");

        check(tracker.getPlayerSnapshot(PLAYER).isEmpty(),
                "Cancelled player progress discarded");
    }

    // ==============================
    // TEST UNSOLVED MATCH
    // ==============================

    private void testUnsolvedMatch() {

        startMatch();

        emit(new TurnStarted(PLAYER, 1));

        emit(new AccusationMade(
                PLAYER,
                new Combination(
                        "Garaizar",
                        "Teclado",
                        "Office"
                )
        ));

        emit(new TurnStarted(OPPONENT, 1));

        emit(new AccusationMade(
                OPPONENT,
                new Combination(
                        "Luka",
                        "Tiza",
                        "Office"
                )
        ));

        emit(new MatchCompleted(null, 1));

        var result = tracker.requireCompletedSnapshot();

        check(!result.hasWinner(),
                "No winner supported");

        check(result.everyoneAccusedIncorrectly(),
                "The Unsolved Case condition");

        check(result.requirePlayer(PLAYER)
                        .twoCorrectAccusations() == 1,
                "Two Out of Three condition");

        check(result.requirePlayer(OPPONENT)
                        .allWrongAccusations() == 1,
                "Wrong Universe condition");

        check(result.requirePlayer(PLAYER)
                        .firstTurnWrongAccusation(),
                "First-turn incorrect accusation");
    }

    // ==============================
    // MATCH FIXTURE
    // ==============================

    private void startMatch() {

        emit(new MatchStarted(

                PLAYER,

                List.of(

                        new PlayerStart(
                                PLAYER,
                                "Luka",
                                Set.of(

                                        new CardKey(
                                                CardType.ACTOR,
                                                "Luka"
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
                                Set.of(
                                        new CardKey(
                                                CardType.WEAPON,
                                                "Cable"
                                        )
                                )
                        )
                ),

                SOLUTION,

                Set.of("Library", "Office"),

                2
        ));
    }

    // ==============================
    // HELPERS
    // ==============================

    private AchievementEvent emit(Payload payload) {

        AchievementEvent event =
                new AchievementEvent(
                        matchId,
                        sequence + 1,
                        payload
                );

        tracker.accept(event);

        sequence++;

        return event;
    }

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