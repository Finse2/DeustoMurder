package Networking;

import Networking.server.GameServer;

/**lightweight wrapper class that exposes some of the functionality defined by the engine GameServer*/
public final class Server {
    public static final long serialVersionUID = 1L;
    private final GameServer server;

    public Server(int port) {
        server = new GameServer(port);
    }

    public Server(int port, String bindAddress) {
        server = new GameServer(bindAddress, port);
    }

    public java.io.IOException getStartupFailure() {
        return server.getStartupFailure();
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop();
    }

    public boolean isRunning() {
        return server.isRunning();
    }

    public int getClientCount() {
        return server.getClientCount();
    }

    public int getPort() {
        return server.getPort();
    }
}
