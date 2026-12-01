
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

                GAME CONTROL ......... NOT CONNECTED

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


}
