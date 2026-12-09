package mockClasses.testing;

import ui.settings.AnimationFrameRate;
import ui.settings.GameSettings;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.util.concurrent.atomic.AtomicInteger;

/** Headless regression test. Does not write preferences or require a database. */
public final class AnimationFrameRateMock {
    private static int assertions;
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        assertions++;
    }
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GameSettings settings = new GameSettings();
            settings.resetDefaults();
            check(settings.getRenderFps() == 120, "default");
            Timer existing = AnimationFrameRate.timer(e -> {});
            Timer immediate = AnimationFrameRate.timer(e -> {});
            immediate.setInitialDelay(0);
            for (int fps : AnimationFrameRate.options()) {
                settings.setRenderFps(fps);
                check(new GameSettings(settings).getRenderFps() == fps, "snapshot");
                AnimationFrameRate.apply(fps);
                check(AnimationFrameRate.targetFps() == fps, "selected FPS");
                int delay = (int)Math.round(1000.0/fps);
                check(existing.getDelay() == delay, "existing timer");
                check(existing.getInitialDelay() == delay, "initial delay");
                check(immediate.getInitialDelay() == 0, "immediate timer");
                Timer fresh = AnimationFrameRate.timer(e -> {});
                check(fresh.getDelay() == delay && fresh.isCoalesce(), "new timer");
            }
            check(AnimationFrameRate.normalize(Integer.MIN_VALUE) == 30, "lower bound");
            check(AnimationFrameRate.normalize(Integer.MAX_VALUE) == 240, "upper bound");
            AtomicInteger calls = new AtomicInteger();
            Timer active = AnimationFrameRate.timer(e -> calls.incrementAndGet());
            active.start();
            AnimationFrameRate.apply(60);
            check(active.isRunning() && active.getDelay() == 17, "running timer retimed");
            active.stop();
            AnimationFrameRate.apply(120);
        });
        System.out.println("PASS: " + assertions + " animation FPS assertions");
    }
}
