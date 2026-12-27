package game.turns;

import game.core.GameSetup;
import model.Actor;
import model.Piece;
import model.Player;
import model.board.BoardFactory;
import model.board.RawPiece;
import model.board.Tile;
import ui.match.BoardLayout;

import java.awt.Point;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Guards client/server movement parity: the reachable cells highlighted by the
 * client ({@link DicePathfinder}) must be exactly the moves the authoritative
 * server ({@link ServerMovementValidator}) accepts, with the same distances.
 * Covers every legal start cell, with and without other pieces blocking.
 */
public final class MovementEquivalenceTest {
    private static final int[] LIMITS = {1, 3, 12};

    public static void main(String[] args) {
        List<Actor> actors = GameSetup.createActors();
        ServerMovementValidator server = new ServerMovementValidator();
        // Building a BoardLayout loads Swing assets (about 1 s), so one board is reused
        // and pieces are placed directly on its tiles, which is what both searches read.
        BoardLayout board = new BoardLayout(BoardLayout.GRID_ROWS, BoardLayout.GRID_COLUMNS,
                BoardFactory.createRawRooms(), new RawPiece[0]);
        List<Point> starts = new ArrayList<>();
        List<Point> corridors = new ArrayList<>();
        for (int x = 0; x < BoardLayout.GRID_COLUMNS; x++) {
            for (int y = 0; y < BoardLayout.GRID_ROWS; y++) {
                Tile tile = board.getTileAt(x, y);
                boolean corridor = !tile.isDisabled() && !tile.isRoomPosition();
                if (corridor) corridors.add(new Point(x, y));
                if (corridor || tile.isRoomPosition()) starts.add(new Point(x, y));
            }
        }
        Random random = new Random(42);
        int checks = 0;
        for (Point start : starts) {
            for (boolean crowded : new boolean[]{false, true}) {
                List<Player> players = new ArrayList<>();
                Player mover = new Player(actors.get(0), new ArrayList<>(), 0);
                players.add(mover);
                place(board, mover.getPiece(), start);
                List<Point> taken = new ArrayList<>(List.of(start));
                if (crowded) {
                    for (int i = 1; i <= 3; i++) {
                        Point cell;
                        do cell = corridors.get(random.nextInt(corridors.size()));
                        while (taken.contains(cell));
                        taken.add(cell);
                        Player other = new Player(actors.get(i), new ArrayList<>(), i);
                        players.add(other);
                        place(board, other.getPiece(), cell);
                    }
                }
                for (int limit : LIMITS) {
                    Map<Point, Integer> client = DicePathfinder.distances(board, mover.getPiece(), limit);
                    Map<Point, Integer> authoritative = new HashMap<>();
                    for (int x = 0; x < BoardLayout.GRID_COLUMNS; x++) {
                        for (int y = 0; y < BoardLayout.GRID_ROWS; y++) {
                            int distance = server.shortestDistance(mover, players, x, y, limit);
                            if (distance > 0) authoritative.put(new Point(x, y), distance);
                        }
                    }
                    if (!client.equals(authoritative)) {
                        throw new AssertionError("Mismatch from " + start + " crowded=" + crowded
                                + " limit=" + limit + "\n client only: " + difference(client, authoritative)
                                + "\n server only: " + difference(authoritative, client));
                    }
                    checks++;
                }
                for (Point cell : taken) board.getTileAt(cell.x, cell.y).setPieceOnThisTile(null);
            }
        }
        System.out.println("PASS client/server movement parity: " + starts.size()
                + " start cells, " + checks + " scenarios");
    }

    private static void place(BoardLayout board, Piece piece, Point cell) {
        piece.setPosition(cell.x, cell.y);
        board.getTileAt(cell.x, cell.y).setPieceOnThisTile(piece);
    }

    private static Map<Point, Integer> difference(Map<Point, Integer> a, Map<Point, Integer> b) {
        Map<Point, Integer> result = new HashMap<>();
        a.forEach((point, distance) -> { if (!distance.equals(b.get(point))) result.put(point, distance); });
        return result;
    }
}
