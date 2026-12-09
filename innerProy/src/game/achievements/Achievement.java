package game.achievements;

import java.util.List;

/**
 * Represents the achievement.
 */
public class Achievement {

    /** Achievement type stored as <code>AchievementType</code>. */
    private AchievementType achievementType;
    /** Name stored as <code>String</code>. */
    private String name;
    /** Description stored as <code>String</code>. */
    private String description;
    /** Secret stored as <code>boolean</code>. */
    private boolean secret;

    // CONSTRUCTORES

    /**
     * Creates a new <code>Achievement</code>.
     *
     * @param type type (<code>AchievementType</code>)
     * @param name name (<code>String</code>)
     * @param description description (<code>String</code>)
     * @param secret secret (<code>boolean</code>)
     */
    public Achievement (AchievementType type, String name, String description, boolean secret) {
        this.achievementType = type;
        this.name = name;
        this.description = description;
        this.secret = secret;
    }

    // GETTERS

    /**
     * Returns the achievement type.
     * Reads <code>achievementType</code>.
     *
     * @return the achievement type
     */
    public AchievementType getAchievementType() {
        return achievementType;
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
     * Returns the description.
     * Reads <code>description</code>.
     *
     * @return the description
     */
    public String getDescription() {
        return description;
    }

    /**
     * Reports whether secret applies.
     * Reads <code>secret</code>.
     *
     * @return whether secret applies
     */
    public boolean isSecret() {
        return secret;
    }

    /**
     * Reports whether the stages is present.
     *
     * @param achievement achievement (<code>Achievement</code>)
     * @return whether the stages is present
     */
    public boolean hasStages(Achievement achievement) {
        return !achievement.isSecret();
    }



}
