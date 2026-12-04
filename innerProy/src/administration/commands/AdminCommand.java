
package administration.commands;

import administration.permission.AdminPermission;

import java.util.Locale;
import java.util.Optional;

import static administration.permission.AdminPermission.*;

public enum AdminCommand {

    HELP(
            "Display available administrative commands",
            ACCESS_ADMIN_TERMINAL
    ),

    WHOAMI(
            "Display authenticated identity",
            ACCESS_ADMIN_TERMINAL
    ),

    STATUS(
            "Display administrative system status",
            VIEW_SERVER_STATUS
    ),

    PERMISSIONS(
            "Display assigned administrative permissions",
            ACCESS_ADMIN_TERMINAL
    ),

    AUDIT(
            "Retrieve administrative audit records",
            VIEW_AUDIT_LOG
    ),

    CLEAR(
            "Clear terminal output",
            ACCESS_ADMIN_TERMINAL
    ),

    LOGOUT(
            "Revoke the current administrative session",
            ACCESS_ADMIN_TERMINAL
    ),

    SERVER(
            "Display local server information",
            VIEW_SERVER_STATUS
    ),

    PLAYERS(
            "List connected investigators",
            VIEW_SERVER_STATUS
    ),

    MATCH(
            "Display current investigation status",
            VIEW_SERVER_STATUS
    ),

    ACHIEVEMENTS(
            "List all achievements",
            GRANT_ACHIEVEMENTS
    ),

    GRANT_ACHIEVEMENT(
            "Grant a local achievement: <CODE> [TIER]",
            GRANT_ACHIEVEMENTS
    ),

    GRANT_ALL_ACHIEVEMENTS(
            "Master all local achievements: CONFIRM",
            GRANT_ACHIEVEMENTS
    ),

    EXIT(
            "Terminate the administrative terminal",
            ACCESS_ADMIN_TERMINAL
    );

    private final String description;

    private final AdminPermission requiredPermission;

    AdminCommand(
            String description,
            AdminPermission requiredPermission
    ) {

        this.description = description;

        this.requiredPermission = requiredPermission;
    }

    public String getDescription() {

        return description;
    }

    public AdminPermission getRequiredPermission() {

        return requiredPermission;
    }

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
