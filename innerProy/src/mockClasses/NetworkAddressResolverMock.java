
package mockClasses;

import Networking.NetworkAddressResolver;

/**
 * Represents the network address resolver mock.
 */
public class NetworkAddressResolverMock {

    /**
     * Entry point for <code>NetworkAddressResolverMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args) throws Exception {

        System.out.println(
                "=== NETWORK ADDRESS RESOLVER TEST ==="
        );

        var addresses = NetworkAddressResolver.resolveAll();

        System.out.println("\nAvailable network addresses:");

        for (var address : addresses) {

            System.out.println("-------------------------");

            System.out.println(
                    "IP: " + address.ipAddress()
            );

            System.out.println(
                    "Interface: " + address.interfaceName()
            );

            System.out.println(
                    "Name: " + address.displayName()
            );

            System.out.println(
                    "Type: " + address.type()
            );

            System.out.println(
                    "Private: " + address.privateAddress()
            );
        }

        System.out.println("\n=== PREFERRED ADDRESS ===");

        NetworkAddressResolver.resolvePreferred()
                .ifPresentOrElse(
                        address -> System.out.println(
                                "Selected: " + address
                        ),
                        () -> System.out.println(
                                "No usable network found."
                        )
                );

        System.out.println("\n=== TAILSCALE ===");

        NetworkAddressResolver.resolvePreferred(
                NetworkAddressResolver.NetworkType.TAILSCALE
        ).ifPresentOrElse(
                address -> System.out.println(
                        "Tailscale IP: " + address.ipAddress()
                ),
                () -> System.out.println(
                        "No Tailscale connection available."
                )
        );

        System.out.println("\n=== LOOPBACK ===");

        System.out.println(
                NetworkAddressResolver.resolveLocalIP()
        );

        System.out.println("\n=== TEST COMPLETE ===");
    }
}
