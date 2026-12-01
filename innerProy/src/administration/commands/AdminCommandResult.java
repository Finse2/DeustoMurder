
package administration.commands;

import java.util.Objects;

public record AdminCommandResult(

        boolean success,

        String output,

        TerminalAction action

) {

    public enum TerminalAction {

        NONE,

        CLEAR,

        LOGOUT,

        CLOSE,

        REAUTHENTICATE
    }

    public AdminCommandResult {

        Objects.requireNonNull(output);

        Objects.requireNonNull(action);
    }

    public static AdminCommandResult success(
            String output
    ) {

        return new AdminCommandResult(

                true,

                output,

                TerminalAction.NONE
        );
    }

    public static AdminCommandResult failure(
            String output
    ) {

        return new AdminCommandResult(

                false,

                output,

                TerminalAction.NONE
        );
    }

    public static AdminCommandResult action(
            String output,
            TerminalAction action
    ) {

        return new AdminCommandResult(

                true,

                output,

                action
        );
    }

    public static AdminCommandResult expiredSession() {

        return new AdminCommandResult(

                false,

                """

                ========================================
                ADMINISTRATIVE SESSION INVALID
                ========================================

                Your session has expired or been revoked.

                Authentication required.

                ========================================
                """,

                TerminalAction.REAUTHENTICATE
        );
    }
}
