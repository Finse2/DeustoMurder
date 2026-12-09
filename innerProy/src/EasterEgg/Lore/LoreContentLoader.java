
package EasterEgg.Lore;

import java.io.IOException;
import java.io.InputStream;

import java.nio.charset.StandardCharsets;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.Objects;

/**
 * Represents the lore content loader.
 */
public final class LoreContentLoader {

    /** Directory stored as <code>Path</code>. */
    private final Path directory;

    // =====================================================
    // CONSTRUCTORS
    // =====================================================

    /**
     * Creates a new <code>LoreContentLoader</code>.
     */
    public LoreContentLoader() {

        this(
                utils.AppPaths.resolve(
                        "innerProy",
                        "ressources",
                        "lore"
                )
        );
    }

    /**
     * Creates a new <code>LoreContentLoader</code>.
     * Updates <code>this.directory</code>.
     *
     * @param directory directory (<code>Path</code>)
     */
    public LoreContentLoader(Path directory) {

        this.directory = Objects.requireNonNull(directory)

                .toAbsolutePath()

                .normalize();
    }

    // =====================================================
    // DOCUMENT LOADING
    // =====================================================

    /**
     * Loads the value or state handled by this method.
     *
     * @param resourcePath resource path (<code>String</code>)
     * @return the resulting <code>String</code> value
     * @throws IOException if an input or output operation fails
     */
    public String load(String resourcePath)
            throws IOException {

        validatePath(resourcePath);

        // LOAD FROM CLASSPATH

        try (InputStream input =
                     LoreContentLoader.class
                             .getResourceAsStream(
                                     "/lore/" + resourcePath
                             )) {

            if (input != null) {

                return requireContent(

                        new String(
                                input.readAllBytes(),
                                StandardCharsets.UTF_8
                        )
                );
            }
        }

        // LOAD FROM DEVELOPMENT DIRECTORY

        Path file = directory

                .resolve(resourcePath)

                .normalize();

        if (!file.startsWith(directory)
                || !Files.isRegularFile(file)) {

            throw new IOException(
                    "Lore resource not found: "
                            + resourcePath
            );
        }

        if (!file.toRealPath().startsWith(
                directory.toRealPath()
        )) {

            throw new IOException(
                    "Lore resource is outside the configured directory."
            );
        }

        return requireContent(

                Files.readString(
                        file,
                        StandardCharsets.UTF_8
                )
        );
    }

    // =====================================================
    // RESOURCE VALIDATION
    // =====================================================

    /**
     * Validates the path.
     *
     * @param resourcePath resource path (<code>String</code>)
     * @throws IOException if an input or output operation fails
     */
    private static void validatePath(
            String resourcePath
    ) throws IOException {

        if (resourcePath == null

                || !resourcePath.matches(
                "(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\\.txt"
        )) {

            throw new IOException(
                    "Invalid lore resource path."
            );
        }
    }

    /**
     * Returns the result of the require content operation.
     *
     * @param content content (<code>String</code>)
     * @return the resulting <code>String</code> value
     * @throws IOException if an input or output operation fails
     */
    private static String requireContent(
            String content
    ) throws IOException {

        if (content.isBlank()) {

            throw new IOException(
                    "Lore resource is empty."
            );
        }

        return content;
    }
}
