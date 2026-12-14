
package utils.JDBC;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Represents the JDBC dependency handler.
 */
public final class JDBCDependencyHandler {

    // LOGGING

    /** Logger stored as <code>Logger</code>. */
    private static final Logger LOGGER =
            Logger.getLogger(
                    JDBCDependencyHandler.class.getName()
            );


// CONFIGURATION

    /** Config stored as <code>DatabaseConfig</code>. */
    private static final DatabaseConfig CONFIG =
            DatabaseConfig.getInstance();

    /** Version stored as <code>String</code>. */
    private static final String VERSION =
            CONFIG.getRqliteVersion();

    /** Http port stored as <code>int</code>. */
    private static final int HTTP_PORT =
            CONFIG.getHttpPort();

    /** Raft port stored as <code>int</code>. */
    private static final int RAFT_PORT =
            CONFIG.getRaftPort();

    /** Directory stored as <code>Path</code>. */
    private static final Path DIRECTORY =
            CONFIG.getRqliteDirectory();

    /** Data stored as <code>Path</code>. */
    private static final Path DATA =
            CONFIG.getRqliteDataDirectory();

    /** Log file stored as <code>Path</code>. */
    private static final Path LOG_FILE =
            CONFIG.getRqliteLogFile();

    /** Windows executable stored as <code>Path</code>. */
    private static final Path WINDOWS_EXECUTABLE =
            CONFIG.getWindowsExecutable();

    /** Download URL stored as <code>String</code>. */
    private static final String DOWNLOAD_URL =
            CONFIG.getWindowsDownloadUrl();

    /** Expected sha256 stored as <code>String</code>. */
    private static final String EXPECTED_SHA256 =
            CONFIG.getDownloadChecksum();

    /** Server URL stored as <code>String</code>. */
    private static final String SERVER_URL =
            CONFIG.getManagedServerUrl();

    /** Startup timeout stored as <code>Duration</code>. */
    private static final Duration STARTUP_TIMEOUT =
            CONFIG.getStartupTimeout();

    /** Client stored as <code>HttpClient</code>. */
    private static final HttpClient CLIENT =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(2))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();


    // PROCESS MANAGEMENT

    /** Server process stored as <code>Process</code>. */
    private static Process serverProcess;
    /** Owns process stored as <code>boolean</code>. */
    private static boolean ownsProcess;
    /** Shutdown hook registered stored as <code>boolean</code>. */
    private static boolean shutdownHookRegistered;

    /**
     * Creates a new <code>JDBCDependencyHandler</code>.
     */
    private JDBCDependencyHandler() {}

    // SERVER STARTUP

    /**
     * Starts the server.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>Process</code> value
     * @throws Exception if the operation reports this exception
     */
    public static synchronized Process startServer()
            throws Exception {

        if (serverProcess != null) {

            if (serverProcess.isAlive()) {

                waitUntilReady(serverProcess);

                return serverProcess;
            }

            serverProcess = null;
            ownsProcess = false;
        }

        // A ready endpoint says nothing about which data directory it serves.
        requireFreeManagedPorts();

        Files.createDirectories(DIRECTORY);
        Files.createDirectories(DATA);

        Path executable = resolveExecutable();

        registerShutdownHook();

        ProcessBuilder builder = new ProcessBuilder(

                executable.toString(),

                "-node-id=1",

                "-http-addr=127.0.0.1:" + HTTP_PORT,

                "-raft-addr=127.0.0.1:" + RAFT_PORT,

                DATA.toString()
        );

        builder.directory(DIRECTORY.toFile());

        builder.redirectErrorStream(true);

        builder.redirectOutput(
                ProcessBuilder.Redirect.appendTo(
                        LOG_FILE.toFile()
                )
        );

        LOGGER.info("Starting rqlite server...");

        // Resolving the native executable can take time on a first install.
        requireFreeManagedPorts();
        serverProcess = builder.start();
        ownsProcess = true;

        try {

            waitUntilReady(serverProcess);

            LOGGER.info(
                    "rqlite is ready at " + SERVER_URL
            );

            return serverProcess;

        } catch (Exception e) {

            stopServer();

            throw e;
        }
    }

    // SERVER SHUTDOWN

    /**
     * Stops the server.
     * Execution is synchronized on the method's monitor.
     */
    public static synchronized void stopServer() {

        if (!ownsProcess || serverProcess == null) {
            return;
        }

        Process process = serverProcess;

        try {

            if (process.isAlive()) {

                LOGGER.info(
                        "Stopping managed rqlite server..."
                );

                process.destroy();

                if (!process.waitFor(
                        5, TimeUnit.SECONDS
                )) {

                    LOGGER.warning(
                            "Graceful shutdown timed out."
                    );

                    process.destroyForcibly();

                    process.waitFor(
                            5, TimeUnit.SECONDS
                    );
                }
            }

        } catch (InterruptedException e) {

            process.destroyForcibly();

            Thread.currentThread().interrupt();

        } finally {

            if (!process.isAlive()) {

                serverProcess = null;
                ownsProcess = false;

                LOGGER.info("rqlite server stopped.");

            } else {

                LOGGER.warning(
                        "rqlite process has not exited."
                );
            }
        }
    }

    /**
     * Registers the shutdown hook.
     * Execution is synchronized on the method's monitor.
     */
    private static synchronized void registerShutdownHook() {

        if (shutdownHookRegistered) {
            return;
        }

        Runtime.getRuntime().addShutdownHook(
                new Thread(
                        JDBCDependencyHandler::stopServer,
                        "Rqlite-Shutdown"
                )
        );

        shutdownHookRegistered = true;
    }

    // SERVER STATUS

    /**
     * Reports whether managed server applies.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether managed server applies
     */
    public static synchronized boolean isManagedServer() {

        return ownsProcess
                && serverProcess != null
                && serverProcess.isAlive();
    }

    /**
     * Reports whether running applies.
     *
     * @return whether running applies
     */
    public static boolean isRunning() {

        try {

            return isReady();

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            return false;
        }
    }

    /**
     * Returns the process ID.
     * Execution is synchronized on the method's monitor.
     *
     * @return the process ID
     */
    public static synchronized long getProcessId() {

        if (serverProcess == null
                || !serverProcess.isAlive()) {

            return -1;
        }

        return serverProcess.pid();
    }

    /**
     * Returns the server URL.
     * Reads <code>SERVER_URL</code>.
     *
     * @return the server URL
     */
    public static String getServerUrl() {
        return SERVER_URL;
    }

    /**
     * Returns the JDBC URL.
     *
     * @return the JDBC URL
     */
    public static String getJdbcUrl() {
        return "jdbc:rqlite:" + SERVER_URL;
    }

    /**
     * Returns the data directory.
     * Reads <code>DATA</code>.
     *
     * @return the data directory
     */
    public static Path getDataDirectory() {
        return DATA;
    }

    /**
     * Returns the log file.
     * Reads <code>LOG_FILE</code>.
     *
     * @return the log file
     */
    public static Path getLogFile() {
        return LOG_FILE;
    }

    // CONFIGURATION VALIDATION

    /**
     * Validates the configuration.
     */
    private static void validateConfiguration() {

        if (HTTP_PORT < 1 || HTTP_PORT > 65535
                || RAFT_PORT < 1 || RAFT_PORT > 65535) {

            throw new IllegalArgumentException(
                    "Invalid rqlite port configuration."
            );
        }

        if (HTTP_PORT == RAFT_PORT) {

            throw new IllegalArgumentException(
                    "HTTP and Raft ports must be different."
            );
        }

        if (STARTUP_TIMEOUT.isZero()
                || STARTUP_TIMEOUT.isNegative()) {

            throw new IllegalArgumentException(
                    "Startup timeout must be positive."
            );
        }
    }

    // OPERATING SYSTEM HANDLING

    /**
     * Resolves the executable.
     *
     * @return the resulting <code>Path</code> value
     * @throws Exception if the operation reports this exception
     */
    private static Path resolveExecutable() throws Exception {
        Path executableOverride =
                CONFIG.getRqliteExecutable();

        if (executableOverride != null) {

            if (!Files.isRegularFile(executableOverride)
                    || !Files.isExecutable(executableOverride)) {

                throw new IOException(
                        "Invalid rqlite executable: "
                                + executableOverride
                );
            }

            return executableOverride;
        }

        String os = System.getProperty("os.name")
                .toLowerCase(Locale.ROOT);

        if (os.startsWith("windows")) {

            Path installed =
                    findExecutable("rqlited.exe");

            if (installed != null) {
                return installed;
            }

            if (Files.notExists(WINDOWS_EXECUTABLE)) {
                installWindows();
            }

            return WINDOWS_EXECUTABLE;
        }

        if (os.contains("mac") || os.contains("darwin")) {
            return resolveMacExecutable();
        }

        if (os.contains("linux")) {
            return resolveLinuxExecutable();
        }

        throw new UnsupportedOperationException(
                "Unsupported operating system: " + os
        );
    }

    // MACOS

    /**
     * Resolves the mac executable.
     *
     * @return the resulting <code>Path</code> value
     * @throws Exception if the operation reports this exception
     */
    private static Path resolveMacExecutable()
            throws Exception {

        Path executable = findMacExecutable();

        if (executable != null) {
            return executable;
        }

        Path brew = findExecutable("brew");

        if (brew == null) {

            brew = firstExecutable(
                    Path.of("/opt/homebrew/bin/brew"),
                    Path.of("/usr/local/bin/brew")
            );
        }

        if (brew == null) {

            throw new IOException(
                    "Homebrew is not installed. "
                            + "Install Homebrew from "
                            + "https://brew.sh and run: "
                            + "brew install rqlite"
            );
        }

        LOGGER.info(
                "Installing rqlite using Homebrew..."
        );

        Process install = new ProcessBuilder(
                brew.toString(),
                "install",
                "rqlite"
        ).inheritIO().start();

        if (install.waitFor() != 0) {

            throw new IOException(
                    "Homebrew could not install rqlite."
            );
        }

        executable = findMacExecutable();

        if (executable == null) {

            throw new IOException(
                    "rqlited was not found after installation."
            );
        }

        return executable;
    }

    /**
     * Finds the mac executable.
     *
     * @return the resulting <code>Path</code> value
     */
    private static Path findMacExecutable() {

        Path executable = findExecutable("rqlited");

        if (executable != null) {
            return executable;
        }

        return firstExecutable(
                Path.of("/opt/homebrew/bin/rqlited"),
                Path.of("/usr/local/bin/rqlited")
        );
    }

    // LINUX

    /**
     * Resolves the linux executable.
     *
     * @return the resulting <code>Path</code> value
     * @throws IOException if an input or output operation fails
     */
    private static Path resolveLinuxExecutable()
            throws IOException {

        Path executable = findExecutable("rqlited");

        if (executable != null) {
            return executable;
        }

        executable = firstExecutable(
                DIRECTORY.resolve("rqlited"),
                Path.of("/usr/local/bin/rqlited"),
                Path.of("/usr/bin/rqlited")
        );

        if (executable != null) {
            return executable;
        }

        throw new IOException(
                "rqlited was not found. "
                        + "Install rqlite or configure "
                        + "-Drqlite.executable=/path/to/rqlited"
        );
    }

    // EXECUTABLE DISCOVERY

    /**
     * Returns the result of the first executable operation.
     *
     * @param paths paths (<code>Path[]</code>)
     * @return the resulting <code>Path</code> value
     */
    private static Path firstExecutable(Path... paths) {

        for (Path path : paths) {

            if (Files.isRegularFile(path)
                    && Files.isExecutable(path)) {

                return path.toAbsolutePath();
            }
        }

        return null;
    }

    /**
     * Finds the executable.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>Path</code> value
     */
    private static Path findExecutable(String name) {

        String pathEnvironment = System.getenv("PATH");

        if (pathEnvironment == null) {
            return null;
        }

        for (String path : pathEnvironment.split(
                java.io.File.pathSeparator
        )) {

            if (path.isBlank()) {
                continue;
            }

            Path candidate = Path.of(path, name);

            if (Files.isRegularFile(candidate)
                    && Files.isExecutable(candidate)) {

                return candidate.toAbsolutePath();
            }
        }

        return null;
    }

    // HEALTH CHECKS

    /**
     * Reports whether ready applies.
     * Delegates to <code>checkEndpoint</code>.
     *
     * @return whether ready applies
     * @throws InterruptedException if the executing thread is interrupted
     */
    private static boolean isReady()
            throws InterruptedException {

        return checkEndpoint("/readyz");
    }

    private static void requireFreeManagedPorts() throws IOException {
        for (int port : new int[]{HTTP_PORT, RAFT_PORT}) {
            try (var socket = new java.net.ServerSocket()) {
                // Unix permits a restart after a previous connection entered TIME_WAIT.
                // Windows SO_REUSEADDR can also bind over an active listener.
                socket.setReuseAddress(!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows"));
                socket.bind(new java.net.InetSocketAddress("127.0.0.1", port));
            } catch (IOException occupied) {
                throw new IOException("Cannot exclusively start managed rqlite on 127.0.0.1:" + port
                        + ". Close the other instance or configure separate HTTP and Raft ports. "
                        + "Use RQLITE_REMOTE for an intentionally shared server.", occupied);
            }
        }
    }

    /**
     * Checks the endpoint.
     *
     * @param endpoint endpoint (<code>String</code>)
     * @return the result of the check
     * @throws InterruptedException if the executing thread is interrupted
     */
    private static boolean checkEndpoint(String endpoint)
            throws InterruptedException {

        HttpRequest request = HttpRequest.newBuilder()

                .uri(URI.create(SERVER_URL + endpoint))

                .timeout(Duration.ofSeconds(2))

                .GET()

                .build();

        try {

            HttpResponse<Void> response = CLIENT.send(
                    request,
                    HttpResponse.BodyHandlers.discarding()
            );

            return response.statusCode() == 200;

        } catch (IOException e) {

            return false;
        }
    }

    /**
     * Performs the wait until ready operation.
     *
     * @param process process (<code>Process</code>)
     * @throws Exception if the operation reports this exception
     */
    private static void waitUntilReady(Process process)
            throws Exception {

        long deadline = System.nanoTime()
                + STARTUP_TIMEOUT.toNanos();

        while (System.nanoTime() < deadline) {

            if (!process.isAlive()) {

                throw new IOException(
                        "rqlited exited with code "
                                + process.exitValue()
                                + ". Check " + LOG_FILE
                );
            }

            if (isReady() && process.isAlive()) {
                return;
            }

            Thread.sleep(250);
        }

        throw new IOException(
                "rqlite did not become ready within "
                        + STARTUP_TIMEOUT.toSeconds()
                        + " seconds. Check " + LOG_FILE
        );
    }

    // WINDOWS INSTALLATION

    /**
     * Performs the install windows operation.
     *
     * @throws Exception if the operation reports this exception
     */
    private static void installWindows()
            throws Exception {

        LOGGER.info(
                "Downloading rqlite " + VERSION
        );

        Path archive = Files.createTempFile(
                DIRECTORY,
                "rqlite-",
                ".zip"
        );

        Path temporaryExecutable =
                Files.createTempFile(
                        DIRECTORY,
                        "rqlited-",
                        ".part"
                );

        try {

            HttpRequest request =
                    HttpRequest.newBuilder()

                            .uri(URI.create(DOWNLOAD_URL))

                            .timeout(Duration.ofMinutes(3))

                            .GET()

                            .build();

            HttpResponse<Path> response = CLIENT.send(

                    request,

                    HttpResponse.BodyHandlers.ofFile(
                            archive,
                            StandardOpenOption.WRITE,
                            StandardOpenOption.TRUNCATE_EXISTING
                    )
            );

            if (response.statusCode() != 200) {

                throw new IOException(
                        "Download failed: HTTP "
                                + response.statusCode()
                );
            }

            verifyChecksum(archive);

            extractExecutable(
                    archive,
                    temporaryExecutable
            );

            if (Files.size(temporaryExecutable) == 0) {

                throw new IOException(
                        "Extracted executable is empty."
                );
            }

            try {

                Files.move(
                        temporaryExecutable,
                        WINDOWS_EXECUTABLE,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING
                );

            } catch (
                    AtomicMoveNotSupportedException e
            ) {

                Files.move(
                        temporaryExecutable,
                        WINDOWS_EXECUTABLE,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

            LOGGER.info(
                    "rqlite installed successfully."
            );

        } finally {

            Files.deleteIfExists(archive);
            Files.deleteIfExists(temporaryExecutable);
        }
    }

    /**
     * Performs the extract executable operation.
     *
     * @param archive archive (<code>Path</code>)
     * @param destination destination (<code>Path</code>)
     * @throws IOException if an input or output operation fails
     */
    private static void extractExecutable(
            Path archive,
            Path destination
    ) throws IOException {

        try (ZipInputStream zip = new ZipInputStream(
                Files.newInputStream(archive)
        )) {

            ZipEntry entry;

            while ((entry = zip.getNextEntry()) != null) {

                String name = entry.getName()
                        .replace('\\', '/');

                if (!entry.isDirectory()
                        && (
                        name.equals("rqlited.exe")
                                || name.endsWith("/rqlited.exe")
                )) {

                    Files.copy(
                            zip,
                            destination,
                            StandardCopyOption.REPLACE_EXISTING
                    );

                    return;
                }

                zip.closeEntry();
            }
        }

        throw new IOException(
                "rqlited.exe was not found in the ZIP."
        );
    }

    // DOWNLOAD INTEGRITY

    /**
     * Performs the verify checksum operation.
     *
     * @param archive archive (<code>Path</code>)
     * @throws Exception if the operation reports this exception
     */
    private static void verifyChecksum(Path archive)
            throws Exception {

        if (EXPECTED_SHA256.isBlank()) {

            LOGGER.warning(
                    "No trusted SHA-256 checksum configured. "
                            + "Download integrity was not verified."
            );

            return;
        }

        if (!EXPECTED_SHA256.matches(
                "(?i)[0-9a-f]{64}"
        )) {

            throw new IllegalArgumentException(
                    "Invalid SHA-256 checksum."
            );
        }

        MessageDigest digest =
                MessageDigest.getInstance("SHA-256");

        try (InputStream input =
                     Files.newInputStream(archive)) {

            byte[] buffer = new byte[8192];

            int bytesRead;

            while ((bytesRead = input.read(buffer)) != -1) {

                digest.update(
                        buffer,
                        0,
                        bytesRead
                );
            }
        }

        byte[] expected =
                HexFormat.of().parseHex(EXPECTED_SHA256);

        if (!MessageDigest.isEqual(
                expected,
                digest.digest()
        )) {

            throw new SecurityException(
                    "rqlite download checksum mismatch."
            );
        }

        LOGGER.info(
                "Download checksum verified successfully."
        );
    }

    /**
     * Returns the http port.
     * Reads <code>HTTP_PORT</code>.
     *
     * @return the http port
     */
    public static int getHttpPort() {
        return HTTP_PORT;
    }
}
