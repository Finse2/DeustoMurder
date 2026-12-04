package game.ai.knowledge;

import game.ai.model.*;
import game.ai.deduction.DeductionEngine;
import game.ai.deduction.ProbabilityEngine;
import game.ai.deduction.DeductionEngine.DeductionResult;
import java.util.*;
import java.util.function.Consumer;

public final class BotKnowledge {
    private final CardCatalogue catalogue;
    private OwnershipMatrix ownership;
    private Integer observerId;
    private final DeductionEngine deductionEngine = new DeductionEngine();
    private OwnershipSnapshot lastAnalyzed;
    private DeductionResult lastDeduction;
    private final ProbabilityEngine probabilityEngine = new ProbabilityEngine();
    private OwnershipSnapshot lastEstimated;
    private ProbabilityEngine.Report lastProbability;
    private long lastProbabilitySeed;
    private final Set<CardRef> excluded = new LinkedHashSet<>();
    private final Set<CardRef> safeControls = new LinkedHashSet<>();
    private final Map<Theory,Integer> resolvedAttempts = new LinkedHashMap<>();
    private final Set<Theory> attempted = new LinkedHashSet<>();
    private final Map<String, Integer> visits = new HashMap<>();

    public BotKnowledge(CardCatalogue catalogue, Collection<CardRef> ownCards, Collection<CardRef> publicClues) {
        this.catalogue = Objects.requireNonNull(catalogue);
        Objects.requireNonNull(ownCards).forEach(this::observeCard);
        Objects.requireNonNull(publicClues).forEach(this::observeCard);
        safeControls.addAll(ownCards);
        safeControls.addAll(publicClues);
    }
    public BotKnowledge(CardCatalogue catalogue, Collection<CardRef> ownCards, Collection<CardRef> publicClues,
                        int observerId, Map<Integer, Integer> handSizes) {
        this(catalogue, ownCards, publicClues);
        this.observerId = observerId;
        ownership = new OwnershipMatrix(catalogue, observerId, handSizes, ownCards, publicClues);
    }
    public synchronized Optional<OwnershipSnapshot> ownership() {
        return ownership == null ? Optional.empty() : Optional.of(ownership.snapshot());
    }
    public synchronized Optional<DeductionResult> deduce() {
        if (ownership == null) return Optional.empty();
        OwnershipSnapshot current = ownership.snapshot();
        if (!current.equals(lastAnalyzed) || lastDeduction == null) {
            DeductionResult result = deductionEngine.analyze(current, ownership.handSizes);
            if (!Thread.currentThread().isInterrupted()) {
                lastAnalyzed = current;
                lastDeduction = result;
            }
            return Optional.of(result);
        }
        return Optional.of(lastDeduction);
    }
    public synchronized Optional<ProbabilityEngine.Report> estimate(long seed) {
        if (ownership == null) return Optional.empty();
        OwnershipSnapshot current = ownership.snapshot();
        if (lastProbability == null || !current.equals(lastEstimated) || lastProbabilitySeed != seed) {
            var report = probabilityEngine.estimate(current, ownership.handSizes, observerId, seed);
            if (!report.cancelled() && !Thread.currentThread().isInterrupted()) {
                lastEstimated = current;
                lastProbabilitySeed = seed;
                lastProbability = report;
            }
            return Optional.of(report);
        }
        return Optional.of(lastProbability);
    }
    public synchronized boolean observeRefutation(RefutationObservation observation) {
        if (ownership == null) throw new IllegalStateException("Ownership roster not configured");
        boolean added = ownership.observe(observation);
        if (added && observation.investigatorId() == observerId) {
            attempted.add(observation.theory());
            resolvedAttempts.merge(observation.theory(), 1, Integer::sum);
        }
        return added;
    }
    public synchronized void observeCard(CardRef card) {
        if (!catalogue.contains(card)) throw new IllegalArgumentException("Unknown card: " + card);
        if (ownership != null) ownership.excludeSolution(card);
        excluded.add(card);
    }
    public synchronized void observeAcceptedSuggestion(Theory theory) {
        if (!catalogue.contains(theory)) throw new IllegalArgumentException("Unknown theory");
        attempted.add(theory);
    }
    public synchronized void observeRoomEntry(String room) {
        if (room != null) visits.merge(room.toLowerCase(Locale.ROOT), 1, Integer::sum);
    }
    public synchronized View view() {
        Set<CardRef> combined = new LinkedHashSet<>(excluded);
        if (ownership != null) combined.addAll(ownership.snapshot().excludedFromSolution());
        return new View(catalogue, combined, attempted, visits, safeControls, resolvedAttempts);
    }

    public record View(CardCatalogue catalogue, Set<CardRef> excluded, Set<Theory> attempted,
                       Map<String, Integer> visits, Set<CardRef> safeControls, Map<Theory,Integer> resolvedAttempts) {
        public View(CardCatalogue catalogue, Set<CardRef> excluded, Set<Theory> attempted, Map<String,Integer> visits) {
            this(catalogue, excluded, attempted, visits, Set.of(), Map.of());
        }
        public View {
            Objects.requireNonNull(catalogue);
            excluded = Set.copyOf(excluded);
            attempted = Set.copyOf(attempted);
            visits = Map.copyOf(visits);
            safeControls = Set.copyOf(safeControls);
            resolvedAttempts = Map.copyOf(resolvedAttempts);
        }
        public int attempts(Theory theory) { return Math.max(attempted.contains(theory) ? 1 : 0, resolvedAttempts.getOrDefault(theory, 0)); }
        public boolean safeControl(CardRef card) { return safeControls.contains(card); }
        public View withExcluded(Set<CardRef> cards) { return new View(catalogue, cards, attempted, visits, safeControls, resolvedAttempts); }
        public List<CardRef> candidates(CardKind kind) {
            return catalogue.cards(kind).stream().filter(c -> !excluded.contains(c)).toList();
        }
        public Optional<Theory> certainTheory() {
            var a = candidates(CardKind.ACTOR); var w = candidates(CardKind.WEAPON); var r = candidates(CardKind.ROOM);
            if (a.size() == 1 && w.size() == 1 && r.size() == 1) return Optional.of(new Theory(a.getFirst(), w.getFirst(), r.getFirst()));
            return Optional.empty();
        }
        public long candidateCount() {
            return (long)candidates(CardKind.ACTOR).size() * candidates(CardKind.WEAPON).size() * candidates(CardKind.ROOM).size();
        }
        public int visits(String room) { return room == null ? 0 : visits.getOrDefault(room.toLowerCase(Locale.ROOT), 0); }
    }

    public record CardOwner(Kind kind, int playerId) {
        public enum Kind { PLAYER, PUBLIC, SOLUTION }
        public static final CardOwner PUBLIC = new CardOwner(Kind.PUBLIC, 0);
        public static final CardOwner SOLUTION = new CardOwner(Kind.SOLUTION, 0);
        public CardOwner {
            Objects.requireNonNull(kind);
            if (kind != Kind.PLAYER && playerId != 0) throw new IllegalArgumentException("Invalid special owner");
        }
        public static CardOwner player(int id) { return new CardOwner(Kind.PLAYER, id); }
    }

    public record OwnershipSnapshot(Map<CardRef, Set<CardOwner>> domains,
                                    List<RefutationObservation> observations) {
        public OwnershipSnapshot {
            Map<CardRef, Set<CardOwner>> copy = new LinkedHashMap<>();
            domains.forEach((card, owners) -> copy.put(card, Set.copyOf(owners)));
            domains = Collections.unmodifiableMap(copy);
            observations = List.copyOf(observations);
        }
        public Set<CardOwner> possibleOwners(CardRef card) {
            Set<CardOwner> result = domains.get(card);
            if (result == null) throw new IllegalArgumentException("Unknown card: " + card);
            return result;
        }
        public Optional<CardOwner> confirmedOwner(CardRef card) {
            Set<CardOwner> owners = possibleOwners(card);
            return owners.size() == 1 ? Optional.of(owners.iterator().next()) : Optional.empty();
        }
        public Set<CardRef> excludedFromSolution() {
            Set<CardRef> result = new LinkedHashSet<>();
            domains.forEach((card, owners) -> { if (!owners.contains(CardOwner.SOLUTION)) result.add(card); });
            return Collections.unmodifiableSet(result);
        }
        public List<CardRef> candidates(CardKind kind) {
            return domains.keySet().stream().filter(c -> c.kind() == kind && possibleOwners(c).contains(CardOwner.SOLUTION)).toList();
        }
    }

    public record RefutationObservation(long eventId, int investigatorId, Theory theory,
                                        List<Integer> passedPlayers, Integer refuterId, CardRef revealedCard) {
        public RefutationObservation {
            if (eventId < 0) throw new IllegalArgumentException("Negative event ID");
            Objects.requireNonNull(theory);
            passedPlayers = List.copyOf(passedPlayers);
            if (new HashSet<>(passedPlayers).size() != passedPlayers.size() || passedPlayers.contains(investigatorId))
                throw new IllegalArgumentException("Invalid refutation order");
            if (refuterId != null && (refuterId == investigatorId || passedPlayers.contains(refuterId)))
                throw new IllegalArgumentException("Invalid refuter");
            if (revealedCard != null && (refuterId == null || !theory.cards().contains(revealedCard)))
                throw new IllegalArgumentException("Invalid revealed card");
        }
        public RefutationObservation forObserver(int observerId) {
            if (observerId == investigatorId || revealedCard == null) return this;
            return new RefutationObservation(eventId, investigatorId, theory, passedPlayers, refuterId, null);
        }
    }

    public static final class KnowledgeConflictException extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        public KnowledgeConflictException(String message) { super(message); }
    }

    public static final class OwnershipMatrix {
        private final CardCatalogue catalogue;
        private final int observerId;
        private final Map<Integer, Integer> handSizes;
        private final Map<Long, RefutationObservation> observations = new LinkedHashMap<>();
        private Map<CardRef, Set<CardOwner>> domains;

        public OwnershipMatrix(CardCatalogue catalogue, int observerId, Map<Integer, Integer> handSizes,
                               Collection<CardRef> ownCards, Collection<CardRef> publicCards) {
            this.catalogue = Objects.requireNonNull(catalogue);
            this.observerId = observerId;
            this.handSizes = Map.copyOf(handSizes);
            if (!this.handSizes.containsKey(observerId) || this.handSizes.size() < 2 || this.handSizes.size() > 4
                    || this.handSizes.values().stream().anyMatch(n -> n < 0)) throw new IllegalArgumentException("Invalid roster");
            Set<CardRef> own = unique(ownCards), clues = unique(publicCards);
            if (own.size() != this.handSizes.get(observerId) || !Collections.disjoint(own, clues)
                    || (long) catalogue.all().size() != this.handSizes.values().stream().mapToLong(Integer::longValue).sum() + clues.size() + CardKind.values().length)
                throw new IllegalArgumentException("Invalid initial deal");
            domains = new LinkedHashMap<>();
            for (CardRef card : catalogue.all()) {
                Set<CardOwner> options = new LinkedHashSet<>();
                if (own.contains(card)) options.add(CardOwner.player(observerId));
                else if (clues.contains(card)) options.add(CardOwner.PUBLIC);
                else {
                    options.add(CardOwner.SOLUTION);
                    this.handSizes.keySet().stream().filter(id -> id != observerId).sorted().forEach(id -> options.add(CardOwner.player(id)));
                }
                domains.put(card, options);
            }
            propagate(domains, observations.values());
        }
        private Set<CardRef> unique(Collection<CardRef> cards) {
            Set<CardRef> result = new LinkedHashSet<>();
            for (CardRef card : cards) if (!catalogue.contains(card) || !result.add(card)) throw new IllegalArgumentException("Invalid initial card: " + card);
            return result;
        }
        public synchronized OwnershipSnapshot snapshot() { return new OwnershipSnapshot(domains, new ArrayList<>(observations.values())); }
        public synchronized void excludeSolution(CardRef card) {
            mutate(copy -> remove(copy, card, CardOwner.SOLUTION), observations.values());
        }
        public synchronized boolean observe(RefutationObservation observation) {
            Objects.requireNonNull(observation);
            if (!catalogue.contains(observation.theory()) || !handSizes.containsKey(observation.investigatorId())
                    || !handSizes.keySet().containsAll(observation.passedPlayers())
                    || (observation.refuterId() != null && !handSizes.containsKey(observation.refuterId())))
                throw new IllegalArgumentException("Unknown card or participant");
            if (observation.revealedCard() != null && observation.investigatorId() != observerId)
                throw new IllegalArgumentException("Private evidence belongs to another investigator");
            var previous = observations.get(observation.eventId());
            if (previous != null) {
                if (previous.equals(observation)) return false;
                throw new KnowledgeConflictException("Conflicting event ID: " + observation.eventId());
            }
            List<RefutationObservation> next = new ArrayList<>(observations.values());
            next.add(observation);
            mutate(copy -> {
                for (int id : observation.passedPlayers()) for (CardRef card : observation.theory().cards()) remove(copy, card, CardOwner.player(id));
                if (observation.revealedCard() != null) force(copy, observation.revealedCard(), CardOwner.player(observation.refuterId()));
            }, next);
            observations.put(observation.eventId(), observation);
            return true;
        }
        private void mutate(Consumer<Map<CardRef, Set<CardOwner>>> operation, Collection<RefutationObservation> events) {
            Map<CardRef, Set<CardOwner>> copy = new LinkedHashMap<>();
            domains.forEach((card, owners) -> copy.put(card, new LinkedHashSet<>(owners)));
            operation.accept(copy);
            propagate(copy, events);
            domains = copy;
        }
        private static Set<CardOwner> domain(Map<CardRef, Set<CardOwner>> map, CardRef card) {
            Set<CardOwner> options = map.get(card);
            if (options == null) throw new IllegalArgumentException("Unknown card: " + card);
            return options;
        }
        private static boolean remove(Map<CardRef, Set<CardOwner>> map, CardRef card, CardOwner owner) {
            Set<CardOwner> options = domain(map, card);
            boolean changed = options.remove(owner);
            if (options.isEmpty()) throw new KnowledgeConflictException("No possible owner for " + card);
            return changed;
        }
        private static boolean force(Map<CardRef, Set<CardOwner>> map, CardRef card, CardOwner owner) {
            Set<CardOwner> options = domain(map, card);
            if (!options.contains(owner)) throw new KnowledgeConflictException("Impossible owner for " + card);
            if (options.size() == 1) return false;
            options.retainAll(Set.of(owner));
            return true;
        }
        private static boolean quota(Map<CardRef, Set<CardOwner>> map, Collection<CardRef> cards, CardOwner owner, int count) {
            List<CardRef> possible = cards.stream().filter(c -> domain(map, c).contains(owner)).toList();
            long confirmed = possible.stream().filter(c -> domain(map, c).size() == 1).count();
            if (confirmed > count || possible.size() < count) throw new KnowledgeConflictException("Impossible quota for " + owner);
            boolean changed = false;
            if (confirmed == count) {
                for (CardRef card : possible) if (domain(map, card).size() > 1) changed |= remove(map, card, owner);
            } else if (possible.size() == count) {
                for (CardRef card : possible) changed |= force(map, card, owner);
            }
            return changed;
        }
        private void propagate(Map<CardRef, Set<CardOwner>> map, Collection<RefutationObservation> events) {
            boolean changed;
            do {
                changed = false;
                for (CardKind kind : CardKind.values()) changed |= quota(map, catalogue.cards(kind), CardOwner.SOLUTION, 1);
                for (var entry : handSizes.entrySet()) changed |= quota(map, catalogue.all(), CardOwner.player(entry.getKey()), entry.getValue());
                for (RefutationObservation event : events) {
                    if (event.refuterId() == null) continue;
                    CardOwner refuter = CardOwner.player(event.refuterId());
                    List<CardRef> possible = event.theory().cards().stream().filter(c -> domain(map, c).contains(refuter)).toList();
                    if (possible.isEmpty()) throw new KnowledgeConflictException("Impossible refutation: " + event.eventId());
                    if (possible.size() == 1) changed |= force(map, possible.getFirst(), refuter);
                }
            } while (changed);
        }
    }
}
