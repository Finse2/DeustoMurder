package game.ai.deduction;

import game.ai.knowledge.BotKnowledge.*;
import game.ai.model.*;
import java.util.*;

/** Importance sampling under a uniform prior over complete, legal card deals. */
// La estimación utiliza restricciones de posesión compartidas con el
// motor de deducción.
// Los límites de intentos y nodos se validan al construir el
// estimador.
// Estima la distribución de teorías mediante muestreo ponderado de repartos compatibles.
// Complementa la deducción exacta cuando varias soluciones siguen siendo posibles.
// Las probabilidades son estimaciones, no una confirmación de la solución real.
public final class ProbabilityEngine {
    /** Default attempts stored as <code>int</code>. */
    public static final int DEFAULT_ATTEMPTS = 2048;
    /** Default node budget stored as <code>long</code>. */
    public static final long DEFAULT_NODE_BUDGET = 80_000;
    /** Attempt limit stored as <code>int</code>. */
    private final int attemptLimit;
    /** Node budget stored as <code>long</code>. */
    private final long nodeBudget;

    /**
     * Creates a new <code>ProbabilityEngine</code>.
     */
    public ProbabilityEngine() { this(DEFAULT_ATTEMPTS, DEFAULT_NODE_BUDGET); }
    /**
     * Creates a new <code>ProbabilityEngine</code>.
     *
     * @param attemptLimit attempt limit (<code>int</code>)
     * @param nodeBudget node budget (<code>long</code>)
     */
    public ProbabilityEngine(int attemptLimit, long nodeBudget) {
        if (attemptLimit < 0 || nodeBudget < 0) throw new IllegalArgumentException("Negative sampling budget");
        this.attemptLimit = attemptLimit;
        this.nodeBudget = nodeBudget;
    }

    // Se construye una máscara que representa a los adversarios del
    // observador.
    // Los identificadores de esos adversarios permiten distinguir quién
    // podría responder a cada sospecha.
    // El cálculo parte del conocimiento del observador, no de las manos reales ocultas.
    // La semilla permite reproducir la secuencia de propuestas en condiciones equivalentes.
    /**
     * Returns the result of the estimate operation.
     *
     * @param snapshot snapshot (<code>OwnershipSnapshot</code>)
     * @param handSizes hand sizes (<code>Map&lt;Integer, Integer&gt;</code>)
     * @param observerId observer ID (<code>int</code>)
     * @param seed seed (<code>long</code>)
     * @return the resulting <code>Report</code> value
     */
    public Report estimate(OwnershipSnapshot snapshot, Map<Integer,Integer> handSizes, int observerId, long seed) {
        Objects.requireNonNull(snapshot);
        var problem = new DeductionEngine.Problem(snapshot, handSizes);
        int observerBit = problem.bit(CardOwner.player(observerId));
        int opponents = 0;
        List<Integer> opponentIds = handSizes.keySet().stream().filter(id -> id != observerId).sorted().toList();
        int[] opponentBits = opponentIds.stream().mapToInt(id -> problem.bit(CardOwner.player(id))).toArray();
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
                // Cada intento parte de una copia de los dominios iniciales.
                // La interrupción del hilo queda reflejada en el resultado mediante el
                // indicador de cancelación.
                // El límite de nodos restringe el coste total de la estimación.
                // Se aplica a la búsqueda conjunta de muestras, además del límite de intentos.
                if (nodes >= nodeBudget) break outer;
                nodes++;
                // La selección de la siguiente carta favorece dominios pequeños y
                // restricciones de refutación.
                // Solo se conserva una muestra cuando se obtiene una asignación
                // completa coherente.
                // Una propuesta que contradice las restricciones no representa un reparto válido.
                // Se abandona ese intento y no se añade como muestra de una solución.
                if (!problem.propagate(domains)) break;
                int chosen = -1, smallest = Integer.MAX_VALUE;
                for (int i = 0; i < domains.length; i++) {
                    int count = Integer.bitCount(domains[i]);
                    if (count > 1 && (count < smallest || (count == smallest && problem.pressure[i] > problem.pressure[chosen]))) {
                        chosen = i;
                        smallest = count;
                    }
                }
                // Las manos de adversarios se codifican con máscaras largas de cartas.
                // Esto facilita consultar posteriormente qué cartas coinciden con una
                // teoría propuesta.
                // Cuando ya no quedan dominios con varias alternativas, la asignación está determinada.
                // Se extraen la teoría y las posesiones necesarias para evaluar futuras sospechas.
                if (chosen < 0) {
                    CardRef actor = null, weapon = null, room = null;
                    long opponentCards = 0;
                    long[] hands = new long[opponentBits.length];
                    for (int i = 0; i < domains.length; i++) {
                        if ((domains[i] & opponents) != 0) opponentCards |= 1L << i;
                        for (int j = 0; j < opponentBits.length; j++) if (domains[i] == opponentBits[j]) hands[j] |= 1L << i;
                        if (domains[i] != problem.solutionBit) continue;
                        CardRef card = problem.cards.get(i);
                        switch (card.kind()) {
                            case ACTOR -> actor = card;
                            case WEAPON -> weapon = card;
                            case ROOM -> room = card;
                        }
                    }
                    samples.add(new Sample(new Theory(actor, weapon, room), opponentCards, hands, logWeight));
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
        return new Report(problem.cardIndex, opponentIds, samples, attempts, nodes, cancelled);
    }

    /**
     * Represents the data record for sample.
     * @param theory theory (<code>Theory</code>)
     * @param opponentCards opponent cards (<code>long</code>)
     * @param hands hands (<code>long[]</code>)
     * @param logWeight log weight (<code>double</code>)
     */
    private record Sample(Theory theory, long opponentCards, long[] hands, double logWeight) {}
    /**
     * Represents the data record for weighted sample.
     * @param theory theory (<code>Theory</code>)
     * @param opponentCards opponent cards (<code>long</code>)
     * @param hands hands (<code>long[]</code>)
     * @param weight weight (<code>double</code>)
     */
    private record WeightedSample(Theory theory, long opponentCards, long[] hands, double weight) {}

    /** Immutable estimate. Zero sampled mass is not proof of impossibility. */
    public static final class Report {
        /** Card index stored as <code>Map&lt;CardRef, Integer&gt;</code>. */
        private final Map<CardRef,Integer> cardIndex;
        /** Opponent ids stored as <code>List&lt;Integer&gt;</code>. */
        private final List<Integer> opponentIds;
        /** Samples stored as <code>List&lt;WeightedSample&gt;</code>. */
        private final List<WeightedSample> samples;
        /** Probabilities stored as <code>Map&lt;Theory, Double&gt;</code>. */
        private final Map<Theory,Double> probabilities;
        /** Marginals stored as <code>Map&lt;CardRef, Double&gt;</code>. */
        private final Map<CardRef,Double> marginals;
        /** Attempts stored as <code>int</code>. */
        private final int attempts;
        /** Visited nodes stored as <code>long</code>. */
        private final long visitedNodes;
        /** Cancelled stored as <code>boolean</code>. */
        private final boolean cancelled;
        /** Effective sample size stored as <code>double</code>. */
        private final double effectiveSampleSize;
        /** Entropy stored as <code>double</code>. */
        private final double entropy;

        /**
         * Creates a new <code>Report</code>.
         *
         * @param index index (<code>Map&lt;CardRef, Integer&gt;</code>)
         * @param opponents opponents (<code>List&lt;Integer&gt;</code>)
         * @param raw raw (<code>List&lt;Sample&gt;</code>)
         * @param attempts attempts (<code>int</code>)
         * @param nodes nodes (<code>long</code>)
         * @param cancelled cancelled (<code>boolean</code>)
         */
        private Report(Map<CardRef,Integer> index, List<Integer> opponents, List<Sample> raw, int attempts, long nodes, boolean cancelled) {
            this.cardIndex = Map.copyOf(index);
            this.opponentIds = List.copyOf(opponents);
            this.attempts = attempts;
            this.visitedNodes = nodes;
            this.cancelled = cancelled;
            double max = raw.stream().mapToDouble(Sample::logWeight).max().orElse(0);
            double total = raw.stream().mapToDouble(s -> Math.exp(s.logWeight() - max)).sum();
            List<WeightedSample> weighted = new ArrayList<>();
            Map<Theory,Double> theories = new LinkedHashMap<>();
            Map<CardRef,Double> cards = new HashMap<>();
            double squared = 0;
            // Se emplean pesos logarítmicos para representar el inverso de la
            // probabilidad de propuesta.
            // El informe agrega los pesos de las teorías y los de sus cartas
            // individuales.
            // Las muestras se agregan de forma ponderada para compensar la probabilidad de propuesta.
            // Las teorías repetidas contribuyen a una misma entrada de la distribución resultante.
            for (Sample sample : raw) {
                double weight = Math.exp(sample.logWeight() - max) / total;
                weighted.add(new WeightedSample(sample.theory(), sample.opponentCards(), sample.hands(), weight));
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
        /**
         * Returns the result of the attempts operation.
         * Reads <code>attempts</code>.
         *
         * @return the resulting <code>int</code> value
         */
        public int attempts() { return attempts; }
        /**
         * Returns the result of <code>samples.size</code>.
         *
         * @return the resulting <code>int</code> value
         */
        public int acceptedSamples() { return samples.size(); }
        /**
         * Returns the result of the visited nodes operation.
         * Reads <code>visitedNodes</code>.
         *
         * @return the resulting <code>long</code> value
         */
        public long visitedNodes() { return visitedNodes; }
        /**
         * Returns the result of the cancelled operation.
         * Reads <code>cancelled</code>.
         *
         * @return the result of the check
         */
        public boolean cancelled() { return cancelled; }
        /**
         * Returns the result of the available operation.
         *
         * @return the result of the check
         */
        public boolean available() { return !samples.isEmpty(); }
        /**
         * Returns the result of the effective sample size operation.
         * Reads <code>effectiveSampleSize</code>.
         *
         * @return the resulting <code>double</code> value
         */
        public double effectiveSampleSize() { return effectiveSampleSize; }
        /**
         * Returns the result of the entropy operation.
         * Reads <code>entropy</code>.
         *
         * @return the resulting <code>double</code> value
         */
        public double entropy() { return entropy; }
        /**
         * Returns the result of the probabilities operation.
         * Reads <code>probabilities</code>.
         *
         * @return the resulting <code>Map&lt;Theory, Double&gt;</code> value
         */
        public Map<Theory,Double> probabilities() { return probabilities; }
        /**
         * Returns the result of the probability operation.
         * Delegates to <code>clamp</code>.
         *
         * @param theory theory (<code>Theory</code>)
         * @return the resulting <code>double</code> value
         */
        public double probability(Theory theory) { return clamp(probabilities.getOrDefault(theory, 0.0)); }
        /**
         * Returns the result of the probability operation.
         * Delegates to <code>clamp</code>.
         *
         * @param card card (<code>CardRef</code>)
         * @return the resulting <code>double</code> value
         */
        public double probability(CardRef card) { return clamp(marginals.getOrDefault(card, 0.0)); }
        /**
         * Returns the result of the best theory operation.
         *
         * @return the resulting <code>Optional&lt;Theory&gt;</code> value
         */
        public Optional<Theory> bestTheory() {
            return probabilities.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
        }
        // La mejor teoría se obtiene comparando las probabilidades registradas
        // en el informe.
        // La probabilidad marginal de una carta indica su presencia estimada
        // en la solución.
        // El riesgo estimado de una acusación es el complemento de su probabilidad de acierto.
        // Sin muestras aceptadas no existe una estimación disponible.
        /**
         * Returns the result of the estimated risk operation.
         *
         * @param theory theory (<code>Theory</code>)
         * @return the resulting <code>OptionalDouble</code> value
         */
        public OptionalDouble estimatedRisk(Theory theory) {
            return available() ? OptionalDouble.of(1 - probability(theory)) : OptionalDouble.empty();
        }
        /**
         * Represents the data record for suggestion value.
         * @param informationGain information gain (<code>double</code>)
         * @param refutationProbability refutation probability (<code>double</code>)
         * @param newCardProbability new card probability (<code>double</code>)
         */
        public record SuggestionValue(double informationGain, double refutationProbability, double newCardProbability) {}
        /** Model the first eligible refuter. The precise card is unknown; assume uniform selection
         * among matching cards when estimating the chance of learning a previously unknown card.
         * The information gain itself uses only the refuter identity (or no refutation). */
        // El conjunto de cartas conocidas permite distinguir respuestas
        // repetidas de descubrimientos nuevos.
        // Se considera el primer adversario elegible que tenga alguna carta
        // coincidente.
        // Evalúa una sospecha considerando el orden real de los posibles refutadores.
        // Distingue la posibilidad de obtener una refutación de la posibilidad de descubrir información nueva.
        public SuggestionValue evaluate(Theory suggestion, List<Integer> eligibleOrder, Set<CardRef> knownCards) {
            List<Integer> order = List.copyOf(eligibleOrder);
            if (new HashSet<>(order).size() != order.size() || !opponentIds.containsAll(order))
                throw new IllegalArgumentException("Unknown or duplicate eligible opponent");
            Objects.requireNonNull(knownCards);
            long mask = 0, novel = 0;
            for (CardRef card : suggestion.cards()) {
                Integer index = cardIndex.get(card);
                if (index == null) throw new IllegalArgumentException("Unknown suggestion card: " + card);
                long bit = 1L << index;
                mask |= bit;
                if (!knownCards.contains(card)) novel |= bit;
            }
            int[] slots = order.stream().mapToInt(opponentIds::indexOf).toArray();
            List<Map<Theory,Double>> outcomes = new ArrayList<>();
            for (int i = 0; i <= slots.length; i++) outcomes.add(new HashMap<>());
            double[] masses = new double[slots.length + 1];
            double refuted = 0, newCard = 0;
            for (WeightedSample sample : samples) {
                int outcome = slots.length;
                for (int i = 0; i < slots.length; i++) {
                    long matches = sample.hands()[slots[i]] & mask;
                    if (matches == 0) continue;
                    outcome = i;
                    refuted += sample.weight();
                    newCard += sample.weight() * Long.bitCount(matches & novel) / Long.bitCount(matches);
                    break;
                }
                masses[outcome] += sample.weight();
                outcomes.get(outcome).merge(sample.theory(), sample.weight(), Double::sum);
            }
            double conditional = 0;
            for (int i = 0; i < masses.length; i++) conditional += conditionalEntropy(outcomes.get(i), masses[i]);
            // La entropía condicional combina los distintos resultados posibles de
            // la sospecha según su masa de probabilidad.
            // El informe devuelve también las probabilidades de refutación y de
            // carta nueva.
            // La reducción esperada de entropía mide la información que aportaría la sospecha.
            // Se limita el resultado a un intervalo coherente para evitar pequeños errores numéricos.
            return new SuggestionValue(Math.max(0, Math.min(entropy, entropy - conditional)), clamp(refuted), clamp(newCard));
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
        /**
         * Returns the result of the conditional entropy operation.
         *
         * @param joint joint (<code>Map&lt;Theory, Double&gt;</code>)
         * @param mass mass (<code>double</code>)
         * @return the resulting <code>double</code> value
         */
        private static double conditionalEntropy(Map<Theory,Double> joint, double mass) {
            if (mass <= 0) return 0;
            return mass * joint.values().stream().mapToDouble(p -> entropyTerm(p / mass)).sum();
        }
    }
    // El tamaño efectivo de muestra aporta información sobre la
    // concentración de los pesos.
    // Los límites numéricos de las probabilidades evitan presentar valores
    // fuera de cero y uno.
    // La entropía utiliza logaritmos en base dos, por lo que su unidad es el bit.
    // Una probabilidad nula aporta cero y se trata aparte para evitar calcular el logaritmo de cero.
    /**
     * Returns the result of the entropy term operation.
     *
     * @param p p (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double entropyTerm(double p) { return p <= 0 ? 0 : -p * Math.log(p) / Math.log(2); }
    /**
     * Returns the result of the clamp operation.
     * Delegates to <code>Math.max</code>.
     *
     * @param p p (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double clamp(double p) { return Math.max(0, Math.min(1, p)); }
}
