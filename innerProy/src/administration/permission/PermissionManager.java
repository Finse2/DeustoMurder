
package administration.permission;

import administration.AdminIdentity;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static administration.permission.AdminPermission.*;

/**
 * Represents the permission manager.
 */
public final class PermissionManager {

    /** Role permissions stored as <code>Map&lt;AdminRole, Set&lt;AdminPermission&gt;&gt;</code>. */
    private static final Map<AdminRole, Set<AdminPermission>>
            ROLE_PERMISSIONS = Map.of(

            // INVESTIGATOR

            AdminRole.INVESTIGATOR,

            Set.of(),

            // MODERATOR

            AdminRole.MODERATOR,

            Set.of(

                    ACCESS_ADMIN_TERMINAL,

                    VIEW_SERVER_STATUS,

                    PAUSE_MATCH,

                    RESUME_MATCH
            ),

            // ARCHITECT

            AdminRole.ARCHITECT,

            Set.of(

                    ACCESS_ADMIN_TERMINAL,

                    VIEW_SERVER_STATUS,

                    VIEW_AUDIT_LOG,

                    PAUSE_MATCH,

                    RESUME_MATCH,

                    INSPECT_PLAYER_HANDS,

                    VIEW_SOLUTION,

                    OVERRIDE_DICE,

                    TELEPORT_PLAYER
            ),

            // SYSTEM ARCHITECT

            AdminRole.ROOT,

            Set.of(

                    ACCESS_ADMIN_TERMINAL,

                    VIEW_SERVER_STATUS,

                    VIEW_AUDIT_LOG,

                    PAUSE_MATCH,

                    RESUME_MATCH,

                    INSPECT_PLAYER_HANDS,

                    VIEW_SOLUTION,

                    OVERRIDE_DICE,

                    TELEPORT_PLAYER,

                    RESET_MATCH,

                    COLLAPSE_MATCH,

                    MANAGE_ARCHITECT_TRIAL,

                    GRANT_ACHIEVEMENTS,
                    SET_TURN_TIME,
                    FORCE_WIN,
                    KICK_PLAYER,
                    RESET_ACHIEVEMENTS
            )
    );

    // =====================================================
    // ROLE PERMISSIONS
    // =====================================================

    /**
     * Returns the permissions.
     *
     * @param role role (<code>AdminRole</code>)
     * @return the permissions
     */
    public Set<AdminPermission> getPermissions(
            AdminRole role
    ) {

        Objects.requireNonNull(role);

        return ROLE_PERMISSIONS.getOrDefault(

                role,

                Set.of()
        );
    }

    // =====================================================
    // ACCOUNT PERMISSIONS
    // =====================================================

    /**
     * Returns the permissions.
     *
     * @param identity identity (<code>AdminIdentity</code>)
     * @return the permissions
     */
    public Set<AdminPermission> getPermissions(
            AdminIdentity identity
    ) {

        Objects.requireNonNull(identity);

        if (!identity.enabled()) {

            return Set.of();
        }

        return getPermissions(identity.role());
    }

    // =====================================================
    // PERMISSION CHECK
    // =====================================================

    /**
     * Reports whether the permission is present.
     *
     * @param identity identity (<code>AdminIdentity</code>)
     * @param permission permission (<code>AdminPermission</code>)
     * @return whether the permission is present
     */
    public boolean hasPermission(
            AdminIdentity identity,
            AdminPermission permission
    ) {

        Objects.requireNonNull(permission);

        if (identity == null || !identity.enabled()) {

            return false;
        }

        return getPermissions(identity)
                .contains(permission);
    }

    // =====================================================
    // REQUIRED PERMISSION
    // =====================================================

    /**
     * Performs the require permission operation.
     *
     * @param identity identity (<code>AdminIdentity</code>)
     * @param permission permission (<code>AdminPermission</code>)
     */
    public void requirePermission(
            AdminIdentity identity,
            AdminPermission permission
    ) {

        if (!hasPermission(identity, permission)) {

            throw new SecurityException(

                    "Permission denied: "
                            + permission.name()
            );
        }
    }

    // =====================================================
    // PERMISSION REPORT
    // =====================================================

    /**
     * Returns the permission report.
     *
     * @param identity identity (<code>AdminIdentity</code>)
     * @return the permission report
     */
    public String getPermissionReport(
            AdminIdentity identity
    ) {

        Objects.requireNonNull(identity);

        StringBuilder report =
                new StringBuilder();

        report.append("""

                ========================================
                ADMINISTRATIVE PERMISSION DIRECTORY
                ========================================

                """);

        report.append("ACCOUNT: ")

                .append(identity.accountId())

                .append("\n");

        report.append("ROLE: ")

                .append(identity.role().name())

                .append("\n\n");

        for (AdminPermission permission :
                AdminPermission.values()) {

            report.append(

                    hasPermission(identity, permission)

                            ? "[GRANTED] "

                            : "[ DENIED] "
            );

            report.append(permission.name())

                    .append("\n");
        }

        report.append("""

                ========================================
                """);

        return report.toString();
    }
}
