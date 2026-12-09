
package administration;

import administration.authentication.AdminAuthenticator;
import administration.authentication.AdminSession;

import administration.permission.AdminPermission;
import administration.permission.PermissionManager;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import Networking.server.LocalServerRegistry;
import Networking.server.LocalServerRegistry.ServerSnapshot;
import Networking.server.LocalServerRegistry.PlayerSnapshot;

public final class AdminService {

    private final AdminAuthenticator authenticator;

    private final PermissionManager permissionManager;

    private final AdminAuditLog auditLog;

    private final Set<UUID> activeContexts =
            new HashSet<>();

    private boolean closed;

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    public AdminService(

            AdminAuthenticator authenticator,

            PermissionManager permissionManager,

            AdminAuditLog auditLog
    ) {

        this.authenticator =
                Objects.requireNonNull(authenticator);

        this.permissionManager =
                Objects.requireNonNull(permissionManager);

        this.auditLog =
                Objects.requireNonNull(auditLog);
    }

    // =====================================================
    // CONTEXT MANAGEMENT
    // =====================================================

    public synchronized UUID openContext() {

        if (closed) {
            throw new IllegalStateException(
                    "Administrative service is closed."
            );
        }

        UUID contextId = UUID.randomUUID();

        activeContexts.add(contextId);

        auditLog.record(

                AdminAuditLog.Event.CONTEXT_OPENED,

                null,

                null
        );

        return contextId;
    }

    public synchronized boolean closeContext(
            UUID contextId
    ) {

        if (!activeContexts.remove(contextId)) {

            return false;
        }

        authenticator.revokeContext(contextId);

        auditLog.record(

                AdminAuditLog.Event.CONTEXT_CLOSED,

                null,

                null
        );

        return true;
    }

    // =====================================================
    // AUTHENTICATION
    // =====================================================

    public synchronized Optional<AdminSession> login(

            String accountId,

            char[] password,

            UUID contextId
    ) {

        if (!activeContexts.contains(contextId)) {

            auditLog.record(

                    AdminAuditLog.Event.LOGIN_DENIED,

                    null,

                    null
            );

            return Optional.empty();
        }

        Optional<AdminSession> result =
                authenticator.authenticate(

                        accountId,

                        password,

                        contextId
                );

        if (result.isEmpty()) {

            auditLog.record(

                    AdminAuditLog.Event.LOGIN_DENIED,

                    null,

                    null
            );

            return Optional.empty();
        }

        AdminSession session = result.get();

        AdminIdentity identity =
                authenticator.validateSession(

                        session.getToken(),

                        contextId

                ).orElse(null);

        if (!permissionManager.hasPermission(

                identity,

                AdminPermission.ACCESS_ADMIN_TERMINAL
        )) {

            authenticator.logout(

                    session.getToken(),

                    contextId
            );

            auditLog.record(

                    AdminAuditLog.Event.LOGIN_DENIED,

                    identity,

                    AdminPermission.ACCESS_ADMIN_TERMINAL
            );

            return Optional.empty();
        }

        auditLog.record(

                AdminAuditLog.Event.LOGIN_GRANTED,

                identity,

                null
        );

        return result;
    }

    // =====================================================
    // LOGOUT
    // =====================================================

    public synchronized boolean logout(

            UUID token,

            UUID contextId
    ) {

        AdminIdentity identity =
                findIdentity(token, contextId)
                        .orElse(null);

        if (identity == null) {

            auditLog.record(

                    AdminAuditLog.Event.LOGOUT_DENIED,

                    null,

                    null
            );

            return false;
        }

        boolean loggedOut =
                authenticator.logout(

                        token,

                        contextId
                );

        auditLog.record(

                loggedOut

                        ? AdminAuditLog.Event.LOGOUT_GRANTED

                        : AdminAuditLog.Event.LOGOUT_DENIED,

                identity,

                null
        );

        return loggedOut;
    }

    // =====================================================
    // SESSION VALIDATION
    // =====================================================

    private Optional<AdminIdentity> findIdentity(

            UUID token,

            UUID contextId
    ) {

        if (!activeContexts.contains(contextId)) {

            return Optional.empty();
        }

        return authenticator.validateSession(

                token,

                contextId
        );
    }

    public synchronized boolean isSessionValid(

            UUID token,

            UUID contextId
    ) {

        return findIdentity(token, contextId)

                .filter(identity ->

                        permissionManager.hasPermission(

                                identity,

                                AdminPermission.ACCESS_ADMIN_TERMINAL
                        )
                )

                .isPresent();
    }

    // =====================================================
    // AUTHORIZATION
    // =====================================================

    private AdminIdentity requirePermission(

            UUID token,

            UUID contextId,

            AdminPermission permission
    ) {

        AdminIdentity identity =
                findIdentity(token, contextId)
                        .orElse(null);

        if (identity == null) {

            auditLog.record(

                    AdminAuditLog.Event.SESSION_REJECTED,

                    null,

                    permission
            );

            throw new SecurityException(
                    "Invalid or expired administrative session."
            );
        }

        if (!permissionManager.hasPermission(

                identity,

                permission
        )) {

            auditLog.record(

                    AdminAuditLog.Event.PERMISSION_DENIED,

                    identity,

                    permission
            );

            throw new SecurityException(

                    "Permission denied: "

                            + permission.name()
            );
        }

        auditLog.record(

                AdminAuditLog.Event.PERMISSION_GRANTED,

                identity,

                permission
        );

        return identity;
    }

    // =====================================================
    // IDENTITY REPORT
    // =====================================================

    public synchronized String getIdentityReport(

            UUID token,

            UUID contextId
    ) {

        AdminIdentity identity = requirePermission(

                token,

                contextId,

                AdminPermission.ACCESS_ADMIN_TERMINAL
        );

        return identity.getIdentityReport();
    }

    // =====================================================
    // PERMISSION REPORT
    // =====================================================

    public synchronized String getPermissionReport(

            UUID token,

            UUID contextId
    ) {

        AdminIdentity identity = requirePermission(

                token,

                contextId,

                AdminPermission.ACCESS_ADMIN_TERMINAL
        );

        return permissionManager.getPermissionReport(
                identity
        );
    }

    // =====================================================
    // SERVICE STATUS
    // =====================================================

    public synchronized String getStatus(

            UUID token,

            UUID contextId
    ) {

        requirePermission(

                token,

                contextId,

                AdminPermission.VIEW_SERVER_STATUS
        );

        return """

                ========================================
                ADMINISTRATIVE SYSTEM STATUS
                ========================================

                ADMIN SERVICE ........ OPERATIONAL
                AUTHENTICATOR ........ OPERATIONAL
                PERMISSION MANAGER ... OPERATIONAL
                AUDIT LOG ............ OPERATIONAL

                ACTIVE CONTEXTS ...... %d
                ACTIVE SESSIONS ...... %d
                RETAINED EVENTS ...... %d / %d

                SERVER INSPECTION .... AVAILABLE
                GAME OVERRIDES ....... LOCAL ADMIN

                ========================================
                """.formatted(

                activeContexts.size(),

                authenticator.getActiveSessionCount(),

                auditLog.size(),

                auditLog.getCapacity()
        );
    }

    // =====================================================
    // AUDIT LOG ACCESS
    // =====================================================

    public synchronized List<AdminAuditLog.Entry>
    getAuditEntries(

            UUID token,

            UUID contextId
    ) {

        requirePermission(

                token,

                contextId,

                AdminPermission.VIEW_AUDIT_LOG
        );

        return auditLog.snapshot();
    }

    public synchronized String getAuditReport(

            UUID token,

            UUID contextId
    ) {

        requirePermission(

                token,

                contextId,

                AdminPermission.VIEW_AUDIT_LOG
        );

        return auditLog.getReport();
    }


    public synchronized Set<AdminPermission> getAvailablePermissions(

            UUID token,

            UUID contextId
    ) {

        AdminIdentity identity = requirePermission(

                token,

                contextId,

                AdminPermission.ACCESS_ADMIN_TERMINAL
        );

        return permissionManager.getPermissions(identity);
    }


    public synchronized void shutdown() {

        if (closed) {

            return;
        }

        closed = true;

        for (UUID contextId : activeContexts) {

            authenticator.revokeContext(contextId);
        }

        activeContexts.clear();
    }

    private Optional<ServerSnapshot> readServerSnapshot(

            UUID token,

            UUID contextId
    ) {

        synchronized (this) {

            requirePermission(

                    token,

                    contextId,

                    AdminPermission.VIEW_SERVER_STATUS
            );
        }

        // Do not hold the AdminService monitor while
        // acquiring the GameServer monitor.

        Optional<ServerSnapshot> snapshot =
                LocalServerRegistry.snapshot();

        synchronized (this) {

            // Authentication may have expired or been revoked
            // while the snapshot was being retrieved.

            if (!isSessionValid(token, contextId)) {

                auditLog.record(

                        AdminAuditLog.Event.SESSION_REJECTED,

                        null,

                        AdminPermission.VIEW_SERVER_STATUS
                );

                throw new SecurityException(
                        "Administrative session unavailable."
                );
            }
        }

        return snapshot;
    }

// =====================================================
// SERVER REPORT
// =====================================================

    public String getServerReport(

            UUID token,

            UUID contextId
    ) {

        Optional<ServerSnapshot> result =
                readServerSnapshot(token, contextId);

        if (result.isEmpty()) {

            return """

                ========================================
                LOCAL SERVER STATUS
                ========================================

                NO UNIQUE LOCAL SERVER AVAILABLE.

                Host a game to establish a connection.

                ========================================
                """;
        }

        ServerSnapshot server = result.get();

        return """

            ========================================
            LOCAL SERVER STATUS
            ========================================

            SERVER STATUS ......... ONLINE
            LISTENING PORT ........ %d
            CONNECTIONS ........... %d
            REGISTERED PLAYERS .... %d
            MATCH STATUS .......... %s

            ADMINISTRATIVE ACCESS . PERMISSION CONTROLLED

            ========================================
            """.formatted(

                server.port(),

                server.connectionCount(),

                server.players().size(),

                server.matchStatus()
        );
    }

// =====================================================
// PLAYER DIRECTORY
// =====================================================

    public String getPlayersReport(

            UUID token,

            UUID contextId
    ) {

        Optional<ServerSnapshot> result =
                readServerSnapshot(token, contextId);

        if (result.isEmpty()) {

            return "NO UNIQUE LOCAL SERVER AVAILABLE.\n";
        }

        List<PlayerSnapshot> players =
                result.get().players();

        StringBuilder output = new StringBuilder(

                """
    
                ========================================
                CONNECTED INVESTIGATORS
                ========================================
    
                """
        );

        output.append("REGISTERED PLAYERS: ")

                .append(players.size())

                .append("\n\n");

        for (PlayerSnapshot player : players) {

            output.append(

                    "[%03d] %s%s%n".formatted(

                            player.sessionId(),

                            player.name(),

                            player.host() ? " [HOST]" : ""
                    )
            );
        }

        output.append(

                "\n========================================\n"
        );

        return output.toString();
    }

// =====================================================
// MATCH REPORT
// =====================================================

    public String getMatchReport(

            UUID token,

            UUID contextId
    ) {

        Optional<ServerSnapshot> result =
                readServerSnapshot(token, contextId);

        if (result.isEmpty()) {

            return "NO UNIQUE LOCAL SERVER AVAILABLE.\n";
        }

        ServerSnapshot server = result.get();

        return """

            ========================================
            INVESTIGATION STATUS
            ========================================

            MATCH ID .............. %s
            MATCH STATUS .......... %s
            MATCH PARTICIPANTS .... %d
            CONNECTED PLAYERS ..... %d

            ADMINISTRATIVE ACCESS . PERMISSION CONTROLLED
            RULE OVERRIDES ........ LOCAL ADMIN

            ========================================
            """.formatted(

                server.matchId() == null

                        ? "NONE"

                        : server.matchId().toString(),

                server.matchStatus(),

                server.matchPlayerCount(),

                server.players().size()
        );
    }

    public synchronized void authorizeTerminalCommand(
            UUID token, UUID contextId, AdminPermission permission) {
        requirePermission(token, contextId, permission);
    }

    public synchronized void authorizeAchievementCommand(
            UUID token,
            UUID contextId
    ) {
        requirePermission(
                token,
                contextId,
                AdminPermission.GRANT_ACHIEVEMENTS
        );
    }



}
