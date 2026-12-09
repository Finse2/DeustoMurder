package ui.noir;

import javax.swing.*;
import javax.swing.plaf.basic.BasicSliderUI;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;

/**
 * Represents the noir slider.
 * Extends <code>JSlider</code>.
 */
public final class NoirSlider extends JSlider {
    /**
     * Creates a new <code>NoirSlider</code>.
     *
     * @param min min (<code>int</code>)
     * @param max max (<code>int</code>)
     * @param value value (<code>int</code>)
     */
    public NoirSlider(int min, int max, int value) {
        super(min, max, value);
        setOpaque(false);
        setForeground(NoirTheme.GOLD);
        setBackground(NoirTheme.PANEL);
        setPreferredSize(new Dimension(240, 32));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setUI(new NoirSliderUI(this));
    }

    /**
     * Represents the noir slider UI.
     * Extends <code>BasicSliderUI</code>.
     */
    private static final class NoirSliderUI extends BasicSliderUI {
        /** Progress stored as <code>double</code>. */
        private double progress;
        /** Hover stored as <code>boolean</code>. */
        private boolean hover, pressed;
        /** Animation stored as <code>Timer</code>. */
        private final Timer animation = new Timer(16, e -> animate());
        /** Feedback stored as <code>MouseAdapter</code>. */
        private final MouseAdapter feedback = new MouseAdapter() {
            private void update(MouseEvent e) {
                hover = thumbRect.contains(e.getPoint());
                if (!animation.isRunning()) animation.start();
            }
            @Override public void mouseEntered(MouseEvent e) { update(e); }
            @Override public void mouseMoved(MouseEvent e) { update(e); }
            @Override public void mouseDragged(MouseEvent e) { update(e); }
            @Override public void mousePressed(MouseEvent e) {
                pressed = SwingUtilities.isLeftMouseButton(e) && thumbRect.contains(e.getPoint());
                update(e);
            }
            @Override public void mouseReleased(MouseEvent e) { pressed = false; update(e); }
            @Override public void mouseExited(MouseEvent e) {
                hover = false;
                if (!animation.isRunning()) animation.start();
            }
        };

        /**
         * Creates a new <code>NoirSliderUI</code>.
         *
         * @param slider slider (<code>JSlider</code>)
         */
        private NoirSliderUI(JSlider slider) { super(slider); }

        /**
         * Performs the install listeners operation.
         *
         * @param slider slider (<code>JSlider</code>)
         */
        @Override protected void installListeners(JSlider slider) {
            super.installListeners(slider);
            slider.addMouseListener(feedback);
            slider.addMouseMotionListener(feedback);
        }

        /**
         * Performs the uninstall listeners operation.
         *
         * @param slider slider (<code>JSlider</code>)
         */
        @Override protected void uninstallListeners(JSlider slider) {
            animation.stop();
            slider.removeMouseListener(feedback);
            slider.removeMouseMotionListener(feedback);
            super.uninstallListeners(slider);
        }

        /**
         * Performs the animate operation.
         */
        private void animate() {
            if (!slider.isShowing()) {
                hover = pressed = false;
                progress = 0;
                animation.stop();
                return;
            }
            double target = slider.isEnabled() && (hover || pressed) ? 1 : 0;
            progress += (target - progress) * 0.24;
            if (Math.abs(target - progress) < 0.01) {
                progress = target;
                animation.stop();
            }
            slider.repaint();
        }

        /**
         * Returns the thumb size.
         *
         * @return the thumb size
         */
        @Override protected Dimension getThumbSize() { return new Dimension(20, 20); }

        /**
         * Paints the track.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override public void paintTrack(Graphics graphics) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int height = 7, x = trackRect.x, y = trackRect.y + (trackRect.height - height) / 2;
            int width = trackRect.width;
            g2.setColor(NoirTheme.INNER_BORDER);
            g2.fillRoundRect(x, y, width, height, height, height);
            int thumbCenter = thumbRect.x + thumbRect.width / 2;
            int filledWidth = Math.max(0, Math.min(width, thumbCenter - x));
            g2.setPaint(new GradientPaint(x, y, NoirTheme.BORDER,
                    x + Math.max(1, filledWidth), y, NoirTheme.GOLD));
            g2.fillRoundRect(x, y, filledWidth, height, height, height);
            g2.dispose();
        }

        /**
         * Paints the thumb.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override public void paintThumb(Graphics graphics) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double p = slider.isEnabled() ? progress : 0;
            double cx = thumbRect.getCenterX(), cy = thumbRect.getCenterY();
            double size = 16 + 3 * p;
            double x = cx - size / 2, y = cy - size / 2;
            Color gold = NoirTheme.GOLD;
            g2.setColor(new Color(0, 0, 0, 100));
            g2.fillOval(thumbRect.x + 1, thumbRect.y + 3, thumbRect.width - 2, thumbRect.height - 2);
            if (p > 0) {
                g2.setColor(new Color(gold.getRed(), gold.getGreen(), gold.getBlue(), (int) (120 * p)));
                g2.fill(new Ellipse2D.Double(cx - 10, cy - 10, 20, 20));
            }
            g2.setPaint(new GradientPaint((float) x, (float) y, new Color(236, 210, 165),
                    (float) (x + size), (float) (y + size), gold));
            Ellipse2D knob = new Ellipse2D.Double(x, y, size, size);
            g2.fill(knob);
            g2.setColor(NoirTheme.BORDER);
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(knob);
            g2.fill(new Ellipse2D.Double(cx - 2, cy - 2, 4, 4));
            g2.dispose();
        }

        /**
         * Paints the focus.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override public void paintFocus(Graphics graphics) {
            graphics.setColor(NoirTheme.GOLD);
            graphics.drawRoundRect(focusRect.x, focusRect.y, Math.max(0, focusRect.width - 1),
                    Math.max(0, focusRect.height - 1), 8, 8);
        }
    }
}
