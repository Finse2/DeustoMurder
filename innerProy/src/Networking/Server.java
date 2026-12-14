package Networking;

import Networking.server.GameServer;

/**lightweight wrapper class that exposes some of the functionality defined by the engine GameServer*/
public final class Server {

    /** Serial version uid stored as <code>long</code>. */
    public static final long serialVersionUID = 1L;

    /** Server stored as <code>GameServer</code>. */
    private final GameServer server;

    public java.util.UUID hostTicket() { return server.hostTicket(); }

    /**
     * Creates a new <code>Server</code>.
     * Updates <code>server</code>.
     *
     * @param port port (<code>int</code>)
     */
    public Server(int port) {
        this(port, false);
    }

    /** Creates a server bound to IPv4 loopback when requested by the BLE bridge. */
    public Server(int port, boolean loopbackOnly) {
        server = new GameServer(port, loopbackOnly);
    }

    /**
     * Starts the value or state handled by this method.
     * Delegates to <code>server.start</code>.
     */
    public void start() {
        server.start();
    }

    /**
     * Stops the value or state handled by this method.
     * Delegates to <code>server.stop</code>.
     */
    public void stop() {
        server.stop();
    }

    /**
     * Reports whether running applies.
     * Delegates to <code>server.isRunning</code>.
     *
     * @return whether running applies
     */
    public boolean isRunning() {
        return server.isRunning();
    }

    /**
     * Returns the client count.
     * Delegates to <code>server.getClientCount</code>.
     *
     * @return the client count
     */
    public int getClientCount() {
        return server.getClientCount();
    }

    /**
     * Returns the port.
     * Delegates to <code>server.getPort</code>.
     *
     * @return the port
     */
    public int getPort() {
        return server.getPort();
    }
}
