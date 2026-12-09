package mockClasses;

import game.ai.core.*;
import game.ai.integration.DeustoBotAdapter;
import game.ai.model.*;
import game.core.GameSetup;
import game.offline.LocalMatchEngine;
import game.offline.LocalMatchEngine.*;
import game.turns.ServerMovementValidator;
import game.turns.TurnRules;
import model.*;
import Networking.common.GameActionType;
import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import game.offline.OfflineLaboratory;

/** Runs against the real game classes inside IntelliJ, without starting a server. */
public final class DeustoBotIntegrationMock {
    /**
     * Entry point for <code>DeustoBotIntegrationMock</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        var catalogue = DeustoBotAdapter.catalogue();
        check(catalogue.cards(CardKind.ACTOR).size() == GameSetup.createActors().size(), "Actors");
        check(catalogue.cards(CardKind.WEAPON).size() == GameSetup.createWeapons().size(), "Weapons");
        check(catalogue.cards(CardKind.ROOM).size() == GameSetup.createRoomCards().size(), "Rooms");
        check(catalogue.cards(CardKind.ROOM).stream().noneMatch(c -> GameSetup.isAccusationRoom(c.name())), "Accusation room is not evidence");
        var actors = GameSetup.createActors();
        Player own = new Player(actors.get(0), new ArrayList<>(), 10);
        Player other = new Player(actors.get(1), new ArrayList<>(), 11);
        own.setPlayerID(10);
        other.setPlayerID(11);
        own.getPiece().setPosition(0, 5);
        other.getPiece().setPosition(22, 5);
        own.addCard(actors.get(0));
        other.addCard(actors.get(1));
        Card clue = GameSetup.createWeapons().getFirst();
        List<Player> players = List.of(own, other);
        UUID match = UUID.randomUUID();
        var bot = DeustoBotAdapter.create(match, own, List.of(clue), BotDifficulty.DETECTIVE, 42);
        check(bot.knowledge().excluded().contains(DeustoBotAdapter.card(actors.getFirst())), "Own card known");
        check(!bot.knowledge().excluded().contains(DeustoBotAdapter.card(actors.get(1))), "Opponent card remains private");
        check(bot.knowledge().excluded().contains(DeustoBotAdapter.card(clue)), "Public clue known");
        var controller = new BotController(match);
        controller.register(bot);
        var validator = new ServerMovementValidator();
        var rules = new TurnRules();
        rules.beginTurn(validator.getRoomName(own));
        var initial = DeustoBotAdapter.snapshot(match, 1, own, own, players, rules, validator, 0);
        var roll = controller.decide(initial).orElseThrow();
        check(roll.action().type() == BotAction.Type.ROLL_DICE, "Roll");
        check(DeustoBotAdapter.toPacket(roll).getActionType() == GameActionType.ROLL_DICE, "Roll packet");
        check(rules.registerDiceRoll(), "Authoritative roll");
        var state = DeustoBotAdapter.snapshot(match, 2, own, own, players, rules, validator, 7);
        check(!state.moves().isEmpty(), "Reachable board positions");
        check(state.routes().available(), "Real geometry available");
        check(state.routes().moves().keySet().equals(new HashSet<>(state.moves())), "Only validated moves have route fields");
        for (var rawRoom : model.board.BoardFactory.createRawRooms()) {
            var point = rawRoom.playerPositions().getFirst();
            int expected = validator.shortestDistance(own, List.of(own), point.x, point.y, 23 * 22);
            Integer estimated = state.routes().current().get(rawRoom.name().toLowerCase(Locale.ROOT));
            check(expected > 0 ? Objects.equals(estimated, expected) : estimated == null, "Static route distance: " + rawRoom.name());
        }
        for (MoveOption m : state.moves()) {
            check(validator.shortestDistance(own, players, m.x(), m.y(), 7) == m.distance(), "Real move validation");
        }
        var decision = controller.decide(state).orElseThrow();
        check(decision.matches(state, catalogue), "Current decision");
        check(!roll.matches(state, catalogue), "Stale roll rejected");
        if (decision.action().type() == BotAction.Type.MOVE) {
            var packet = DeustoBotAdapter.toPacket(decision);
            var move = decision.action().move();
            check(packet.getActionType() == GameActionType.MOVE_PLAYER && packet.getPlayerID() == own.getPlayerID(), "Move packet identity");
            check(packet.getX() == move.x() && packet.getY() == move.y(), "Move packet coordinates");
            check(rules.registerMovement(move.roomName(), initial.currentRoom() != null), "Register movement");
            own.getPiece().setPosition(move.x(), move.y());
            bot.observeRoomEntry(move.roomName());
            var after = DeustoBotAdapter.snapshot(match, 3, own, own, players, rules, validator, 0);
            check(after.moves().isEmpty() && !after.canRoll(), "One movement per turn");
            if (after.canSuggest()) {
                var suggest = controller.decide(after).orElseThrow();
                check(suggest.action().type() == BotAction.Type.SUGGEST, "Room suggestion");
                check(rules.registerSuggestion(suggest.action().theory().room().name()), "Authoritative suggestion");
                bot.observeAcceptedSuggestion(suggest.action().theory());
                var end = DeustoBotAdapter.snapshot(match, 4, own, own, players, rules, validator, 0);
                check(!end.canSuggest(), "One suggestion per turn");
                check(controller.decide(end).orElseThrow().action().type() == BotAction.Type.END_TURN, "End turn");
            }
        }
        var inactive = DeustoBotAdapter.snapshot(match, 5, own, other, players, rules, validator, 0);
        check(controller.decide(inactive).isEmpty(), "Other player's turn");
        controller.close();
        System.out.println("[ OK ] Actual catalogue, private knowledge, movement validator and packet adapter.");
        offlineTests();
        finalOfflineTests();
    }
    /** Offline checks stored as <code>int</code>. */
    private static int offlineChecks;
    /**
     * Performs the offline check operation.
     *
     * @param condition condition (<code>boolean</code>)
     * @param reason reason (<code>String</code>)
     */
    private static void offlineCheck(boolean condition, String reason) {
        check(condition, reason); offlineChecks++;
    }
    /**
     * Returns the result of the roster operation.
     *
     * @param count count (<code>int</code>)
     * @return the resulting <code>List&lt;Participant&gt;</code> value
     */
    private static List<Participant> roster(int count) {
        List<Participant> result = new ArrayList<>();
        var actors = GameSetup.createActors();
        for (int i = 0; i < count; i++) result.add(new Participant("Player " + i, actors.get(i).getName(),
                i == 0 ? null : i == 1 ? BotDifficulty.ROOKIE : i == 2 ? BotDifficulty.DETECTIVE : BotDifficulty.INSPECTOR));
        return result;
    }
    /**
     * Performs the offline tests operation.
     */
    private static void offlineTests() {
        for (int count = 2; count <= 4; count++) {
            try (var match = new LocalMatchEngine(roster(count), 100 + count);
                 var same = new LocalMatchEngine(roster(count), 100 + count)) {
                var v = match.view();
                offlineCheck(v.humanTurn() && v.humanActions().isPresent(), "Human starts");
                offlineCheck(v.ownCards().size() == 4 && v.publicClues().size() == 18 - 4 * count, "Deal size");
                offlineCheck(v.ownCards().equals(same.view().ownCards()) && v.publicClues().equals(same.view().publicClues()), "Seeded deal");
                offlineCheck(Collections.disjoint(v.ownCards(), v.publicClues()) && v.finalSolution().isEmpty(), "Hidden solution");
                offlineCheck(v.players().stream().allMatch(p -> p.handSize() == 4), "Public hand counts");
                offlineCheck(!match.submitHuman(v.revision(), BotAction.end()).accepted(), "Cannot end before rolling");
                offlineCheck(!match.stepBot(v.revision()).accepted(), "Cannot act for human");
                var rolled = match.submitHuman(v.revision(), BotAction.roll());
                var rolledSame = same.submitHuman(same.view().revision(), BotAction.roll());
                offlineCheck(rolled.accepted() && rolled.view().lastEvent().firstDie().equals(rolledSame.view().lastEvent().firstDie())
                        && rolled.view().lastEvent().secondDie().equals(rolledSame.view().lastEvent().secondDie()), "Seeded dice");
                v = rolled.view();
                offlineCheck(!match.submitHuman(v.revision() - 1, BotAction.end()).accepted(), "Stale revision");
                offlineCheck(!match.submitHuman(v.revision(), BotAction.roll()).accepted(), "No second roll");
                offlineCheck(v.humanActions().orElseThrow().remainingMoves() == v.lastEvent().firstDie() + v.lastEvent().secondDie(), "Dice budget");
                offlineCheck(!match.submitHuman(v.revision(), BotAction.move(new MoveOption(99,99,1,null,false))).accepted(), "Illegal move");
                var move = v.humanActions().orElseThrow().moves().stream().filter(m -> !m.accusationRoom()).findFirst().orElseThrow();
                v = match.submitHuman(v.revision(), BotAction.move(move)).view();
                offlineCheck(v.players().getFirst().x() == move.x() && v.players().getFirst().y() == move.y(), "Movement applied");
                offlineCheck(v.humanActions().orElseThrow().moves().isEmpty(), "Only one movement");
                long oldTurn = v.turn();
                v = match.submitHuman(v.revision(), BotAction.end()).view();
                offlineCheck(!v.humanTurn() && v.humanActions().isEmpty(), "Other turn privacy");
                offlineCheck(!match.expireTurn(oldTurn).accepted(), "Stale timer");
                offlineCheck(!match.submitHuman(v.revision(), BotAction.roll()).accepted(), "No human actions during AI turn");
                int actions = 0;
                while (v.status() == Status.PLAYING && !v.humanTurn() && actions++ < 25) {
                    var step = match.stepBot(v.revision());
                    offlineCheck(step.accepted(), "Legal bot action: " + step.message());
                    if (step.view().refutationChoice().isPresent()) {
                        var pending = step.view().refutationChoice().orElseThrow();
                        offlineCheck(step.view().revision() == v.revision(), "Pending refutation does not commit an event");
                        offlineCheck(step.view().history().equals(v.history()), "Pending refutation publishes no history");
                        offlineCheck(!pending.eligibleCards().isEmpty() && v.ownCards().containsAll(pending.eligibleCards()), "Only own cards offered");
                        offlineCheck(!match.stepBot(v.revision()).accepted(), "Bot waits for human refutation");
                        step = match.selectRefutationCard(pending.revision(), pending.eligibleCards().getFirst());
                        offlineCheck(step.accepted() && step.view().refutationChoice().isEmpty(), "Private refutation resolved");
                    }
                    offlineCheck(step.view().revision() == v.revision()+1, "Monotonic revision");
                    v = step.view();
                    offlineCheck(v.lastEvent().privateReveal() == null, "Bot private reveal hidden");
                    offlineCheck(v.ownCards().equals(same.view().ownCards()), "Hands remain fixed");
                }
                offlineCheck(v.humanTurn() || v.status() != Status.PLAYING, "Bots yield the turn");
                match.close();
                offlineCheck(match.view().status() == Status.CLOSED && match.view().finalSolution().isEmpty(), "Closed session");
            }
        }
        // Play a scripted human toward the accusation room; use public clues for a definitely wrong accusation.
        try (var match = new LocalMatchEngine(roster(2), 321)) {
            var cat = DeustoBotAdapter.catalogue();
            int moves = 0;
            while (match.view().status() == Status.PLAYING && !match.view().players().getFirst().eliminated() && moves++ < 100) {
                var v = match.view();
                if (!v.humanTurn()) { offlineCheck(match.expireTurn(v.turn()).accepted(), "External timeout"); continue; }
                var a = v.humanActions().orElseThrow();
                if (a.mustAccuse()) {
                    offlineCheck(!match.submitHuman(v.revision(), BotAction.end()).accepted(), "Mandatory accusation");
                    CardRef known = v.ownCards().getFirst();
                    var theory = new Theory(known.kind() == CardKind.ACTOR ? known : cat.cards(CardKind.ACTOR).getFirst(),
                            known.kind() == CardKind.WEAPON ? known : cat.cards(CardKind.WEAPON).getFirst(),
                            known.kind() == CardKind.ROOM ? known : cat.cards(CardKind.ROOM).getFirst());
                    var result = match.submitHuman(v.revision(), BotAction.accuse(theory));
                    offlineCheck(result.accepted() && Boolean.FALSE.equals(result.view().lastEvent().correctAccusation()), "Wrong accusation");
                    offlineCheck(result.view().players().getFirst().eliminated() && result.view().status() == Status.PLAYING, "Last survivor does not win automatically");
                    offlineCheck(result.view().ownCards().equals(v.ownCards()), "Eliminated hand stays assigned");
                    break;
                }
                BotAction action;
                if (a.canRoll()) action = BotAction.roll();
                else if (!a.moves().isEmpty()) {
                    String target = a.routes().accusationRoom().toLowerCase(Locale.ROOT);
                    var move = a.moves().stream().min(Comparator.comparingInt(m -> m.accusationRoom() ? 0 :
                            a.routes().moves().getOrDefault(m, Map.of()).getOrDefault(target, Integer.MAX_VALUE))).orElseThrow();
                    action = BotAction.move(move);
                } else action = BotAction.end();
                offlineCheck(match.submitHuman(v.revision(), action).accepted(), "Navigate to accusation");
            }
            offlineCheck(match.view().players().getFirst().eliminated(), "Reached accusation room and eliminated");
            // With no eligible rivals, the last surviving bot must eventually attempt an accusation.
            int steps = 0;
            while (match.view().status() == Status.PLAYING && steps++ < 100) {
                var v = match.view();
                var result = match.stepBot(v.revision());
                offlineCheck(result.accepted(), "Last surviving bot can act");
                offlineCheck(result.view().lastEvent().privateReveal() == null, "No leaked cards");
            }
            var terminal = match.view();
            offlineCheck(terminal.status() == Status.WON || terminal.status() == Status.NO_WINNER, "Last survivor must accuse");
            offlineCheck(terminal.finalSolution().isPresent() && terminal.humanActions().isEmpty(), "Terminal solution only");
            offlineCheck(terminal.status() == Status.WON ? terminal.winnerId().orElseThrow() == 1 : terminal.winnerId().isEmpty(), "Winner only on correct accusation");
            offlineCheck(!match.stepBot(terminal.revision()).accepted(), "Terminal state rejects actions");
        }
        localSuggestionAndPassage();
        localCorrectAccusationAndTimeout();
        System.out.printf("[ OK ] Local Match Engine: %d checks passed.%n", offlineChecks);
    }
    /**
     * Returns the result of the navigate human operation.
     *
     * @param match match (<code>LocalMatchEngine</code>)
     * @param targetRoom target room (<code>String</code>)
     * @return the resulting <code>LocalMatchEngine.View</code> value
     */
    private static LocalMatchEngine.View navigateHuman(LocalMatchEngine match, String targetRoom) {
        String target = targetRoom.toLowerCase(Locale.ROOT);
        for (int steps = 0; steps < 100; steps++) {
            var v = match.view();
            if (v.status() != Status.PLAYING) throw new AssertionError("Match ended before target");
            if (!v.humanTurn()) {
                offlineCheck(match.expireTurn(v.turn()).accepted(), "Skip test opponent turn");
                continue;
            }
            var a = v.humanActions().orElseThrow();
            if (targetRoom.equalsIgnoreCase(a.currentRoom()) && (a.canSuggest() || a.mustAccuse())) return v;
            BotAction action;
            if (a.canRoll()) action = BotAction.roll();
            else if (!a.moves().isEmpty()) {
                var move = a.moves().stream().filter(m -> !m.accusationRoom() || targetRoom.equalsIgnoreCase(m.roomName()))
                        .min(Comparator.comparingInt(m -> targetRoom.equalsIgnoreCase(m.roomName()) ? 0 :
                                a.routes().moves().getOrDefault(m, Map.of()).getOrDefault(target, Integer.MAX_VALUE))).orElse(null);
                action = move == null ? BotAction.end() : BotAction.move(move);
            } else action = BotAction.end();
            offlineCheck(match.submitHuman(v.revision(), action).accepted(), "Navigate human to " + targetRoom);
        }
        throw new AssertionError("Unable to reach " + targetRoom);
    }
    /**
     * Returns the result of the seeded solution operation.
     *
     * @param seed seed (<code>long</code>)
     * @return the resulting <code>Theory</code> value
     */
    private static Theory seededSolution(long seed) {
        var r = new game.dice.GameRandomizer(seed);
        var room = r.selectRandom(GameSetup.createRoomCards());
        var actor = r.selectRandom(GameSetup.createActors());
        var weapon = r.selectRandom(GameSetup.createWeapons());
        return new Theory(DeustoBotAdapter.card(actor), DeustoBotAdapter.card(weapon), DeustoBotAdapter.card(room));
    }
    /**
     * Performs the local suggestion and passage operation.
     */
    private static void localSuggestionAndPassage() {
        try (var match = new LocalMatchEngine(roster(2), 777)) {
            var v = navigateHuman(match, "CRAI");
            var cat = DeustoBotAdapter.catalogue();
            var theory = new Theory(cat.cards(CardKind.ACTOR).getFirst(), cat.cards(CardKind.WEAPON).getFirst(), cat.room("CRAI").orElseThrow());
            // Exactly reproduce the test deal to check the selected refutation, not as part of the engine API.
            var secret = seededSolution(777);
            List<CardRef> undealt = new ArrayList<>(cat.all());
            undealt.removeAll(secret.cards());
            Collections.shuffle(undealt, new Random(777L ^ 0x9E3779B97F4A7C15L));
            List<CardRef> opponent = new ArrayList<>();
            for (int i = 1; i < 8; i += 2) opponent.add(undealt.get(i));
            var expected = opponent.stream().filter(theory.cards()::contains).findFirst().orElse(null);
            var result = match.submitHuman(v.revision(), BotAction.suggest(theory));
            offlineCheck(result.accepted() && result.view().lastEvent().type() == EventType.SUGGESTED, "Human suggestion");
            v = result.view();
            offlineCheck(Objects.equals(expected, v.lastEvent().privateReveal()), "First matching card revealed only to human investigator");
            offlineCheck(expected == null ? v.lastEvent().passedPlayers().equals(List.of(1)) && v.lastEvent().refuterId() == null
                    : v.lastEvent().passedPlayers().isEmpty() && Objects.equals(v.lastEvent().refuterId(), 1), "Ordered refutation");
            offlineCheck(!match.submitHuman(v.revision(), BotAction.suggest(theory)).accepted(), "One suggestion per turn");
            v = match.submitHuman(v.revision(), BotAction.end()).view();
            v = match.expireTurn(v.turn()).view();
            offlineCheck(v.humanTurn() && !v.humanActions().orElseThrow().canSuggest(), "Cannot suggest at start in a room");
            offlineCheck(v.humanActions().orElseThrow().passageDestination() != null, "CRAI has passage");
            var passage = match.submitHuman(v.revision(), BotAction.passage());
            offlineCheck(passage.accepted() && passage.view().lastEvent().type() == EventType.PASSAGE, "Use passage");
            var a = passage.view().humanActions().orElseThrow();
            offlineCheck(a.currentRoom().equalsIgnoreCase(GameSetup.getSecretPassageDestination("CRAI")) && a.canSuggest() && a.canEnd() && !a.canRoll() && a.moves().isEmpty(), "Passage turn rules");
        }
    }
    /**
     * Performs the local correct accusation and timeout operation.
     */
    private static void localCorrectAccusationAndTimeout() {
        String room = Arrays.stream(model.board.BoardFactory.createRawRooms()).map(r -> r.name())
                .filter(GameSetup::isAccusationRoom).findFirst().orElseThrow();
        try (var match = new LocalMatchEngine(roster(2), 312)) {
            var v = navigateHuman(match, room);
            var theory = seededSolution(312);
            var result = match.submitHuman(v.revision(), BotAction.accuse(theory));
            offlineCheck(result.accepted() && result.view().status() == Status.WON, "Correct accusation wins");
            offlineCheck(result.view().winnerId().orElseThrow() == v.humanId() && result.view().finalSolution().orElseThrow().equals(theory), "Terminal winner and solution");
            offlineCheck(!match.expireTurn(v.turn()).accepted(), "Timeout rejected after win");
        }
        try (var match = new LocalMatchEngine(roster(2), 312)) {
            var v = navigateHuman(match, room);
            var result = match.expireTurn(v.turn());
            offlineCheck(result.accepted() && result.view().players().getFirst().eliminated(), "Timeout in accusation room eliminates");
            offlineCheck(result.view().status() == Status.PLAYING && result.view().winnerId().isEmpty() && result.view().finalSolution().isEmpty(), "No automatic win after timeout");
        }
    }
    /**
     * Performs the final offline tests operation.
     */
    private static void finalOfflineTests() {
        int before = offlineChecks;
        Path directory = null;
        try {
            directory = Files.createTempDirectory("deusto-offline-test-");
            Path save = directory.resolve("match.dmoff");
            var cat = DeustoBotAdapter.catalogue();
            for (int seed = 41; seed <= 48; seed++) {
                List<Participant> roster = new ArrayList<>(roster(4));
                Participant last = roster.getLast(); roster.set(3, new Participant(last.name(),last.actor(),BotDifficulty.MASTERMIND));
                try (var match = new LocalMatchEngine(roster, seed)) {
                    var v = match.view();
                    var rolled = match.submitHuman(v.revision(), BotAction.roll());
                    offlineCheck(rolled.accepted(), "Save test roll");
                    var move = rolled.view().humanActions().orElseThrow().moves().stream().filter(m -> !m.accusationRoom()).findFirst().orElseThrow();
                    v = match.submitHuman(rolled.view().revision(), BotAction.move(move)).view();
                    if (v.humanActions().orElseThrow().canSuggest()) {
                        Theory theory = new Theory(cat.cards(CardKind.ACTOR).getFirst(), cat.cards(CardKind.WEAPON).getFirst(), cat.room(v.humanActions().orElseThrow().currentRoom()).orElseThrow());
                        v = match.submitHuman(v.revision(), BotAction.suggest(theory)).view();
                    }
                    v = match.submitHuman(v.revision(), BotAction.end()).view();
                    for(int step=0; step<7 && v.status()==Status.PLAYING && !v.humanTurn(); step++) {
                        Result result = match.stepBot(v.revision()); offlineCheck(result.accepted(), "Pre-save bot action"); v=result.view();
                        if (v.refutationChoice().isPresent()) {
                            var choice = v.refutationChoice().orElseThrow();
                            result = match.selectRefutationCard(choice.revision(), choice.eligibleCards().getFirst());
                            offlineCheck(result.accepted(), "Resolve refutation before saving"); v = result.view();
                        }
                    }
                    offlineCheck(v.status()==Status.PLAYING, "Ongoing game to save");
                    var presentation = new SavedPresentation(27,"Notas: CRAI; hipótesis nº " + seed);
                    match.save(save,presentation);
                    try (var restored = LocalMatchEngine.load(save)) {
                        var restoredView=restored.view();
                        offlineCheck(!v.matchId().equals(restoredView.matchId()), "New session identity on load");
                        assertSameOffline(v,restoredView);
                        offlineCheck(restored.restoredPresentation().equals(presentation), "Timer and notes preserved");
                        for(int j=0; j<18 && v.status()==Status.PLAYING; j++) {
                            Result a,b;
                            if (v.refutationChoice().isPresent()) {
                                var choice = v.refutationChoice().orElseThrow();
                                var restoredChoice = restored.view().refutationChoice().orElseThrow();
                                offlineCheck(choice.equals(restoredChoice), "Same private refutation choice");
                                a = match.selectRefutationCard(choice.revision(), choice.eligibleCards().getFirst());
                                b = restored.selectRefutationCard(restoredChoice.revision(), restoredChoice.eligibleCards().getFirst());
                            } else if(v.humanTurn()) {
                                a=match.expireTurn(v.turn()); b=restored.expireTurn(restored.view().turn());
                            } else { a=match.stepBot(v.revision()); b=restored.stepBot(restored.view().revision()); }
                            offlineCheck(a.accepted() && b.accepted(), "Replay continuation accepted");
                            v=a.view(); assertSameOffline(v,b.view());
                        }
                    }
                }
            }
            byte[] valid = Files.readAllBytes(save);
            for (int length : new int[]{0,5,valid.length-1}) {
                Path bad=directory.resolve("bad.dmoff"); Files.write(bad,Arrays.copyOf(valid,length));
                boolean rejected=false; try(var ignored=LocalMatchEngine.load(bad)) {} catch(IOException expected){rejected=true;}
                offlineCheck(rejected,"Truncated save rejected");
            }
            Path bad=directory.resolve("trailing.dmoff"); Files.write(bad,Arrays.copyOf(valid,valid.length+1));
            boolean rejected=false; try(var ignored=LocalMatchEngine.load(bad)) {} catch(IOException expected){rejected=true;}
            offlineCheck(rejected,"Trailing save data rejected");
            var report = OfflineLaboratory.run(4,20261204L,400,null);
            offlineCheck(report.completed()==4 && report.rows().size()==4, "Lab completes four games");
            offlineCheck(report.rows().stream().allMatch(row -> row.games()==4), "All difficulties represented");
            offlineCheck(report.rows().stream().mapToInt(OfflineLaboratory.Row::wins).sum()+report.noWinner()+report.truncated()==4, "Lab outcome accounting");
            offlineCheck(report.actions()<=1600 && report.refutations()<=report.suggestions(), "Lab budget and counts");
            offlineCheck(report.csv().lines().count()==5, "CSV export");
            var truncated = OfflineLaboratory.run(1,20261204L,1,null);
            offlineCheck(truncated.truncated()==1 && truncated.noWinner()==0 && truncated.actions()==1, "Truncation distinct from no winner");
        } catch(IOException ex) { throw new AssertionError("Offline persistence",ex); }
        finally { if(directory!=null) try(var files=Files.walk(directory)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}catch(IOException ignored){} }
        System.out.printf("[ OK ] Final offline persistence and laboratory: %d checks passed.%n",offlineChecks-before);
    }
    /**
     * Performs the assert same offline operation.
     *
     * @param a a (<code>View</code>)
     * @param b b (<code>View</code>)
     */
    private static void assertSameOffline(View a, View b) {
        offlineCheck(a.revision()==b.revision() && a.turn()==b.turn() && a.status()==b.status(), "Same revision, turn and status");
        offlineCheck(Objects.equals(a.currentPlayerId(),b.currentPlayerId()) && a.winnerId().equals(b.winnerId()), "Same active player and winner");
        offlineCheck(a.players().equals(b.players()), "Same public roster and positions");
        offlineCheck(a.ownCards().equals(b.ownCards()) && a.publicClues().equals(b.publicClues()), "Same cards and clues");
        offlineCheck(a.refutationChoice().equals(b.refutationChoice()), "Same pending refutation");
        offlineCheck(a.lastEvent().equals(b.lastEvent()) && a.history().equals(b.history()), "Same private/public event history");
        offlineCheck(a.finalSolution().equals(b.finalSolution()), "Same terminal solution visibility");
        offlineCheck(a.humanActions().map(BotSnapshot::moves).equals(b.humanActions().map(BotSnapshot::moves)), "Same legal destinations");
        offlineCheck(a.history().stream().noneMatch(entry -> entry.event().playerId()!=a.humanId() && entry.event().privateReveal()!=null), "No bot private cards in history");
    }
    /**
     * Checks the value or state handled by this method.
     *
     * @param condition condition (<code>boolean</code>)
     * @param reason reason (<code>String</code>)
     */
    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}
