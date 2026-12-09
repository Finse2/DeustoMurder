
package EasterEgg.Triggers;

import java.util.Objects;

/**
 * Represents the text trigger.
 */
public final class TextTrigger {

    /** Expected stored as <code>String</code>. */
    private final String expected;
    /** Action stored as <code>Runnable</code>. */
    private final Runnable action;

    /**
     * Creates a new <code>TextTrigger</code>.
     *
     * @param expected expected (<code>String</code>)
     * @param action action (<code>Runnable</code>)
     */
    public TextTrigger(
            String expected,
            Runnable action
    ) {

        if (expected == null || expected.isBlank()) {
            throw new IllegalArgumentException(
                    "Trigger cannot be empty."
            );
        }

        this.expected = expected.trim();

        this.action = Objects.requireNonNull(action);
    }

    /**
     * Returns the result of the accept operation.
     *
     * @param input input (<code>String</code>)
     * @return the result of the check
     */
    public boolean accept(String input) {

        if (input == null) {
            return false;
        }

        if (!expected.equalsIgnoreCase(input.trim())) {
            return false;
        }

        action.run();

        return true;
    }
}
