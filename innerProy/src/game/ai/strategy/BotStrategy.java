package game.ai.strategy;

import game.ai.core.BotDecision;
import game.ai.knowledge.BotKnowledge;
import game.ai.model.*;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Defines the contract for bot strategy.
 */
public interface BotStrategy {
    /**
     * Returns the result of the decide operation.
     *
     * @param state state (<code>BotSnapshot</code>)
     * @param knowledge knowledge (<code>BotKnowledge.View</code>)
     * @param random random (<code>RandomGenerator</code>)
     * @return the resulting <code>Optional&lt;BotDecision&gt;</code> value
     */
    Optional<BotDecision> decide(BotSnapshot state, BotKnowledge.View knowledge, RandomGenerator random);

    /**
     * Returns the result of the decision operation.
     *
     * @param state state (<code>BotSnapshot</code>)
     * @param action action (<code>BotAction</code>)
     * @param reason reason (<code>String</code>)
     * @return the resulting <code>BotDecision</code> value
     */
    static BotDecision decision(BotSnapshot state, BotAction action, String reason) {
        return new BotDecision(state.matchId(), state.playerId(), state.revision(), action, reason);
    }
}
