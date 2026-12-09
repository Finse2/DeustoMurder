
package EasterEgg.Lore;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Represents the lore registry.
 */
public final class LoreRegistry {

    /** Entries stored as <code>Map&lt;String, LoreEntry&gt;</code>. */
    private final Map<String, LoreEntry> entries =
            new LinkedHashMap<>();

    /**
     * Creates a new <code>LoreRegistry</code>.
     */
    public LoreRegistry() {

        // GENESIS

        register(new LoreEntry(

                "GENESIS",

                "The Construction",

                "genesis.txt",

                Set.of(
                        LoreDiscovery.ARCHIVE_ACCESS,
                        LoreDiscovery.COUNCIL_DISCOVERED
                ),

                LoreDiscovery.GENESIS,

                false
        ));

        // THE RECURRENCE

        register(new LoreEntry(

                "RECURRENCE",

                "A World Without Tomorrow",

                "recurrence.txt",

                Set.of(
                        LoreDiscovery.ARCHIVE_ACCESS,
                        LoreDiscovery.GENESIS
                ),

                LoreDiscovery.RECURRENCE,

                false
        ));

        // ARCHITECT 000

        register(new LoreEntry(

                "ARCHITECT 000",

                "The Administrative Identity",

                "personnel/architect_000.txt",

                Set.of(
                        LoreDiscovery.ARCHIVE_ACCESS,
                        LoreDiscovery.RECURRENCE
                ),

                LoreDiscovery.PERSONNEL_000,

                true
        ));
    }

    // =====================================================
    // DOCUMENT REGISTRATION
    // =====================================================

    /**
     * Registers the value or state handled by this method.
     *
     * @param entry entry (<code>LoreEntry</code>)
     */
    private void register(LoreEntry entry) {

        if (entries.putIfAbsent(
                entry.command(),
                entry
        ) != null) {

            throw new IllegalArgumentException(
                    "Duplicate archive command: "
                            + entry.command()
            );
        }
    }

    // =====================================================
    // DOCUMENT LOOKUP
    // =====================================================

    /**
     * Finds the value or state handled by this method.
     * Delegates to <code>Optional.ofNullable</code>.
     *
     * @param command command (<code>String</code>)
     * @return the resulting <code>Optional&lt;LoreEntry&gt;</code> value
     */
    public Optional<LoreEntry> find(String command) {

        return Optional.ofNullable(

                entries.get(
                        normalize(command)
                )
        );
    }

    // =====================================================
    // ACCESS VALIDATION
    // =====================================================

    /**
     * Checks whether this object can access.
     *
     * @param command command (<code>String</code>)
     * @param discoveries discoveries (<code>Set&lt;LoreDiscovery&gt;</code>)
     * @return whether the requested access operation is possible
     */
    public boolean canAccess(
            String command,
            Set<LoreDiscovery> discoveries
    ) {

        return find(command)

                .map(entry ->
                        entry.isAccessible(discoveries)
                )

                .orElse(false);
    }

    // =====================================================
    // AVAILABLE COMMANDS
    // =====================================================

    /**
     * Returns the available commands.
     *
     * @param discoveries discoveries (<code>Set&lt;LoreDiscovery&gt;</code>)
     * @return the available commands
     */
    public List<String> getAvailableCommands(
            Set<LoreDiscovery> discoveries
    ) {

        return entries.values()

                .stream()

                .filter(entry ->
                        entry.isAccessible(discoveries)
                )

                .filter(entry ->
                        !entry.concealed()
                                || discoveries.contains(
                                entry.discovery()
                        )
                )

                .map(LoreEntry::command)

                .toList();
    }

    /**
     * Returns the entries.
     * Delegates to <code>List.copyOf</code>.
     *
     * @return the entries
     */
    public Collection<LoreEntry> getEntries() {

        return List.copyOf(entries.values());
    }

    // =====================================================
    // COMMAND NORMALIZATION
    // =====================================================

    /**
     * Returns the result of the normalize operation.
     *
     * @param command command (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    public static String normalize(String command) {

        if (command == null) {

            return "";
        }

        return command.strip()

                .replaceAll("\\s+", " ")

                .toUpperCase(Locale.ROOT);
    }
}
