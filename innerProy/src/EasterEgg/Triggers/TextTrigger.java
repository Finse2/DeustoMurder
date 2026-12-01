
package EasterEgg.Triggers;

import java.util.Objects;

public final class TextTrigger {

    private final String expected;
    private final Runnable action;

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
