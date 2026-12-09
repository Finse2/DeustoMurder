package ui.match.inGameScreen;

import javax.swing.Timer;
import java.awt.event.ActionListener;

/** A bounded visual refresh target, independent of gameplay timing. */
final class TableAnimationTiming {
    private static final int FPS = Math.max(30, Math.min(144,
            Integer.getInteger("deusto.game.renderFps", 120)));
    private static final int DELAY = Math.max(1, (int) Math.round(1000.0 / FPS));
    private TableAnimationTiming() {}
    static int targetFps() { return FPS; }
    static int frameDelayMillis() { return DELAY; }
    static Timer timer(ActionListener action) {
        Timer timer = new Timer(DELAY, action);
        timer.setCoalesce(true);
        return timer;
    }
}
