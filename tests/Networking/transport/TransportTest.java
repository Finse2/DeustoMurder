package Networking.transport;

import Networking.common.Packet;
import Networking.packets.*;
import Networking.client.GameClient;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import javax.swing.SwingUtilities;

import static Networking.transport.PacketWire.Receiver.*;
import static java.io.ObjectInputFilter.Status.*;

public final class TransportTest {
    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private record Info(Class<?> serialClass, long arrayLength, long depth, long references,
                        long streamBytes) implements ObjectInputFilter.FilterInfo { }

    private static void filters() {
        check(PacketWire.filter(SERVER, new Info(JoinPacket.class,-1,1,1,1)) == ALLOWED, "join");
        check(PacketWire.filter(PLAYER, new Info(JoinPacket.class,-1,1,1,1)) == REJECTED, "direction");
        check(PacketWire.filter(SPECTATOR, new Info(GameStartPacket.class,-1,1,1,1)) == REJECTED, "private hand");
        for (var receiver : PacketWire.Receiver.values()) {
            for (Info info : List.of(new Info(Date.class,-1,1,1,1), new Info(int[].class,2305,1,1,1),
                    new Info(null,-1,15,1,1), new Info(null,-1,1,1025,1),
                    new Info(null,-1,1,1,131073))) {
                check(PacketWire.filter(receiver, info) == REJECTED, "filter limit " + receiver);
            }
        }
        System.out.println("PASS direction, class, array, depth, reference and byte limits");
    }

    private static void writer() throws Exception {
        CountDownLatch blocked = new CountDownLatch(1);
        CountDownLatch released = new CountDownLatch(1);
        PacketWriter.Sink slow = new PacketWriter.Sink() {
            public void write(Packet packet) {
                blocked.countDown();
                try { released.await(4, TimeUnit.SECONDS); }
                catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
            }
            public void close() { released.countDown(); }
        };
        List<Long> received = new CopyOnWriteArrayList<>();
        CountDownLatch flushed = new CountDownLatch(1);
        PacketWriter.Sink fast = new PacketWriter.Sink() {
            public void write(Packet packet) { received.add(((PingPacket) packet).getNonce()); }
            public void close() { flushed.countDown(); }
        };
        try (PacketWriter a = new PacketWriter(slow); PacketWriter b = new PacketWriter(fast)) {
            a.send(new PingPacket(1));
            check(blocked.await(2, TimeUnit.SECONDS), "slow writer engaged");
            SwingUtilities.invokeAndWait(() -> {
                check(a.send(new PingPacket(2)), "enqueue from EDT");
                for (int i=1; i<=3; i++) check(b.send(new PingPacket(i)), "ordered sends");
                b.finish();
            });
            check(flushed.await(2, TimeUnit.SECONDS) && received.equals(List.of(1L,2L,3L)), "FIFO drain");
            check(released.getCount() == 1, "other client progressed during stall");
            for (int i=0; i<63; i++) check(a.send(new PingPacket(i)), "queue capacity");
            check(!a.send(new PingPacket(99)) && released.getCount() == 0, "bounded overflow closes only slow writer");
        }
        System.out.println("PASS EDT enqueue, isolated stalled writer, FIFO drain and bounded overflow");
    }

    private static void heartbeat() throws Exception {
        // A cooperative loopback peer completes negotiation and then simulates a lost return path.
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            CountDownLatch closed = new CountDownLatch(1);
            GameClient client = new GameClient("127.0.0.1", server.getLocalPort(), new GameClient.PacketListener() {
                public void onPacket(Packet p) {}
                public void onDisconnected() { closed.countDown(); }
            });
            FutureTask<Void> connect = new FutureTask<>(() -> {
                client.connect("Local", "Local", UUID.randomUUID());
                return null;
            });
            Thread.startVirtualThread(connect);
            server.setSoTimeout(3000);
            try (Socket socket = server.accept()) {
                PacketWire peer = new PacketWire(socket, SERVER, 3000);
                connect.get(3, TimeUnit.SECONDS);
                check(peer.read(3000) instanceof JoinPacket, "join");
                peer.write(new JoinAcceptedPacket(1, true));
                check(peer.read(3000) instanceof PingPacket, "first heartbeat");
                check(closed.await(21, TimeUnit.SECONDS) && !client.isConnected(), "heartbeat timeout");
            } finally { client.disconnect(); }
        }
        System.out.println("PASS missed heartbeat closes the client");
    }

    public static void main(String[] args) throws Exception {
        filters();
        writer();
        heartbeat();
    }
}
