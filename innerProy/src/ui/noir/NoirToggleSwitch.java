package ui.noir;

import javax.swing.*;
import java.awt.*;

/**
 * Represents the noir toggle switch.
 * Extends <code>JToggleButton</code>.
 */
public final class NoirToggleSwitch extends JToggleButton {
    /** Duration ms stored as <code>int</code>. */
    private static final int DURATION_MS = 220;
    /** Progress stored as <code>double</code>. */
    private double progress, from, target;
    /** Started at stored as <code>long</code>. */
    private long startedAt;
    /** Timer stored as <code>Timer</code>. */
    private final Timer timer = new Timer(16, e -> updateAnimation());

    /**
     * Creates a new <code>NoirToggleSwitch</code>.
     *
     * @param selected selected (<code>boolean</code>)
     */
    public NoirToggleSwitch(boolean selected) {
        setSelected(selected);
        progress = target = selected ? 1 : 0;
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setPreferredSize(new Dimension(56, 30));
        setMinimumSize(new Dimension(56, 30));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addItemListener(e -> animateSelection());
    }

    /**
     * Performs the animate selection operation.
     */
    private void animateSelection() {
        target = isSelected() ? 1 : 0;
        if (!isShowing()) {
            timer.stop();
            progress = target;
        } else {
            from = progress;
            startedAt = System.nanoTime();
            timer.start();
        }
        repaint();
    }

    /**
     * Updates the animation.
     */
    private void updateAnimation() {
        double t = Math.min(1, (System.nanoTime() - startedAt) / (DURATION_MS * 1_000_000.0));
        progress = from + (target - from) * (1 - Math.pow(1 - t, 3));
        if (t >= 1 || !isShowing()) {
            progress = target;
            timer.stop();
        }
        repaint();
    }

    /**
     * Returns the result of the blend operation.
     *
     * @param a a (<code>Color</code>)
     * @param b b (<code>Color</code>)
     * @return the resulting <code>Color</code> value
     */
    private Color blend(Color a, Color b) {
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * progress),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * progress),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * progress));
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth() - 4, h = getHeight() - 4;
            if (w <= 0 || h <= 0) return;
            int size = Math.max(1, Math.min(h - 8, w - 8));
            int travel = Math.max(0, w - size - 8);
            int x = 6 + (int) Math.round(travel * progress);
            int y = 2 + (h - size) / 2;

            g.setColor(blend(NoirTheme.SURFACE, new Color(128, 107, 73)));
            g.fillRoundRect(2, 2, w, h, h, h);
            g.setColor(blend(NoirTheme.BORDER, NoirTheme.GOLD));
            g.setStroke(new BasicStroke(1.3f));
            g.drawRoundRect(2, 2, w, h, h, h);
            g.setColor(new Color(0, 0, 0, 80));
            g.fillOval(x, y + 2, size, size);
            g.setColor(blend(NoirTheme.SECONDARY_TEXT, new Color(236, 210, 165)));
            g.fillOval(x, y, size, size);
            if (isFocusOwner()) {
                g.setColor(NoirTheme.GOLD);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, h, h);
            }
        } finally {
            g.dispose();
        }
    }

    /**
     * Removes the notify.
     */
    @Override
    public void removeNotify() {
        timer.stop();
        progress = target = isSelected() ? 1 : 0;
        super.removeNotify();
    }
}
