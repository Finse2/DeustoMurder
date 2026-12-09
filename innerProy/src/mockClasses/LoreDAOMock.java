
package mockClasses;

import EasterEgg.Lore.LoreChapter;
import EasterEgg.Lore.LoreDiscovery;
import EasterEgg.Lore.LoreProgress;

import utils.JDBC.DatabaseService;

import utils.JDBC.DAO.LoreDAO;
import utils.JDBC.DAO.PlayerDAO;

import java.util.Set;
import java.util.UUID;

/**
 * Represents the lore DAO mock.
 */
public final class LoreDAOMock {

    /** Passed stored as <code>int</code>. */
    private static int passed;

    /**
     * Entry point for <code>LoreDAOMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args)
            throws Exception {

        System.out.println(
                "=== LORE DAO TEST ==="
        );

        DatabaseService database =
                DatabaseService.getInstance();

        try {

            database.initialize();

            verify(

                    "Database migration V5 or later",

                    database.getSchemaVersion() >= 5
            );

            PlayerDAO playerDAO =
                    new PlayerDAO(database);

            LoreDAO loreDAO =
                    new LoreDAO(database);

            UUID firstPlayer =
                    UUID.randomUUID();

            UUID secondPlayer =
                    UUID.randomUUID();

            playerDAO.createPlayer(
                    firstPlayer,
                    "Lore Test Player 1"
            );

            playerDAO.createPlayer(
                    secondPlayer,
                    "Lore Test Player 2"
            );

            verify(

                    "New player has no discoveries",

                    loreDAO.loadDiscoveries(firstPlayer)
                            .isEmpty()
            );

            loreDAO.saveDiscovery(

                    firstPlayer,

                    LoreDiscovery.CLASSIFIED_FILES
            );

            verify(

                    "Discovery saved",

                    loreDAO.hasDiscovery(

                            firstPlayer,

                            LoreDiscovery.CLASSIFIED_FILES
                    )
            );

            loreDAO.saveDiscovery(

                    firstPlayer,

                    LoreDiscovery.CLASSIFIED_FILES
            );

            verify(

                    "Duplicate discovery prevented",

                    loreDAO.getDiscoveryCount(firstPlayer)
                            == 1
            );

            LoreDiscovery[] discoveries = {

                    LoreDiscovery.ARCHIVE_ACCESS,

                    LoreDiscovery.DAVID_DOSSIER,

                    LoreDiscovery.ANDRADA_DOSSIER,

                    LoreDiscovery.ANTAL_DOSSIER,

                    LoreDiscovery.LUKA_DOSSIER,

                    LoreDiscovery.GENESIS,

                    LoreDiscovery.RECURRENCE,

                    LoreDiscovery.PERSONNEL_000
            };

            for (LoreDiscovery discovery : discoveries) {

                loreDAO.saveDiscovery(

                        firstPlayer,

                        discovery
                );
            }

            verify(

                    "All discoveries saved",

                    loreDAO.getDiscoveryCount(firstPlayer)
                            == 9
            );

            verify(

                    "Player isolation",

                    loreDAO.loadDiscoveries(secondPlayer)
                            .isEmpty()
            );

            boolean rejected = false;

            try {

                loreDAO.saveDiscovery(

                        firstPlayer,

                        LoreDiscovery.COUNCIL_DISCOVERED
                );

            } catch (IllegalArgumentException expected) {

                rejected = true;
            }

            verify(
                    "Derived discovery rejected",
                    rejected
            );

            // Restart the database service.

            database.shutdown();

            database.initialize();

            LoreDAO reopenedDAO =
                    new LoreDAO(database);

            Set<LoreDiscovery> savedDiscoveries =
                    reopenedDAO.loadDiscoveries(
                            firstPlayer
                    );

            verify(

                    "Discoveries survive service restart",

                    savedDiscoveries.size() == 9
            );

            verify(

                    "Architect 000 persisted",

                    savedDiscoveries.contains(
                            LoreDiscovery.PERSONNEL_000
                    )
            );

            // Reconstruct narrative progress.

            LoreProgress restoredProgress =
                    new LoreProgress();

            for (LoreDiscovery discovery :
                    LoreDiscovery.values()) {

                if (savedDiscoveries.contains(discovery)) {

                    restoredProgress.recordDiscovery(
                            discovery
                    );
                }
            }

            verify(

                    "Council discovery reconstructed",

                    restoredProgress.hasDiscovered(
                            LoreDiscovery.COUNCIL_DISCOVERED
                    )
            );

            verify(

                    "Correct restored discovery count",

                    restoredProgress.getDiscoveryCount()
                            == 10
            );

            verify(

                    "Correct chapter restored",

                    restoredProgress.getCurrentChapter()

                            == LoreChapter.CONTRADICTION
            );

            System.out.println();

            System.out.println(

                    "Restored chapter: "

                            + restoredProgress
                            .getCurrentChapter()
                            .getTitle()
            );

            System.out.println(

                    "=== ALL " + passed
                            + " TESTS PASSED ==="
            );

        } finally {

            database.shutdown();
        }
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
