package mockClasses;

import game.ai.core.*;
import game.ai.integration.DeustoBotAdapter;
import game.ai.model.*;
import game.core.GameSetup;
import game.turns.ServerMovementValidator;
import game.turns.TurnRules;
import model.*;
import Networking.common.GameActionType;
import java.util.*;

/** Runs against the real game classes inside IntelliJ, without starting a server. */
public final class DeustoBotIntegrationMock {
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
    }
    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}
