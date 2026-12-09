
package administration;

import administration.permission.AdminRole;

import java.util.Locale;
import java.util.Objects;

/**
 * Represents the data record for admin identity.
 * @param accountId account ID (<code>String</code>)
 * @param displayName display name (<code>String</code>)
 * @param role role (<code>AdminRole</code>)
 * @param enabled enabled (<code>boolean</code>)
 */
public record AdminIdentity(

        String accountId,

        String displayName,

        AdminRole role,

        boolean enabled

) {

    /**
     * Creates a new <code>AdminIdentity</code>.
     *
     * @param accountId account ID (<code>String</code>)
     * @param displayName display name (<code>String</code>)
     * @param role role (<code>AdminRole</code>)
     * @param enabled enabled (<code>boolean</code>)
     */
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

    /**
     * Reports whether administrative applies.
     *
     * @return whether administrative applies
     */
    public boolean isAdministrative() {

        return enabled && role.isAdministrative();
    }

    /**
     * Reports whether root applies.
     *
     * @return whether root applies
     */
    public boolean isRoot() {

        return enabled && role == AdminRole.ROOT;
    }

    /**
     * Returns the result of the with enabled operation.
     *
     * @param enabled enabled (<code>boolean</code>)
     * @return the resulting <code>AdminIdentity</code> value
     */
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

    /**
     * Returns the identity report.
     *
     * @return the identity report
     */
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
