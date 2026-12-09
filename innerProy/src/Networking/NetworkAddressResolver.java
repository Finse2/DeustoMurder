
package Networking;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Represents the network address resolver.
 */
public final class NetworkAddressResolver {

    /**
     * Creates a new <code>NetworkAddressResolver</code>.
     */
    private NetworkAddressResolver() {}

    // NETWORK TYPES

    /**
     * Enumerates the supported network type.
     */
    public enum NetworkType {
        /** Enumeration value for ethernet. */
        ETHERNET,
        /** Enumeration value for wifi. */
        WIFI,
        /** Enumeration value for tailscale. */
        TAILSCALE,
        /** Enumeration value for vpn. */
        VPN,
        /** Enumeration value for virtual. */
        VIRTUAL,
        /** Enumeration value for other. */
        OTHER
    }

    // NETWORK ADDRESS RECORD

    /**
     * Represents the data record for network address.
     * @param ipAddress IP address (<code>String</code>)
     * @param interfaceName interface name (<code>String</code>)
     * @param displayName display name (<code>String</code>)
     * @param type type (<code>NetworkType</code>)
     * @param privateAddress private address (<code>boolean</code>)
     */
    public record NetworkAddress(
            String ipAddress,
            String interfaceName,
            String displayName,
            NetworkType type,
            boolean privateAddress
    ) {

        /**
         * Returns a string representation of this object.
         *
         * @return string representation of this object
         */
        @Override
        public String toString() {
            return ipAddress + " | " + type
                    + " | " + displayName;
        }
    }

    // DISCOVER AVAILABLE NETWORK ADDRESSES

    /**
     * Resolves the all.
     *
     * @return the resulting <code>List&lt;NetworkAddress&gt;</code> value
     * @throws SocketException if the operation reports this exception
     */
    public static List<NetworkAddress> resolveAll()
            throws SocketException {

        List<NetworkAddress> addresses = new ArrayList<>();

        Enumeration<NetworkInterface> interfaces =
                NetworkInterface.getNetworkInterfaces();

        if (interfaces == null) {
            return List.of();
        }

        while (interfaces.hasMoreElements()) {

            NetworkInterface network =
                    interfaces.nextElement();

            if (!network.isUp() || network.isLoopback()) {
                continue;
            }

            NetworkType type = detectNetworkType(network);

            Enumeration<InetAddress> networkAddresses =
                    network.getInetAddresses();

            while (networkAddresses.hasMoreElements()) {

                InetAddress address =
                        networkAddresses.nextElement();

                if (!isValidAddress(address)) {
                    continue;
                }

                addresses.add(
                        new NetworkAddress(
                                address.getHostAddress(),
                                network.getName(),
                                network.getDisplayName(),
                                type,
                                address.isSiteLocalAddress()
                        )
                );
            }
        }

        addresses.sort(
                Comparator.comparingInt(
                        NetworkAddressResolver::priority
                ).thenComparing(
                        NetworkAddress::interfaceName
                ).thenComparing(
                        NetworkAddress::ipAddress
                )
        );

        return List.copyOf(addresses);
    }

    // VALIDATE NETWORK ADDRESS

    /**
     * Reports whether valid address applies.
     *
     * @param address address (<code>InetAddress</code>)
     * @return whether valid address applies
     */
    private static boolean isValidAddress(
            InetAddress address
    ) {

        return address instanceof Inet4Address
                && !address.isLoopbackAddress()
                && !address.isLinkLocalAddress()
                && !address.isAnyLocalAddress()
                && !address.isMulticastAddress();
    }

    // DETECT NETWORK TYPE

    /**
     * Returns the result of the detect network type operation.
     *
     * @param network network (<code>NetworkInterface</code>)
     * @return the resulting <code>NetworkType</code> value
     */
    private static NetworkType detectNetworkType(
            NetworkInterface network
    ) {

        String name = (
                network.getName() + " "
                        + network.getDisplayName()
        ).toLowerCase(Locale.ROOT);

        if (name.contains("tailscale")) {
            return NetworkType.TAILSCALE;
        }

        if (name.contains("vpn")
                || name.contains("wireguard")
                || name.contains("openvpn")
                || name.contains("tunnel")
                || name.contains("zerotier")
                || name.contains("tap")
                || name.contains("tun")) {

            return NetworkType.VPN;
        }

        if (network.isVirtual()
                || name.contains("virtual")
                || name.contains("vmware")
                || name.contains("hyper-v")
                || name.contains("vethernet")
                || name.contains("virtualbox")
                || name.contains("wsl")
                || name.contains("docker")) {

            return NetworkType.VIRTUAL;
        }

        if (name.contains("wi-fi")
                || name.contains("wifi")
                || name.contains("wireless")
                || name.contains("wlan")
                || name.contains("802.11")
                || name.contains("wlp")) {

            return NetworkType.WIFI;
        }

        if (name.contains("ethernet")
                || name.contains("eth")
                || name.contains("enp")) {

            return NetworkType.ETHERNET;
        }

        return NetworkType.OTHER;
    }

    // ADDRESS PRIORITY

    /**
     * Returns the result of the priority operation.
     *
     * @param address address (<code>NetworkAddress</code>)
     * @return the resulting <code>int</code> value
     */
    private static int priority(NetworkAddress address) {

        return switch (address.type()) {

            case ETHERNET ->
                    address.privateAddress() ? 0 : 4;

            case WIFI ->
                    address.privateAddress() ? 1 : 5;

            case TAILSCALE -> 2;

            case VPN -> 3;

            case OTHER -> 6;

            case VIRTUAL -> 7;
        };
    }

    // GET PREFERRED NETWORK ADDRESS

    /**
     * Resolves the preferred.
     *
     * @return the resulting <code>Optional&lt;NetworkAddress&gt;</code> value
     * @throws SocketException if the operation reports this exception
     */
    public static Optional<NetworkAddress> resolvePreferred()
            throws SocketException {

        return resolveAll().stream()
                .filter(address ->
                        address.type() != NetworkType.VIRTUAL
                )
                .findFirst();
    }

    // GET PREFERRED ADDRESS OF A SPECIFIC TYPE

    /**
     * Resolves the preferred.
     *
     * @param type type (<code>NetworkType</code>)
     * @return the resulting <code>Optional&lt;NetworkAddress&gt;</code> value
     * @throws SocketException if the operation reports this exception
     */
    public static Optional<NetworkAddress> resolvePreferred(
            NetworkType type
    ) throws SocketException {

        return resolveAll().stream()
                .filter(address -> address.type() == type)
                .findFirst();
    }

    // GET PREFERRED IP

    /**
     * Resolves the IP.
     *
     * @return the resulting <code>String</code> value
     * @throws SocketException if the operation reports this exception
     */
    public static String resolveIP()
            throws SocketException {

        return resolvePreferred()
                .map(NetworkAddress::ipAddress)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "No usable network address found."
                        )
                );
    }

    // LOCAL TESTING ONLY

    /**
     * Resolves the local IP.
     *
     * @return the resulting <code>String</code> value
     */
    public static String resolveLocalIP() {
        return "127.0.0.1";
    }
}
