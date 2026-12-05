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

/** Experimental BLE GATT transport. Game packets remain ordinary TCP byte streams on loopback. */
public final class BluetoothBridge implements AutoCloseable {
    public record Endpoint(String serviceUuid, String token) {
        public Endpoint {
            serviceUuid = serviceUuid.toLowerCase(Locale.ROOT);
            if (!token.matches("[0-9a-f]{32}") || !serviceUuid.equals(serviceFor(token)))
                throw new IllegalArgumentException("Invalid Bluetooth invitation.");
        }
    }

    public static String serviceFor(String token) {
        return java.util.UUID.nameUUIDFromBytes(
                ("DeustoMurder-BLE-v3:" + token).getBytes(StandardCharsets.US_ASCII)).toString();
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

    private static BluetoothBridge launchHelper(String... args) throws IOException {
        if (!isMac() && !isWindows())
            throw new IOException("Bluetooth is supported on macOS and Windows.");
        Path script = tool("ble_bridge.py");
        String override = System.getenv("DEUSTOMURDER_BT_PYTHON");
        Path venv = Path.of(System.getProperty("user.home"), ".deustomurder", "ble-venv",
                isWindows() ? "Scripts/python.exe" : "bin/python");
        java.util.ArrayList<String> cmd = new java.util.ArrayList<>();
        if (override != null && !override.isBlank()) cmd.add(override);
        else if (Files.isRegularFile(venv)) cmd.add(venv.toString());
        else throw new IOException("Bluetooth dependencies missing. Run tools/bluetooth/"
                + (isWindows() ? "setup-windows.ps1" : "setup-macos.sh") + " once.");
        cmd.add("-u");
        cmd.add(script.toString());
        cmd.addAll(List.of(args));
        return launch(cmd);
    }

    public static BluetoothBridge host(int port) throws IOException {
        byte[] secret = new byte[16];
        new SecureRandom().nextBytes(secret);
        String token = HexFormat.of().formatHex(secret);
        String service = serviceFor(token);
        BluetoothBridge bridge = launchHelper("host", Integer.toString(port), token, service);
        try {
            String[] parts = bridge.awaitReady(60).split(" ");
            if (parts.length != 2 || !service.equalsIgnoreCase(parts[1]))
                throw new IOException("Unexpected BLE host response.");
            bridge.endpoint = new Endpoint(service, token);
            return bridge;
        } catch (Exception e) {
            bridge.close();
            throw new IOException("Bluetooth host failed: " + e.getMessage(), e);
        }
    }

    public static BluetoothBridge join(Endpoint endpoint) throws IOException {
        BluetoothBridge bridge = launchHelper("guest", endpoint.serviceUuid(), endpoint.token());
        try {
            String[] parts = bridge.awaitReady(100).split(" ");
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
