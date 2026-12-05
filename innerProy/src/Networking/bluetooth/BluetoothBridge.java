package Networking.bluetooth;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.*;
import utils.AppPaths;

/** Experimental RFCOMM transport. Game packets remain ordinary TCP byte streams on loopback. */
public final class BluetoothBridge implements AutoCloseable {
    public record Endpoint(String address, int channel, String token) {
        public Endpoint {
            address = address.replace('-', ':').toUpperCase(Locale.ROOT);
            if (!address.matches("([0-9A-F]{2}:){5}[0-9A-F]{2}")
                    || address.equals("00:00:00:00:00:00")
                    || channel < 1 || channel > 30
                    || !token.matches("[0-9a-f]{32}"))
                throw new IllegalArgumentException("Invalid Bluetooth endpoint.");
        }
    }

    private final Process process;
    private final BlockingQueue<String> lines = new LinkedBlockingQueue<>();
    private final StringBuilder diagnostics = new StringBuilder();
    private final Thread shutdownHook;
    private Endpoint endpoint;
    private int localPort;
    private boolean closed;

    private BluetoothBridge(Process process) {
        this.process = process;
        shutdownHook = new Thread(process::destroyForcibly, "bluetooth-process-shutdown");
        Runtime.getRuntime().addShutdownHook(shutdownHook);
        Thread reader = new Thread(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(
                    process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.startsWith("READY ")) lines.offer(line);
                    else {
                        synchronized (diagnostics) {
                            if (diagnostics.length() > 4000) diagnostics.delete(0, 2000);
                            diagnostics.append(line).append('\n');
                        }
                        System.err.println("[Bluetooth] " + line);
                    }
                }
            } catch (IOException ignored) {
            } finally { lines.offer("EXIT"); }
        }, "bluetooth-bridge-output");
        reader.setDaemon(true);
        reader.start();
    }

    public static boolean isMac() { return os().contains("mac"); }
    public static boolean isWindows() { return os().startsWith("windows"); }
    private static String os() { return System.getProperty("os.name").toLowerCase(Locale.ROOT); }

    private static Path tool(String name) throws IOException {
        Path path = AppPaths.root().resolve("tools/bluetooth").resolve(name);
        if (Files.isRegularFile(path)) return path;
        Path parent = AppPaths.root().getParent();
        if (parent != null) {
            Path alternative = parent.resolve("tools/bluetooth").resolve(name);
            if (Files.isRegularFile(alternative)) return alternative;
        }
        throw new IOException("Missing Bluetooth helper: " + path
                + ". Run IntelliJ from the project root.");
    }

    public static BluetoothBridge host(int port) throws IOException {
        if (!isMac()) throw new IOException("Experimental Bluetooth hosting currently requires macOS.");
        byte[] secret = new byte[16];
        new SecureRandom().nextBytes(secret);
        String token = HexFormat.of().formatHex(secret);
        Path binary = macBinary();
        String override = System.getProperty("deustomurder.bluetooth.mac",
                System.getenv().getOrDefault("DEUSTOMURDER_BT_MAC", ""));
        BluetoothBridge bridge = launch(List.of(binary.toString(), Integer.toString(port), token, override));
        try {
            String[] parts = bridge.awaitReady(30).split(" ");
            if (parts.length != 3) throw new IOException("Unexpected host response.");
            bridge.endpoint = new Endpoint(parts[1], Integer.parseInt(parts[2]), token);
            return bridge;
        } catch (Exception e) {
            bridge.close();
            throw new IOException("Bluetooth host failed: " + e.getMessage(), e);
        }
    }

    public static BluetoothBridge join(Endpoint endpoint) throws IOException {
        if (!isWindows()) throw new IOException("Experimental Bluetooth joining currently requires Windows.");
        Path script = tool("windows_guest.py");
        BluetoothBridge bridge;
        try {
            bridge = launch(List.of("py", "-3", "-u", script.toString(),
                    endpoint.address(), Integer.toString(endpoint.channel()), endpoint.token()));
        } catch (IOException unavailable) {
            try {
                bridge = launch(List.of("python", "-u", script.toString(),
                        endpoint.address(), Integer.toString(endpoint.channel()), endpoint.token()));
            } catch (IOException missing) {
                throw new IOException("Install Python 3.12+ on Windows and enable the py launcher or PATH.", missing);
            }
        }
        try {
            String[] parts = bridge.awaitReady(60).split(" ");
            if (parts.length != 2) throw new IOException("Unexpected guest response.");
            bridge.localPort = Integer.parseInt(parts[1]);
            if (bridge.localPort < 1 || bridge.localPort > 65535) throw new IOException("Invalid local port.");
            return bridge;
        } catch (Exception e) {
            bridge.close();
            throw new IOException("Bluetooth join failed: " + e.getMessage(), e);
        }
    }

    private static BluetoothBridge launch(List<String> command) throws IOException {
        return new BluetoothBridge(new ProcessBuilder(command).redirectErrorStream(true).start());
    }

    private String awaitReady(int seconds) throws IOException {
        try {
            String line = lines.poll(seconds, TimeUnit.SECONDS);
            if (line != null && line.startsWith("READY ") && process.isAlive()) return line;
            synchronized (diagnostics) {
                throw new IOException((line == null ? "Timed out. " : "Helper exited. ") + diagnostics.toString().strip());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Bluetooth startup interrupted.", e);
        }
    }

    private static synchronized Path macBinary() throws IOException {
        Path source = tool("mac_host.m");
        Path plist = tool("Info.plist");
        Path cache = Path.of(System.getProperty("user.home"), ".deustomurder", "bluetooth");
        Files.createDirectories(cache);
        Path binary = cache.resolve("DeustoMurderBluetoothHost");
        // Rebuild only when the source changes, preserving the binary's identity
        // across repeated launches and avoiding unnecessary permission prompts.
        String fingerprint;
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            digest.update(Files.readAllBytes(source));
            digest.update(Files.readAllBytes(plist));
            digest.update(System.getProperty("os.arch").getBytes(StandardCharsets.UTF_8));
            fingerprint = HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IOException(impossible);
        }
        Path stamp = cache.resolve("host.sha256");
        if (Files.isExecutable(binary) && Files.isRegularFile(stamp)
                && Files.readString(stamp).strip().equals(fingerprint)) return binary;
        // Compile from source on the target Mac, so it matches its SDK and CPU.
        Path log = cache.resolve("build.log");
        Path temporary = Files.createTempFile(cache, "host-", ".tmp");
        try {
            Process compiler = new ProcessBuilder("xcrun", "clang", "-fobjc-arc", "-O2",
                    "-framework", "Foundation", "-framework", "IOBluetooth",
                    "-Wl,-sectcreate,__TEXT,__info_plist," + plist,
                    source.toString(), "-o", temporary.toString())
                    .redirectErrorStream(true).redirectOutput(log.toFile()).start();
            try {
                if (!compiler.waitFor(90, TimeUnit.SECONDS)) {
                    compiler.destroyForcibly();
                    throw new IOException("Bluetooth helper compilation timed out.");
                }
            } catch (InterruptedException e) {
                compiler.destroyForcibly();
                Thread.currentThread().interrupt();
                throw new IOException("Bluetooth helper compilation interrupted.", e);
            }
            if (compiler.exitValue() != 0)
                throw new IOException("Install Xcode Command Line Tools (xcode-select --install). "
                        + "Bluetooth build log: " + log + "\n" + Files.readString(log));
            Files.move(temporary, binary, StandardCopyOption.REPLACE_EXISTING);
            if (!binary.toFile().setExecutable(true, true) && !Files.isExecutable(binary))
                throw new IOException("Cannot execute Bluetooth helper.");
            Files.writeString(stamp, fingerprint);
            return binary;
        } finally { Files.deleteIfExists(temporary); }
    }

    public Endpoint endpoint() { return endpoint; }
    public int localPort() { return localPort; }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        process.destroy();
        if (process.isAlive()) {
            Thread cleanup = new Thread(() -> {
                try {
                    if (!process.waitFor(2, TimeUnit.SECONDS)) process.destroyForcibly();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    process.destroyForcibly();
                }
            }, "bluetooth-helper-cleanup");
            cleanup.setDaemon(true);
            cleanup.start();
        }
        try { Runtime.getRuntime().removeShutdownHook(shutdownHook); }
        catch (IllegalStateException ignored) { }
    }
}
