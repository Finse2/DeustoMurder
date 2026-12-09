
package utils.JDBC;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;

/**
 * Represents the database config.
 */
public final class DatabaseConfig {

    // DATABASE BACKENDS

    /**
     * Enumerates the supported database type.
     */
    public enum DatabaseType {
        /** Enumeration value for sqlite. */
        SQLITE,
        /** Enumeration value for rqlite managed. */
        RQLITE_MANAGED,
        /** Enumeration value for rqlite remote. */
        RQLITE_REMOTE
    }

    // DEFAULT VALUES

    /** Rqlite version stored as <code>String</code>. */
    public static final String RQLITE_VERSION = "10.6.5";

    /** Default http port stored as <code>int</code>. */
    public static final int DEFAULT_HTTP_PORT = 4001;
    /** Default raft port stored as <code>int</code>. */
    public static final int DEFAULT_RAFT_PORT = 4002;

    /** Default directory stored as <code>Path</code>. */
    private static final Path DEFAULT_DIRECTORY =
            Path.of(
                    System.getProperty("user.home"),
                    ".deustomurder"
            );

    // CONFIGURATION FIELDS

    /** Database type stored as <code>DatabaseType</code>. */
    private final DatabaseType databaseType;

    /** Sqlite file stored as <code>Path</code>. */
    private final Path sqliteFile;

    /** Rqlite directory stored as <code>Path</code>. */
    private final Path rqliteDirectory;
    /** Rqlite executable stored as <code>Path</code>. */
    private final Path rqliteExecutable;

    /** Http port stored as <code>int</code>. */
    private final int httpPort;
    /** Raft port stored as <code>int</code>. */
    private final int raftPort;

    /** Startup timeout stored as <code>Duration</code>. */
    private final Duration startupTimeout;

    /** Remote URL stored as <code>String</code>. */
    private final String remoteUrl;
    /** Download checksum stored as <code>String</code>. */
    private final String downloadChecksum;

    // SINGLETON

    /**
     * Represents the holder.
     */
    private static class Holder {

        /** Instance stored as <code>DatabaseConfig</code>. */
        private static final DatabaseConfig INSTANCE =
                new DatabaseConfig();
    }

    /**
     * Returns the instance.
     * Reads <code>Holder.INSTANCE</code>.
     *
     * @return the instance
     */
    public static DatabaseConfig getInstance() {
        return Holder.INSTANCE;
    }

    // CONSTRUCTOR

    /**
     * Creates a new <code>DatabaseConfig</code>.
     */
    private DatabaseConfig() {

        databaseType = DatabaseType.valueOf(
                System.getProperty(
                        "database.type",
                        "RQLITE_MANAGED"
                ).trim().toUpperCase(Locale.ROOT)
        );

        sqliteFile = readPath(
                "database.sqlite.file",
                DEFAULT_DIRECTORY.resolve("database.db")
        );

        rqliteDirectory = readPath(
                "rqlite.directory",
                DEFAULT_DIRECTORY.resolve("rqlite")
        );

        httpPort = readInteger(
                "rqlite.http.port",
                DEFAULT_HTTP_PORT
        );

        raftPort = readInteger(
                "rqlite.raft.port",
                DEFAULT_RAFT_PORT
        );

        startupTimeout = Duration.ofSeconds(
                readInteger(
                        "rqlite.startup.timeout",
                        30
                )
        );

        remoteUrl = System.getProperty(
                "rqlite.remote.url",
                ""
        ).trim();

        downloadChecksum = System.getProperty(
                "rqlite.download.sha256",
                ""
        ).trim();

        String executable = System.getProperty(
                "rqlite.executable",
                ""
        ).trim();

        rqliteExecutable = executable.isBlank()
                ? null
                : Path.of(executable)
                .toAbsolutePath()
                .normalize();

        validate();
    }

    // CONFIGURATION VALIDATION

    /**
     * Validates the value or state handled by this method.
     */
    private void validate() {

        validatePort(httpPort, "HTTP");
        validatePort(raftPort, "Raft");

        if (httpPort == raftPort) {

            throw new IllegalArgumentException(
                    "HTTP and Raft ports must be different."
            );
        }

        if (startupTimeout.isZero()
                || startupTimeout.isNegative()) {

            throw new IllegalArgumentException(
                    "Startup timeout must be positive."
            );
        }

        if (!downloadChecksum.isBlank()
                && !downloadChecksum.matches(
                "(?i)[0-9a-f]{64}"
        )) {

            throw new IllegalArgumentException(
                    "Invalid SHA-256 checksum."
            );
        }

        if (databaseType == DatabaseType.RQLITE_REMOTE) {

            if (remoteUrl.isBlank()) {

                throw new IllegalArgumentException(
                        "Remote rqlite URL is required."
                );
            }

            URI uri = URI.create(remoteUrl);

            boolean validScheme =
                    "http".equalsIgnoreCase(uri.getScheme())
                            || "https".equalsIgnoreCase(uri.getScheme());

            if (!validScheme
                    || uri.getHost() == null
                    || uri.getUserInfo() != null
                    || uri.getPort() > 65535
                    || uri.getPort() == 0) {

                throw new IllegalArgumentException(
                        "Invalid remote rqlite URL."
                );
            }
        }
    }

    /**
     * Validates the port.
     *
     * @param port port (<code>int</code>)
     * @param name name (<code>String</code>)
     */
    private static void validatePort(
            int port,
            String name
    ) {

        if (port < 1 || port > 65535) {

            throw new IllegalArgumentException(
                    "Invalid " + name + " port: " + port
            );
        }
    }

    // CONFIGURATION UTILITIES

    /**
     * Reads the path.
     *
     * @param property property (<code>String</code>)
     * @param defaultPath default path (<code>Path</code>)
     * @return the resulting <code>Path</code> value
     */
    private static Path readPath(
            String property,
            Path defaultPath
    ) {

        return Path.of(
                System.getProperty(
                        property,
                        defaultPath.toString()
                )
        ).toAbsolutePath().normalize();
    }

    /**
     * Reads the integer.
     *
     * @param property property (<code>String</code>)
     * @param defaultValue default value (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    private static int readInteger(
            String property,
            int defaultValue
    ) {

        String value = System.getProperty(property);

        if (value == null) {
            return defaultValue;
        }

        try {

            return Integer.parseInt(value.trim());

        } catch (NumberFormatException e) {

            throw new IllegalArgumentException(
                    "Invalid integer for " + property,
                    e
            );
        }
    }

    // CONNECTION URLS

    /**
     * Returns the JDBC URL.
     *
     * @return the JDBC URL
     */
    public String getJdbcUrl() {

        return switch (databaseType) {

            case SQLITE ->
                    "jdbc:sqlite:" + sqliteFile;

            case RQLITE_MANAGED ->
                    getManagedJdbcUrl();

            case RQLITE_REMOTE ->
                    "jdbc:rqlite:" + remoteUrl;
        };
    }

    /**
     * Returns the managed JDBC URL.
     *
     * @return the managed JDBC URL
     */
    public String getManagedJdbcUrl() {

        return "jdbc:rqlite:" + getManagedServerUrl();
    }

    /**
     * Returns the managed server URL.
     *
     * @return the managed server URL
     */
    public String getManagedServerUrl() {

        return "http://127.0.0.1:" + httpPort;
    }

    // DATABASE TYPE

    /**
     * Returns the database type.
     * Reads <code>databaseType</code>.
     *
     * @return the database type
     */
    public DatabaseType getDatabaseType() {
        return databaseType;
    }

    /**
     * Reports whether sq lite applies.
     *
     * @return whether sq lite applies
     */
    public boolean isSQLite() {
        return databaseType == DatabaseType.SQLITE;
    }

    /**
     * Reports whether rqlite applies.
     *
     * @return whether rqlite applies
     */
    public boolean isRqlite() {
        return databaseType != DatabaseType.SQLITE;
    }

    /**
     * Reports whether managed rqlite applies.
     *
     * @return whether managed rqlite applies
     */
    public boolean isManagedRqlite() {
        return databaseType == DatabaseType.RQLITE_MANAGED;
    }

    /**
     * Reports whether remote rqlite applies.
     *
     * @return whether remote rqlite applies
     */
    public boolean isRemoteRqlite() {
        return databaseType == DatabaseType.RQLITE_REMOTE;
    }

    // PATHS

    /**
     * Returns the sq lite file.
     * Reads <code>sqliteFile</code>.
     *
     * @return the sq lite file
     */
    public Path getSQLiteFile() {
        return sqliteFile;
    }

    /**
     * Returns the rqlite directory.
     * Reads <code>rqliteDirectory</code>.
     *
     * @return the rqlite directory
     */
    public Path getRqliteDirectory() {
        return rqliteDirectory;
    }

    /**
     * Returns the rqlite data directory.
     * Delegates to <code>rqliteDirectory.resolve</code>.
     *
     * @return the rqlite data directory
     */
    public Path getRqliteDataDirectory() {
        return rqliteDirectory.resolve("data");
    }

    /**
     * Returns the rqlite log file.
     * Delegates to <code>rqliteDirectory.resolve</code>.
     *
     * @return the rqlite log file
     */
    public Path getRqliteLogFile() {
        return rqliteDirectory.resolve("rqlite.log");
    }

    /**
     * Returns the windows executable.
     * Delegates to <code>rqliteDirectory.resolve</code>.
     *
     * @return the windows executable
     */
    public Path getWindowsExecutable() {
        return rqliteDirectory.resolve("rqlited.exe");
    }

    /**
     * Returns the rqlite executable.
     * Reads <code>rqliteExecutable</code>.
     *
     * @return the rqlite executable
     */
    public Path getRqliteExecutable() {
        return rqliteExecutable;
    }

    // SERVER CONFIGURATION

    /**
     * Returns the http port.
     * Reads <code>httpPort</code>.
     *
     * @return the http port
     */
    public int getHttpPort() {
        return httpPort;
    }

    /**
     * Returns the raft port.
     * Reads <code>raftPort</code>.
     *
     * @return the raft port
     */
    public int getRaftPort() {
        return raftPort;
    }

    /**
     * Returns the startup timeout.
     * Reads <code>startupTimeout</code>.
     *
     * @return the startup timeout
     */
    public Duration getStartupTimeout() {
        return startupTimeout;
    }

    /**
     * Returns the remote URL.
     * Reads <code>remoteUrl</code>.
     *
     * @return the remote URL
     */
    public String getRemoteUrl() {
        return remoteUrl;
    }

    /**
     * Returns the download checksum.
     * Reads <code>downloadChecksum</code>.
     *
     * @return the download checksum
     */
    public String getDownloadChecksum() {
        return downloadChecksum;
    }

    /**
     * Returns the rqlite version.
     * Reads <code>RQLITE_VERSION</code>.
     *
     * @return the rqlite version
     */
    public String getRqliteVersion() {
        return RQLITE_VERSION;
    }

    /**
     * Returns the windows download URL.
     *
     * @return the windows download URL
     */
    public String getWindowsDownloadUrl() {

        return "https://github.com/rqlite/rqlite/releases/download/v"
                + RQLITE_VERSION
                + "/rqlite-v"
                + RQLITE_VERSION
                + "-win64.zip";
    }

    // DEBUGGING

    /**
     * Returns a string representation of this object.
     *
     * @return string representation of this object
     */
    @Override
    public String toString() {

        return "DatabaseConfig{" +
                "databaseType=" + databaseType +
                ", sqliteFile=" + sqliteFile +
                ", rqliteDirectory=" + rqliteDirectory +
                ", httpPort=" + httpPort +
                ", raftPort=" + raftPort +
                ", startupTimeout=" + startupTimeout +
                ", rqliteVersion=" + RQLITE_VERSION +
                ", checksumConfigured=" +
                !downloadChecksum.isBlank() +
                '}';
    }
}
