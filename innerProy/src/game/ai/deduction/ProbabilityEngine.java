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

    // Se construye una máscara que representa a los adversarios del
    // observador.
    // Los identificadores de esos adversarios permiten distinguir quién
    // podría responder a cada sospecha.
    // El cálculo parte del conocimiento del observador, no de las manos reales ocultas.
    // La semilla permite reproducir la secuencia de propuestas en condiciones equivalentes.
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

    private record Sample(Theory theory, long opponentCards, long[] hands, double logWeight) {}
    private record WeightedSample(Theory theory, long opponentCards, long[] hands, double weight) {}

    /** Immutable estimate. Zero sampled mass is not proof of impossibility. */
    public static final class Report {
        private final Map<CardRef,Integer> cardIndex;
        private final List<Integer> opponentIds;
        private final List<WeightedSample> samples;
        private final Map<Theory,Double> probabilities;
        private final Map<CardRef,Double> marginals;
        private final int attempts;
        private final long visitedNodes;
        private final boolean cancelled;
        private final double effectiveSampleSize;
        private final double entropy;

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
        // La mejor teoría se obtiene comparando las probabilidades registradas
        // en el informe.
        // La probabilidad marginal de una carta indica su presencia estimada
        // en la solución.
        // El riesgo estimado de una acusación es el complemento de su probabilidad de acierto.
        // Sin muestras aceptadas no existe una estimación disponible.
        public OptionalDouble estimatedRisk(Theory theory) {
            return available() ? OptionalDouble.of(1 - probability(theory)) : OptionalDouble.empty();
        }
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
    private static double entropyTerm(double p) { return p <= 0 ? 0 : -p * Math.log(p) / Math.log(2); }
    private static double clamp(double p) { return Math.max(0, Math.min(1, p)); }
}
