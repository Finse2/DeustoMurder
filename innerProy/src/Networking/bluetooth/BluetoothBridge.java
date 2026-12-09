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

    /** Run a bounded subprocess and forward diagnostics to the IntelliJ console. */
    private static int runSetupCommand(List<String> command, long timeoutSeconds) throws IOException {
        Process child = new ProcessBuilder(command).redirectErrorStream(true).start();
        Thread reader = new Thread(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(
                    child.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null)
                    System.err.println("[Bluetooth setup] " + line);
            } catch (IOException ignored) { }
        }, "bluetooth-setup-output");
        reader.setDaemon(true);
        reader.start();
        try {
            if (!child.waitFor(timeoutSeconds, TimeUnit.SECONDS))
                throw new IOException("Bluetooth setup timed out. Check the console and internet connection.");
            reader.join(2000);
            return child.exitValue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Bluetooth setup interrupted.", e);
        } finally {
            if (child.isAlive()) {
                child.descendants().forEach(ProcessHandle::destroyForcibly);
                child.destroyForcibly();
            }
        }
    }

    private static boolean requirementsReady(String python, Path checker) throws IOException {
        try {
            return runSetupCommand(List.of(python, checker.toString()), 30) == 0;
        } catch (IOException e) {
            if (Thread.currentThread().isInterrupted()) throw e;
            System.err.println("[Bluetooth setup] Dependency probe failed: " + e.getMessage());
            return false;
        }
    }

    /** Called only by Bluetooth host/join workers, never by the normal Wi-Fi path. */
    private static synchronized String ensurePython() throws IOException {
        Path checker = tool("check_requirements.py");
        String override = System.getenv("DEUSTOMURDER_BT_PYTHON");
        if (override != null && !override.isBlank()) {
            if (!requirementsReady(override, checker))
                throw new IOException("DEUSTOMURDER_BT_PYTHON points to an incompatible environment. "
                        + "Install BT3 dependencies there or remove the override to enable automatic setup.");
            return override;
        }

        Path home = Path.of(System.getProperty("user.home"), ".deustomurder");
        Path venv = home.resolve("ble-venv").resolve(isWindows() ? "Scripts/python.exe" : "bin/python");
        String python = venv.toString();
        Files.createDirectories(home);

        // Also serialize setup across separate game processes on the same machine.
        try (java.nio.channels.FileChannel channel = java.nio.channels.FileChannel.open(
                home.resolve("ble-setup.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             java.nio.channels.FileLock ignored = channel.lock()) {
            if (Files.isRegularFile(venv) && requirementsReady(python, checker)) return python;

            System.err.println("[Bluetooth setup] Installing missing Bluetooth requirements. "
                    + "First-time setup requires internet access.");
            Path script = tool(isWindows() ? "setup-windows.ps1" : "setup-macos.sh");
            List<String> command = isWindows()
                    ? List.of("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-ExecutionPolicy", "Bypass", "-File", script.toString())
                    : List.of("/bin/bash", script.toString());
            int status = runSetupCommand(command, 600);
            if (status != 0)
                throw new IOException("Automatic Bluetooth setup failed (exit " + status
                        + "). Check the console. Python 3.12 and Git must be installed.");
            if (!Files.isRegularFile(venv) || !requirementsReady(python, checker))
                throw new IOException("Bluetooth setup finished but requirements are still unavailable.");
            return python;
        }
    }

    private static BluetoothBridge launchHelper(String... args) throws IOException {
        if (!isMac() && !isWindows())
            throw new IOException("Bluetooth is supported on macOS and Windows.");
        Path script = tool("ble_bridge.py");
        java.util.ArrayList<String> cmd = new java.util.ArrayList<>();
        cmd.add(ensurePython());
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
 