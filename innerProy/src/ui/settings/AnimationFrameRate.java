package ui.settings;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

/** Shared visual timer policy. Never use for server or match deadlines. */
public final class AnimationFrameRate {
    private static final Integer[] OPTIONS = {30, 60, 90, 120, 144, 165, 240};
    public static final int DEFAULT_FPS = 120;
    private static final Map<Timer, Boolean> TIMERS = new WeakHashMap<>();
    private static volatile int fps = DEFAULT_FPS;

    private AnimationFrameRate() {}

    public static Integer[] options() { return OPTIONS.clone(); }

    /** Normalize invalid or legacy custom values to a supported selection. */
    public static int normalize(int requested) {
        int best = DEFAULT_FPS;
        long distance = Long.MAX_VALUE;
        for (int candidate : OPTIONS) {
            long d = Math.abs((long) requested - candidate);
            if (d < distance) { best = candidate; distance = d; }
        }
        return best;
    }

    public static int targetFps() { return fps; }
    public static int frameDelayMillis() {
        return Math.max(1, (int) Math.round(1000.0 / fps));
    }

    /** Register both running and stopped timers; weak keys do not retain closed screens. */
    public static Timer timer(ActionListener action) {
        synchronized (TIMERS) {
            Timer timer = new Timer(frameDelayMillis(), action);
            timer.setCoalesce(true);
            TIMERS.put(timer, Boolean.TRUE);
            return timer;
        }
    }

    /** Apply on EDT, without restarting animations or resetting elapsed time. */
    public static void apply(int requested) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> apply(requested));
            return;
        }
        synchronized (TIMERS) {
            fps = normalize(requested);
            int delay = frameDelayMillis();
            for (Timer timer : new ArrayList<>(TIMERS.keySet())) {
                if (timer == null) continue;
                // Preserve special initial delays (e.g. immediate menu clock pulse).
                int oldDelay = timer.getDelay();
                if (timer.getInitialDelay() == oldDelay) timer.setInitialDelay(delay);
                timer.setDelay(delay);
            }
        }
    }
}
