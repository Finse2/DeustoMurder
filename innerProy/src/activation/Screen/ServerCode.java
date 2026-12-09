package activation.Screen;

import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
/**
 * The ServerCode class provides methods to encode and decode server information into a compact string format.
 * It allows encoding of an IP address, port number, and hostname into a Base64 string, and decoding it back into its components.
 * This class is useful for generating and interpreting the server code that can be shared with other clients to connect to a specific server.
 */
public class ServerCode {
    /**
     * Represents the data record for server info.
     * @param ip IP (<code>String</code>)
     * @param port port (<code>int</code>)
     * @param hostname hostname (<code>String</code>)
     */
    public record ServerInfo(
            String ip,
            int port,
            String hostname
    ){}
    public record BluetoothInfo(Networking.bluetooth.BluetoothBridge.Endpoint endpoint, String hostname) {}
    public static final String BLUETOOTH_PREFIX = "BT3:";

    public static String encodeBluetooth(Networking.bluetooth.BluetoothBridge.Endpoint endpoint, String hostname) {
        if (hostname == null || hostname.isBlank() || hostname.getBytes(StandardCharsets.UTF_8).length > 255)
            throw new IllegalArgumentException("Invalid hostname");
        String data = endpoint.serviceUuid() + "|" + endpoint.token() + "|" + hostname;
        return BLUETOOTH_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(data.getBytes(StandardCharsets.UTF_8));
    }

    public static BluetoothInfo decodeBluetooth(String code) {
        if (!code.startsWith(BLUETOOTH_PREFIX) || code.length() > 500) throw new IllegalArgumentException("Invalid Bluetooth invitation");
        String[] parts = new String(Base64.getUrlDecoder().decode(code.substring(BLUETOOTH_PREFIX.length())), StandardCharsets.UTF_8).split("\\|", 3);
        if (parts.length != 3 || parts[2].isBlank() || parts[2].getBytes(StandardCharsets.UTF_8).length > 255)
            throw new IllegalArgumentException("Invalid Bluetooth invitation");
        return new BluetoothInfo(new Networking.bluetooth.BluetoothBridge.Endpoint(parts[0], parts[1]), parts[2]);
    }

/**
     * The main method demonstrates the encoding and decoding of server information.
     * It encodes a sample IP address, port number, and hostname into a server code,
     * then decodes the server code back into its components and prints them to the console.
     *
     * @param args Command-line arguments (not used).
     * @throws Exception If an error occurs during encoding or decoding.
     */
    public static void main(String[] args) throws Exception {
        String code = ServerCode.Encode(
                "192.168.1.32",
                25565,
                "Luka"
        );
        System.out.println(code);

        ServerCode.ServerInfo server = ServerCode.decode(code);

        System.out.println(server.ip);
        System.out.println(server.port);
        System.out.println(server.hostname);
    }
/**
     * Encodes the given IP address, port number, and hostname into a Base64 string format.
     *
     * @param ip       The IP address to encode.
     * @param port     The port number to encode.
     * @param hostname The hostname to encode.
     * @return A Base64 encoded string representing the server information.
     * @throws Exception If an error occurs during encoding or if the input values are invalid.
     */
    public static String Encode(String ip, int port, String hostname)
            throws Exception {

        if (ip == null || ip.isBlank()) {
            throw new IllegalArgumentException(
                    "IP address cannot be empty."
            );
        }

        if (hostname == null || hostname.isBlank()) {
            throw new IllegalArgumentException(
                    "Hostname cannot be empty."
            );
        }

        byte[] ipBytes = InetAddress.getByName(ip).getAddress();

        if (ipBytes.length != 4) {
            throw new IllegalArgumentException("IPV4 required");
        }
        if (port < 1 || port > 65535){
            throw new IllegalArgumentException("Invalid Port");
        }
        byte[] nameBytes = hostname.getBytes(StandardCharsets.UTF_8);

        if (nameBytes.length > 255){
            throw new IllegalArgumentException("Hostname too long");
        }
        ByteBuffer buffer = ByteBuffer.allocate(4+2+1+nameBytes.length);

        buffer.put(ipBytes);
        buffer.putShort((short) port);
        buffer.put((byte) nameBytes.length);
        buffer.put(nameBytes);

        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer.array());
    }
/**
     * Decodes a Base64 encoded server code into its components: IP address, port number, and hostname.
     *
     * @param code The Base64 encoded server code to decode.
     * @return A ServerInfo record containing the decoded IP address, port number, and hostname.
     * @throws Exception If an error occurs during decoding or if the input code is invalid.
     */
    public static ServerInfo decode(String code) throws Exception {

        byte[] data = Base64.getUrlDecoder().decode(code);

        if (data.length < 7) {
            throw new IllegalArgumentException("Invalid Code");
        }

        ByteBuffer buffer = ByteBuffer.wrap(data);

        byte[] ipBytes = new byte[4];
        buffer.get(ipBytes);

        String ip = InetAddress.getByAddress(ipBytes).getHostAddress();

        int port = buffer.getShort() & 0XFFFF;

        if (port == 0) {
            throw new IllegalArgumentException(
                    "Invalid server port."
            );
        }

        int nameLength = Byte.toUnsignedInt(buffer.get());

        if (buffer.remaining() != nameLength) {
            throw new IllegalArgumentException("Invalid hostname length");
        }

        byte[] nameBytes = new byte[nameLength];
        buffer.get(nameBytes);

        String hostname = new String(nameBytes, StandardCharsets.UTF_8);

        if (hostname.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid server hostname."
            );
        }

        return new ServerInfo(ip, port, hostname);
    }
}
