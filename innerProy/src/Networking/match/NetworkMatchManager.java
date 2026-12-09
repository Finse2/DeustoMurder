
package Networking.match;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Represents the network match manager.
 */
public final class NetworkMatchManager {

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

    /**
     * Represents the data record for participant.
     * @param sessionId session ID (<code>int</code>)
     * @param profileId profile ID (<code>UUID</code>)
     * @param displayName display name (<code>String</code>)
     * @param characterName character name (<code>String</code>)
     */
    public record Participant(
            int sessionId,
            UUID profileId,
            String displayName,
            String characterName
    ) {
        /**
         * Creates a new <code>Participant</code>.
         *
         * @param sessionId session ID (<code>int</code>)
         * @param profileId profile ID (<code>UUID</code>)
         * @param displayName display name (<code>String</code>)
         * @param characterName character name (<code>String</code>)
         */
        public Participant {
            Objects.requireNonNull(profileId);

            if (sessionId < 0) {
                throw new IllegalArgumentException("Invalid session ID.");
            }

            if (displayName == null || displayName.isBlank()) {
                throw new IllegalArgumentException("Player name cannot be blank.");
            }

            displayName = displayName.trim();
        }
    }

    /**
     * Represents the player data.
     */
    private static final class PlayerData {

        /** Participant stored as <code>Participant</code>. */
        private final Participant participant;
        /** Character name stored as <code>String</code>. */
        private String characterName;
        /** Turns played stored as <code>long</code>. */
        private long turnsPlayed;
        /** Dice rolls stored as <code>long</code>. */
        private long diceRolls;
        /** Moves made stored as <code>long</code>. */
        private long movesMade;
        /** Suggestions made stored as <code>long</code>. */
        private long suggestionsMade;
        /** Correct accusations stored as <code>long</code>. */
        private long correctAccusations;
        /** Incorrect accusations stored as <code>long</code>. */
        private long incorrectAccusations;
        /** Points earned stored as <code>long</code>. */
        private long pointsEarned;

        /**
         * Creates a new <code>PlayerData</code>.
         *
         * @param participant participant (<code>Participant</code>)
         */
        private PlayerData(Participant participant) {
            this.participant = participant;
            this.characterName = participant.characterName();
        }

        /**
         * Returns the result of the snapshot operation.
         *
         * @param winnerId winner ID (<code>UUID</code>)
         * @return the resulting <code>NetworkPlayerResult</code> value
         */
        private NetworkPlayerResult snapshot(UUID winnerId) {
            boolean won = participant.profileId().equals(winnerId);

            return new NetworkPlayerResult(
                    participant.sessionId(),
                    participant.profileId(),
                    participant.displayName(),
                    characterName,
                    won
                            ? NetworkPlayerResult.Result.WIN
                            : NetworkPlayerResult.Result.LOSS,
                    turnsPlayed,
                    diceRolls,
                    movesMade,
                    suggestionsMade,
                    correctAccusations,
                    incorrectAccusations,
                    pointsEarned
            );
        }
    }

    /** Players stored as <code>Map&lt;Integer, PlayerData&gt;</code>. */
    private final Map<Integer, PlayerData> players = new LinkedHashMap<>();
    /** State stored as <code>State</code>. */
    private State state = State.IDLE;
    /** Match ID stored as <code>UUID</code>. */
    private UUID matchId;
    /** Host ID stored as <code>UUID</code>. */
    private UUID hostId;
    /** Started at stored as <code>long</code>. */
    private long startedAt;
    /** Start nanos stored as <code>long</code>. */
    private long startNanos;
    /** Completed result stored as <code>NetworkMatchResult</code>. */
    private NetworkMatchResult completedResult;

    /**
     * Starts the match.
     * Execution is synchronized on the method's monitor.
     *
     * @param hostId host ID (<code>UUID</code>)
     * @param participants participants (<code>List&lt;Participant&gt;</code>)
     * @return the resulting <code>UUID</code> value
     */
    public synchronized UUID startMatch(
            UUID hostId,
            List<Participant> participants
    ) {
        if (state == State.IN_PROGRESS) {
            throw new IllegalStateException("A match is already in progress.");
        }

        Objects.requireNonNull(hostId);
        participants = List.copyOf(participants);

        if (participants.size() < 2) {
            throw new IllegalArgumentException("At least two players are required.");
        }

        Set<Integer> sessionIds = new HashSet<>();
        Set<UUID> profileIds = new HashSet<>();

        for (Participant participant : participants) {
            if (!sessionIds.add(participant.sessionId())) {
                throw new IllegalArgumentException("Duplicate session ID.");
            }

            if (!profileIds.add(participant.profileId())) {
                throw new IllegalArgumentException("Duplicate profile ID.");
            }
        }

        if (!profileIds.contains(hostId)) {
            throw new IllegalArgumentException("Host must participate in the match.");
        }

        players.clear();

        for (Participant participant : participants) {
            players.put(
                    participant.sessionId(),
                    new PlayerData(participant)
            );
        }

        this.hostId = hostId;
        matchId = UUID.randomUUID();
        startedAt = System.currentTimeMillis();
        startNanos = System.nanoTime();
        completedResult = null;
        state = State.IN_PROGRESS;

        return matchId;
    }

    /**
     * Sets the character.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     * @param characterName character name (<code>String</code>)
     */
    public synchronized void setCharacter(int sessionId, String characterName) {
        if (characterName == null || characterName.isBlank()) {
            throw new IllegalArgumentException("Character name cannot be blank.");
        }

        requirePlayer(sessionId).characterName = characterName.trim();
    }

    /**
     * Records the turn.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     */
    public synchronized void recordTurn(int sessionId) {
        PlayerData player = requirePlayer(sessionId);
        player.turnsPlayed = Math.incrementExact(player.turnsPlayed);
    }

    /**
     * Records the dice roll.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     */
    public synchronized void recordDiceRoll(int sessionId) {
        PlayerData player = requirePlayer(sessionId);
        player.diceRolls = Math.incrementExact(player.diceRolls);
    }

    /**
     * Records the movement.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     * @param tilesMoved tiles moved (<code>long</code>)
     */
    public synchronized void recordMovement(int sessionId, long tilesMoved) {
        if (tilesMoved < 0) {
            throw new IllegalArgumentException("Movement cannot be negative.");
        }

        PlayerData player = requirePlayer(sessionId);

        player.movesMade = Math.addExact(
                player.movesMade,
                tilesMoved
        );
    }

    /**
     * Records the suggestion.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     */
    public synchronized void recordSuggestion(int sessionId) {
        PlayerData player = requirePlayer(sessionId);
        player.suggestionsMade = Math.incrementExact(player.suggestionsMade);
    }

    /**
     * Records the accusation.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     * @param correct correct (<code>boolean</code>)
     */
    public synchronized void recordAccusation(int sessionId, boolean correct) {
        PlayerData player = requirePlayer(sessionId);

        if (correct) {
            player.correctAccusations =
                    Math.incrementExact(player.correctAccusations);
        } else {
            player.incorrectAccusations =
                    Math.incrementExact(player.incorrectAccusations);
        }
    }

    /**
     * Adds the points.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     * @param points points (<code>long</code>)
     */
    public synchronized void addPoints(int sessionId, long points) {
        if (points < 0) {
            throw new IllegalArgumentException("Points cannot be negative.");
        }

        PlayerData player = requirePlayer(sessionId);

        player.pointsEarned = Math.addExact(
                player.pointsEarned,
                points
        );
    }

    /**
     * Completes the match.
     * Execution is synchronized on the method's monitor.
     *
     * @param expectedMatchId expected match ID (<code>UUID</code>)
     * @param winnerSessionId winner session ID (<code>int</code>)
     * @param murderer murderer (<code>String</code>)
     * @param weapon weapon (<code>String</code>)
     * @param room room (<code>String</code>)
     * @return the resulting <code>NetworkMatchResult</code> value
     */
    public synchronized NetworkMatchResult completeMatch(
            UUID expectedMatchId,
            int winnerSessionId,
            String murderer,
            String weapon,
            String room
    ) {
        requireMatchId(expectedMatchId);

        if (winnerSessionId < -1) {
            throw new IllegalArgumentException("Invalid winner session ID.");
        }

        if (state == State.COMPLETED) {
            if (completedResult.getWinnerSessionId() != winnerSessionId
                    || !Objects.equals(completedResult.murderer(), murderer)
                    || !Objects.equals(completedResult.weapon(), weapon)
                    || !Objects.equals(completedResult.room(), room)) {
                throw new IllegalStateException("Conflicting match completion.");
            }

            return completedResult;
        }

        requireActiveMatch();

        UUID winnerId = null;

        if (winnerSessionId != -1) {
            PlayerData winner = requirePlayer(winnerSessionId);
            winnerId = winner.participant.profileId();
        }

        long finishedAt = Math.max(
                startedAt,
                System.currentTimeMillis()
        );

        long durationMillis = Math.max(
                0,
                TimeUnit.NANOSECONDS.toMillis(
                        System.nanoTime() - startNanos
                )
        );

        List<NetworkPlayerResult> results = new ArrayList<>();

        for (PlayerData player : players.values()) {
            results.add(player.snapshot(winnerId));
        }

        completedResult = new NetworkMatchResult(
                matchId,
                hostId,
                winnerId,
                startedAt,
                finishedAt,
                durationMillis,
                murderer,
                weapon,
                room,
                results
        );

        state = State.COMPLETED;

        return completedResult;
    }

    /**
     * Completes the without winner.
     * Delegates to <code>completeMatch</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param expectedMatchId expected match ID (<code>UUID</code>)
     * @param murderer murderer (<code>String</code>)
     * @param weapon weapon (<code>String</code>)
     * @param room room (<code>String</code>)
     * @return the resulting <code>NetworkMatchResult</code> value
     */
    public synchronized NetworkMatchResult completeWithoutWinner(
            UUID expectedMatchId,
            String murderer,
            String weapon,
            String room
    ) {
        return completeMatch(
                expectedMatchId,
                -1,
                murderer,
                weapon,
                room
        );
    }

    /**
     * Cancels the match.
     * Execution is synchronized on the method's monitor.
     *
     * @param expectedMatchId expected match ID (<code>UUID</code>)
     * @return the result of the check
     */
    public synchronized boolean cancelMatch(UUID expectedMatchId) {
        requireMatchId(expectedMatchId);

        if (state == State.CANCELLED) {
            return false;
        }

        requireActiveMatch();
        state = State.CANCELLED;

        return true;
    }

    /**
     * Resets the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void reset() {
        if (state == State.IN_PROGRESS) {
            throw new IllegalStateException("Cannot reset an active match.");
        }

        players.clear();
        matchId = null;
        hostId = null;
        startedAt = 0;
        startNanos = 0;
        completedResult = null;
        state = State.IDLE;
    }

    /**
     * Performs the require active match operation.
     */
    private void requireActiveMatch() {
        if (state != State.IN_PROGRESS) {
            throw new IllegalStateException("There is no active match.");
        }
    }

    /**
     * Performs the require match ID operation.
     *
     * @param expectedMatchId expected match ID (<code>UUID</code>)
     */
    private void requireMatchId(UUID expectedMatchId) {
        if (matchId == null || !matchId.equals(expectedMatchId)) {
            throw new IllegalArgumentException("Incorrect match UUID.");
        }
    }

    /**
     * Returns the result of the require player operation.
     *
     * @param sessionId session ID (<code>int</code>)
     * @return the resulting <code>PlayerData</code> value
     */
    private PlayerData requirePlayer(int sessionId) {
        requireActiveMatch();

        PlayerData player = players.get(sessionId);

        if (player == null) {
            throw new IllegalArgumentException(
                    "Unknown match participant: " + sessionId
            );
        }

        return player;
    }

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
     * Reports whether in progress applies.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether in progress applies
     */
    public synchronized boolean isInProgress() {
        return state == State.IN_PROGRESS;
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
     * Returns the host ID.
     * Reads <code>hostId</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the host ID
     */
    public synchronized UUID getHostId() {
        return hostId;
    }

    /**
     * Returns the started at.
     * Reads <code>startedAt</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the started at
     */
    public synchronized long getStartedAt() {
        return startedAt;
    }

    /**
     * Returns the player count.
     * Delegates to <code>players.size</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the player count
     */
    public synchronized int getPlayerCount() {
        return players.size();
    }

    /**
     * Returns the result of the contains player operation.
     * Delegates to <code>players.containsKey</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param sessionId session ID (<code>int</code>)
     * @return the result of the check
     */
    public synchronized boolean containsPlayer(int sessionId) {
        return players.containsKey(sessionId);
    }

    /**
     * Returns the completed result.
     * Delegates to <code>Optional.ofNullable</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the completed result
     */
    public synchronized Optional<NetworkMatchResult> getCompletedResult() {
        return Optional.ofNullable(completedResult);
    }

    /**
     * Returns the participants.
     * Execution is synchronized on the method's monitor.
     *
     * @return the participants
     */
    public synchronized List<Participant> getParticipants() {
        List<Participant> result = new ArrayList<>();

        for (PlayerData player : players.values()) {
            Participant participant = player.participant;

            result.add(new Participant(
                    participant.sessionId(),
                    participant.profileId(),
                    participant.displayName(),
                    player.characterName
            ));
        }

        return List.copyOf(result);
    }
}
