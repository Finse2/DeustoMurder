package Networking;

import Networking.server.GameServer;

import java.io.Serial;
import java.io.Serializable;

/**
 * {@code Lightweight wrapper class} that exposes some of the functionality defined by {@link GameServer}.<br>
 *<br>
 * Simplifies server management by providing methods to :<br>
 *      -->     manage the stages of the servers existence : <br>
 *                - from its creation to its shutdown.<br>
 *      -->     retrieve information about its current state.<br>
 * @see GameServer
 */
public final class Server implements Serializable {

    /** Serial version identifier. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** Underlying server instance responsible for managing network connections. */
    private final GameServer server;

    /**
     * Creates a new server instance configured that receives as a parameter the specified port
     * @param port port on which the server will listen
     * @see GameServer#GameServer(int)
     */
    public Server(int port) {
        server = new GameServer(port);
    }

    /**Starts the underlying server (allowing clients to establish connections).
     * @see GameServer#start()*/
    public void start() {
        server.start();
    }

    /**Stops the underlying server.
     * @see GameServer#stop()*/
    public void stop() {
        server.stop();
    }

    /**
     * Checks whether the underlying server instance is currently running.
     * @return {@code true} if the server instance is running, {@code false} otherwise
     * @see GameServer#isRunning()
     */
    public boolean isRunning() {
        return server.isRunning();
    }

    /**
     * Retrieves number of clients currently connected to the server.
     * @return number of connected clients
     * @see GameServer#getClientCount()
     */
    public int getClientCount() {
        return server.getClientCount();
    }

    /**
     * Retrieves the port associated with the underlying server.
     * @return server port number
     * @see GameServer#getPort()
     */
    public int getPort() {
        return server.getPort();
    }
}
