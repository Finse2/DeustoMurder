package EasterEgg.Triggers;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

public final class KeySequenceTrigger {

    private final int[] sequence;
    private final int[] prefix;
    private final Runnable action;

    private final long timeoutNanos;

    private int progress = 0;
    private long lastInput = 0;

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

    public void reset() {
        progress = 0;
        lastInput = 0;
    }

    public int getProgress() {
        return progress;
    }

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
