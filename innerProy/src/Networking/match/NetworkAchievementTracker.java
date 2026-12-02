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

    // ==============================
    // ATTRIBUTES
    // ==============================

    private final UUID matchId;

    private final MatchAchievementTracker tracker =
            new MatchAchievementTracker();

    private final Map<Integer, UUID> profiles;

    private final List<Integer> turnOrder;

    private final Set<String> availableRooms;

    private long sequence;

    private int currentRound;

    private int previousTurnIndex = -1;

    // ==============================
    // CONSTRUCTOR
    // ==============================

    public NetworkAchievementTracker(

            UUID matchId,

            MatchStarted initial,

            Map<Integer, UUID> profiles,

            List<Integer> turnOrder

    ) {

        this.matchId = Objects.requireNonNull(matchId);

        this.profiles = Map.copyOf(profiles);

        this.turnOrder = List.copyOf(turnOrder);

        this.availableRooms =
                Set.copyOf(initial.availableRooms());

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

                || !new HashSet<>(turnOrder)
                .equals(profiles.keySet())) {

            throw new IllegalArgumentException(
                    "Invalid player turn order."
            );
        }

        emit(initial);
    }

    // ==============================
    // CREATE FROM NETWORK MATCH
    // ==============================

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

        Map<Integer, UUID> profiles =
                new LinkedHashMap<>();

        Map<Integer, Player> gamePlayers =
                new HashMap<>();

        List<PlayerStart> players =
                new ArrayList<>();

        for (Player player : game.getPlayers()) {

            gamePlayers.put(
                    player.getPlayerID(),
                    player
            );
        }

        // CONVERT NETWORK PARTICIPANTS

        for (var participant :
                matchManager.getParticipants()) {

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

            Set<CardKey> startingHand =
                    new HashSet<>();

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

        // AVAILABLE ROOMS

        Set<String> rooms = new HashSet<>();

        for (Room room : game.getRooms()) {

            rooms.add(room.getName());
        }

        // AUTHORITATIVE SOLUTION

        Combination solution = toCombination(
                game.getSolutionCards()
        );

        // ACTUAL GAME TURN ORDER

        List<Integer> turnOrder =
                game.getRoundManager()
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

                turnOrder
        );
    }

    // ==============================
    // TURN TRACKING
    // ==============================

    public synchronized void recordTurn(
            int sessionId
    ) {

        UUID playerId = requireProfile(sessionId);

        int turnIndex = turnOrder.indexOf(sessionId);

        int nextRound = currentRound;

        if (previousTurnIndex == -1) {

            nextRound = 1;

        } else if (turnIndex <= previousTurnIndex) {

            nextRound++;
        }

        emit(new TurnStarted(

                playerId,

                nextRound
        ));

        currentRound = nextRound;

        previousTurnIndex = turnIndex;
    }

    // ==============================
    // DICE TRACKING
    // ==============================

    public synchronized void recordDiceRoll(

            int sessionId,

            int firstDie,

            int secondDie

    ) {

        emit(new DiceRolled(

                requireProfile(sessionId),

                firstDie,

                secondDie
        ));
    }

    // ==============================
    // MOVEMENT TRACKING
    // ==============================

    public synchronized void recordMovement(

            int sessionId,

            long tilesMoved,

            String previousRoom,

            String destinationRoom

    ) {

        UUID playerId =
                requireProfile(sessionId);

        if (destinationRoom != null

                && !availableRooms.contains(
                destinationRoom
        )) {

            throw new IllegalArgumentException(
                    "Unknown destination room."
            );
        }

        emit(new PlayerMoved(

                playerId,

                tilesMoved
        ));

        // Only record genuine room entries.

        if (destinationRoom != null

                && !Objects.equals(

                previousRoom,

                destinationRoom
        )) {

            emit(new RoomEntered(

                    playerId,

                    destinationRoom
            ));
        }
    }

    // ==============================
    // SUGGESTION TRACKING
    // ==============================

    public synchronized void recordSuggestion(

            int sessionId,

            String actor,

            String weapon,

            String room

    ) {

        emit(new SuggestionMade(

                requireProfile(sessionId),

                new Combination(
                        actor,
                        weapon,
                        room
                )
        ));
    }

    // ==============================
    // CARD REVELATION TRACKING
    // ==============================

    public synchronized void recordCardRevealed(

            int senderSessionId,

            int receiverSessionId,

            Card card

    ) {

        emit(new CardRevealed(

                requireProfile(senderSessionId),

                requireProfile(receiverSessionId),

                toCardKey(card)
        ));
    }

    // ==============================
    // ACCUSATION TRACKING
    // ==============================

    public synchronized void recordAccusation(

            int sessionId,

            String actor,

            String weapon,

            String room

    ) {

        emit(new AccusationMade(

                requireProfile(sessionId),

                new Combination(
                        actor,
                        weapon,
                        room
                )
        ));
    }

    // ==============================
    // COMPLETE VERIFIED MATCH
    // ==============================

    public synchronized
    MatchAchievementTracker.MatchSnapshot completeMatch(

            Integer winnerSessionId

    ) {

        UUID winnerId = winnerSessionId == null

                ? null

                : requireProfile(winnerSessionId);

        if (tracker.isCompleted()) {

            var completed =
                    tracker.requireCompletedSnapshot();

            if (!Objects.equals(

                    completed.winnerId(),

                    winnerId
            )) {

                throw new IllegalStateException(
                        "Conflicting match winner."
                );
            }

            return completed;
        }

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

            for (UUID playerId : profiles.values()) {

                var player = tracker
                        .getPlayerSnapshot(playerId)
                        .orElseThrow();

                if (player.incorrectAccusations() == 0) {

                    throw new IllegalStateException(
                            "Unsolved match has "
                                    + "remaining participants."
                    );
                }
            }
        }

        emit(new MatchCompleted(

                winnerId,

                currentRound
        ));

        return tracker.requireCompletedSnapshot();
    }

    // ==============================
    // CANCEL MATCH
    // ==============================

    public synchronized void cancelMatch(
            String reason
    ) {

        if (tracker.getState()
                == MatchAchievementTracker.State.IN_PROGRESS) {

            emit(new MatchCancelled(reason));
        }
    }

    // ==============================
    // EVENT GENERATION
    // ==============================

    private void emit(Payload payload) {

        AchievementEvent event =
                new AchievementEvent(

                        matchId,

                        sequence + 1,

                        payload
                );

        tracker.accept(event);

        sequence++;
    }

    // ==============================
    // PROFILE RESOLUTION
    // ==============================

    private UUID requireProfile(int sessionId) {

        UUID profile = profiles.get(sessionId);

        if (profile == null) {

            throw new IllegalArgumentException(
                    "Unknown session: " + sessionId
            );
        }

        return profile;
    }

    // ==============================
    // CONVERT MODEL CARD
    // ==============================

    private static CardKey toCardKey(Card card) {

        Objects.requireNonNull(card);

        return switch (card) {

            case Actor actor -> new CardKey(

                    CardType.ACTOR,

                    actor.getName()
            );

            case Weapon weapon -> new CardKey(

                    CardType.WEAPON,

                    weapon.getName()
            );

            case Room room -> new CardKey(

                    CardType.ROOM,

                    room.getName()
            );
        };
    }

    // ==============================
    // CONVERT GAME SOLUTION
    // ==============================

    private static Combination toCombination(
            List<Card> cards
    ) {

        String actor = null;
        String weapon = null;
        String room = null;

        for (Card card : cards) {

            switch (card) {

                case Actor value ->
                        actor = value.getName();

                case Weapon value ->
                        weapon = value.getName();

                case Room value ->
                        room = value.getName();
            }
        }

        return new Combination(

                actor,

                weapon,

                room
        );
    }

    // ==============================
    // GETTERS
    // ==============================

    public UUID getMatchId() {
        return matchId;
    }

    public synchronized int getCurrentRound() {
        return currentRound;
    }

    public synchronized long getSequence() {
        return sequence;
    }

    public synchronized MatchAchievementTracker.State
    getState() {

        return tracker.getState();
    }

    public synchronized Optional<
            MatchAchievementTracker.PlayerSnapshot
            > getPlayerSnapshot(int sessionId) {

        return tracker.getPlayerSnapshot(
                requireProfile(sessionId)
        );
    }

    public synchronized Optional<
            MatchAchievementTracker.MatchSnapshot
            > getCompletedSnapshot() {

        return tracker.getCompletedSnapshot();
    }
}