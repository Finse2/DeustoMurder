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

    public static PendingAchievementResult from(
            GameOverPacket packet, UUID playerId, int sessionId) {
        Objects.requireNonNull(packet);
        if (!packet.isConfirmed()) {
            throw new IllegalArgumentException("Unconfirmed match result.");
        }
        return new PendingAchievementResult(packet.getMatchResult(),
                packet.getAchievementResult(), playerId, sessionId);
    }

    public UUID matchId() { return match.matchId(); }
    public long finishedAt() { return match.finishedAt(); }
    public GameOverPacket toPacket() { return new GameOverPacket(match, evidence); }
}
