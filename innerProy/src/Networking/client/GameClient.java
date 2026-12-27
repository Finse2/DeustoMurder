package Networking.client;

import Networking.common.Packet;
import Networking.packets.JoinAcceptedPacket;
import Networking.packets.JoinPacket;
import Networking.packets.PingPacket;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.io.IOException;
import Networking.transport.PacketWire;
import Networking.transport.PacketWriter;
import Networking.packets.GameActionPacket;
import Networking.common.GameActionType;
import java.net.Socket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.util.Objects;
import java.util.UUID;
import Networking.packets.GameStartPacket;
import Networking.packets.LobbyReturnPacket;

/**
 * Represents the game client.
 */
public final class GameClient {
    /** Connection timeout ms stored as <code>int</code>. */
    private static final int CONNECTION_TIMEOUT_MS = 5000;
    /** Handshake timeout ms stored as <code>int</code>. */
    private static final int HANDSHAKE_TIMEOUT_MS = 5000;

    /**
     * Defines the contract for packet listener.
     */
    public interface PacketListener {
        /**
         * Handles the packet event.
         *
         * @param packet packet (<code>Packet</code>)
         */
        void onPacket(Packet packet);
        /**
         * Handles the disconnected event.
         */
        default void onDisconnected() {}
        /**
         * Handles the error event.
         * Logs the exception through <code>utils.AppLog</code>.
         *
         * @param exception exception (<code>Exception</code>)
         */
        default void onError(Exception exception) {
            utils.AppLog.error(GameClient.class, "Network client error.", exception);
        }
    }

    /** Host stored as <code>String</code>. */
    private final String host;
    /** Port stored as <code>int</code>. */
    private final int port;
    /** Listener stored as <code>PacketListener</code>. */
    private final PacketListener listener;
    private final int handshakeTimeoutMs;
    /** Connected stored as <code>boolean</code>. */
    private volatile boolean connected;
    /** Player ID stored as <code>int</code>. */
    private volatile int playerID = -1;
    /** Lobby state stored as <code>boolean</code>. */
    private volatile boolean lobbyState;
    /** Supports ping stored as <code>boolean</code>. */
    private volatile boolean supportsPing;
    /** Measured ping stored as <code>long</code>. */
    private volatile long measuredPing = -1, lastPongNanos;
    /** Ping sequence stored as <code>long</code>. */
    private long pingSequence, pendingNonce, pendingSince;
    /** Ping executor stored as <code>ScheduledExecutorService</code>. */
    private ScheduledExecutorService pingExecutor;
    /** Profile ID stored as <code>UUID</code>. */
    private volatile UUID profileId;
    /** Current match ID stored as <code>UUID</code>. */
    private volatile UUID currentMatchId;
    /** Socket stored as <code>Socket</code>. */
    private Socket socket;
    private PacketWriter writer;
    private long actionTurn;

    /**
     * Creates a new <code>GameClient</code>.
     *
     * @param host host (<code>String</code>)
     * @param port port (<code>int</code>)
     * @param listener listener to use for notifications
     */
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

    /**
     * Connects the value or state handled by this method.
     * Delegates to <code>connect</code>.
     *
     * @param userName user name (<code>String</code>)
     * @param computerName computer name (<code>String</code>)
     * @param profileId profile ID (<code>UUID</code>)
     * @throws IOException if an input or output operation fails
     */
    public void connect(String userName, String computerName, UUID profileId) throws IOException {
        connect(userName, computerName, profileId, null);
    }

    /**
     * Connects the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @param userName user name (<code>String</code>)
     * @param computerName computer name (<code>String</code>)
     * @param profileId profile ID (<code>UUID</code>)
     * @param portrait portrait (<code>int[]</code>)
     * @throws IOException if an input or output operation fails
     */
    public void connect(String userName, String computerName, UUID profileId, int[] portrait) throws IOException {
        connect(userName, computerName, profileId, portrait, null);
    }

    public synchronized void connect(String userName, String computerName, UUID profileId,
                                     int[] portrait, UUID hostTicket) throws IOException {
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
            if (hostTicket != null && !newSocket.getInetAddress().isLoopbackAddress())
                throw new IOException("Host session requires a local connection");
            PacketWire wire = new PacketWire(newSocket, PacketWire.Receiver.PLAYER, handshakeTimeoutMs);
            socket = newSocket;
            writer = new PacketWriter(wire);
            this.profileId = profileId;
            playerID = -1;
            lobbyState = false;
            currentMatchId = null;
            connected = true;
            supportsPing = false;
            measuredPing = -1;
            lastPongNanos = 0;
            Thread receiveThread = new Thread(() -> receiveLoop(newSocket, wire), "game-client-receiver");
            receiveThread.setDaemon(true);
            receiveThread.start();
            sendPacket(new JoinPacket(computerName, userName, profileId, portrait, hostTicket));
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
            if (writer != null) writer.close();
            writer = null;
            throw e;
        }
    }

    /**
     * Sends the packet.
     * Execution is synchronized on the method's monitor.
     *
     * @param packet packet (<code>Packet</code>)
     */
    public synchronized void sendPacket(Packet packet) {
        if (!connected || writer == null) throw new IllegalStateException("Client is not connected");
        if (packet instanceof GameActionPacket action && action.matchId() == null) {
            if (currentMatchId == null) throw new IllegalStateException("No active match");
            packet = action.forTurn(currentMatchId, actionTurn);
        }
        if (!writer.send(Objects.requireNonNull(packet)))
            throw new IllegalStateException("Connection cannot accept more packets");
    }

    /**
     * Disconnects the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     */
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
                if (writer != null) writer.close();
                writer = null;
            }
        }
        if (listener != null) {
            listener.onDisconnected();
        }
    }

    /**
     * Receives the loop.
     *
     * @param owner owner (<code>Socket</code>)
     * @param wire bounded transport for this connection
     */
    private void receiveLoop(Socket owner, PacketWire wire) {
        try {
            boolean joined = false;
            while (!owner.isClosed()) {
                Packet packet = wire.read(joined ? 30_000 : Math.max(10_000, handshakeTimeoutMs));
                if (!joined && !(packet instanceof JoinAcceptedPacket))
                    throw new IOException(packet instanceof Networking.packets.ChatMessagePacket message
                            ? message.getMessage() : "Join refused");
                if (packet instanceof PingPacket pong) {
                    receivePong(owner, pong);
                    continue;
                }
                synchronized (this) {
                    if (socket != owner || !connected) return;
                    if (packet instanceof JoinAcceptedPacket acceptedPacket) {
                        if (joined) throw new IOException("Duplicate join confirmation");
                        joined = true;
                        playerID = acceptedPacket.getPlayerID();
                        lobbyState = acceptedPacket.supportsLobbyState();
                        startPing(owner, acceptedPacket.supportsPing());
                    } else if (packet instanceof GameStartPacket startPacket && startPacket.isConfirmed()) {
                        currentMatchId = startPacket.getMatchId();
                        actionTurn = 1;
                    } else if (packet instanceof GameActionPacket action
                            && action.getActionType() == GameActionType.TURN_CHANGED) {
                        if (!Objects.equals(currentMatchId, action.matchId()) || action.turn() <= actionTurn)
                            continue;
                        actionTurn = action.turn();
                    }
                }
                if (listener != null) {
                    listener.onPacket(packet);
                }
                // Clear only after dispatching the matching acknowledgement.
                // STATUS may still arrive afterwards and is routed by match ID in the UI.
                if (packet instanceof LobbyReturnPacket returned && returned.isConfirmed()) {
                    synchronized (this) {
                        if (socket == owner && returned.getMatchId().equals(currentMatchId)) currentMatchId = null;
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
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
    /**
     * Starts the ping.
     * Execution is synchronized on the method's monitor.
     *
     * @param owner owner (<code>Socket</code>)
     * @param supported supported (<code>boolean</code>)
     */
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

    /**
     * Performs the probe operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param owner owner (<code>Socket</code>)
     */
    private synchronized void probe(Socket owner) {
        if (!connected || socket != owner || !supportsPing) return;
        long now = System.nanoTime();
        if (pendingSince != 0) {
            if (now - pendingSince >= 15_000_000_000L) disconnect();
            return;
        }
        pendingNonce = ++pingSequence;
        pendingSince = now;
        try { sendPacket(new PingPacket(pendingNonce)); }
        catch (IllegalStateException ignored) { }
    }

    /**
     * Receives the pong.
     * Execution is synchronized on the method's monitor.
     *
     * @param owner owner (<code>Socket</code>)
     * @param pong pong (<code>PingPacket</code>)
     */
    private synchronized void receivePong(Socket owner, PingPacket pong) {
        if (socket != owner || !connected || pendingSince == 0 || pong.getNonce() != pendingNonce) return;
        long now = System.nanoTime();
        measuredPing = Math.round((now - pendingSince) / 1_000_000.0);
        lastPongNanos = now;
        pendingSince = 0;
    }

    /**
     * Stops the ping.
     * Execution is synchronized on the method's monitor.
     */
    private synchronized void stopPing() {
        if (pingExecutor != null) { pingExecutor.shutdownNow(); pingExecutor = null; }
        supportsPing = false;
        pendingSince = 0;
        measuredPing = -1;
        lastPongNanos = 0;
    }

    /**
     * Returns the result of the supports ping operation.
     * Reads <code>supportsPing</code>.
     *
     * @return the result of the check
     */
    public boolean supportsPing() { return supportsPing; }
    /**
     * Returns the ping millis.
     *
     * @return the ping millis
     */
    public long getPingMillis() {
        long last = lastPongNanos;
        return connected && last != 0 && System.nanoTime() - last < 7_000_000_000L ? measuredPing : -1;
    }

    // ERROR HANDLING
    /**
     * Notifies the error.
     *
     * @param exception exception (<code>Exception</code>)
     */
    private void notifyError(Exception exception) {
        if (listener != null) {
            listener.onError(exception);
        }
    }

    /**
     * Reports whether connected applies.
     * Reads <code>connected</code>.
     *
     * @return whether connected applies
     */
    public boolean isConnected() { return connected; }
    /**
     * Returns the player ID.
     * Reads <code>playerID</code>.
     *
     * @return the player ID
     */
    public int getPlayerID() { return playerID; }
    /**
     * Returns the result of the supports lobby state operation.
     * Reads <code>lobbyState</code>.
     *
     * @return the result of the check
     */
    public boolean supportsLobbyState() { return lobbyState; }
    /**
     * Returns the profile ID.
     * Reads <code>profileId</code>.
     *
     * @return the profile ID
     */
    public UUID getProfileId() { return profileId; }
    /**
     * Returns the current match ID.
     * Reads <code>currentMatchId</code>.
     *
     * @return the current match ID
     */
    public UUID getCurrentMatchId() { return currentMatchId; }
}
