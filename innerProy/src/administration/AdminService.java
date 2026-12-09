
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

/**
 * Represents the admin service.
 */
public final class AdminService {

    /** Authenticator stored as <code>AdminAuthenticator</code>. */
    private final AdminAuthenticator authenticator;

    /** Permission manager stored as <code>PermissionManager</code>. */
    private final PermissionManager permissionManager;

    /** Audit log stored as <code>AdminAuditLog</code>. */
    private final AdminAuditLog auditLog;

    /** Active contexts stored as <code>Set&lt;UUID&gt;</code>. */
    private final Set<UUID> activeContexts =
            new HashSet<>();

    /** Closed stored as <code>boolean</code>. */
    private boolean closed;

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    /**
     * Creates a new <code>AdminService</code>.
     *
     * @param authenticator authenticator (<code>AdminAuthenticator</code>)
     * @param permissionManager permission manager (<code>PermissionManager</code>)
     * @param auditLog audit log (<code>AdminAuditLog</code>)
     */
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

    /**
     * Opens the context.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>UUID</code> value
     */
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

    /**
     * Closes the context.
     * Execution is synchronized on the method's monitor.
     *
     * @param contextId context ID (<code>UUID</code>)
     * @return the result of the check
     */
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

    /**
     * Returns the result of the login operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param accountId account ID (<code>String</code>)
     * @param password password (<code>char[]</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the resulting <code>Optional&lt;AdminSession&gt;</code> value
     */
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

    /**
     * Returns the result of the logout operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the result of the check
     */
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

    /**
     * Finds the identity.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the resulting <code>Optional&lt;AdminIdentity&gt;</code> value
     */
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

    /**
     * Reports whether session valid applies.
     * Execution is synchronized on the method's monitor.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return whether session valid applies
     */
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

    /**
     * Returns the result of the require permission operation.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @param permission permission (<code>AdminPermission</code>)
     * @return the resulting <code>AdminIdentity</code> value
     */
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

    /**
     * Returns the identity report.
     * Execution is synchronized on the method's monitor.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the identity report
     */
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

    /**
     * Returns the permission report.
     * Execution is synchronized on the method's monitor.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the permission report
     */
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

    /**
     * Returns the status.
     * Execution is synchronized on the method's monitor.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the status
     */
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

    /**
     * Returns the audit entries.
     * Execution is synchronized on the method's monitor.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the audit entries
     */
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

    /**
     * Returns the audit report.
     * Execution is synchronized on the method's monitor.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the audit report
     */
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


    /**
     * Returns the available permissions.
     * Execution is synchronized on the method's monitor.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the available permissions
     */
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


    /**
     * Performs the shutdown operation.
     * Execution is synchronized on the method's monitor.
     */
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

    /**
     * Reads the server snapshot.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the resulting <code>Optional&lt;ServerSnapshot&gt;</code> value
     */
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

    /**
     * Returns the server report.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the server report
     */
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

    /**
     * Returns the players report.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the players report
     */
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

    /**
     * Returns the match report.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the match report
     */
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

    /**
     * Performs the authorize terminal command operation.
     * Delegates to <code>requirePermission</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @param permission permission (<code>AdminPermission</code>)
     */
    public synchronized void authorizeTerminalCommand(
            UUID token, UUID contextId, AdminPermission permission) {
        requirePermission(token, contextId, permission);
    }

    /**
     * Performs the authorize achievement command operation.
     * Delegates to <code>requirePermission</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     */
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
