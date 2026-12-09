
package game.core;

/**
 * Represents the game start result.
 */
public class GameStartResult {

    /** Successful stored as <code>boolean</code>. */
    private final boolean successful;
    /** Message stored as <code>String</code>. */
    private final String message;

    /**
     * Creates a new <code>GameStartResult</code>.
     *
     * @param successful successful (<code>boolean</code>)
     * @param message message (<code>String</code>)
     */
    private GameStartResult(boolean successful, String message) {
        this.successful = successful;
        this.message = message;
    }

    /**
     * Returns the result of the success operation.
     *
     * @return the resulting <code>GameStartResult</code> value
     */
    public static GameStartResult success() {
        return new GameStartResult(
                true,
                "The game was created successfully"
        );
    }

    /**
     * Returns the result of the failure operation.
     *
     * @param message message (<code>String</code>)
     * @return the resulting <code>GameStartResult</code> value
     */
    public static GameStartResult failure(String message) {
        if (message == null || message.isBlank()) {
            message = "The game couldn't be started";
        }

        return new GameStartResult(false, message);
    }

    /**
     * Reports whether successful applies.
     * Reads <code>successful</code>.
     *
     * @return whether successful applies
     */
    public boolean isSuccessful() {
        return successful;
    }

    /**
     * Returns the message.
     * Reads <code>message</code>.
     *
     * @return the message
     */
    public String getMessage() {
        return message;
    }

    /**
     * Returns a string representation of this object.
     *
     * @return string representation of this object
     */
    @Override
    public String toString() {
        return "GameStartResult{" +
                "successful=" + successful +
                ", message='" + message + '\'' +
                '}';
    }
}

