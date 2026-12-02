
package Networking.match;

import java.io.Serializable;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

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

    private static final long serialVersionUID = 1L;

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

    public Optional<NetworkPlayerResult> getPlayer(UUID profileId) {
        return players.stream()
                .filter(player -> player.profileId().equals(profileId))
                .findFirst();
    }

    public Optional<NetworkPlayerResult> getPlayer(int sessionId) {
        return players.stream()
                .filter(player -> player.sessionId() == sessionId)
                .findFirst();
    }

    public boolean hasWinner() {
        return winnerId != null;
    }

    public NetworkPlayerResult getWinner() {
        return hasWinner() ? getPlayer(winnerId).orElseThrow() : null;
    }

    public String getWinnerName() {
        NetworkPlayerResult winner = getWinner();
        return winner == null ? "No winner" : winner.displayName();
    }

    public int getWinnerSessionId() {
        NetworkPlayerResult winner = getWinner();
        return winner == null ? -1 : winner.sessionId();
    }

    public int getPlayerCount() {
        return players.size();
    }

    public Duration getDuration() {
        return Duration.ofMillis(durationMillis);
    }

    public boolean containsPlayer(UUID profileId) {
        return getPlayer(profileId).isPresent();
    }

    public boolean isWinner(UUID profileId) {
        return winnerId != null && winnerId.equals(profileId);
    }
}
