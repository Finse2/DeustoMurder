package game.ai.strategy;

import game.ai.core.BotDecision;
import game.ai.knowledge.BotKnowledge;
import game.ai.model.*;
import java.util.Optional;
import java.util.random.RandomGenerator;

public interface BotStrategy {
    Optional<BotDecision> decide(BotSnapshot state, BotKnowledge.View knowledge, RandomGenerator random);

    static BotDecision decision(BotSnapshot state, BotAction action, String reason) {
        return new BotDecision(state.matchId(), state.playerId(), state.revision(), action, reason);
    }
}
