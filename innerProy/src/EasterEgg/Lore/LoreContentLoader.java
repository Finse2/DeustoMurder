
package EasterEgg.Lore;

import java.io.IOException;
import java.io.InputStream;

import java.nio.charset.StandardCharsets;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.Objects;

public final class LoreContentLoader {

    private final Path directory;

    // =====================================================
    // CONSTRUCTORS
    // =====================================================

    public LoreContentLoader() {

        this(
                utils.AppPaths.resolve(
                        "innerProy",
                        "ressources",
                        "lore"
                )
        );
    }

    public LoreContentLoader(Path directory) {

        this.directory = Objects.requireNonNull(directory)

                .toAbsolutePath()

                .normalize();
    }

    // =====================================================
    // DOCUMENT LOADING
    // =====================================================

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
