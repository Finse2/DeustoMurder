package Networking.server;

import Networking.Client;
import Networking.common.GameActionType;
import Networking.packets.*;
import Networking.transport.PacketWire;

import java.net.Socket;
import java.util.UUID;
import java.util.Random;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

public final class MatchLifecycleTest {
    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > end) throw new AssertionError("Timed out waiting for state transition");
            Thread.sleep(10);
        }
    }

    private static final class Peer implements Client.Listener {
        final Client client;
        volatile GameStartPacket start;
        volatile GameActionPacket timer;
        volatile int rolls;
        volatile int changes;
        volatile String chat;
        Peer(int port) { client = new Client("127.0.0.1", port, this); }
        public boolean defersReady() { return true; }
        public void onGameStarted(GameStartPacket packet) { start = packet; }
        public void onChatMessage(int id, String sender, String line) { chat = line; }
        public void onGameAction(GameActionPacket p) {
            switch (p.getActionType()) {
                case TURN_TIMER_UPDATE -> timer = p;
                case DICE_RESULT -> rolls++;
                case TURN_CHANGED -> changes++;
                default -> { }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        UUID hostId = UUID.randomUUID();
        GameServer server = new GameServer(0, hostId, new Random(7), true);
        check(!server.canBindHost(true, null) && !server.canBindHost(false, server.hostTicket())
                && server.canBindHost(true, server.hostTicket()), "local host capability required");
        Thread thread = Thread.ofPlatform().daemon().start(server::start);
        await(server::isRunning);
        Peer h = new Peer(server.getPort()), g = new Peer(server.getPort());
        try {
            h.client.connectAsHost(server.hostTicket(), "Host", "PC", hostId, null);
            await(() -> h.client.getPlayerID() > 0);
            check(!server.canBindHost(true, server.hostTicket()), "host bound once");
            g.client.connect("Guest", "PC", UUID.randomUUID());
            await(() -> g.client.getPlayerID() > 0);
            h.client.startGame(true);
            await(() -> h.start != null && g.start != null);
            UUID match = h.start.getMatchId();
            Peer first = h.start.getCurrentPlayerID() == h.client.getPlayerID() ? h : g;
            Peer other = first == h ? g : h;
            first.client.ready(match);
            first.client.ready(match);
            first.client.sendGameAction(GameActionType.ROLL_DICE, 0, 0);
            first.client.sendChatMessage("still preparing");
            await(() -> "still preparing".equals(other.chat));
            check(other.timer == null && other.rolls == 0, "no clock or move before all humans are ready");
            if (args.length > 0 && args[0].equals("--timeout")) {
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(35);
                while (other.timer == null && System.nanoTime() < deadline) Thread.sleep(25);
                check(other.timer != null, "preparation deadline released");
                System.out.println("PASS missing acknowledgment cannot stall the lobby");
            } else {
                other.client.ready(match);
            }
            await(() -> h.timer != null && g.timer != null);
            check(h.timer.getX() == 150 && g.timer.getX() == 150, "full turn");
            System.out.println("PASS host binding, duplicate readiness, action barrier and full opening turn");

            try (Socket socket = new Socket("127.0.0.1", server.getPort())) {
                PacketWire wire = new PacketWire(socket, PacketWire.Receiver.SPECTATOR, 3000);
                wire.write(new SpectatorRequestPacket());
                SpectatorSnapshotPacket reply = (SpectatorSnapshotPacket) wire.read(3000);
                check(reply.status() == SpectatorSnapshotPacket.LIVE
                        && reply.publicFrame().pieces().size() == 2, "public frame");
            }
            System.out.println("PASS spectator frame over loopback");

            GameActionPacket old = new GameActionPacket(GameActionType.ROLL_DICE,
                    first.client.getPlayerID(), 0, 0).forTurn(match, 1);
            check(!old.belongsTo(UUID.randomUUID(), 1) && !old.belongsTo(match, 2)
                    && old.belongsTo(match, 1), "match and turn binding");
            first.client.sendGameAction(GameActionType.ROLL_DICE, 0, 0);
            first.client.sendGameAction(GameActionType.END_TURN, 0, 0);
            await(() -> other.changes == 1);
            other.client.sendGameAction(GameActionType.ROLL_DICE, 0, 0);
            await(() -> first.rolls == 2);
            System.out.println("PASS stale action checks and consecutive legal turns");
        } finally {
            g.client.disconnect();
            h.client.disconnect();
            server.stop();
            thread.join(5000);
            check(!thread.isAlive(), "server shutdown");
        }
    }
}
