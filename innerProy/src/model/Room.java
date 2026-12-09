package model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A room card that also stores the cells
 * occupied by that room on the board.
 */
final public class Room extends Card{

    /** Name stored as <code>String</code>. */
    private final String name;
    /** Occupied cells stored as <code>Set&lt;Cell&gt;</code>. */
    private final Set<Cell> occupiedCells = new LinkedHashSet<>();
    /** Entrances stored as <code>List&lt;List&lt;Cell&gt;&gt;</code>. */
    private final List<List<Cell>> entrances = new ArrayList<>();
    /** Player positions stored as <code>Set&lt;Cell&gt;</code>. */
    private final Set<Cell> playerPositions = new LinkedHashSet<>();

    /**
     * Creates a new <code>Room</code>.
     * Updates <code>this.name</code>.
     *
     * @param name name (<code>String</code>)
     */
    public Room(String name) {
        this.name = name;
    }

    /**
     * Returns the name.
     * Reads <code>name</code>.
     *
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the occupied cells.
     * Delegates to <code>Collections.unmodifiableSet</code>.
     *
     * @return the occupied cells
     */
    public Set<Cell> getOccupiedCells() {
        return Collections.unmodifiableSet(occupiedCells);
    }

    /**
     * Returns the result of the occupies operation.
     * Delegates to <code>occupiedCells.contains</code>.
     *
     * @param column column (<code>int</code>)
     * @param row row (<code>int</code>)
     * @return the result of the check
     */
    public boolean occupies(int column, int row) {
        return occupiedCells.contains(new Cell(column, row));
    }

    /**
     * Returns the entrances.
     * Delegates to <code>Collections.unmodifiableList</code>.
     *
     * @return the entrances
     */
    public List<List<Cell>> getEntrances() {
        return Collections.unmodifiableList(entrances);
    }

    /**
     * Returns the player positions.
     * Delegates to <code>Collections.unmodifiableSet</code>.
     *
     * @return the player positions
     */
    public Set<Cell> getPlayerPositions() {
        return Collections.unmodifiableSet(playerPositions);
    }

    /**
     * Reports whether entrance applies.
     *
     * @param column column (<code>int</code>)
     * @param row row (<code>int</code>)
     * @return whether entrance applies
     */
    public boolean isEntrance(int column, int row) {
        Cell target = new Cell(column, row);

        for (List<Cell> entrance : entrances) {
            if (entrance.contains(target)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Reports whether player position applies.
     * Delegates to <code>playerPositions.contains</code>.
     *
     * @param column column (<code>int</code>)
     * @param row row (<code>int</code>)
     * @return whether player position applies
     */
    public boolean isPlayerPosition(int column, int row) {
        return playerPositions.contains(new Cell(column, row));
    }

    /**
     * Adds the entrance.
     *
     * @param cells cells (<code>Cell[]</code>)
     * @return the resulting <code>Room</code> value
     */
    public Room addEntrance(Cell... cells) {
        if (cells == null || cells.length == 0) {
            throw new IllegalArgumentException("An entrance must contain at least one cell");
        }

        List<Cell> entrance = new ArrayList<>();

        for (Cell cell : cells) {
            if (cell == null) {
                throw new IllegalArgumentException("Entrance cells cannot be null");
            }

            if (cell.column() < 0 || cell.row() < 0) {
                throw new IllegalArgumentException("Entrance coordinates cannot be negative");
            }

            entrance.add(cell);
        }

        entrances.add(List.copyOf(entrance));
        return this;
    }

    /**
     * Adds the player position.
     *
     * @param column column (<code>int</code>)
     * @param row row (<code>int</code>)
     * @return the resulting <code>Room</code> value
     */
    public Room addPlayerPosition(int column, int row) {
        Cell cell = new Cell(column, row);

        if (!occupiedCells.contains(cell)) {
            throw new IllegalArgumentException(
                    "Player position (" + column + ", " + row + ") is not inside room '" + name + "'"
            );
        }

        playerPositions.add(cell);
        return this;
    }

    /**
     * Returns the result of the occupy operation.
     *
     * @param column column (<code>int</code>)
     * @param row row (<code>int</code>)
     * @return the resulting <code>Room</code> value
     */
    public Room occupy(int column, int row) {
        if (column < 0 || row < 0) {
            throw new IllegalArgumentException("Room coordinates cannot be negative");
        }

        occupiedCells.add(new Cell(column, row));
        return this;
    }

    /**
     * Returns the result of the occupy rectangle operation.
     *
     * @param column column (<code>int</code>)
     * @param row row (<code>int</code>)
     * @param width width (<code>int</code>)
     * @param height height (<code>int</code>)
     * @return the resulting <code>Room</code> value
     */
    public Room occupyRectangle(int column, int row, int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Room width and height must be positive");
        }

        for (int y = row; y < row + height; y++) {
            for (int x = column; x < column + width; x++) {
                occupy(x, y);
            }
        }

        return this;
    }

    /**
     * Returns the result of the free operation.
     *
     * @param column column (<code>int</code>)
     * @param row row (<code>int</code>)
     * @return the resulting <code>Room</code> value
     */
    public Room free(int column, int row) {
        Cell cell = new Cell(column, row);
        occupiedCells.remove(cell);
        playerPositions.remove(cell);
        return this;
    }

    /**
     * Represents the data record for cell.
     * Implements <code>Serializable</code>.
     * @param column column (<code>int</code>)
     * @param row row (<code>int</code>)
     */
    public record Cell(int column, int row) implements Serializable {
        /** Serial version uid stored as <code>long</code>. */
        private static final long serialVersionUID = 1L;
    }
}
