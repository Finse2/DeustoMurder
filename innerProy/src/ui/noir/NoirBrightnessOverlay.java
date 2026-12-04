
package ui.noir;

import javax.swing.*;
import java.awt.*;

public final class NoirBrightnessOverlay extends JComponent {

    private static final int MIN_BRIGHTNESS = 20;
    private static final int MAX_BRIGHTNESS = 100;

    private volatile int brightness = MAX_BRIGHTNESS;

    public NoirBrightnessOverlay() {

        setOpaque(false);
        setFocusable(false);
        setRequestFocusEnabled(false);
        setDoubleBuffered(true);
    }

    // ==============================
    // BRIGHTNESS CONTROL
    // ==============================

    public void setBrightness(int brightness) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> setBrightness(brightness)
            );

            return;
        }

        int newBrightness = Math.max(
                MIN_BRIGHTNESS,
                Math.min(MAX_BRIGHTNESS, brightness)
        );

        if (this.brightness == newBrightness) {
            return;
        }

        this.brightness = newBrightness;

        repaint();
    }

    public int getBrightness() {
        return brightness;
    }

    public void resetBrightness() {
        setBrightness(MAX_BRIGHTNESS);
    }

    public boolean isDimming() {
        return brightness < MAX_BRIGHTNESS;
    }

    // ==============================
    // MOUSE TRANSPARENCY
    // ==============================

    @Override
    public boolean contains(int x, int y) {
        return false;
    }

    // ==============================
    // RENDERING
    // ==============================

    @Override
    protected void paintComponent(Graphics graphics) {

        super.paintComponent(graphics);

        if (!isDimming()) {
            return;
        }

        Graphics2D g2 =
                (Graphics2D) graphics.create();

        try {

            float darkness =
                    1.0f - brightness / 100.0f;

            g2.setComposite(
                    AlphaComposite.getInstance(
                            AlphaComposite.SRC_OVER,
                            darkness
                    )
            );

            g2.setColor(Color.BLACK);

            g2.fillRect(
                    0,
                    0,
                    getWidth(),
                    getHeight()
            );

        } finally {

            g2.dispose();
        }
    }
}
