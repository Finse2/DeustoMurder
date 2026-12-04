
package EasterEgg.Architect;

import java.util.List;
import java.util.Locale;

public enum ArchitectPersonnel {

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

    private final String identification;
    private final String name;
    private final String title;
    private final String philosophy;
    private final List<String> responsibilities;
    private final String personalTransmission;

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

    public String getIdentification() {
        return identification;
    }

    public String getName() {
        return name;
    }

    public String getTitle() {
        return title;
    }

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
