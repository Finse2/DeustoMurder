package model.board;

import java.awt.Point;
import java.util.List;

/**
 * Represents the data record for raw room.
 * @param name name (<code>String</code>)
 * @param area area (<code>int[]</code>)
 * @param ignoredPoints ignored points (<code>List&lt;Point&gt;</code>)
 * @param entrance entrance (<code>List&lt;Point[]&gt;</code>)
 * @param playerPositions player positions (<code>List&lt;Point&gt;</code>)
 */
public record RawRoom(
        String name,
        int[] area,
        List<Point> ignoredPoints,
        List<Point[]> entrance,
        List<Point> playerPositions) {
}
