
package administration.permission;

public enum AdminRole {

    INVESTIGATOR(0, "Investigator"),

    MODERATOR(1, "Moderator"),

    ARCHITECT(2, "Architect"),

    ROOT(3, "System Architect");

    private final int level;
    private final String displayName;

    AdminRole(int level, String displayName) {

        this.level = level;
        this.displayName = displayName;
    }

    public int getLevel() {

        return level;
    }

    public String getDisplayName() {

        return displayName;
    }

    public boolean isAdministrative() {

        return this != INVESTIGATOR;
    }
}
