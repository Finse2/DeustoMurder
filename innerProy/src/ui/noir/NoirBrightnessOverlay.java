
package ui.noir;

import javax.swing.*;
import java.awt.*;

/**
 * Represents the noir brightness overlay.
 * Extends <code>JComponent</code>.
 */
public final class NoirBrightnessOverlay extends JComponent {

    /** Min brightness stored as <code>int</code>. */
    private static final int MIN_BRIGHTNESS = 20;
    /** Max brightness stored as <code>int</code>. */
    private static final int MAX_BRIGHTNESS = 100;

    /** Brightness stored as <code>int</code>. */
    private volatile int brightness = MAX_BRIGHTNESS;

    /**
     * Creates a new <code>NoirBrightnessOverlay</code>.
     */
    public NoirBrightnessOverlay() {

        setOpaque(false);
        setFocusable(false);
        setRequestFocusEnabled(false);
        setDoubleBuffered(true);
    }

    // ==============================
    // BRIGHTNESS CONTROL
    // ==============================

    /**
     * Sets the brightness.
     *
     * @param brightness brightness (<code>int</code>)
     */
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

    /**
     * Returns the brightness.
     * Reads <code>brightness</code>.
     *
     * @return the brightness
     */
    public int getBrightness() {
        return brightness;
    }

    /**
     * Resets the brightness.
     * Delegates to <code>setBrightness</code>.
     */
    public void resetBrightness() {
        setBrightness(MAX_BRIGHTNESS);
    }

    /**
     * Reports whether dimming applies.
     *
     * @return whether dimming applies
     */
    public boolean isDimming() {
        return brightness < MAX_BRIGHTNESS;
    }

    // ==============================
    // MOUSE TRANSPARENCY
    // ==============================

    /**
     * Returns the result of the contains operation.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @return the result of the check
     */
    @Override
    public boolean contains(int x, int y) {
        return false;
    }

    // ==============================
    // RENDERING
    // ==============================

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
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
