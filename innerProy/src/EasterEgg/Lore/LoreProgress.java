
package EasterEgg.Lore;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Represents the lore progress.
 */
public final class LoreProgress {

    /** Council dossiers stored as <code>Set&lt;LoreDiscovery&gt;</code>. */
    private static final Set<LoreDiscovery> COUNCIL_DOSSIERS =
            Set.of(
                    LoreDiscovery.DAVID_DOSSIER,
                    LoreDiscovery.ANDRADA_DOSSIER,
                    LoreDiscovery.ANTAL_DOSSIER,
                    LoreDiscovery.LUKA_DOSSIER
            );

    /** Discoveries stored as <code>EnumSet&lt;LoreDiscovery&gt;</code>. */
    private final EnumSet<LoreDiscovery> discoveries =
            EnumSet.noneOf(LoreDiscovery.class);

    /** Ending stored as <code>LoreEnding</code>. */
    private LoreEnding ending;

    // =====================================================
    // DISCOVERY MANAGEMENT
    // =====================================================

    /**
     * Records the discovery.
     * Execution is synchronized on the method's monitor.
     *
     * @param discovery discovery (<code>LoreDiscovery</code>)
     * @return the result of the check
     */
    public synchronized boolean recordDiscovery(
            LoreDiscovery discovery
    ) {

        Objects.requireNonNull(discovery);

        if (discovery == LoreDiscovery.COUNCIL_DISCOVERED
                || discovery == LoreDiscovery.FINAL_DECISION) {

            throw new IllegalArgumentException(
                    "This discovery is derived from progress."
            );
        }

        if (discovery == LoreDiscovery.FINAL_TRANSMISSION
                && ending == null) {

            throw new IllegalStateException(
                    "Choose an ending before completing the story."
            );
        }

        boolean added = discoveries.add(discovery);

        if (discoveries.containsAll(COUNCIL_DOSSIERS)) {

            discoveries.add(
                    LoreDiscovery.COUNCIL_DISCOVERED
            );
        }

        return added;
    }

    /**
     * Reports whether the discovered is present.
     * Delegates to <code>discoveries.contains</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param discovery discovery (<code>LoreDiscovery</code>)
     * @return whether the discovered is present
     */
    public synchronized boolean hasDiscovered(
            LoreDiscovery discovery
    ) {

        return discoveries.contains(discovery);
    }

    /**
     * Returns the discoveries.
     * Delegates to <code>Set.copyOf</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the discoveries
     */
    public synchronized Set<LoreDiscovery> getDiscoveries() {

        return Set.copyOf(discoveries);
    }

    /**
     * Returns the discovery count.
     * Delegates to <code>discoveries.size</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the discovery count
     */
    public synchronized int getDiscoveryCount() {

        return discoveries.size();
    }

    /**
     * Returns the dossier count.
     * Execution is synchronized on the method's monitor.
     *
     * @return the dossier count
     */
    public synchronized int getDossierCount() {

        return (int) COUNCIL_DOSSIERS.stream()

                .filter(discoveries::contains)

                .count();
    }

    // =====================================================
    // ENDING MANAGEMENT
    // =====================================================

    /**
     * Returns the ending.
     * Delegates to <code>Optional.ofNullable</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the ending
     */
    public synchronized Optional<LoreEnding> getEnding() {

        return Optional.ofNullable(ending);
    }

    /**
     * Returns the result of the choose ending operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param choice choice (<code>LoreEnding</code>)
     * @return the result of the check
     */
    public synchronized boolean chooseEnding(
            LoreEnding choice
    ) {

        Objects.requireNonNull(choice);

        if (!discoveries.contains(
                LoreDiscovery.ORIGINAL_PROTOCOL
        )) {

            throw new IllegalStateException(
                    "The original protocol has not been discovered."
            );
        }

        if (ending == choice) {

            return false;
        }

        if (ending != null) {

            throw new IllegalStateException(
                    "An ending has already been selected."
            );
        }

        ending = choice;

        discoveries.add(
                LoreDiscovery.FINAL_DECISION
        );

        return true;
    }

    /**
     * Reports whether completed applies.
     * Delegates to <code>discoveries.contains</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether completed applies
     */
    public synchronized boolean isCompleted() {

        return discoveries.contains(
                LoreDiscovery.FINAL_TRANSMISSION
        );
    }

    // =====================================================
    // CHAPTER PROGRESSION
    // =====================================================

    /**
     * Returns the current chapter.
     * Execution is synchronized on the method's monitor.
     *
     * @return the current chapter
     */
    public synchronized LoreChapter getCurrentChapter() {

        if (isCompleted()) {

            return LoreChapter.COMPLETED;
        }

        if (discoveries.contains(
                LoreDiscovery.ORIGINAL_PROTOCOL
        )) {

            return LoreChapter.BEYOND_THE_ARCHITECTS;
        }

        if (discoveries.contains(
                LoreDiscovery.UNDEFINED
        )) {

            return LoreChapter.THE_UNDEFINED;
        }

        if (discoveries.contains(
                LoreDiscovery.PERSONNEL_000
        )) {

            return LoreChapter.CONTRADICTION;
        }

        if (discoveries.contains(
                LoreDiscovery.GENESIS
        )) {

            return LoreChapter.AWARENESS;
        }

        if (discoveries.contains(
                LoreDiscovery.ARCHIVE_ACCESS
        )) {

            return LoreChapter.UNDERSTANDING;
        }

        if (discoveries.contains(
                LoreDiscovery.CLASSIFIED_FILES
        ) || discoveries.contains(
                LoreDiscovery.BAKER_STREET
        )) {

            return LoreChapter.CURIOSITY;
        }

        return LoreChapter.UNDISCOVERED;
    }
}
