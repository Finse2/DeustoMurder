package mockClasses;

import game.ai.core.*;
import game.ai.deduction.DeductionEngine;
import game.ai.deduction.ProbabilityEngine;
import game.ai.model.*;
import game.ai.pathfinding.PathPlanner;
import game.ai.pathfinding.PathPlanner.Cell;
import game.ai.pathfinding.PathPlanner.RoomGeometry;
import game.ai.knowledge.BotKnowledge.*;
import java.util.*;

/**
 * Represents the artificial detectives mock.
 */
public final class ArtificialDetectivesMock {
    /** Checks stored as <code>int</code>. */
    private static int checks;
    /** Match stored as <code>UUID</code>. */
    private static final UUID MATCH = UUID.fromString("00000000-0000-0000-0000-000000000001");
    /** ID stored as <code>int</code>. */
    private static final int ID = 7;
    /** A stored as <code>CardRef</code>. */
    private static final CardRef A = new CardRef(CardKind.ACTOR, "Garaizar");
    /** B stored as <code>CardRef</code>. */
    private static final CardRef B = new CardRef(CardKind.ACTOR, "Luka");
    /** W stored as <code>CardRef</code>. */
    private static final CardRef W = new CardRef(CardKind.WEAPON, "Tiza");
    /** X stored as <code>CardRef</code>. */
    private static final CardRef X = new CardRef(CardKind.WEAPON, "Cable");
    /** R stored as <code>CardRef</code>. */
    private static final CardRef R = new CardRef(CardKind.ROOM, "CRAI");
    /** S stored as <code>CardRef</code>. */
    private static final CardRef S = new CardRef(CardKind.ROOM, "Decanato");
    /** Catalogue stored as <code>CardCatalogue</code>. */
    private static final CardCatalogue CATALOGUE = new CardCatalogue(List.of(A, B, W, X, R, S));
    /** Answer stored as <code>Theory</code>. */
    private static final Theory ANSWER = new Theory(B, X, R);
    /** Corridor stored as <code>MoveOption</code>. */
    private static final MoveOption CORRIDOR = new MoveOption(7, 5, 2, null, false);
    /** Room stored as <code>MoveOption</code>. */
    private static final MoveOption ROOM = new MoveOption(2, 1, 3, R.name(), false);
    /** Accusation stored as <code>MoveOption</code>. */
    private static final MoveOption ACCUSATION = new MoveOption(10, 9, 4, "Sala de Acusacion", true);

    /**
     * Entry point for <code>ArtificialDetectivesMock</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        System.out.println("=== DEUSTO MURDER / ARTIFICIAL DETECTIVES ===");
        for (BotDifficulty difficulty : BotDifficulty.values()) runScenario(difficulty);
        verifySnapshots();
        verifyIsolation();
        verifyRandomSeeds();
        System.out.printf("[ OK ] AI Core: %d checks passed.%n", checks);
        KnowledgeTests.run();
        DeductionTests.run();
        ProbabilityTests.run();
        verifyPathPlanning();
        verifyInvestigation();
    }
    /**
     * Performs the verify investigation operation.
     */
    private static void verifyInvestigation() {
        int before = checks;
        var snapshot = state(1, true, R.name(), 0, false, true, false, true, null);
        var order = new ArrayList<>(List.of(2, 3));
        var ordered = snapshot.withRefutationOrder(order);
        order.clear();
        check(snapshot.refutationOrder().isEmpty(), "Legacy snapshot has unknown order");
        check(ordered.refutationOrder().orElseThrow().equals(List.of(2, 3)), "Order copied");
        check(snapshot.withRefutationOrder(List.of()).refutationOrder().orElseThrow().isEmpty(), "Known empty order distinct from unknown");
        expectFailure(UnsupportedOperationException.class, () -> ordered.refutationOrder().orElseThrow().clear());
        expectFailure(IllegalArgumentException.class, () -> snapshot.withRefutationOrder(List.of(2, 2)));
        expectFailure(IllegalArgumentException.class, () -> snapshot.withRefutationOrder(List.of(ID)));
        Map<CardRef, Set<CardOwner>> owners = new LinkedHashMap<>();
        for (CardRef c : ANSWER.cards()) owners.put(c, Set.of(CardOwner.SOLUTION));
        owners.put(A, Set.of(CardOwner.player(2)));
        owners.put(W, Set.of(CardOwner.player(3)));
        owners.put(S, Set.of(CardOwner.player(ID)));
        var report = new ProbabilityEngine(64, 1000).estimate(new OwnershipSnapshot(owners, List.of()), Map.of(ID,1,2,1,3,1), ID, 42);
        Theory probe = new Theory(A, W, R);
        var first = report.evaluate(probe, List.of(2,3), Set.of(A));
        var reverse = report.evaluate(probe, List.of(3,2), Set.of(A));
        check(Math.abs(first.newCardProbability()) < 1e-9, "Known first refuter masks later novel card");
        check(Math.abs(reverse.newCardProbability()-1) < 1e-9, "Reversing order reveals novel card");
        check(Math.abs(first.refutationProbability()-1) < 1e-9, "Refutation probability");
        check(report.evaluate(probe,List.of(),Set.of()).equals(new ProbabilityEngine.Report.SuggestionValue(0,0,0)), "No eligible opponents");
        check(Math.abs(report.evaluate(probe,List.of(3),Set.of(A)).newCardProbability()-1)<1e-9, "Excluded player cannot refute");
        expectFailure(IllegalArgumentException.class, () -> report.evaluate(probe,List.of(99),Set.of()));
        expectFailure(IllegalArgumentException.class, () -> report.evaluate(probe,List.of(2,2),Set.of()));
        var bot = new ArtificialDetective(MATCH, ID, BotDifficulty.INSPECTOR, CATALOGUE, List.of(S), List.of(), 3, Map.of(ID,1,2,1,3,1));
        bot.observeAcceptedSuggestion(probe);
        check(bot.knowledge().attempts(probe)==1,"Accepted suggestion counts once");
        var e = new RefutationObservation(1, ID, probe, List.of(), 2, A);
        check(bot.observeRefutation(e),"First result accepted");
        check(bot.knowledge().attempts(probe)==1,"Accepted and resolved event not double counted");
        check(!bot.observeRefutation(e) && bot.knowledge().attempts(probe)==1,"Duplicate event cannot inflate attempts");
        check(bot.observeRefutation(new RefutationObservation(2, ID, probe, List.of(), 2, A)),"Repeated question resolved");
        check(bot.knowledge().attempts(probe)==2,"Repeated question counted");
        check(bot.knowledge().safeControl(S) && !bot.knowledge().safeControl(A),"Only own/public cards are safe controls");
        check(bot.knowledge().withExcluded(Set.of(A,W)).attempts(probe)==2,"Refined view retains history");
        expectFailure(UnsupportedOperationException.class, () -> bot.knowledge().resolvedAttempts().clear());
        for(int seed=0;seed<12;seed++) {
            var d=DeductionTests.deal(seed,3,3,3,3,2);
            var mastermind=new ArtificialDetective(MATCH,1,BotDifficulty.MASTERMIND,d.catalogue(),d.hands().get(1),d.clues(),seed,d.sizes());
            var estimate=mastermind.estimate().orElseThrow();
            Random random=new Random(seed);
            for(int j=0;j<20;j++) {
                Theory t=DeductionTests.randomTheory(d.catalogue(),random);
                var value=estimate.evaluate(t,List.of(2,3),Set.of());
                check(value.informationGain()+1e-9>=estimate.informationGain(t),"Ordered identity refines binary outcome");
                check(value.informationGain()<=Math.min(estimate.entropy(),Math.log(3)/Math.log(2))+1e-9,"Ordered gain bounded by outcome entropy");
                check(Math.abs(value.newCardProbability()-value.refutationProbability())<1e-9,"All matching cards novel");
                check(estimate.evaluate(t,List.of(2,3),Set.copyOf(t.cards())).newCardProbability()==0,"Known cards cannot yield novel reveal");
                check(estimate.evaluate(t,List.of(2),Set.of()).refutationProbability()<=value.refutationProbability()+1e-9,"Ineligible opponent removed");
            }
            var turn=new BotSnapshot(MATCH,1,1,true,d.catalogue().cards(CardKind.ROOM).getFirst().name(),0,false,true,false,true,null,List.of()).withRefutationOrder(List.of(3,2));
            check(mastermind.decide(turn).orElseThrow().matches(turn,d.catalogue()),"Ordered strategy legal");
        }
        System.out.printf("[ OK ] Investigation Strategy: %,d checks passed.%n", checks-before);
    }
    /**
     * Returns the result of the geometry operation.
     *
     * @param name name (<code>String</code>)
     * @param position position (<code>Cell</code>)
     * @param entrance entrance (<code>Cell</code>)
     * @param accusation accusation (<code>boolean</code>)
     * @return the resulting <code>RoomGeometry</code> value
     */
    private static RoomGeometry geometry(String name, Cell position, Cell entrance, boolean accusation) {
        return new RoomGeometry(name, Set.of(position), Set.of(entrance), Set.of(position), accusation);
    }
    /**
     * Performs the verify path planning operation.
     */
    private static void verifyPathPlanning() {
        int before = checks;
        Cell r = new Cell(1, 0), s = new Cell(7, 0), a = new Cell(8, 2);
        var planner = new PathPlanner(9, 3, List.of(geometry(R.name(), r, new Cell(1, 1), false),
                geometry(S.name(), s, new Cell(7, 1), false), geometry(ACCUSATION.roomName(), a, new Cell(8, 1), true)));
        check(planner.distance(new Cell(2, 1), R.name()).orElseThrow() == 2, "Corridor entry cost");
        check(planner.distance(r, S.name()).orElseThrow() == 8, "Exit plus corridor plus entry");
        check(planner.distance(r, R.name()).orElseThrow() == 0, "Already in room");
        check(planner.distance(new Cell(-1, 0), R.name()).isEmpty(), "Outside board unreachable");
        check(planner.distance(r, "Missing room").isEmpty(), "Unknown room unreachable");
        var detour = new PathPlanner(7, 5, List.of(new RoomGeometry(R.name(),
                Set.of(new Cell(3, 0), new Cell(3, 1), new Cell(3, 2), new Cell(3, 3), new Cell(6, 0)),
                Set.of(new Cell(6, 1)), Set.of(new Cell(6, 0)), false)));
        check(detour.distance(new Cell(2, 1), R.name()).orElseThrow() == 11, "BFS detour around walls");
        var isolated = new PathPlanner(3, 3, List.of(new RoomGeometry(R.name(),
                Set.of(new Cell(1, 0), new Cell(1, 1), new Cell(1, 2), new Cell(2, 0)),
                Set.of(new Cell(2, 1)), Set.of(new Cell(2, 0)), false)));
        check(isolated.distance(new Cell(0, 1), R.name()).isEmpty(), "Disconnected target");
        Cell start = new Cell(4, 1);
        MoveOption left = new MoveOption(2, 1, 2, null, false);
        MoveOption right = new MoveOption(6, 1, 2, null, false);
        var legal = List.of(left, right);
        var routes = planner.routes(start, legal, null);
        check(routes.moves().size() == legal.size(), "Only supplied legal options");
        expectFailure(UnsupportedOperationException.class, () -> routes.moves().get(left).clear());
        expectFailure(IllegalArgumentException.class, () -> new BotSnapshot(MATCH, ID, 1, true, null, 2,
                false, false, false, true, null, List.of(left), routes));
        var state = new BotSnapshot(MATCH, ID, 1, true, null, 2, false, false, false, true, null, legal, routes);
        var bot = create(BotDifficulty.DETECTIVE, 3);
        for (int i = 0; i < 10; i++) bot.observeRoomEntry(S.name());
        check(bot.decide(state).orElseThrow().action().move().equals(left), "Prefer progress to unvisited room");
        for (BotDifficulty difficulty : List.of(BotDifficulty.DETECTIVE, BotDifficulty.INSPECTOR, BotDifficulty.MASTERMIND)) {
            var certain = create(difficulty, 42);
            certain.observeRevealedCard(S);
            for (int i = 0; i < 100; i++) {
                var decision = certain.decide(state).orElseThrow();
                check(decision.action().move().equals(right), "Approach accusation room before reachable");
                check(decision.matches(state, CATALOGUE), "Plan remains legal");
            }
        }
        var passage = new BotSnapshot(MATCH, ID, 2, true, R.name(), 0, true, false, false, false, S.name(), List.of(), planner.routes(r, List.of(), s));
        check(create(BotDifficulty.DETECTIVE, 1).decide(passage).orElseThrow().action().type() == BotAction.Type.USE_SECRET_PASSAGE,
                "Explore new room via available passage");
        var certain = create(BotDifficulty.DETECTIVE, 1);
        certain.observeRevealedCard(S);
        check(certain.decide(passage).orElseThrow().action().type() == BotAction.Type.USE_SECRET_PASSAGE,
                "Use passage as shortcut towards accusation");
        var reverse = new BotSnapshot(MATCH, ID, 3, true, S.name(), 0, true, false, false, false, R.name(), List.of(), planner.routes(s, List.of(), r));
        check(certain.decide(reverse).orElseThrow().action().type() == BotAction.Type.ROLL_DICE,
                "Avoid passage away from accusation");
        for (int x = 0; x < 9; x++) {
            Cell c = new Cell(x, 1);
            check(planner.distance(c, R.name()).orElseThrow() == Math.abs(x - 1) + 1, "Exact BFS corridor distances");
            check(planner.distance(c, S.name()).orElseThrow() == Math.abs(x - 7) + 1, "Exact BFS second room distances");
        }
        System.out.printf("[ OK ] Path Planning: %,d checks passed.%n", checks - before);
    }
    /**
     * Creates the value or state handled by this method.
     *
     * @param difficulty difficulty (<code>BotDifficulty</code>)
     * @param seed seed (<code>long</code>)
     * @return the resulting <code>ArtificialDetective</code> value
     */
    private static ArtificialDetective create(BotDifficulty difficulty, long seed) {
        return new ArtificialDetective(MATCH, ID, difficulty, CATALOGUE, List.of(A), List.of(W), seed);
    }
    /**
     * Returns the result of the state operation.
     *
     * @param revision revision (<code>long</code>)
     * @param active active (<code>boolean</code>)
     * @param room room (<code>String</code>)
     * @param remaining remaining (<code>int</code>)
     * @param roll roll (<code>boolean</code>)
     * @param suggest suggest (<code>boolean</code>)
     * @param accuse accuse (<code>boolean</code>)
     * @param end end (<code>boolean</code>)
     * @param passage passage (<code>String</code>)
     * @param moves moves (<code>MoveOption[]</code>)
     * @return the resulting <code>BotSnapshot</code> value
     */
    private static BotSnapshot state(long revision, boolean active, String room, int remaining,
                                     boolean roll, boolean suggest, boolean accuse, boolean end, String passage, MoveOption... moves) {
        return new BotSnapshot(MATCH, ID, revision, active, room, remaining, roll, suggest, accuse, end, passage, List.of(moves));
    }
    /**
     * Returns the result of the next operation.
     *
     * @param controller controller (<code>BotController</code>)
     * @param snapshot snapshot (<code>BotSnapshot</code>)
     * @param expected expected (<code>BotAction.Type</code>)
     * @return the resulting <code>BotDecision</code> value
     */
    private static BotDecision next(BotController controller, BotSnapshot snapshot, BotAction.Type expected) {
        BotDecision decision = controller.decide(snapshot).orElseThrow();
        check(decision.action().type() == expected, "Expected " + expected + ", got " + decision.action().type());
        check(decision.matches(snapshot, CATALOGUE), "Legal decision");
        check(controller.decide(snapshot).isEmpty(), "No duplicate revision");
        return decision;
    }
    /**
     * Performs the run scenario operation.
     *
     * @param difficulty difficulty (<code>BotDifficulty</code>)
     */
    private static void runScenario(BotDifficulty difficulty) {
        var bot = create(difficulty, 42);
        var controller = new BotController(MATCH);
        controller.register(bot);
        check(bot.knowledge().candidateCount() == 2, "Initial knowledge");
        var inactive = state(0, false, null, 0, false, false, false, false, null);
        check(controller.decide(inactive).isEmpty(), "Inactive bot");
        next(controller, state(1, true, null, 0, true, false, false, false, null), BotAction.Type.ROLL_DICE);
        var move = next(controller, state(2, true, null, 5, false, false, false, true, null, ROOM, CORRIDOR, ACCUSATION), BotAction.Type.MOVE);
        check(!move.action().move().accusationRoom(), "Avoid premature accusation");
        if (difficulty == BotDifficulty.DETECTIVE) check(move.action().move().equals(ROOM), "Prefer room");
        // Supply a new authoritative turn in a room regardless of the previous random move.
        bot.observeRoomEntry(R.name());
        var suggestion = next(controller, state(3, true, R.name(), 0, false, true, false, true, null), BotAction.Type.SUGGEST);
        check(suggestion.action().theory().room().equals(R), "Suggestion room must match");
        bot.observeAcceptedSuggestion(suggestion.action().theory());
        if (difficulty == BotDifficulty.DETECTIVE) check(suggestion.action().theory().equals(ANSWER), "Prefer unknown cards");
        next(controller, state(4, true, R.name(), 0, false, false, false, true, null), BotAction.Type.END_TURN);
        bot.observeRevealedCard(S);
        check(bot.knowledge().certainTheory().orElseThrow().equals(ANSWER), "Unique theory from visible clues");
        var finalMove = next(controller, state(5, true, null, 5, false, false, false, true, null, ROOM, ACCUSATION), BotAction.Type.MOVE);
        check(finalMove.action().move().equals(ACCUSATION), "Enter accusation room when certain");
        var accusation = next(controller, state(6, true, ACCUSATION.roomName(), 0, false, false, true, false, null), BotAction.Type.ACCUSE);
        check(accusation.action().theory().equals(ANSWER), "Correct unique theory");
        controller.decide(state(10, false, null, 0, false, false, false, false, null));
        check(controller.decide(state(9, true, null, 0, true, false, false, false, null)).isEmpty(), "Reject stale turn after inactive snapshot");
        controller.close();
        expectFailure(IllegalStateException.class, () -> controller.decide(inactive));
        System.out.println("[ OK ] " + difficulty + " — decision flow and evidence");
    }
    /**
     * Performs the verify snapshots operation.
     */
    private static void verifySnapshots() {
        var room = state(1, true, R.name(), 0, true, false, false, false, S.name());
        check(!room.allows(BotAction.suggest(ANSWER), CATALOGUE), "No suggestion when turn starts in room");
        check(room.allows(BotAction.passage(), CATALOGUE), "Available passage");
        var after = state(2, true, S.name(), 0, false, true, false, true, null);
        check(!after.allows(BotAction.suggest(ANSWER), CATALOGUE), "Reject wrong suggestion room");
        check(!after.allows(BotAction.roll(), CATALOGUE), "No dice after passage");
        check(!after.allows(BotAction.accuse(ANSWER), CATALOGUE), "No accusation outside accusation room");
        var forced = state(3, true, ACCUSATION.roomName(), 0, false, false, true, false, null);
        check(!forced.allows(BotAction.end(), CATALOGUE), "No ending turn in accusation room");
        expectFailure(IllegalArgumentException.class, () -> state(4, true, null, 1, false, false, false, true, null, ROOM));
        expectFailure(IllegalArgumentException.class, () -> state(4, true, null, 0, false, false, true, true, null));
        var mutable = new ArrayList<>(List.of(ROOM));
        var snapshot = new BotSnapshot(MATCH, ID, 5, true, null, 3, false, false, false, true, null, mutable);
        mutable.clear();
        check(snapshot.moves().size() == 1, "Immutable movement snapshot");
        System.out.println("[ OK ] Turn rules and immutable snapshots");
    }
    /**
     * Performs the verify isolation operation.
     */
    private static void verifyIsolation() {
        var one = create(BotDifficulty.DETECTIVE, 1);
        var two = create(BotDifficulty.DETECTIVE, 2);
        one.observeRevealedCard(S);
        check(one.knowledge().certainTheory().isPresent() && two.knowledge().certainTheory().isEmpty(), "No private clue sharing");
        expectFailure(UnsupportedOperationException.class, () -> one.knowledge().excluded().clear());
        expectFailure(IllegalArgumentException.class, () -> one.observeRevealedCard(new CardRef(CardKind.ROOM, "Not a room")));
        var wrong = new BotSnapshot(UUID.randomUUID(), ID, 1, true, null, 0, true, false, false, false, null, List.of());
        expectFailure(IllegalArgumentException.class, () -> one.decide(wrong));
        var ctrl = new BotController(MATCH);
        ctrl.register(one);
        expectFailure(IllegalArgumentException.class, () -> ctrl.register(two));
        ctrl.remove(ID);
        check(!ctrl.contains(ID), "Remove bot");
        System.out.println("[ OK ] Private knowledge and session isolation");
    }
    /**
     * Performs the verify random seeds operation.
     */
    private static void verifyRandomSeeds() {
        var s = state(1, true, null, 4, false, false, false, true, null, ROOM, CORRIDOR, ACCUSATION);
        for (long seed = 0; seed < 1000; seed++) {
            var a = create(BotDifficulty.ROOKIE, seed).decide(s).orElseThrow();
            var b = create(BotDifficulty.ROOKIE, seed).decide(s).orElseThrow();
            check(a.equals(b), "Seed must reproduce decisions");
            check(a.matches(s, CATALOGUE) && !a.action().move().accusationRoom(), "Legal seeded move");
        }
        System.out.println("[ OK ] 1,000 reproducible random seeds");
    }
    /**
     * Checks the value or state handled by this method.
     *
     * @param condition condition (<code>boolean</code>)
     * @param message message (<code>String</code>)
     */
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
    /**
     * Performs the expect failure operation.
     *
     * @param type type (<code>Class&lt;? extends RuntimeException&gt;</code>)
     * @param task task (<code>Runnable</code>)
     */
    private static void expectFailure(Class<? extends RuntimeException> type, Runnable task) {
        try { task.run(); } catch (RuntimeException e) { check(type.isInstance(e), "Unexpected exception " + e); return; }
        throw new AssertionError("Expected " + type.getSimpleName());
    }

    /**
     * Represents the knowledge tests.
     */
    private static final class KnowledgeTests {
        /** Checks stored as <code>int</code>. */
        private static int checks;
        /** Match stored as <code>UUID</code>. */
        private static final UUID MATCH = new UUID(0, 2);
        /** Cards stored as <code>List&lt;CardRef&gt;</code>. */
        private static final List<CardRef> CARDS = new ArrayList<>();
        static {
            for (CardKind k : CardKind.values()) for (int i = 0; i < (k == CardKind.ROOM ? 9 : 6); i++) CARDS.add(new CardRef(k, k.name() + i));
        }
        /** Catalogue stored as <code>CardCatalogue</code>. */
        private static final CardCatalogue CATALOGUE = new CardCatalogue(CARDS);
        /** Sizes stored as <code>Map&lt;Integer, Integer&gt;</code>. */
        private static final Map<Integer,Integer> SIZES = Map.of(1,4,2,4,3,4,4,4);
        /**
         * Represents the data record for deal.
         * @param solution solution (<code>Theory</code>)
         * @param hands hands (<code>Map&lt;Integer, List&lt;CardRef&gt;&gt;</code>)
         * @param clues clues (<code>List&lt;CardRef&gt;</code>)
         */
        private record Deal(Theory solution, Map<Integer,List<CardRef>> hands, List<CardRef> clues) {}
        /**
         * Returns the result of the deal operation.
         *
         * @param seed seed (<code>long</code>)
         * @return the resulting <code>Deal</code> value
         */
        private static Deal deal(long seed) {
            Random r = new Random(seed);
            Theory answer = new Theory(pick(CATALOGUE.cards(CardKind.ACTOR),r),pick(CATALOGUE.cards(CardKind.WEAPON),r),pick(CATALOGUE.cards(CardKind.ROOM),r));
            List<CardRef> deck = new ArrayList<>(CARDS);
            deck.removeAll(answer.cards()); Collections.shuffle(deck,r);
            Map<Integer,List<CardRef>> hands = new LinkedHashMap<>();
            for (int id=1; id<=4; id++) hands.put(id,List.copyOf(deck.subList((id-1)*4,id*4)));
            return new Deal(answer,hands,List.copyOf(deck.subList(16,deck.size())));
        }
        /**
         * Returns the result of the pick operation.
         * Delegates to <code>values.get</code>.
         *
         * @param <T> type parameter used by this method
         * @param values values (<code>List&lt;T&gt;</code>)
         * @param r r (<code>Random</code>)
         * @return the resulting <code>T</code> value
         */
        private static <T> T pick(List<T> values, Random r) { return values.get(r.nextInt(values.size())); }
        /**
         * Checks the value or state handled by this method.
         *
         * @param test test (<code>boolean</code>)
         * @param message message (<code>String</code>)
         */
        private static void check(boolean test,String message) { if (!test) throw new AssertionError(message); checks++; }
        /**
         * Performs the expect operation.
         *
         * @param type type (<code>Class&lt;? extends RuntimeException&gt;</code>)
         * @param task task (<code>Runnable</code>)
         */
        private static void expect(Class<? extends RuntimeException> type,Runnable task) {
            try { task.run(); } catch(RuntimeException e) { check(type.isInstance(e),"Wrong exception: "+e); return; }
            throw new AssertionError("Expected "+type.getSimpleName());
        }
        /**
         * Returns the result of the bot operation.
         *
         * @param d d (<code>Deal</code>)
         * @param id ID (<code>int</code>)
         * @return the resulting <code>ArtificialDetective</code> value
         */
        private static ArtificialDetective bot(Deal d,int id) {
            return new ArtificialDetective(MATCH,id,BotDifficulty.DETECTIVE,CATALOGUE,d.hands.get(id),d.clues,42,SIZES);
        }
        /**
         * Returns the result of the result operation.
         *
         * @param d d (<code>Deal</code>)
         * @param event event (<code>long</code>)
         * @param investigator investigator (<code>int</code>)
         * @param theory theory (<code>Theory</code>)
         * @param eligible eligible (<code>Set&lt;Integer&gt;</code>)
         * @return the resulting <code>RefutationObservation</code> value
         */
        private static RefutationObservation result(Deal d,long event,int investigator,Theory theory,Set<Integer> eligible) {
            List<Integer> passed = new ArrayList<>();
            for(int i=1;i<4;i++) {
                int id=(investigator-1+i)%4+1;
                if(!eligible.contains(id)) continue;
                for(CardRef c:d.hands.get(id)) if(theory.cards().contains(c)) return new RefutationObservation(event,investigator,theory,passed,id,c);
                passed.add(id);
            }
            return new RefutationObservation(event,investigator,theory,passed,null,null);
        }
        /**
         * Performs the soundness operation.
         *
         * @param d d (<code>Deal</code>)
         * @param b b (<code>ArtificialDetective</code>)
         */
        private static void soundness(Deal d,ArtificialDetective b) {
            OwnershipSnapshot view=b.ownership().orElseThrow();
            for(CardRef c:CARDS) {
                CardOwner actual=d.solution.cards().contains(c)?CardOwner.SOLUTION:d.clues.contains(c)?CardOwner.PUBLIC:null;
                if(actual==null) for(var e:d.hands.entrySet()) if(e.getValue().contains(c)) actual=CardOwner.player(e.getKey());
                check(view.possibleOwners(c).contains(actual),"Actual owner eliminated: "+c);
            }
            b.knowledge().certainTheory().ifPresent(t->check(t.equals(d.solution),"False certainty"));
        }
        /**
         * Performs the randomized operation.
         */
        private static void randomized() {
            for(int seed=0;seed<100;seed++) {
                Deal d=deal(seed); Random r=new Random(seed*31L+1); BotController router=new BotController(MATCH);
                List<ArtificialDetective> bots=new ArrayList<>();
                for(int id=1;id<=4;id++){var b=bot(d,id); bots.add(b);router.register(b);soundness(d,b);}
                for(int n=0;n<40;n++) {
                    int investigator=1+r.nextInt(4);
                    Theory t=new Theory(pick(CATALOGUE.cards(CardKind.ACTOR),r),pick(CATALOGUE.cards(CardKind.WEAPON),r),pick(CATALOGUE.cards(CardKind.ROOM),r));
                    Set<Integer> eligible=new HashSet<>(SIZES.keySet()); if(n>=20) eligible.remove(4);
                    if(!eligible.contains(investigator)) investigator=1;
                    var event=result(d,n,investigator,t,eligible);
                    check(router.publishEvidence(MATCH,event).size()==4,"Delivery");
                    check(router.publishEvidence(MATCH,event).isEmpty(),"Duplicate delivery");
                    for(var b:bots){
                        soundness(d,b);
                        var last=b.ownership().orElseThrow().observations().getLast();
                        check(last.revealedCard()==null||b.playerId()==investigator,"Private card leaked");
                    }
                }
            }
        }
        /**
         * Performs the rollback and privacy operation.
         */
        private static void rollbackAndPrivacy() {
            Deal d=deal(6); var b=bot(d,1);var view=b.ownership().orElseThrow();
            expect(KnowledgeConflictException.class,()->{
                Theory t=new Theory(d.hands.get(1).stream().filter(c->c.kind()==CardKind.ACTOR).findFirst().orElse(d.solution.actor()),d.solution.weapon(),d.solution.room());
                // A private reveal cannot belong to another player if the card is known to be ours/public.
                CardRef mine=d.hands.get(1).getFirst();
                t=switch(mine.kind()){case ACTOR->new Theory(mine,t.weapon(),t.room());case WEAPON->new Theory(t.actor(),mine,t.room());case ROOM->new Theory(t.actor(),t.weapon(),mine);};
                b.observeRefutation(new RefutationObservation(1,1,t,List.of(),2,mine));
            });
            check(b.ownership().orElseThrow().equals(view),"Rollback after conflicting evidence");
            expect(UnsupportedOperationException.class,()->view.domains().clear());
            expect(UnsupportedOperationException.class,()->view.possibleOwners(CARDS.getFirst()).clear());
            expect(IllegalArgumentException.class,()->b.observeRefutation(new RefutationObservation(2,2,d.solution,List.of(),3,d.solution.actor())));
            expect(IllegalArgumentException.class,()->new BotController(MATCH).publishEvidence(UUID.randomUUID(),new RefutationObservation(3,1,d.solution,List.of(),null,null)));
            // Force a known solution in a two-player, all-public-except-hands setup.
            List<CardRef> remaining=new ArrayList<>(CARDS);remaining.removeAll(d.solution.cards());
            var own=remaining.subList(0,4);var other=remaining.subList(4,8);var clues=remaining.subList(8,remaining.size());
            var two=new ArtificialDetective(MATCH,1,BotDifficulty.DETECTIVE,CATALOGUE,own,clues,0,Map.of(1,4,2,4));
            for(CardRef card:other) two.observeRevealedCard(card);
            check(two.knowledge().certainTheory().orElseThrow().equals(d.solution),"Unique solution in two-player game");
        }
        /**
         * Performs the roster sizes operation.
         */
        private static void rosterSizes() {
            Deal d=deal(87);
            List<CardRef> allNonSolution=new ArrayList<>(CARDS);
            allNonSolution.removeAll(d.solution.cards());
            for(int count=2;count<=4;count++) {
                Map<Integer,Integer> sizes=new LinkedHashMap<>();
                for(int id=1;id<=count;id++) sizes.put(id,4);
                List<CardRef> own=allNonSolution.subList(0,4);
                List<CardRef> clues=allNonSolution.subList(count*4,allNonSolution.size());
                var matrix=new OwnershipMatrix(CATALOGUE,1,sizes,own,clues);
                for(CardRef c:own) check(matrix.snapshot().confirmedOwner(c).orElseThrow().equals(CardOwner.player(1)),"Own hand");
                for(CardRef c:clues) check(matrix.snapshot().confirmedOwner(c).orElseThrow().equals(CardOwner.PUBLIC),"Public clue");
                for(CardRef c:d.solution.cards()) check(matrix.snapshot().possibleOwners(c).contains(CardOwner.SOLUTION),"Solution remains possible");
            }
            // A player who did not participate in the refutation retains possible ownership.
            CardRef skipped=d.hands.get(4).getFirst();
            Theory t=switch(skipped.kind()){case ACTOR->new Theory(skipped,d.solution.weapon(),d.solution.room());case WEAPON->new Theory(d.solution.actor(),skipped,d.solution.room());case ROOM->new Theory(d.solution.actor(),d.solution.weapon(),skipped);};
            var b=bot(d,1);
            var e=result(d,42,1,t,Set.of(1,2,3));
            check(e.refuterId()==null && !e.passedPlayers().contains(4),"Skipped opponent not consulted");
            b.observeRefutation(e);
            check(b.ownership().orElseThrow().possibleOwners(skipped).contains(CardOwner.player(4)),"Skipped opponent not eliminated as owner");
            expect(KnowledgeConflictException.class,()->b.observeRefutation(new RefutationObservation(42,1,d.solution,List.of(),null,null)));
        }
        /**
         * Performs the controller lifecycle operation.
         */
        private static void controllerLifecycle() {
            Deal d=deal(6);
            var controller=new BotController(MATCH);
            var configured=bot(d,1);
            var legacy=new ArtificialDetective(MATCH,2,BotDifficulty.ROOKIE,CATALOGUE,d.hands.get(2),d.clues,0);
            controller.register(configured);
            controller.register(legacy);
            var event=result(d,1,1,d.solution,Set.of(1,2,3,4));
            check(controller.publishEvidence(MATCH,event).equals(Set.of(1)),"Only configured bots receive ownership observations");
            check(legacy.ownership().isEmpty(),"Legacy constructor remains valid");
            check(controller.publishEvidence(MATCH,event).isEmpty(),"Duplicate event after unified routing");
            controller.remove(1);
            check(controller.publishEvidence(MATCH,event).isEmpty(),"Removed bot receives no events");
            controller.close();
            expect(IllegalStateException.class,()->controller.publishEvidence(MATCH,event));
        }
        /**
         * Runs the task implemented by this object.
         */
        private static void run() {
            rosterSizes(); rollbackAndPrivacy(); randomized(); controllerLifecycle();
            System.out.printf("[ OK ] Knowledge Engine: %,d checks passed.%n",checks);
        }
    }

    /**
     * Represents the deduction tests.
     */
    private static final class DeductionTests {
        /** Checks stored as <code>int</code>. */
        private static int checks;
        /** Global eliminations stored as <code>int</code>. */
        private static int globalEliminations;
        /** Match stored as <code>UUID</code>. */
        private static final UUID MATCH = new UUID(0, 3);
        /**
         * Represents the data record for deal.
         * @param catalogue catalogue (<code>CardCatalogue</code>)
         * @param answer answer (<code>Theory</code>)
         * @param hands hands (<code>Map&lt;Integer, List&lt;CardRef&gt;&gt;</code>)
         * @param clues clues (<code>List&lt;CardRef&gt;</code>)
         * @param sizes sizes (<code>Map&lt;Integer, Integer&gt;</code>)
         */
        private record Deal(CardCatalogue catalogue, Theory answer, Map<Integer,List<CardRef>> hands,
                            List<CardRef> clues, Map<Integer,Integer> sizes) {}
        /**
         * Checks the value or state handled by this method.
         *
         * @param condition condition (<code>boolean</code>)
         * @param reason reason (<code>String</code>)
         */
        private static void check(boolean condition, String reason) {
            if (!condition) throw new AssertionError(reason);
            checks++;
        }
        /**
         * Returns the result of the pick operation.
         * Delegates to <code>values.get</code>.
         *
         * @param <T> type parameter used by this method
         * @param values values (<code>List&lt;T&gt;</code>)
         * @param r r (<code>Random</code>)
         * @return the resulting <code>T</code> value
         */
        private static <T> T pick(List<T> values, Random r) { return values.get(r.nextInt(values.size())); }
        /**
         * Returns the result of the random theory operation.
         *
         * @param catalogue catalogue (<code>CardCatalogue</code>)
         * @param r r (<code>Random</code>)
         * @return the resulting <code>Theory</code> value
         */
        private static Theory randomTheory(CardCatalogue catalogue, Random r) {
            return new Theory(pick(catalogue.cards(CardKind.ACTOR),r),pick(catalogue.cards(CardKind.WEAPON),r),pick(catalogue.cards(CardKind.ROOM),r));
        }
        /**
         * Returns the result of the deal operation.
         *
         * @param seed seed (<code>int</code>)
         * @param actors actors (<code>int</code>)
         * @param weapons weapons (<code>int</code>)
         * @param rooms rooms (<code>int</code>)
         * @param count count (<code>int</code>)
         * @param handSize hand size (<code>int</code>)
         * @return the resulting <code>Deal</code> value
         */
        private static Deal deal(int seed, int actors, int weapons, int rooms, int count, int handSize) {
            List<CardRef> cards = new ArrayList<>();
            int[] counts = {actors,weapons,rooms};
            for (CardKind k : CardKind.values()) for (int i=0;i<counts[k.ordinal()];i++) cards.add(new CardRef(k,k.name()+i));
            CardCatalogue catalogue = new CardCatalogue(cards);
            Random r = new Random(seed);
            Theory answer = randomTheory(catalogue,r);
            cards.removeAll(answer.cards()); Collections.shuffle(cards,r);
            Map<Integer,List<CardRef>> hands = new LinkedHashMap<>();
            Map<Integer,Integer> sizes = new LinkedHashMap<>();
            for (int id=1;id<=count;id++) {
                hands.put(id,List.copyOf(cards.subList((id-1)*handSize,id*handSize)));
                sizes.put(id,handSize);
            }
            return new Deal(catalogue,answer,hands,List.copyOf(cards.subList(count*handSize,cards.size())),sizes);
        }
        /**
         * Returns the result of the observe operation.
         *
         * @param deal deal (<code>Deal</code>)
         * @param event event (<code>long</code>)
         * @param investigator investigator (<code>int</code>)
         * @param theory theory (<code>Theory</code>)
         * @param eligible eligible (<code>Set&lt;Integer&gt;</code>)
         * @return the resulting <code>RefutationObservation</code> value
         */
        private static RefutationObservation observe(Deal deal, long event, int investigator, Theory theory, Set<Integer> eligible) {
            List<Integer> passed = new ArrayList<>();
            int count = deal.hands.size();
            for (int offset=1;offset<count;offset++) {
                int id=(investigator-1+offset)%count+1;
                if (!eligible.contains(id)) continue;
                for (CardRef c:deal.hands.get(id)) if (theory.cards().contains(c))
                    return new RefutationObservation(event,investigator,theory,passed,id,c);
                passed.add(id);
            }
            return new RefutationObservation(event,investigator,theory,passed,null,null);
        }
        // Independent exhaustive oracle: enumerate ownership assignments, then check every rule at leaves.
        /**
         * Returns the result of the oracle operation.
         *
         * @param snapshot snapshot (<code>OwnershipSnapshot</code>)
         * @param sizes sizes (<code>Map&lt;Integer, Integer&gt;</code>)
         * @return the resulting <code>Set&lt;Theory&gt;</code> value
         */
        private static Set<Theory> oracle(OwnershipSnapshot snapshot, Map<Integer,Integer> sizes) {
            List<CardRef> cards = new ArrayList<>(snapshot.domains().keySet());
            Set<Theory> solutions = new HashSet<>();
            brute(0,cards,snapshot,sizes,new HashMap<>(),solutions);
            return solutions;
        }
        /**
         * Performs the brute operation.
         *
         * @param i i (<code>int</code>)
         * @param cards cards (<code>List&lt;CardRef&gt;</code>)
         * @param s s (<code>OwnershipSnapshot</code>)
         * @param sizes sizes (<code>Map&lt;Integer, Integer&gt;</code>)
         * @param owners owners (<code>Map&lt;CardRef, CardOwner&gt;</code>)
         * @param solutions solutions (<code>Set&lt;Theory&gt;</code>)
         */
        private static void brute(int i,List<CardRef> cards,OwnershipSnapshot s,Map<Integer,Integer> sizes,
                                  Map<CardRef,CardOwner> owners,Set<Theory> solutions) {
            if(i<cards.size()) {
                CardRef card=cards.get(i);
                for(CardOwner owner:s.possibleOwners(card)) {
                    owners.put(card,owner); brute(i+1,cards,s,sizes,owners,solutions);
                }
                owners.remove(card); return;
            }
            for(var e:sizes.entrySet()) if(owners.values().stream().filter(CardOwner.player(e.getKey())::equals).count()!=e.getValue()) return;
            if(owners.values().stream().filter(CardOwner.PUBLIC::equals).count()!=cards.size()-sizes.values().stream().mapToInt(Integer::intValue).sum()-3) return;
            EnumMap<CardKind,CardRef> answer=new EnumMap<>(CardKind.class);
            for(var e:owners.entrySet()) if(e.getValue().equals(CardOwner.SOLUTION)&&answer.put(e.getKey().kind(),e.getKey())!=null) return;
            if(answer.size()!=3)return;
            for(var e:s.observations()) {
                for(int id:e.passedPlayers()) for(CardRef c:e.theory().cards()) if(owners.get(c).equals(CardOwner.player(id))) return;
                if(e.refuterId()!=null && e.theory().cards().stream().noneMatch(c->owners.get(c).equals(CardOwner.player(e.refuterId()))))return;
                if(e.revealedCard()!=null&&!owners.get(e.revealedCard()).equals(CardOwner.player(e.refuterId())))return;
            }
            solutions.add(new Theory(answer.get(CardKind.ACTOR),answer.get(CardKind.WEAPON),answer.get(CardKind.ROOM)));
        }
        /**
         * Performs the exact search operation.
         */
        private static void exactSearch() {
            for(int seed=0;seed<80;seed++) {
                Deal d=deal(seed,3,3,3,3,2);
                var matrix=new OwnershipMatrix(d.catalogue,1,d.sizes,d.hands.get(1),d.clues);
                Random r=new Random(seed*17L+3);
                for(int step=0;step<8;step++) {
                    OwnershipSnapshot snapshot=matrix.snapshot();
                    var result=new DeductionEngine().analyze(snapshot,d.sizes);
                    Set<Theory> expected=oracle(snapshot,d.sizes);
                    check(result.complete(),"Small problem should finish");
                    check(new HashSet<>(result.feasible()).equals(expected),"Disagrees with exhaustive oracle, seed "+seed);
                    check(result.feasible().size()+result.impossible().size()==27,"Incomplete classification");
                    check(result.feasible().contains(d.answer),"Actual solution lost");
                    check(result.certainTheory().isPresent()==(expected.size()==1),"False certainty");
                    for(Theory t:result.impossible()) if(t.cards().stream().allMatch(c->snapshot.possibleOwners(c).contains(CardOwner.SOLUTION)))globalEliminations++;
                    int investigator=1+r.nextInt(3);
                    matrix.observe(observe(d,step,investigator,randomTheory(d.catalogue,r),Set.of(1,2,3)).forObserver(1));
                }
            }
            check(globalEliminations>0,"Expected globally inconsistent but locally possible theories");
        }
        /**
         * Performs the full catalogue operation.
         */
        private static void fullCatalogue() {
            for(int count=2;count<=4;count++) for(int seed=0;seed<40;seed++) {
                Deal d=deal(seed,6,6,9,count,4);
                var bot=new ArtificialDetective(MATCH,1,BotDifficulty.INSPECTOR,d.catalogue,d.hands.get(1),d.clues,seed,d.sizes);
                Random r=new Random(seed+10L);
                for(int step=0;step<15;step++) {
                    int investigator=1+r.nextInt(count);
                    Set<Integer> eligible=new HashSet<>(d.sizes.keySet());
                    if(step>=8&&count>2){eligible.remove(count);if(investigator==count)investigator=1;}
                    bot.observeRefutation(observe(d,step,investigator,randomTheory(d.catalogue,r),eligible).forObserver(1));
                    if(step%5!=4)continue;
                    var result=bot.deduce().orElseThrow();
                    check(result.possibleTheories().contains(d.answer),"Actual solution lost in full catalogue");
                    check(!result.inconsistent(),"Valid deal declared inconsistent");
                    check(result.feasible().size()+result.impossible().size()+result.unresolved().size()==324,"Missing theories");
                    result.certainTheory().ifPresent(t->check(t.equals(d.answer),"Incorrect certainty"));
                    check(result==bot.deduce().orElseThrow(),"Unchanged evidence should reuse result");
                    var state=new BotSnapshot(MATCH,1,step,true,"Accusation",0,false,false,true,false,null,List.of());
                    var decision=bot.decide(state).orElseThrow();
                    check(state.allows(decision.action(),d.catalogue),"Illegal Inspector action");
                    if(!result.feasible().isEmpty())check(result.feasible().contains(decision.action().theory()),"Accusation not globally feasible");
                }
            }
        }
        /**
         * Performs the budget and conflict operation.
         */
        private static void budgetAndConflict() {
            Deal d=deal(42,6,6,9,4,4);
            var matrix=new OwnershipMatrix(d.catalogue,1,d.sizes,d.hands.get(1),d.clues);
            var snapshot=matrix.snapshot();
            var exact=new DeductionEngine().analyze(snapshot,d.sizes);
            for(long budget:new long[]{0,1,5,50}) {
                var partial=new DeductionEngine(budget).analyze(snapshot,d.sizes);
                check(partial.visitedNodes()<=budget,"Budget exceeded");
                check(partial.possibleTheories().containsAll(exact.feasible()),"Budget caused unsound exclusion");
                check(exact.feasible().containsAll(partial.feasible()),"False feasible result");
                check(partial.certainTheory().isEmpty(),"Incomplete search claims certainty");
            }
            Map<CardRef,Set<CardOwner>> impossible=new LinkedHashMap<>(snapshot.domains());
            for(CardRef c:d.catalogue.cards(CardKind.ROOM)) impossible.put(c,Set.of(CardOwner.player(1)));
            check(new DeductionEngine().analyze(new OwnershipSnapshot(impossible,List.of()),d.sizes).inconsistent(),"Contradiction not detected");
            Thread.currentThread().interrupt();
            try {check(new DeductionEngine().analyze(snapshot,d.sizes).visitedNodes()==0,"Cancellation ignored");}
            finally {Thread.interrupted();}
            var legacy=new ArtificialDetective(MATCH,1,BotDifficulty.INSPECTOR,d.catalogue,d.hands.get(1),d.clues,0);
            check(legacy.deduce().isEmpty(),"Legacy constructor should not invent roster");
        }
        /**
         * Runs the task implemented by this object.
         */
        private static void run() {
            exactSearch(); fullCatalogue(); budgetAndConflict();
            System.out.printf("[ OK ] Deduction Engine: %,d checks passed.%n",checks);
            System.out.printf("[ OK ] %,d globally impossible theory instances detected beyond local domains.%n",globalEliminations);
        }
    }
    /**
     * Represents the probability tests.
     */
    private static final class ProbabilityTests {
        /** Checks stored as <code>int</code>. */
        private static int checks;
        /**
         * Performs the verify operation.
         *
         * @param condition condition (<code>boolean</code>)
         * @param reason reason (<code>String</code>)
         */
        private static void verify(boolean condition, String reason) {
            if (!condition) throw new AssertionError(reason);
            checks++;
        }
        /**
         * Performs the distribution operation.
         *
         * @param report report (<code>ProbabilityEngine.Report</code>)
         * @param catalogue catalogue (<code>CardCatalogue</code>)
         */
        private static void distribution(ProbabilityEngine.Report report, CardCatalogue catalogue) {
            verify(report.available(), "Expected nonempty posterior sample");
            verify(Math.abs(report.probabilities().values().stream().mapToDouble(Double::doubleValue).sum()-1)<1e-9, "Theory probabilities must sum to one");
            for (CardKind kind:CardKind.values()) {
                verify(Math.abs(catalogue.cards(kind).stream().mapToDouble(report::probability).sum()-1)<1e-9,"Marginal probabilities must sum to one");
            }
            verify(report.effectiveSampleSize()>0 && report.effectiveSampleSize()<=report.acceptedSamples()+1e-8,"Invalid ESS");
            verify(report.entropy()>=-1e-9,"Negative entropy");
            for (Theory t:report.probabilities().keySet()) {
                verify(Math.abs(report.estimatedRisk(t).orElseThrow()+report.probability(t)-1)<1e-9,"Risk complement");
                double gain=report.informationGain(t);
                verify(gain>=0 && gain<=Math.min(1,report.entropy())+1e-8,"Invalid information gain");
            }
        }
        // Independent exhaustive enumeration counts compatible complete assignments, not just theories.
        /**
         * Performs the count operation.
         *
         * @param i i (<code>int</code>)
         * @param cards cards (<code>List&lt;CardRef&gt;</code>)
         * @param s s (<code>OwnershipSnapshot</code>)
         * @param sizes sizes (<code>Map&lt;Integer, Integer&gt;</code>)
         * @param owners owners (<code>Map&lt;CardRef, CardOwner&gt;</code>)
         * @param counts counts (<code>Map&lt;Theory, Integer&gt;</code>)
         */
        private static void count(int i,List<CardRef> cards,OwnershipSnapshot s,Map<Integer,Integer> sizes,
                                  Map<CardRef,CardOwner> owners,Map<Theory,Integer> counts) {
            if(i<cards.size()) {
                CardRef card=cards.get(i);
                for(CardOwner owner:s.possibleOwners(card)) {
                    owners.put(card,owner); count(i+1,cards,s,sizes,owners,counts);
                }
                owners.remove(card); return;
            }
            for(var e:sizes.entrySet()) if(owners.values().stream().filter(CardOwner.player(e.getKey())::equals).count()!=e.getValue()) return;
            if(owners.values().stream().filter(CardOwner.PUBLIC::equals).count()!=cards.size()-sizes.values().stream().mapToInt(Integer::intValue).sum()-3) return;
            EnumMap<CardKind,CardRef> answer=new EnumMap<>(CardKind.class);
            for(var e:owners.entrySet()) if(e.getValue().equals(CardOwner.SOLUTION)&&answer.put(e.getKey().kind(),e.getKey())!=null) return;
            if(answer.size()!=3)return;
            for(var e:s.observations()) {
                for(int id:e.passedPlayers()) for(CardRef c:e.theory().cards()) if(owners.get(c).equals(CardOwner.player(id))) return;
                if(e.refuterId()!=null && e.theory().cards().stream().noneMatch(c->owners.get(c).equals(CardOwner.player(e.refuterId()))))return;
                if(e.revealedCard()!=null&&!owners.get(e.revealedCard()).equals(CardOwner.player(e.refuterId())))return;
            }
            counts.merge(new Theory(answer.get(CardKind.ACTOR),answer.get(CardKind.WEAPON),answer.get(CardKind.ROOM)),1,Integer::sum);
        }
        /**
         * Performs the oracle comparison operation.
         */
        private static void oracleComparison() {
            int unequal=0;
            for(int seed=0;seed<12;seed++) {
                var d=DeductionTests.deal(seed,3,3,3,3,2);
                var matrix=new OwnershipMatrix(d.catalogue(),1,d.sizes(),d.hands().get(1),d.clues());
                Random r=new Random(seed+100);
                for(int step=0;step<3;step++) {
                    int investigator=2+r.nextInt(2);
                    matrix.observe(DeductionTests.observe(d,step,investigator,DeductionTests.randomTheory(d.catalogue(),r),Set.of(1,2,3)).forObserver(1));
                }
                var snapshot=matrix.snapshot();
                Map<Theory,Integer> expected=new HashMap<>();
                count(0,new ArrayList<>(snapshot.domains().keySet()),snapshot,d.sizes(),new HashMap<>(),expected);
                int total=expected.values().stream().mapToInt(Integer::intValue).sum();
                if(new HashSet<>(expected.values()).size()>1) unequal++;
                var result=new ProbabilityEngine(20000,200000).estimate(snapshot,d.sizes(),1,seed);
                distribution(result,d.catalogue());
                verify(expected.keySet().containsAll(result.probabilities().keySet()),"Sample violates exact oracle");
                for(var entry:expected.entrySet()) verify(Math.abs(result.probability(entry.getKey())-(double)entry.getValue()/total)<.035,"Weighted posterior differs from exact counts");
            }
            verify(unequal>0,"Expected asymmetric oracle distributions");
            System.out.printf("[ OK ] 12 posterior comparisons with exhaustive deal counts (%d asymmetric).%n",unequal);
        }
        /**
         * Performs the full deals operation.
         */
        private static void fullDeals() {
            for(int n=2;n<=4;n++) for(int seed=0;seed<12;seed++) {
                var d=DeductionTests.deal(seed,6,6,9,n,4);
                var bot=new ArtificialDetective(MATCH,1,BotDifficulty.MASTERMIND,d.catalogue(),d.hands().get(1),d.clues(),seed,d.sizes());
                var before=bot.estimate().orElseThrow();
                verify(before==bot.estimate().orElseThrow(),"Probability cache not reused");
                Random r=new Random(seed+19);
                for(int j=0;j<6;j++) {
                    int investigator=1+r.nextInt(n);
                    bot.observeRefutation(DeductionTests.observe(d,j,investigator,DeductionTests.randomTheory(d.catalogue(),r),d.sizes().keySet()).forObserver(1));
                }
                var report=bot.estimate().orElseThrow();
                verify(before!=report,"Evidence must invalidate cache");
                distribution(report,d.catalogue());
                var exact=bot.deduce().orElseThrow();
                verify(Collections.disjoint(report.probabilities().keySet(),exact.impossible()),"Sampled impossible theory");
                verify(exact.possibleTheories().contains(d.answer()),"Actual answer eliminated");
                var duplicate=new ProbabilityEngine().estimate(bot.ownership().orElseThrow(),d.sizes(),1,seed^0x9E3779B97F4A7C15L);
                verify(report.probabilities().equals(duplicate.probabilities()),"Fixed seed must reproduce estimates");
                verify(report.visitedNodes()<=ProbabilityEngine.DEFAULT_NODE_BUDGET,"Sampling budget exceeded");
                var state=new BotSnapshot(MATCH,1,1,true,d.catalogue().cards(CardKind.ROOM).getFirst().name(),0,false,true,false,true,null,List.of());
                verify(state.allows(bot.decide(state).orElseThrow().action(),d.catalogue()),"Illegal Mastermind suggestion");
                var forced=new BotSnapshot(MATCH,1,2,true,"Accusation",0,false,false,true,false,null,List.of());
                var action=bot.decide(forced).orElseThrow().action();
                verify(forced.allows(action,d.catalogue()),"Illegal Mastermind accusation");
                verify(exact.possibleTheories().contains(action.theory()),"Mastermind accused an impossible theory");
            }
        }
        /**
         * Performs the boundaries operation.
         */
        private static void boundaries() {
            var d=DeductionTests.deal(42,6,6,9,4,4);
            var matrix=new OwnershipMatrix(d.catalogue(),1,d.sizes(),d.hands().get(1),d.clues());
            var snapshot=matrix.snapshot();
            var empty=new ProbabilityEngine(100,0).estimate(snapshot,d.sizes(),1,5);
            verify(!empty.available() && empty.bestTheory().isEmpty() && empty.estimatedRisk(d.answer()).isEmpty(),"Empty estimate invented probability");
            var shortReport=new ProbabilityEngine(5,3).estimate(snapshot,d.sizes(),1,5);
            verify(shortReport.visitedNodes()<=3 && shortReport.attempts()<=5,"Partial sample exceeded budget");
            Thread.currentThread().interrupt();
            try {
                var cancelled=new ProbabilityEngine().estimate(snapshot,d.sizes(),1,5);
                verify(cancelled.cancelled() && cancelled.visitedNodes()==0,"Cancellation ignored");
            } finally {Thread.interrupted();}
            var legacy=new ArtificialDetective(MATCH,1,BotDifficulty.MASTERMIND,d.catalogue(),d.hands().get(1),d.clues(),0);
            verify(legacy.estimate().isEmpty(),"Legacy bot must not invent roster");
        }
        /**
         * Runs the task implemented by this object.
         */
        private static void run() {
            oracleComparison(); fullDeals(); boundaries();
            System.out.printf("[ OK ] Probability Engine: %,d checks passed.%n",checks);
        }
    }
}
