
package mockClasses;

import administration.AdminIdentity;
import administration.AdminAuditLog;
import administration.AdminService;

import administration.authentication.AdminAuthenticator;
import administration.authentication.AdminSession;

import administration.permission.AdminRole;
import administration.permission.PermissionManager;

import administration.commands.AdminCommand;
import administration.commands.AdminCommandContext;
import administration.commands.AdminCommandManager;
import administration.commands.AdminCommandResult;

import java.util.Arrays;
import java.util.UUID;

import static administration.commands.AdminCommandResult
        .TerminalAction.*;

/**
 * Represents the admin command mock.
 */
public final class AdminCommandMock {

    /** Passed stored as <code>int</code>. */
    private static int passed;

    /**
     * Entry point for <code>AdminCommandMock</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {

        System.out.println(
                "=== ADMINISTRATIVE COMMAND TEST ==="
        );

        AdminAuthenticator authenticator =
                new AdminAuthenticator();

        AdminService service = new AdminService(

                authenticator,

                new PermissionManager(),

                new AdminAuditLog()
        );

        AdminCommandManager manager =
                new AdminCommandManager(service);

        char[] rootPassword =
                "Test-Only-Root-Password".toCharArray();

        char[] moderatorPassword =
                "Test-Only-Moderator-Password".toCharArray();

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

            UUID rootContext = service.openContext();

            UUID moderatorContext = service.openContext();

            // AUTHENTICATE ROOT

            AdminSession rootSession = service.login(

                    "000",

                    rootPassword,

                    rootContext

            ).orElseThrow();

            AdminCommandContext root =
                    AdminCommandContext.fromSession(
                            rootSession
                    );

            // SESSION VALIDATION

            verify(

                    "Unauthenticated command rejected",

                    manager.execute("HELP", null)
                            .action() == REAUTHENTICATE
            );

            AdminCommandContext forged =
                    new AdminCommandContext(

                            UUID.randomUUID(),

                            rootContext
                    );

            verify(

                    "Forged command session rejected",

                    manager.execute("STATUS", forged)
                            .action() == REAUTHENTICATE
            );

            AdminCommandContext foreign =
                    new AdminCommandContext(

                            rootSession.getToken(),

                            moderatorContext
                    );

            verify(

                    "Foreign context rejected",

                    manager.execute("WHOAMI", foreign)
                            .action() == REAUTHENTICATE
            );

            // ROOT COMMAND DIRECTORY

            verify(

                    "Root has all administrative commands",

                    manager.getAvailableCommands(root)
                            .size() == AdminCommand.values().length
            );

            verify(

                    "Root HELP contains AUDIT",

                    manager.execute("HELP", root)
                            .output()
                            .contains("AUDIT")
            );

            // COMMAND NORMALIZATION

            verify(

                    "Case insensitive command execution",

                    manager.execute("  whoami  ", root)
                            .output()
                            .contains("FINSE")
            );

            verify(

                    "Unknown command rejected",

                    !manager.execute("UNKNOWN", root)
                            .success()
            );

            verify(

                    "Unexpected arguments rejected",

                    !manager.execute("STATUS 123", root)
                            .success()
            );

            // STATUS

            verify(

                    "Administrative status available",

                    manager.execute("STATUS", root)
                            .output()
                            .contains("OPERATIONAL")
            );

            // PERMISSIONS

            verify(

                    "Permission directory available",

                    manager.execute("PERMISSIONS", root)
                            .output()
                            .contains("[GRANTED] COLLAPSE_MATCH")
            );

            // AUDIT

            verify(

                    "Root audit access granted",

                    manager.execute("AUDIT", root)
                            .success()
            );

            // AUTOCOMPLETION

            verify(

                    "Command autocomplete works",

                    manager.getMatchingCommands("PER", root)
                            .contains("PERMISSIONS")
            );

            // CLEAR

            verify(

                    "CLEAR returns terminal action",

                    manager.execute("CLEAR", root)
                            .action() == CLEAR
            );

            // MODERATOR AUTHENTICATION

            AdminSession moderatorSession =
                    service.login(

                            "MOD_001",

                            moderatorPassword,

                            moderatorContext

                    ).orElseThrow();

            AdminCommandContext moderator =
                    AdminCommandContext.fromSession(
                            moderatorSession
                    );

            verify(

                    "Moderator HELP conceals AUDIT",

                    !manager.execute("HELP", moderator)
                            .output()
                            .contains("AUDIT")
            );

            verify(

                    "Moderator cannot execute AUDIT",

                    !manager.execute("AUDIT", moderator)
                            .success()
            );

            verify(

                    "Moderator autocomplete conceals AUDIT",

                    manager.getMatchingCommands("AUD", moderator)
                            .isEmpty()
            );

            verify(

                    "Moderator STATUS permitted",

                    manager.execute("STATUS", moderator)
                            .success()
            );

            // SECRET TOKEN PROTECTION

            verify(

                    "Context representation hides token",

                    !root.toString().contains(
                            rootSession.getToken().toString()
                    )
            );

            // LOGOUT

            AdminCommandResult logout =
                    manager.execute("LOGOUT", root);

            verify(

                    "LOGOUT returns logout action",

                    logout.success()

                            && logout.action() == LOGOUT
            );

            verify(

                    "LOGOUT revokes session",

                    !service.isSessionValid(

                            root.token(),

                            root.contextId()
                    )
            );

            verify(

                    "Command after logout rejected",

                    manager.execute("WHOAMI", root)
                            .action() == REAUTHENTICATE
            );

            verify(

                    "Logged-out autocomplete empty",

                    manager.getAvailableCommands(root)
                            .isEmpty()
            );

            // EXIT

            AdminCommandResult exit =
                    manager.execute("EXIT", moderator);

            verify(

                    "EXIT returns close action",

                    exit.success()

                            && exit.action() == CLOSE
            );

            verify(

                    "EXIT revokes authenticated session",

                    !service.isSessionValid(

                            moderator.token(),

                            moderator.contextId()
                    )
            );

            service.closeContext(rootContext);

            service.closeContext(moderatorContext);

            verify(

                    "All sessions terminated",

                    authenticator.getActiveSessionCount()
                            == 0
            );

            System.out.println(

                    "=== ALL " + passed

                            + " TESTS PASSED ==="
            );

        } finally {

            Arrays.fill(rootPassword, '\0');

            Arrays.fill(moderatorPassword, '\0');
        }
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
