
package mockClasses;

import Networking.Client;
import Networking.server.GameServer;

import administration.AdminBootstrap;
import administration.AdminService;

import administration.commands.AdminCommandContext;
import administration.commands.AdminCommandManager;

import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * Represents the admin server mock.
 */
public final class AdminServerMock {

    /** Passed stored as <code>int</code>. */
    private static int passed;

    /**
     * Entry point for <code>AdminServerMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args)
            throws Exception {

        System.out.println(
                "=== ADMINISTRATIVE SERVER INTEGRATION TEST ==="
        );

        char[] password =
                "Test-Only-Local-Architect".toCharArray();

        AdminService service =
                AdminBootstrap.createLocalService(password);

        AdminCommandManager commands =
                new AdminCommandManager(service);

        UUID contextId = service.openContext();

        UUID hostId = UUID.randomUUID();

        UUID guestId = UUID.randomUUID();

        GameServer server = new GameServer(0, hostId, java.util.random.RandomGenerator.getDefault(), true);

        Thread serverThread = new Thread(
                server::start,
                "admin-server-test"
        );

        serverThread.setDaemon(true);

        Client host = null;

        Client guest = null;

        try {

            AdminCommandContext context =
                    AdminCommandContext.fromSession(

                            service.login(
                                    "000",
                                    password,
                                    contextId
                            ).orElseThrow()
                    );

            // OFFLINE SERVER

            verify(

                    "Offline server detected",

                    commands.execute("SERVER", context)

                            .output()

                            .contains(
                                    "NO UNIQUE LOCAL SERVER"
                            )
            );

            verify(

                    "Unauthenticated server command rejected",

                    !commands.execute("SERVER", null)
                            .success()
            );

            // START SERVER

            serverThread.start();

            await(

                    () -> commands.execute("SERVER", context)

                            .output()

                            .contains("ONLINE")
            );

            verify(

                    "Running server automatically registered",

                    server.isRunning()
            );

            verify(

                    "Correct listening port reported",

                    commands.execute("SERVER", context)

                            .output()

                            .contains(
                                    String.valueOf(server.getPort())
                            )
            );

            verify(

                    "Empty player directory",

                    commands.execute("PLAYERS", context)

                            .output()

                            .contains("REGISTERED PLAYERS: 0")
            );

            verify(

                    "Idle match correctly reported",

                    commands.execute("MATCH", context)

                            .output()

                            .contains("IDLE")
            );

            // CONNECT CLIENTS

            host = new Client(
                    "127.0.0.1",
                    server.getPort()
            );

            guest = new Client(
                    "127.0.0.1",
                    server.getPort()
            );

            host.connectAsHost(server.hostTicket(), "Host Detective", "Host-PC", hostId, null);

            await(
                    () -> server.getRegisteredPlayerCount() == 1
            );

            guest.connect(
                    "Guest Detective",
                    "Guest-PC",
                    guestId
            );

            await(
                    () -> server.getRegisteredPlayerCount() == 2
            );

            String players = commands

                    .execute("PLAYERS", context)

                    .output();

            verify(

                    "Host appears in player directory",

                    players.contains(
                            "Host Detective [HOST]"
                    )
            );

            verify(

                    "Guest appears in player directory",

                    players.contains("Guest Detective")
            );

            verify(

                    "Permanent profile IDs not disclosed",

                    !players.contains(hostId.toString())

                            && !players.contains(guestId.toString())
            );

            // START MATCH

            host.startGame();

            await(

                    () -> commands.execute("MATCH", context)

                            .output()

                            .contains("IN_PROGRESS")
            );

            verify(

                    "Active investigation correctly reported",

                    commands.execute("MATCH", context)

                            .output()

                            .contains("IN_PROGRESS")
            );

            verify(

                    "Report describes local administrative overrides",

                    commands.execute("MATCH", context)

                            .output()

                            .contains("RULE OVERRIDES ........ LOCAL ADMIN")
            );

            // STOP SERVER

            guest.disconnect();

            host.disconnect();

            server.stop();

            serverThread.join(5000);

            verify(

                    "Stopped server removed from registry",

                    commands.execute("SERVER", context)

                            .output()

                            .contains(
                                    "NO UNIQUE LOCAL SERVER"
                            )
            );

            // REVOKE ADMINISTRATIVE SESSION

            commands.execute("LOGOUT", context);

            verify(

                    "Logged-out administrator denied server access",

                    !commands.execute("SERVER", context)
                            .success()
            );

            System.out.println(

                    "=== ALL " + passed + " TESTS PASSED ==="
            );

        } finally {

            if (guest != null) {

                guest.disconnect();
            }

            if (host != null) {

                host.disconnect();
            }

            server.stop();

            serverThread.join(5000);

            service.shutdown();

            Arrays.fill(password, '\0');
        }
    }

    // WAIT FOR NETWORK OPERATIONS

    /**
     * Performs the await operation.
     *
     * @param condition condition (<code>BooleanSupplier</code>)
     * @throws InterruptedException if the executing thread is interrupted
     */
    private static void await(
            BooleanSupplier condition
    ) throws InterruptedException {

        long deadline = System.nanoTime()

                + TimeUnit.SECONDS.toNanos(10);

        while (!condition.getAsBoolean()) {

            if (System.nanoTime() >= deadline) {

                throw new AssertionError(
                        "Network operation timed out."
                );
            }

            Thread.sleep(25);
        }
    }

    // TEST ASSERTIONS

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
