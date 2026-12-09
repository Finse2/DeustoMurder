package game.ai.knowledge;

import game.ai.model.*;
import game.ai.deduction.DeductionEngine;
import game.ai.deduction.ProbabilityEngine;
import game.ai.deduction.DeductionEngine.DeductionResult;
import java.util.*;
import java.util.function.Consumer;

/**
 * Represents the bot knowledge.
 */
public final class BotKnowledge {
    /** Catalogue stored as <code>CardCatalogue</code>. */
    private final CardCatalogue catalogue;
    /** Ownership stored as <code>OwnershipMatrix</code>. */
    private OwnershipMatrix ownership;
    /** Observer ID stored as <code>Integer</code>. */
    private Integer observerId;
    /** Deduction engine stored as <code>DeductionEngine</code>. */
    private final DeductionEngine deductionEngine = new DeductionEngine();
    /** Last analyzed stored as <code>OwnershipSnapshot</code>. */
    private OwnershipSnapshot lastAnalyzed;
    /** Last deduction stored as <code>DeductionResult</code>. */
    private DeductionResult lastDeduction;
    /** Probability engine stored as <code>ProbabilityEngine</code>. */
    private final ProbabilityEngine probabilityEngine = new ProbabilityEngine();
    /** Last estimated stored as <code>OwnershipSnapshot</code>. */
    private OwnershipSnapshot lastEstimated;
    /** Last probability stored as <code>ProbabilityEngine.Report</code>. */
    private ProbabilityEngine.Report lastProbability;
    /** Last probability seed stored as <code>long</code>. */
    private long lastProbabilitySeed;
    /** Excluded stored as <code>Set&lt;CardRef&gt;</code>. */
    private final Set<CardRef> excluded = new LinkedHashSet<>();
    /** Safe controls stored as <code>Set&lt;CardRef&gt;</code>. */
    private final Set<CardRef> safeControls = new LinkedHashSet<>();
    /** Resolved attempts stored as <code>Map&lt;Theory, Integer&gt;</code>. */
    private final Map<Theory,Integer> resolvedAttempts = new LinkedHashMap<>();
    /** Attempted stored as <code>Set&lt;Theory&gt;</code>. */
    private final Set<Theory> attempted = new LinkedHashSet<>();
    /** Visits stored as <code>Map&lt;String, Integer&gt;</code>. */
    private final Map<String, Integer> visits = new HashMap<>();

    /**
     * Creates a new <code>BotKnowledge</code>.
     *
     * @param catalogue catalogue (<code>CardCatalogue</code>)
     * @param ownCards own cards (<code>Collection&lt;CardRef&gt;</code>)
     * @param publicClues public clues (<code>Collection&lt;CardRef&gt;</code>)
     */
    public BotKnowledge(CardCatalogue catalogue, Collection<CardRef> ownCards, Collection<CardRef> publicClues) {
        this.catalogue = Objects.requireNonNull(catalogue);
        Objects.requireNonNull(ownCards).forEach(this::observeCard);
        Objects.requireNonNull(publicClues).forEach(this::observeCard);
        safeControls.addAll(ownCards);
        safeControls.addAll(publicClues);
    }
    /**
     * Creates a new <code>BotKnowledge</code>.
     *
     * @param catalogue catalogue (<code>CardCatalogue</code>)
     * @param ownCards own cards (<code>Collection&lt;CardRef&gt;</code>)
     * @param publicClues public clues (<code>Collection&lt;CardRef&gt;</code>)
     * @param observerId observer ID (<code>int</code>)
     * @param handSizes hand sizes (<code>Map&lt;Integer, Integer&gt;</code>)
     */
    public BotKnowledge(CardCatalogue catalogue, Collection<CardRef> ownCards, Collection<CardRef> publicClues,
                        int observerId, Map<Integer, Integer> handSizes) {
        this(catalogue, ownCards, publicClues);
        this.observerId = observerId;
        ownership = new OwnershipMatrix(catalogue, observerId, handSizes, ownCards, publicClues);
    }
    /**
     * Returns the result of the ownership operation.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>Optional&lt;OwnershipSnapshot&gt;</code> value
     */
    public synchronized Optional<OwnershipSnapshot> ownership() {
        return ownership == null ? Optional.empty() : Optional.of(ownership.snapshot());
    }
    /**
     * Returns the result of the deduce operation.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>Optional&lt;DeductionResult&gt;</code> value
     */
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
    /**
     * Returns the result of the estimate operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param seed seed (<code>long</code>)
     * @return the resulting <code>Optional&lt;ProbabilityEngine.Report&gt;</code> value
     */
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
    /**
     * Returns the result of the observe refutation operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param observation observation (<code>RefutationObservation</code>)
     * @return the result of the check
     */
    public synchronized boolean observeRefutation(RefutationObservation observation) {
        if (ownership == null) throw new IllegalStateException("Ownership roster not configured");
        boolean added = ownership.observe(observation);
        if (added && observation.investigatorId() == observerId) {
            attempted.add(observation.theory());
            resolvedAttempts.merge(observation.theory(), 1, Integer::sum);
        }
        return added;
    }
    /**
     * Performs the observe card operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param card card (<code>CardRef</code>)
     */
    public synchronized void observeCard(CardRef card) {
        if (!catalogue.contains(card)) throw new IllegalArgumentException("Unknown card: " + card);
        if (ownership != null) ownership.excludeSolution(card);
        excluded.add(card);
    }
    /**
     * Performs the observe accepted suggestion operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param theory theory (<code>Theory</code>)
     */
    public synchronized void observeAcceptedSuggestion(Theory theory) {
        if (!catalogue.contains(theory)) throw new IllegalArgumentException("Unknown theory");
        attempted.add(theory);
    }
    /**
     * Performs the observe room entry operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param room room (<code>String</code>)
     */
    public synchronized void observeRoomEntry(String room) {
        if (room != null) visits.merge(room.toLowerCase(Locale.ROOT), 1, Integer::sum);
    }
    /**
     * Returns the result of the view operation.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>View</code> value
     */
    public synchronized View view() {
        Set<CardRef> combined = new LinkedHashSet<>(excluded);
        if (ownership != null) combined.addAll(ownership.snapshot().excludedFromSolution());
        return new View(catalogue, combined, attempted, visits, safeControls, resolvedAttempts);
    }

    /**
     * Represents the data record for view.
     * @param catalogue catalogue (<code>CardCatalogue</code>)
     * @param excluded excluded (<code>Set&lt;CardRef&gt;</code>)
     * @param attempted attempted (<code>Set&lt;Theory&gt;</code>)
     * @param visits visits (<code>Map&lt;String, Integer&gt;</code>)
     * @param safeControls safe controls (<code>Set&lt;CardRef&gt;</code>)
     * @param resolvedAttempts resolved attempts (<code>Map&lt;Theory, Integer&gt;</code>)
     */
    public record View(CardCatalogue catalogue, Set<CardRef> excluded, Set<Theory> attempted,
                       Map<String, Integer> visits, Set<CardRef> safeControls, Map<Theory,Integer> resolvedAttempts) {
        /**
         * Creates a new <code>View</code>.
         *
         * @param catalogue catalogue (<code>CardCatalogue</code>)
         * @param excluded excluded (<code>Set&lt;CardRef&gt;</code>)
         * @param attempted attempted (<code>Set&lt;Theory&gt;</code>)
         * @param visits visits (<code>Map&lt;String, Integer&gt;</code>)
         */
        public View(CardCatalogue catalogue, Set<CardRef> excluded, Set<Theory> attempted, Map<String,Integer> visits) {
            this(catalogue, excluded, attempted, visits, Set.of(), Map.of());
        }
        /**
         * Creates a new <code>View</code>.
         *
         * @param catalogue catalogue (<code>CardCatalogue</code>)
         * @param excluded excluded (<code>Set&lt;CardRef&gt;</code>)
         * @param attempted attempted (<code>Set&lt;Theory&gt;</code>)
         * @param visits visits (<code>Map&lt;String, Integer&gt;</code>)
         * @param safeControls safe controls (<code>Set&lt;CardRef&gt;</code>)
         * @param resolvedAttempts resolved attempts (<code>Map&lt;Theory, Integer&gt;</code>)
         */
        public View {
            Objects.requireNonNull(catalogue);
            excluded = Set.copyOf(excluded);
            attempted = Set.copyOf(attempted);
            visits = Map.copyOf(visits);
            safeControls = Set.copyOf(safeControls);
            resolvedAttempts = Map.copyOf(resolvedAttempts);
        }
        /**
         * Returns the result of the attempts operation.
         * Delegates to <code>Math.max</code>.
         *
         * @param theory theory (<code>Theory</code>)
         * @return the resulting <code>int</code> value
         */
        public int attempts(Theory theory) { return Math.max(attempted.contains(theory) ? 1 : 0, resolvedAttempts.getOrDefault(theory, 0)); }
        /**
         * Returns the result of the safe control operation.
         * Delegates to <code>safeControls.contains</code>.
         *
         * @param card card (<code>CardRef</code>)
         * @return the result of the check
         */
        public boolean safeControl(CardRef card) { return safeControls.contains(card); }
        /**
         * Returns the result of the with excluded operation.
         *
         * @param cards cards (<code>Set&lt;CardRef&gt;</code>)
         * @return the resulting <code>View</code> value
         */
        public View withExcluded(Set<CardRef> cards) { return new View(catalogue, cards, attempted, visits, safeControls, resolvedAttempts); }
        /**
         * Returns the result of the candidates operation.
         *
         * @param kind kind (<code>CardKind</code>)
         * @return the resulting <code>List&lt;CardRef&gt;</code> value
         */
        public List<CardRef> candidates(CardKind kind) {
            return catalogue.cards(kind).stream().filter(c -> !excluded.contains(c)).toList();
        }
        /**
         * Returns the result of the certain theory operation.
         *
         * @return the resulting <code>Optional&lt;Theory&gt;</code> value
         */
        public Optional<Theory> certainTheory() {
            var a = candidates(CardKind.ACTOR); var w = candidates(CardKind.WEAPON); var r = candidates(CardKind.ROOM);
            if (a.size() == 1 && w.size() == 1 && r.size() == 1) return Optional.of(new Theory(a.getFirst(), w.getFirst(), r.getFirst()));
            return Optional.empty();
        }
        /**
         * Returns the result of the candidate count operation.
         *
         * @return the resulting <code>long</code> value
         */
        public long candidateCount() {
            return (long)candidates(CardKind.ACTOR).size() * candidates(CardKind.WEAPON).size() * candidates(CardKind.ROOM).size();
        }
        /**
         * Returns the result of the visits operation.
         *
         * @param room room (<code>String</code>)
         * @return the resulting <code>int</code> value
         */
        public int visits(String room) { return room == null ? 0 : visits.getOrDefault(room.toLowerCase(Locale.ROOT), 0); }
    }

    /**
     * Represents the data record for card owner.
     * @param kind kind (<code>Kind</code>)
     * @param playerId player ID (<code>int</code>)
     */
    public record CardOwner(Kind kind, int playerId) {
        /**
         * Enumerates the supported kind.
         */
        public enum Kind { /** Enumeration value for player. */ PLAYER, /** Enumeration value for public. */ PUBLIC, /** Enumeration value for solution. */ SOLUTION }
        /** Public stored as <code>CardOwner</code>. */
        public static final CardOwner PUBLIC = new CardOwner(Kind.PUBLIC, 0);
        /** Solution stored as <code>CardOwner</code>. */
        public static final CardOwner SOLUTION = new CardOwner(Kind.SOLUTION, 0);
        /**
         * Creates a new <code>CardOwner</code>.
         *
         * @param kind kind (<code>Kind</code>)
         * @param playerId player ID (<code>int</code>)
         */
        public CardOwner {
            Objects.requireNonNull(kind);
            if (kind != Kind.PLAYER && playerId != 0) throw new IllegalArgumentException("Invalid special owner");
        }
        /**
         * Returns the result of the player operation.
         *
         * @param id ID (<code>int</code>)
         * @return the resulting <code>CardOwner</code> value
         */
        public static CardOwner player(int id) { return new CardOwner(Kind.PLAYER, id); }
    }

    /**
     * Represents the data record for ownership snapshot.
     * @param domains domains (<code>Map&lt;CardRef, Set&lt;CardOwner&gt;&gt;</code>)
     * @param observations observations (<code>List&lt;RefutationObservation&gt;</code>)
     */
    public record OwnershipSnapshot(Map<CardRef, Set<CardOwner>> domains,
                                    List<RefutationObservation> observations) {
        /**
         * Creates a new <code>OwnershipSnapshot</code>.
         *
         * @param domains domains (<code>Map&lt;CardRef, Set&lt;CardOwner&gt;&gt;</code>)
         * @param observations observations (<code>List&lt;RefutationObservation&gt;</code>)
         */
        public OwnershipSnapshot {
            Map<CardRef, Set<CardOwner>> copy = new LinkedHashMap<>();
            domains.forEach((card, owners) -> copy.put(card, Set.copyOf(owners)));
            domains = Collections.unmodifiableMap(copy);
            observations = List.copyOf(observations);
        }
        /**
         * Returns the result of the possible owners operation.
         *
         * @param card card (<code>CardRef</code>)
         * @return the resulting <code>Set&lt;CardOwner&gt;</code> value
         */
        public Set<CardOwner> possibleOwners(CardRef card) {
            Set<CardOwner> result = domains.get(card);
            if (result == null) throw new IllegalArgumentException("Unknown card: " + card);
            return result;
        }
        /**
         * Returns the result of the confirmed owner operation.
         *
         * @param card card (<code>CardRef</code>)
         * @return the resulting <code>Optional&lt;CardOwner&gt;</code> value
         */
        public Optional<CardOwner> confirmedOwner(CardRef card) {
            Set<CardOwner> owners = possibleOwners(card);
            return owners.size() == 1 ? Optional.of(owners.iterator().next()) : Optional.empty();
        }
        /**
         * Returns the result of the excluded from solution operation.
         *
         * @return the resulting <code>Set&lt;CardRef&gt;</code> value
         */
        public Set<CardRef> excludedFromSolution() {
            Set<CardRef> result = new LinkedHashSet<>();
            domains.forEach((card, owners) -> { if (!owners.contains(CardOwner.SOLUTION)) result.add(card); });
            return Collections.unmodifiableSet(result);
        }
        /**
         * Returns the result of the candidates operation.
         *
         * @param kind kind (<code>CardKind</code>)
         * @return the resulting <code>List&lt;CardRef&gt;</code> value
         */
        public List<CardRef> candidates(CardKind kind) {
            return domains.keySet().stream().filter(c -> c.kind() == kind && possibleOwners(c).contains(CardOwner.SOLUTION)).toList();
        }
    }

    /**
     * Represents the data record for refutation observation.
     * @param eventId event ID (<code>long</code>)
     * @param investigatorId investigator ID (<code>int</code>)
     * @param theory theory (<code>Theory</code>)
     * @param passedPlayers passed players (<code>List&lt;Integer&gt;</code>)
     * @param refuterId refuter ID (<code>Integer</code>)
     * @param revealedCard revealed card (<code>CardRef</code>)
     */
    public record RefutationObservation(long eventId, int investigatorId, Theory theory,
                                        List<Integer> passedPlayers, Integer refuterId, CardRef revealedCard) {
        /**
         * Creates a new <code>RefutationObservation</code>.
         *
         * @param eventId event ID (<code>long</code>)
         * @param investigatorId investigator ID (<code>int</code>)
         * @param theory theory (<code>Theory</code>)
         * @param passedPlayers passed players (<code>List&lt;Integer&gt;</code>)
         * @param refuterId refuter ID (<code>Integer</code>)
         * @param revealedCard revealed card (<code>CardRef</code>)
         */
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
        /**
         * Returns the result of the for observer operation.
         *
         * @param observerId observer ID (<code>int</code>)
         * @return the resulting <code>RefutationObservation</code> value
         */
        public RefutationObservation forObserver(int observerId) {
            if (observerId == investigatorId || revealedCard == null) return this;
            return new RefutationObservation(eventId, investigatorId, theory, passedPlayers, refuterId, null);
        }
    }

    /**
     * Represents the knowledge conflict exception.
     * Extends <code>IllegalArgumentException</code>.
     */
    public static final class KnowledgeConflictException extends IllegalArgumentException {
        /** Serial version uid stored as <code>long</code>. */
        private static final long serialVersionUID = 1L;
        /**
         * Creates a new <code>KnowledgeConflictException</code>.
         *
         * @param message message (<code>String</code>)
         */
        public KnowledgeConflictException(String message) { super(message); }
    }

    /**
     * Represents the ownership matrix.
     */
    public static final class OwnershipMatrix {
        /** Catalogue stored as <code>CardCatalogue</code>. */
        private final CardCatalogue catalogue;
        /** Observer ID stored as <code>int</code>. */
        private final int observerId;
        /** Hand sizes stored as <code>Map&lt;Integer, Integer&gt;</code>. */
        private final Map<Integer, Integer> handSizes;
        /** Observations stored as <code>Map&lt;Long, RefutationObservation&gt;</code>. */
        private final Map<Long, RefutationObservation> observations = new LinkedHashMap<>();
        /** Domains stored as <code>Map&lt;CardRef, Set&lt;CardOwner&gt;&gt;</code>. */
        private Map<CardRef, Set<CardOwner>> domains;

        /**
         * Creates a new <code>OwnershipMatrix</code>.
         *
         * @param catalogue catalogue (<code>CardCatalogue</code>)
         * @param observerId observer ID (<code>int</code>)
         * @param handSizes hand sizes (<code>Map&lt;Integer, Integer&gt;</code>)
         * @param ownCards own cards (<code>Collection&lt;CardRef&gt;</code>)
         * @param publicCards public cards (<code>Collection&lt;CardRef&gt;</code>)
         */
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
        /**
         * Returns the result of the unique operation.
         *
         * @param cards cards (<code>Collection&lt;CardRef&gt;</code>)
         * @return the resulting <code>Set&lt;CardRef&gt;</code> value
         */
        private Set<CardRef> unique(Collection<CardRef> cards) {
            Set<CardRef> result = new LinkedHashSet<>();
            for (CardRef card : cards) if (!catalogue.contains(card) || !result.add(card)) throw new IllegalArgumentException("Invalid initial card: " + card);
            return result;
        }
        /**
         * Returns the result of the snapshot operation.
         * Execution is synchronized on the method's monitor.
         *
         * @return the resulting <code>OwnershipSnapshot</code> value
         */
        public synchronized OwnershipSnapshot snapshot() { return new OwnershipSnapshot(domains, new ArrayList<>(observations.values())); }
        /**
         * Performs the exclude solution operation.
         * Delegates to <code>mutate</code>.
         * Execution is synchronized on the method's monitor.
         *
         * @param card card (<code>CardRef</code>)
         */
        public synchronized void excludeSolution(CardRef card) {
            mutate(copy -> remove(copy, card, CardOwner.SOLUTION), observations.values());
        }
        /**
         * Returns the result of the observe operation.
         * Execution is synchronized on the method's monitor.
         *
         * @param observation observation (<code>RefutationObservation</code>)
         * @return the result of the check
         */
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
        /**
         * Performs the mutate operation.
         *
         * @param operation operation (<code>Consumer&lt;Map&lt;CardRef, Set&lt;CardOwner&gt;&gt;&gt;</code>)
         * @param events events (<code>Collection&lt;RefutationObservation&gt;</code>)
         */
        private void mutate(Consumer<Map<CardRef, Set<CardOwner>>> operation, Collection<RefutationObservation> events) {
            Map<CardRef, Set<CardOwner>> copy = new LinkedHashMap<>();
            domains.forEach((card, owners) -> copy.put(card, new LinkedHashSet<>(owners)));
            operation.accept(copy);
            propagate(copy, events);
            domains = copy;
        }
        /**
         * Returns the result of the domain operation.
         *
         * @param map map (<code>Map&lt;CardRef, Set&lt;CardOwner&gt;&gt;</code>)
         * @param card card (<code>CardRef</code>)
         * @return the resulting <code>Set&lt;CardOwner&gt;</code> value
         */
        private static Set<CardOwner> domain(Map<CardRef, Set<CardOwner>> map, CardRef card) {
            Set<CardOwner> options = map.get(card);
            if (options == null) throw new IllegalArgumentException("Unknown card: " + card);
            return options;
        }
        /**
         * Removes the value or state handled by this method.
         *
         * @param map map (<code>Map&lt;CardRef, Set&lt;CardOwner&gt;&gt;</code>)
         * @param card card (<code>CardRef</code>)
         * @param owner owner (<code>CardOwner</code>)
         * @return the result of the check
         */
        private static boolean remove(Map<CardRef, Set<CardOwner>> map, CardRef card, CardOwner owner) {
            Set<CardOwner> options = domain(map, card);
            boolean changed = options.remove(owner);
            if (options.isEmpty()) throw new KnowledgeConflictException("No possible owner for " + card);
            return changed;
        }
        /**
         * Returns the result of the force operation.
         *
         * @param map map (<code>Map&lt;CardRef, Set&lt;CardOwner&gt;&gt;</code>)
         * @param card card (<code>CardRef</code>)
         * @param owner owner (<code>CardOwner</code>)
         * @return the result of the check
         */
        private static boolean force(Map<CardRef, Set<CardOwner>> map, CardRef card, CardOwner owner) {
            Set<CardOwner> options = domain(map, card);
            if (!options.contains(owner)) throw new KnowledgeConflictException("Impossible owner for " + card);
            if (options.size() == 1) return false;
            options.retainAll(Set.of(owner));
            return true;
        }
        /**
         * Returns the result of the quota operation.
         *
         * @param map map (<code>Map&lt;CardRef, Set&lt;CardOwner&gt;&gt;</code>)
         * @param cards cards (<code>Collection&lt;CardRef&gt;</code>)
         * @param owner owner (<code>CardOwner</code>)
         * @param count count (<code>int</code>)
         * @return the result of the check
         */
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
        /**
         * Performs the propagate operation.
         *
         * @param map map (<code>Map&lt;CardRef, Set&lt;CardOwner&gt;&gt;</code>)
         * @param events events (<code>Collection&lt;RefutationObservation&gt;</code>)
         */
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
