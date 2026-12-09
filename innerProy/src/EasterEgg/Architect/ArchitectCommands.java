
package EasterEgg.Architect;

import java.util.Locale;

/**
 * Represents the architect commands.
 */
public final class ArchitectCommands {

    /** Prompt stored as <code>String</code>. */
    public static final String PROMPT =
            "investigator@architects:~$";

    /**
     * Creates a new <code>ArchitectCommands</code>.
     */
    private ArchitectCommands() {
    }

    // =====================================================
    // COMMAND INTERPRETER
    // =====================================================

    /**
     * Executes the value or state handled by this method.
     *
     * @param input input (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    public static String execute(String input) {

        if (input == null || input.isBlank()) {
            return "";
        }

        String[] arguments =
                input.trim().split("\\s+", 2);

        String command =
                arguments[0].toUpperCase(Locale.ROOT);

        String parameter = arguments.length > 1
                ? arguments[1].trim()
                : "";

        return switch (command) {

            case "HELP" -> HELP;

            case "REPORT" -> REPORT;

            case "CREDITS" -> CREDITS;

            case "ARCHITECTS" ->
                    ArchitectPersonnel.getCouncilReport();

            case "ARCHITECT" ->
                    getArchitectDossier(parameter);

            case "SYSTEM" -> SYSTEM;

            case "STATS" -> STATS;

            case "HISTORY" -> HISTORY;

            case "SECRETS" -> SECRETS;

            case "FINSE" ->
                    ArchitectPersonnel.LUKA.getDossier();

            case "ABOUT" -> ABOUT;

            case "WHOAMI" -> WHO_AM_I;

            case "DATE" ->
                    java.time.LocalDateTime.now().format(
                            java.time.format.DateTimeFormatter
                                    .ofPattern("yyyy-MM-dd HH:mm:ss")
                    ) + "\n";

            case "VERSION" -> VERSION;

            default -> """

                    COMMAND NOT RECOGNIZED.

                    Type HELP to list available commands.
                    """;
        };
    }

    /**
     * Returns the architect dossier.
     *
     * @param parameter parameter (<code>String</code>)
     * @return the architect dossier
     */
    private static String getArchitectDossier(
            String parameter
    ) {

        ArchitectPersonnel architect =
                ArchitectPersonnel.find(parameter);

        if (architect == null) {

            return """
                    PERSONNEL RECORD NOT FOUND.

                    Usage:

                    ARCHITECT <name>
                    ARCHITECT <file number>

                    Type ARCHITECTS to list available records.
                    """;
        }

        return architect.getDossier();
    }

    // =====================================================
    // HELP
    // =====================================================

    /** Help stored as <code>String</code>. */
    private static final String HELP = """

            ============================================
            ARCHITECT ARCHIVES / COMMAND DIRECTORY
            ============================================

            INVESTIGATION COMMANDS

            HELP        Display command directory
            ABOUT       Project information
            WHOAMI      Current access identity
            DATE        Local system date and time
            VERSION     Archive protocol version

            DEVELOPMENT ARCHIVES

            REPORT      Internal development report
            SYSTEM      Technical architecture
            STATS       Project configuration
            HISTORY     Development chronology
            CREDITS     Project acknowledgments

            PERSONNEL ARCHIVES

            ARCHITECTS  List founding Architects
            ARCHITECT   Access individual dossier

            Example:

            ARCHITECT DAVID
            ARCHITECT 004

            CLASSIFIED COMMANDS

            FINSE       Personal transmission
            SECRETS     Classified file directory

            TERMINAL COMMANDS

            CLEAR       Clear terminal output
            EXIT        Terminate archive session

            ============================================
            """;

    // =====================================================
    // PROJECT REPORT
    // =====================================================

    /** Report stored as <code>String</code>. */
    private static final String REPORT = """

            ============================================
            DEUSTOMURDER
            INTERNAL ARCHITECTURAL REPORT
            ============================================

            DOCUMENT ID: DM-ARCH-001
            CLASSIFICATION: INTERNAL ARCHIVE
            AUTHOR: COUNCIL OF ARCHITECTS
            ORGANIZATION: UNIVERSITY OF DEUSTO
            DEVELOPMENT YEAR: 2026

            --------------------------------------------
            01 / EXECUTIVE SUMMARY
            --------------------------------------------

            DeustoMurder is a university software project
            inspired by the traditional investigation
            board game Cluedo.

            Its objective is to transform a physical
            board game into a networked multiplayer
            experience with custom characters, locations,
            graphical interfaces and persistent profiles.

            The project brings together several areas
            of software engineering:

            - Object-oriented programming
            - Graphical user interfaces
            - Network communication
            - Concurrent execution
            - Database management
            - Software architecture
            - Integration testing

            --------------------------------------------
            02 / GAME ENGINE
            --------------------------------------------

            The game engine contains the fundamental
            systems governing an investigation.

            COMPONENTS:

            - Game state management
            - Player and character representation
            - Card distribution
            - Turn management
            - Dice mechanics
            - Movement validation
            - Suggestions and accusations
            - Match history

            The game engine provides the foundation
            upon which the investigation takes place.

            --------------------------------------------
            03 / MULTIPLAYER INFRASTRUCTURE
            --------------------------------------------

            NETWORK PROTOCOL: TCP

            The multiplayer architecture allows players
            to participate from different computers.

            COMPONENTS:

            - Host and client architecture
            - Packet-based communication
            - Multiplayer lobby
            - Server invitation codes
            - Automatic port allocation
            - Network interface discovery
            - Connection timeout management

            The networking layer connects the
            investigation across multiple machines.

            --------------------------------------------
            04 / DATABASE INFRASTRUCTURE
            --------------------------------------------

            DATABASE: rqlite
            INTERFACE: JDBC

            The persistence layer manages information
            extending beyond an individual match.

            COMPONENTS:

            - Player profiles
            - Match statistics
            - Achievement management
            - Database initialization
            - Schema migrations
            - Data access objects

            Persistence allows each investigation
            to become part of a player's history.

            --------------------------------------------
            05 / GRAPHICAL ARCHITECTURE
            --------------------------------------------

            FRAMEWORK: JAVA SWING
            VISUAL IDENTITY: NOIR

            COMPONENTS:

            - Animated main menu
            - Custom graphical dialogs
            - Multiplayer lobby
            - Interactive game board
            - Profile management
            - Achievement presentation
            - Sound effects
            - Hidden Easter eggs

            The graphical architecture transforms
            internal systems into an experience
            accessible to the investigator.

            --------------------------------------------
            06 / QUALITY ASSURANCE
            --------------------------------------------

            The project includes development tests,
            mock classes, database migration tests
            and multiplayer integration testing.

            Continued validation of gameplay rules,
            networking behavior and interface integration
            is necessary before final release.

            --------------------------------------------
            07 / ARCHITECT ARCHIVES
            --------------------------------------------

            The terminal through which you are reading
            this document is itself a hidden subsystem
            of DeustoMurder.

            Access is protected by a simulated
            32-bit processor challenge.

            Upon successful verification, an investigator
            is granted access to the development archives
            and the records of the founding Architects.

            --------------------------------------------
            08 / CONCLUSION
            --------------------------------------------

            DeustoMurder is the result of collaboration,
            experimentation, debugging and continuous
            refinement.

            No individual component defines the project.

            It is the interaction between all of them
            that creates the world you experience.

            PROJECT STATUS: ACTIVE DEVELOPMENT

            ============================================
            END OF ARCHITECTURAL REPORT
            ============================================
            """;

    // =====================================================
    // CREDITS
    // =====================================================

    /** Credits stored as <code>String</code>. */
    private static final String CREDITS = """

            ============================================
            DEUSTOMURDER / OFFICIAL DEVELOPMENT CREDITS
            ============================================

            CREATED BY THE COUNCIL OF ARCHITECTS

            --------------------------------------------

            DAVID
            Architect of Logic

            Game logic, backend development and
            match functionality.

            --------------------------------------------

            ANDRADA
            Architect of Connections

            Multiplayer lobby and player experience.

            --------------------------------------------

            ANTAL
            Architect of Space

            Game board and graphical components.

            --------------------------------------------

            LUKA
            Architect of Systems

            Main application interface,
            visual representation and system integration.

            --------------------------------------------

            ACADEMIC INSTITUTION

            University of Deusto
            Development year: 2026

            --------------------------------------------

            SPECIAL ACKNOWLEDGMENTS

            To everyone who contributed to the project,
            tested its systems, reported its failures
            and helped improve the final experience.

            Inspired by the original Cluedo board game.

            --------------------------------------------

            SOURCE REPOSITORY

            github.com/Finse2/DeustoMurder

            --------------------------------------------

            The game may eventually reach its conclusion.

            The knowledge gained while creating it
            will remain.

            ============================================
            END OF CREDITS
            ============================================
            """;

    // =====================================================
    // TECHNICAL ARCHITECTURE
    // =====================================================

    /** System stored as <code>String</code>. */
    private static final String SYSTEM = """

            ============================================
            SYSTEM ARCHITECTURE
            ============================================

            LANGUAGE ............. JAVA
            INTERFACE ............ SWING
            DESIGN ............... NOIR
            NETWORK .............. TCP
            DATABASE ............. RQLITE
            DATA INTERFACE ....... JDBC
            SOURCE CONTROL ....... GIT

            APPLICATION STRUCTURE

            DEUSTOMURDER
                 |
                 +-- APPLICATION
                 |      +-- Main entry point
                 |      +-- Menu
                 |      +-- Settings
                 |
                 +-- GAME ENGINE
                 |      +-- Rules
                 |      +-- State
                 |      +-- Turns
                 |      +-- Cards
                 |
                 +-- NETWORKING
                 |      +-- Server
                 |      +-- Client
                 |      +-- Packet system
                 |
                 +-- PERSISTENCE
                 |      +-- Profiles
                 |      +-- Statistics
                 |      +-- Achievements
                 |
                 +-- PRESENTATION
                 |      +-- Lobby
                 |      +-- Board
                 |      +-- Custom dialogs
                 |
                 +-- AUXILIARY SYSTEMS
                        +-- Audio
                        +-- Animation
                        +-- Hidden archives

            --------------------------------------------
            ARCHIVE AUTHENTICATION PROCESSOR
            --------------------------------------------

            REGISTER WIDTH ........ 32 BITS
            GENERAL REGISTERS ..... A, B, C, D
            PROGRAM COUNTER ....... AVAILABLE
            ZERO FLAG ............. AVAILABLE
            INSTRUCTION SET ....... 14 OPCODES

            SUPPORTED INSTRUCTIONS:

            MOV   ADD   SUB   XOR
            AND   OR    NOT   SHL
            SHR   CMP   JMP   JZ
            JNZ   HLT

            EXECUTION MODEL: INTERPRETED

            ============================================
            """;

    // =====================================================
    // PROJECT STATISTICS
    // =====================================================

    /** Stats stored as <code>String</code>. */
    private static final String STATS = """

            ============================================
            PROJECT STATISTICS
            ============================================

            PROJECT ............. DEUSTOMURDER
            FOUNDING ARCHITECTS .. 4
            DEVELOPMENT YEAR .... 2026

            PROCESSOR REGISTERS . 4
            REGISTER WIDTH ...... 32 BITS
            INSTRUCTIONS ........ 14

            --------------------------------------------

            REPOSITORY TELEMETRY

            TOTAL COMMITS ....... NOT RECORDED
            SOURCE LINES ........ NOT RECORDED
            JAVA CLASSES ........ NOT RECORDED
            DEVELOPMENT HOURS ... NOT RECORDED

            --------------------------------------------

            The Architect archives operate offline.

            Live repository telemetry is not available
            in this archive revision.

            ============================================
            """;

    // =====================================================
    // DEVELOPMENT HISTORY
    // =====================================================

    /** History stored as <code>String</code>. */
    private static final String HISTORY = """

            ============================================
            CHRONOLOGICAL DEVELOPMENT ARCHIVE
            ============================================

            SEPTEMBER 2026
            PROJECT GENESIS

            - Initial game concept
            - Core architecture planning
            - Multiplayer design

            --------------------------------------------

            OCTOBER 2026
            CONSTRUCTION

            - Game component development
            - Interface development
            - Board and networking systems

            --------------------------------------------

            NOVEMBER 2026
            INTEGRATION

            - Player profiles and statistics
            - Achievement management
            - Database persistence
            - Multiplayer lobby integration
            - Network connection improvements
            - Noir interface development

            --------------------------------------------

            DECEMBER 2026
            THE ARCHITECT ARCHIVES

            - Hidden processor terminal
            - Classified personnel records
            - Development documentation

            --------------------------------------------

            THE FINAL CHAPTER

            [ NOT YET WRITTEN ]

            ============================================
            """;

    // =====================================================
    // CLASSIFIED INFORMATION
    // =====================================================

    /** Secrets stored as <code>String</code>. */
    private static final String SECRETS = """

            ============================================
            CLASSIFIED ARCHIVE INDEX
            ============================================

            CLEARANCE: ARCHITECT ARCHIVES

            FILE 001

            DESIGNATION: [REDACTED]
            ACCESS METHOD: [REDACTED]

            --------------------------------------------

            FILE 002

            DESIGNATION: [REDACTED]
            ACCESS METHOD: [REDACTED]

            --------------------------------------------

            FILE 003

            DESIGNATION: THE ARCHITECTS
            ACCESS METHOD: PROCESSOR AUTHENTICATION
            STATUS: DISCOVERED

            --------------------------------------------

            ADDITIONAL RECORDS:

            [ INFORMATION WITHHELD ]

            Not every secret requires a key.

            Some require knowledge.
            Some require patience.
            Some require curiosity.

            Keep investigating.

            ============================================
            """;

    // =====================================================
    // ABOUT AND IDENTITY
    // =====================================================

    /** About stored as <code>String</code>. */
    private static final String ABOUT = """

            ============================================
            DEUSTOMURDER
            ============================================

            A multiplayer investigation game
            developed at the University of Deusto.

            CREATED BY:

            THE COUNCIL OF ARCHITECTS

            Four developers.
            One shared creation.

            One murder.
            Six suspects.
            One truth.

            But not every mystery belongs to the case.

            ============================================
            """;

    /** Who am i stored as <code>String</code>. */
    private static final String WHO_AM_I = """

            ============================================
            SESSION IDENTITY
            ============================================

            IDENTITY ............ UNKNOWN INVESTIGATOR
            AUTHENTICATION ...... SUCCESSFUL
            CLEARANCE ........... ARCHIVE ACCESS
            AFFILIATION ......... EXTERNAL

            COUNCIL MEMBERSHIP .. DENIED
            MODIFICATION RIGHTS . DENIED
            ARCHIVE READ ACCESS . GRANTED

            You are not one of the Architects.

            You are an investigator who has discovered
            the machinery behind their creation.

            ============================================
            """;

    /** Version stored as <code>String</code>. */
    private static final String VERSION = """

            FINSE SYSTEMS
            ARCHITECT ARCHIVES

            PROTOCOL REVISION: 02
            ARCHIVE FORMAT: 1.0
            AUTHENTICATION PROCESSOR: 32-BIT
            OPERATING MODE: OFFLINE
            ACCESS MODE: READ ONLY

            """;
}
