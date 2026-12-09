package model;


import java.awt.*;

/**
 * Represents the actor.
 * Extends <code>Card</code>.
 */
final public class Actor extends Card {

    /** Name stored as <code>String</code>. */
    final private String name;
    /** Color stored as <code>Color</code>. */
    final private Color color;

    /**
     * Creates a new <code>Actor</code>.
     *
     * @param name name (<code>String</code>)
     * @param color color (<code>Color</code>)
     */
    public Actor(String name, Color color) {
        this.name = name;
        this.color = color;
    }

    /**
     * Returns the name.
     * Reads <code>this.name</code>.
     *
     * @return the name
     */
    public String getName () {
        return this.name;
    }

    /**
     * Returns the color.
     * Reads <code>this.color</code>.
     *
     * @return the color
     */
    public Color getColor() {
        return this.color; 
    }
}
