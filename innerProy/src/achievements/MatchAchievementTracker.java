package achievements;

import java.util.*;

import static achievements.AchievementEvent.*;

/**
 * Represents the match achievement tracker.
 */
public final class MatchAchievementTracker {

    // MATCH STATE

    /**
     * Enumerates the supported state.
     */
    public enum State {

        /** Enumeration value for idle. */
        IDLE,
        /** Enumeration value for in progress. */
        IN_PROGRESS,
        /** Enumeration value for completed. */
        COMPLETED,
        /** Enumeration value for cancelled. */
        CANCELLED
    }

    // IMMUTABLE PLAYER SNAPSHOT

    /**
     * Represents the data record for player snapshot.
     * @param playerId player ID (<code>UUID</code>)
     * @param character character (<code>String</code>)
     * @param startingHand starting hand (<code>Set&lt;CardKey&gt;</code>)
     * @param turnsPlayed turns played (<code>long</code>)
     * @param diceRolls dice rolls (<code>long</code>)
     * @param tilesMoved tiles moved (<code>long</code>)
     * @param doubleSixes double sixes (<code>long</code>)
     * @param doubleOnes double ones (<code>long</code>)
     * @param sevenStreaks seven streaks (<code>long</code>)
     * @param tripleDoubleSixes triple double sixes (<code>boolean</code>)
     * @param roomVisits room visits (<code>Map&lt;String, Long&gt;</code>)
     * @param suggestionsMade suggestions made (<code>long</code>)
     * @param firstSuggestionCorrect first suggestion correct (<code>boolean</code>)
     * @param maximumRepeatedSuggestion maximum repeated suggestion (<code>long</code>)
     * @param selfIncriminations self incriminations (<code>long</code>)
     * @param worstSuggestions worst suggestions (<code>long</code>)
     * @param copiedSuggestions copied suggestions (<code>long</code>)
     * @param suspectedBy suspected by (<code>Set&lt;UUID&gt;</code>)
     * @param cardsRevealed cards revealed (<code>long</code>)
     * @param cluesReceived clues received (<code>long</code>)
     * @param correctAccusations correct accusations (<code>long</code>)
     * @param incorrectAccusations incorrect accusations (<code>long</code>)
     * @param twoCorrectAccusations two correct accusations (<code>long</code>)
     * @param allWrongAccusations all wrong accusations (<code>long</code>)
     * @param firstTurnWrongAccusation first turn wrong accusation (<code>boolean</code>)
     * @param firstTurnBlindCorrectAccusation first turn blind correct accusation (<code>boolean</code>)
     * @param ultimateBetrayal ultimate betrayal (<code>boolean</code>)
     * @param winningAccusationTurn winning accusation turn (<code>long</code>)
     */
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

        /**
         * Creates a new <code>PlayerSnapshot</code>.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @param character character (<code>String</code>)
         * @param startingHand starting hand (<code>Set&lt;CardKey&gt;</code>)
         * @param turnsPlayed turns played (<code>long</code>)
         * @param diceRolls dice rolls (<code>long</code>)
         * @param tilesMoved tiles moved (<code>long</code>)
         * @param doubleSixes double sixes (<code>long</code>)
         * @param doubleOnes double ones (<code>long</code>)
         * @param sevenStreaks seven streaks (<code>long</code>)
         * @param tripleDoubleSixes triple double sixes (<code>boolean</code>)
         * @param roomVisits room visits (<code>Map&lt;String, Long&gt;</code>)
         * @param suggestionsMade suggestions made (<code>long</code>)
         * @param firstSuggestionCorrect first suggestion correct (<code>boolean</code>)
         * @param maximumRepeatedSuggestion maximum repeated suggestion (<code>long</code>)
         * @param selfIncriminations self incriminations (<code>long</code>)
         * @param worstSuggestions worst suggestions (<code>long</code>)
         * @param copiedSuggestions copied suggestions (<code>long</code>)
         * @param suspectedBy suspected by (<code>Set&lt;UUID&gt;</code>)
         * @param cardsRevealed cards revealed (<code>long</code>)
         * @param cluesReceived clues received (<code>long</code>)
         * @param correctAccusations correct accusations (<code>long</code>)
         * @param incorrectAccusations incorrect accusations (<code>long</code>)
         * @param twoCorrectAccusations two correct accusations (<code>long</code>)
         * @param allWrongAccusations all wrong accusations (<code>long</code>)
         * @param firstTurnWrongAccusation first turn wrong accusation (<code>boolean</code>)
         * @param firstTurnBlindCorrectAccusation first turn blind correct accusation (<code>boolean</code>)
         * @param ultimateBetrayal ultimate betrayal (<code>boolean</code>)
         * @param winningAccusationTurn winning accusation turn (<code>long</code>)
         */
        public PlayerSnapshot {

            startingHand = Set.copyOf(startingHand);
            roomVisits = Map.copyOf(roomVisits);
            suspectedBy = Set.copyOf(suspectedBy);
        }

        /**
         * Returns the result of the total accusations operation.
         *
         * @return the resulting <code>long</code> value
         */
        public long totalAccusations() {

            return correctAccusations
                    + incorrectAccusations;
        }

        /**
         * Returns the result of <code>roomVisits.size</code>.
         *
         * @return the resulting <code>int</code> value
         */
        public int distinctRoomsVisited() {
            return roomVisits.size();
        }

        /**
         * Returns the result of the maximum room visits operation.
         *
         * @return the resulting <code>long</code> value
         */
        public long maximumRoomVisits() {

            return roomVisits.values()
                    .stream()
                    .mapToLong(Long::longValue)
                    .max()
                    .orElse(0);
        }

        /**
         * Returns the result of the count starting cards operation.
         *
         * @param type type (<code>CardType</code>)
         * @return the resulting <code>long</code> value
         */
        public long countStartingCards(CardType type) {

            return startingHand.stream()
                    .filter(card -> card.type() == type)
                    .count();
        }

        /**
         * Reports whether the balanced starting hand is present.
         *
         * @return whether the balanced starting hand is present
         */
        public boolean hasBalancedStartingHand() {

            return startingHand.size() == 3

                    && countStartingCards(CardType.ACTOR) == 1

                    && countStartingCards(CardType.WEAPON) == 1

                    && countStartingCards(CardType.ROOM) == 1;
        }

        /**
         * Reports whether the no starting suspects is present.
         *
         * @return whether the no starting suspects is present
         */
        public boolean hasNoStartingSuspects() {

            return countStartingCards(CardType.ACTOR) == 0;
        }

        /**
         * Reports whether the triple snake eyes is present.
         *
         * @return whether the triple snake eyes is present
         */
        public boolean hasTripleSnakeEyes() {
            return doubleOnes >= 3;
        }

        /**
         * Reports whether the repeated suggestion is present.
         *
         * @return whether the repeated suggestion is present
         */
        public boolean hasRepeatedSuggestion() {
            return maximumRepeatedSuggestion >= 3;
        }
    }


    // IMMUTABLE MATCH SNAPSHOT


    /**
     * Represents the data record for match snapshot.
     * @param matchId match ID (<code>UUID</code>)
     * @param hostId host ID (<code>UUID</code>)
     * @param winnerId winner ID (<code>UUID</code>)
     * @param totalRounds total rounds (<code>int</code>)
     * @param maximumPlayers maximum players (<code>int</code>)
     * @param availableRooms available rooms (<code>Set&lt;String&gt;</code>)
     * @param players players (<code>Map&lt;UUID, PlayerSnapshot&gt;</code>)
     */
    public record MatchSnapshot(

            UUID matchId,
            UUID hostId,
            UUID winnerId,
            int totalRounds,
            int maximumPlayers,
            Set<String> availableRooms,
            Map<UUID, PlayerSnapshot> players

    ) {

        /**
         * Creates a new <code>MatchSnapshot</code>.
         *
         * @param matchId match ID (<code>UUID</code>)
         * @param hostId host ID (<code>UUID</code>)
         * @param winnerId winner ID (<code>UUID</code>)
         * @param totalRounds total rounds (<code>int</code>)
         * @param maximumPlayers maximum players (<code>int</code>)
         * @param availableRooms available rooms (<code>Set&lt;String&gt;</code>)
         * @param players players (<code>Map&lt;UUID, PlayerSnapshot&gt;</code>)
         */
        public MatchSnapshot {
            availableRooms = Set.copyOf(availableRooms);
            players = Map.copyOf(players);
        }

        /**
         * Reports whether the winner is present.
         *
         * @return whether the winner is present
         */
        public boolean hasWinner() {
            return winnerId != null;
        }
        /**
         * Reports whether winner applies.
         * Delegates to <code>Objects.equals</code>.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @return whether winner applies
         */
        public boolean isWinner(UUID playerId) {
            return Objects.equals(winnerId, playerId);
        }

        /**
         * Reports whether host applies.
         * Delegates to <code>hostId.equals</code>.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @return whether host applies
         */
        public boolean isHost(UUID playerId) {
            return hostId.equals(playerId);
        }

        /**
         * Reports whether full lobby applies.
         *
         * @return whether full lobby applies
         */
        public boolean isFullLobby() {
            return players.size() == maximumPlayers;
        }

        /**
         * Returns the result of the everyone accused incorrectly operation.
         *
         * @return the result of the check
         */
        public boolean everyoneAccusedIncorrectly() {
            return !hasWinner()
                    && players.values().stream()
                    .allMatch(player ->
                            player.incorrectAccusations() > 0);
        }

        /**
         * Returns the result of the require player operation.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @return the resulting <code>PlayerSnapshot</code> value
         */
        public PlayerSnapshot requirePlayer(UUID playerId) {

            PlayerSnapshot player = players.get(playerId);
            if (player == null) {
                throw new IllegalArgumentException(
                        "Unknown match participant: " + playerId);
            }
            return player;
        }

        /**
         * Returns the result of the visited every room operation.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @return the result of the check
         */
        public boolean visitedEveryRoom(UUID playerId) {
            return requirePlayer(playerId)
                    .roomVisits()
                    .keySet()
                    .containsAll(availableRooms);
        }

        /**
         * Reports whether first turn blind victory applies.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @return whether first turn blind victory applies
         */
        public boolean isFirstTurnBlindVictory(UUID playerId) {
            return isWinner(playerId)
                    && requirePlayer(playerId)
                    .firstTurnBlindCorrectAccusation();
        }

        /**
         * Returns the opponents.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @return the opponents
         */
        public Set<UUID> getOpponents(UUID playerId) {
            requirePlayer(playerId);
            Set<UUID> opponents = new HashSet<>(players.keySet());
            opponents.remove(playerId);
            return Set.copyOf(opponents);
        }
    }


    // INTERNAL MUTABLE PLAYER DATA


    /**
     * Represents the player data.
     */
    private static final class PlayerData {
        /** Initial stored as <code>PlayerStart</code>. */
        private final PlayerStart initial;
        /** Turns played stored as <code>long</code>. */
        private long turnsPlayed;
        /** Dice rolls stored as <code>long</code>. */
        private long diceRolls;
        /** Tiles moved stored as <code>long</code>. */
        private long tilesMoved;

        /** Double sixes stored as <code>long</code>. */
        private long doubleSixes;
        /** Double ones stored as <code>long</code>. */
        private long doubleOnes;
        /** Seven streaks stored as <code>long</code>. */
        private long sevenStreaks;

        /** Consecutive sevens stored as <code>int</code>. */
        private int consecutiveSevens;
        /** Consecutive double sixes stored as <code>int</code>. */
        private int consecutiveDoubleSixes;

        /** Triple double sixes stored as <code>boolean</code>. */
        private boolean tripleDoubleSixes;

        /** Room visits stored as <code>Map&lt;String, Long&gt;</code>. */
        private final Map<String, Long> roomVisits = new HashMap<>();

        /** Suggestions made stored as <code>long</code>. */
        private long suggestionsMade;

        /** First suggestion correct stored as <code>boolean</code>. */
        private boolean firstSuggestionCorrect;

        /** Repeated suggestions stored as <code>Map&lt;Combination, Long&gt;</code>. */
        private final Map<Combination, Long> repeatedSuggestions = new HashMap<>();

        /** Maximum repeated suggestion stored as <code>long</code>. */
        private long maximumRepeatedSuggestion;

        /** Self incriminations stored as <code>long</code>. */
        private long selfIncriminations;
        /** Worst suggestions stored as <code>long</code>. */
        private long worstSuggestions;
        /** Copied suggestions stored as <code>long</code>. */
        private long copiedSuggestions;

        /** Suspected by stored as <code>Set&lt;UUID&gt;</code>. */
        private final Set<UUID> suspectedBy = new HashSet<>();

        /** Cards revealed stored as <code>long</code>. */
        private long cardsRevealed;
        /** Clues received stored as <code>long</code>. */
        private long cluesReceived;

        /** Correct accusations stored as <code>long</code>. */
        private long correctAccusations;
        /** Incorrect accusations stored as <code>long</code>. */
        private long incorrectAccusations;
        /** Two correct accusations stored as <code>long</code>. */
        private long twoCorrectAccusations;
        /** All wrong accusations stored as <code>long</code>. */
        private long allWrongAccusations;

        /** First turn wrong accusation stored as <code>boolean</code>. */
        private boolean firstTurnWrongAccusation;
        /** First turn blind correct accusation stored as <code>boolean</code>. */
        private boolean firstTurnBlindCorrectAccusation;
        /** Ultimate betrayal stored as <code>boolean</code>. */
        private boolean ultimateBetrayal;

        /** Winning accusation turn stored as <code>long</code>. */
        private long winningAccusationTurn;

        /**
         * Creates a new <code>PlayerData</code>.
         * Updates <code>this.initial</code>.
         *
         * @param initial initial (<code>PlayerStart</code>)
         */
        private PlayerData(PlayerStart initial) {
            this.initial = initial;
        }

        /**
         * Returns the result of the snapshot operation.
         *
         * @return the resulting <code>PlayerSnapshot</code> value
         */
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

    // TRACKER ATTRIBUTES


    /** State stored as <code>State</code>. */
    private State state = State.IDLE;
    /** Match ID stored as <code>UUID</code>. */
    private UUID matchId;
    /** Match stored as <code>MatchStarted</code>. */
    private MatchStarted match;
    /** Current player stored as <code>UUID</code>. */
    private UUID currentPlayer;
    /** Current round stored as <code>int</code>. */
    private int currentRound;
    /** Global turn number stored as <code>long</code>. */
    private long globalTurnNumber;
    /** Last sequence stored as <code>long</code>. */
    private long lastSequence;
    /** Players stored as <code>Map&lt;UUID, PlayerData&gt;</code>. */
    private final Map<UUID, PlayerData> players = new LinkedHashMap<>();
    /** Events stored as <code>Map&lt;Long, AchievementEvent&gt;</code>. */
    private final Map<Long, AchievementEvent> events = new HashMap<>();
    /** Last suggestion stored as <code>SuggestionMade</code>. */
    private SuggestionMade lastSuggestion;
    /** Last suggestion turn stored as <code>long</code>. */
    private long lastSuggestionTurn;
    /** Completed snapshot stored as <code>MatchSnapshot</code>. */
    private MatchSnapshot completedSnapshot;


    // ACCEPT GAMEPLAY EVENT


    /**
     * Returns the result of the accept operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param event event (<code>AchievementEvent</code>)
     * @return the result of the check
     */
    public synchronized boolean accept(AchievementEvent event)
    {
        Objects.requireNonNull(event);
        if (matchId != null && !matchId.equals(event.matchId())) {
            throw new IllegalArgumentException(
                    "Event belongs to another match."
            );
        }

        AchievementEvent previous = events.get(event.sequence());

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

        if (state == State.IDLE && event.getType() != Type.MATCH_STARTED) {
            throw new IllegalStateException(
                    "Match has not started."
            );
        }

        if (state == State.COMPLETED || state == State.CANCELLED) {
            throw new IllegalStateException(
                    "Match is already closed."
            );
        }

        switch (event.payload()) {
            case MatchStarted payload -> handleMatchStarted(event.matchId(), payload);
            case TurnStarted payload -> handleTurnStarted(payload);
            case DiceRolled payload -> handleDiceRolled(payload);
            case PlayerMoved payload -> handlePlayerMoved(payload);
            case RoomEntered payload -> handleRoomEntered(payload);
            case SuggestionMade payload -> handleSuggestionMade(payload);
            case CardRevealed payload -> handleCardRevealed(payload);
            case AccusationMade payload -> handleAccusationMade(payload);
            case MatchCompleted payload -> handleMatchCompleted(payload);
            case MatchCancelled payload -> handleMatchCancelled(payload);
        }

        events.put(event.sequence(), event);
        lastSequence = event.sequence();
        return true;
    }

    // MATCH STARTED


    /**
     * Handles the match started.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param event event (<code>MatchStarted</code>)
     */
    private void handleMatchStarted(
            UUID matchId,
            MatchStarted event
    ) {
        if (state != State.IDLE) {
            throw new IllegalStateException("Match has already started.");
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

    // TURN STARTED


    /**
     * Handles the turn started.
     *
     * @param event event (<code>TurnStarted</code>)
     */
    private void handleTurnStarted(TurnStarted event) {
        PlayerData player = requirePlayer(event.playerId());

        if (event.roundNumber() < currentRound) {
            throw new IllegalArgumentException("Round number cannot decrease.");
        }

        currentRound = event.roundNumber();
        currentPlayer = event.playerId();
        globalTurnNumber++;
        player.turnsPlayed++;
    }

    // DICE ROLLED


    /**
     * Handles the dice rolled.
     *
     * @param event event (<code>DiceRolled</code>)
     */
    private void handleDiceRolled(DiceRolled event) {

        PlayerData player = requireCurrentPlayer(event.playerId());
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

    // PLAYER MOVED


    /**
     * Handles the player moved.
     *
     * @param event event (<code>PlayerMoved</code>)
     */
    private void handlePlayerMoved(PlayerMoved event) {

        PlayerData player = requirePlayer(event.playerId());

        player.tilesMoved = Math.addExact(
                player.tilesMoved,
                event.tilesMoved()
        );
    }


    // ROOM ENTERED

    /**
     * Handles the room entered.
     *
     * @param event event (<code>RoomEntered</code>)
     */
    private void handleRoomEntered(RoomEntered event) {

        PlayerData player = requirePlayer(event.playerId());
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


    // SUGGESTION MADE


    /**
     * Handles the suggestion made.
     *
     * @param event event (<code>SuggestionMade</code>)
     */
    private void handleSuggestionMade(
            SuggestionMade event
    ) {
        PlayerData player = requireCurrentPlayer(event.playerId());

        Combination suggestion = event.suggestion();

        player.suggestionsMade++;

        // MIND READER

        if (player.suggestionsMade == 1) {
            player.firstSuggestionCorrect = suggestion.equals(match.solution());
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

        if (player.initial.character().equals(suggestion.actor())) {
            player.selfIncriminations++;
        }

        // WORST SUGGESTION

        if (player.initial.startingHand().containsAll(suggestion.getCards())) {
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


    // CARD REVEALED


    /**
     * Handles the card revealed.
     *
     * @param event event (<code>CardRevealed</code>)
     */
    private void handleCardRevealed(CardRevealed event) {
        PlayerData sender = requirePlayer(event.revealedBy());
        PlayerData receiver = requirePlayer(event.revealedTo());
        sender.cardsRevealed++;
        receiver.cluesReceived++;
    }

    // FINAL ACCUSATION

    /**
     * Handles the accusation made.
     *
     * @param event event (<code>AccusationMade</code>)
     */
    private void handleAccusationMade(
            AccusationMade event
    ) {
        PlayerData player = requireCurrentPlayer(event.playerId());

        if (player.correctAccusations > 0 || player.incorrectAccusations > 0) {
            throw new IllegalStateException("Player has already made a final accusation.");
        }

        Combination accusation = event.accusation();
        int correctCards = accusation.countMatches(match.solution()
        );

        // CORRECT ACCUSATION

        if (correctCards == 3) {

            player.correctAccusations++;
            player.winningAccusationTurn = player.turnsPlayed;

            // FIRST-TURN BLIND VICTORY

            if (player.turnsPlayed == 1 && player.cluesReceived == 0) {
                player.firstTurnBlindCorrectAccusation = true;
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

    // MATCH COMPLETED


    /**
     * Handles the match completed.
     *
     * @param event event (<code>MatchCompleted</code>)
     */
    private void handleMatchCompleted(
            MatchCompleted event
    ) {
        if (event.hasWinner()) {
            requirePlayer(event.winnerId());
        }

        if (event.totalRounds() < currentRound) {
            throw new IllegalArgumentException("Final round count is inconsistent.");
        }
        Map<UUID, PlayerSnapshot> snapshots = new LinkedHashMap<>();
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


    // MATCH CANCELLED


    /**
     * Handles the match cancelled.
     *
     * @param event event (<code>MatchCancelled</code>)
     */
    private void handleMatchCancelled(
            MatchCancelled event
    ) {
        players.clear();
        currentPlayer = null;
        lastSuggestion = null;
        completedSnapshot = null;
        state = State.CANCELLED;
    }


    // VALIDATION


    /**
     * Returns the result of the require player operation.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>PlayerData</code> value
     */
    private PlayerData requirePlayer(UUID playerId) {
        PlayerData player = players.get(playerId);
        if (player == null) {
            throw new IllegalArgumentException(
                    "Unknown participant: " + playerId
            );
        }

        return player;
    }

    /**
     * Returns the result of the require current player operation.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>PlayerData</code> value
     */
    private PlayerData requireCurrentPlayer(UUID playerId) {
        PlayerData player = requirePlayer(playerId);
        if (!Objects.equals(currentPlayer, playerId)) {
            throw new IllegalStateException("Player is not taking the current turn.");
        }

        return player;
    }

    // TRACKER STATE


    /**
     * Returns the state.
     * Reads <code>state</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the state
     */
    public synchronized State getState() {
        return state;
    }

    /**
     * Returns the match ID.
     * Reads <code>matchId</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the match ID
     */
    public synchronized UUID getMatchId() {
        return matchId;
    }

    /**
     * Returns the last sequence.
     * Reads <code>lastSequence</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the last sequence
     */
    public synchronized long getLastSequence() {
        return lastSequence;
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
     * Reports whether completed applies.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether completed applies
     */
    public synchronized boolean isCompleted() {
        return state == State.COMPLETED;
    }

    /**
     * Reports whether cancelled applies.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether cancelled applies
     */
    public synchronized boolean isCancelled() {
        return state == State.CANCELLED;
    }

    /**
     * Returns the completed snapshot.
     * Delegates to <code>Optional.ofNullable</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the completed snapshot
     */
    public synchronized Optional<MatchSnapshot>
    getCompletedSnapshot() {
        return Optional.ofNullable(completedSnapshot);
    }

    /**
     * Returns the player snapshot.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the player snapshot
     */
    public synchronized Optional<PlayerSnapshot>
    getPlayerSnapshot(UUID playerId) {

        PlayerData player = players.get(playerId);
        return player == null ? Optional.empty() : Optional.of(player.snapshot());
    }

    /**
     * Returns the result of the require completed snapshot operation.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>MatchSnapshot</code> value
     */
    public synchronized MatchSnapshot
    requireCompletedSnapshot() {
        if (completedSnapshot == null) {
            throw new IllegalStateException("No completed match is available.");
        }
        return completedSnapshot;
    }
}