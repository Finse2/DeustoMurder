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

public final class NetworkAchievementTracker {

    private final UUID matchId;

    private final MatchAchievementTracker tracker =
            new MatchAchievementTracker();

    private final Map<Integer, UUID> profiles;
    private final List<Integer> turnOrder;
    private final Set<String> availableRooms;

    private final Game authoritativeGame;

    private long sequence;
    private int currentRound;
    private int previousTurnIndex = -1;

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

    private void emit(Payload payload) {
        AchievementEvent event = new AchievementEvent(
                matchId,
                sequence + 1,
                payload
        );

        tracker.accept(event);

        sequence++;
    }

    private UUID requireProfile(int sessionId) {
        UUID profile = profiles.get(sessionId);

        if (profile == null) {
            throw new IllegalArgumentException(
                    "Unknown session: " + sessionId
            );
        }

        return profile;
    }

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

    public UUID getMatchId() {
        return matchId;
    }

    public synchronized int getCurrentRound() {
        return currentRound;
    }

    public synchronized long getSequence() {
        return sequence;
    }

    public synchronized MatchAchievementTracker.State getState() {
        return tracker.getState();
    }

    public synchronized Optional<MatchAchievementTracker.PlayerSnapshot>
    getPlayerSnapshot(int sessionId) {

        return tracker.getPlayerSnapshot(
                requireProfile(sessionId)
        );
    }

    public synchronized Optional<MatchAchievementTracker.MatchSnapshot>
    getCompletedSnapshot() {

        return tracker.getCompletedSnapshot();
    }
}