package game.ai.strategy;

import game.ai.core.BotDecision;
import game.ai.knowledge.BotKnowledge;
import game.ai.model.*;
import java.util.Optional;
import java.util.List;
import java.util.random.RandomGenerator;

public final class RookieStrategy implements BotStrategy {
    @Override public Optional<BotDecision> decide(BotSnapshot s, BotKnowledge.View k, RandomGenerator r) {
        if (!s.activeTurn()) return Optional.empty();
        if (s.mustAccuse()) return result(s, BotAction.accuse(StrategySupport.accusation(k, r)), "Mandatory accusation");
        if (s.refutationOrder().map(List::isEmpty).orElse(false)) return new DetectiveStrategy().decide(s, k, r);
        if (s.canSuggest()) {
            var theory = StrategySupport.suggestion(s, k, r, false);
            if (theory.isPresent()) return result(s, BotAction.suggest(theory.get()), "Random legal suggestion");
        }
        if (s.passageDestination() != null && (!s.canRoll() || r.nextBoolean())) return result(s, BotAction.passage(), "Secret passage");
        if (s.canRoll()) return result(s, BotAction.roll(), "Roll available");
        var moves = StrategySupport.safeMoves(s, k);
        if (!moves.isEmpty()) return result(s, BotAction.move(StrategySupport.pick(moves, r)), "Random legal move");
        if (s.canEnd()) return result(s, BotAction.end(), "End turn safely");
        return Optional.empty();
    }
    private Optional<BotDecision> result(BotSnapshot s, BotAction action, String reason) {
        return Optional.of(BotStrategy.decision(s, action, reason));
    }
}
