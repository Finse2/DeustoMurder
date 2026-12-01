
package EasterEgg.Lore;

import EasterEgg.Architect.ArchitectPersonnel;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LoreManager {


    private static final Logger LOGGER =
            Logger.getLogger(LoreManager.class.getName());

    private final LoreProgress progress;
    private final LoreRegistry registry;
    private final LoreContentLoader contentLoader;
    @FunctionalInterface
    public interface DiscoveryStore {

        void save(LoreDiscovery discovery)
                throws Exception;
    }

    private final DiscoveryStore discoveryStore;

    // =====================================================
    // CONSTRUCTORS
    // =====================================================


    public LoreManager() {

        this(
                new LoreProgress(),
                new LoreRegistry(),
                new LoreContentLoader()
        );
    }

    public LoreManager(
            LoreProgress progress,
            LoreRegistry registry,
            LoreContentLoader contentLoader
    ) {

        this(
                progress,
                registry,
                contentLoader,
                discovery -> {}
        );
    }

    public LoreManager(
            LoreProgress progress,
            LoreRegistry registry,
            LoreContentLoader contentLoader,
            DiscoveryStore discoveryStore
    ) {

        this.progress =
                Objects.requireNonNull(progress);

        this.registry =
                Objects.requireNonNull(registry);

        this.contentLoader =
                Objects.requireNonNull(contentLoader);

        this.discoveryStore =
                Objects.requireNonNull(discoveryStore);
    }


    // =====================================================
    // DISCOVERY EVENTS
    // =====================================================

    public synchronized boolean discover(
            LoreDiscovery discovery
    ) {

        Objects.requireNonNull(discovery);

        // Only external events currently implemented
        // may register discoveries through this method.

        return switch (discovery) {

            case CLASSIFIED_FILES,
                 BAKER_STREET,
                 ARCHIVE_ACCESS -> recordDiscovery(discovery);

            default -> throw new IllegalArgumentException(
                    "Discovery requires narrative validation: "
                            + discovery
            );
        };
    }


    private boolean recordDiscovery(
            LoreDiscovery discovery
    ) {

        Objects.requireNonNull(discovery);

        if (progress.hasDiscovered(discovery)) {

            return false;
        }

        // Save before modifying the in-memory state.

        try {

            discoveryStore.save(discovery);

        } catch (Exception exception) {

            LOGGER.log(
                    Level.SEVERE,
                    "Could not persist lore discovery: "
                            + discovery,
                    exception
            );

            throw new IllegalStateException(
                    "Could not save investigation progress.",
                    exception
            );
        }

        boolean added =
                progress.recordDiscovery(discovery);

        if (added) {

            LOGGER.info(
                    "[LORE] Discovery registered: "
                            + discovery
            );
        }

        return added;
    }


    public synchronized boolean hasDiscovered(
            LoreDiscovery discovery
    ) {

        return progress.hasDiscovered(discovery);
    }

    public synchronized Set<LoreDiscovery> getDiscoveries() {

        return progress.getDiscoveries();
    }

    public synchronized int getDiscoveryCount() {

        return progress.getDiscoveryCount();
    }

    public synchronized boolean hasArchiveAccess() {

        return progress.hasDiscovered(
                LoreDiscovery.ARCHIVE_ACCESS
        );
    }

    // =====================================================
    // ARCHIVE ACCESS
    // =====================================================

    public boolean isLoreCommand(String command) {

        return registry.find(command).isPresent();
    }

    public synchronized boolean canAccess(
            String command
    ) {

        return hasArchiveAccess()

                && registry.canAccess(
                command,
                progress.getDiscoveries()
        );
    }

    public synchronized String readArchive(
            String command
    ) {

        if (!hasArchiveAccess()) {

            return accessDenied();
        }

        Optional<LoreEntry> result =
                registry.find(command);

        if (result.isEmpty()) {

            return """
                    ARCHIVE RECORD NOT FOUND.
                    """;
        }

        LoreEntry entry = result.get();

        if (!canAccess(command)) {

            // Concealed records must not reveal their
            // existence before the required discoveries.

            if (entry.concealed()) {

                return """
                        PERSONNEL RECORD NOT FOUND.
                        """;
            }

            return """
                    ARCHIVE RECORD UNAVAILABLE.

                    Insufficient archive clearance.

                    Continue your investigation.
                    """;
        }

        try {

            String content = contentLoader.load(
                    entry.resourcePath()
            );

            boolean discovered =
                    recordDiscovery(entry.discovery());

            if (discovered) {

                return content
                        + "\n"
                        + createDiscoveryNotification(entry);
            }

            return content;

        } catch (IOException exception) {

            LOGGER.log(
                    Level.WARNING,
                    "Unable to retrieve lore document: "
                            + entry.resourcePath(),
                    exception
            );

            return """
                    ========================================
                    ARCHIVE RETRIEVAL FAILED
                    ========================================

                    The requested document could not
                    be recovered.

                    No discovery has been registered.

                    ========================================
                    """;
        }
    }

    // =====================================================
    // PERSONNEL RECORDS
    // =====================================================

    public synchronized String readPersonnel(
            ArchitectPersonnel architect
    ) {

        if (!hasArchiveAccess()) {

            return accessDenied();
        }

        Objects.requireNonNull(architect);

        String dossier = architect.getDossier();

        LoreDiscovery discovery = switch (architect) {

            case DAVID ->
                    LoreDiscovery.DAVID_DOSSIER;

            case ANDRADA ->
                    LoreDiscovery.ANDRADA_DOSSIER;

            case ANTAL ->
                    LoreDiscovery.ANTAL_DOSSIER;

            case LUKA ->
                    LoreDiscovery.LUKA_DOSSIER;
        };

        boolean councilPreviouslyDiscovered =
                progress.hasDiscovered(
                        LoreDiscovery.COUNCIL_DISCOVERED
                );

        boolean newDiscovery =
                recordDiscovery(discovery);

        if (newDiscovery) {

            dossier += """

                    ----------------------------------------
                    PERSONNEL RECORD VERIFIED

                    FOUNDING PERSONNEL REVIEWED: %d / 4

                    ----------------------------------------
                    """.formatted(
                    progress.getDossierCount()
            );
        }

        if (!councilPreviouslyDiscovered

                && progress.hasDiscovered(
                LoreDiscovery.COUNCIL_DISCOVERED
        )) {

            LOGGER.info(
                    "[LORE] Council discovered."
            );

            dossier += """

                    ========================================
                    COUNCIL PERSONNEL REVIEW COMPLETE
                    ========================================

                    FOUNDING ARCHITECTS VERIFIED: 4

                    Additional archive clearance granted.

                    You now have access to the original
                    construction records of the creation.

                    NEW RECORD AVAILABLE:

                    GENESIS

                    ========================================
                    """;
        }

        return dossier;
    }

    // =====================================================
    // PROGRESSION
    // =====================================================

    public synchronized LoreChapter getCurrentChapter() {

        return progress.getCurrentChapter();
    }

    public synchronized int getDossierCount() {

        return progress.getDossierCount();
    }

    public synchronized boolean isCompleted() {

        return progress.isCompleted();
    }

    public synchronized Optional<LoreEnding> getEnding() {

        return progress.getEnding();
    }

    // =====================================================
    // AVAILABLE ARCHIVE COMMANDS
    // =====================================================

    public synchronized List<String>
    getAvailableArchiveCommands() {

        if (!hasArchiveAccess()) {

            return List.of();
        }

        return registry.getAvailableCommands(
                progress.getDiscoveries()
        );
    }

    // =====================================================
    // PROGRESS REPORT
    // =====================================================

    public synchronized String getProgressReport() {

        if (!hasArchiveAccess()) {

            return accessDenied();
        }

        LoreChapter chapter =
                progress.getCurrentChapter();

        return """

                ========================================
                INVESTIGATION PROGRESS
                ========================================

                CURRENT CHAPTER:

                %s

                %s

                FOUNDING PERSONNEL REVIEWED: %d / 4

                RECORDED DISCOVERIES: %d

                ARCHIVE CLEARANCE: READ ONLY

                ========================================
                """.formatted(

                chapter.getTitle(),

                chapter.getDescription(),

                progress.getDossierCount(),

                progress.getDiscoveryCount()
        );
    }

    // =====================================================
    // NOTIFICATIONS
    // =====================================================

    private String createDiscoveryNotification(
            LoreEntry entry
    ) {

        return """

                ========================================
                NEW ARCHIVE RECORD DISCOVERED
                ========================================

                %s

                CURRENT CHAPTER:

                %s

                ========================================
                """.formatted(

                entry.title(),

                progress.getCurrentChapter().getTitle()
        );
    }

    private static String accessDenied() {

        return """
                ACCESS DENIED.

                Archive authentication required.
                """;
    }

    public static LoreManager restore(
            Set<LoreDiscovery> savedDiscoveries,
            DiscoveryStore discoveryStore
    ) {

        Objects.requireNonNull(savedDiscoveries);

        LoreProgress progress = new LoreProgress();

        for (LoreDiscovery discovery :
                LoreDiscovery.values()) {

            if (savedDiscoveries.contains(discovery)) {

                progress.recordDiscovery(discovery);
            }
        }

        return new LoreManager(

                progress,

                new LoreRegistry(),

                new LoreContentLoader(),

                discoveryStore
        );
    }
}
