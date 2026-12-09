
package EasterEgg.Lore;

import EasterEgg.Architect.ArchitectCommands;
import EasterEgg.Architect.ArchitectPersonnel;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Represents the lore commands.
 */
public final class LoreCommands {

    /** Lore manager stored as <code>LoreManager</code>. */
    private final LoreManager loreManager;

    /** Base commands stored as <code>List&lt;String&gt;</code>. */
    private static final List<String> BASE_COMMANDS =
            List.of(

                    "HELP",

                    "REPORT",
                    "CREDITS",

                    "ARCHITECTS",

                    "ARCHITECT DAVID",
                    "ARCHITECT ANDRADA",
                    "ARCHITECT ANTAL",
                    "ARCHITECT LUKA",

                    "ARCHITECT 001",
                    "ARCHITECT 002",
                    "ARCHITECT 003",
                    "ARCHITECT 004",

                    "SYSTEM",
                    "STATS",
                    "HISTORY",
                    "SECRETS",

                    "FINSE",
                    "WHOAMI",
                    "ABOUT",
                    "DATE",
                    "VERSION",

                    "PROGRESS",

                    "CLEAR",
                    "EXIT"
            );

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    /**
     * Creates a new <code>LoreCommands</code>.
     * Updates <code>this.loreManager</code>.
     *
     * @param loreManager lore manager (<code>LoreManager</code>)
     */
    public LoreCommands(LoreManager loreManager) {

        this.loreManager =
                Objects.requireNonNull(loreManager);
    }

    // =====================================================
    // COMMAND INTERPRETER
    // =====================================================

    /**
     * Executes the value or state handled by this method.
     *
     * @param input input (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    public String execute(String input) {

        String command =
                LoreRegistry.normalize(input);

        if (command.isBlank()) {

            return "";
        }

        if (!loreManager.hasArchiveAccess()) {

            return """
                    ACCESS DENIED.

                    Authentication required.
                    """;
        }

        // HELP DIRECTORY

        if (command.equals("HELP")) {

            return createHelp();
        }

        // INVESTIGATION PROGRESS

        if (command.equals("PROGRESS")) {

            return loreManager.getProgressReport();
        }

        if (command.equals("ROOT")) {

            if (!loreManager.hasDiscovered(
                    LoreDiscovery.PERSONNEL_000
            )) {

                return "COMMAND NOT RECOGNIZED.\n";
            }

            return """
            RESTRICTED ADMINISTRATIVE INTERFACE.

            Separate authentication required.
            """;
        }

        // RESTRICTED NARRATIVE DOCUMENTS
        //
        // This must happen before ordinary personnel
        // lookup so ARCHITECT 000 is handled correctly.

        if (loreManager.isLoreCommand(command)) {

            return loreManager.readArchive(command);
        }

        // PERSONNEL DOSSIERS

        if (command.startsWith("ARCHITECT ")) {

            String parameter =
                    command.substring(
                            "ARCHITECT ".length()
                    );

            ArchitectPersonnel architect =
                    ArchitectPersonnel.find(parameter);

            if (architect != null) {

                return loreManager.readPersonnel(
                        architect
                );
            }
        }

        // PERSONAL TRANSMISSION ALIAS

        if (command.equals("FINSE")) {

            return loreManager.readPersonnel(
                    ArchitectPersonnel.LUKA
            );
        }

        // INTERFACE COMMANDS
        //
        // ArchitectDialog handles these directly.

        if (command.equals("CLEAR")
                || command.equals("EXIT")) {

            return "";
        }

        // EXISTING ARCHITECT COMMANDS

        return ArchitectCommands.execute(command);
    }

    // =====================================================
    // AUTOCOMPLETION
    // =====================================================

    /**
     * Returns the available commands.
     *
     * @return the available commands
     */
    public List<String> getAvailableCommands() {

        if (!loreManager.hasArchiveAccess()) {

            return List.of();
        }

        Set<String> commands =
                new LinkedHashSet<>(BASE_COMMANDS);

        commands.addAll(

                loreManager
                        .getAvailableArchiveCommands()
        );

        if (loreManager.hasDiscovered(
                LoreDiscovery.PERSONNEL_000
        )) {

            commands.add("ROOT");
        }

        return List.copyOf(commands);
    }

    /**
     * Returns the matching commands.
     *
     * @param prefix prefix (<code>String</code>)
     * @return the matching commands
     */
    public List<String> getMatchingCommands(
            String prefix
    ) {

        String normalized =
                LoreRegistry.normalize(prefix);

        return getAvailableCommands()

                .stream()

                .filter(command ->
                        command.startsWith(normalized)
                )

                .toList();
    }

    // =====================================================
    // DYNAMIC HELP
    // =====================================================

    /**
     * Creates the help.
     *
     * @return the resulting <code>String</code> value
     */
    private String createHelp() {

        StringBuilder output = new StringBuilder(

                ArchitectCommands.execute("HELP")
        );

        output.append("""

                ========================================
                NARRATIVE ARCHIVE DIRECTORY
                ========================================

                PROGRESS    Display investigation progress

                """);

        List<String> archives =
                loreManager.getAvailableArchiveCommands();

        if (archives.isEmpty()) {

            output.append("""

                    No additional narrative records
                    are currently available.

                    Review the four founding personnel
                    records to obtain additional clearance.

                    """);

        } else {

            for (String command : archives) {

                output.append(command)
                        .append("\n");
            }
        }

        if (loreManager.hasDiscovered(
                LoreDiscovery.PERSONNEL_000
        )) {

            output.append(
                    """
        
                    RESTRICTED INTERFACES
        
                    ROOT    Request administrative authentication
        
                    """
            );
        }

        output.append("""

                ----------------------------------------

                Additional records may exist outside
                the documented command directory.

                ========================================
                """);

        return output.toString();
    }
}
