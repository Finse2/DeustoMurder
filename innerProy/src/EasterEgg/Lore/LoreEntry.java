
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

    /**
     * Creates a new <code>LoreEntry</code>.
     *
     * @param command command (<code>String</code>)
     * @param title title (<code>String</code>)
     * @param resourcePath resource path (<code>String</code>)
     * @param requirements requirements (<code>Set&lt;LoreDiscovery&gt;</code>)
     * @param discovery discovery (<code>LoreDiscovery</code>)
     * @param concealed concealed (<code>boolean</code>)
     */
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

    /**
     * Reports whether accessible applies.
     * Delegates to <code>discoveries.containsAll</code>.
     *
     * @param discoveries discoveries (<code>Set&lt;LoreDiscovery&gt;</code>)
     * @return whether accessible applies
     */
    public boolean isAccessible(
            Set<LoreDiscovery> discoveries
    ) {

        return discoveries.containsAll(requirements);
    }
}
