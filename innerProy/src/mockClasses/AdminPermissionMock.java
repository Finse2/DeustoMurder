
package mockClasses;

import administration.AdminIdentity;

import administration.permission.AdminRole;
import administration.permission.AdminPermission;
import administration.permission.PermissionManager;

/**
 * Represents the admin permission mock.
 */
public final class AdminPermissionMock {

    /** Passed stored as <code>int</code>. */
    private static int passed;

    /**
     * Entry point for <code>AdminPermissionMock</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {

        System.out.println(
                "=== ADMINISTRATIVE PERMISSION TEST ==="
        );

        PermissionManager manager =
                new PermissionManager();

        AdminIdentity investigator =
                new AdminIdentity(
                        "100",
                        "Investigator",
                        AdminRole.INVESTIGATOR,
                        true
                );

        AdminIdentity moderator =
                new AdminIdentity(
                        "MOD_001",
                        "Moderator",
                        AdminRole.MODERATOR,
                        true
                );

        AdminIdentity architect =
                new AdminIdentity(
                        "001",
                        "Architect",
                        AdminRole.ARCHITECT,
                        true
                );

        AdminIdentity root =
                new AdminIdentity(
                        "000",
                        "FINSE",
                        AdminRole.ROOT,
                        true
                );

        verify(

                "Investigator has no administrative permissions",

                manager.getPermissions(investigator)
                        .isEmpty()
        );

        verify(

                "Moderator can pause matches",

                manager.hasPermission(

                        moderator,

                        AdminPermission.PAUSE_MATCH
                )
        );

        verify(

                "Moderator cannot view solution",

                !manager.hasPermission(

                        moderator,

                        AdminPermission.VIEW_SOLUTION
                )
        );

        verify(

                "Architect can inspect hands",

                manager.hasPermission(

                        architect,

                        AdminPermission.INSPECT_PLAYER_HANDS
                )
        );

        verify(

                "Architect cannot collapse matches",

                !manager.hasPermission(

                        architect,

                        AdminPermission.COLLAPSE_MATCH
                )
        );

        verify(

                "Architect 000 is root",

                root.isRoot()
        );

        verify(

                "Root has all currently defined permissions",

                manager.getPermissions(root).size()

                        == AdminPermission.values().length
        );

        verify(

                "Root can manage Architects Trial",

                manager.hasPermission(

                        root,

                        AdminPermission.MANAGE_ARCHITECT_TRIAL
                )
        );

        // DISABLED ACCOUNT

        AdminIdentity disabledRoot =
                root.withEnabled(false);

        verify(

                "Disabled root has no permissions",

                manager.getPermissions(disabledRoot)
                        .isEmpty()
        );

        verify(

                "Disabled root cannot access terminal",

                !manager.hasPermission(

                        disabledRoot,

                        AdminPermission.ACCESS_ADMIN_TERMINAL
                )
        );

        // NULL IDENTITY

        verify(

                "Missing identity rejected",

                !manager.hasPermission(

                        null,

                        AdminPermission.RESET_MATCH
                )
        );

        // ACCOUNT ID DOES NOT DETERMINE ROLE

        AdminIdentity falseRoot =
                new AdminIdentity(
                        "000",
                        "Impostor",
                        AdminRole.INVESTIGATOR,
                        true
                );

        verify(

                "Account ID alone does not grant root",

                !falseRoot.isRoot()

                        && manager.getPermissions(falseRoot)
                        .isEmpty()
        );

        // REQUIRE PERMISSION

        boolean denied = false;

        try {

            manager.requirePermission(

                    investigator,

                    AdminPermission.COLLAPSE_MATCH
            );

        } catch (SecurityException expected) {

            denied = true;
        }

        verify(
                "Unauthorized permission rejected",
                denied
        );

        manager.requirePermission(

                root,

                AdminPermission.COLLAPSE_MATCH
        );

        verify(
                "Authorized permission accepted",
                true
        );

        // INVALID IDENTITY

        boolean invalidIdentity = false;

        try {

            new AdminIdentity(

                    "",

                    "Invalid",

                    AdminRole.ROOT,

                    true
            );

        } catch (IllegalArgumentException expected) {

            invalidIdentity = true;
        }

        verify(
                "Invalid identity rejected",
                invalidIdentity
        );

        System.out.println(
                root.getIdentityReport()
        );

        System.out.println(
                manager.getPermissionReport(root)
        );

        System.out.println(

                "=== ALL " + passed
                        + " TESTS PASSED ==="
        );
    }

    /**
     * Performs the verify operation.
     *
     * @param test test (<code>String</code>)
     * @param condition condition (<code>boolean</code>)
     */
    private static void verify(
            String test,
            boolean condition
    ) {

        if (!condition) {

            throw new AssertionError(
                    "[FAIL] " + test
            );
        }

        passed++;

        System.out.println(
                "[PASS] " + test
        );
    }
}
