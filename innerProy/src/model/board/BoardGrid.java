package model.board;

/**
 * Read-only view of the board grid used by the movement rules.
 * Lets the game layer query tiles without depending on the Swing board component.
 */
public interface BoardGrid {

    /** Number of board columns. */
    int COLUMNS = 23;

    /** Number of board rows. */
    int ROWS = 22;

    /**
     * Returns the tile at the given cell.
     *
     * @param x column (<code>int</code>)
     * @param y row (<code>int</code>)
     * @return the tile at that cell
     */
    Tile getTileAt(int x, int y);

    /**
     * Reports whether a cell lies inside the board.
     *
     * @param x column (<code>int</code>)
     * @param y row (<code>int</code>)
     * @return whether the cell is inside the board
     */
    static boolean contains(int x, int y) {
        return x >= 0 && x < COLUMNS && y >= 0 && y < ROWS;
    }
}
