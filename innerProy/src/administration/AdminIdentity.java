
package administration;

import administration.permission.AdminRole;

import java.util.Locale;
import java.util.Objects;

public record AdminIdentity(

        String accountId,

        String displayName,

        AdminRole role,

        boolean enabled

) {

    public AdminIdentity {

        accountId = Objects.requireNonNull(
                accountId
        ).strip().toUpperCase(Locale.ROOT);

        displayName = Objects.requireNonNull(
                displayName
        ).strip();

        Objects.requireNonNull(role);

        if (!accountId.matches(
                "[A-Z0-9_-]{1,64}"
        )) {

            throw new IllegalArgumentException(
                    "Invalid administrative account ID."
            );
        }

        if (displayName.isBlank()) {

            throw new IllegalArgumentException(
                    "Display name cannot be empty."
            );
        }
    }

    public boolean isAdministrative() {

        return enabled && role.isAdministrative();
    }

    public boolean isRoot() {

        return enabled && role == AdminRole.ROOT;
    }

    public AdminIdentity withEnabled(
            boolean enabled
    ) {

        return new AdminIdentity(

                accountId,

                displayName,

                role,

                enabled
        );
    }

    public String getIdentityReport() {

        return """

                ========================================
                ADMINISTRATIVE IDENTITY
                ========================================

                ACCOUNT ID ....... %s
                DESIGNATION ...... %s
                ROLE ............. %s
                AUTHORITY LEVEL .. %d
                ACCOUNT STATUS ... %s

                ========================================
                """.formatted(

                accountId,

                displayName,

                role.name(),

                role.getLevel(),

                enabled ? "ENABLED" : "DISABLED"
        );
    }
}
