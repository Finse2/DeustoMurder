
package EasterEgg.Lore;

import java.util.Objects;
import java.util.Set;

/**
 * A read-only archive document and its discovery prerequisites.
 */
public record LoreEntry(

        String command,

        String title,

        String resourcePath,

        Set<LoreDiscovery> requirements,

        LoreDiscovery discovery,

        boolean concealed

) {

    public LoreEntry {

        command = LoreRegistry.normalize(
                Objects.requireNonNull(command)
        );

        Objects.requireNonNull(title);
        Objects.requireNonNull(resourcePath);
        Objects.requireNonNull(discovery);

        requirements = Set.copyOf(requirements);

        if (command.isBlank()
                || title.isBlank()
                || resourcePath.isBlank()) {

            throw new IllegalArgumentException(
                    "Archive fields cannot be blank."
            );
        }

        if (requirements.contains(discovery)) {

            throw new IllegalArgumentException(
                    "An archive cannot require its own discovery."
            );
        }

        if (discovery == LoreDiscovery.COUNCIL_DISCOVERED
                || discovery == LoreDiscovery.FINAL_DECISION) {

            throw new IllegalArgumentException(
                    "Derived discoveries cannot be document rewards."
            );
        }
    }

    public boolean isAccessible(
            Set<LoreDiscovery> discoveries
    ) {

        return discoveries.containsAll(requirements);
    }
}
