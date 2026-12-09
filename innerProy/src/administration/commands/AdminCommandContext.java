
package administration.commands;

import administration.authentication.AdminSession;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents the data record for admin command context.
 * @param token token (<code>UUID</code>)
 * @param contextId context ID (<code>UUID</code>)
 */
public record AdminCommandContext(

        UUID token,

        UUID contextId

) {

    /**
     * Creates a new <code>AdminCommandContext</code>.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     */
    public AdminCommandContext {

        Objects.requireNonNull(token);

        Objects.requireNonNull(contextId);
    }

    /**
     * Creates a value from session.
     *
     * @param session session (<code>AdminSession</code>)
     * @return the resulting <code>AdminCommandContext</code> value
     */
    public static AdminCommandContext fromSession(
            AdminSession session
    ) {

        Objects.requireNonNull(session);

        return new AdminCommandContext(

                session.getToken(),

                session.getContextId()
        );
    }

    /**
     * Returns a string representation of this object.
     *
     * @return string representation of this object
     */
    @Override
    public String toString() {

        return "AdminCommandContext[REDACTED]";
    }
}
