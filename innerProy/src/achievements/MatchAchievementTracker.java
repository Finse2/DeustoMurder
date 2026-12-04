package achievements;

import java.util.*;

import static achievements.AchievementEvent.*;

public final class MatchAchievementTracker {

    // ==============================
    // MATCH STATE
    // ==============================

    public enum State {

        IDLE,
        IN_PROGRESS,
        COMPLETED,
        CANCELLED
    }

    // ==============================
    // IMMUTABLE PLAYER SNAPSHOT
    // ==============================

    public record PlayerSnapshot(

            UUID playerId,
            String character,
            Set<CardKey> startingHand,

            long turnsPlayed,
            long diceRolls,
            long tilesMoved,

            long doubleSixes,
            long doubleOnes,
            long sevenStreaks,

            boolean tripleDoubleSixes,

            Map<String, Long> roomVisits,

            long suggestionsMade,
            boolean firstSuggestionCorrect,
            long maximumRepeatedSuggestion,

            long selfIncriminations,
            long worstSuggestions,
            long copiedSuggestions,

            Set<UUID> suspectedBy,

            long cardsRevealed,
            long cluesReceived,

            long correctAccusations,
            long incorrectAccusations,
            long twoCorrectAccusations,
            long allWrongAccusations,

            boolean firstTurnWrongAccusation,
            boolean firstTurnBlindCorrectAccusation,
            boolean ultimateBetrayal,

            long winningAccusationTurn

    ) {

        public PlayerSnapshot {

            startingHand = Set.copyOf(startingHand);
            roomVisits = Map.copyOf(roomVisits);
            suspectedBy = Set.copyOf(suspectedBy);
        }

        public long totalAccusations() {

            return correctAccusations
                    + incorrectAccusations;
        }

        public int distinctRoomsVisited() {
            return roomVisits.size();
        }

        public long maximumRoomVisits() {

            return roomVisits.values()
                    .stream()
                    .mapToLong(Long::longValue)
                    .max()
                    .orElse(0);
        }

        public long countStartingCards(CardType type) {

            return startingHand.stream()
                    .filter(card -> card.type() == type)
                    .count();
        }

        public boolean hasBalancedStartingHand() {

            return startingHand.size() == 3

                    && countStartingCards(CardType.ACTOR) == 1

                    && countStartingCards(CardType.WEAPON) == 1

                    && countStartingCards(CardType.ROOM) == 1;
        }

        public boolean hasNoStartingSuspects() {

            return countStartingCards(CardType.ACTOR) == 0;
        }

        public boolean hasTripleSnakeEyes() {
            return doubleOnes >= 3;
        }

        public boolean hasRepeatedSuggestion() {
            return maximumRepeatedSuggestion >= 3;
        }
    }

    // ==============================
    // IMMUTABLE MATCH SNAPSHOT
    // ==============================

    public record MatchSnapshot(

            UUID matchId,
            UUID hostId,
            UUID winnerId,

            int totalRounds,
            int maximumPlayers,

            Set<String> availableRooms,

            Map<UUID, PlayerSnapshot> players

    ) {

        public MatchSnapshot {

            availableRooms = Set.copyOf(availableRooms);
            players = Map.copyOf(players);
        }

        public boolean hasWinner() {
            return winnerId != null;
        }

        public boolean isWinner(UUID playerId) {

            return Objects.equals(winnerId, playerId);
        }

        public boolean isHost(UUID playerId) {

            return hostId.equals(playerId);
        }

        public boolean isFullLobby() {

            return players.size() == maximumPlayers;
        }

        public boolean everyoneAccusedIncorrectly() {

            return !hasWinner()

                    && players.values().stream()
                    .allMatch(player ->
                            player.incorrectAccusations() > 0
                    );
        }

        public PlayerSnapshot requirePlayer(UUID playerId) {

            PlayerSnapshot player = players.get(playerId);

            if (player == null) {

                throw new IllegalArgumentException(
                        "Unknown match participant: " + playerId
                );
            }

            return player;
        }

        public boolean visitedEveryRoom(UUID playerId) {

            return requirePlayer(playerId)
                    .roomVisits()
                    .keySet()
                    .containsAll(availableRooms);
        }

        public boolean isFirstTurnBlindVictory(UUID playerId) {

            return isWinner(playerId)

                    && requirePlayer(playerId)
                    .firstTurnBlindCorrectAccusation();
        }

        public Set<UUID> getOpponents(UUID playerId) {

            requirePlayer(playerId);

            Set<UUID> opponents =
                    new HashSet<>(players.keySet());

            opponents.remove(playerId);

            return Set.copyOf(opponents);
        }
    }

    // ==============================
    // INTERNAL MUTABLE PLAYER DATA
    // ==============================

    private static final class PlayerData {

        private final PlayerStart initial;

        private long turnsPlayed;
        private long diceRolls;
        private long tilesMoved;

        private long doubleSixes;
        private long doubleOnes;
        private long sevenStreaks;

        private int consecutiveSevens;
        private int consecutiveDoubleSixes;

        private boolean tripleDoubleSixes;

        private final Map<String, Long> roomVisits =
                new HashMap<>();

        private long suggestionsMade;

        private boolean firstSuggestionCorrect;

        private final Map<Combination, Long>
                repeatedSuggestions = new HashMap<>();

        private long maximumRepeatedSuggestion;

        private long selfIncriminations;
        private long worstSuggestions;
        private long copiedSuggestions;

        private final Set<UUID> suspectedBy =
                new HashSet<>();

        private long cardsRevealed;
        private long cluesReceived;

        private long correctAccusations;
        private long incorrectAccusations;
        private long twoCorrectAccusations;
        private long allWrongAccusations;

        private boolean firstTurnWrongAccusation;
        private boolean firstTurnBlindCorrectAccusation;
        private boolean ultimateBetrayal;

        private long winningAccusationTurn;

        private PlayerData(PlayerStart initial) {
            this.initial = initial;
        }

        private PlayerSnapshot snapshot() {

            return new PlayerSnapshot(

                    initial.playerId(),
                    initial.character(),
                    initial.startingHand(),

                    turnsPlayed,
                    diceRolls,
                    tilesMoved,

                    doubleSixes,
                    doubleOnes,
                    sevenStreaks,

                    tripleDoubleSixes,

                    roomVisits,

                    suggestionsMade,
                    firstSuggestionCorrect,
                    maximumRepeatedSuggestion,

                    selfIncriminations,
                    worstSuggestions,
                    copiedSuggestions,

                    suspectedBy,

                    cardsRevealed,
                    cluesReceived,

                    correctAccusations,
                    incorrectAccusations,
                    twoCorrectAccusations,
                    allWrongAccusations,

                    firstTurnWrongAccusation,
                    firstTurnBlindCorrectAccusation,
                    ultimateBetrayal,

                    winningAccusationTurn
            );
        }
    }

    // ==============================
    // TRACKER ATTRIBUTES
    // ==============================

    private State state = State.IDLE;

    private UUID matchId;

    private MatchStarted match;

    private UUID currentPlayer;

    private int currentRound;

    private long globalTurnNumber;

    private long lastSequence;

    private final Map<UUID, PlayerData> players =
            new LinkedHashMap<>();

    private final Map<Long, AchievementEvent> events =
            new HashMap<>();

    private SuggestionMade lastSuggestion;

    private long lastSuggestionTurn;

    private MatchSnapshot completedSnapshot;

    // ==============================
    // ACCEPT GAMEPLAY EVENT
    // ==============================

    public synchronized boolean accept(
            AchievementEvent event
    ) {

        Objects.requireNonNull(event);

        if (matchId != null
                && !matchId.equals(event.matchId())) {

            throw new IllegalArgumentException(
                    "Event belongs to another match."
            );
        }

        AchievementEvent previous =
                events.get(event.sequence());

        if (previous != null) {

            if (previous.equals(event)) {

                // Identical event already processed.
                return false;
            }

            throw new IllegalStateException(
                    "Conflicting event sequence: "
                            + event.sequence()
            );
        }

        if (event.sequence() != lastSequence + 1) {

            throw new IllegalStateException(
                    "Expected event sequence "
                            + (lastSequence + 1)
                            + ", received "
                            + event.sequence()
            );
        }

        if (state == State.IDLE
                && event.getType() != Type.MATCH_STARTED) {

            throw new IllegalStateException(
                    "Match has not started."
            );
        }

        if (state == State.COMPLETED
                || state == State.CANCELLED) {

            throw new IllegalStateException(
                    "Match is already closed."
            );
        }

        switch (event.payload()) {

            case MatchStarted payload ->
                    handleMatchStarted(
                            event.matchId(), payload
                    );

            case TurnStarted payload ->
                    handleTurnStarted(payload);

            case DiceRolled payload ->
                    handleDiceRolled(payload);

            case PlayerMoved payload ->
                    handlePlayerMoved(payload);

            case RoomEntered payload ->
                    handleRoomEntered(payload);

            case SuggestionMade payload ->
                    handleSuggestionMade(payload);

            case CardRevealed payload ->
                    handleCardRevealed(payload);

            case AccusationMade payload ->
                    handleAccusationMade(payload);

            case MatchCompleted payload ->
                    handleMatchCompleted(payload);

            case MatchCancelled payload ->
                    handleMatchCancelled(payload);
        }

        events.put(event.sequence(), event);

        lastSequence = event.sequence();

        return true;
    }

    // ==============================
    // MATCH STARTED
    // ==============================

    private void handleMatchStarted(
            UUID matchId,
            MatchStarted event
    ) {

        if (state != State.IDLE) {

            throw new IllegalStateException(
                    "Match has already started."
            );
        }

        this.matchId = matchId;

        this.match = event;

        for (PlayerStart player : event.players()) {

            players.put(
                    player.playerId(),
                    new PlayerData(player)
            );
        }

        state = State.IN_PROGRESS;
    }

    // ==============================
    // TURN STARTED
    // ==============================

    private void handleTurnStarted(TurnStarted event) {

        PlayerData player =
                requirePlayer(event.playerId());

        if (event.roundNumber() < currentRound) {

            throw new IllegalArgumentException(
                    "Round number cannot decrease."
            );
        }

        currentRound = event.roundNumber();

        currentPlayer = event.playerId();

        globalTurnNumber++;

        player.turnsPlayed++;
    }

    // ==============================
    // DICE ROLLED
    // ==============================

    private void handleDiceRolled(DiceRolled event) {

        PlayerData player =
                requireCurrentPlayer(event.playerId());

        player.diceRolls++;

        // DOUBLE SIXES

        if (event.isDoubleSix()) {

            player.doubleSixes++;

            player.consecutiveDoubleSixes++;

            if (player.consecutiveDoubleSixes >= 3) {

                player.tripleDoubleSixes = true;
            }

        } else {

            player.consecutiveDoubleSixes = 0;
        }

        // DOUBLE ONES

        if (event.isDoubleOne()) {

            player.doubleOnes++;
        }

        // CONSECUTIVE SEVENS

        if (event.total() == 7) {

            player.consecutiveSevens++;

            if (player.consecutiveSevens == 3) {

                player.sevenStreaks++;

                // Count non-overlapping streaks.
                player.consecutiveSevens = 0;
            }

        } else {

            player.consecutiveSevens = 0;
        }
    }

    // ==============================
    // PLAYER MOVED
    // ==============================

    private void handlePlayerMoved(PlayerMoved event) {

        PlayerData player =
                requirePlayer(event.playerId());

        player.tilesMoved = Math.addExact(
                player.tilesMoved,
                event.tilesMoved()
        );
    }

    // ==============================
    // ROOM ENTERED
    // ==============================

    private void handleRoomEntered(RoomEntered event) {

        PlayerData player =
                requirePlayer(event.playerId());

        if (!match.availableRooms().contains(event.room())) {

            throw new IllegalArgumentException(
                    "Unknown room: " + event.room()
            );
        }

        player.roomVisits.merge(
                event.room(),
                1L,
                Long::sum
        );
    }

    // ==============================
    // SUGGESTION MADE
    // ==============================

    private void handleSuggestionMade(
            SuggestionMade event
    ) {

        PlayerData player =
                requireCurrentPlayer(event.playerId());

        Combination suggestion =
                event.suggestion();

        player.suggestionsMade++;

        // MIND READER

        if (player.suggestionsMade == 1) {

            player.firstSuggestionCorrect =
                    suggestion.equals(match.solution());
        }

        // BROKEN RECORD

        long repetition = player.repeatedSuggestions.merge(
                suggestion,
                1L,
                Long::sum
        );

        player.maximumRepeatedSuggestion = Math.max(
                player.maximumRepeatedSuggestion,
                repetition
        );

        // SELF-INCRIMINATION

        if (player.initial.character()
                .equals(suggestion.actor())) {

            player.selfIncriminations++;
        }

        // WORST SUGGESTION

        if (player.initial.startingHand()
                .containsAll(suggestion.getCards())) {

            player.worstSuggestions++;
        }

        // THE PARROT
        // Copy the suggestion from the preceding turn.

        if (lastSuggestion != null

                && lastSuggestionTurn
                == globalTurnNumber - 1

                && !lastSuggestion.playerId()
                .equals(event.playerId())

                && lastSuggestion.suggestion()
                .equals(suggestion)) {

            player.copiedSuggestions++;
        }

        // EVERYONE SUSPECTS ME

        for (PlayerData suspect : players.values()) {

            boolean isOpponent =
                    !suspect.initial.playerId()
                            .equals(event.playerId());

            boolean characterMatches =
                    suspect.initial.character()
                            .equals(suggestion.actor());

            if (isOpponent && characterMatches) {

                suspect.suspectedBy.add(
                        event.playerId()
                );
            }
        }

        lastSuggestion = event;

        lastSuggestionTurn = globalTurnNumber;
    }

    // ==============================
    // CARD REVEALED
    // ==============================

    private void handleCardRevealed(CardRevealed event) {

        PlayerData sender =
                requirePlayer(event.revealedBy());

        PlayerData receiver =
                requirePlayer(event.revealedTo());

        sender.cardsRevealed++;

        receiver.cluesReceived++;
    }

    // ==============================
    // FINAL ACCUSATION
    // ==============================

    private void handleAccusationMade(
            AccusationMade event
    ) {

        PlayerData player =
                requireCurrentPlayer(event.playerId());

        if (player.correctAccusations > 0
                || player.incorrectAccusations > 0) {

            throw new IllegalStateException(
                    "Player has already made a final accusation."
            );
        }

        Combination accusation =
                event.accusation();

        int correctCards = accusation.countMatches(
                match.solution()
        );

        // CORRECT ACCUSATION

        if (correctCards == 3) {

            player.correctAccusations++;

            player.winningAccusationTurn =
                    player.turnsPlayed;

            // FIRST-TURN BLIND VICTORY

            if (player.turnsPlayed == 1

                    && player.cluesReceived == 0) {

                player.firstTurnBlindCorrectAccusation =
                        true;
            }

            // THE ULTIMATE BETRAYAL

            if (player.initial.character()
                    .equals(accusation.actor())) {

                player.ultimateBetrayal = true;
            }

        } else {

            // INCORRECT ACCUSATION

            player.incorrectAccusations++;

            if (correctCards == 2) {

                player.twoCorrectAccusations++;
            }

            if (correctCards == 0) {

                player.allWrongAccusations++;
            }

            if (player.turnsPlayed == 1) {

                player.firstTurnWrongAccusation = true;
            }
        }
    }

    // ==============================
    // MATCH COMPLETED
    // ==============================

    private void handleMatchCompleted(
            MatchCompleted event
    ) {

        if (event.hasWinner()) {

            requirePlayer(event.winnerId());
        }

        if (event.totalRounds() < currentRound) {

            throw new IllegalArgumentException(
                    "Final round count is inconsistent."
            );
        }

        Map<UUID, PlayerSnapshot> snapshots =
                new LinkedHashMap<>();

        for (var entry : players.entrySet()) {

            snapshots.put(
                    entry.getKey(),
                    entry.getValue().snapshot()
            );
        }

        completedSnapshot = new MatchSnapshot(

                matchId,

                match.hostId(),

                event.winnerId(),

                event.totalRounds(),

                match.maximumPlayers(),

                match.availableRooms(),

                snapshots
        );

        state = State.COMPLETED;
    }

    // ==============================
    // MATCH CANCELLED
    // ==============================

    private void handleMatchCancelled(
            MatchCancelled event
    ) {

        players.clear();

        currentPlayer = null;

        lastSuggestion = null;

        completedSnapshot = null;

        state = State.CANCELLED;
    }

    // ==============================
    // VALIDATION
    // ==============================

    private PlayerData requirePlayer(UUID playerId) {

        PlayerData player = players.get(playerId);

        if (player == null) {

            throw new IllegalArgumentException(
                    "Unknown participant: " + playerId
            );
        }

        return player;
    }

    private PlayerData requireCurrentPlayer(UUID playerId) {

        PlayerData player = requirePlayer(playerId);

        if (!Objects.equals(currentPlayer, playerId)) {

            throw new IllegalStateException(
                    "Player is not taking the current turn."
            );
        }

        return player;
    }

    // ==============================
    // TRACKER STATE
    // ==============================

    public synchronized State getState() {
        return state;
    }

    public synchronized UUID getMatchId() {
        return matchId;
    }

    public synchronized long getLastSequence() {
        return lastSequence;
    }

    public synchronized int getCurrentRound() {
        return currentRound;
    }

    public synchronized boolean isCompleted() {
        return state == State.COMPLETED;
    }

    public synchronized boolean isCancelled() {
        return state == State.CANCELLED;
    }

    public synchronized Optional<MatchSnapshot>
    getCompletedSnapshot() {

        return Optional.ofNullable(completedSnapshot);
    }

    public synchronized Optional<PlayerSnapshot>
    getPlayerSnapshot(UUID playerId) {

        PlayerData player = players.get(playerId);

        return player == null

                ? Optional.empty()

                : Optional.of(player.snapshot());
    }

    public synchronized MatchSnapshot
    requireCompletedSnapshot() {

        if (completedSnapshot == null) {

            throw new IllegalStateException(
                    "No completed match is available."
            );
        }

        return completedSnapshot;
    }
}