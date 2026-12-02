
package game.turns;

import model.Piece;
import model.Player;
import model.board.BoardFactory;
import model.board.RawRoom;

import java.awt.Point;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ServerMovementValidator {

    private static final int COLUMNS = 23;
    private static final int ROWS = 22;

    private static final int[][] DIRECTIONS = {
            {0, -1}, {1, 0}, {0, 1}, {-1, 0}
    };

    private final Set<Point> blocked = new HashSet<>();
    private final Map<Point, RawRoom> roomPositions = new HashMap<>();

    public ServerMovementValidator() {
        for (RawRoom room : BoardFactory.createRawRooms()) {
            int[] area = room.area();

            for (int x = area[0]; x < area[0] + area[2]; x++) {
                for (int y = area[1]; y < area[1] + area[3]; y++) {
                    Point point = new Point(x, y);

                    if (!room.ignoredPoints().contains(point)) {
                        blocked.add(point);
                    }
                }
            }

            for (Point position : room.playerPositions()) {
                roomPositions.put(new Point(position), room);
            }
        }
    }

    private boolean inside(Point point) {
        return point.x >= 0 && point.x < COLUMNS
                && point.y >= 0 && point.y < ROWS;
    }

    public int shortestDistance(
            Player player,
            List<Player> players,
            int destinationX,
            int destinationY,
            int maxSteps
    ) {
        if (player == null || player.getPiece() == null
                || maxSteps <= 0) {
            return -1;
        }

        Piece piece = player.getPiece();

        Point start = new Point(piece.getX(), piece.getY());
        Point destination = new Point(destinationX, destinationY);

        if (!inside(start) || !inside(destination)
                || start.equals(destination)
                || blocked.contains(destination)) {
            return -1;
        }

        if (blocked.contains(start) && !roomPositions.containsKey(start)) {
            return -1;
        }

        Set<Point> occupied = new HashSet<>();

        for (Player other : players) {
            if (other != player && other.getPiece() != null) {
                occupied.add(new Point(
                        other.getPiece().getX(),
                        other.getPiece().getY()
                ));
            }
        }

        if (occupied.contains(destination)) {
            return -1;
        }

        Map<Point, Integer> distances = new HashMap<>();
        ArrayDeque<Point> queue = new ArrayDeque<>();

        distances.put(start, 0);
        queue.add(start);

        while (!queue.isEmpty()) {
            Point current = queue.removeFirst();
            int steps = distances.get(current);

            if (current.equals(destination)) {
                return steps;
            }

            if (steps >= maxSteps) {
                continue;
            }

            RawRoom room = roomPositions.get(current);

            if (current.equals(start) && room != null) {
                for (Point[] entrance : room.entrance()) {
                    for (Point exit : entrance) {
                        visit(exit, steps, occupied, distances, queue);
                    }
                }
                continue;
            }

            for (int[] direction : DIRECTIONS) {
                Point next = new Point(
                        current.x + direction[0],
                        current.y + direction[1]
                );
                visit(next, steps, occupied, distances, queue);
            }
        }

        return -1;
    }

    private void visit(
            Point point,
            int steps,
            Set<Point> occupied,
            Map<Point, Integer> distances,
            ArrayDeque<Point> queue
    ) {
        if (!inside(point)
                || blocked.contains(point)
                || occupied.contains(point)
                || distances.containsKey(point)) {
            return;
        }

        distances.put(point, steps + 1);
        queue.addLast(point);
    }
}
