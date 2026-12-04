package game.ai.strategy;

import game.ai.core.BotDecision;
import game.ai.knowledge.BotKnowledge;
import game.ai.knowledge.BotKnowledge.KnowledgeConflictException;
import game.ai.deduction.DeductionEngine.DeductionResult;
import game.ai.deduction.ProbabilityEngine.Report;
import game.ai.model.*;
import game.ai.pathfinding.PathPlanner;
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
        return navigate(s, k, r, k.certainTheory().isPresent());
    }
    private Optional<BotDecision> navigate(BotSnapshot s, BotKnowledge.View k, RandomGenerator r, boolean ready) {
        if (PathPlanner.preferPassage(s, k, ready))
            return result(s, BotAction.passage(), "Use available passage to improve investigation route");
        if (s.canRoll()) return result(s, BotAction.roll(), "Roll to explore the board");
        var planned = PathPlanner.choose(s, k, ready, r);
        if (planned.isPresent()) {
            var plan = planned.get();
            return result(s, BotAction.move(plan.move()), "Route to " + plan.target() + "; estimated remaining distance " + plan.remainingDistance());
        }
        List<MoveOption> best = new ArrayList<>();
        int bestScore = Integer.MIN_VALUE;
        for (MoveOption m : ready && s.moves().stream().anyMatch(MoveOption::accusationRoom)
                ? s.moves().stream().filter(MoveOption::accusationRoom).toList()
                : StrategySupport.safeMoves(s, k)) {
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
        return navigate(state, refined, random, result.certainTheory().isPresent() || refined.certainTheory().isPresent());
    }

    public static final double MAX_ESTIMATED_ACCUSATION_RISK = 0.10;
    public static final double MIN_EFFECTIVE_SAMPLES = 128;

    public Optional<BotDecision> decide(BotSnapshot state, BotKnowledge.View knowledge, RandomGenerator random,
                                        Optional<DeductionResult> deduction, Optional<Report> probability) {
        if (!state.activeTurn()) return Optional.empty();
        if (deduction.isEmpty() || deduction.get().inconsistent() || deduction.get().certainTheory().isPresent()
                || probability.isEmpty() || probability.get().cancelled()
                || probability.get().effectiveSampleSize() < MIN_EFFECTIVE_SAMPLES)
            return decide(state, knowledge, random, deduction);
        Report report = probability.get();
        Set<Theory> possible = new HashSet<>(deduction.get().possibleTheories());
        Optional<Theory> bestTheory = report.probabilities().entrySet().stream()
                .filter(e -> possible.contains(e.getKey())).max(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
        if (bestTheory.isEmpty()) return decide(state, knowledge, random, deduction);
        Theory best = bestTheory.get();
        double risk = 1 - report.probability(best);
        if (state.mustAccuse()) return result(state, BotAction.accuse(best),
                String.format(Locale.ROOT, "Mandatory accusation; estimated risk %.1f%%", 100 * risk));
        if (state.canSuggest()) {
            var room = knowledge.catalogue().room(state.currentRoom());
            if (room.isPresent()) {
                List<Theory> choices = new ArrayList<>();
                double bestScore = Double.NEGATIVE_INFINITY;
                for (CardRef actor : knowledge.catalogue().cards(CardKind.ACTOR)) {
                    for (CardRef weapon : knowledge.catalogue().cards(CardKind.WEAPON)) {
                        Theory theory = new Theory(actor, weapon, room.get());
                        double score = report.informationGain(theory) + .05 * (report.probability(actor) + report.probability(weapon))
                                - (knowledge.attempted().contains(theory) ? .20 : 0);
                        if (score > bestScore + 1e-10) { choices.clear(); bestScore = score; }
                        if (Math.abs(score - bestScore) <= 1e-10) choices.add(theory);
                    }
                }
                Theory suggestion = StrategySupport.pick(choices, random);
                return result(state, BotAction.suggest(suggestion), String.format(Locale.ROOT,
                        "Estimated binary-refutation information gain %.3f bits", report.informationGain(suggestion)));
            }
        }
        if (risk <= MAX_ESTIMATED_ACCUSATION_RISK) {
            return navigate(state, knowledge, random, true);
        }
        return decide(state, knowledge, random, deduction);
    }
}
