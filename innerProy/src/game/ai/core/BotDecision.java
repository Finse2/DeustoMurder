package game.ai.core;

import game.ai.model.*;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents the data record for bot decision.
 * @param matchId match ID (<code>UUID</code>)
 * @param playerId player ID (<code>int</code>)
 * @param revision revision (<code>long</code>)
 * @param action action (<code>BotAction</code>)
 * @param reason reason (<code>String</code>)
 */
public record BotDecision(UUID matchId, int playerId, long revision, BotAction action, String reason) {
    /**
     * Creates a new <code>BotDecision</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param playerId player ID (<code>int</code>)
     * @param revision revision (<code>long</code>)
     * @param action action (<code>BotAction</code>)
     * @param reason reason (<code>String</code>)
     */
    public BotDecision {
        Objects.requireNonNull(matchId);
        Objects.requireNonNull(action);
        Objects.requireNonNull(reason);
    }
    /**
     * Returns the result of the matches operation.
     *
     * @param current current (<code>BotSnapshot</code>)
     * @param catalogue catalogue (<code>CardCatalogue</code>)
     * @return the result of the check
     */
    public boolean matches(BotSnapshot current, CardCatalogue catalogue) {
        return matchId.equals(current.matchId()) && playerId == current.playerId()
                && revision == current.revision() && current.allows(action, catalogue);
    }
}
