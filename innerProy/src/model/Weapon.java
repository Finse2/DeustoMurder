package model;

/**
 * Represents the weapon.
 * Extends <code>Card</code>.
 */
final public class Weapon extends Card {

    /** Name stored as <code>String</code>. */
    final private String name;

    /**
     * Creates a new <code>Weapon</code>.
     * Updates <code>this.name</code>.
     *
     * @param name name (<code>String</code>)
     */
    public Weapon(String name) {
        this.name = name;
    }

    /**
     * Returns the name.
     * Reads <code>this.name</code>.
     *
     * @return the name
     */
    public String getName() {return this.name;}
}
