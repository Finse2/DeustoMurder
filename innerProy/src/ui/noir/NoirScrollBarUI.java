package ui.noir;

import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Represents the noir scroll bar UI.
 * Extends <code>BasicScrollBarUI</code>.
 */
public class NoirScrollBarUI extends BasicScrollBarUI {
    /** Hover progress stored as <code>double</code>. */
    private double hoverProgress, dragProgress;
    /** Animation timer stored as <code>Timer</code>. */
    private final Timer animationTimer = new Timer(16, e -> updateAnimation());

    /**
     * Returns the result of the hover target operation.
     *
     * @return the resulting <code>double</code> value
     */
    private double hoverTarget() {
        return scrollbar.isEnabled() && (isThumbRollover() || isDragging) ? 1 : 0;
    }

    /**
     * Returns the result of the drag target operation.
     *
     * @return the resulting <code>double</code> value
     */
    private double dragTarget() {
        return scrollbar.isEnabled() && isDragging ? 1 : 0;
    }

    /**
     * Updates the animation.
     */
    private void updateAnimation() {
        if (scrollbar == null || !scrollbar.isShowing()) {
            animationTimer.stop();
            hoverProgress = dragProgress = 0;
            return;
        }
        double hover = hoverTarget(), drag = dragTarget();
        hoverProgress += (hover - hoverProgress) * 0.25;
        dragProgress += (drag - dragProgress) * 0.25;
        if (Math.abs(hover - hoverProgress) < 0.005 && Math.abs(drag - dragProgress) < 0.005) {
            hoverProgress = hover;
            dragProgress = drag;
            animationTimer.stop();
        }
        scrollbar.repaint();
    }

    /**
     * Performs the configure scroll bar colors operation.
     */
    @Override
    protected void configureScrollBarColors() {
        trackColor = NoirTheme.BACKGROUND;
        thumbColor = NoirTheme.GOLD;
    }

    /**
     * Paints the track.
     *
     * @param g graphics context used for rendering
     * @param c c (<code>JComponent</code>)
     * @param bounds bounds (<code>Rectangle</code>)
     */
    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle bounds) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(NoirTheme.BACKGROUND);
        g2.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        g2.dispose();
    }

    /**
     * Paints the thumb.
     *
     * @param g graphics context used for rendering
     * @param c c (<code>JComponent</code>)
     * @param bounds bounds (<code>Rectangle</code>)
     */
    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle bounds) {
        if (bounds.isEmpty() || !scrollbar.isEnabled()) return;
        if (scrollbar.isShowing() && !animationTimer.isRunning()
                && (Math.abs(hoverTarget() - hoverProgress) > 0.005
                || Math.abs(dragTarget() - dragProgress) > 0.005)) animationTimer.start();

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color color = blend(NoirTheme.GOLD, NoirTheme.GOLD.brighter(), hoverProgress);
        g2.setColor(blend(color, NoirTheme.CRIMSON, dragProgress));
        boolean vertical = scrollbar.getOrientation() == JScrollBar.VERTICAL;
        double crossSize = vertical ? bounds.width : bounds.height;
        double padding = Math.min(2 - 1.5 * hoverProgress, Math.max(0, (crossSize - 1) / 2));
        double px = vertical ? padding : Math.min(2, Math.max(0, (bounds.width - 1) / 2.0));
        double py = vertical ? Math.min(2, Math.max(0, (bounds.height - 1) / 2.0)) : padding;
        g2.fill(new RoundRectangle2D.Double(bounds.x + px, bounds.y + py,
                Math.max(1, bounds.width - 2 * px), Math.max(1, bounds.height - 2 * py), 8, 8));
        g2.dispose();
    }

    /**
     * Returns the result of the blend operation.
     *
     * @param a a (<code>Color</code>)
     * @param b b (<code>Color</code>)
     * @param t t (<code>double</code>)
     * @return the resulting <code>Color</code> value
     */
    private static Color blend(Color a, Color b, double t) {
        return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    /**
     * Creates the decrease button.
     * Delegates to <code>createInvisibleButton</code>.
     *
     * @param orientation orientation (<code>int</code>)
     * @return the resulting <code>JButton</code> value
     */
    @Override protected JButton createDecreaseButton(int orientation) { return createInvisibleButton(); }
    /**
     * Creates the increase button.
     * Delegates to <code>createInvisibleButton</code>.
     *
     * @param orientation orientation (<code>int</code>)
     * @return the resulting <code>JButton</code> value
     */
    @Override protected JButton createIncreaseButton(int orientation) { return createInvisibleButton(); }

    /**
     * Creates the invisible button.
     *
     * @return the resulting <code>JButton</code> value
     */
    private JButton createInvisibleButton() {
        JButton button = new JButton();
        Dimension size = new Dimension(0, 0);
        button.setPreferredSize(size);
        button.setMinimumSize(size);
        button.setMaximumSize(size);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusable(false);
        return button;
    }

    /**
     * Performs the uninstall UI operation.
     *
     * @param c c (<code>JComponent</code>)
     */
    @Override
    public void uninstallUI(JComponent c) {
        animationTimer.stop();
        hoverProgress = dragProgress = 0;
        super.uninstallUI(c);
    }
}
