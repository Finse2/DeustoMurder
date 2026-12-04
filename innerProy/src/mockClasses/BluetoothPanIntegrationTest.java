package mockClasses;

import Networking.Client;
import Networking.NetworkAddressResolver;
import Networking.NetworkAddressResolver.NetworkType;
import Networking.server.GameServer;
import Networking.transport.TcpTransport;
import activation.Screen.Lobby.LobbyControl;
import activation.Screen.ServerCode;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.UUID;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;

/** Headless TCP-over-IP regression; does NOT establish or test a physical Bluetooth link. */
public final class BluetoothPanIntegrationTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        check(NetworkAddressResolver.classifyNetworkType("eth2", "Bluetooth Device (Personal Area Network)", true)
                == NetworkType.BLUETOOTH_PAN, "Windows PAN detection");
        check(NetworkAddressResolver.classifyNetworkType("bnep0", "bnep0", false)
                == NetworkType.BLUETOOTH_PAN, "Linux PAN detection");
        check(NetworkAddressResolver.classifyNetworkType("wlan0", "Wi-Fi", false)
                == NetworkType.WIFI, "Wi-Fi detection regression");
        check(NetworkAddressResolver.classifyNetworkType("en9", "en9", false)
                == NetworkType.OTHER, "Unlabelled adapter must not be guessed as PAN");
        System.out.println("PASS adapter classification");

        String ip = NetworkAddressResolver.resolvePreferred()
                .map(NetworkAddressResolver.NetworkAddress::ipAddress).orElse("127.0.0.1");
        try (ServerSocket server = TcpTransport.listen(0, ip);
             Socket client = TcpTransport.connect(ip, server.getLocalPort(), ip, 5000);
             Socket peer = server.accept()) {
            check(server.getInetAddress().getHostAddress().equals(ip), "listener address");
            check(client.getLocalAddress().getHostAddress().equals(ip), "outgoing source address");
            check(peer.getInetAddress().getHostAddress().equals(ip), "peer source address");
            client.getOutputStream().write(42);
            peer.setSoTimeout(2000);
            check(peer.getInputStream().read() == 42, "byte transmission");
        }
        System.out.println("PASS explicit bind, automatic port, and data transmission on " + ip);

        try (ServerSocket occupied = TcpTransport.listen(0, "127.0.0.1")) {
            try {
                LobbyControl.host(occupied.getLocalPort(), "127.0.0.1").close();
                throw new AssertionError("Expected an occupied-port failure");
            } catch (IOException expected) {
                check(expected.getCause() instanceof IOException, "original bind error lost");
            }
        }
        System.out.println("PASS startup failure surfaced");

        runLobby(null, "127.0.0.1", null); // original mode
        runLobby(ip, ip, ip);                // explicit IP adapter path
        System.out.println("ALL TESTS PASSED (IP simulation, not physical Bluetooth)");
    }

    private static void runLobby(String bind, String host, String source) throws Exception {
        UUID hostId = UUID.randomUUID();
        GameServer server = new GameServer(0, hostId, RandomGenerator.getDefault(), bind);
        Thread thread = new Thread(server::start, "pan-test-server");
        thread.setDaemon(true);
        thread.start();
        ArrayList<Client> clients = new ArrayList<>();
        CompletableFuture<String> chatReceived = new CompletableFuture<>();
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!server.isRunning()) {
                if (!thread.isAlive() || System.nanoTime() >= deadline) {
                    throw new AssertionError("Server failed to start", server.getStartupFailure());
                }
                Thread.sleep(20);
            }
            String code = ServerCode.Encode(host, server.getPort(), "PAN test");
            ServerCode.ServerInfo decoded = ServerCode.decode(code);
            check(decoded.ip().equals(host) && decoded.port() == server.getPort(), "invitation round trip");
            for (int i = 0; i < 4; i++) {
                UUID profile = i == 0 ? hostId : UUID.randomUUID();
                CompletableFuture<Integer> accepted = new CompletableFuture<>();
                Client c = new Client(decoded.ip(), decoded.port(), new Client.Listener() {
                    @Override public void onConnected(int id) { accepted.complete(id); }
                    @Override public void onError(Exception ex) { accepted.completeExceptionally(ex); }
                    @Override public void onChatMessage(int id, String sender, String text) {
                        chatReceived.complete(text);
                    }
                }, source);
                clients.add(c);
                c.connect("Player " + i, "Test computer", profile);
                int id = accepted.get(5, TimeUnit.SECONDS);
                check(server.getProfileId(id).orElseThrow().equals(profile), "profile mismatch");
            }
            check(server.getRegisteredPlayerCount() == 4, "four simultaneous players");
            check(clients.stream().allMatch(Client::isConnected), "a client disconnected");
            clients.getLast().sendChatMessage("PAN transport test");
            check(chatReceived.get(5, TimeUnit.SECONDS).equals("PAN transport test"), "chat packet delivery");
            System.out.println("PASS four-player lobby, invitation, packet handshake and chat ("
                    + (bind == null ? "legacy" : "explicit adapter") + ")");
        } finally {
            // Disconnect guests first; voluntary host disconnect stops the server.
            for (int i = clients.size() - 1; i >= 0; i--) clients.get(i).disconnect();
            server.stop();
            thread.join(5000);
        }
        check(!thread.isAlive(), "server thread did not terminate");
    }
}
