
package game.turns;

import game.core.GameSetup;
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

/**
 * Represents the server movement validator.
 */
public final class ServerMovementValidator {

    /** Columns stored as <code>int</code>. */
    private static final int COLUMNS = 23;
    /** Rows stored as <code>int</code>. */
    private static final int ROWS = 22;
    /** Directions stored as <code>int[][]</code>. */
    private static final int[][] DIRECTIONS = {
            {0, -1}, {1, 0}, {0, 1}, {-1, 0}
    };

    /** Blocked stored as <code>Set&lt;Point&gt;</code>. */
    private final Set<Point> blocked = new HashSet<>();
    /** Room positions stored as <code>Map&lt;Point, RawRoom&gt;</code>. */
    private final Map<Point, RawRoom> roomPositions = new HashMap<>();
    /** Room entrances stored as <code>Map&lt;Point, Set&lt;RawRoom&gt;&gt;</code>. */
    private final Map<Point, Set<RawRoom>> roomEntrances = new HashMap<>();

    /**
     * Creates a new <code>ServerMovementValidator</code>.
     */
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

            for (Point[] entrance : room.entrance()) {
                for (Point point : entrance) {
                    roomEntrances
                            .computeIfAbsent(
                                    new Point(point),
                                    key -> new HashSet<>()
                            )
                            .add(room);
                }
            }
        }
    }

    /**
     * Returns the result of the inside operation.
     *
     * @param point point (<code>Point</code>)
     * @return the result of the check
     */
    private boolean inside(Point point) {
        return point.x >= 0 && point.x < COLUMNS
                && point.y >= 0 && point.y < ROWS;
    }

    /**
     * Returns the room at.
     *
     * @param point point (<code>Point</code>)
     * @return the room at
     */
    public RawRoom getRoomAt(Point point) {
        return point == null ? null : roomPositions.get(point);
    }

    /**
     * Returns the room at.
     *
     * @param player player (<code>Player</code>)
     * @return the room at
     */
    public RawRoom getRoomAt(Player player) {
        if (player == null || player.getPiece() == null) {
            return null;
        }

        Piece piece = player.getPiece();

        return getRoomAt(
                new Point(piece.getX(), piece.getY())
        );
    }

    /**
     * Returns the room name.
     *
     * @param player player (<code>Player</code>)
     * @return the room name
     */
    public String getRoomName(Player player) {
        RawRoom room = getRoomAt(player);
        return room == null ? null : room.name();
    }

    /**
     * Reports whether inside room applies.
     *
     * @param player player (<code>Player</code>)
     * @return whether inside room applies
     */
    public boolean isInsideRoom(Player player) {
        return getRoomAt(player) != null;
    }

    /**
     * Reports whether room position applies.
     * Delegates to <code>roomPositions.containsKey</code>.
     *
     * @param point point (<code>Point</code>)
     * @return whether room position applies
     */
    public boolean isRoomPosition(Point point) {
        return roomPositions.containsKey(point);
    }

    /**
     * Returns the secret passage destination.
     *
     * @param player player (<code>Player</code>)
     * @param players players (<code>List&lt;Player&gt;</code>)
     * @return the secret passage destination
     */
    public Point getSecretPassageDestination(
            Player player,
            List<Player> players
    ) {
        if (player == null || player.isEliminated() || players == null) {
            return null;
        }

        RawRoom currentRoom = getRoomAt(player);

        if (currentRoom == null) {
            return null;
        }

        String destinationName =
                GameSetup.getSecretPassageDestination(currentRoom.name());

        if (destinationName == null) {
            return null;
        }

        Set<Point> occupied = getOccupiedPositions(player, players);

        for (RawRoom room : BoardFactory.createRawRooms()) {
            if (!room.name().equalsIgnoreCase(destinationName)) {
                continue;
            }

            for (Point position : room.playerPositions()) {
                if (!occupied.contains(position)) {
                    return new Point(position);
                }
            }
        }

        return null;
    }

    /**
     * Returns the result of the shortest distance operation.
     *
     * @param player player (<code>Player</code>)
     * @param players players (<code>List&lt;Player&gt;</code>)
     * @param destinationX destination x (<code>int</code>)
     * @param destinationY destination y (<code>int</code>)
     * @param maxSteps max steps (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    public int shortestDistance(
            Player player,
            List<Player> players,
            int destinationX,
            int destinationY,
            int maxSteps
    ) {
        if (player == null
                || player.isEliminated()
                || player.getPiece() == null
                || players == null
                || maxSteps <= 0) {
            return -1;
        }

        Piece piece = player.getPiece();

        Point start = new Point(piece.getX(), piece.getY());
        Point destination = new Point(destinationX, destinationY);

        RawRoom initialRoom = roomPositions.get(start);
        RawRoom destinationRoom = roomPositions.get(destination);

        if (!inside(start) || !inside(destination)) {
            return -1;
        }

        if (start.equals(destination) && initialRoom == null) {
            return -1;
        }

        if (blocked.contains(destination) && destinationRoom == null) {
            return -1;
        }

        if (blocked.contains(start) && initialRoom == null) {
            return -1;
        }

        Set<Point> occupied = getOccupiedPositions(player, players);

        if (occupied.contains(destination)) {
            return -1;
        }

        Map<Point, Integer> distances = new HashMap<>();
        ArrayDeque<Point> queue = new ArrayDeque<>();

        if (initialRoom != null) {
            for (Point[] entrance : initialRoom.entrance()) {
                for (Point exit : entrance) {
                    visit(exit, 0, occupied, distances, queue);
                }
            }
        } else {
            distances.put(start, 0);
            queue.addLast(start);
        }

        while (!queue.isEmpty()) {
            Point current = queue.removeFirst();
            int steps = distances.get(current);

            if (destinationRoom == null
                    && current.equals(destination)
                    && steps > 0) {
                return steps;
            }

            if (steps >= maxSteps) {
                continue;
            }

            if (destinationRoom != null) {
                Set<RawRoom> accessibleRooms =
                        roomEntrances.get(current);

                if (accessibleRooms != null
                        && accessibleRooms.contains(destinationRoom)) {
                    return steps + 1;
                }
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

    /**
     * Returns the occupied positions.
     *
     * @param player player (<code>Player</code>)
     * @param players players (<code>List&lt;Player&gt;</code>)
     * @return the occupied positions
     */
    private Set<Point> getOccupiedPositions(
            Player player,
            List<Player> players
    ) {
        Set<Point> occupied = new HashSet<>();

        for (Player other : players) {
            if (other != player
                    && !other.isEliminated()
                    && other.getPiece() != null) {

                occupied.add(new Point(
                        other.getPiece().getX(),
                        other.getPiece().getY()
                ));
            }
        }

        return occupied;
    }

    /**
     * Performs the visit operation.
     *
     * @param point point (<code>Point</code>)
     * @param steps steps (<code>int</code>)
     * @param occupied occupied (<code>Set&lt;Point&gt;</code>)
     * @param distances distances (<code>Map&lt;Point, Integer&gt;</code>)
     * @param queue queue (<code>ArrayDeque&lt;Point&gt;</code>)
     */
    private void visit(
            Point point,
            int steps,
            Set<Point> occupied,
            Map<Point, Integer> distances,
            ArrayDeque<Point> queue
    ) {
        if (!inside(point)
                || blocked.contains(point)
                || roomPositions.containsKey(point)
                || occupied.contains(point)
                || distances.containsKey(point)) {
            return;
        }

        distances.put(point, steps + 1);
        queue.addLast(point);
    }
}
