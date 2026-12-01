
package administration.authentication;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class AdminSession {

    private final UUID token;

    private final String accountId;

    private final UUID contextId;

    private final Instant issuedAt;

    private final Instant expiresAt;

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    AdminSession(
            UUID token,
            String accountId,
            UUID contextId,
            Instant issuedAt,
            Instant expiresAt
    ) {

        this.token = Objects.requireNonNull(token);

        this.accountId = Objects.requireNonNull(accountId);

        this.contextId = Objects.requireNonNull(contextId);

        this.issuedAt = Objects.requireNonNull(issuedAt);

        this.expiresAt = Objects.requireNonNull(expiresAt);

        if (!expiresAt.isAfter(issuedAt)) {

            throw new IllegalArgumentException(
                    "Session expiration must follow issuance."
            );
        }
    }

    // =====================================================
    // GETTERS
    // =====================================================

    public UUID getToken() {

        return token;
    }

    public String getAccountId() {

        return accountId;
    }

    public UUID getContextId() {

        return contextId;
    }

    public Instant getIssuedAt() {

        return issuedAt;
    }

    public Instant getExpiresAt() {

        return expiresAt;
    }

    // =====================================================
    // SESSION VALIDATION
    // =====================================================

    public boolean isExpired(Instant now) {

        Objects.requireNonNull(now);

        return !now.isBefore(expiresAt);
    }

    public boolean belongsTo(UUID contextId) {

        return this.contextId.equals(contextId);
    }

    // =====================================================
    // SESSION REPORT
    // =====================================================

    public String getSessionReport() {

        return """

                ========================================
                ADMINISTRATIVE SESSION
                ========================================

                ACCOUNT ID ....... %s
                ISSUED AT ........ %s
                EXPIRES AT ....... %s

                ========================================
                """.formatted(

                accountId,

                issuedAt,

                expiresAt
        );
    }
}
