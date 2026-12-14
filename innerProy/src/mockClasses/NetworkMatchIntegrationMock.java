
package mockClasses;

import Networking.Client;
import administration.AdminBootstrap;
import administration.AdminService;
import administration.commands.AdminCommandContext;
import administration.commands.AdminCommandManager;
import utils.AllPaths.BoardRooms;
import Networking.server.GameServer;

import Networking.match.NetworkMatchResult;
import Networking.packets.GameStartPacket;

import java.net.ServerSocket;
import java.util.UUID;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Represents the network match integration mock.
 */
public final class NetworkMatchIntegrationMock {
    public record Solution(String actor, String weapon, String room) {}

    /** Arrange a legal accusation through the local test administrator, then use the real client. */
    public static Solution solveMatch(Client accuser, int investigator) throws Exception {
        char[] password = "Network-Mock-Only-Local-Administrator".toCharArray();
        AdminService admin = AdminBootstrap.createLocalService(password);
        UUID adminContext = admin.openContext();
        String actor, weapon, room;
        try {
            AdminCommandManager commands = new AdminCommandManager(admin);
            AdminCommandContext context = AdminCommandContext.fromSession(
                    admin.login("000", password, adminContext).orElseThrow());
            var solution = commands.execute("REVEAL_SOLUTION", context);
            check(solution.success(), "Could not read the authoritative solution for the test: " + solution.output());
            actor = solutionPart(solution.output(), "SUSPECT: ");
            weapon = solutionPart(solution.output(), "WEAPON: ");
            room = solutionPart(solution.output(), "ROOM: ");
            var teleport = commands.execute("TELEPORT " + investigator + " " + BoardRooms.NAME_SALA_ACUSACION, context);
            check(teleport.success(), "Could not arrange accusation test position: " + teleport.output());
            accuser.makeAccusation(actor, weapon, room);
            return new Solution(actor, weapon, room);
        } finally {
            java.util.Arrays.fill(password, '\0');
            admin.closeContext(adminContext);
        }
    }

    private static void await(java.util.function.BooleanSupplier condition) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() >= end) throw new AssertionError("Lobby transition timed out");
            Thread.sleep(10);
        }
    }


    /**
     * Entry point for <code>NetworkMatchIntegrationMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args)
            throws Exception {

        System.out.println(
                "=== NETWORK MATCH INTEGRATION TEST ==="
        );

        UUID hostId = UUID.randomUUID();
        UUID guestId = UUID.randomUUID();

        // Automatically select an available port.

        int port;

        try (ServerSocket socket = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {

            port = socket.getLocalPort();
        }

        GameServer server =
                new GameServer(port, hostId, java.util.random.RandomGenerator.getDefault(), true);

        Thread serverThread = new Thread(
                server::start,
                "match-integration-server"
        );

        serverThread.setDaemon(true);

        // CONNECTION FUTURES

        CompletableFuture<Integer> hostConnected =
                new CompletableFuture<>();

        CompletableFuture<Integer> guestConnected =
                new CompletableFuture<>();

        // MATCH START FUTURES

        CompletableFuture<GameStartPacket> hostStarted =
                new CompletableFuture<>();

        CompletableFuture<GameStartPacket> guestStarted =
                new CompletableFuture<>();

        // MATCH RESULT FUTURES

        CompletableFuture<NetworkMatchResult> hostResult =
                new CompletableFuture<>();

        CompletableFuture<NetworkMatchResult> guestResult =
                new CompletableFuture<>();

        // AUTHORIZATION FUTURES

        CompletableFuture<Void> unauthorizedStart =
                new CompletableFuture<>();

        CompletableFuture<Void> unauthorizedFinish =
                new CompletableFuture<>();

        CompletableFuture<Void> rejectedHostFinish = new CompletableFuture<>();
        final String rejectedCompletion = "Only a verified server-side accusation or elimination can end the match.";

        // CREATE HOST CLIENT

        Client host = new Client(

                "127.0.0.1",
                port,

                new Client.Listener() {

                    @Override
                    public void onConnected(int playerID) {

                        hostConnected.complete(playerID);
                    }

                    @Override
                    public void onGameStarted(
                            GameStartPacket packet
                    ) {

                        hostStarted.complete(packet);
                    }

                    @Override
                    public void onMatchCompleted(
                            NetworkMatchResult result
                    ) {

                        hostResult.complete(result);
                    }
                }
        );

        // CREATE GUEST CLIENT

        Client guest = new Client(

                "127.0.0.1",
                port,

                new Client.Listener() {

                    @Override
                    public void onConnected(int playerID) {

                        guestConnected.complete(playerID);
                    }

                    @Override
                    public void onGameStarted(
                            GameStartPacket packet
                    ) {

                        guestStarted.complete(packet);
                    }

                    @Override
                    public void onMatchCompleted(
                            NetworkMatchResult result
                    ) {

                        guestResult.complete(result);
                    }
                }
        );

        // LISTEN FOR AUTHORIZATION ERRORS

        guest.addChatPacketListener(packet -> {

            if ("Only the host can start the game."
                    .equals(packet.getMessage())) {

                unauthorizedStart.complete(null);
            }

            if (rejectedCompletion.equals(packet.getMessage())) {

                unauthorizedFinish.complete(null);
            }
        });

        host.addChatPacketListener(packet -> {
            if (rejectedCompletion.equals(packet.getMessage())) rejectedHostFinish.complete(null);
        });

        serverThread.start();

        try {

            // TEST 1: SERVER STARTUP

            long deadline =
                    System.nanoTime()
                            + TimeUnit.SECONDS.toNanos(5);

            while (!server.isRunning()) {

                if (System.nanoTime() >= deadline) {

                    throw new AssertionError(
                            "Server startup timed out."
                    );
                }

                Thread.sleep(25);
            }

            pass("Server startup");

            // TEST 2: CONNECT BOTH PLAYERS

            host.connectAsHost(server.hostTicket(), "Host Detective", "Host-PC", hostId, null);

            guest.connect(
                    "Guest Detective",
                    "Guest-PC",
                    guestId
            );

            int hostSessionId =
                    hostConnected.get(
                            5,
                            TimeUnit.SECONDS
                    );

            int guestSessionId =
                    guestConnected.get(
                            5,
                            TimeUnit.SECONDS
                    );

            check(

                    hostSessionId != guestSessionId

                            && server.getConnectedProfiles()
                            .size() == 2,

                    "Participants were not registered."
            );

            pass("Both participants connected");

            // TEST 3: UNAUTHORIZED MATCH START

            guest.startGame();

            unauthorizedStart.get(
                    5,
                    TimeUnit.SECONDS
            );

            check(

                    !hostStarted.isDone()

                            && !guestStarted.isDone(),

                    "Guest started an unauthorized match."
            );

            pass("Unauthorized match start rejected");

            // TEST 4: HOST STARTS MATCH

            host.startGame();

            GameStartPacket first =
                    hostStarted.get(
                            5,
                            TimeUnit.SECONDS
                    );

            GameStartPacket second =
                    guestStarted.get(
                            5,
                            TimeUnit.SECONDS
                    );

            check(

                    first.isConfirmed()

                            && second.isConfirmed(),

                    "Match start was not confirmed."
            );

            pass("Host successfully starts match");

            // TEST 5: SHARED MATCH UUID

            check(

                    first.getMatchId()
                            .equals(second.getMatchId())

                            && first.getMatchId()
                            .equals(host.getCurrentMatchId())

                            && first.getMatchId()
                            .equals(guest.getCurrentMatchId()),

                    "Clients received different match IDs."
            );

            pass("Both clients received identical match UUID");

            System.out.println(
                    "Match UUID: " + first.getMatchId()
            );

            // TEST 6: HOST IDENTITY

            check(

                    hostId.equals(first.getHostId())

                            && hostId.equals(second.getHostId()),

                    "Invalid host identity."
            );

            pass("Correct host identity transmitted");

            // TEST 7: UNAUTHORIZED COMPLETION

            guest.endGame(

                    guestSessionId,

                    "Guest Detective",

                    "Character A",

                    "Weapon A",

                    "Room A"
            );

            unauthorizedFinish.get(
                    5,
                    TimeUnit.SECONDS
            );

            check(

                    server.getCompletedMatch().isEmpty()

                            && !hostResult.isDone()

                            && !guestResult.isDone(),

                    "Guest finalized the match."
            );

            pass("Guest cannot forge match completion");

            // A host is also a client and must not be trusted to select a winner.
            host.endGame(guestSessionId, "Guest Detective", "Character A", "Weapon A", "Room A");
            rejectedHostFinish.get(5, TimeUnit.SECONDS);
            check(server.getCompletedMatch().isEmpty() && !hostResult.isDone() && !guestResult.isDone(),
                    "Host forged the result.");
            pass("Host cannot forge match completion");

            // Use authorized local administration ONLY to arrange a deterministic test position
            // and retrieve the real solution. Finalization still goes through a real client
            // accusation packet and the server's own validation, not FORCE_WIN or reflection.
            int investigator = first.getCurrentPlayerID();
            check(investigator == hostSessionId || investigator == guestSessionId, "Invalid active player");
            UUID expectedWinner = investigator == hostSessionId ? hostId : guestId;
            UUID expectedLoser = investigator == hostSessionId ? guestId : hostId;
            Client accuser = investigator == hostSessionId ? host : guest;
            Solution expected = solveMatch(accuser, investigator);

            NetworkMatchResult result1 =
                    hostResult.get(
                            5,
                            TimeUnit.SECONDS
                    );

            NetworkMatchResult result2 =
                    guestResult.get(
                            5,
                            TimeUnit.SECONDS
                    );

            check(

                    result1.winnerId()
                            .equals(expectedWinner),

                    "Incorrect winner."
            );

            pass("Verified server-side accusation completes match");

            // TEST 9: IDENTICAL FINAL RESULTS

            check(

                    result1.equals(result2)

                            && result1.equals(

                            server.getCompletedMatch()
                                    .orElseThrow()
                    ),

                    "Completed results differ."
            );

            pass("Identical final results received");

            // TEST 10: PARTICIPANT OUTCOMES

            check(

                    result1.getPlayer(expectedLoser)

                            .orElseThrow()

                            .hasLost()

                            && result1.getPlayer(expectedWinner)

                            .orElseThrow()

                            .hasWon(),

                    "Incorrect participant outcomes."
            );

            pass("Winner and loser correctly assigned");

            // TEST 11: MATCH UUID PRESERVED

            check(

                    result1.matchId()
                            .equals(first.getMatchId()),

                    "Match ID changed during completion."
            );

            pass("Match UUID preserved throughout lifecycle");

            // TEST 12: FINAL SOLUTION

            check(

                    expected.actor().equals(result1.murderer())

                            && expected.weapon().equals(result1.weapon())

                            && expected.room().equals(result1.room()),

                    "Murder solution was not preserved."
            );

            pass("Final murder solution transmitted");

            // PRINT FINAL MATCH INFORMATION

            System.out.println();
            System.out.println("=== FINAL MATCH RESULT ===");

            System.out.println(
                    "Match ID: " + result1.matchId()
            );

            System.out.println(
                    "Host ID: " + result1.hostId()
            );

            System.out.println(
                    "Winner ID: " + result1.winnerId()
            );

            System.out.println(
                    "Winner: " + result1.getWinnerName()
            );

            System.out.println(
                    "Duration: "
                            + result1.durationMillis()
                            + " ms"
            );

            System.out.println(
                    "Participants: "
                            + result1.getPlayerCount()
            );

            System.out.println(
                    "Murderer: " + result1.murderer()
            );

            System.out.println(
                    "Weapon: " + result1.weapon()
            );

            System.out.println(
                    "Room: " + result1.room()
            );

            System.out.println();

            for (var player : result1.players()) {

                System.out.println(

                        player.displayName()

                                + " | "

                                + player.profileId()

                                + " | "

                                + player.result()
                );
            }

            System.out.println();
            host.requestLobbyReturn(result1.matchId());
            guest.requestLobbyReturn(result1.matchId());
            await(() -> host.getCurrentMatchId() == null && guest.getCurrentMatchId() == null);
            host.startGame(false, 1, "DETECTIVE");
            await(() -> host.getCurrentMatchId() != null
                    && host.getCurrentMatchId().equals(guest.getCurrentMatchId()));
            check(!result1.matchId().equals(host.getCurrentMatchId()), "Rematch must have a new UUID");
            pass("Both players returned and started a fresh practice match with AI");
            System.out.println("All assertions passed.");

        } finally {

            guest.disconnect();

            host.disconnect();

            server.stop();

            serverThread.join(5000);
        }
    }

    /**
     * Checks the value or state handled by this method.
     *
     * @param condition condition (<code>boolean</code>)
     * @param message message (<code>String</code>)
     */
    private static String solutionPart(String output, String prefix) {
        return output.lines().filter(line -> line.startsWith(prefix))
                .map(line -> line.substring(prefix.length()).strip()).filter(value -> !value.isEmpty())
                .findFirst().orElseThrow(() -> new AssertionError("Missing " + prefix + " in solution"));
    }

    private static void check(
            boolean condition,
            String message
    ) {

        if (!condition) {

            throw new AssertionError(message);
        }
    }

    /**
     * Performs the pass operation.
     * Delegates to <code>System.out.println</code>.
     *
     * @param message message (<code>String</code>)
     */
    private static void pass(String message) {

        System.out.println(
                "[PASS] " + message
        );
    }
}
