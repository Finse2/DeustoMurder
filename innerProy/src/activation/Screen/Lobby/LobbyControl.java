package activation.Screen.Lobby;
import Networking.Server;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
/**
 * The LobbyControl class is responsible for managing the server-side control of a game lobby.
 * It provides methods to host a server, check its running status, and retrieve the number of connected clients.
 * The class implements AutoCloseable to ensure proper resource management by stopping the server when no longer needed.
 */
public final class LobbyControl implements AutoCloseable {

        /** Server stored as <code>Server</code>. */
        private final Server server;

        public java.util.UUID hostTicket() { return server.hostTicket(); }
        /** Server thread stored as <code>Thread</code>. */
        private final Thread serverThread;
        private Networking.bluetooth.BluetoothBridge bluetooth;
/**
         * Private constructor for the LobbyControl class.
         * Initializes the server and its associated thread.
         *
         * @param server The Server instance that manages the game lobby.
         * @param serverThread The Thread instance that runs the server.
         */
        private LobbyControl(Server server, Thread serverThread) {
            this.server = server;
            this.serverThread = serverThread;
        }
/**
         * Hosts a server on the specified port and returns a LobbyControl instance to manage it.
         * The method starts the server in a separate thread and waits for it to be fully running.
         *
         * @param port The port number on which to host the server.
         * @return A LobbyControl instance that manages the hosted server.
         * @throws IOException If an error occurs while starting the server or if the port is already in use.
         */
        public static LobbyControl host(int port) throws IOException {
            return host(port, false);
        }

        public static LobbyControl host(int port, boolean loopbackOnly) throws IOException {
            Server server = new Server(port, loopbackOnly);
            Thread thread = new Thread(server::start, "DeustoCluedo-server-01");
            thread.setDaemon(true);
            thread.start();

            long timeout = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            try {
                while (!server.isRunning()) {
                    if (!thread.isAlive()) {
                        throw new IOException("Server failed to start. Port already in use");
                    }

                    if (System.nanoTime() >= timeout) {
                        throw new IOException("Timeout while starting the server");
                    }
                    Thread.sleep(25);
                    }
                } catch (InterruptedException e){
                Thread.currentThread().interrupt();
                server.stop();
                throw new IOException("Server interupted at startup. ", e);
            } catch (IOException e){
                server.stop();
                throw e;
            }
            return new LobbyControl(server, thread);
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
        public int getClientCount(){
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

    /** Attaches the BLE host process to the lifetime of the server. */
    public synchronized void attachBluetooth(Networking.bluetooth.BluetoothBridge bridge) {
        if (!server.isRunning()) {
            bridge.close();
            throw new IllegalStateException("Server stopped before Bluetooth startup.");
        }
        bluetooth = bridge;
        Thread watcher = new Thread(() -> {
            try { serverThread.join(); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            finally { bridge.close(); }
        }, "bluetooth-host-lifecycle");
        watcher.setDaemon(true);
        watcher.start();
    }

    public synchronized Networking.bluetooth.BluetoothBridge.Endpoint getBluetoothEndpoint() {
        if (bluetooth == null) throw new IllegalStateException("Bluetooth host is not active.");
        return bluetooth.endpoint();
    }

    /** Closes the BLE bridge and stops the server. */
    @Override
    public synchronized void close() {
        if (bluetooth != null) { bluetooth.close(); bluetooth = null; }
        server.stop();
    }
}

