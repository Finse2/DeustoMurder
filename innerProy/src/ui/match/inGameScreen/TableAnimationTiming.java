package ui.match.inGameScreen;

import javax.swing.Timer;
import java.awt.event.ActionListener;
import ui.settings.AnimationFrameRate;

/** Shared visual refresh target, independent of gameplay timing. */
final class TableAnimationTiming {
    private TableAnimationTiming() {}
    static int targetFps() { return AnimationFrameRate.targetFps(); }
    static int frameDelayMillis() { return AnimationFrameRate.frameDelayMillis(); }
    static Timer timer(ActionListener action) { return AnimationFrameRate.timer(action); }
}
