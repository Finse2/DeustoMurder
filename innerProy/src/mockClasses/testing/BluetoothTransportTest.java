package mockClasses.testing;

import Networking.bluetooth.BluetoothBridge;
import Networking.server.GameServer;
import activation.Screen.ServerCode;
import activation.Screen.connectionValues;
import java.net.Socket;
import java.util.concurrent.TimeUnit;

/** Platform-independent checks. Actual Bluetooth radio requires Mac + Windows. */
public final class BluetoothTransportTest {
    public static void main(String[] args) throws Exception {
        String token = "0123456789abcdef0123456789abcdef";
        var endpoint = new BluetoothBridge.Endpoint(BluetoothBridge.serviceFor(token), token);
        String code = ServerCode.encodeBluetooth(endpoint, "Mac | anfitrión");
        var decoded = ServerCode.decodeBluetooth(code);
        if (!decoded.endpoint().equals(endpoint) || !decoded.hostname().equals("Mac | anfitrión"))
            throw new AssertionError("Bluetooth invitation round trip");
        try {
            ServerCode.decodeBluetooth("BT3:invalid");
            throw new AssertionError("Invalid invitation accepted");
        } catch (IllegalArgumentException expected) { }
        var wifi = ServerCode.decode(ServerCode.Encode("192.168.1.7", 5050, "Wi-Fi"));
        if (!wifi.ip().equals("192.168.1.7") || wifi.port() != 5050)
            throw new AssertionError("Original Wi-Fi invitation");
        connectionValues.setBluetooth(endpoint, "Mac");
        if (!endpoint.equals(connectionValues.getBluetooth())) throw new AssertionError("Bluetooth state");
        connectionValues.setConnectionValues("127.0.0.1", 5050, "Local");
        if (connectionValues.getBluetooth() != null) throw new AssertionError("Wi-Fi must clear Bluetooth state");
        GameServer server = new GameServer(0, true);
        Thread thread = new Thread(server::start);
        thread.start();
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!server.isRunning() && System.nanoTime() < deadline) Thread.sleep(10);
            if (!server.isRunning()) throw new AssertionError("Loopback server start");
            try (Socket socket = new Socket("127.0.0.1", server.getPort())) {
                if (!socket.isConnected()) throw new AssertionError("Local TCP connection");
            }
        } finally {
            server.stop();
            thread.join(5000);
        }
        if (thread.isAlive()) throw new AssertionError("Server shutdown");
        System.out.println("PASS Bluetooth invitations, Wi-Fi compatibility, transport state and loopback server");
    }
}
