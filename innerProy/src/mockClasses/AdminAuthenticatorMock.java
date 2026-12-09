
package mockClasses;

import administration.AdminIdentity;

import administration.authentication.AdminAuthenticator;
import administration.authentication.AdminSession;

import administration.permission.AdminRole;
import administration.permission.AdminPermission;
import administration.permission.PermissionManager;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import java.util.Arrays;
import java.util.UUID;

/**
 * Represents the admin authenticator mock.
 */
public final class AdminAuthenticatorMock {

    /** Passed stored as <code>int</code>. */
    private static int passed;

    /**
     * Entry point for <code>AdminAuthenticatorMock</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {

        System.out.println(
                "=== ADMINISTRATIVE AUTHENTICATION TEST ==="
        );

        MutableClock clock = new MutableClock(

                Instant.parse("2026-12-01T12:00:00Z"),

                ZoneOffset.UTC
        );

        AdminAuthenticator authenticator =
                new AdminAuthenticator(clock);

        PermissionManager permissionManager =
                new PermissionManager();

        AdminIdentity root = new AdminIdentity(

                "000",

                "FINSE",

                AdminRole.ROOT,

                true
        );

        // TEST CREDENTIALS ONLY.
        // Never use these passwords for a real account.

        char[] password =
                "Test-Only-Architect-000".toCharArray();

        char[] wrongPassword =
                "Incorrect-Test-Password".toCharArray();

        UUID contextId =
                UUID.randomUUID();

        UUID foreignContext =
                UUID.randomUUID();

        try {

            authenticator.registerAccount(

                    root,

                    password
            );

            verify(

                    "Account ID alone cannot authenticate",

                    authenticator.authenticate(

                            "000",

                            wrongPassword,

                            contextId

                    ).isEmpty()
            );

            verify(

                    "Unknown account rejected",

                    authenticator.authenticate(

                            "999",

                            password,

                            contextId

                    ).isEmpty()
            );

            // SUCCESSFUL AUTHENTICATION

            AdminSession session =
                    authenticator.authenticate(

                            "000",

                            password,

                            contextId

                    ).orElseThrow();

            verify(

                    "Correct credentials issue session",

                    session.getAccountId().equals("000")
            );

            AdminIdentity authenticated =
                    authenticator.validateSession(

                            session.getToken(),

                            contextId

                    ).orElseThrow();

            verify(

                    "Authenticated identity is root",

                    authenticated.isRoot()
            );

            verify(

                    "Authenticated root has permissions",

                    permissionManager.hasPermission(

                            authenticated,

                            AdminPermission.RESET_MATCH
                    )
            );

            // INVALID SESSION TOKENS

            verify(

                    "Forged session token rejected",

                    authenticator.validateSession(

                            UUID.randomUUID(),

                            contextId

                    ).isEmpty()
            );

            verify(

                    "Session cannot be reused in another context",

                    authenticator.validateSession(

                            session.getToken(),

                            foreignContext

                    ).isEmpty()
            );

            verify(

                    "Foreign context cannot revoke session",

                    !authenticator.logout(

                            session.getToken(),

                            foreignContext
                    )
            );

            // SESSION EXPIRATION

            clock.advance(
                    Duration.ofMinutes(14)
            );

            verify(

                    "Session remains valid before expiration",

                    authenticator.validateSession(

                            session.getToken(),

                            contextId

                    ).isPresent()
            );

            clock.advance(
                    Duration.ofMinutes(1)
            );

            verify(

                    "Expired session rejected",

                    authenticator.validateSession(

                            session.getToken(),

                            contextId

                    ).isEmpty()
            );

            verify(

                    "Expired session removed",

                    authenticator.getActiveSessionCount() == 0
            );

            // SESSION REPLACEMENT

            AdminSession first =
                    authenticator.authenticate(

                            "000",

                            password,

                            contextId

                    ).orElseThrow();

            AdminSession second =
                    authenticator.authenticate(

                            "000",

                            password,

                            contextId

                    ).orElseThrow();

            verify(

                    "New login invalidates previous session",

                    authenticator.validateSession(

                            first.getToken(),

                            contextId

                    ).isEmpty()
            );

            verify(

                    "Only one session remains active",

                    authenticator.getActiveSessionCount() == 1
            );

            // ACCOUNT DISABLING

            authenticator.setAccountEnabled(
                    "000",
                    false
            );

            verify(

                    "Disabling account revokes active session",

                    authenticator.validateSession(

                            second.getToken(),

                            contextId

                    ).isEmpty()
            );

            verify(

                    "Disabled account cannot authenticate",

                    authenticator.authenticate(

                            "000",

                            password,

                            contextId

                    ).isEmpty()
            );

            authenticator.setAccountEnabled(
                    "000",
                    true
            );

            AdminSession reactivated =
                    authenticator.authenticate(

                            "000",

                            password,

                            contextId

                    ).orElseThrow();

            verify(

                    "Reactivated account can authenticate",

                    authenticator.validateSession(

                            reactivated.getToken(),

                            contextId

                    ).isPresent()
            );

            // LOGOUT

            verify(

                    "Logout successful",

                    authenticator.logout(

                            reactivated.getToken(),

                            contextId
                    )
            );

            verify(

                    "Logged-out session rejected",

                    authenticator.validateSession(

                            reactivated.getToken(),

                            contextId

                    ).isEmpty()
            );

            // RATE LIMITING

            for (int i = 0; i < 5; i++) {

                authenticator.authenticate(

                        "000",

                        wrongPassword,

                        contextId
                );
            }

            verify(

                    "Five failed attempts trigger lockout",

                    authenticator.isLoginLocked()
            );

            verify(

                    "Correct password rejected during lockout",

                    authenticator.authenticate(

                            "000",

                            password,

                            contextId

                    ).isEmpty()
            );

            clock.advance(
                    Duration.ofSeconds(29)
            );

            verify(

                    "Lockout remains active before expiration",

                    authenticator.isLoginLocked()
            );

            clock.advance(
                    Duration.ofSeconds(1)
            );

            verify(

                    "Lockout expires automatically",

                    !authenticator.isLoginLocked()
            );

            AdminSession finalSession =
                    authenticator.authenticate(

                            "000",

                            password,

                            contextId

                    ).orElseThrow();

            verify(

                    "Authentication restored after lockout",

                    authenticator.validateSession(

                            finalSession.getToken(),

                            contextId

                    ).isPresent()
            );

            // DISCONNECTION

            authenticator.revokeContext(contextId);

            verify(

                    "Context revocation invalidates session",

                    authenticator.validateSession(

                            finalSession.getToken(),

                            contextId

                    ).isEmpty()
            );

            // DUPLICATE ACCOUNT

            boolean duplicateRejected = false;

            try {

                authenticator.registerAccount(

                        root,

                        password
                );

            } catch (IllegalArgumentException expected) {

                duplicateRejected = true;
            }

            verify(

                    "Duplicate account registration rejected",

                    duplicateRejected
            );

            // INVALID PASSWORD

            boolean shortPasswordRejected = false;

            try {

                authenticator.registerAccount(

                        new AdminIdentity(

                                "001",

                                "Architect",

                                AdminRole.ARCHITECT,

                                true
                        ),

                        new char[]{'a', 'b', 'c'}
                );

            } catch (IllegalArgumentException expected) {

                shortPasswordRejected = true;
            }

            verify(

                    "Short administrative password rejected",

                    shortPasswordRejected
            );

            System.out.println(

                    "=== ALL " + passed
                            + " TESTS PASSED ==="
            );

        } finally {

            Arrays.fill(password, '\0');

            Arrays.fill(wrongPassword, '\0');
        }
    }

    // =====================================================
    // TEST ASSERTIONS
    // =====================================================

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

    // =====================================================
    // CONTROLLABLE TEST CLOCK
    // =====================================================

    /**
     * Represents the mutable clock.
     * Extends <code>Clock</code>.
     */
    private static final class MutableClock
            extends Clock {

        /** Current time stored as <code>Instant</code>. */
        private Instant currentTime;

        /** Zone stored as <code>ZoneId</code>. */
        private final ZoneId zone;

        /**
         * Creates a new <code>MutableClock</code>.
         *
         * @param currentTime current time (<code>Instant</code>)
         * @param zone zone (<code>ZoneId</code>)
         */
        private MutableClock(

                Instant currentTime,

                ZoneId zone

        ) {

            this.currentTime = currentTime;

            this.zone = zone;
        }

        /**
         * Performs the advance operation.
         * Updates <code>currentTime</code>.
         *
         * @param duration duration (<code>Duration</code>)
         */
        public void advance(Duration duration) {

            currentTime =
                    currentTime.plus(duration);
        }

        /**
         * Returns the zone.
         * Reads <code>zone</code>.
         *
         * @return the zone
         */
        @Override
        public ZoneId getZone() {

            return zone;
        }

        /**
         * Returns the result of the with zone operation.
         *
         * @param zone zone (<code>ZoneId</code>)
         * @return the resulting <code>Clock</code> value
         */
        @Override
        public Clock withZone(ZoneId zone) {

            return new MutableClock(
                    currentTime,
                    zone
            );
        }

        /**
         * Returns the result of the instant operation.
         * Reads <code>currentTime</code>.
         *
         * @return the resulting <code>Instant</code> value
         */
        @Override
        public Instant instant() {

            return currentTime;
        }
    }
}
