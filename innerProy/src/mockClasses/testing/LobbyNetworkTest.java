package mockClasses.testing;

import Networking.Client;
import Networking.packets.ChatMessagePacket;
import Networking.packets.JoinAcceptedPacket;
import Networking.packets.JoinPacket;
import Networking.packets.LobbyStatePacket;
import Networking.server.GameServer;
import activation.Screen.Lobby.LobbyRoster;
import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** Real loopback, no database, GUI or external server required. */
public final class LobbyNetworkTest {
    private static final class Peer implements Client.Listener, AutoCloseable {
        final UUID profile;
        final Client client;
        final LobbyRoster roster = new LobbyRoster();
        volatile int id = -1;
        volatile LobbyStatePacket last;

        Peer(int port, UUID profile) {
            this.profile = profile;
            client = new Client("127.0.0.1", port, this);
            roster.setPortraitSender(client::updateLobbyPortrait);
        }

        void join() {
            try {
                client.connect("Guest " + profile, "Loopback", profile);
            } catch (Exception exception) {
                throw new AssertionError(exception);
            }
        }

        @Override public void onConnected(int id, boolean supportsState) {
            check(supportsState, "snapshot capability");
            this.id = id;
        }
        @Override public void onLobbyState(LobbyStatePacket state) {
            roster.apply(state, id);
            last = state;
        }
        @Override public void onDisconnected() { roster.disconnect(); }
        @Override public void onGameStarted() { roster.markMatchStarted(); }
        @Override public void onError(Exception error) { /* EOF on shutdown or capacity rejection */ }
        @Override public void close() { client.disconnect(); }

        LobbyRoster.Entry member(UUID profile) {
            return roster.snapshot().stream().filter(m -> profile.equals(m.profileId())).findFirst().orElseThrow();
        }
    }

    public static void main(String[] args) throws Exception {
        int port;
        try (ServerSocket available = new ServerSocket(0)) { port = available.getLocalPort(); }
        UUID hostId = UUID.randomUUID();
        GameServer server = new GameServer(port, hostId, new java.util.Random(7));
        Thread serverThread = new Thread(server::start, "courtyard-loopback");
        serverThread.start();
        List<Peer> peers = new ArrayList<>();
        try {
            await(server::isRunning, "server startup");
            Peer host = new Peer(port, hostId);
            peers.add(host);
            check(host.roster.snapshot().isEmpty(), "empty lobby");
            host.join();
            await(() -> host.roster.snapshot().size() == 1, "host arrival");
            check(host.member(hostId).host() && !host.member(hostId).initiallyPresent(), "authoritative host");
            // This seed draws roles 4 and 5 first, beyond the four physical seat indices.
            check(host.member(hostId).character() == 4, "fifth character can occupy first seat");
            checkLegacyJoin(port, host);
            await(() -> host.roster.snapshot().size() == 1, "legacy departure");

            Peer late = new Peer(port, UUID.randomUUID());
            peers.add(late);
            late.join();
            await(() -> late.roster.snapshot().size() == 2, "late roster");
            check(late.member(hostId).initiallyPresent() && !late.member(late.profile).initiallyPresent(),
                    "late client idles existing host");
            for (int i = 2; i < 4; i++) peers.add(new Peer(port, UUID.randomUUID()));
            CompletableFuture.allOf(peers.subList(2, 4).stream()
                    .map(peer -> CompletableFuture.runAsync(peer::join))
                    .toArray(CompletableFuture[]::new)).get(8, TimeUnit.SECONDS);
            await(() -> peers.stream().allMatch(p -> p.roster.snapshot().size() == 4), "four live rosters");
            Set<Integer> slots = new HashSet<>();
            Set<Integer> characters = new HashSet<>();
            for (Peer member : peers) {
                LobbyRoster.Entry assigned = host.member(member.profile);
                check(assigned.slot() >= 0 && assigned.slot() < 4 && slots.add(assigned.slot()), "unique seat");
                check(assigned.character() >= 0 && assigned.character() < 6
                        && characters.add(assigned.character()), "unique cast member");
                for (Peer observer : peers) {
                    LobbyRoster.Entry seen = observer.member(member.profile);
                    check(seen.slot() == assigned.slot() && seen.character() == assigned.character(),
                            "cross-client seat and cast agreement");
                    check(seen.host() == (member == host), "host flag");
                }
            }
            try (Peer overflow = new Peer(port, UUID.randomUUID())) {
                overflow.join();
                await(overflow.roster::isDisconnected, "fifth client rejection");
                check(overflow.id < 0, "fifth admission");
            }
            List<LobbyRoster.Entry> original = host.roster.snapshot();
            host.roster.apply(host.last, host.id);
            host.roster.apply(new LobbyStatePacket(0, List.of()), host.id);
            check(original == host.roster.snapshot(), "duplicate and stale revisions");

            Peer leaving = peers.get(2);
            Peer other = peers.get(3);
            int oldSlot = host.member(leaving.profile).slot();
            int otherSlot = host.member(other.profile).slot();
            LobbyRoster.Entry lateBefore = host.member(late.profile);
            int hostCharacter = host.member(hostId).character();
            CompletableFuture.allOf(CompletableFuture.runAsync(leaving::close),
                    CompletableFuture.runAsync(other::close)).get(5, TimeUnit.SECONDS);
            await(() -> host.roster.snapshot().size() == 2, "concurrent departures");
            check(host.member(late.profile).slot() == lateBefore.slot()
                    && host.member(late.profile).character() == lateBefore.character()
                    && host.member(hostId).character() == hostCharacter, "survivors retain seats and characters");
            Peer reconnect = new Peer(port, leaving.profile);
            peers.add(reconnect);
            reconnect.join();
            await(() -> host.roster.snapshot().size() == 3 && reconnect.roster.snapshot().size() == 3,
                    "rapid reconnect");
            check(reconnect.id != leaving.id && !host.member(reconnect.profile).initiallyPresent(),
                    "new session for returning profile");
            check(Set.of(oldSlot, otherSlot).contains(host.member(reconnect.profile).slot()), "vacant slot reused");
            int recast = host.member(reconnect.profile).character();
            check(recast == reconnect.member(reconnect.profile).character()
                    && recast != hostCharacter && recast != lateBefore.character(), "new cast assignment");
            check(reconnect.member(hostId).character() == hostCharacter
                    && reconnect.member(late.profile).character() == lateBefore.character(),
                    "late client sees stable cast");

            BufferedImage portrait = new BufferedImage(24, 32, BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = portrait.createGraphics();
            g.setColor(java.awt.Color.GREEN);
            g.fillRect(0, 0, 24, 32);
            g.dispose();
            SwingUtilities.invokeAndWait(() -> late.roster.updateLocalPicture(portrait));
            await(() -> host.member(late.profile).picture() != null, "portrait broadcast");
            check(host.member(late.profile).picture().getRGB(24, 24) == java.awt.Color.GREEN.getRGB(),
                    "correct updated thumbnail");
            check(host.member(host.profile).picture() == null, "other profiles untouched");

            host.client.startGame();
            await(() -> host.roster.isMatchStarted() && reconnect.roster.isMatchStarted()
                    && late.roster.isMatchStarted(), "match start during reconnect arrival");
            host.close();
            await(() -> peers.stream().allMatch(p -> p.roster.isDisconnected()), "host shutdown");
            await(() -> peers.stream().allMatch(p -> p.roster.snapshot().isEmpty()), "disconnected rosters");
            System.out.println("PASS lobby loopback, four seats, six-character casting, legacy peer, late join, avatars, reconnect, start, shutdown");
        } finally {
            for (Peer peer : peers) peer.close();
            server.stop();
            serverThread.join(5000);
            check(!serverThread.isAlive(), "server shutdown");
        }
    }

    private static void checkLegacyJoin(int port, Peer host) throws Exception {
        try (Socket socket = new Socket("127.0.0.1", port)) {
            socket.setSoTimeout(4000);
            ObjectOutputStream output = new ObjectOutputStream(socket.getOutputStream());
            output.flush();
            ObjectInputStream input = new ObjectInputStream(socket.getInputStream());
            UUID legacyId = UUID.randomUUID();
            output.writeObject(new JoinPacket("Legacy-PC", "Legacy", legacyId));
            output.flush();
            check(input.readObject() instanceof JoinAcceptedPacket accepted && !accepted.supportsLobbyState(),
                    "legacy negotiation");
            input.readObject(); // Existing host (the original PlayerJoinedPacket).
            check(input.readObject() instanceof ChatMessagePacket, "original system message");
            await(() -> host.roster.snapshot().stream().anyMatch(m -> legacyId.equals(m.profileId())), "legacy arrival");
            check(host.member(legacyId).character() == 5, "sixth character can occupy second seat");
        }
    }

    private static void await(BooleanSupplier condition, String detail) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() >= deadline) throw new AssertionError("Timeout: " + detail);
            Thread.sleep(10);
        }
    }

    private static void check(boolean ok, String detail) {
        if (!ok) throw new AssertionError(detail);
    }
}
