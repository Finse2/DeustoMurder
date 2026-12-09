
package game.profile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents the player identity manager.
 */
public final class PlayerIdentityManager {

    /** Default path stored as <code>Path</code>. */
    private static final Path DEFAULT_PATH = Path.of(
            System.getProperty("user.home"),
            ".deustoCluedo",
            "player.id"
    );

    /** Identity file stored as <code>Path</code>. */
    private final Path identityFile;

    /** Cached identity stored as <code>UUID</code>. */
    private UUID cachedIdentity;

    /**
     * Creates a new <code>PlayerIdentityManager</code>.
     */
    public PlayerIdentityManager() {
        this(DEFAULT_PATH);
    }

    /**
     * Creates a new <code>PlayerIdentityManager</code>.
     * Updates <code>this.identityFile</code>.
     *
     * @param identityFile identity file (<code>Path</code>)
     */
    public PlayerIdentityManager(Path identityFile) {

        this.identityFile = Objects.requireNonNull(
                identityFile
        ).toAbsolutePath().normalize();
    }

    // GET OR CREATE PERMANENT IDENTITY

    /**
     * Returns the or create identity.
     * Execution is synchronized on the method's monitor.
     *
     * @return the or create identity
     * @throws IOException if an input or output operation fails
     */
    public synchronized UUID getOrCreateIdentity()
            throws IOException {

        if (cachedIdentity != null) {
            return cachedIdentity;
        }

        Files.createDirectories(
                identityFile.getParent()
        );

        if (Files.notExists(identityFile)) {

            UUID generated = UUID.randomUUID();

            try {

                Files.writeString(
                        identityFile,
                        generated.toString(),
                        StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE_NEW,
                        StandardOpenOption.WRITE
                );

            } catch (
                    java.nio.file.FileAlreadyExistsException e
            ) {
                // Another instance created the file.
                // Read the existing identity below.
            }
        }

        cachedIdentity = readIdentity();

        return cachedIdentity;
    }

    // READ EXISTING IDENTITY

    /**
     * Reads the identity.
     *
     * @return the resulting <code>UUID</code> value
     * @throws IOException if an input or output operation fails
     */
    private UUID readIdentity()
            throws IOException {

        String value = Files.readString(
                identityFile,
                StandardCharsets.UTF_8
        ).trim();

        try {

            UUID identity = UUID.fromString(value);

            if (!identity.toString()
                    .equalsIgnoreCase(value)) {

                throw new IllegalArgumentException(
                        "Invalid UUID representation."
                );
            }

            return identity;

        } catch (IllegalArgumentException e) {

            throw new IOException(
                    "Invalid persistent player identity: "
                            + identityFile,
                    e
            );
        }
    }

    /**
     * Returns the result of <code>Files.isRegularFile</code>.
     *
     * @return the result of the check
     */
    public boolean identityExists() {

        return Files.isRegularFile(identityFile);
    }

    /**
     * Returns the identity file.
     * Reads <code>identityFile</code>.
     *
     * @return the identity file
     */
    public Path getIdentityFile() {

        return identityFile;
    }
}
