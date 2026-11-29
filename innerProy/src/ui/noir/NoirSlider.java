
package ui.noir;

import javax.swing.*;
import javax.swing.plaf.basic.BasicSliderUI;
import java.awt.*;

public final class NoirSlider extends JSlider {

    public NoirSlider(int min, int max, int value) {

        super(min, max, value);

        setOpaque(false);
        setForeground(NoirTheme.GOLD);
        setBackground(NoirTheme.PANEL);

        setPreferredSize(new Dimension(240, 32));

        setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        setUI(new NoirSliderUI(this));
    }

    private static final class NoirSliderUI
            extends BasicSliderUI {

        private NoirSliderUI(JSlider slider) {
            super(slider);
        }

        @Override
        protected Dimension getThumbSize() {
            return new Dimension(20, 20);
        }

        @Override
        public void paintTrack(Graphics graphics) {

            Graphics2D g2 =
                    (Graphics2D) graphics.create();

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            int height = 7;

            int x = trackRect.x;

            int y = trackRect.y
                    + (trackRect.height - height) / 2;

            int width = trackRect.width;

            // BACKGROUND TRACK

            g2.setColor(NoirTheme.INNER_BORDER);

            g2.fillRoundRect(
                    x, y,
                    width, height,
                    height, height
            );

            // ACTIVE TRACK

            int thumbCenter = thumbRect.x
                    + thumbRect.width / 2;

            int filledWidth = Math.max(
                    0,
                    Math.min(width, thumbCenter - x)
            );

            g2.setPaint(new GradientPaint(
                    x, y,
                    NoirTheme.BORDER,
                    x + Math.max(1, filledWidth), y,
                    NoirTheme.GOLD
            ));

            g2.fillRoundRect(
                    x, y,
                    filledWidth, height,
                    height, height
            );

            g2.dispose();
        }

        @Override
        public void paintThumb(Graphics graphics) {

            Graphics2D g2 =
                    (Graphics2D) graphics.create();

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            int x = thumbRect.x;
            int y = thumbRect.y;

            int width = thumbRect.width;
            int height = thumbRect.height;

            // SHADOW

            g2.setColor(new Color(0, 0, 0, 100));

            g2.fillOval(
                    x + 1, y + 3,
                    width - 2, height - 2
            );

            // METALLIC EFFECT

            g2.setPaint(new GradientPaint(
                    x, y,
                    new Color(236, 210, 165),
                    x + width, y + height,
                    NoirTheme.GOLD
            ));

            g2.fillOval(
                    x + 2, y + 2,
                    width - 4, height - 4
            );

            // BORDER

            g2.setColor(NoirTheme.BORDER);

            g2.setStroke(new BasicStroke(1.5f));

            g2.drawOval(
                    x + 2, y + 2,
                    width - 4, height - 4
            );

            // CENTRAL DETAIL

            g2.fillOval(
                    x + width / 2 - 2,
                    y + height / 2 - 2,
                    4, 4
            );

            g2.dispose();
        }

        @Override
        public void paintFocus(Graphics graphics) {

            graphics.setColor(NoirTheme.GOLD);

            graphics.drawRoundRect(
                    focusRect.x,
                    focusRect.y,
                    Math.max(0, focusRect.width - 1),
                    Math.max(0, focusRect.height - 1),
                    8, 8
            );
        }
    }
}
