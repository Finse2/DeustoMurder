
package Networking.server;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Represents the local server registry.
 */
public final class LocalServerRegistry {

    /** Servers stored as <code>Set&lt;GameServer&gt;</code>. */
    private static final Set<GameServer> SERVERS =
            ConcurrentHashMap.newKeySet();

    /**
     * Creates a new <code>LocalServerRegistry</code>.
     */
    private LocalServerRegistry() {
    }

    // READ-ONLY DATA REPRESENTATIONS

    /**
     * Represents the data record for player snapshot.
     * @param sessionId session ID (<code>int</code>)
     * @param name name (<code>String</code>)
     * @param host host (<code>boolean</code>)
     */
    public record PlayerSnapshot(

            int sessionId,
            String name,
            boolean host

    ) {}

    /**
     * Represents the data record for server snapshot.
     * @param port port (<code>int</code>)
     * @param connectionCount connection count (<code>int</code>)
     * @param players players (<code>List&lt;PlayerSnapshot&gt;</code>)
     * @param matchStatus match status (<code>String</code>)
     * @param matchId match ID (<code>UUID</code>)
     * @param matchPlayerCount match player count (<code>int</code>)
     */
    public record ServerSnapshot(

            int port,
            int connectionCount,
            List<PlayerSnapshot> players,
            String matchStatus,
            UUID matchId,
            int matchPlayerCount

    ) {

        /**
         * Creates a new <code>ServerSnapshot</code>.
         * Updates <code>players</code>.
         *
         * @param port port (<code>int</code>)
         * @param connectionCount connection count (<code>int</code>)
         * @param players players (<code>List&lt;PlayerSnapshot&gt;</code>)
         * @param matchStatus match status (<code>String</code>)
         * @param matchId match ID (<code>UUID</code>)
         * @param matchPlayerCount match player count (<code>int</code>)
         */
        public ServerSnapshot {

            players = List.copyOf(players);
        }
    }

    // SERVER LIFECYCLE

    /**
     * Registers the value or state handled by this method.
     * Delegates to <code>SERVERS.add</code>.
     *
     * @param server server (<code>GameServer</code>)
     */
    static void register(GameServer server) {

        SERVERS.add(server);
    }

    /**
     * Unregisters the value or state handled by this method.
     * Delegates to <code>SERVERS.remove</code>.
     *
     * @param server server (<code>GameServer</code>)
     */
    static void unregister(GameServer server) {

        SERVERS.remove(server);
    }

    // SERVER DISCOVERY

    /**
     * Executes the admin command.
     *
     * @param service service (<code>administration.AdminService</code>)
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @param command command (<code>administration.commands.AdminCommand</code>)
     * @param arguments arguments (<code>String[]</code>)
     * @return the resulting <code>String</code> value
     */
    public static String executeAdminCommand(administration.AdminService service,
            UUID token, UUID contextId, administration.commands.AdminCommand command,
            String[] arguments) {
        service.authorizeTerminalCommand(token, contextId, command.getRequiredPermission());
        List<GameServer> running = SERVERS.stream().filter(GameServer::isRunning).toList();
        if (running.size() != 1) {
            throw new IllegalStateException("NO UNIQUE LOCAL SERVER AVAILABLE. Host a game first.");
        }
        return running.getFirst().executeAdminCommand(command, arguments);
    }

    /**
     * Returns the result of the snapshot operation.
     *
     * @return the resulting <code>Optional&lt;ServerSnapshot&gt;</code> value
     */
    public static Optional<ServerSnapshot> snapshot() {

        List<GameServer> running = SERVERS.stream()

                .filter(GameServer::isRunning)

                .toList();

        // Never select an arbitrary server if several
        // servers are running in the same process.

        if (running.size() != 1) {

            return Optional.empty();
        }

        return running.getFirst()
                .getAdministrativeSnapshot();
    }
}
