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

public final class NetworkAddressResolver {
    private NetworkAddressResolver() {}

    // NETWORK TYPES

    public enum NetworkType {
        ETHERNET,
        WIFI,
        BLUETOOTH_PAN,
        TAILSCALE,
        VPN,
        VIRTUAL,
        OTHER
    }

    // NETWORK ADDRESS RECORD

    public record NetworkAddress(
            String ipAddress,
            String interfaceName,
            String displayName,
            NetworkType type,
            boolean privateAddress
    ) {
        @Override
        public String toString() {
            return ipAddress + " | " + (type == NetworkType.BLUETOOTH_PAN ? "Bluetooth PAN" : type)
                    + " | " + displayName;
        }
    }

    // DISCOVER AVAILABLE NETWORK ADDRESSES

    public static List<NetworkAddress> resolveAll()
            throws SocketException {
        List<NetworkAddress> addresses = new ArrayList<>();

        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();

        if (interfaces == null) {
            return List.of();
        }

        while (interfaces.hasMoreElements()) {
            NetworkInterface network = interfaces.nextElement();

            if (!network.isUp() || network.isLoopback()) {
                continue;
            }

            NetworkType type = detectNetworkType(network);

            Enumeration<InetAddress> networkAddresses = network.getInetAddresses();

            while (networkAddresses.hasMoreElements()) {
                InetAddress address = networkAddresses.nextElement();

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

    private static boolean isValidAddress(
            InetAddress address
    ) {
        return address instanceof Inet4Address
                && !address.isLoopbackAddress()
                && !address.isAnyLocalAddress()
                && !address.isMulticastAddress();
    }

    // DETECT NETWORK TYPE

    private static NetworkType detectNetworkType(
            NetworkInterface network
    ) {
        return classifyNetworkType(network.getName(), network.getDisplayName(), network.isVirtual());
    }

    /** Adapter labels vary by OS; this is a hint, not proof of the physical link. */
    public static NetworkType classifyNetworkType(String interfaceName,
                                                  String displayName,
                                                  boolean virtual) {
        String name = (interfaceName + " " + displayName).toLowerCase(Locale.ROOT);

        // Check before Ethernet/virtual: Windows calls it Bluetooth Network Connection,
        // and Linux exposes Bluetooth PAN through bnep interfaces.
        if (name.contains("bluetooth") || name.contains("bthpan")
                || name.contains("bnep")) {
            return NetworkType.BLUETOOTH_PAN;
        }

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

        if (virtual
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

    private static int priority(NetworkAddress address) {
        // Preserve the usual preference for routable IPv4 addresses. Link-local
        // addresses (169.254/16) can still work on a PAN without DHCP.
        if (address.ipAddress().startsWith("169.254.")) {
            return address.type() == NetworkType.BLUETOOTH_PAN ? 8 : 9;
        }
        return switch (address.type()) {
            case ETHERNET ->
                    address.privateAddress() ? 0 : 4;

            case WIFI ->
                    address.privateAddress() ? 1 : 5;

            case TAILSCALE -> 2;

            case VPN -> 3;

            case BLUETOOTH_PAN -> 6;

            case OTHER -> 7;

            case VIRTUAL -> 10;
        };
    }

    // GET PREFERRED NETWORK ADDRESS

    public static Optional<NetworkAddress> resolvePreferred()
            throws SocketException {
        return resolveAll().stream()
                .filter(address ->
                        address.type() != NetworkType.VIRTUAL
                                && (!address.ipAddress().startsWith("169.254.")
                                || address.type() == NetworkType.BLUETOOTH_PAN)
                )
                .findFirst();
    }

    // GET PREFERRED ADDRESS OF A SPECIFIC TYPE

    public static Optional<NetworkAddress> resolvePreferred(
            NetworkType type
    ) throws SocketException {
        return resolveAll().stream().filter(address -> address.type() == type).findFirst();
    }

    // GET PREFERRED IP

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

    public static String resolveLocalIP() {
        return "127.0.0.1";
    }
}
