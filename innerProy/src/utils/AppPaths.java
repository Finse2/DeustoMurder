package utils;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Resolves packaged assets without relying on the native launcher's working directory. */
public final class AppPaths {
    private static final boolean PACKAGED = Boolean.getBoolean("deustomurder.packaged");
    private static final Path ROOT = findRoot();

    private AppPaths() {}

    private static Path findRoot() {
        if (!PACKAGED) return Path.of("").toAbsolutePath().normalize();
        try {
            Path jar = Path.of(AppPaths.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return jar.toAbsolutePath().normalize().getParent();
        } catch (URISyntaxException e) {
            throw new IllegalStateException("Cannot locate DeustoMurder application files", e);
        }
    }

    public static Path root() { return ROOT; }

    public static Path resolve(String first, String... more) {
        return resolve(Path.of(first, more));
    }

    public static Path resolve(Path path) {
        if (!PACKAGED || path.isAbsolute()) return path;
        Path direct = ROOT.resolve(path).normalize();
        if (Files.exists(direct)) return direct;
        if (path.startsWith("ressources") || path.startsWith("src")) {
            return ROOT.resolve("innerProy").resolve(path).normalize();
        }
        return direct;
    }

    /** Keep mutable history out of the signed/installed application directory. */
    public static Path writable(String relativePath) {
        return PACKAGED ? Path.of(System.getProperty("user.home"), ".deustomurder").resolve(relativePath)
                        : Path.of(relativePath);
    }

    /** Select the bundled native database server before DatabaseConfig is initialized. */
    public static void configureDatabase() {
        if (!PACKAGED || !System.getProperty("rqlite.executable", "").isBlank()) return;
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");
        Path executable = ROOT.resolve("native").resolve(windows ? "rqlited.exe" : "rqlited");
        System.setProperty("rqlite.executable", executable.toString());
    }
}
