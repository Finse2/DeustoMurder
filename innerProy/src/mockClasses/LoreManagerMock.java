
package mockClasses;

import EasterEgg.Lore.LoreManager;
import EasterEgg.Lore.LoreCommands;
import EasterEgg.Lore.LoreDiscovery;
import EasterEgg.Lore.LoreChapter;

/**
 * Represents the lore manager mock.
 */
public final class LoreManagerMock {

    /** Passed stored as <code>int</code>. */
    private static int passed;

    /**
     * Entry point for <code>LoreManagerMock</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {

        System.out.println(
                "=== LORE ENGINE INTEGRATION TEST ==="
        );

        LoreManager manager = new LoreManager();

        LoreCommands commands =
                new LoreCommands(manager);

        verify(
                "Initial chapter",
                manager.getCurrentChapter()
                        == LoreChapter.UNDISCOVERED
        );

        verify(
                "Commands require authentication",
                commands.execute("HELP")
                        .contains("ACCESS DENIED")
        );

        verify(
                "Unauthenticated autocomplete empty",
                commands.getAvailableCommands()
                        .isEmpty()
        );

        manager.discover(
                LoreDiscovery.CLASSIFIED_FILES
        );

        verify(
                "Curiosity chapter",
                manager.getCurrentChapter()
                        == LoreChapter.CURIOSITY
        );

        int previousCount =
                manager.getDiscoveryCount();

        manager.discover(
                LoreDiscovery.CLASSIFIED_FILES
        );

        verify(
                "Duplicate discovery prevention",
                previousCount
                        == manager.getDiscoveryCount()
        );

        manager.discover(
                LoreDiscovery.ARCHIVE_ACCESS
        );

        verify(
                "Archive authentication",
                manager.hasArchiveAccess()
        );

        verify(
                "Understanding chapter",
                manager.getCurrentChapter()
                        == LoreChapter.UNDERSTANDING
        );

        verify(
                "Genesis initially restricted",
                !manager.canAccess("GENESIS")
        );

        verify(
                "Personnel 000 initially restricted",
                !manager.canAccess("ARCHITECT 000")
        );

        verify(
                "Personnel 000 initially concealed",
                commands.execute("ARCHITECT 000")
                        .contains("NOT FOUND")
        );

        commands.execute("ARCHITECT DAVID");

        commands.execute("ARCHITECT ANDRADA");

        commands.execute("ARCHITECT ANTAL");

        verify(
                "Three dossiers discovered",
                manager.getDossierCount() == 3
        );

        verify(
                "Incomplete Council review",
                !manager.hasDiscovered(
                        LoreDiscovery.COUNCIL_DISCOVERED
                )
        );

        commands.execute("ARCHITECT 004");

        verify(
                "Complete Council review",
                manager.getDossierCount() == 4
        );

        verify(
                "Council discovered automatically",
                manager.hasDiscovered(
                        LoreDiscovery.COUNCIL_DISCOVERED
                )
        );

        verify(
                "Genesis unlocked",
                manager.canAccess("GENESIS")
        );

        verify(
                "Dynamic Genesis autocomplete",
                commands.getMatchingCommands("GEN")
                        .contains("GENESIS")
        );

        verify(
                "Dynamic help directory",
                commands.execute("HELP")
                        .contains("GENESIS")
        );

        String genesis =
                commands.execute("genesis");

        verify(
                "Genesis resource loaded",
                genesis.contains(
                        "NEW ARCHIVE RECORD DISCOVERED"
                )
        );

        verify(
                "Genesis discovery registered",
                manager.hasDiscovered(
                        LoreDiscovery.GENESIS
                )
        );

        verify(
                "Awareness chapter",
                manager.getCurrentChapter()
                        == LoreChapter.AWARENESS
        );

        verify(
                "Recurrence unlocked",
                manager.canAccess("RECURRENCE")
        );

        commands.execute("RECURRENCE");

        verify(
                "Recurrence discovered",
                manager.hasDiscovered(
                        LoreDiscovery.RECURRENCE
                )
        );

        verify(
                "Personnel 000 now accessible",
                manager.canAccess("ARCHITECT 000")
        );

        verify(
                "Personnel 000 still absent from HELP",
                !commands.execute("HELP")
                        .contains("ARCHITECT 000")
        );

        verify(
                "Personnel 000 concealed from autocomplete",
                !commands.getAvailableCommands()
                        .contains("ARCHITECT 000")
        );

        String dossier =
                commands.execute("architect   000");

        verify(
                "Personnel 000 resource loaded",
                manager.hasDiscovered(
                        LoreDiscovery.PERSONNEL_000
                )
        );

        verify(
                "Architect 000 identifies Finse",
                dossier.contains("FINSE")
        );

        verify(
                "Record does not grant admin access",
                dossier.contains(
                        "ADMINISTRATIVE AUTHENTICATION: NOT GRANTED"
                )
        );

        verify(
                "Contradiction chapter reached",
                manager.getCurrentChapter()
                        == LoreChapter.CONTRADICTION
        );

        verify(
                "Personnel 000 appears after discovery",
                commands.getAvailableCommands()
                        .contains("ARCHITECT 000")
        );

        previousCount =
                manager.getDiscoveryCount();

        commands.execute("ARCHITECT 000");

        verify(
                "Repeated document does not duplicate discovery",
                manager.getDiscoveryCount()
                        == previousCount
        );

        verify(
                "Finse alias preserved",
                commands.execute("FINSE")
                        .contains("ARCHITECT OF SYSTEMS")
        );

        verify(
                "Existing report command preserved",
                commands.execute("REPORT")
                        .contains("DEUSTOMURDER")
        );

        verify(
                "Final narrative not yet completed",
                !manager.isCompleted()
        );

        // Simulate reopening the terminal.

        LoreCommands reopenedTerminal =
                new LoreCommands(manager);

        verify(
                "Progress retained between terminal sessions",
                reopenedTerminal.getAvailableCommands()
                        .contains("ARCHITECT 000")
        );

        System.out.println(
                manager.getProgressReport()
        );

        System.out.println(
                "=== ALL " + passed + " TESTS PASSED ==="
        );
    }

    /**
     * Performs the verify operation.
     *
     * @param test test (<code>String</code>)
     * @param condition condition (<code>boolean</code>)
     */
    private static void verify(
            String test,
            boolean condition
    ) {

        if (!condition) {

            throw new AssertionError(
                    "[FAIL] " + test
            );
        }

        passed++;

        System.out.println(
                "[PASS] " + test
        );
    }
}
