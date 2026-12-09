package model;

import java.awt.Color;

/**
 * Represents the piece.
 */
public class Piece {

    /** Owner stored as <code>Player</code>. */
    private final Player owner;
    /** X stored as <code>int</code>. */
    private int x;
    /** Y stored as <code>int</code>. */
    private int y;

    /**
     * Creates a new <code>Piece</code>.
     * Updates <code>this.owner</code>.
     *
     * @param owner owner (<code>Player</code>)
     */
    Piece(Player owner) {
        this.owner = owner;
    }

    /**
     * Returns the owner.
     * Reads <code>owner</code>.
     *
     * @return the owner
     */
    public Player getOwner() {
        return owner;
    }

    /**
     * Returns the x.
     * Reads <code>x</code>.
     *
     * @return the x
     */
    public int getX() {
        return x;
    }

    /**
     * Returns the y.
     * Reads <code>y</code>.
     *
     * @return the y
     */
    public int getY() {
        return y;
    }

    /**
     * Sets the position.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    /**
     * Returns the color.
     *
     * @return the color
     */
    public Color getColor() {
        return owner.getSelf().getColor();
    }
}
