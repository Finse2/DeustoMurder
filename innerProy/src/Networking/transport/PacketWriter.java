package Networking.transport;

import Networking.common.Packet;
import java.io.IOException;
import java.util.concurrent.ArrayBlockingQueue;

/** Bounded FIFO. Only the writer touches the output stream, never the game lock or EDT. */
public final class PacketWriter implements AutoCloseable {
    private record Entry(Packet packet) { }
    private static final Entry END = new Entry(null);
    private final ArrayBlockingQueue<Entry> queue = new ArrayBlockingQueue<>(64);
    interface Sink {
        void write(Packet packet) throws IOException;
        void close();
    }
    private final Sink wire;
    private final Thread worker;
    private boolean closing;

    public PacketWriter(PacketWire wire) {
        this((Sink) wire);
    }

    PacketWriter(Sink wire) {
        this.wire = wire;
        worker = Thread.ofVirtual().name("game-packet-writer").start(this::run);
    }

    public synchronized boolean send(Packet packet) {
        if (closing) return false;
        if (queue.offer(new Entry(packet))) return true;
        close();
        return false;
    }

    /** Flush a rejection, AFK notice or final spectator frame before closing. */
    public synchronized void finish() {
        if (closing) return;
        closing = true;
        if (!queue.offer(END)) close();
    }

    private void run() {
        try {
            for (;;) {
                Entry next = queue.take();
                if (next == END) return;
                wire.write(next.packet());
            }
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException failure) {
            // Closing the transport wakes the reader, which owns session cleanup.
            if (!Thread.currentThread().isInterrupted())
                System.err.println("Packet writer stopped: " + failure.getMessage());
        } finally {
            close();
        }
    }

    @Override public synchronized void close() {
        closing = true;
        queue.clear();
        wire.close();
        if (worker != Thread.currentThread()) worker.interrupt();
    }
}
