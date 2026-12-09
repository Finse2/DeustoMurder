
package mockClasses;

import EasterEgg.Lore.*;

import java.util.EnumSet;
import java.util.Set;

import java.io.IOException;

/**
 * Represents the lore persistence mock.
 */
public final class LorePersistenceMock {

    /** Passed stored as <code>int</code>. */
    private static int passed;

    /**
     * Entry point for <code>LorePersistenceMock</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {

        System.out.println(
                "=== LORE PERSISTENCE INTEGRATION TEST ==="
        );

        Set<LoreDiscovery> storage =
                EnumSet.noneOf(LoreDiscovery.class);

        LoreManager manager = LoreManager.restore(

                storage,

                discovery -> storage.add(discovery)
        );

        LoreCommands commands =
                new LoreCommands(manager);

        manager.discover(
                LoreDiscovery.ARCHIVE_ACCESS
        );

        verify(

                "Authentication automatically saved",

                storage.contains(
                        LoreDiscovery.ARCHIVE_ACCESS
                )
        );

        commands.execute("ARCHITECT 001");
        commands.execute("ARCHITECT 002");
        commands.execute("ARCHITECT 003");
        commands.execute("ARCHITECT 004");

        verify(

                "All four dossiers automatically saved",

                storage.size() == 5
        );

        verify(

                "Derived discovery not saved",

                !storage.contains(
                        LoreDiscovery.COUNCIL_DISCOVERED
                )
        );

        commands.execute("GENESIS");
        commands.execute("RECURRENCE");
        commands.execute("ARCHITECT 000");

        verify(

                "Narrative documents automatically saved",

                storage.size() == 8
        );

        verify(

                "Architect 000 automatically saved",

                storage.contains(
                        LoreDiscovery.PERSONNEL_000
                )
        );

        // Simulate restarting the application.

        LoreManager restored = LoreManager.restore(

                storage,

                discovery -> storage.add(discovery)
        );

        verify(

                "Correct chapter restored",

                restored.getCurrentChapter()

                        == LoreChapter.CONTRADICTION
        );

        verify(

                "Council automatically reconstructed",

                restored.hasDiscovered(
                        LoreDiscovery.COUNCIL_DISCOVERED
                )
        );

        verify(

                "All in-memory discoveries restored",

                restored.getDiscoveryCount() == 9
        );

        // Simulate database failure.

        LoreManager failingManager =
                LoreManager.restore(

                        Set.of(),

                        discovery -> {

                            throw new IOException(
                                    "Simulated database failure"
                            );
                        }
                );

        boolean failed = false;

        try {

            failingManager.discover(
                    LoreDiscovery.ARCHIVE_ACCESS
            );

        } catch (IllegalStateException expected) {

            failed = true;
        }

        verify(
                "Persistence failure detected",
                failed
        );

        verify(

                "Failed save does not unlock archives",

                !failingManager.hasArchiveAccess()
        );

        verify(

                "Failed save does not advance chapter",

                failingManager.getCurrentChapter()

                        == LoreChapter.UNDISCOVERED
        );

        System.out.println(

                "=== ALL " + passed
                        + " TESTS PASSED ==="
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
