package game.ai.integration;

import Networking.common.GameActionType;
import Networking.packets.GameActionPacket;
import game.ai.core.*;
import game.ai.model.*;
import game.ai.pathfinding.PathPlanner;
import game.ai.pathfinding.PathPlanner.Cell;
import game.ai.pathfinding.PathPlanner.RoomGeometry;
import model.board.BoardFactory;
import game.core.GameSetup;
import game.turns.ServerMovementValidator;
import game.turns.TurnRules;
import model.*;
import java.awt.Point;
import java.util.*;

/** Server-side adapter. Call under the same synchronization as authoritative match state. */
public final class DeustoBotAdapter {
    private DeustoBotAdapter() {}
    public static CardRef card(Card card) {
        return switch (card) {
            case Actor actor -> new CardRef(CardKind.ACTOR, actor.getName());
            case Weapon weapon -> new CardRef(CardKind.WEAPON, weapon.getName());
            case Room room -> new CardRef(CardKind.ROOM, room.getName());
        };
    }
    public static CardCatalogue catalogue() {
        List<CardRef> cards = new ArrayList<>();
        GameSetup.createActors().forEach(c -> cards.add(card(c)));
        GameSetup.createWeapons().forEach(c -> cards.add(card(c)));
        GameSetup.createRoomCards().forEach(c -> cards.add(card(c)));
        return new CardCatalogue(cards);
    }
    public static ArtificialDetective create(UUID matchId, Player own, Collection<Card> publicClues,
                                             BotDifficulty difficulty, long seed) {
        return new ArtificialDetective(matchId, own.getPlayerID(), difficulty, catalogue(),
                own.getCards().stream().map(DeustoBotAdapter::card).toList(),
                publicClues.stream().map(DeustoBotAdapter::card).toList(), seed);
    }
    public static ArtificialDetective create(UUID matchId, Player own, Collection<Card> publicClues,
                                             BotDifficulty difficulty, long seed, Map<Integer, Integer> handSizes) {
        return new ArtificialDetective(matchId, own.getPlayerID(), difficulty, catalogue(),
                own.getCards().stream().map(DeustoBotAdapter::card).toList(),
                publicClues.stream().map(DeustoBotAdapter::card).toList(), seed, handSizes);
    }
    private static Cell cell(Point point) { return new Cell(point.x, point.y); }
    private static final class Geometry {
        private static final PathPlanner PLANNER = build();
        private static PathPlanner build() {
            List<RoomGeometry> rooms = new ArrayList<>();
            for (var room : BoardFactory.createRawRooms()) {
                Set<Cell> walls = new HashSet<>(), entrances = new HashSet<>(), positions = new HashSet<>();
                int[] area = room.area();
                for (int x = area[0]; x < area[0] + area[2]; x++)
                    for (int y = area[1]; y < area[1] + area[3]; y++)
                        if (!room.ignoredPoints().contains(new Point(x, y))) walls.add(new Cell(x, y));
                for (Point[] entrance : room.entrance()) for (Point point : entrance) entrances.add(cell(point));
                for (Point point : room.playerPositions()) positions.add(cell(point));
                rooms.add(new RoomGeometry(room.name(), walls, entrances, positions, GameSetup.isAccusationRoom(room.name())));
            }
            return new PathPlanner(23, 22, rooms);
        }
    }
    public static BotSnapshot snapshot(UUID matchId, long revision, Player own, Player current,
                                       List<Player> players, TurnRules rules, ServerMovementValidator validator,
                                       int remainingMoves) {
        Objects.requireNonNull(own);
        boolean active = current == own && !own.isEliminated();
        if (!active) return new BotSnapshot(matchId, own.getPlayerID(), revision, false, null, 0,
                false, false, false, false, null, List.of());
        String room = validator.getRoomName(own);
        if (!Objects.equals(room, rules.getCurrentRoom())) throw new IllegalStateException("Turn rules and position disagree");
        List<MoveOption> moves = new ArrayList<>();
        if (rules.canMove() && remainingMoves > 0) {
            for (int y = 0; y < 22; y++) for (int x = 0; x < 23; x++) {
                int distance = validator.shortestDistance(own, players, x, y, remainingMoves);
                if (distance <= 0) continue;
                var target = validator.getRoomAt(new Point(x, y));
                String destination = target == null ? null : target.name();
                moves.add(new MoveOption(x, y, distance, destination, GameSetup.isAccusationRoom(destination)));
            }
        }
        Point passagePoint = rules.canUseSecretPassage() ? validator.getSecretPassageDestination(own, players) : null;
        String passage = passagePoint == null ? null : rules.getSecretPassageDestination();
        var routes = Geometry.PLANNER.routes(new Cell(own.getPiece().getX(), own.getPiece().getY()), moves,
                passagePoint == null ? null : cell(passagePoint));
        return new BotSnapshot(matchId, own.getPlayerID(), revision, true, room, remainingMoves,
                rules.canRollDice(), rules.canMakeSuggestion(), rules.requiresAccusation(), rules.canEndTurn(), passage, moves, routes);
    }
    /** Conversion only: the existing server still authenticates and validates all requests. */
    public static GameActionPacket toPacket(BotDecision decision) {
        int id = decision.playerId();
        BotAction action = decision.action();
        return switch (action.type()) {
            case ROLL_DICE -> new GameActionPacket(GameActionType.ROLL_DICE, id, 0, 0);
            case MOVE -> new GameActionPacket(GameActionType.MOVE_PLAYER, id, action.move().x(), action.move().y());
            case USE_SECRET_PASSAGE -> new GameActionPacket(GameActionType.USE_SECRET_PASSAGE, id, 0, 0);
            case END_TURN -> new GameActionPacket(GameActionType.END_TURN, id, 0, 0);
            case SUGGEST, ACCUSE -> new GameActionPacket(action.type() == BotAction.Type.SUGGEST
                    ? GameActionType.MAKE_SUGGESTION : GameActionType.MAKE_ACCUSATION, id,
                    action.theory().actor().name(), action.theory().weapon().name(), action.theory().room().name());
        };
    }
}
