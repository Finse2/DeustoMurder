
package administration.commands;

import java.util.Objects;

/**
 * Represents the data record for admin command result.
 * @param success success (<code>boolean</code>)
 * @param output output (<code>String</code>)
 * @param action action (<code>TerminalAction</code>)
 */
public record AdminCommandResult(

        boolean success,

        String output,

        TerminalAction action

) {

    /**
     * Enumerates the supported terminal action.
     */
    public enum TerminalAction {

        /** Enumeration value for none. */
        NONE,

        /** Enumeration value for clear. */
        CLEAR,

        /** Enumeration value for logout. */
        LOGOUT,

        /** Enumeration value for close. */
        CLOSE,

        /** Enumeration value for reauthenticate. */
        REAUTHENTICATE
    }

    /**
     * Creates a new <code>AdminCommandResult</code>.
     *
     * @param success success (<code>boolean</code>)
     * @param output output (<code>String</code>)
     * @param action action (<code>TerminalAction</code>)
     */
    public AdminCommandResult {

        Objects.requireNonNull(output);

        Objects.requireNonNull(action);
    }

    /**
     * Returns the result of the success operation.
     *
     * @param output output (<code>String</code>)
     * @return the resulting <code>AdminCommandResult</code> value
     */
    public static AdminCommandResult success(
            String output
    ) {

        return new AdminCommandResult(

                true,

                output,

                TerminalAction.NONE
        );
    }

    /**
     * Returns the result of the failure operation.
     *
     * @param output output (<code>String</code>)
     * @return the resulting <code>AdminCommandResult</code> value
     */
    public static AdminCommandResult failure(
            String output
    ) {

        return new AdminCommandResult(

                false,

                output,

                TerminalAction.NONE
        );
    }

    /**
     * Returns the result of the action operation.
     *
     * @param output output (<code>String</code>)
     * @param action action (<code>TerminalAction</code>)
     * @return the resulting <code>AdminCommandResult</code> value
     */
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

    /**
     * Returns the result of the expired session operation.
     *
     * @return the resulting <code>AdminCommandResult</code> value
     */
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
