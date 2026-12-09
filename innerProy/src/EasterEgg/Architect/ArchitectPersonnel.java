
package EasterEgg.Architect;

import java.util.List;
import java.util.Locale;

/**
 * Enumerates the supported architect personnel.
 */
public enum ArchitectPersonnel {

    /** Enumeration value for david. */
    DAVID(
            "001",
            "David",
            "Architect of Logic",
            """
            Every world requires rules.
            Without logic, there is only chaos.
            """,
            List.of(
                    "Game logic",
                    "Backend development",
                    "Match functionality"
            ),
            "CLASSIFIED"
    ),

    /** Enumeration value for andrada. */
    ANDRADA(
            "002",
            "Andrada",
            "Architect of Connections",
            """
            A world without inhabitants
            is merely an empty structure.
            """,
            List.of(
                    "Multiplayer lobby",
                    "Player experience"
            ),
            "CLASSIFIED"
    ),

    /** Enumeration value for antal. */
    ANTAL(
            "003",
            "Antal",
            "Architect of Space",
            """
            Every investigation needs a world
            in which its mysteries can unfold.
            """,
            List.of(
                    "Game board",
                    "Graphical interface components"
            ),
            "CLASSIFIED"
    ),

    /** Enumeration value for luka. */
    LUKA(
            "004",
            "Luka",
            "Architect of Systems",
            """
            Behind every machine lies a mind
            that refused to accept it as a black box.
            """,
            List.of(
                    "Main application interface",
                    "Visual board representation",
                    "Multiplayer infrastructure",
                    "Database integration",
                    "Profile statistics",
                    "Achievement systems",
                    "Hidden terminal architecture"
            ),
            """
            From a single logic gate to a processor.
            From a single instruction to a program.
            From a few lines of code to an entire world.

            Complexity is not something to fear.

            It is something to explore.

            Never stop questioning.
            Never stop learning.
            Never stop building.

                                     - Finse
            """
    );

    /** Identification stored as <code>String</code>. */
    private final String identification;
    /** Name stored as <code>String</code>. */
    private final String name;
    /** Title stored as <code>String</code>. */
    private final String title;
    /** Philosophy stored as <code>String</code>. */
    private final String philosophy;
    /** Responsibilities stored as <code>List&lt;String&gt;</code>. */
    private final List<String> responsibilities;
    /** Personal transmission stored as <code>String</code>. */
    private final String personalTransmission;

    /**
     * Creates a new <code>ArchitectPersonnel</code>.
     *
     * @param identification identification (<code>String</code>)
     * @param name name (<code>String</code>)
     * @param title title (<code>String</code>)
     * @param philosophy philosophy (<code>String</code>)
     * @param responsibilities responsibilities (<code>List&lt;String&gt;</code>)
     * @param personalTransmission personal transmission (<code>String</code>)
     */
    ArchitectPersonnel(
            String identification,
            String name,
            String title,
            String philosophy,
            List<String> responsibilities,
            String personalTransmission
    ) {

        this.identification = identification;
        this.name = name;
        this.title = title;
        this.philosophy = philosophy;

        this.responsibilities =
                List.copyOf(responsibilities);

        this.personalTransmission =
                personalTransmission;
    }

    /**
     * Returns the identification.
     * Reads <code>identification</code>.
     *
     * @return the identification
     */
    public String getIdentification() {
        return identification;
    }

    /**
     * Returns the name.
     * Reads <code>name</code>.
     *
     * @return the name
     */
    public String getName() {
        return name;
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
     * Returns the dossier.
     *
     * @return the dossier
     */
    public String getDossier() {

        StringBuilder report = new StringBuilder();

        report.append("""

                ============================================
                CLASSIFIED PERSONNEL RECORD
                ============================================

                """);

        report.append("FILE NUMBER: ")
                .append(identification)
                .append("\n");

        report.append("NAME: ")
                .append(name)
                .append("\n");

        report.append("DESIGNATION: ")
                .append(title.toUpperCase(Locale.ROOT))
                .append("\n");

        report.append("AFFILIATION: COUNCIL OF ARCHITECTS\n");

        report.append("STATUS: FOUNDING MEMBER\n");

        report.append("""

                --------------------------------------------
                ARCHITECTURAL PHILOSOPHY
                --------------------------------------------

                """);

        report.append(philosophy);

        report.append("""

                --------------------------------------------
                DEVELOPMENT RESPONSIBILITIES
                --------------------------------------------

                """);

        for (String responsibility : responsibilities) {

            report.append("- ")
                    .append(responsibility)
                    .append("\n");
        }

        report.append("""

                --------------------------------------------
                PERSONAL TRANSMISSION
                --------------------------------------------

                """);

        report.append(personalTransmission);

        report.append("""

                ============================================
                END OF PERSONNEL RECORD
                ============================================
                """);

        return report.toString();
    }

    /**
     * Finds the value or state handled by this method.
     *
     * @param input input (<code>String</code>)
     * @return the resulting <code>ArchitectPersonnel</code> value
     */
    public static ArchitectPersonnel find(String input) {

        if (input == null || input.isBlank()) {
            return null;
        }

        String normalized = input.trim();

        for (ArchitectPersonnel architect : values()) {

            if (architect.name.equalsIgnoreCase(normalized)
                    || architect.identification.equals(normalized)
                    || architect.name().equalsIgnoreCase(normalized)) {

                return architect;
            }
        }

        return null;
    }

    /**
     * Returns the council report.
     *
     * @return the council report
     */
    public static String getCouncilReport() {

        StringBuilder report = new StringBuilder("""

                ============================================
                THE COUNCIL OF ARCHITECTS
                ============================================

                FOUR MINDS.
                ONE CREATION.

                The world you inhabit was not discovered.
                It was constructed.

                --------------------------------------------

                """);

        for (ArchitectPersonnel architect : values()) {

            report.append("FILE ")
                    .append(architect.identification)
                    .append("\n");

            report.append(architect.name.toUpperCase(Locale.ROOT))
                    .append("\n");

            report.append(architect.title)
                    .append("\n\n");

            report.append(architect.philosophy)
                    .append("\n");

            report.append(
                    "--------------------------------------------\n\n"
            );
        }

        report.append("""
                To access an individual personnel record:

                ARCHITECT DAVID
                ARCHITECT ANDRADA
                ARCHITECT ANTAL
                ARCHITECT LUKA

                Alternatively, use the file number.

                Example: ARCHITECT 004

                ============================================
                AUTHORS OF THE WORLD YOU INHABIT.
                ============================================
                """);

        return report.toString();
    }
}
