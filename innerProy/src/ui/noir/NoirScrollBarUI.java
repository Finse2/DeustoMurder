package ui.noir;

import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

public class NoirScrollBarUI extends BasicScrollBarUI {
    private double hoverProgress, dragProgress;
    private final Timer animationTimer = new Timer(16, e -> updateAnimation());

    private double hoverTarget() {
        return scrollbar.isEnabled() && (isThumbRollover() || isDragging) ? 1 : 0;
    }

    private double dragTarget() {
        return scrollbar.isEnabled() && isDragging ? 1 : 0;
    }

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

    @Override
    protected void configureScrollBarColors() {
        trackColor = NoirTheme.BACKGROUND;
        thumbColor = NoirTheme.GOLD;
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle bounds) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(NoirTheme.BACKGROUND);
        g2.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        g2.dispose();
    }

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

    private static Color blend(Color a, Color b, double t) {
        return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    @Override protected JButton createDecreaseButton(int orientation) { return createInvisibleButton(); }
    @Override protected JButton createIncreaseButton(int orientation) { return createInvisibleButton(); }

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

    @Override
    public void uninstallUI(JComponent c) {
        animationTimer.stop();
        hoverProgress = dragProgress = 0;
        super.uninstallUI(c);
    }
}
