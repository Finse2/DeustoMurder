
package mockClasses;

import administration.AdminIdentity;
import administration.AdminAuditLog;
import administration.AdminService;

import administration.authentication.AdminAuthenticator;
import administration.authentication.AdminSession;

import administration.permission.AdminRole;
import administration.permission.PermissionManager;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Represents the admin service mock.
 */
public final class AdminServiceMock {

    /** Passed stored as <code>int</code>. */
    private static int passed;

    /**
     * Entry point for <code>AdminServiceMock</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {

        System.out.println(
                "=== ADMINISTRATIVE SERVICE TEST ==="
        );

        AdminAuthenticator authenticator =
                new AdminAuthenticator();

        PermissionManager permissionManager =
                new PermissionManager();

        AdminAuditLog auditLog =
                new AdminAuditLog(32);

        AdminService service = new AdminService(

                authenticator,

                permissionManager,

                auditLog
        );

        char[] rootPassword =
                "Test-Only-Root-Password".toCharArray();

        char[] moderatorPassword =
                "Test-Only-Moderator-Password".toCharArray();

        char[] wrongPassword =
                "Incorrect-Test-Password".toCharArray();

        try {

            // REGISTER TEST ACCOUNTS

            authenticator.registerAccount(

                    new AdminIdentity(

                            "000",

                            "FINSE",

                            AdminRole.ROOT,

                            true
                    ),

                    rootPassword
            );

            authenticator.registerAccount(

                    new AdminIdentity(

                            "MOD_001",

                            "Moderator",

                            AdminRole.MODERATOR,

                            true
                    ),

                    moderatorPassword
            );

            // CREATE TRUSTED CONTEXTS

            UUID rootContext =
                    service.openContext();

            UUID moderatorContext =
                    service.openContext();

            verify(

                    "Distinct administrative contexts",

                    !rootContext.equals(moderatorContext)
            );

            // UNKNOWN CONTEXT

            verify(

                    "Unregistered context rejected",

                    service.login(

                            "000",

                            rootPassword,

                            UUID.randomUUID()

                    ).isEmpty()
            );

            // INVALID LOGIN

            verify(

                    "Invalid credentials rejected",

                    service.login(

                            "000",

                            wrongPassword,

                            rootContext

                    ).isEmpty()
            );

            // ROOT LOGIN

            AdminSession rootSession =
                    service.login(

                            "000",

                            rootPassword,

                            rootContext

                    ).orElseThrow();

            UUID rootToken =
                    rootSession.getToken();

            verify(

                    "Root authentication successful",

                    service.isSessionValid(

                            rootToken,

                            rootContext
                    )
            );

            verify(

                    "Root identity report available",

                    service.getIdentityReport(

                            rootToken,

                            rootContext

                    ).contains("FINSE")
            );

            verify(

                    "Root permission report available",

                    service.getPermissionReport(

                            rootToken,

                            rootContext

                    ).contains("[GRANTED] COLLAPSE_MATCH")
            );

            verify(

                    "Root service status available",

                    service.getStatus(

                            rootToken,

                            rootContext

                    ).contains("OPERATIONAL")
            );

            // FORGED TOKEN

            expectDenied(

                    "Forged token rejected",

                    () -> service.getIdentityReport(

                            UUID.randomUUID(),

                            rootContext
                    )
            );

            // CONTEXT ISOLATION

            expectDenied(

                    "Foreign context rejected",

                    () -> service.getIdentityReport(

                            rootToken,

                            moderatorContext
                    )
            );

            // MODERATOR AUTHENTICATION

            AdminSession moderatorSession =
                    service.login(

                            "MOD_001",

                            moderatorPassword,

                            moderatorContext

                    ).orElseThrow();

            UUID moderatorToken =
                    moderatorSession.getToken();

            verify(

                    "Moderator authentication successful",

                    service.isSessionValid(

                            moderatorToken,

                            moderatorContext
                    )
            );

            verify(

                    "Moderator can view service status",

                    service.getStatus(

                            moderatorToken,

                            moderatorContext

                    ).contains("OPERATIONAL")
            );

            expectDenied(

                    "Moderator cannot access audit log",

                    () -> service.getAuditReport(

                            moderatorToken,

                            moderatorContext
                    )
            );

            // AUDIT LOG VERIFICATION

            List<AdminAuditLog.Entry> entries =
                    service.getAuditEntries(

                            rootToken,

                            rootContext
                    );

            verify(

                    "Successful login recorded",

                    entries.stream().anyMatch(

                            entry -> entry.event()

                                    == AdminAuditLog.Event.LOGIN_GRANTED
                    )
            );

            verify(

                    "Failed login recorded",

                    entries.stream().anyMatch(

                            entry -> entry.event()

                                    == AdminAuditLog.Event.LOGIN_DENIED
                    )
            );

            verify(

                    "Denied permission recorded",

                    entries.stream().anyMatch(

                            entry -> entry.event()

                                    == AdminAuditLog.Event.PERMISSION_DENIED
                    )
            );

            verify(

                    "Invalid session recorded",

                    entries.stream().anyMatch(

                            entry -> entry.event()

                                    == AdminAuditLog.Event.SESSION_REJECTED
                    )
            );

            String report =
                    service.getAuditReport(

                            rootToken,

                            rootContext
                    );

            verify(

                    "Audit report contains no password",

                    !report.contains(
                            new String(rootPassword)
                    )
            );

            verify(

                    "Audit report contains no session token",

                    !report.contains(
                            rootToken.toString()
                    )
            );

            // SNAPSHOT IMMUTABILITY

            boolean immutable = false;

            try {

                entries.clear();

            } catch (UnsupportedOperationException expected) {

                immutable = true;
            }

            verify(

                    "Audit snapshot is immutable",

                    immutable
            );

            // CONTEXT REVOCATION

            verify(

                    "Moderator context closed",

                    service.closeContext(
                            moderatorContext
                    )
            );

            verify(

                    "Closing context revokes session",

                    !service.isSessionValid(

                            moderatorToken,

                            moderatorContext
                    )
            );

            verify(

                    "Closed context cannot authenticate",

                    service.login(

                            "MOD_001",

                            moderatorPassword,

                            moderatorContext

                    ).isEmpty()
            );

            // AUDIT CAPACITY

            for (int i = 0; i < 40; i++) {

                service.getStatus(

                        rootToken,

                        rootContext
                );
            }

            verify(

                    "Audit capacity enforced",

                    service.getAuditEntries(

                            rootToken,

                            rootContext

                    ).size() == 32
            );

            verify(

                    "Oldest events removed",

                    service.getAuditEntries(

                            rootToken,

                            rootContext

                    ).stream().noneMatch(

                            entry -> entry.event()

                                    == AdminAuditLog.Event.CONTEXT_OPENED
                    )
            );

            // ROOT LOGOUT

            verify(

                    "Root logout successful",

                    service.logout(

                            rootToken,

                            rootContext
                    )
            );

            verify(

                    "Logged-out root session rejected",

                    !service.isSessionValid(

                            rootToken,

                            rootContext
                    )
            );

            expectDenied(

                    "Logged-out root cannot read audit log",

                    () -> service.getAuditReport(

                            rootToken,

                            rootContext
                    )
            );

            // ACCOUNT DISABLING

            AdminSession replacement =
                    service.login(

                            "000",

                            rootPassword,

                            rootContext

                    ).orElseThrow();

            authenticator.setAccountEnabled(
                    "000",
                    false
            );

            expectDenied(

                    "Disabled account denied by service",

                    () -> service.getStatus(

                            replacement.getToken(),

                            rootContext
                    )
            );

            service.closeContext(rootContext);

            verify(

                    "All administrative sessions revoked",

                    authenticator.getActiveSessionCount() == 0
            );

            System.out.println(

                    "=== ALL " + passed

                            + " TESTS PASSED ==="
            );

        } finally {

            Arrays.fill(rootPassword, '\0');

            Arrays.fill(moderatorPassword, '\0');

            Arrays.fill(wrongPassword, '\0');
        }
    }

    // =====================================================
    // ASSERTIONS
    // =====================================================

    /**
     * Performs the expect denied operation.
     *
     * @param test test (<code>String</code>)
     * @param action action (<code>Runnable</code>)
     */
    private static void expectDenied(

            String test,

            Runnable action
    ) {

        boolean denied = false;

        try {

            action.run();

        } catch (SecurityException expected) {

            denied = true;
        }

        verify(test, denied);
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
