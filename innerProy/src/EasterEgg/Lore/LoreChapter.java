
package EasterEgg.Lore;

/**
 * Enumerates the supported lore chapter.
 */
public enum LoreChapter {

    /** Enumeration value for undiscovered. */
    UNDISCOVERED(
            "Prologue",
            "The mystery remains concealed."
    ),

    /** Enumeration value for curiosity. */
    CURIOSITY(
            "Chapter I - Curiosity",
            "Not every clue belongs to the investigation."
    ),

    /** Enumeration value for understanding. */
    UNDERSTANDING(
            "Chapter II - Understanding",
            "Discover the minds behind the creation."
    ),

    /** Enumeration value for awareness. */
    AWARENESS(
            "Chapter III - Awareness",
            "The world has existed before."
    ),

    /** Enumeration value for contradiction. */
    CONTRADICTION(
            "Chapter IV - Contradiction",
            "Four Architects. Five identities."
    ),

    /** Enumeration value for the undefined. */
    THE_UNDEFINED(
            "Chapter V - The Undefined",
            "Not everything was intended."
    ),

    /** Enumeration value for beyond the architects. */
    BEYOND_THE_ARCHITECTS(
            "Chapter VI - Beyond the Architects",
            "Question the foundations of existence."
    ),

    /** Enumeration value for completed. */
    COMPLETED(
            "Epilogue - The Next Iteration",
            "The investigation is complete. The mystery is not."
    );

    /** Title stored as <code>String</code>. */
    private final String title;
    /** Description stored as <code>String</code>. */
    private final String description;

    /**
     * Creates a new <code>LoreChapter</code>.
     *
     * @param title title (<code>String</code>)
     * @param description description (<code>String</code>)
     */
    LoreChapter(
            String title,
            String description
    ) {

        this.title = title;
        this.description = description;
    }

    /**
     * Returns the title.
     * Reads <code>title</code>.
     *
     * @return the title
     */
    public String getTitle() {
        return title;
    }

    /**
     * Returns the description.
     * Reads <code>description</code>.
     *
     * @return the description
     */
    public String getDescription() {
        return description;
    }
}
