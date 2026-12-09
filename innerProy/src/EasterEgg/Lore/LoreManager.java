
package EasterEgg.Lore;

import EasterEgg.Architect.ArchitectPersonnel;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Represents the lore manager.
 */
public final class LoreManager {


    /** Logger stored as <code>Logger</code>. */
    private static final Logger LOGGER =
            Logger.getLogger(LoreManager.class.getName());

    /** Progress stored as <code>LoreProgress</code>. */
    private final LoreProgress progress;
    /** Registry stored as <code>LoreRegistry</code>. */
    private final LoreRegistry registry;
    /** Content loader stored as <code>LoreContentLoader</code>. */
    private final LoreContentLoader contentLoader;
    /**
     * Defines the contract for discovery store.
     */
    @FunctionalInterface
    public interface DiscoveryStore {

        /**
         * Saves the value or state handled by this method.
         *
         * @param discovery discovery (<code>LoreDiscovery</code>)
         * @throws Exception if the operation reports this exception
         */
        void save(LoreDiscovery discovery)
                throws Exception;
    }

    /** Discovery store stored as <code>DiscoveryStore</code>. */
    private final DiscoveryStore discoveryStore;

    // =====================================================
    // CONSTRUCTORS
    // =====================================================


    /**
     * Creates a new <code>LoreManager</code>.
     */
    public LoreManager() {

        this(
                new LoreProgress(),
                new LoreRegistry(),
                new LoreContentLoader()
        );
    }

    /**
     * Creates a new <code>LoreManager</code>.
     *
     * @param progress progress (<code>LoreProgress</code>)
     * @param registry registry (<code>LoreRegistry</code>)
     * @param contentLoader content loader (<code>LoreContentLoader</code>)
     */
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

    /**
     * Creates a new <code>LoreManager</code>.
     *
     * @param progress progress (<code>LoreProgress</code>)
     * @param registry registry (<code>LoreRegistry</code>)
     * @param contentLoader content loader (<code>LoreContentLoader</code>)
     * @param discoveryStore discovery store (<code>DiscoveryStore</code>)
     */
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

    /**
     * Returns the result of the discover operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param discovery discovery (<code>LoreDiscovery</code>)
     * @return the result of the check
     */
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


    /**
     * Records the discovery.
     *
     * @param discovery discovery (<code>LoreDiscovery</code>)
     * @return the result of the check
     */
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


    /**
     * Reports whether the discovered is present.
     * Delegates to <code>progress.hasDiscovered</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param discovery discovery (<code>LoreDiscovery</code>)
     * @return whether the discovered is present
     */
    public synchronized boolean hasDiscovered(
            LoreDiscovery discovery
    ) {

        return progress.hasDiscovered(discovery);
    }

    /**
     * Returns the discoveries.
     * Delegates to <code>progress.getDiscoveries</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the discoveries
     */
    public synchronized Set<LoreDiscovery> getDiscoveries() {

        return progress.getDiscoveries();
    }

    /**
     * Returns the discovery count.
     * Delegates to <code>progress.getDiscoveryCount</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the discovery count
     */
    public synchronized int getDiscoveryCount() {

        return progress.getDiscoveryCount();
    }

    /**
     * Reports whether the archive access is present.
     * Delegates to <code>progress.hasDiscovered</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether the archive access is present
     */
    public synchronized boolean hasArchiveAccess() {

        return progress.hasDiscovered(
                LoreDiscovery.ARCHIVE_ACCESS
        );
    }

    // =====================================================
    // ARCHIVE ACCESS
    // =====================================================

    /**
     * Reports whether lore command applies.
     *
     * @param command command (<code>String</code>)
     * @return whether lore command applies
     */
    public boolean isLoreCommand(String command) {

        return registry.find(command).isPresent();
    }

    /**
     * Checks whether this object can access.
     * Execution is synchronized on the method's monitor.
     *
     * @param command command (<code>String</code>)
     * @return whether the requested access operation is possible
     */
    public synchronized boolean canAccess(
            String command
    ) {

        return hasArchiveAccess()

                && registry.canAccess(
                command,
                progress.getDiscoveries()
        );
    }

    /**
     * Reads the archive.
     * Execution is synchronized on the method's monitor.
     *
     * @param command command (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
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

    /**
     * Reads the personnel.
     * Execution is synchronized on the method's monitor.
     *
     * @param architect architect (<code>ArchitectPersonnel</code>)
     * @return the resulting <code>String</code> value
     */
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

    /**
     * Returns the current chapter.
     * Delegates to <code>progress.getCurrentChapter</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the current chapter
     */
    public synchronized LoreChapter getCurrentChapter() {

        return progress.getCurrentChapter();
    }

    /**
     * Returns the dossier count.
     * Delegates to <code>progress.getDossierCount</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the dossier count
     */
    public synchronized int getDossierCount() {

        return progress.getDossierCount();
    }

    /**
     * Reports whether completed applies.
     * Delegates to <code>progress.isCompleted</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether completed applies
     */
    public synchronized boolean isCompleted() {

        return progress.isCompleted();
    }

    /**
     * Returns the ending.
     * Delegates to <code>progress.getEnding</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the ending
     */
    public synchronized Optional<LoreEnding> getEnding() {

        return progress.getEnding();
    }

    // =====================================================
    // AVAILABLE ARCHIVE COMMANDS
    // =====================================================

    /**
     * Returns the available archive commands.
     * Execution is synchronized on the method's monitor.
     *
     * @return the available archive commands
     */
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

    /**
     * Returns the progress report.
     * Execution is synchronized on the method's monitor.
     *
     * @return the progress report
     */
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

    /**
     * Creates the discovery notification.
     *
     * @param entry entry (<code>LoreEntry</code>)
     * @return the resulting <code>String</code> value
     */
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

    /**
     * Returns the result of the access denied operation.
     *
     * @return the resulting <code>String</code> value
     */
    private static String accessDenied() {

        return """
                ACCESS DENIED.

                Archive authentication required.
                """;
    }

    /**
     * Restores the value or state handled by this method.
     *
     * @param savedDiscoveries saved discoveries (<code>Set&lt;LoreDiscovery&gt;</code>)
     * @param discoveryStore discovery store (<code>DiscoveryStore</code>)
     * @return the resulting <code>LoreManager</code> value
     */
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
