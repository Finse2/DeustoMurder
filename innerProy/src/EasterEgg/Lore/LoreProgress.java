
package EasterEgg.Lore;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class LoreProgress {

    private static final Set<LoreDiscovery> COUNCIL_DOSSIERS =
            Set.of(
                    LoreDiscovery.DAVID_DOSSIER,
                    LoreDiscovery.ANDRADA_DOSSIER,
                    LoreDiscovery.ANTAL_DOSSIER,
                    LoreDiscovery.LUKA_DOSSIER
            );

    private final EnumSet<LoreDiscovery> discoveries =
            EnumSet.noneOf(LoreDiscovery.class);

    private LoreEnding ending;

    // =====================================================
    // DISCOVERY MANAGEMENT
    // =====================================================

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

    public synchronized boolean hasDiscovered(
            LoreDiscovery discovery
    ) {

        return discoveries.contains(discovery);
    }

    public synchronized Set<LoreDiscovery> getDiscoveries() {

        return Set.copyOf(discoveries);
    }

    public synchronized int getDiscoveryCount() {

        return discoveries.size();
    }

    public synchronized int getDossierCount() {

        return (int) COUNCIL_DOSSIERS.stream()

                .filter(discoveries::contains)

                .count();
    }

    // =====================================================
    // ENDING MANAGEMENT
    // =====================================================

    public synchronized Optional<LoreEnding> getEnding() {

        return Optional.ofNullable(ending);
    }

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

    public synchronized boolean isCompleted() {

        return discoveries.contains(
                LoreDiscovery.FINAL_TRANSMISSION
        );
    }

    // =====================================================
    // CHAPTER PROGRESSION
    // =====================================================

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
