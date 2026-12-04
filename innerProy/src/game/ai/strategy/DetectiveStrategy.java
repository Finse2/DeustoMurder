package game.ai.strategy;

import game.ai.core.BotDecision;
import game.ai.knowledge.BotKnowledge;
import game.ai.knowledge.BotKnowledge.KnowledgeConflictException;
import game.ai.deduction.DeductionEngine.DeductionResult;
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

    public Optional<BotDecision> decide(BotSnapshot state, BotKnowledge.View knowledge, RandomGenerator random,
                                        Optional<DeductionResult> deduction) {
        if (!state.activeTurn()) return Optional.empty();
        if (deduction.isEmpty()) return decide(state, knowledge, random);
        if (deduction.get().inconsistent()) throw new KnowledgeConflictException("No deal satisfies the observed evidence");
        DeductionResult result = deduction.get();
        if (state.mustAccuse()) {
            List<Theory> candidates = result.feasible().isEmpty() ? result.unresolved() : result.feasible();
            Theory theory = StrategySupport.pick(candidates, random);
            return Optional.of(BotStrategy.decision(state, BotAction.accuse(theory),
                    result.certainTheory().isPresent() ? "Unique globally consistent solution" : result.feasible().isEmpty() ? "Mandatory accusation; theory not disproved within budget" : "Mandatory accusation; select a verified consistent theory"));
        }
        Set<CardRef> excluded = new LinkedHashSet<>(knowledge.excluded());
        Set<CardRef> possible = result.possibleSolutionCards();
        for (CardRef card : knowledge.catalogue().all()) if (!possible.contains(card)) excluded.add(card);
        BotKnowledge.View refined = new BotKnowledge.View(knowledge.catalogue(), excluded, knowledge.attempted(), knowledge.visits());
        if (state.canSuggest()) {
            Optional<CardRef> room = knowledge.catalogue().room(state.currentRoom());
            if (room.isPresent()) {
                List<Theory> best = new ArrayList<>();
                int max = Integer.MIN_VALUE;
                for (CardRef actor : knowledge.catalogue().cards(CardKind.ACTOR)) {
                    for (CardRef weapon : knowledge.catalogue().cards(CardKind.WEAPON)) {
                        Theory theory = new Theory(actor, weapon, room.get());
                        int score = (possible.contains(actor) ? 4 : 0) + (possible.contains(weapon) ? 4 : 0)
                                - (knowledge.attempted().contains(theory) ? 12 : 0);
                        if (score > max) { best.clear(); max = score; }
                        if (score == max) best.add(theory);
                    }
                }
                return Optional.of(BotStrategy.decision(state, BotAction.suggest(StrategySupport.pick(best, random)),
                        "Investigate globally possible cards and avoid repeated theories"));
            }
        }
        return decide(state, refined, random);
    }
}
