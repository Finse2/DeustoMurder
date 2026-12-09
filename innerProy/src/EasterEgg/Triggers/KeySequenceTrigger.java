package EasterEgg.Triggers;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * Represents the key sequence trigger.
 */
public final class KeySequenceTrigger {

    /** Sequence stored as <code>int[]</code>. */
    private final int[] sequence;
    /** Prefix stored as <code>int[]</code>. */
    private final int[] prefix;
    /** Action stored as <code>Runnable</code>. */
    private final Runnable action;

    /** Timeout nanos stored as <code>long</code>. */
    private final long timeoutNanos;

    /** Progress stored as <code>int</code>. */
    private int progress = 0;
    /** Last input stored as <code>long</code>. */
    private long lastInput = 0;

    /**
     * Creates a new <code>KeySequenceTrigger</code>.
     *
     * @param sequence sequence (<code>int[]</code>)
     * @param timeoutMillis timeout millis (<code>long</code>)
     * @param action action (<code>Runnable</code>)
     */
    public KeySequenceTrigger(
            int[] sequence,
            long timeoutMillis,
            Runnable action
    ) {

        if (sequence == null || sequence.length == 0) {
            throw new IllegalArgumentException(
                    "Sequence cannot be empty."
            );
        }

        if (timeoutMillis <= 0) {
            throw new IllegalArgumentException(
                    "Timeout must be positive."
            );
        }

        this.sequence = sequence.clone();
        this.action = Objects.requireNonNull(action);

        this.timeoutNanos =
                TimeUnit.MILLISECONDS.toNanos(timeoutMillis);

        this.prefix = buildPrefix(this.sequence);
    }

    /**
     * Returns the result of the accept operation.
     *
     * @param keyCode key code (<code>int</code>)
     * @return the result of the check
     */
    public boolean accept(int keyCode) {

        long now = System.nanoTime();

        if (progress > 0 &&
                now - lastInput > timeoutNanos) {

            reset();
        }

        lastInput = now;

        while (progress > 0
                && keyCode != sequence[progress]) {

            progress = prefix[progress - 1];
        }

        if (keyCode == sequence[progress]) {
            progress++;
        }
        System.out.println(
                "[EASTER EGG] Progress: "
                        + progress + "/" + sequence.length
        );

        if (progress == sequence.length) {

            reset();

            action.run();

            return true;
        }

        return false;
    }

    /**
     * Resets the value or state handled by this method.
     */
    public void reset() {
        progress = 0;
        lastInput = 0;
    }

    /**
     * Returns the progress.
     * Reads <code>progress</code>.
     *
     * @return the progress
     */
    public int getProgress() {
        return progress;
    }

    /**
     * Builds the prefix.
     *
     * @param sequence sequence (<code>int[]</code>)
     * @return the resulting <code>int[]</code> value
     */
    private static int[] buildPrefix(int[] sequence) {

        int[] prefix = new int[sequence.length];

        int matched = 0;

        for (int i = 1; i < sequence.length; i++) {

            while (matched > 0
                    && sequence[i] != sequence[matched]) {

                matched = prefix[matched - 1];
            }

            if (sequence[i] == sequence[matched]) {
                matched++;
            }

            prefix[i] = matched;
        }

        return prefix;
    }
}
