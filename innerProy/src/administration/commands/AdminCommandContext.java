
package administration.commands;

import administration.authentication.AdminSession;

import java.util.Objects;
import java.util.UUID;

public record AdminCommandContext(

        UUID token,

        UUID contextId

) {

    public AdminCommandContext {

        Objects.requireNonNull(token);

        Objects.requireNonNull(contextId);
    }

    public static AdminCommandContext fromSession(
            AdminSession session
    ) {

        Objects.requireNonNull(session);

        return new AdminCommandContext(

                session.getToken(),

                session.getContextId()
        );
    }

    @Override
    public String toString() {

        return "AdminCommandContext[REDACTED]";
    }
}
