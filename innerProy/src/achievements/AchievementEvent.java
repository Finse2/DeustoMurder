package achievements;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Represents the data record for achievement event.
 * @param matchId match ID (<code>UUID</code>)
 * @param sequence sequence (<code>long</code>)
 * @param payload payload (<code>Payload</code>)
 */
public record AchievementEvent(

        UUID matchId,
        long sequence,
        Payload payload

) {
    /**
     * Creates a new <code>AchievementEvent</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param sequence sequence (<code>long</code>)
     * @param payload payload (<code>Payload</code>)
     */
    public AchievementEvent {
        Objects.requireNonNull(matchId, "matchId");
        Objects.requireNonNull(payload, "payload");
        if (sequence < 1) {
            throw new IllegalArgumentException(
                    "Event sequence must be positive."
            );
        }
    }

    // EVENT TYPES

    /**
     * Enumerates the supported type.
     */
    public enum Type {

        /** Enumeration value for match started. */
        MATCH_STARTED,
        /** Enumeration value for turn started. */
        TURN_STARTED,
        /** Enumeration value for dice rolled. */
        DICE_ROLLED,
        /** Enumeration value for player moved. */
        PLAYER_MOVED,
        /** Enumeration value for room entered. */
        ROOM_ENTERED,
        /** Enumeration value for suggestion made. */
        SUGGESTION_MADE,
        /** Enumeration value for card revealed. */
        CARD_REVEALED,
        /** Enumeration value for accusation made. */
        ACCUSATION_MADE,
        /** Enumeration value for match completed. */
        MATCH_COMPLETED,
        /** Enumeration value for match cancelled. */
        MATCH_CANCELLED
    }

    // PAYLOAD INTERFACE

    /**
     * Defines the contract for payload.
     */
    public sealed interface Payload permits

            MatchStarted,
            TurnStarted,
            DiceRolled,
            PlayerMoved,
            RoomEntered,
            SuggestionMade,
            CardRevealed,
            AccusationMade,
            MatchCompleted,
            MatchCancelled {

        /**
         * Returns the result of the type operation.
         *
         * @return the resulting <code>Type</code> value
         */
        Type type();
    }

    /**
     * Returns the type.
     * Delegates to <code>payload.type</code>.
     *
     * @return the type
     */
    public Type getType() {
        return payload.type();
    }

    // CARD REPRESENTATION

    /**
     * Enumerates the supported card type.
     */
    public enum CardType {

        /** Enumeration value for actor. */
        ACTOR,
        /** Enumeration value for weapon. */
        WEAPON,
        /** Enumeration value for room. */
        ROOM
    }

    /**
     * Represents the data record for card key.
     * @param type type (<code>CardType</code>)
     * @param name name (<code>String</code>)
     */
    public record CardKey(
            CardType type,
            String name
    ) {
        /**
         * Creates a new <code>CardKey</code>.
         *
         * @param type type (<code>CardType</code>)
         * @param name name (<code>String</code>)
         */
        public CardKey {
            Objects.requireNonNull(type, "type");
            name = requireText(name, "Card name");
        }
    }


    // SUGGESTION / SOLUTION


    /**
     * Represents the data record for combination.
     * @param actor actor (<code>String</code>)
     * @param weapon weapon (<code>String</code>)
     * @param room room (<code>String</code>)
     */
    public record Combination(

            String actor,
            String weapon,
            String room

    ) {
        /**
         * Creates a new <code>Combination</code>.
         *
         * @param actor actor (<code>String</code>)
         * @param weapon weapon (<code>String</code>)
         * @param room room (<code>String</code>)
         */
        public Combination {

            actor = requireText(actor, "Actor");
            weapon = requireText(weapon, "Weapon");
            room = requireText(room, "Room");
        }

        /**
         * Returns the result of the count matches operation.
         *
         * @param solution solution (<code>Combination</code>)
         * @return the resulting <code>int</code> value
         */
        public int countMatches(Combination solution) {

            Objects.requireNonNull(solution);

            int matches = 0;

            if (actor.equals(solution.actor())) {
                matches++;
            }

            if (weapon.equals(solution.weapon())) {
                matches++;
            }

            if (room.equals(solution.room())) {
                matches++;
            }

            return matches;
        }
        /**
         * Returns the cards.
         * Delegates to <code>Set.of</code>.
         *
         * @return the cards
         */
        public Set<CardKey> getCards() {
            return Set.of(
                    new CardKey(CardType.ACTOR, actor),
                    new CardKey(CardType.WEAPON, weapon),
                    new CardKey(CardType.ROOM, room)
            );
        }
    }

    // INITIAL PLAYER INFORMATION

    /**
     * Represents the data record for player start.
     * @param playerId player ID (<code>UUID</code>)
     * @param character character (<code>String</code>)
     * @param startingHand starting hand (<code>Set&lt;CardKey&gt;</code>)
     */
    public record PlayerStart(
            UUID playerId,
            String character,
            Set<CardKey> startingHand

    ) {
        /**
         * Creates a new <code>PlayerStart</code>.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @param character character (<code>String</code>)
         * @param startingHand starting hand (<code>Set&lt;CardKey&gt;</code>)
         */
        public PlayerStart {
            Objects.requireNonNull(playerId);
            character = requireText(
                    character, "Character");
            startingHand = Set.copyOf(startingHand);
        }
        /**
         * Returns the result of the count cards operation.
         *
         * @param type type (<code>CardType</code>)
         * @return the resulting <code>long</code> value
         */
        public long countCards(CardType type) {
            return startingHand.stream()
                    .filter(card -> card.type() == type)
                    .count();
        }
    }

    // MATCH STARTED

    /**
     * Represents the data record for match started.
     * Implements <code>Payload</code>.
     * @param hostId host ID (<code>UUID</code>)
     * @param players players (<code>List&lt;PlayerStart&gt;</code>)
     * @param solution solution (<code>Combination</code>)
     * @param availableRooms available rooms (<code>Set&lt;String&gt;</code>)
     * @param maximumPlayers maximum players (<code>int</code>)
     */
    public record MatchStarted(
            UUID hostId,
            List<PlayerStart> players,
            Combination solution,
            Set<String> availableRooms,
            int maximumPlayers

    ) implements Payload {

        /**
         * Creates a new <code>MatchStarted</code>.
         *
         * @param hostId host ID (<code>UUID</code>)
         * @param players players (<code>List&lt;PlayerStart&gt;</code>)
         * @param solution solution (<code>Combination</code>)
         * @param availableRooms available rooms (<code>Set&lt;String&gt;</code>)
         * @param maximumPlayers maximum players (<code>int</code>)
         */
        public MatchStarted {

            Objects.requireNonNull(hostId);
            Objects.requireNonNull(solution);

            players = List.copyOf(players);
            availableRooms = Set.copyOf(availableRooms);

            if (players.size() < 2) {
                throw new IllegalArgumentException("At least two players are required.");
            }
            if (maximumPlayers < players.size()) {
                throw new IllegalArgumentException("Invalid maximum player count.");
            }
            long distinctPlayers = players.stream()
                    .map(PlayerStart::playerId)
                    .distinct()
                    .count();

            if (distinctPlayers != players.size()) {
                throw new IllegalArgumentException("Duplicate player identities.");
            }

            boolean hostPresent = players.stream()
                    .anyMatch(player -> player.playerId().equals(hostId));
            if (!hostPresent) {
                throw new IllegalArgumentException("Host must participate in the match.");
            }
            if (availableRooms.isEmpty()) {
                throw new IllegalArgumentException("Match must contain rooms.");
            }

            if (!availableRooms.contains(solution.room())) {
                throw new IllegalArgumentException("Solution room is not available.");
            }
        }

        /**
         * Returns the result of the type operation.
         * Reads <code>Type.MATCH_STARTED</code>.
         *
         * @return the resulting <code>Type</code> value
         */
        @Override
        public Type type() {
            return Type.MATCH_STARTED;
        }
    }

    // TURN STARTED


    /**
     * Represents the data record for turn started.
     * Implements <code>Payload</code>.
     * @param playerId player ID (<code>UUID</code>)
     * @param roundNumber round number (<code>int</code>)
     */
    public record TurnStarted(
            UUID playerId,
            int roundNumber

    ) implements Payload {
        /**
         * Creates a new <code>TurnStarted</code>.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @param roundNumber round number (<code>int</code>)
         */
        public TurnStarted {
            Objects.requireNonNull(playerId);
            if (roundNumber < 1) {
                throw new IllegalArgumentException("Invalid round number.");
            }
        }
        /**
         * Returns the result of the type operation.
         * Reads <code>Type.TURN_STARTED</code>.
         *
         * @return the resulting <code>Type</code> value
         */
        @Override
        public Type type() {
            return Type.TURN_STARTED;
        }
    }

    // DICE ROLLED


    /**
     * Represents the data record for dice rolled.
     * Implements <code>Payload</code>.
     * @param playerId player ID (<code>UUID</code>)
     * @param firstDie first die (<code>int</code>)
     * @param secondDie second die (<code>int</code>)
     */
    public record DiceRolled(

            UUID playerId,
            int firstDie,
            int secondDie

    ) implements Payload {
        /**
         * Creates a new <code>DiceRolled</code>.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @param firstDie first die (<code>int</code>)
         * @param secondDie second die (<code>int</code>)
         */
        public DiceRolled {

            Objects.requireNonNull(playerId);

            validateDie(firstDie);
            validateDie(secondDie);
        }

        /**
         * Returns the result of the total operation.
         *
         * @return the resulting <code>int</code> value
         */
        public int total() {
            return firstDie + secondDie;
        }

        /**
         * Reports whether double applies.
         *
         * @return whether double applies
         */
        public boolean isDouble() {
            return firstDie == secondDie;
        }

        /**
         * Reports whether double six applies.
         *
         * @return whether double six applies
         */
        public boolean isDoubleSix() {
            return firstDie == 6 && secondDie == 6;
        }

        /**
         * Reports whether double one applies.
         *
         * @return whether double one applies
         */
        public boolean isDoubleOne() {
            return firstDie == 1 && secondDie == 1;
        }

        /**
         * Returns the result of the type operation.
         * Reads <code>Type.DICE_ROLLED</code>.
         *
         * @return the resulting <code>Type</code> value
         */
        @Override
        public Type type() {
            return Type.DICE_ROLLED;
        }
    }

    // PLAYER MOVED


    /**
     * Represents the data record for player moved.
     * Implements <code>Payload</code>.
     * @param playerId player ID (<code>UUID</code>)
     * @param tilesMoved tiles moved (<code>long</code>)
     */
    public record PlayerMoved(
            UUID playerId,
            long tilesMoved

    ) implements Payload {
        /**
         * Creates a new <code>PlayerMoved</code>.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @param tilesMoved tiles moved (<code>long</code>)
         */
        public PlayerMoved {
            Objects.requireNonNull(playerId);
            if (tilesMoved < 0) {
                throw new IllegalArgumentException("Tiles moved cannot be negative.");
            }
        }
        /**
         * Returns the result of the type operation.
         * Reads <code>Type.PLAYER_MOVED</code>.
         *
         * @return the resulting <code>Type</code> value
         */
        @Override
        public Type type() {
            return Type.PLAYER_MOVED;
        }
    }

    // ROOM ENTERED


    /**
     * Represents the data record for room entered.
     * Implements <code>Payload</code>.
     * @param playerId player ID (<code>UUID</code>)
     * @param room room (<code>String</code>)
     */
    public record RoomEntered(

            UUID playerId,
            String room

    ) implements Payload {

        /**
         * Creates a new <code>RoomEntered</code>.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @param room room (<code>String</code>)
         */
        public RoomEntered {

            Objects.requireNonNull(playerId);
            room = requireText(room, "Room");
        }

        /**
         * Returns the result of the type operation.
         * Reads <code>Type.ROOM_ENTERED</code>.
         *
         * @return the resulting <code>Type</code> value
         */
        @Override
        public Type type() {
            return Type.ROOM_ENTERED;
        }
    }

    // SUGGESTION MADE


    /**
     * Represents the data record for suggestion made.
     * Implements <code>Payload</code>.
     * @param playerId player ID (<code>UUID</code>)
     * @param suggestion suggestion (<code>Combination</code>)
     */
    public record SuggestionMade(
            UUID playerId,
            Combination suggestion

    ) implements Payload {

        /**
         * Creates a new <code>SuggestionMade</code>.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @param suggestion suggestion (<code>Combination</code>)
         */
        public SuggestionMade {

            Objects.requireNonNull(playerId);
            Objects.requireNonNull(suggestion);
        }
        /**
         * Returns the result of the type operation.
         * Reads <code>Type.SUGGESTION_MADE</code>.
         *
         * @return the resulting <code>Type</code> value
         */
        @Override
        public Type type() {
            return Type.SUGGESTION_MADE;
        }
    }

    // CARD REVEALED

    /**
     * Represents the data record for card revealed.
     * Implements <code>Payload</code>.
     * @param revealedBy revealed by (<code>UUID</code>)
     * @param revealedTo revealed to (<code>UUID</code>)
     * @param card card (<code>CardKey</code>)
     */
    public record CardRevealed(

            UUID revealedBy,
            UUID revealedTo,
            CardKey card

    ) implements Payload {

        /**
         * Creates a new <code>CardRevealed</code>.
         *
         * @param revealedBy revealed by (<code>UUID</code>)
         * @param revealedTo revealed to (<code>UUID</code>)
         * @param card card (<code>CardKey</code>)
         */
        public CardRevealed {

            Objects.requireNonNull(revealedBy);
            Objects.requireNonNull(revealedTo);
            Objects.requireNonNull(card);
            if (revealedBy.equals(revealedTo)) {
                throw new IllegalArgumentException(
                        "Cannot reveal a card to yourself."
                );
            }
        }
        /**
         * Returns the result of the type operation.
         * Reads <code>Type.CARD_REVEALED</code>.
         *
         * @return the resulting <code>Type</code> value
         */
        @Override
        public Type type() {
            return Type.CARD_REVEALED;
        }
    }


    // FINAL ACCUSATION


    /**
     * Represents the data record for accusation made.
     * Implements <code>Payload</code>.
     * @param playerId player ID (<code>UUID</code>)
     * @param accusation accusation (<code>Combination</code>)
     */
    public record AccusationMade(
            UUID playerId,
            Combination accusation

    ) implements Payload {

        /**
         * Creates a new <code>AccusationMade</code>.
         *
         * @param playerId player ID (<code>UUID</code>)
         * @param accusation accusation (<code>Combination</code>)
         */
        public AccusationMade {
            Objects.requireNonNull(playerId);
            Objects.requireNonNull(accusation);
        }
        /**
         * Returns the result of the type operation.
         * Reads <code>Type.ACCUSATION_MADE</code>.
         *
         * @return the resulting <code>Type</code> value
         */
        @Override
        public Type type() {
            return Type.ACCUSATION_MADE;
        }
    }

    // MATCH COMPLETED

    /**
     * Represents the data record for match completed.
     * Implements <code>Payload</code>.
     * @param winnerId winner ID (<code>UUID</code>)
     * @param totalRounds total rounds (<code>int</code>)
     */
    public record MatchCompleted(

            UUID winnerId,
            int totalRounds

    ) implements Payload {
        /**
         * Creates a new <code>MatchCompleted</code>.
         *
         * @param winnerId winner ID (<code>UUID</code>)
         * @param totalRounds total rounds (<code>int</code>)
         */
        public MatchCompleted {

            if (totalRounds < 1) {
                throw new IllegalArgumentException(
                        "Invalid total round count."
                );
            }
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
         * Returns the result of the type operation.
         * Reads <code>Type.MATCH_COMPLETED</code>.
         *
         * @return the resulting <code>Type</code> value
         */
        @Override
        public Type type() {
            return Type.MATCH_COMPLETED;
        }
    }
    // MATCH CANCELLED


    /**
     * Represents the data record for match cancelled.
     * Implements <code>Payload</code>.
     * @param reason reason (<code>String</code>)
     */
    public record MatchCancelled(
            String reason
    ) implements Payload {
        /**
         * Creates a new <code>MatchCancelled</code>.
         * Updates <code>reason</code>.
         *
         * @param reason reason (<code>String</code>)
         */
        public MatchCancelled {
            reason = requireText(reason, "Cancellation reason");
        }
        /**
         * Returns the result of the type operation.
         * Reads <code>Type.MATCH_CANCELLED</code>.
         *
         * @return the resulting <code>Type</code> value
         */
        @Override
        public Type type() {
            return Type.MATCH_CANCELLED;
        }
    }


    // VALIDATION


    /**
     * Validates the die.
     *
     * @param value value (<code>int</code>)
     */
    private static void validateDie(int value) {
        if (value < 1 || value > 6) {
            throw new IllegalArgumentException("Invalid dice value: " + value);
        }
    }
    /**
     * Returns the result of the require text operation.
     *
     * @param value value (<code>String</code>)
     * @param field field (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private static String requireText(
            String value,
            String field
    ) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " cannot be empty.");
        }
        return value.trim();
    }
}