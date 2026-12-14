package achievements;

import Networking.match.NetworkAchievementResult;
import Networking.match.NetworkMatchResult;
import Networking.packets.GameOverPacket;
import java.util.Objects;
import java.util.UUID;

/** Validated match evidence, independent of the lifetime of a network connection. */
public record PendingAchievementResult(
        NetworkMatchResult match,
        NetworkAchievementResult evidence,
        UUID playerId,
        int sessionId
) {
    /**
     * Creates a new <code>PendingAchievementResult</code>.
     *
     * @param match match (<code>NetworkMatchResult</code>)
     * @param evidence evidence (<code>NetworkAchievementResult</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param sessionId session ID (<code>int</code>)
     */
    public PendingAchievementResult {
        Objects.requireNonNull(match);
        Objects.requireNonNull(playerId);
        var player = match.getPlayer(sessionId).orElseThrow(() ->
                new IllegalArgumentException("Local session did not participate."));
        if (!player.profileId().equals(playerId)) {
            throw new IllegalArgumentException("Local profile identity mismatch.");
        }
        if (evidence != null) {
            evidence.validateAgainst(match);
            if (!playerId.equals(evidence.playerId())) {
                throw new IllegalArgumentException("Evidence addressed to another player.");
            }
        }
    }

    /**
     * Returns the result of the from operation.
     *
     * @param packet packet (<code>GameOverPacket</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param sessionId session ID (<code>int</code>)
     * @return the resulting <code>PendingAchievementResult</code> value
     */
    public static PendingAchievementResult from(
            GameOverPacket packet, UUID playerId, int sessionId) {
        Objects.requireNonNull(packet);
        if (!packet.isConfirmed()) {
            throw new IllegalArgumentException("Unconfirmed match result.");
        }
        if (packet.isPracticeMatch()) throw new IllegalArgumentException("Practice results cannot be journaled.");
        return new PendingAchievementResult(packet.getMatchResult(),
                packet.getAchievementResult(), playerId, sessionId);
    }

    /**
     * Returns the result of <code>match.matchId</code>.
     *
     * @return the resulting <code>UUID</code> value
     */
    public UUID matchId() { return match.matchId(); }
    /**
     * Returns the result of <code>match.finishedAt</code>.
     *
     * @return the resulting <code>long</code> value
     */
    public long finishedAt() { return match.finishedAt(); }
    /**
     * Converts this value to packet.
     *
     * @return the resulting <code>GameOverPacket</code> value
     */
    public GameOverPacket toPacket() { return new GameOverPacket(match, evidence); }
}
