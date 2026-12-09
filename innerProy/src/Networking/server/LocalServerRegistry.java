
package Networking.server;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LocalServerRegistry {

    private static final Set<GameServer> SERVERS =
            ConcurrentHashMap.newKeySet();

    private LocalServerRegistry() {
    }

    // READ-ONLY DATA REPRESENTATIONS

    public record PlayerSnapshot(

            int sessionId,
            String name,
            boolean host

    ) {}

    public record ServerSnapshot(

            int port,
            int connectionCount,
            List<PlayerSnapshot> players,
            String matchStatus,
            UUID matchId,
            int matchPlayerCount

    ) {

        public ServerSnapshot {

            players = List.copyOf(players);
        }
    }

    // SERVER LIFECYCLE

    static void register(GameServer server) {

        SERVERS.add(server);
    }

    static void unregister(GameServer server) {

        SERVERS.remove(server);
    }

    // SERVER DISCOVERY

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
