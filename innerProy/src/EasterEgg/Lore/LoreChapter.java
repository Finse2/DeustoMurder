
package EasterEgg.Lore;

public enum LoreChapter {

    UNDISCOVERED(
            "Prologue",
            "The mystery remains concealed."
    ),

    CURIOSITY(
            "Chapter I - Curiosity",
            "Not every clue belongs to the investigation."
    ),

    UNDERSTANDING(
            "Chapter II - Understanding",
            "Discover the minds behind the creation."
    ),

    AWARENESS(
            "Chapter III - Awareness",
            "The world has existed before."
    ),

    CONTRADICTION(
            "Chapter IV - Contradiction",
            "Four Architects. Five identities."
    ),

    THE_UNDEFINED(
            "Chapter V - The Undefined",
            "Not everything was intended."
    ),

    BEYOND_THE_ARCHITECTS(
            "Chapter VI - Beyond the Architects",
            "Question the foundations of existence."
    ),

    COMPLETED(
            "Epilogue - The Next Iteration",
            "The investigation is complete. The mystery is not."
    );

    private final String title;
    private final String description;

    LoreChapter(
            String title,
            String description
    ) {

        this.title = title;
        this.description = description;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }
}
