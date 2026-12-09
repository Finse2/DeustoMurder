
package Networking.match;

import java.io.Serializable;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Represents the data record for network match result.
 * Implements <code>Serializable</code>.
 * @param matchId match ID (<code>UUID</code>)
 * @param hostId host ID (<code>UUID</code>)
 * @param winnerId winner ID (<code>UUID</code>)
 * @param startedAt started at (<code>long</code>)
 * @param finishedAt finished at (<code>long</code>)
 * @param durationMillis duration millis (<code>long</code>)
 * @param murderer murderer (<code>String</code>)
 * @param weapon weapon (<code>String</code>)
 * @param room room (<code>String</code>)
 * @param players players (<code>List&lt;NetworkPlayerResult&gt;</code>)
 */
public record NetworkMatchResult(
        UUID matchId,
        UUID hostId,
        UUID winnerId,
        long startedAt,
        long finishedAt,
        long durationMillis,
        String murderer,
        String weapon,
        String room,
        List<NetworkPlayerResult> players
) implements Serializable {

    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID = 1L;

    /**
     * Creates a new <code>NetworkMatchResult</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param hostId host ID (<code>UUID</code>)
     * @param winnerId winner ID (<code>UUID</code>)
     * @param startedAt started at (<code>long</code>)
     * @param finishedAt finished at (<code>long</code>)
     * @param durationMillis duration millis (<code>long</code>)
     * @param murderer murderer (<code>String</code>)
     * @param weapon weapon (<code>String</code>)
     * @param room room (<code>String</code>)
     * @param players players (<code>List&lt;NetworkPlayerResult&gt;</code>)
     */
    public NetworkMatchResult {
        Objects.requireNonNull(matchId);
        Objects.requireNonNull(hostId);
        Objects.requireNonNull(players);

        if (startedAt < 0
                || finishedAt < startedAt
                || durationMillis < 0) {
            throw new IllegalArgumentException("Invalid match timestamps.");
        }

        players = List.copyOf(players);

        if (players.size() < 2) {
            throw new IllegalArgumentException("A match requires at least two players.");
        }

        Set<UUID> profileIds = new HashSet<>();
        Set<Integer> sessionIds = new HashSet<>();
        int winnerCount = 0;

        for (NetworkPlayerResult player : players) {
            if (!profileIds.add(player.profileId())) {
                throw new IllegalArgumentException("Duplicate player profile.");
            }

            if (!sessionIds.add(player.sessionId())) {
                throw new IllegalArgumentException("Duplicate session ID.");
            }

            if (player.hasWon()) {
                winnerCount++;

                if (!Objects.equals(winnerId, player.profileId())) {
                    throw new IllegalArgumentException("Winner identity mismatch.");
                }
            }
        }

        if (!profileIds.contains(hostId)) {
            throw new IllegalArgumentException("Host is not a match participant.");
        }

        if (winnerId == null) {
            if (winnerCount != 0) {
                throw new IllegalArgumentException("A match without winner cannot contain winning players.");
            }
        } else if (winnerCount != 1 || !profileIds.contains(winnerId)) {
            throw new IllegalArgumentException("Invalid match winner.");
        }
    }

    /**
     * Returns the player.
     *
     * @param profileId profile ID (<code>UUID</code>)
     * @return the player
     */
    public Optional<NetworkPlayerResult> getPlayer(UUID profileId) {
        return players.stream()
                .filter(player -> player.profileId().equals(profileId))
                .findFirst();
    }

    /**
     * Returns the player.
     *
     * @param sessionId session ID (<code>int</code>)
     * @return the player
     */
    public Optional<NetworkPlayerResult> getPlayer(int sessionId) {
        return players.stream()
                .filter(player -> player.sessionId() == sessionId)
                .findFirst();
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
     * Returns the winner.
     *
     * @return the winner
     */
    public NetworkPlayerResult getWinner() {
        return hasWinner() ? getPlayer(winnerId).orElseThrow() : null;
    }

    /**
     * Returns the winner name.
     *
     * @return the winner name
     */
    public String getWinnerName() {
        NetworkPlayerResult winner = getWinner();
        return winner == null ? "No winner" : winner.displayName();
    }

    /**
     * Returns the winner session ID.
     *
     * @return the winner session ID
     */
    public int getWinnerSessionId() {
        NetworkPlayerResult winner = getWinner();
        return winner == null ? -1 : winner.sessionId();
    }

    /**
     * Returns the player count.
     * Delegates to <code>players.size</code>.
     *
     * @return the player count
     */
    public int getPlayerCount() {
        return players.size();
    }

    /**
     * Returns the duration.
     * Delegates to <code>Duration.ofMillis</code>.
     *
     * @return the duration
     */
    public Duration getDuration() {
        return Duration.ofMillis(durationMillis);
    }

    /**
     * Returns the result of the contains player operation.
     *
     * @param profileId profile ID (<code>UUID</code>)
     * @return the result of the check
     */
    public boolean containsPlayer(UUID profileId) {
        return getPlayer(profileId).isPresent();
    }

    /**
     * Reports whether winner applies.
     *
     * @param profileId profile ID (<code>UUID</code>)
     * @return whether winner applies
     */
    public boolean isWinner(UUID profileId) {
        return winnerId != null && winnerId.equals(profileId);
    }
}
