package game.ai.strategy;

import game.ai.core.BotDecision;
import game.ai.knowledge.BotKnowledge;
import game.ai.model.*;
import java.util.*;
import java.util.random.RandomGenerator;

public final class DetectiveStrategy implements BotStrategy {
    @Override public Optional<BotDecision> decide(BotSnapshot s, BotKnowledge.View k, RandomGenerator r) {
        if (!s.activeTurn()) return Optional.empty();
        if (s.mustAccuse()) return result(s, BotAction.accuse(StrategySupport.accusation(k, r)), "Mandatory accusation; use best known candidates");
        if (s.canSuggest()) {
            var theory = StrategySupport.suggestion(s, k, r, true);
            if (theory.isPresent()) return result(s, BotAction.suggest(theory.get()), "Prefer untested unknown cards");
        }
        if (s.passageDestination() != null && (!s.canRoll() || (k.certainTheory().isEmpty() && k.visits(s.passageDestination()) == 0)))
            return result(s, BotAction.passage(), "Explore a new room via secret passage");
        if (s.canRoll()) return result(s, BotAction.roll(), "Roll to explore the board");
        List<MoveOption> best = new ArrayList<>();
        int bestScore = Integer.MIN_VALUE;
        for (MoveOption m : StrategySupport.safeMoves(s, k)) {
            int score = m.accusationRoom() ? 10000 : m.roomName() == null ? m.distance() : 100 - 8 * Math.min(10, k.visits(m.roomName())) - m.distance();
            if (score > bestScore) { best.clear(); bestScore = score; }
            if (score == bestScore) best.add(m);
        }
        if (!best.isEmpty()) return result(s, BotAction.move(StrategySupport.pick(best, r)), "Prefer unvisited rooms and valid routes");
        if (s.canEnd()) return result(s, BotAction.end(), "End turn safely");
        return Optional.empty();
    }
    private Optional<BotDecision> result(BotSnapshot s, BotAction action, String reason) {
        return Optional.of(BotStrategy.decision(s, action, reason));
    }
}
