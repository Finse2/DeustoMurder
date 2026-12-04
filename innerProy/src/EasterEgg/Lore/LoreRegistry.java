
package EasterEgg.Lore;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class LoreRegistry {

    private final Map<String, LoreEntry> entries =
            new LinkedHashMap<>();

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

    public Collection<LoreEntry> getEntries() {

        return List.copyOf(entries.values());
    }

    // =====================================================
    // COMMAND NORMALIZATION
    // =====================================================

    public static String normalize(String command) {

        if (command == null) {

            return "";
        }

        return command.strip()

                .replaceAll("\\s+", " ")

                .toUpperCase(Locale.ROOT);
    }
}
