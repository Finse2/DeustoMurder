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

/**
 * Represents the detective strategy.
 * Implements <code>BotStrategy</code>.
 */
public final class DetectiveStrategy implements BotStrategy {
    /**
     * Returns the result of the decide operation.
     *
     * @param s s (<code>BotSnapshot</code>)
     * @param k k (<code>BotKnowledge.View</code>)
     * @param r r (<code>RandomGenerator</code>)
     * @return the resulting <code>Optional&lt;BotDecision&gt;</code> value
     */
    @Override public Optional<BotDecision> decide(BotSnapshot s, BotKnowledge.View k, RandomGenerator r) {
        if (!s.activeTurn()) return Optional.empty();
        if (s.mustAccuse()) return result(s, BotAction.accuse(StrategySupport.accusation(k, r)), "Mandatory accusation; use best known candidates");
        if (s.refutationOrder().map(List::isEmpty).orElse(false)) return navigate(s, k, r, true);
        if (s.canSuggest()) {
            var theory = StrategySupport.suggestion(s, k, r, true);
            if (theory.isPresent()) return result(s, BotAction.suggest(theory.get()), "Prefer untested unknown cards");
        }
        return navigate(s, k, r, k.certainTheory().isPresent());
    }
    /**
     * Returns the result of the navigate operation.
     *
     * @param s s (<code>BotSnapshot</code>)
     * @param k k (<code>BotKnowledge.View</code>)
     * @param r r (<code>RandomGenerator</code>)
     * @param ready ready (<code>boolean</code>)
     * @return the resulting <code>Optional&lt;BotDecision&gt;</code> value
     */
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
    /**
     * Returns the result of the result operation.
     * Delegates to <code>Optional.of</code>.
     *
     * @param s s (<code>BotSnapshot</code>)
     * @param action action (<code>BotAction</code>)
     * @param reason reason (<code>String</code>)
     * @return the resulting <code>Optional&lt;BotDecision&gt;</code> value
     */
    private Optional<BotDecision> result(BotSnapshot s, BotAction action, String reason) {
        return Optional.of(BotStrategy.decision(s, action, reason));
    }

    /**
     * Returns the result of the decide operation.
     *
     * @param state state (<code>BotSnapshot</code>)
     * @param knowledge knowledge (<code>BotKnowledge.View</code>)
     * @param random random (<code>RandomGenerator</code>)
     * @param deduction deduction (<code>Optional&lt;DeductionResult&gt;</code>)
     * @return the resulting <code>Optional&lt;BotDecision&gt;</code> value
     */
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
        BotKnowledge.View refined = knowledge.withExcluded(excluded);
        if (state.refutationOrder().map(List::isEmpty).orElse(false)) return navigate(state, refined, random, true);
        if (state.canSuggest()) {
            Optional<CardRef> room = knowledge.catalogue().room(state.currentRoom());
            if (room.isPresent()) {
                List<Theory> best = new ArrayList<>();
                int max = Integer.MIN_VALUE;
                for (CardRef actor : knowledge.catalogue().cards(CardKind.ACTOR)) {
                    for (CardRef weapon : knowledge.catalogue().cards(CardKind.WEAPON)) {
                        Theory theory = new Theory(actor, weapon, room.get());
                        int score = probeValue(refined, actor) + probeValue(refined, weapon)
                                - 12 * Math.min(3, knowledge.attempts(theory));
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

    /**
     * Returns the result of the probe value operation.
     *
     * @param knowledge knowledge (<code>BotKnowledge.View</code>)
     * @param card card (<code>CardRef</code>)
     * @return the resulting <code>int</code> value
     */
    private static int probeValue(BotKnowledge.View knowledge, CardRef card) {
        if (!knowledge.excluded().contains(card)) return 4;
        // A known own/public card cannot mask another category by triggering a rival refutation.
        return knowledge.safeControl(card) && knowledge.candidates(card.kind()).size() == 1 ? 4 : 0;
    }

    /** Rank informative questions, accounting for repeat attempts and the authoritative eligible order. */
    private static double investigationScore(BotSnapshot state, BotKnowledge.View knowledge, Report report, Theory theory) {
        double gain;
        double novelty = 0;
        if (state.refutationOrder().isPresent()) {
            var value = report.evaluate(theory, state.refutationOrder().get(), knowledge.excluded());
            gain = value.informationGain();
            novelty = value.newCardProbability();
        } else gain = report.informationGain(theory);
        return gain + .35 * novelty + .05 * (report.probability(theory.actor()) + report.probability(theory.weapon()))
                - .20 * Math.min(5, knowledge.attempts(theory));
    }

    /** Max estimated accusation risk stored as <code>double</code>. */
    public static final double MAX_ESTIMATED_ACCUSATION_RISK = 0.10;
    /** Min effective samples stored as <code>double</code>. */
    public static final double MIN_EFFECTIVE_SAMPLES = 128;

    /**
     * Returns the result of the decide operation.
     *
     * @param state state (<code>BotSnapshot</code>)
     * @param knowledge knowledge (<code>BotKnowledge.View</code>)
     * @param random random (<code>RandomGenerator</code>)
     * @param deduction deduction (<code>Optional&lt;DeductionResult&gt;</code>)
     * @param probability probability (<code>Optional&lt;Report&gt;</code>)
     * @return the resulting <code>Optional&lt;BotDecision&gt;</code> value
     */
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
        if (state.refutationOrder().map(List::isEmpty).orElse(false)) return navigate(state, knowledge, random, true);
        if (state.canSuggest()) {
            var room = knowledge.catalogue().room(state.currentRoom());
            if (room.isPresent()) {
                List<Theory> choices = new ArrayList<>();
                double bestScore = Double.NEGATIVE_INFINITY;
                for (CardRef actor : knowledge.catalogue().cards(CardKind.ACTOR)) {
                    for (CardRef weapon : knowledge.catalogue().cards(CardKind.WEAPON)) {
                        Theory theory = new Theory(actor, weapon, room.get());
                        double score = investigationScore(state, knowledge, report, theory);
                        if (score > bestScore + 1e-10) { choices.clear(); bestScore = score; }
                        if (Math.abs(score - bestScore) <= 1e-10) choices.add(theory);
                    }
                }
                Theory suggestion = StrategySupport.pick(choices, random);
                return result(state, BotAction.suggest(suggestion), String.format(Locale.ROOT,
                        "Estimated investigation score %.3f (%s)", investigationScore(state, knowledge, report, suggestion),
                        state.refutationOrder().isPresent() ? "ordered refutations" : "binary refutation fallback"));
            }
        }
        if (risk <= MAX_ESTIMATED_ACCUSATION_RISK) {
            return navigate(state, knowledge, random, true);
        }
        return decide(state, knowledge, random, deduction);
    }
}
