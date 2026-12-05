package Networking.client;

import Networking.common.Packet;
import Networking.packets.JoinAcceptedPacket;
import Networking.packets.JoinPacket;
import Networking.packets.PingPacket;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.util.Objects;
import java.util.UUID;
import Networking.packets.GameStartPacket;
import Networking.packets.LobbyReturnPacket;

public final class GameClient {
    private static final int CONNECTION_TIMEOUT_MS = 5000;
    private static final int HANDSHAKE_TIMEOUT_MS = 5000;

    public interface PacketListener {
        void onPacket(Packet packet);
        default void onDisconnected() {}
        default void onError(Exception exception) {
            exception.printStackTrace();
        }
    }

    private final String host;
    private final int port;
    private final PacketListener listener;
    private final int handshakeTimeoutMs;
    private volatile boolean connected;
    private volatile int playerID = -1;
    private volatile boolean lobbyState;
    private volatile boolean supportsPing;
    private volatile long measuredPing = -1, lastPongNanos;
    private long pingSequence, pendingNonce, pendingSince;
    private ScheduledExecutorService pingExecutor;
    private volatile UUID profileId;
    private volatile UUID currentMatchId;
    private Socket socket;
    private ObjectInputStream input;
    private ObjectOutputStream output;
    private Thread receiveThread;

    public GameClient(String host, int port, PacketListener listener) {
        this(host, port, listener, HANDSHAKE_TIMEOUT_MS);
    }

    public GameClient(String host, int port, PacketListener listener, int handshakeTimeoutMs) {
        if (handshakeTimeoutMs <= 0) throw new IllegalArgumentException("Invalid handshake timeout");
        this.handshakeTimeoutMs = handshakeTimeoutMs;
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Host cannot be blank");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 1 and 65535");
        }
        this.host = host;
        this.port = port;
        this.listener = listener;
    }

    public void connect(String userName, String computerName, UUID profileId) throws IOException {
        connect(userName, computerName, profileId, null);
    }

    public synchronized void connect(String userName, String computerName, UUID profileId, int[] portrait) throws IOException {
        if (connected) {
            throw new IllegalStateException("Client is already connected");
        }
        Objects.requireNonNull(profileId, "Profile ID cannot be null");
        Socket newSocket = new Socket();
        try {
            try {
                newSocket.connect(new InetSocketAddress(host, port), CONNECTION_TIMEOUT_MS);
            } catch (SocketTimeoutException e) {
                throw new IOException("Connection timed out: " + host + ":" + port, e);
            }
            newSocket.setSoTimeout(handshakeTimeoutMs);
            ObjectOutputStream newOutput = new ObjectOutputStream(newSocket.getOutputStream());
            newOutput.flush();
            ObjectInputStream newInput;
            try {
                newInput = new ObjectInputStream(newSocket.getInputStream());
            } catch (SocketTimeoutException e) {
                throw new IOException("Server did not complete the handshake.", e);
            }
            newSocket.setSoTimeout(0);
            socket = newSocket;
            output = newOutput;
            input = newInput;
            this.profileId = profileId;
            playerID = -1;
            lobbyState = false;
            currentMatchId = null;
            connected = true;
            supportsPing = false;
            measuredPing = -1;
            lastPongNanos = 0;
            receiveThread = new Thread(() -> receiveLoop(newSocket, newInput), "game-client-receiver");
            receiveThread.setDaemon(true);
            receiveThread.start();
            sendPacket(new JoinPacket(computerName, userName, profileId, portrait));
            if (!connected) {
                throw new IOException("Connection lost while sending join request.");
            }
        } catch (IOException | RuntimeException e) {
            connected = false;
            stopPing();
            this.profileId = null;
            playerID = -1;
            lobbyState = false;
            currentMatchId = null;
            try {
                newSocket.close();
            } catch (IOException closeException) {
                e.addSuppressed(closeException);
            }
            socket = null;
            input = null;
            output = null;
            throw e;
        }
    }

    public synchronized void sendPacket(Packet packet) {
        if (!connected || output == null) {
            throw new IllegalStateException("Client is not connected");
        }
        try {
            output.writeObject(packet);
            output.flush();
            output.reset();
        } catch (IOException e) {
            notifyError(e);
            disconnect();
        }
    }

    public synchronized void disconnect() {
        if (!connected && socket == null) {
            return;
        }
        connected = false;
        stopPing();
        lobbyState = false;
        currentMatchId = null;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException e) {
                notifyError(e);
            } finally {
                socket = null;
                input = null;
                output = null;
            }
        }
        if (listener != null) {
            listener.onDisconnected();
        }
    }

    private void receiveLoop(Socket owner, ObjectInputStream currentInput) {
        try {
            while (!owner.isClosed()) {
                Object received = currentInput.readObject();
                if (!(received instanceof Packet packet)) {
                    notifyError(new IOException("Received non-packet data"));
                    continue;
                }
                if (packet instanceof PingPacket pong) {
                    receivePong(owner, pong);
                    continue;
                }
                if (packet instanceof JoinAcceptedPacket acceptedPacket) {
                    playerID = acceptedPacket.getPlayerID();
                    lobbyState = acceptedPacket.supportsLobbyState();
                    startPing(owner, acceptedPacket.supportsPing());
                } else if (packet instanceof GameStartPacket startPacket && startPacket.isConfirmed()) {
                    currentMatchId = startPacket.getMatchId();
                }
                if (listener != null) {
                    listener.onPacket(packet);
                }
                // Clear only after dispatching the matching acknowledgement.
                // STATUS may still arrive afterwards and is routed by match ID in the UI.
                if (packet instanceof LobbyReturnPacket returned && returned.isConfirmed()
                        && returned.getMatchId().equals(currentMatchId)) {
                    currentMatchId = null;
                }
            }
        } catch (ClassNotFoundException | IOException e) {
            if (!owner.isClosed()) {
                notifyError(e);
            }
        } finally {
            synchronized (this) {
                if (socket == owner) disconnect();
            }
        }
    }

    // Round-trip time on the game socket, never on the Swing event dispatch thread.
    private synchronized void startPing(Socket owner, boolean supported) {
        if (!connected || socket != owner) return;
        stopPing();
        supportsPing = supported;
        if (!supported) return;
        pingExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "game-client-latency");
            thread.setDaemon(true);
            return thread;
        });
        pingExecutor.scheduleWithFixedDelay(() -> probe(owner), 0, 2, TimeUnit.SECONDS);
    }

    private synchronized void probe(Socket owner) {
        if (!connected || socket != owner || !supportsPing) return;
        long now = System.nanoTime();
        if (pendingSince != 0 && now - pendingSince < 5_000_000_000L) return;
        pendingNonce = ++pingSequence;
        pendingSince = now;
        try { sendPacket(new PingPacket(pendingNonce)); }
        catch (IllegalStateException ignored) { }
    }

    private synchronized void receivePong(Socket owner, PingPacket pong) {
        if (socket != owner || !connected || pendingSince == 0 || pong.getNonce() != pendingNonce) return;
        long now = System.nanoTime();
        measuredPing = Math.round((now - pendingSince) / 1_000_000.0);
        lastPongNanos = now;
        pendingSince = 0;
    }

    private synchronized void stopPing() {
        if (pingExecutor != null) { pingExecutor.shutdownNow(); pingExecutor = null; }
        supportsPing = false;
        pendingSince = 0;
        measuredPing = -1;
        lastPongNanos = 0;
    }

    public boolean supportsPing() { return supportsPing; }
    public long getPingMillis() {
        long last = lastPongNanos;
        return connected && last != 0 && System.nanoTime() - last < 7_000_000_000L ? measuredPing : -1;
    }

    // ERROR HANDLING
    private void notifyError(Exception exception) {
        if (listener != null) {
            listener.onError(exception);
        }
    }

    public boolean isConnected() { return connected; }
    public int getPlayerID() { return playerID; }
    public boolean supportsLobbyState() { return lobbyState; }
    public UUID getProfileId() { return profileId; }
    public UUID getCurrentMatchId() { return currentMatchId; }
}
