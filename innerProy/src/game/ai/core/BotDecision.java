package game.ai.core;

import game.ai.model.*;
import java.util.Objects;
import java.util.UUID;

public record BotDecision(UUID matchId, int playerId, long revision, BotAction action, String reason) {
    public BotDecision {
        Objects.requireNonNull(matchId);
        Objects.requireNonNull(action);
        Objects.requireNonNull(reason);
    }
    public boolean matches(BotSnapshot current, CardCatalogue catalogue) {
        return matchId.equals(current.matchId()) && playerId == current.playerId()
                && revision == current.revision() && current.allows(action, catalogue);
    }
}
