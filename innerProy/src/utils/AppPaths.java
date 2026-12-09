package utils;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Resolves packaged assets without relying on the native launcher's working directory. */
public final class AppPaths {
    /** Packaged stored as <code>boolean</code>. */
    private static final boolean PACKAGED = Boolean.getBoolean("deustomurder.packaged");
    /** Root stored as <code>Path</code>. */
    private static final Path ROOT = findRoot();

    /**
     * Creates a new <code>AppPaths</code>.
     */
    private AppPaths() {}

    /**
     * Finds the root.
     *
     * @return the resulting <code>Path</code> value
     */
    private static Path findRoot() {
        if (!PACKAGED) return Path.of("").toAbsolutePath().normalize();
        try {
            Path jar = Path.of(AppPaths.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return jar.toAbsolutePath().normalize().getParent();
        } catch (URISyntaxException e) {
            throw new IllegalStateException("Cannot locate DeustoMurder application files", e);
        }
    }

    /**
     * Returns the result of the root operation.
     * Reads <code>ROOT</code>.
     *
     * @return the resulting <code>Path</code> value
     */
    public static Path root() { return ROOT; }

    /**
     * Resolves the value or state handled by this method.
     * Delegates to <code>resolve</code>.
     *
     * @param first first (<code>String</code>)
     * @param more more (<code>String[]</code>)
     * @return the resulting <code>Path</code> value
     */
    public static Path resolve(String first, String... more) {
        return resolve(Path.of(first, more));
    }

    /**
     * Resolves the value or state handled by this method.
     *
     * @param path path (<code>Path</code>)
     * @return the resulting <code>Path</code> value
     */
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
