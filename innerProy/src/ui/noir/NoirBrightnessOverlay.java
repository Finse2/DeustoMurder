
package ui.noir;

import javax.swing.*;
import java.awt.*;

public final class NoirBrightnessOverlay extends JComponent {

    private int brightness = 100;

    public NoirBrightnessOverlay() {

        setOpaque(false);

        setFocusable(false);
    }

    // BRIGHTNESS CONTROL

    public void setBrightness(int brightness) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> setBrightness(brightness)
            );

            return;
        }

        this.brightness = Math.max(
                20,
                Math.min(100, brightness)
        );

        repaint();
    }

    public int getBrightness() {

        return brightness;
    }

    // MOUSE TRANSPARENCY

    @Override
    public boolean contains(int x, int y) {

        return false;
    }

    // RENDERING

    @Override
    protected void paintComponent(Graphics graphics) {

        super.paintComponent(graphics);

        if (brightness == 100) {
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
                    0, 0,
                    getWidth(),
                    getHeight()
            );

        } finally {

            g2.dispose();
        }
    }
}
