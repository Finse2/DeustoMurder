package game.ai.deduction;

import game.ai.knowledge.BotKnowledge.*;
import game.ai.model.*;
import java.util.*;

/** Importance sampling under a uniform prior over complete, legal card deals. */
public final class ProbabilityEngine {
    public static final int DEFAULT_ATTEMPTS = 2048;
    public static final long DEFAULT_NODE_BUDGET = 80_000;
    private final int attemptLimit;
    private final long nodeBudget;

    public ProbabilityEngine() { this(DEFAULT_ATTEMPTS, DEFAULT_NODE_BUDGET); }
    public ProbabilityEngine(int attemptLimit, long nodeBudget) {
        if (attemptLimit < 0 || nodeBudget < 0) throw new IllegalArgumentException("Negative sampling budget");
        this.attemptLimit = attemptLimit;
        this.nodeBudget = nodeBudget;
    }

    public Report estimate(OwnershipSnapshot snapshot, Map<Integer,Integer> handSizes, int observerId, long seed) {
        Objects.requireNonNull(snapshot);
        var problem = new DeductionEngine.Problem(snapshot, handSizes);
        int observerBit = problem.bit(CardOwner.player(observerId));
        int opponents = 0;
        for (int id : handSizes.keySet()) if (id != observerId) opponents |= problem.bit(CardOwner.player(id));
        if (observerBit == 0) throw new IllegalArgumentException("Unknown observer");
        Random random = new Random(seed);
        List<Sample> samples = new ArrayList<>();
        long nodes = 0;
        int attempts = 0;
        boolean cancelled = false;
        // Each attempt is a fresh independent proposal. Dead ends have zero weight.
        outer: while (attempts < attemptLimit && nodes < nodeBudget) {
            if (Thread.currentThread().isInterrupted()) { cancelled = true; break; }
            attempts++;
            int[] domains = problem.initial.clone();
            double logWeight = 0;
            while (true) {
                if (Thread.currentThread().isInterrupted()) { cancelled = true; break outer; }
                if (nodes >= nodeBudget) break outer;
                nodes++;
                if (!problem.propagate(domains)) break;
                int chosen = -1, smallest = Integer.MAX_VALUE;
                for (int i = 0; i < domains.length; i++) {
                    int count = Integer.bitCount(domains[i]);
                    if (count > 1 && (count < smallest || (count == smallest && problem.pressure[i] > problem.pressure[chosen]))) {
                        chosen = i;
                        smallest = count;
                    }
                }
                if (chosen < 0) {
                    CardRef actor = null, weapon = null, room = null;
                    long opponentCards = 0;
                    for (int i = 0; i < domains.length; i++) {
                        if ((domains[i] & opponents) != 0) opponentCards |= 1L << i;
                        if (domains[i] != problem.solutionBit) continue;
                        CardRef card = problem.cards.get(i);
                        switch (card.kind()) {
                            case ACTOR -> actor = card;
                            case WEAPON -> weapon = card;
                            case ROOM -> room = card;
                        }
                    }
                    samples.add(new Sample(new Theory(actor, weapon, room), opponentCards, logWeight));
                    break;
                }
                // Inverse proposal probability: product of the number of choices.
                // Log weights prevent overflow for larger catalogues.
                logWeight += Math.log(smallest);
                int remaining = domains[chosen];
                int selection = random.nextInt(smallest);
                while (selection-- > 0) remaining &= remaining - 1;
                domains[chosen] = Integer.lowestOneBit(remaining);
            }
        }
        return new Report(problem.cardIndex, samples, attempts, nodes, cancelled);
    }

    private record Sample(Theory theory, long opponentCards, double logWeight) {}
    private record WeightedSample(Theory theory, long opponentCards, double weight) {}

    /** Immutable estimate. Zero sampled mass is not proof of impossibility. */
    public static final class Report {
        private final Map<CardRef,Integer> cardIndex;
        private final List<WeightedSample> samples;
        private final Map<Theory,Double> probabilities;
        private final Map<CardRef,Double> marginals;
        private final int attempts;
        private final long visitedNodes;
        private final boolean cancelled;
        private final double effectiveSampleSize;
        private final double entropy;

        private Report(Map<CardRef,Integer> index, List<Sample> raw, int attempts, long nodes, boolean cancelled) {
            this.cardIndex = Map.copyOf(index);
            this.attempts = attempts;
            this.visitedNodes = nodes;
            this.cancelled = cancelled;
            double max = raw.stream().mapToDouble(Sample::logWeight).max().orElse(0);
            double total = raw.stream().mapToDouble(s -> Math.exp(s.logWeight() - max)).sum();
            List<WeightedSample> weighted = new ArrayList<>();
            Map<Theory,Double> theories = new LinkedHashMap<>();
            Map<CardRef,Double> cards = new HashMap<>();
            double squared = 0;
            for (Sample sample : raw) {
                double weight = Math.exp(sample.logWeight() - max) / total;
                weighted.add(new WeightedSample(sample.theory(), sample.opponentCards(), weight));
                theories.merge(sample.theory(), weight, Double::sum);
                for (CardRef card : sample.theory().cards()) cards.merge(card, weight, Double::sum);
                squared += weight * weight;
            }
            samples = List.copyOf(weighted);
            probabilities = Collections.unmodifiableMap(theories);
            marginals = Map.copyOf(cards);
            effectiveSampleSize = squared == 0 ? 0 : Math.min(raw.size(), 1 / squared);
            entropy = theories.values().stream().mapToDouble(ProbabilityEngine::entropyTerm).sum();
        }
        public int attempts() { return attempts; }
        public int acceptedSamples() { return samples.size(); }
        public long visitedNodes() { return visitedNodes; }
        public boolean cancelled() { return cancelled; }
        public boolean available() { return !samples.isEmpty(); }
        public double effectiveSampleSize() { return effectiveSampleSize; }
        public double entropy() { return entropy; }
        public Map<Theory,Double> probabilities() { return probabilities; }
        public double probability(Theory theory) { return clamp(probabilities.getOrDefault(theory, 0.0)); }
        public double probability(CardRef card) { return clamp(marginals.getOrDefault(card, 0.0)); }
        public Optional<Theory> bestTheory() {
            return probabilities.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
        }
        public OptionalDouble estimatedRisk(Theory theory) {
            return available() ? OptionalDouble.of(1 - probability(theory)) : OptionalDouble.empty();
        }
        /** Mutual information with a hypothetical binary outcome: any other player can refute.
         *  Not a model of actual turn order, eliminated players or the exact card shown. */
        public double informationGain(Theory suggestion) {
            long mask = 0;
            for (CardRef card : suggestion.cards()) {
                Integer index = cardIndex.get(card);
                if (index == null) throw new IllegalArgumentException("Unknown suggestion card: " + card);
                mask |= 1L << index;
            }
            if (!available()) return 0;
            Map<Theory,Double> yes = new HashMap<>(), no = new HashMap<>();
            double refuted = 0, notRefuted = 0;
            for (WeightedSample sample : samples) {
                boolean canRefute = (sample.opponentCards() & mask) != 0;
                (canRefute ? yes : no).merge(sample.theory(), sample.weight(), Double::sum);
                if (canRefute) refuted += sample.weight(); else notRefuted += sample.weight();
            }
            double conditional = conditionalEntropy(yes, refuted) + conditionalEntropy(no, notRefuted);
            return Math.max(0, Math.min(1, entropy - conditional));
        }
        private static double conditionalEntropy(Map<Theory,Double> joint, double mass) {
            if (mass <= 0) return 0;
            return mass * joint.values().stream().mapToDouble(p -> entropyTerm(p / mass)).sum();
        }
    }
    private static double entropyTerm(double p) { return p <= 0 ? 0 : -p * Math.log(p) / Math.log(2); }
    private static double clamp(double p) { return Math.max(0, Math.min(1, p)); }
}
