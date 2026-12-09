
package administration.authentication;

import administration.AdminIdentity;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Represents the admin authenticator.
 */
public final class AdminAuthenticator {

    // =====================================================
    // SECURITY CONFIGURATION
    // =====================================================

    /** Hash algorithm stored as <code>String</code>. */
    private static final String HASH_ALGORITHM =
            "PBKDF2WithHmacSHA256";

    /** Hash iterations stored as <code>int</code>. */
    private static final int HASH_ITERATIONS =
            600_000;

    /** Hash length stored as <code>int</code>. */
    private static final int HASH_LENGTH =
            256;

    /** Salt length stored as <code>int</code>. */
    private static final int SALT_LENGTH =
            32;

    /** Min password length stored as <code>int</code>. */
    private static final int MIN_PASSWORD_LENGTH =
            16;

    /** Max password length stored as <code>int</code>. */
    private static final int MAX_PASSWORD_LENGTH =
            256;

    /** Max failed attempts stored as <code>int</code>. */
    private static final int MAX_FAILED_ATTEMPTS =
            5;

    /** Lockout duration stored as <code>Duration</code>. */
    private static final Duration LOCKOUT_DURATION =
            Duration.ofSeconds(30);

    /** Session duration stored as <code>Duration</code>. */
    private static final Duration SESSION_DURATION =
            Duration.ofMinutes(15);

    // =====================================================
    // INTERNAL ACCOUNT REPRESENTATION
    // =====================================================

    /**
     * Represents the data record for credential.
     * @param identity identity (<code>AdminIdentity</code>)
     * @param salt salt (<code>byte[]</code>)
     * @param passwordHash password hash (<code>byte[]</code>)
     */
    private record Credential(

            AdminIdentity identity,

            byte[] salt,

            byte[] passwordHash

    ) {}

    // =====================================================
    // AUTHENTICATION STATE
    // =====================================================

    /** Random stored as <code>SecureRandom</code>. */
    private final SecureRandom random =
            new SecureRandom();

    /** Clock stored as <code>Clock</code>. */
    private final Clock clock;

    /** Accounts stored as <code>Map&lt;String, Credential&gt;</code>. */
    private final Map<String, Credential> accounts =
            new HashMap<>();

    /** Sessions stored as <code>Map&lt;UUID, AdminSession&gt;</code>. */
    private final Map<UUID, AdminSession> sessions =
            new HashMap<>();

    /** Dummy salt stored as <code>byte[]</code>. */
    private final byte[] dummySalt;

    /** Dummy hash stored as <code>byte[]</code>. */
    private final byte[] dummyHash =
            new byte[HASH_LENGTH / 8];

    /** Failed attempts stored as <code>int</code>. */
    private int failedAttempts;

    /** Locked until stored as <code>Instant</code>. */
    private Instant lockedUntil =
            Instant.MIN;

    // =====================================================
    // CONSTRUCTORS
    // =====================================================

    /**
     * Creates a new <code>AdminAuthenticator</code>.
     */
    public AdminAuthenticator() {

        this(Clock.systemUTC());
    }

    /**
     * Creates a new <code>AdminAuthenticator</code>.
     *
     * @param clock clock (<code>Clock</code>)
     */
    public AdminAuthenticator(Clock clock) {

        this.clock = Objects.requireNonNull(clock);

        this.dummySalt = new byte[SALT_LENGTH];

        random.nextBytes(dummySalt);
    }

    // =====================================================
    // TRUSTED ACCOUNT REGISTRATION
    // =====================================================

    /**
     * Registers the account.
     * Execution is synchronized on the method's monitor.
     *
     * @param identity identity (<code>AdminIdentity</code>)
     * @param password password (<code>char[]</code>)
     */
    public synchronized void registerAccount(
            AdminIdentity identity,
            char[] password
    ) {

        Objects.requireNonNull(identity);

        validateNewPassword(password);

        if (!identity.role().isAdministrative()) {

            throw new IllegalArgumentException(
                    "An investigator cannot register "
                            + "as an administrative account."
            );
        }

        if (accounts.containsKey(
                identity.accountId()
        )) {

            throw new IllegalArgumentException(
                    "Administrative account already exists."
            );
        }

        byte[] salt = new byte[SALT_LENGTH];

        random.nextBytes(salt);

        byte[] passwordHash =
                hashPassword(password, salt);

        accounts.put(

                identity.accountId(),

                new Credential(
                        identity,
                        salt,
                        passwordHash
                )
        );
    }

    // =====================================================
    // AUTHENTICATION
    // =====================================================

    /**
     * Returns the result of the authenticate operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param accountId account ID (<code>String</code>)
     * @param password password (<code>char[]</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the resulting <code>Optional&lt;AdminSession&gt;</code> value
     */
    public synchronized Optional<AdminSession> authenticate(

            String accountId,

            char[] password,

            UUID contextId

    ) {

        Objects.requireNonNull(contextId);

        if (isLoginLocked()) {

            return Optional.empty();
        }

        if (password == null
                || password.length == 0
                || password.length > MAX_PASSWORD_LENGTH) {

            registerFailedAttempt();

            return Optional.empty();
        }

        String normalizedId =
                normalizeAccountId(accountId);

        Credential credential =
                accounts.get(normalizedId);

        // Perform password hashing even when the account
        // does not exist.

        byte[] salt = credential == null

                ? dummySalt

                : credential.salt();

        byte[] expectedHash = credential == null

                ? dummyHash

                : credential.passwordHash();

        byte[] suppliedHash =
                hashPassword(password, salt);

        boolean passwordMatches;

        try {

            passwordMatches = MessageDigest.isEqual(

                    expectedHash,

                    suppliedHash
            );

        } finally {

            Arrays.fill(suppliedHash, (byte) 0);
        }

        boolean valid =

                credential != null

                        && credential.identity().enabled()

                        && passwordMatches;

        if (!valid) {

            registerFailedAttempt();

            return Optional.empty();
        }

        // Successful authentication.

        failedAttempts = 0;

        lockedUntil = Instant.MIN;

        purgeExpiredSessions();

        // Only one active session per administrative account.

        revokeAccountSessions(normalizedId);

        Instant now = clock.instant();

        AdminSession session = new AdminSession(

                UUID.randomUUID(),

                normalizedId,

                contextId,

                now,

                now.plus(SESSION_DURATION)
        );

        sessions.put(
                session.getToken(),
                session
        );

        return Optional.of(session);
    }

    // =====================================================
    // SESSION VALIDATION
    // =====================================================

    /**
     * Validates the session.
     * Execution is synchronized on the method's monitor.
     *
     * @param token token (<code>UUID</code>)
     * @param contextId context ID (<code>UUID</code>)
     * @return the resulting <code>Optional&lt;AdminIdentity&gt;</code> value
     */
    public synchronized Optional<AdminIdentity> validateSession(

            UUID token,

            UUID contextId

    ) {

        if (token == null || contextId == null) {

            return Optional.empty();
        }

        AdminSession session =
                sessions.get(token);

        if (session == null) {

            return Optional.empty();
        }

        if (session.isExpired(clock.instant())) {

            sessions.remove(token);

            return Optional.empty();
        }

        if (!session.belongsTo(contextId)) {

            return Optional.empty();
        }

        Credential credential =
                accounts.get(session.getAccountId());

        if (credential == null
                || !credential.identity().isAdministrative()) {

            sessions.remove(token);

            return Optional.empty();
        }

        return Optional.of(
                credential.identity()
        );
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

        AdminSession session = sessions.get(token);

        if (session == null
                || !session.belongsTo(contextId)) {

            return false;
        }

        sessions.remove(token);

        return true;
    }

    // =====================================================
    // SESSION REVOCATION
    // =====================================================

    /**
     * Performs the revoke context operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param contextId context ID (<code>UUID</code>)
     */
    public synchronized void revokeContext(
            UUID contextId
    ) {

        Objects.requireNonNull(contextId);

        sessions.values().removeIf(

                session ->
                        session.belongsTo(contextId)
        );
    }

    /**
     * Performs the revoke account sessions operation.
     *
     * @param accountId account ID (<code>String</code>)
     */
    private void revokeAccountSessions(
            String accountId
    ) {

        sessions.values().removeIf(

                session ->
                        session.getAccountId()
                                .equals(accountId)
        );
    }

    /**
     * Performs the purge expired sessions operation.
     */
    private void purgeExpiredSessions() {

        Instant now = clock.instant();

        sessions.values().removeIf(

                session ->
                        session.isExpired(now)
        );
    }

    /**
     * Returns the active session count.
     * Execution is synchronized on the method's monitor.
     *
     * @return the active session count
     */
    public synchronized int getActiveSessionCount() {

        purgeExpiredSessions();

        return sessions.size();
    }

    // =====================================================
    // TRUSTED ACCOUNT MANAGEMENT
    // =====================================================

    /**
     * Sets the account enabled.
     * Execution is synchronized on the method's monitor.
     *
     * @param accountId account ID (<code>String</code>)
     * @param enabled enabled (<code>boolean</code>)
     * @return the result of the check
     */
    public synchronized boolean setAccountEnabled(

            String accountId,

            boolean enabled

    ) {

        String normalizedId =
                normalizeAccountId(accountId);

        Credential existing =
                accounts.get(normalizedId);

        if (existing == null) {

            return false;
        }

        AdminIdentity updatedIdentity =
                existing.identity().withEnabled(enabled);

        accounts.put(

                normalizedId,

                new Credential(

                        updatedIdentity,

                        existing.salt(),

                        existing.passwordHash()
                )
        );

        if (!enabled) {

            revokeAccountSessions(normalizedId);
        }

        return true;
    }

    // =====================================================
    // LOGIN RATE LIMITING
    // =====================================================

    /**
     * Reports whether login locked applies.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether login locked applies
     */
    public synchronized boolean isLoginLocked() {

        Instant now = clock.instant();

        if (now.isBefore(lockedUntil)) {

            return true;
        }

        if (!lockedUntil.equals(Instant.MIN)) {

            failedAttempts = 0;

            lockedUntil = Instant.MIN;
        }

        return false;
    }

    /**
     * Registers the failed attempt.
     */
    private void registerFailedAttempt() {

        failedAttempts++;

        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {

            lockedUntil = clock.instant()
                    .plus(LOCKOUT_DURATION);

            failedAttempts = 0;
        }
    }

    /**
     * Returns the lockout seconds remaining.
     * Execution is synchronized on the method's monitor.
     *
     * @return the lockout seconds remaining
     */
    public synchronized long getLockoutSecondsRemaining() {

        Instant now = clock.instant();

        if (!now.isBefore(lockedUntil)) {

            return 0;
        }

        long milliseconds = Duration.between(

                now,

                lockedUntil

        ).toMillis();

        return (milliseconds + 999) / 1000;
    }

    // =====================================================
    // PASSWORD HASHING
    // =====================================================

    /**
     * Returns the result of the hash password operation.
     *
     * @param password password (<code>char[]</code>)
     * @param salt salt (<code>byte[]</code>)
     * @return the resulting <code>byte[]</code> value
     */
    private static byte[] hashPassword(
            char[] password,
            byte[] salt
    ) {

        PBEKeySpec specification = new PBEKeySpec(

                password,

                salt,

                HASH_ITERATIONS,

                HASH_LENGTH
        );

        try {

            SecretKeyFactory factory =
                    SecretKeyFactory.getInstance(
                            HASH_ALGORITHM
                    );

            return factory.generateSecret(
                    specification
            ).getEncoded();

        } catch (GeneralSecurityException exception) {

            throw new IllegalStateException(

                    "Password hashing unavailable.",

                    exception
            );

        } finally {

            specification.clearPassword();
        }
    }

    // =====================================================
    // VALIDATION
    // =====================================================

    /**
     * Validates the new password.
     *
     * @param password password (<code>char[]</code>)
     */
    private static void validateNewPassword(
            char[] password
    ) {

        Objects.requireNonNull(password);

        if (password.length < MIN_PASSWORD_LENGTH

                || password.length > MAX_PASSWORD_LENGTH) {

            throw new IllegalArgumentException(

                    "Password length must be between "

                            + MIN_PASSWORD_LENGTH

                            + " and "

                            + MAX_PASSWORD_LENGTH

                            + " characters."
            );
        }
    }

    /**
     * Returns the result of the normalize account ID operation.
     *
     * @param accountId account ID (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private static String normalizeAccountId(
            String accountId
    ) {

        if (accountId == null
                || accountId.length() > 128) {

            return "";
        }

        return accountId.strip()
                .toUpperCase(Locale.ROOT);
    }
}
