package game.ai.deduction;

import game.ai.knowledge.BotKnowledge.*;
import game.ai.model.*;
import java.util.*;

/** Exact constraint search over observer-visible ownership domains. No game or server dependency. */
// La búsqueda exacta distingue satisfacibilidad, contradicción y
// exploración incompleta.
// La cantidad de cartas está limitada a sesenta y cuatro por la
// representación del problema.
// Motor de deducción por restricciones de posesión de cartas.
// Clasifica teorías según exista o no una distribución compatible con las evidencias.
// Si la búsqueda no puede terminar, conserva explícitamente la incertidumbre.
public final class DeductionEngine {
    public static final long DEFAULT_NODE_BUDGET = 80_000;
    private final long nodeBudget;

    public DeductionEngine() { this(DEFAULT_NODE_BUDGET); }
    public DeductionEngine(long nodeBudget) {
        if (nodeBudget < 0) throw new IllegalArgumentException("Negative search budget");
        this.nodeBudget = nodeBudget;
    }
    public DeductionResult analyze(OwnershipSnapshot snapshot, Map<Integer,Integer> handSizes) {
        Objects.requireNonNull(snapshot);
        Problem problem = new Problem(snapshot, handSizes);
        Budget budget = new Budget(nodeBudget);
        List<Theory> yes = new ArrayList<>(), no = new ArrayList<>(), unknown = new ArrayList<>();
        // Para cada hipótesis se restringen los dominios de sus tres cartas al
        // propietario solución.
        // Las otras cartas no pueden ocupar ese mismo propietario en esa
        // hipótesis.
        // Cada teoría se examina imponiendo sus cartas como la solución del caso.
        // El objetivo es encontrar al menos una distribución coherente con esa hipótesis.
        for (Theory theory : problem.theories()) {
            int[] domains = problem.initial.clone();
            for (int i = 0; i < domains.length; i++) {
                if (theory.cards().contains(problem.cards.get(i))) domains[i] &= problem.solutionBit;
                else domains[i] &= ~problem.solutionBit;
            }
            switch (problem.search(domains, budget)) {
                case SAT -> yes.add(theory);
                case UNSAT -> no.add(theory);
                case UNKNOWN -> unknown.add(theory);
            }
        }
        return new DeductionResult(yes, no, unknown, budget.used);
    }
    private enum Status { SAT, UNSAT, UNKNOWN }
    private static final class Budget {
        final long limit;
        long used;
        Budget(long limit) { this.limit = limit; }
        boolean take() {
            // El contador de nodos se comparte durante el análisis.
            // Una interrupción del hilo impide continuar consumiendo el
            // presupuesto.
            // El presupuesto limita la cantidad de nodos explorados y permite cancelar el trabajo.
            // Agotar este presupuesto no demuestra que una hipótesis sea imposible.
            if (used >= limit || Thread.currentThread().isInterrupted()) return false;
            used++;
            return true;
        }
    }
    private record Quota(int[] cards, int bit, int count) {}
    private record Clause(int[] cards, int bit) {}

    static final class Problem {
        final List<CardRef> cards;
        final Map<CardRef,Integer> cardIndex = new HashMap<>();
        final Map<CardOwner,Integer> ownerBits = new HashMap<>();
        final int[] initial;
        final int solutionBit;
        final List<Quota> quotas = new ArrayList<>();
        final List<Clause> clauses = new ArrayList<>();
        final int[] pressure;

        Problem(OwnershipSnapshot snapshot, Map<Integer,Integer> handSizes) {
            Map<Integer,Integer> sizes = Map.copyOf(handSizes);
            if (sizes.size() < 2 || sizes.size() > 4 || sizes.values().stream().anyMatch(n -> n < 0))
                throw new IllegalArgumentException("Invalid hand sizes");
            cards = snapshot.domains().keySet().stream().sorted(Comparator.comparing(CardRef::kind).thenComparing(CardRef::name)).toList();
            if (cards.size() > 64) throw new IllegalArgumentException("Catalogue too large");
            int next = 0;
            // Las cuotas representan la cantidad de cartas de cada jugador, de las
            // pistas públicas y de cada categoría de solución.
            // Se usan máscaras para expresar conjuntos de propietarios posibles.
            // Cada propietario posible se representa con un bit de una máscara entera.
            // Ordenar los identificadores mantiene estable la asignación de bits a los jugadores.
            for (int id : new TreeSet<>(sizes.keySet())) ownerBits.put(CardOwner.player(id), 1 << next++);
            ownerBits.put(CardOwner.PUBLIC, 1 << next++);
            solutionBit = 1 << next;
            ownerBits.put(CardOwner.SOLUTION, solutionBit);
            initial = new int[cards.size()];
            pressure = new int[cards.size()];
            for (int i = 0; i < cards.size(); i++) {
                cardIndex.put(cards.get(i), i);
                for (CardOwner owner : snapshot.possibleOwners(cards.get(i))) initial[i] |= bit(owner);
            }
            int[] all = java.util.stream.IntStream.range(0, cards.size()).toArray();
            long publicCount = cards.size() - sizes.values().stream().mapToLong(Integer::longValue).sum() - CardKind.values().length;
            if (publicCount < 0) throw new IllegalArgumentException("Impossible deal size");
            for (var entry : new TreeMap<>(sizes).entrySet()) quotas.add(new Quota(all, bit(CardOwner.player(entry.getKey())), entry.getValue()));
            quotas.add(new Quota(all, bit(CardOwner.PUBLIC), (int)publicCount));
            for (CardKind kind : CardKind.values()) {
                int[] category = java.util.stream.IntStream.range(0,cards.size()).filter(i -> cards.get(i).kind() == kind).toArray();
                if (category.length == 0) throw new IllegalArgumentException("Missing category " + kind);
                quotas.add(new Quota(category, solutionBit, 1));
            }
            // Una carta revelada restringe su dominio al refutador.
            // Las cláusulas de refutación representan la obligación de que al
            // menos una carta de la sospecha pertenezca a quien respondió.
            // Las observaciones de sospechas generan restricciones adicionales sobre las cartas.
            // Quienes pasaron no pueden poseer las cartas de la teoría; quien refutó posee al menos una.
            for (RefutationObservation observation : snapshot.observations()) {
                bit(CardOwner.player(observation.investigatorId()));
                int[] indices = observation.theory().cards().stream().mapToInt(this::index).toArray();
                for (int id : observation.passedPlayers()) {
                    int b = bit(CardOwner.player(id));
                    for (int i : indices) initial[i] &= ~b;
                }
                if (observation.refuterId() != null) {
                    int b = bit(CardOwner.player(observation.refuterId()));
                    clauses.add(new Clause(indices, b));
                    for (int i : indices) pressure[i]++;
                    if (observation.revealedCard() != null) initial[index(observation.revealedCard())] &= b;
                }
            }
        }
        int bit(CardOwner owner) {
            Integer bit = ownerBits.get(owner);
            if (bit == null) throw new IllegalArgumentException("Unknown owner: " + owner);
            return bit;
        }
        int index(CardRef card) {
            Integer index = cardIndex.get(card);
            if (index == null) throw new IllegalArgumentException("Unknown card: " + card);
            return index;
        }
        List<Theory> theories() {
            // Include even locally eliminated theories in the impossible list (without spending nodes).
            List<CardRef> actors = cards.stream().filter(c -> c.kind() == CardKind.ACTOR).toList();
            List<CardRef> weapons = cards.stream().filter(c -> c.kind() == CardKind.WEAPON).toList();
            List<CardRef> rooms = cards.stream().filter(c -> c.kind() == CardKind.ROOM).toList();
            List<Theory> result = new ArrayList<>();
            for (CardRef a : actors) for (CardRef w : weapons) for (CardRef r : rooms) result.add(new Theory(a,w,r));
            return result;
        }
        Status search(int[] domains, Budget budget) {
            for (int domain : domains) if (domain == 0) return Status.UNSAT;
            if (!budget.take()) return Status.UNKNOWN;
            if (!propagate(domains)) return Status.UNSAT;
            int chosen = -1, smallest = Integer.MAX_VALUE;
            for (int i = 0; i < domains.length; i++) {
                int size = Integer.bitCount(domains[i]);
                // Una vez elegido el dominio, se exploran sus posibles propietarios
                // mediante sus bits.
                // La propagación previa elimina alternativas incompatibles antes de
                // ramificar.
                // La búsqueda selecciona una carta con el menor número de propietarios aún posibles.
                // En caso de empate, prioriza la que participa en más restricciones de refutación.
                if (size > 1 && (size < smallest || (size == smallest && pressure[i] > pressure[chosen]))) {
                    chosen = i;
                    smallest = size;
                }
            }
            if (chosen < 0) return Status.SAT;
            boolean unresolved = false;
            for (int remaining = domains[chosen]; remaining != 0; remaining &= remaining - 1) {
                int[] child = domains.clone();
                child[chosen] = Integer.lowestOneBit(remaining);
                Status status = search(child, budget);
                if (status == Status.SAT) return status;
                if (status == Status.UNKNOWN) unresolved = true;
            }
            // Encontrar una rama satisfactoria basta para considerar viable la
            // hipótesis.
            // No es necesario enumerar todos los repartos compatibles con ella.
            // Si ninguna rama resulta satisfactoria pero alguna quedó sin explorar, se conserva UNKNOWN.
            // Solo se devuelve UNSAT cuando las alternativas examinadas permiten descartar la asignación.
            return unresolved ? Status.UNKNOWN : Status.UNSAT;
        }
        boolean propagate(int[] domains) {
            boolean changed;
            do {
                changed = false;
                for (int domain : domains) if (domain == 0) return false;
                for (Quota q : quotas) {
                    int possible = 0, fixed = 0;
                    for (int i : q.cards) {
                        if ((domains[i] & q.bit) != 0) possible++;
                        if (domains[i] == q.bit) fixed++;
                    }
                    // Una cuota compara las asignaciones fijas con las cartas que todavía
                    // podrían pertenecer a ese propietario.
                    // Un dominio sin alternativas también constituye una contradicción
                    // inmediata.
                    // Una cuota es imposible si ya hay demasiadas cartas asignadas o faltan candidatas.
                    // El conflicto permite abandonar la rama sin explorar asignaciones adicionales.
                    if (fixed > q.count || possible < q.count) return false;
                    // La propagación repite las restricciones mientras alguna modificación
                    // reduzca los dominios.
                    // La información de una cuota puede afectar posteriormente a otras
                    // cuotas o cláusulas.
                    // Si la cuota ya está cubierta, las cartas restantes no pueden pertenecer a ese propietario.
                    // Si todas las candidatas son necesarias para cubrirla, se fuerza su asignación.
                    if (fixed == q.count || possible == q.count) {
                        for (int i : q.cards) {
                            int old = domains[i];
                            if (fixed == q.count && old != q.bit) domains[i] &= ~q.bit;
                            else if (possible == q.count && (old & q.bit) != 0) domains[i] = q.bit;
                            changed |= old != domains[i];
                            if (domains[i] == 0) return false;
                        }
                    }
                }
                for (Clause c : clauses) {
                    int possible = 0, last = -1;
                    boolean satisfied = false;
                    for (int i : c.cards) {
                        if (domains[i] == c.bit) { satisfied = true; break; }
                        if ((domains[i] & c.bit) != 0) { possible++; last = i; }
                    }
                    if (satisfied) continue;
                    if (possible == 0) return false;
                    // Una cláusula que ya tiene una carta asignada a su propietario se
                    // considera satisfecha.
                    // Si no queda ninguna candidata y no está satisfecha, la rama es
                    // imposible.
                    // Una cláusula de refutación con una única carta posible obliga a asignarla al refutador.
                    // La nueva información puede activar otras restricciones en la siguiente iteración.
                    if (possible == 1) { domains[last] = c.bit; changed = true; }
                }
            } while (changed);
            return true;
        }
    }

    /** A feasible theory has a complete witness; an unresolved theory was not disproved. */
    public record DeductionResult(List<Theory> feasible, List<Theory> impossible,
                                  List<Theory> unresolved, long visitedNodes) {
        public DeductionResult {
            feasible = List.copyOf(feasible);
            impossible = List.copyOf(impossible);
            unresolved = List.copyOf(unresolved);
            if (visitedNodes < 0) throw new IllegalArgumentException("Negative node count");
        }
        public boolean complete() { return unresolved.isEmpty(); }
        public boolean inconsistent() { return complete() && feasible.isEmpty(); }
        public Optional<Theory> certainTheory() {
            // El resultado conserva listas separadas de teorías viables,
            // imposibles y pendientes. possibleTheories reúne las hipótesis no
            // descartadas sin presentarlas como certezas.
            // Una teoría solo se considera cierta si la búsqueda ha finalizado y queda una única posibilidad.
            // La existencia de hipótesis sin resolver impide afirmar certeza.
            return complete() && feasible.size() == 1 ? Optional.of(feasible.getFirst()) : Optional.empty();
        }
        public List<Theory> possibleTheories() {
            List<Theory> all = new ArrayList<>(feasible);
            all.addAll(unresolved);
            return List.copyOf(all);
        }
        public Set<CardRef> possibleSolutionCards() {
            Set<CardRef> cards = new LinkedHashSet<>();
            for (Theory theory : possibleTheories()) cards.addAll(theory.cards());
            return Collections.unmodifiableSet(cards);
        }
    }
}
