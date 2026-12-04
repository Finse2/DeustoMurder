package Networking.transport;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** TCP over any IP-capable network, including an OS-configured Bluetooth PAN. */
public final class TcpTransport {
    private TcpTransport() {}

    /** Null local address preserves normal OS routing. */
    public static Socket connect(String host, int port, String localAddress, int timeoutMillis) throws IOException {
        Socket socket = new Socket();
        try {
            if (localAddress != null) {socket.bind(new InetSocketAddress(InetAddress.getByName(localAddress), 0));}
            socket.connect(new InetSocketAddress(host, port), timeoutMillis);
            return socket;
        } catch (IOException | RuntimeException e) {
            try { socket.close(); } catch (IOException closeError) { e.addSuppressed(closeError); }
            throw e;
        }
    }

    /** Null bind address preserves the original wildcard listener. */
    public static ServerSocket listen(int port, String bindAddress) throws IOException {
        ServerSocket server = new ServerSocket();
        try {server.bind(bindAddress == null ? new InetSocketAddress(port) : new InetSocketAddress(InetAddress.getByName(bindAddress), port));
            return server;
        } catch (IOException | RuntimeException e) {
            try { server.close(); } catch (IOException closeError) { e.addSuppressed(closeError); }
            throw e;
        }
    }
}
