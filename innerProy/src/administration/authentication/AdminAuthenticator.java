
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

public final class AdminAuthenticator {

    // =====================================================
    // SECURITY CONFIGURATION
    // =====================================================

    private static final String HASH_ALGORITHM =
            "PBKDF2WithHmacSHA256";

    private static final int HASH_ITERATIONS =
            600_000;

    private static final int HASH_LENGTH =
            256;

    private static final int SALT_LENGTH =
            32;

    private static final int MIN_PASSWORD_LENGTH =
            16;

    private static final int MAX_PASSWORD_LENGTH =
            256;

    private static final int MAX_FAILED_ATTEMPTS =
            5;

    private static final Duration LOCKOUT_DURATION =
            Duration.ofSeconds(30);

    private static final Duration SESSION_DURATION =
            Duration.ofMinutes(15);

    // =====================================================
    // INTERNAL ACCOUNT REPRESENTATION
    // =====================================================

    private record Credential(

            AdminIdentity identity,

            byte[] salt,

            byte[] passwordHash

    ) {}

    // =====================================================
    // AUTHENTICATION STATE
    // =====================================================

    private final SecureRandom random =
            new SecureRandom();

    private final Clock clock;

    private final Map<String, Credential> accounts =
            new HashMap<>();

    private final Map<UUID, AdminSession> sessions =
            new HashMap<>();

    private final byte[] dummySalt;

    private final byte[] dummyHash =
            new byte[HASH_LENGTH / 8];

    private int failedAttempts;

    private Instant lockedUntil =
            Instant.MIN;

    // =====================================================
    // CONSTRUCTORS
    // =====================================================

    public AdminAuthenticator() {

        this(Clock.systemUTC());
    }

    public AdminAuthenticator(Clock clock) {

        this.clock = Objects.requireNonNull(clock);

        this.dummySalt = new byte[SALT_LENGTH];

        random.nextBytes(dummySalt);
    }

    // =====================================================
    // TRUSTED ACCOUNT REGISTRATION
    // =====================================================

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

    public synchronized void revokeContext(
            UUID contextId
    ) {

        Objects.requireNonNull(contextId);

        sessions.values().removeIf(

                session ->
                        session.belongsTo(contextId)
        );
    }

    private void revokeAccountSessions(
            String accountId
    ) {

        sessions.values().removeIf(

                session ->
                        session.getAccountId()
                                .equals(accountId)
        );
    }

    private void purgeExpiredSessions() {

        Instant now = clock.instant();

        sessions.values().removeIf(

                session ->
                        session.isExpired(now)
        );
    }

    public synchronized int getActiveSessionCount() {

        purgeExpiredSessions();

        return sessions.size();
    }

    // =====================================================
    // TRUSTED ACCOUNT MANAGEMENT
    // =====================================================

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

    private void registerFailedAttempt() {

        failedAttempts++;

        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {

            lockedUntil = clock.instant()
                    .plus(LOCKOUT_DURATION);

            failedAttempts = 0;
        }
    }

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
