
package administration.permission;

/**
 * Enumerates the supported admin role.
 */
public enum AdminRole {

    /** Enumeration value for investigator. */
    INVESTIGATOR(0, "Investigator"),

    /** Enumeration value for moderator. */
    MODERATOR(1, "Moderator"),

    /** Enumeration value for architect. */
    ARCHITECT(2, "Architect"),

    /** Enumeration value for root. */
    ROOT(3, "System Architect");

    /** Level stored as <code>int</code>. */
    private final int level;
    /** Display name stored as <code>String</code>. */
    private final String displayName;

    /**
     * Creates a new <code>AdminRole</code>.
     *
     * @param level level (<code>int</code>)
     * @param displayName display name (<code>String</code>)
     */
    AdminRole(int level, String displayName) {

        this.level = level;
        this.displayName = displayName;
    }

    /**
     * Returns the level.
     * Reads <code>level</code>.
     *
     * @return the level
     */
    public int getLevel() {

        return level;
    }

    /**
     * Returns the display name.
     * Reads <code>displayName</code>.
     *
     * @return the display name
     */
    public String getDisplayName() {

        return displayName;
    }

    /**
     * Reports whether administrative applies.
     *
     * @return whether administrative applies
     */
    public boolean isAdministrative() {

        return this != INVESTIGATOR;
    }
}
