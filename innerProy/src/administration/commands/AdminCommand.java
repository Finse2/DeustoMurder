
package administration.commands;

import administration.permission.AdminPermission;

import java.util.Locale;
import java.util.Optional;

import static administration.permission.AdminPermission.*;

/**
 * Enumerates the supported admin command.
 */
public enum AdminCommand {

    /** Enumeration value for help. */
    HELP(
            "Display available administrative commands",
            ACCESS_ADMIN_TERMINAL
    ),

    /** Enumeration value for whoami. */
    WHOAMI(
            "Display authenticated identity",
            ACCESS_ADMIN_TERMINAL
    ),

    /** Enumeration value for status. */
    STATUS(
            "Display administrative system status",
            VIEW_SERVER_STATUS
    ),

    /** Enumeration value for permissions. */
    PERMISSIONS(
            "Display assigned administrative permissions",
            ACCESS_ADMIN_TERMINAL
    ),

    /** Enumeration value for audit. */
    AUDIT(
            "Retrieve administrative audit records",
            VIEW_AUDIT_LOG
    ),

    /** Enumeration value for clear. */
    CLEAR(
            "Clear terminal output",
            ACCESS_ADMIN_TERMINAL
    ),

    /** Enumeration value for logout. */
    LOGOUT(
            "Revoke the current administrative session",
            ACCESS_ADMIN_TERMINAL
    ),

    /** Enumeration value for server. */
    SERVER(
            "Display local server information",
            VIEW_SERVER_STATUS
    ),

    /** Enumeration value for players. */
    PLAYERS(
            "List connected investigators",
            VIEW_SERVER_STATUS
    ),

    /** Enumeration value for match. */
    MATCH(
            "Display current investigation status",
            VIEW_SERVER_STATUS
    ),

    /** Enumeration value for achievements. */
    ACHIEVEMENTS(
            "List all achievements",
            GRANT_ACHIEVEMENTS
    ),

    /** Enumeration value for grant achievement. */
    GRANT_ACHIEVEMENT(
            "Grant a local achievement: <CODE> [TIER]",
            GRANT_ACHIEVEMENTS
    ),

    /** Enumeration value for grant all achievements. */
    GRANT_ALL_ACHIEVEMENTS(
            "Master all local achievements: CONFIRM",
            GRANT_ACHIEVEMENTS
    ),

    /** Enumeration value for pause. */
    PAUSE("Pause the locally hosted match", PAUSE_MATCH),
    /** Enumeration value for resume. */
    RESUME("Resume the locally hosted match", RESUME_MATCH),
    /** Enumeration value for inspect hand. */
    INSPECT_HAND("Inspect private hand: <PLAYER>", INSPECT_PLAYER_HANDS),
    /** Enumeration value for reveal solution. */
    REVEAL_SOLUTION("Reveal the authoritative solution", VIEW_SOLUTION),
    /** Enumeration value for set dice. */
    SET_DICE("Set next roll total: <2-12>", OVERRIDE_DICE),
    /** Enumeration value for set turn time. */
    SET_TURN_TIME("Set turn duration: <SECONDS>", AdminPermission.SET_TURN_TIME),
    /** Enumeration value for teleport. */
    TELEPORT("Move player: <PLAYER> <ROOM>", TELEPORT_PLAYER),
    /** Enumeration value for force win. */
    FORCE_WIN("Finish with winner: <PLAYER>", AdminPermission.FORCE_WIN),
    /** Enumeration value for kick. */
    KICK("Disconnect a guest: <PLAYER>", KICK_PLAYER),
    /** Enumeration value for reset achievements. */
    RESET_ACHIEVEMENTS("Reset local achievement progress: CONFIRM", AdminPermission.RESET_ACHIEVEMENTS),
    /** Enumeration value for collapse. */
    COLLAPSE("Finish match without winner: CONFIRM", COLLAPSE_MATCH),

    /** Enumeration value for exit. */
    EXIT(
            "Terminate the administrative terminal",
            ACCESS_ADMIN_TERMINAL
    );

    /** Description stored as <code>String</code>. */
    private final String description;

    /** Required permission stored as <code>AdminPermission</code>. */
    private final AdminPermission requiredPermission;

    /**
     * Creates a new <code>AdminCommand</code>.
     *
     * @param description description (<code>String</code>)
     * @param requiredPermission required permission (<code>AdminPermission</code>)
     */
    AdminCommand(
            String description,
            AdminPermission requiredPermission
    ) {

        this.description = description;

        this.requiredPermission = requiredPermission;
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

    /**
     * Returns the required permission.
     * Reads <code>requiredPermission</code>.
     *
     * @return the required permission
     */
    public AdminPermission getRequiredPermission() {

        return requiredPermission;
    }

    /**
     * Parses the value or state handled by this method.
     *
     * @param input input (<code>String</code>)
     * @return the resulting <code>Optional&lt;AdminCommand&gt;</code> value
     */
    public static Optional<AdminCommand> parse(
            String input
    ) {

        if (input == null || input.isBlank()) {

            return Optional.empty();
        }

        try {

            return Optional.of(

                    valueOf(
                            input.strip()
                                    .toUpperCase(Locale.ROOT)
                    )
            );

        } catch (IllegalArgumentException exception) {

            return Optional.empty();
        }
    }
}
