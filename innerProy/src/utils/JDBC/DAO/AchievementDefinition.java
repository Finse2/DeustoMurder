
package utils.JDBC.DAO;

import java.util.Objects;

/**
 * Represents the data record for achievement definition.
 * @param code code (<code>String</code>)
 * @param name name (<code>String</code>)
 * @param description description (<code>String</code>)
 * @param hidden hidden (<code>boolean</code>)
 * @param bronzeRequirement bronze requirement (<code>Long</code>)
 * @param goldRequirement gold requirement (<code>Long</code>)
 * @param diamondRequirement diamond requirement (<code>Long</code>)
 * @param champRequirement champ requirement (<code>Long</code>)
 * @param iconPath icon path (<code>String</code>)
 */
public record AchievementDefinition(

        String code,
        String name,
        String description,

        boolean hidden,

        Long bronzeRequirement,
        Long goldRequirement,
        Long diamondRequirement,
        Long champRequirement,

        String iconPath

) {

    /**
     * Creates a new <code>AchievementDefinition</code>.
     *
     * @param code code (<code>String</code>)
     * @param name name (<code>String</code>)
     * @param description description (<code>String</code>)
     * @param hidden hidden (<code>boolean</code>)
     * @param bronzeRequirement bronze requirement (<code>Long</code>)
     * @param goldRequirement gold requirement (<code>Long</code>)
     * @param diamondRequirement diamond requirement (<code>Long</code>)
     * @param champRequirement champ requirement (<code>Long</code>)
     * @param iconPath icon path (<code>String</code>)
     */
    public AchievementDefinition {

        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(description, "description");

        if (code.isBlank() || name.isBlank()) {

            throw new IllegalArgumentException(
                    "Achievement code and name cannot be empty."
            );
        }

        Long[] requirements = {

                bronzeRequirement,
                goldRequirement,
                diamondRequirement,
                champRequirement
        };

        long previous = 0;

        boolean hasRequirement = false;

        for (Long requirement : requirements) {

            if (requirement == null) {
                continue;
            }

            if (requirement <= previous) {

                throw new IllegalArgumentException(
                        "Achievement requirements must "
                                + "be positive and increasing."
                );
            }

            previous = requirement;
            hasRequirement = true;
        }

        if (!hasRequirement) {

            throw new IllegalArgumentException(
                    "Achievement must have at least one level."
            );
        }
    }

    // HIGHEST AVAILABLE LEVEL

    /**
     * Returns the highest level.
     *
     * @return the highest level
     */
    public String getHighestLevel() {

        if (champRequirement != null) {
            return "CHAMP";
        }

        if (diamondRequirement != null) {
            return "DIAMOND";
        }

        if (goldRequirement != null) {
            return "GOLD";
        }

        return "BRONZE";
    }

    // LEVEL REQUIREMENTS

    /**
     * Returns the requirement.
     *
     * @param level level (<code>String</code>)
     * @return the requirement
     */
    public Long getRequirement(String level) {

        return switch (level) {

            case "LOCKED" -> 0L;

            case "BRONZE" -> bronzeRequirement;

            case "GOLD" -> goldRequirement;

            case "DIAMOND" -> diamondRequirement;

            case "CHAMP" -> champRequirement;

            default -> throw new IllegalArgumentException(
                    "Unknown achievement level: " + level
            );
        };
    }

    // EVALUATE LEVEL

    /**
     * Returns the result of the evaluate level operation.
     *
     * @param progress progress (<code>long</code>)
     * @return the resulting <code>String</code> value
     */
    public String evaluateLevel(long progress) {

        if (progress < 0) {

            throw new IllegalArgumentException(
                    "Progress cannot be negative."
            );
        }

        if (champRequirement != null
                && progress >= champRequirement) {

            return "CHAMP";
        }

        if (diamondRequirement != null
                && progress >= diamondRequirement) {

            return "DIAMOND";
        }

        if (goldRequirement != null
                && progress >= goldRequirement) {

            return "GOLD";
        }

        if (bronzeRequirement != null
                && progress >= bronzeRequirement) {

            return "BRONZE";
        }

        return "LOCKED";
    }

    // SINGLE LEVEL ACHIEVEMENTS

    /**
     * Reports whether single level applies.
     *
     * @return whether single level applies
     */
    public boolean isSingleLevel() {

        int levels = 0;

        if (bronzeRequirement != null) levels++;
        if (goldRequirement != null) levels++;
        if (diamondRequirement != null) levels++;
        if (champRequirement != null) levels++;

        return levels == 1;
    }
}
