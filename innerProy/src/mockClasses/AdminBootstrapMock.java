
package mockClasses;

import administration.AdminBootstrap;
import administration.AdminService;

import administration.authentication.AdminSession;

import java.util.Arrays;
import java.util.UUID;

/**
 * Represents the admin bootstrap mock.
 */
public final class AdminBootstrapMock {

    /** Passed stored as <code>int</code>. */
    private static int passed;

    /**
     * Entry point for <code>AdminBootstrapMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args)
            throws Exception {

        System.out.println(
                "=== ADMINISTRATIVE BOOTSTRAP TEST ==="
        );

        char[] password =
                "Test-Only-Local-Architect".toCharArray();

        String previousProperty =
                System.getProperty(
                        AdminBootstrap.ENABLE_PROPERTY
                );

        AdminService service = null;

        AdminService secondService = null;

        try {

            System.clearProperty(
                    AdminBootstrap.ENABLE_PROPERTY
            );

            verify(
                    "Administrative provisioning disabled by default",
                    AdminBootstrap.provisionIfRequested()
                            .isEmpty()
            );

            service = AdminBootstrap.createLocalService(
                    password
            );

            UUID contextId = service.openContext();

            AdminSession session = service.login(
                    "000",
                    password,
                    contextId
            ).orElseThrow();

            verify(
                    "Local Architect 000 account provisioned",
                    service.isSessionValid(
                            session.getToken(),
                            contextId
                    )
            );

            verify(
                    "Provisioned identity is root",
                    service.getIdentityReport(
                            session.getToken(),
                            contextId
                    ).contains("ROLE ............. ROOT")
            );

            secondService =
                    AdminBootstrap.createLocalService(
                            password
                    );

            UUID secondContext =
                    secondService.openContext();

            verify(
                    "Separate service rejects foreign session",
                    !secondService.isSessionValid(
                            session.getToken(),
                            secondContext
                    )
            );

            service.shutdown();

            verify(
                    "Shutdown revokes administrative session",
                    !service.isSessionValid(
                            session.getToken(),
                            contextId
                    )
            );

            boolean rejected = false;

            try {

                service.openContext();

            } catch (IllegalStateException expected) {

                rejected = true;
            }

            verify(
                    "Closed service rejects new contexts",
                    rejected
            );

            System.out.println(
                    "=== ALL " + passed + " TESTS PASSED ==="
            );

        } finally {

            if (service != null) {

                service.shutdown();
            }

            if (secondService != null) {

                secondService.shutdown();
            }

            Arrays.fill(password, '\0');

            if (previousProperty == null) {

                System.clearProperty(
                        AdminBootstrap.ENABLE_PROPERTY
                );

            } else {

                System.setProperty(
                        AdminBootstrap.ENABLE_PROPERTY,
                        previousProperty
                );
            }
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
