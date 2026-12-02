package ui.noir;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.util.ArrayList;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/** A single coalescing EDT clock for the main-menu animation layers. */
public final class MenuAnimationClock {
    private static final Logger LOG = Logger.getLogger(MenuAnimationClock.class.getName());
    private static final boolean DEBUG = Boolean.getBoolean("deusto.menu.debugPerformance");
    private static final int FPS = Math.max(30, Math.min(240, Integer.getInteger("deusto.menu.renderFps",
            Math.max(60, Math.max(Integer.getInteger("deusto.menu.selectorFps", 0),
                    Integer.getInteger("deusto.menu.identityFps", 0))))));
    private static final int DELAY = Math.max(1, (int)Math.round(1000.0 / FPS));
    private static final ArrayList<Subscription> ACTIVE = new ArrayList<>();
    private static Subscription[] snapshot = new Subscription[0];
    private static final Timer CLOCK = new Timer(DELAY, e -> pulse());
    private static long statsStart, updateNanos, maxUpdateNanos;
    private static int pulses;
    static { CLOCK.setCoalesce(true); CLOCK.setInitialDelay(0); }
    private MenuAnimationClock() {}

    public static int targetFps() { return FPS; }
    public static Subscription subscribe(Runnable update) {
        return new Subscription(java.util.Objects.requireNonNull(update));
    }

    public static final class Subscription {
        private final Runnable update;
        private boolean running;
        private Subscription(Runnable update) { this.update = update; }
        public boolean isRunning() { return running; }
        public void start() {
            requireEdt();
            if (running) return;
            running = true;
            ACTIVE.add(this);
            refresh();
        }
        public void stop() {
            requireEdt();
            if (!running) return;
            running = false;
            ACTIVE.remove(this);
            refresh();
        }
    }

    private static void requireEdt() {
        if (!SwingUtilities.isEventDispatchThread())
            throw new IllegalStateException("Menu animations must run on the Swing EDT");
    }
    private static void refresh() {
        snapshot = ACTIVE.toArray(Subscription[]::new);
        if (snapshot.length == 0) {
            CLOCK.stop();
            statsStart = updateNanos = maxUpdateNanos = 0;
            pulses = 0;
        } else if (!CLOCK.isRunning()) CLOCK.start();
    }
    private static void pulse() {
        long start = DEBUG ? System.nanoTime() : 0;
        for (Subscription sub : snapshot) {
            if (!sub.running) continue;
            try { sub.update.run(); }
            catch (RuntimeException ex) { sub.stop(); LOG.log(Level.WARNING, "Menu animation stopped after error", ex); }
        }
        if (!DEBUG || snapshot.length == 0) return;
        long now = System.nanoTime(), cost = now - start;
        if (statsStart == 0) statsStart = start;
        updateNanos += cost;
        maxUpdateNanos = Math.max(maxUpdateNanos, cost);
        pulses++;
        if (now - statsStart >= 2_000_000_000L) {
            System.out.printf(Locale.ROOT, "[Menu clock] target=%d | pulses/s=%.1f | clients=%d | update avg=%.2f ms | max=%.2f ms%n",
                    FPS, pulses * 1e9 / (now - statsStart), snapshot.length,
                    updateNanos / (pulses * 1e6), maxUpdateNanos / 1e6);
            statsStart = now; updateNanos = maxUpdateNanos = 0; pulses = 0;
        }
    }
}
