package achievements;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record AchievementEvent(

        UUID matchId,
        long sequence,
        Payload payload

) {

    public AchievementEvent {

        Objects.requireNonNull(matchId, "matchId");
        Objects.requireNonNull(payload, "payload");

        if (sequence < 1) {
            throw new IllegalArgumentException(
                    "Event sequence must be positive."
            );
        }
    }

    // ==============================
    // EVENT TYPES
    // ==============================

    public enum Type {

        MATCH_STARTED,
        TURN_STARTED,
        DICE_ROLLED,
        PLAYER_MOVED,
        ROOM_ENTERED,
        SUGGESTION_MADE,
        CARD_REVEALED,
        ACCUSATION_MADE,
        MATCH_COMPLETED,
        MATCH_CANCELLED
    }

    // ==============================
    // PAYLOAD INTERFACE
    // ==============================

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

        Type type();
    }

    public Type getType() {
        return payload.type();
    }

    // ==============================
    // CARD REPRESENTATION
    // ==============================

    public enum CardType {

        ACTOR,
        WEAPON,
        ROOM
    }

    public record CardKey(
            CardType type,
            String name
    ) {

        public CardKey {

            Objects.requireNonNull(type, "type");

            name = requireText(name, "Card name");
        }
    }

    // ==============================
    // SUGGESTION / SOLUTION
    // ==============================

    public record Combination(

            String actor,
            String weapon,
            String room

    ) {

        public Combination {

            actor = requireText(actor, "Actor");
            weapon = requireText(weapon, "Weapon");
            room = requireText(room, "Room");
        }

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

        public Set<CardKey> getCards() {

            return Set.of(
                    new CardKey(CardType.ACTOR, actor),
                    new CardKey(CardType.WEAPON, weapon),
                    new CardKey(CardType.ROOM, room)
            );
        }
    }

    // ==============================
    // INITIAL PLAYER INFORMATION
    // ==============================

    public record PlayerStart(

            UUID playerId,
            String character,
            Set<CardKey> startingHand

    ) {

        public PlayerStart {

            Objects.requireNonNull(playerId);

            character = requireText(
                    character, "Character"
            );

            startingHand = Set.copyOf(startingHand);
        }

        public long countCards(CardType type) {

            return startingHand.stream()
                    .filter(card -> card.type() == type)
                    .count();
        }
    }

    // ==============================
    // MATCH STARTED
    // ==============================

    public record MatchStarted(

            UUID hostId,
            List<PlayerStart> players,
            Combination solution,
            Set<String> availableRooms,
            int maximumPlayers

    ) implements Payload {

        public MatchStarted {

            Objects.requireNonNull(hostId);
            Objects.requireNonNull(solution);

            players = List.copyOf(players);
            availableRooms = Set.copyOf(availableRooms);

            if (players.size() < 2) {
                throw new IllegalArgumentException(
                        "At least two players are required."
                );
            }

            if (maximumPlayers < players.size()) {
                throw new IllegalArgumentException(
                        "Invalid maximum player count."
                );
            }

            long distinctPlayers = players.stream()
                    .map(PlayerStart::playerId)
                    .distinct()
                    .count();

            if (distinctPlayers != players.size()) {
                throw new IllegalArgumentException(
                        "Duplicate player identities."
                );
            }

            boolean hostPresent = players.stream()
                    .anyMatch(player ->
                            player.playerId().equals(hostId)
                    );

            if (!hostPresent) {
                throw new IllegalArgumentException(
                        "Host must participate in the match."
                );
            }

            if (availableRooms.isEmpty()) {
                throw new IllegalArgumentException(
                        "Match must contain rooms."
                );
            }

            if (!availableRooms.contains(solution.room())) {
                throw new IllegalArgumentException(
                        "Solution room is not available."
                );
            }
        }

        @Override
        public Type type() {
            return Type.MATCH_STARTED;
        }
    }

    // ==============================
    // TURN STARTED
    // ==============================

    public record TurnStarted(

            UUID playerId,
            int roundNumber

    ) implements Payload {

        public TurnStarted {

            Objects.requireNonNull(playerId);

            if (roundNumber < 1) {
                throw new IllegalArgumentException(
                        "Invalid round number."
                );
            }
        }

        @Override
        public Type type() {
            return Type.TURN_STARTED;
        }
    }

    // ==============================
    // DICE ROLLED
    // ==============================

    public record DiceRolled(

            UUID playerId,
            int firstDie,
            int secondDie

    ) implements Payload {

        public DiceRolled {

            Objects.requireNonNull(playerId);

            validateDie(firstDie);
            validateDie(secondDie);
        }

        public int total() {
            return firstDie + secondDie;
        }

        public boolean isDouble() {
            return firstDie == secondDie;
        }

        public boolean isDoubleSix() {
            return firstDie == 6 && secondDie == 6;
        }

        public boolean isDoubleOne() {
            return firstDie == 1 && secondDie == 1;
        }

        @Override
        public Type type() {
            return Type.DICE_ROLLED;
        }
    }

    // ==============================
    // PLAYER MOVED
    // ==============================

    public record PlayerMoved(

            UUID playerId,
            long tilesMoved

    ) implements Payload {

        public PlayerMoved {

            Objects.requireNonNull(playerId);

            if (tilesMoved < 0) {
                throw new IllegalArgumentException(
                        "Tiles moved cannot be negative."
                );
            }
        }

        @Override
        public Type type() {
            return Type.PLAYER_MOVED;
        }
    }

    // ==============================
    // ROOM ENTERED
    // ==============================

    public record RoomEntered(

            UUID playerId,
            String room

    ) implements Payload {

        public RoomEntered {

            Objects.requireNonNull(playerId);

            room = requireText(room, "Room");
        }

        @Override
        public Type type() {
            return Type.ROOM_ENTERED;
        }
    }

    // ==============================
    // SUGGESTION MADE
    // ==============================

    public record SuggestionMade(

            UUID playerId,
            Combination suggestion

    ) implements Payload {

        public SuggestionMade {

            Objects.requireNonNull(playerId);
            Objects.requireNonNull(suggestion);
        }

        @Override
        public Type type() {
            return Type.SUGGESTION_MADE;
        }
    }

    // ==============================
    // CARD REVEALED
    // ==============================

    public record CardRevealed(

            UUID revealedBy,
            UUID revealedTo,
            CardKey card

    ) implements Payload {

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

        @Override
        public Type type() {
            return Type.CARD_REVEALED;
        }
    }

    // ==============================
    // FINAL ACCUSATION
    // ==============================

    public record AccusationMade(

            UUID playerId,
            Combination accusation

    ) implements Payload {

        public AccusationMade {

            Objects.requireNonNull(playerId);
            Objects.requireNonNull(accusation);
        }

        @Override
        public Type type() {
            return Type.ACCUSATION_MADE;
        }
    }

    // ==============================
    // MATCH COMPLETED
    // ==============================

    public record MatchCompleted(

            UUID winnerId,
            int totalRounds

    ) implements Payload {

        public MatchCompleted {

            if (totalRounds < 1) {
                throw new IllegalArgumentException(
                        "Invalid total round count."
                );
            }
        }

        public boolean hasWinner() {
            return winnerId != null;
        }

        @Override
        public Type type() {
            return Type.MATCH_COMPLETED;
        }
    }

    // ==============================
    // MATCH CANCELLED
    // ==============================

    public record MatchCancelled(
            String reason
    ) implements Payload {

        public MatchCancelled {

            reason = requireText(
                    reason, "Cancellation reason"
            );
        }

        @Override
        public Type type() {
            return Type.MATCH_CANCELLED;
        }
    }

    // ==============================
    // VALIDATION
    // ==============================

    private static void validateDie(int value) {

        if (value < 1 || value > 6) {

            throw new IllegalArgumentException(
                    "Invalid dice value: " + value
            );
        }
    }

    private static String requireText(
            String value,
            String field
    ) {

        if (value == null || value.isBlank()) {

            throw new IllegalArgumentException(
                    field + " cannot be empty."
            );
        }

        return value.trim();
    }
}