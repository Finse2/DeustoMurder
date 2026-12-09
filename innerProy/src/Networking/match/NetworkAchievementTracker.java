package Networking.match;

import achievements.AchievementEvent;
import achievements.MatchAchievementTracker;

import game.core.Game;

import model.Actor;
import model.Card;
import model.Player;
import model.Room;
import model.Weapon;

import java.util.*;

import static achievements.AchievementEvent.*;

/**
 * Represents the network achievement tracker.
 */
public final class NetworkAchievementTracker {

    /** Match ID stored as <code>UUID</code>. */
    private final UUID matchId;

    /** Tracker stored as <code>MatchAchievementTracker</code>. */
    private final MatchAchievementTracker tracker =
            new MatchAchievementTracker();

    /** Profiles stored as <code>Map&lt;Integer, UUID&gt;</code>. */
    private final Map<Integer, UUID> profiles;
    /** Turn order stored as <code>List&lt;Integer&gt;</code>. */
    private final List<Integer> turnOrder;
    /** Available rooms stored as <code>Set&lt;String&gt;</code>. */
    private final Set<String> availableRooms;

    /** Authoritative game stored as <code>Game</code>. */
    private final Game authoritativeGame;

    /** Sequence stored as <code>long</code>. */
    private long sequence;
    /** Current round stored as <code>int</code>. */
    private int currentRound;
    /** Previous turn index stored as <code>int</code>. */
    private int previousTurnIndex = -1;

    /**
     * Creates a new <code>NetworkAchievementTracker</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param initial initial (<code>MatchStarted</code>)
     * @param profiles profiles (<code>Map&lt;Integer, UUID&gt;</code>)
     * @param turnOrder turn order (<code>List&lt;Integer&gt;</code>)
     */
    public NetworkAchievementTracker(
            UUID matchId,
            MatchStarted initial,
            Map<Integer, UUID> profiles,
            List<Integer> turnOrder
    ) {
        this(
                matchId,
                initial,
                profiles,
                turnOrder,
                null
        );
    }

    /**
     * Creates a new <code>NetworkAchievementTracker</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param initial initial (<code>MatchStarted</code>)
     * @param profiles profiles (<code>Map&lt;Integer, UUID&gt;</code>)
     * @param turnOrder turn order (<code>List&lt;Integer&gt;</code>)
     * @param authoritativeGame authoritative game (<code>Game</code>)
     */
    private NetworkAchievementTracker(
            UUID matchId,
            MatchStarted initial,
            Map<Integer, UUID> profiles,
            List<Integer> turnOrder,
            Game authoritativeGame
    ) {
        this.matchId = Objects.requireNonNull(matchId);
        this.profiles = Map.copyOf(profiles);
        this.turnOrder = List.copyOf(turnOrder);
        this.availableRooms = Set.copyOf(initial.availableRooms());
        this.authoritativeGame = authoritativeGame;

        Set<UUID> expectedProfiles = new HashSet<>();

        for (PlayerStart player : initial.players()) {
            expectedProfiles.add(player.playerId());
        }

        if (profiles.size() != expectedProfiles.size()
                || !expectedProfiles.equals(
                new HashSet<>(profiles.values())
        )) {
            throw new IllegalArgumentException(
                    "Invalid session/profile mapping."
            );
        }

        if (turnOrder.size() != profiles.size()
                || !new HashSet<>(turnOrder).equals(profiles.keySet())) {
            throw new IllegalArgumentException(
                    "Invalid player turn order."
            );
        }

        emit(initial);
    }

    /**
     * Starts the value or state handled by this method.
     *
     * @param matchManager match manager (<code>NetworkMatchManager</code>)
     * @param game game (<code>Game</code>)
     * @param maximumPlayers maximum players (<code>int</code>)
     * @return the resulting <code>NetworkAchievementTracker</code> value
     */
    public static NetworkAchievementTracker start(
            NetworkMatchManager matchManager,
            Game game,
            int maximumPlayers
    ) {
        Objects.requireNonNull(matchManager);
        Objects.requireNonNull(game);

        if (!matchManager.isInProgress()) {
            throw new IllegalStateException(
                    "Network match has not started."
            );
        }

        if (!game.isInitialized() || game.isGameOver()) {
            throw new IllegalStateException(
                    "The authoritative game is not running."
            );
        }

        Map<Integer, UUID> profiles = new LinkedHashMap<>();
        Map<Integer, Player> gamePlayers = new HashMap<>();
        List<PlayerStart> players = new ArrayList<>();

        for (Player player : game.getPlayers()) {
            gamePlayers.put(
                    player.getPlayerID(),
                    player
            );
        }

        for (var participant : matchManager.getParticipants()) {

            Player player = gamePlayers.get(
                    participant.sessionId()
            );

            if (player == null) {
                throw new IllegalStateException(
                        "Missing game participant: "
                                + participant.sessionId()
                );
            }

            profiles.put(
                    participant.sessionId(),
                    participant.profileId()
            );

            Set<CardKey> startingHand = new HashSet<>();

            for (Card card : player.getCards()) {
                startingHand.add(toCardKey(card));
            }

            players.add(
                    new PlayerStart(
                            participant.profileId(),
                            participant.characterName(),
                            startingHand
                    )
            );
        }

        Set<String> rooms = new HashSet<>();

        for (Room room : game.getRooms()) {
            rooms.add(room.getName());
        }

        Combination solution = toCombination(
                game.getSolutionCards()
        );

        List<Integer> turnOrder = game.getRoundManager()
                .getPlayers()
                .stream()
                .map(Player::getPlayerID)
                .toList();

        MatchStarted initial = new MatchStarted(
                matchManager.getHostId(),
                players,
                solution,
                rooms,
                maximumPlayers
        );

        return new NetworkAchievementTracker(
                matchManager.getMatchId(),
                initial,
                profiles,
                turnOrder,
                game
        );
    }

    /**
     * Records the turn.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     */
    public synchronized void recordTurn(int sessionId) {
        UUID playerId = requireProfile(sessionId);

        int turnIndex = turnOrder.indexOf(sessionId);

        if (turnIndex < 0) {
            throw new IllegalArgumentException(
                    "Player is not part of the turn order."
            );
        }

        int nextRound = currentRound;

        if (previousTurnIndex == -1) {
            nextRound = 1;
        } else if (turnIndex <= previousTurnIndex) {
            nextRound++;
        }

        emit(
                new TurnStarted(
                        playerId,
                        nextRound
                )
        );

        currentRound = nextRound;
        previousTurnIndex = turnIndex;
    }

    /**
     * Records the dice roll.
     * Delegates to <code>emit</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     * @param firstDie first die (<code>int</code>)
     * @param secondDie second die (<code>int</code>)
     */
    public synchronized void recordDiceRoll(
            int sessionId,
            int firstDie,
            int secondDie
    ) {
        emit(
                new DiceRolled(
                        requireProfile(sessionId),
                        firstDie,
                        secondDie
                )
        );
    }

    /**
     * Records the movement.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     * @param tilesMoved tiles moved (<code>long</code>)
     * @param previousRoom previous room (<code>String</code>)
     * @param destinationRoom destination room (<code>String</code>)
     */
    public synchronized void recordMovement(
            int sessionId,
            long tilesMoved,
            String previousRoom,
            String destinationRoom
    ) {
        UUID playerId = requireProfile(sessionId);

        if (tilesMoved < 0) {
            throw new IllegalArgumentException(
                    "Movement distance cannot be negative."
            );
        }

        if (destinationRoom != null
                && !availableRooms.contains(destinationRoom)) {
            throw new IllegalArgumentException(
                    "Unknown destination room."
            );
        }

        emit(
                new PlayerMoved(
                        playerId,
                        tilesMoved
                )
        );

        if (destinationRoom != null
                && !Objects.equals(previousRoom, destinationRoom)) {

            emit(
                    new RoomEntered(
                            playerId,
                            destinationRoom
                    )
            );
        }
    }

    /**
     * Records the suggestion.
     * Delegates to <code>emit</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     * @param actor actor (<code>String</code>)
     * @param weapon weapon (<code>String</code>)
     * @param room room (<code>String</code>)
     */
    public synchronized void recordSuggestion(
            int sessionId,
            String actor,
            String weapon,
            String room
    ) {
        emit(
                new SuggestionMade(
                        requireProfile(sessionId),
                        new Combination(
                                actor,
                                weapon,
                                room
                        )
                )
        );
    }

    /**
     * Records the card revealed.
     * Execution is synchronized on the method's monitor.
     *
     * @param senderSessionId sender session ID (<code>int</code>)
     * @param receiverSessionId receiver session ID (<code>int</code>)
     * @param card card (<code>Card</code>)
     */
    public synchronized void recordCardRevealed(
            int senderSessionId,
            int receiverSessionId,
            Card card
    ) {
        if (senderSessionId == receiverSessionId) {
            throw new IllegalArgumentException(
                    "A player cannot reveal a card to themselves."
            );
        }

        emit(
                new CardRevealed(
                        requireProfile(senderSessionId),
                        requireProfile(receiverSessionId),
                        toCardKey(card)
                )
        );
    }

    /**
     * Records the accusation.
     * Delegates to <code>emit</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     * @param actor actor (<code>String</code>)
     * @param weapon weapon (<code>String</code>)
     * @param room room (<code>String</code>)
     */
    public synchronized void recordAccusation(
            int sessionId,
            String actor,
            String weapon,
            String room
    ) {
        emit(
                new AccusationMade(
                        requireProfile(sessionId),
                        new Combination(
                                actor,
                                weapon,
                                room
                        )
                )
        );
    }

    /**
     * Completes the match.
     * Execution is synchronized on the method's monitor.
     *
     * @param winnerSessionId winner session ID (<code>Integer</code>)
     * @return the resulting <code>MatchAchievementTracker.MatchSnapshot</code> value
     */
    public synchronized MatchAchievementTracker.MatchSnapshot completeMatch(
            Integer winnerSessionId
    ) {
        UUID winnerId = winnerSessionId == null
                ? null
                : requireProfile(winnerSessionId);

        if (tracker.isCompleted()) {
            var completed = tracker.requireCompletedSnapshot();

            if (!Objects.equals(completed.winnerId(), winnerId)) {
                throw new IllegalStateException(
                        "Conflicting match winner."
                );
            }

            return completed;
        }

        if (tracker.getState()
                != MatchAchievementTracker.State.IN_PROGRESS) {
            throw new IllegalStateException(
                    "There is no active achievement match."
            );
        }

        validateAuthoritativeResult(winnerSessionId);

        if (winnerId != null) {
            var winner = tracker
                    .getPlayerSnapshot(winnerId)
                    .orElseThrow();

            if (winner.correctAccusations() == 0) {
                throw new IllegalStateException(
                        "Winner has no verified correct accusation."
                );
            }
        } else {
            validateMatchWithoutWinner();
        }

        emit(
                new MatchCompleted(
                        winnerId,
                        currentRound
                )
        );

        return tracker.requireCompletedSnapshot();
    }

    /**
     * Validates the authoritative result.
     *
     * @param winnerSessionId winner session ID (<code>Integer</code>)
     */
    private void validateAuthoritativeResult(
            Integer winnerSessionId
    ) {
        if (authoritativeGame == null) {
            return;
        }

        if (!authoritativeGame.isGameOver()) {
            throw new IllegalStateException(
                    "The authoritative game has not finished."
            );
        }

        Player winner = authoritativeGame.getWinner();

        Integer actualWinnerSessionId = winner == null
                ? null
                : winner.getPlayerID();

        if (!Objects.equals(
                actualWinnerSessionId,
                winnerSessionId
        )) {
            throw new IllegalStateException(
                    "Winner does not match the authoritative game."
            );
        }

        if (winner != null && winner.isEliminated()) {
            throw new IllegalStateException(
                    "An eliminated player cannot win the match."
            );
        }
    }

    /**
     * Validates the match without winner.
     */
    private void validateMatchWithoutWinner() {
        if (authoritativeGame != null) {

            if (authoritativeGame.getActivePlayerCount() != 0) {
                throw new IllegalStateException(
                        "Unsolved match has remaining active participants."
                );
            }

            return;
        }

        // Compatibility with standalone achievement tests.

        for (UUID playerId : profiles.values()) {
            var player = tracker
                    .getPlayerSnapshot(playerId)
                    .orElseThrow();

            if (player.incorrectAccusations() == 0) {
                throw new IllegalStateException(
                        "Unsolved match has remaining participants."
                );
            }
        }
    }

    /**
     * Cancels the match.
     * Execution is synchronized on the method's monitor.
     *
     * @param reason reason (<code>String</code>)
     */
    public synchronized void cancelMatch(String reason) {
        if (tracker.getState()
                == MatchAchievementTracker.State.IN_PROGRESS) {

            String cancellationReason =
                    reason == null || reason.isBlank()
                            ? "Match cancelled."
                            : reason;

            emit(
                    new MatchCancelled(
                            cancellationReason
                    )
            );
        }
    }

    /**
     * Performs the emit operation.
     *
     * @param payload payload (<code>Payload</code>)
     */
    private void emit(Payload payload) {
        AchievementEvent event = new AchievementEvent(
                matchId,
                sequence + 1,
                payload
        );

        tracker.accept(event);

        sequence++;
    }

    /**
     * Returns the result of the require profile operation.
     *
     * @param sessionId session ID (<code>int</code>)
     * @return the resulting <code>UUID</code> value
     */
    private UUID requireProfile(int sessionId) {
        UUID profile = profiles.get(sessionId);

        if (profile == null) {
            throw new IllegalArgumentException(
                    "Unknown session: " + sessionId
            );
        }

        return profile;
    }

    /**
     * Converts this value to card key.
     *
     * @param card card (<code>Card</code>)
     * @return the resulting <code>CardKey</code> value
     */
    private static CardKey toCardKey(Card card) {
        Objects.requireNonNull(card);

        return switch (card) {
            case Actor actor ->
                    new CardKey(
                            CardType.ACTOR,
                            actor.getName()
                    );

            case Weapon weapon ->
                    new CardKey(
                            CardType.WEAPON,
                            weapon.getName()
                    );

            case Room room ->
                    new CardKey(
                            CardType.ROOM,
                            room.getName()
                    );
        };
    }

    /**
     * Converts this value to combination.
     *
     * @param cards cards (<code>List&lt;Card&gt;</code>)
     * @return the resulting <code>Combination</code> value
     */
    private static Combination toCombination(List<Card> cards) {
        Objects.requireNonNull(cards);

        if (cards.size() != 3) {
            throw new IllegalArgumentException(
                    "The solution must contain exactly three cards."
            );
        }

        String actor = null;
        String weapon = null;
        String room = null;

        for (Card card : cards) {
            Objects.requireNonNull(card);

            switch (card) {
                case Actor value -> {
                    if (actor != null) {
                        throw new IllegalArgumentException(
                                "Duplicate actor in solution."
                        );
                    }

                    actor = value.getName();
                }

                case Weapon value -> {
                    if (weapon != null) {
                        throw new IllegalArgumentException(
                                "Duplicate weapon in solution."
                        );
                    }

                    weapon = value.getName();
                }

                case Room value -> {
                    if (room != null) {
                        throw new IllegalArgumentException(
                                "Duplicate room in solution."
                        );
                    }

                    room = value.getName();
                }
            }
        }

        if (actor == null || weapon == null || room == null) {
            throw new IllegalArgumentException(
                    "Incomplete solution."
            );
        }

        return new Combination(
                actor,
                weapon,
                room
        );
    }

    /**
     * Returns the match ID.
     * Reads <code>matchId</code>.
     *
     * @return the match ID
     */
    public UUID getMatchId() {
        return matchId;
    }

    /**
     * Returns the current round.
     * Reads <code>currentRound</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the current round
     */
    public synchronized int getCurrentRound() {
        return currentRound;
    }

    /**
     * Returns the sequence.
     * Reads <code>sequence</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the sequence
     */
    public synchronized long getSequence() {
        return sequence;
    }

    /**
     * Returns the state.
     * Delegates to <code>tracker.getState</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the state
     */
    public synchronized MatchAchievementTracker.State getState() {
        return tracker.getState();
    }

    /**
     * Returns the player snapshot.
     * Delegates to <code>tracker.getPlayerSnapshot</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     * @return the player snapshot
     */
    public synchronized Optional<MatchAchievementTracker.PlayerSnapshot>
    getPlayerSnapshot(int sessionId) {

        return tracker.getPlayerSnapshot(
                requireProfile(sessionId)
        );
    }

    /**
     * Returns the completed snapshot.
     * Delegates to <code>tracker.getCompletedSnapshot</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the completed snapshot
     */
    public synchronized Optional<MatchAchievementTracker.MatchSnapshot>
    getCompletedSnapshot() {

        return tracker.getCompletedSnapshot();
    }
}