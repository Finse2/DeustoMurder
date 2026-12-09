package ui.match;

import model.Actor;

import java.awt.Color;

/**
 * Represents the actors look.
 */
class ActorsLook {

    /** Color stored as <code>Color</code>. */
    Color color;
    /** Actor stored as <code>Actor</code>. */
    Actor actor;

    /**
     * Creates a new <code>ActorsLook</code>.
     *
     * @param color color (<code>Color</code>)
     * @param actor actor (<code>Actor</code>)
     */
    ActorsLook(Color color, Actor actor) {
        this.color = color;
        this.actor = actor;
    }
}
