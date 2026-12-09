
package game.turns;

import model.Piece;
import model.Room;
import model.board.Tile;
import ui.match.BoardLayout;

import java.awt.Point;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Represents the dice pathfinder.
 */
public final class DicePathfinder {

    /** Directions stored as <code>int[][]</code>. */
    private static final int[][] DIRECTIONS = {
            {0, -1}, {1, 0}, {0, 1}, {-1, 0}
    };

    /**
     * Creates a new <code>DicePathfinder</code>.
     */
    private DicePathfinder() {
    }

    /**
     * Returns the result of the distances operation.
     *
     * @param board board (<code>BoardLayout</code>)
     * @param piece piece (<code>Piece</code>)
     * @param maxSteps max steps (<code>int</code>)
     * @return the resulting <code>Map&lt;Point, Integer&gt;</code> value
     */
    public static Map<Point, Integer> distances(
            BoardLayout board,
            Piece piece,
            int maxSteps
    ) {
        Map<Point, List<Point>> paths = searchPaths(board, piece, maxSteps);
        Map<Point, Integer> distances = new HashMap<>();

        for (Map.Entry<Point, List<Point>> entry : paths.entrySet()) {
            distances.put(entry.getKey(), entry.getValue().size() - 1);
        }

        return Collections.unmodifiableMap(distances);
    }

    /**
     * Returns the result of the shortest distance operation.
     *
     * @param board board (<code>BoardLayout</code>)
     * @param piece piece (<code>Piece</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param limit limit (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    public static int shortestDistance(
            BoardLayout board,
            Piece piece,
            int x,
            int y,
            int limit
    ) {
        return distances(board, piece, limit)
                .getOrDefault(new Point(x, y), -1);
    }

    /**
     * Finds the path.
     *
     * @param board board (<code>BoardLayout</code>)
     * @param piece piece (<code>Piece</code>)
     * @param destination destination (<code>Point</code>)
     * @param maxSteps max steps (<code>int</code>)
     * @return the resulting <code>List&lt;Point&gt;</code> value
     */
    public static List<Point> findPath(
            BoardLayout board,
            Piece piece,
            Point destination,
            int maxSteps
    ) {
        if (destination == null) {
            return List.of();
        }

        return searchPaths(board, piece, maxSteps)
                .getOrDefault(destination, List.of());
    }

    /**
     * Returns the result of the search paths operation.
     *
     * @param board board (<code>BoardLayout</code>)
     * @param piece piece (<code>Piece</code>)
     * @param maxSteps max steps (<code>int</code>)
     * @return the resulting <code>Map&lt;Point, List&lt;Point&gt;&gt;</code> value
     */
    private static Map<Point, List<Point>> searchPaths(
            BoardLayout board,
            Piece piece,
            int maxSteps
    ) {
        if (board == null || piece == null || maxSteps <= 0) {
            return Map.of();
        }

        Point start = new Point(piece.getX(), piece.getY());

        if (!inside(start.x, start.y)) {
            return Map.of();
        }

        Tile startTile = board.getTileAt(start.x, start.y);

        if (startTile.getPieceOnThisTile() != piece) {
            return Map.of();
        }

        Room initialRoom = startTile.isRoomPosition()
                ? startTile.getRoom()
                : null;

        Map<Point, List<Point>> paths = new HashMap<>();
        Map<Point, List<Point>> corridorPaths = new HashMap<>();

        Set<Point> visited = new HashSet<>();
        ArrayDeque<Point> queue = new ArrayDeque<>();

        Map<Point, List<Point>> roomDestinations = collectRoomDestinations(board);

        if (initialRoom != null) {
            for (List<Room.Cell> entrance : initialRoom.getEntrances()) {
                for (Room.Cell cell : entrance) {
                    Point exit = new Point(cell.column(), cell.row());

                    if (!isAvailableCorridor(board, piece, exit)
                            || !visited.add(exit)) {
                        continue;
                    }

                    List<Point> path = List.of(
                            new Point(start),
                            new Point(exit)
                    );

                    corridorPaths.put(exit, path);
                    paths.put(exit, path);
                    queue.addLast(exit);
                }
            }
        } else {
            visited.add(start);
            corridorPaths.put(start, List.of(new Point(start)));
            queue.addLast(start);
        }

        while (!queue.isEmpty()) {
            Point current = queue.removeFirst();
            List<Point> currentPath = corridorPaths.get(current);

            int steps = currentPath.size() - 1;

            if (steps >= maxSteps) {
                continue;
            }

            List<Point> availableRooms = roomDestinations.get(current);

            if (availableRooms != null) {
                for (Point destination : availableRooms) {
                    Tile destinationTile = board.getTileAt(
                            destination.x,
                            destination.y
                    );

                    Piece occupyingPiece = destinationTile.getPieceOnThisTile();

                    if (occupyingPiece != null && occupyingPiece != piece) {
                        continue;
                    }

                    List<Point> roomPath = appendPoint(
                            currentPath, destination
                    );

                    saveShortestPath(paths, destination, roomPath);
                }
            }

            for (int[] direction : DIRECTIONS) {
                Point next = new Point(
                        current.x + direction[0],
                        current.y + direction[1]
                );

                if (!isAvailableCorridor(board, piece, next)
                        || !visited.add(next)) {
                    continue;
                }

                List<Point> nextPath = appendPoint(currentPath, next);

                corridorPaths.put(next, nextPath);
                saveShortestPath(paths, next, nextPath);
                queue.addLast(next);
            }
        }

        return Collections.unmodifiableMap(paths);
    }

    /**
     * Returns the result of the collect room destinations operation.
     *
     * @param board board (<code>BoardLayout</code>)
     * @return the resulting <code>Map&lt;Point, List&lt;Point&gt;&gt;</code> value
     */
    private static Map<Point, List<Point>> collectRoomDestinations(
            BoardLayout board
    ) {
        Map<Point, List<Point>> destinations = new HashMap<>();

        for (int x = 0; x < BoardLayout.GRID_COLUMNS; x++) {
            for (int y = 0; y < BoardLayout.GRID_ROWS; y++) {
                Tile tile = board.getTileAt(x, y);

                if (!tile.isRoomPosition() || tile.getRoom() == null) {
                    continue;
                }

                Point roomPosition = new Point(x, y);
                Room room = tile.getRoom();

                for (List<Room.Cell> entrance : room.getEntrances()) {
                    for (Room.Cell cell : entrance) {
                        Point entrancePoint = new Point(
                                cell.column(),
                                cell.row()
                        );

                        destinations.computeIfAbsent(
                                entrancePoint,
                                key -> new ArrayList<>()
                        ).add(roomPosition);
                    }
                }
            }
        }

        return destinations;
    }

    /**
     * Reports whether available corridor applies.
     *
     * @param board board (<code>BoardLayout</code>)
     * @param piece piece (<code>Piece</code>)
     * @param point point (<code>Point</code>)
     * @return whether available corridor applies
     */
    private static boolean isAvailableCorridor(
            BoardLayout board,
            Piece piece,
            Point point
    ) {
        if (!inside(point.x, point.y)) {
            return false;
        }

        Tile tile = board.getTileAt(point.x, point.y);

        if (tile.isDisabled() || tile.isRoomPosition()) {
            return false;
        }

        Piece occupyingPiece = tile.getPieceOnThisTile();

        return occupyingPiece == null || occupyingPiece == piece;
    }

    /**
     * Returns the result of the append point operation.
     *
     * @param path path (<code>List&lt;Point&gt;</code>)
     * @param point point (<code>Point</code>)
     * @return the resulting <code>List&lt;Point&gt;</code> value
     */
    private static List<Point> appendPoint(
            List<Point> path,
            Point point
    ) {
        List<Point> result = new ArrayList<>(path);
        result.add(new Point(point));
        return Collections.unmodifiableList(result);
    }

    /**
     * Saves the shortest path.
     *
     * @param paths paths (<code>Map&lt;Point, List&lt;Point&gt;&gt;</code>)
     * @param destination destination (<code>Point</code>)
     * @param path path (<code>List&lt;Point&gt;</code>)
     */
    private static void saveShortestPath(
            Map<Point, List<Point>> paths,
            Point destination,
            List<Point> path
    ) {
        List<Point> previous = paths.get(destination);

        if (previous == null || path.size() < previous.size()) {
            paths.put(new Point(destination), path);
        }
    }

    /**
     * Returns the result of the inside operation.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @return the result of the check
     */
    private static boolean inside(int x, int y) {
        return x >= 0 && x < BoardLayout.GRID_COLUMNS
                && y >= 0 && y < BoardLayout.GRID_ROWS;
    }
}
