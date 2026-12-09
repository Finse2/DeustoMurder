
package administration.authentication;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents the admin session.
 */
public final class AdminSession {

    /** Token stored as <code>UUID</code>. */
    private final UUID token;

    /** Account ID stored as <code>String</code>. */
    private final String accountId;

    /** Context ID stored as <code>UUID</code>. */
    private final UUID contextId;

    /** Issued at stored as <code>Instant</code>. */
    private final Instant issuedAt;

    /** Expires at stored as <code>Instant</code>. */
    private final Instant expiresAt;

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    /**
     * Creates a new <code>AdminSession</code>.
     *
     * @param token token (<code>UUID</code>)
     * @param accountId account ID (<code>String</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @param issuedAt issued at (<code>Instant</code>)
     * @param expiresAt expires at (<code>Instant</code>)
     */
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

    /**
     * Returns the token.
     * Reads <code>token</code>.
     *
     * @return the token
     */
    public UUID getToken() {

        return token;
    }

    /**
     * Returns the account ID.
     * Reads <code>accountId</code>.
     *
     * @return the account ID
     */
    public String getAccountId() {

        return accountId;
    }

    /**
     * Returns the context ID.
     * Reads <code>contextId</code>.
     *
     * @return the context ID
     */
    public UUID getContextId() {

        return contextId;
    }

    /**
     * Returns the issued at.
     * Reads <code>issuedAt</code>.
     *
     * @return the issued at
     */
    public Instant getIssuedAt() {

        return issuedAt;
    }

    /**
     * Returns the expires at.
     * Reads <code>expiresAt</code>.
     *
     * @return the expires at
     */
    public Instant getExpiresAt() {

        return expiresAt;
    }

    // =====================================================
    // SESSION VALIDATION
    // =====================================================

    /**
     * Reports whether expired applies.
     *
     * @param now now (<code>Instant</code>)
     * @return whether expired applies
     */
    public boolean isExpired(Instant now) {

        Objects.requireNonNull(now);

        return !now.isBefore(expiresAt);
    }

    /**
     * Returns the result of the belongs to operation.
     * Delegates to <code>this.contextId.equals</code>.
     *
     * @param contextId context ID (<code>UUID</code>)
     * @return the result of the check
     */
    public boolean belongsTo(UUID contextId) {

        return this.contextId.equals(contextId);
    }

    // =====================================================
    // SESSION REPORT
    // =====================================================

    /**
     * Returns the session report.
     *
     * @return the session report
     */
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
