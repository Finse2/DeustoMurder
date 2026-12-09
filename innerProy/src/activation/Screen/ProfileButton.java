package activation.Screen;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Arc2D;
import java.awt.event.HierarchyEvent;
import java.awt.image.BufferedImage;

//La parte de las animaciones fue hecha por ChatGPT

/**
 * Represents the profile button.
 * Extends <code>JButton</code>.
 */
public class ProfileButton extends JButton {
    /** Picture stored as <code>BufferedImage</code>. */
    private BufferedImage picture;
    /** Hover progress stored as <code>double</code>. */
    private double hoverProgress;
    /** Ring period stored as <code>long</code>. */
    private static final long RING_PERIOD = 3000_000_000L;
    /** Ring duration stored as <code>long</code>. */
    private static final long RING_DURATION = 2200_000_000L;
    /** Ring started at stored as <code>long</code>. */
    private long ringStartedAt;
    /** Ring progress stored as <code>double</code>. */
    private double ringProgress = 1;
    /** Hover timer stored as <code>Timer</code>. */
    private final Timer hoverTimer = new Timer(16, e -> animateHover());

    /**
     * Creates a new <code>ProfileButton</code>.
     *
     * @param picture picture (<code>BufferedImage</code>)
     */
    public ProfileButton(BufferedImage picture) {
        this.picture = picture;
        setPreferredSize(new Dimension(54, 54));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("My Profile");
        addChangeListener(e -> updateAnimationState());
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                updateAnimationState();
            }
        });
    }
    /**
     * Updates the animation state.
     */
    private void updateAnimationState() {
        if (isShowing()) {
            if (!hoverTimer.isRunning()) {
                ringStartedAt = System.nanoTime();
                hoverTimer.start();
            }
        } else {
            hoverTimer.stop();
            hoverProgress = 0;
            ringProgress = 1;
            repaint();
        }
    }

    /**
     * Performs the animate hover operation.
     */
    private void animateHover() {
        if (!isShowing()) {
            updateAnimationState();
            return;
        }
        double target = isEnabled() && getModel().isRollover() ? 1 : 0;
        double previousHover = hoverProgress;
        hoverProgress += (target - hoverProgress) * .22;
        if (Math.abs(target - hoverProgress) < .005) hoverProgress = target;
        long elapsed = (System.nanoTime() - ringStartedAt) % RING_PERIOD;
        double next = Math.min(1, elapsed / (double) RING_DURATION);
        if (next != ringProgress || previousHover != hoverProgress) {
            ringProgress = next;
            repaint();
        }
    }

    /**
     * Paints the golden ring.
     *
     * @param graphics graphics (<code>Graphics2D</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param size size (<code>int</code>)
     */
    private void paintGoldenRing(Graphics2D graphics, int x, int y, int size) {
        if (ringProgress >= 1 || size < 12) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            double angle = 90 - 360 * ringProgress;
            double intensity = Math.min(1, Math.min(ringProgress / .07, (1 - ringProgress) / .12));
            double inset = 2.5, diameter = size - 2 * inset;
            double rx = x + inset, ry = y + inset;
            for (int i = 0; i < 16; i++) {
                double strength = (i + 1) / 16.0;
                int alpha = (int) (200 * intensity * strength);
                Arc2D arc = new Arc2D.Double(rx, ry, diameter, diameter,
                        angle + (15 - i) * 7, 8, Arc2D.OPEN);
                g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255, 190, 65, alpha / 3));
                g.draw(arc);
                g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255, 226, 145, alpha));
                g.draw(arc);
            }
            double radians = Math.toRadians(angle);
            double cx = rx + diameter / 2 + diameter / 2 * Math.cos(radians);
            double cy = ry + diameter / 2 - diameter / 2 * Math.sin(radians);
            g.setColor(new Color(255, 204, 90, (int) (130 * intensity)));
            g.fill(new Ellipse2D.Double(cx - 4, cy - 4, 8, 8));
            g.setColor(new Color(255, 249, 218, (int) (255 * intensity)));
            g.fill(new Ellipse2D.Double(cx - 2, cy - 2, 4, 4));
        } finally { g.dispose(); }
    }

    /**
     * Adds the notify.
     */
    @Override public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(this::updateAnimationState);
    }
    /**
     * Sets the picture.
     *
     * @param picture picture (<code>BufferedImage</code>)
     */
    public void setPicture(BufferedImage picture) {
        this.picture = picture;
        repaint();
    }

    /**
     * Paints the component.
     *
     * @param g graphics context used for rendering
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int size = Math.min(getWidth(), getHeight()) - 8;
            if (size <= 0) return;
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;
            Ellipse2D circle = new Ellipse2D.Double(x, y, size, size);
            g2.setColor(new Color(25, 20, 20));
            g2.fill(circle);
            if (picture != null) {
                Shape clip = g2.getClip();
                g2.clip(circle);
                double scale = Math.max((double) size / picture.getWidth(),
                        (double) size / picture.getHeight()) * (1 + .12 * hoverProgress);
                int width = (int) Math.ceil(picture.getWidth() * scale);
                int height = (int) Math.ceil(picture.getHeight() * scale);
                g2.drawImage(picture, x + (size - width) / 2,
                        y + (size - height) / 2, width, height, null);
                g2.setClip(clip);
            }

            if (hoverProgress > 0) {
                g2.setColor(new Color(255, 220, 150, (int) (90 * hoverProgress)));
                g2.setStroke(new BasicStroke(1.5f));
                g2.draw(new Ellipse2D.Double(x - 2, y - 2, size + 4, size + 4));
            }
            g2.setColor(new Color((int) (185 + 70 * hoverProgress),
                    (int) (150 + 70 * hoverProgress), (int) (95 + 55 * hoverProgress)));
            g2.setStroke(new BasicStroke((float) (2 + hoverProgress)));
            g2.draw(circle);
            paintGoldenRing(g2, x, y, size);
            if (hasFocus()) {
                g2.setColor(new Color(255, 230, 175));
                g2.setStroke(new BasicStroke(1f));
                g2.drawOval(1, 1, getWidth() - 3, getHeight() - 3);
            }
        } finally {
            g2.dispose();
        }
    }
    /**
     * Removes the notify.
     */
    @Override
    public void removeNotify() {
        hoverTimer.stop();
        hoverProgress = 0;
        ringProgress = 1;
        super.removeNotify();
    }
}
