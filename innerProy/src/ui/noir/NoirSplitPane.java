package ui.noir;

import javax.swing.*;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Represents the noir split pane.
 * Extends <code>JSplitPane</code>.
 */
public final class NoirSplitPane extends JSplitPane {
    /**
     * Creates a new <code>NoirSplitPane</code>.
     *
     * @param orientation orientation (<code>int</code>)
     * @param first first (<code>Component</code>)
     * @param second second (<code>Component</code>)
     */
    public NoirSplitPane(int orientation, Component first, Component second) {
        super(orientation, first, second);
        setBackground(NoirTheme.BACKGROUND);
        setOpaque(false);
        setUI(new BasicSplitPaneUI() {
            @Override public BasicSplitPaneDivider createDefaultDivider() {
                return new NoirDivider(this);
            }
        });
        setBorder(BorderFactory.createEmptyBorder());
        setDividerSize(10);
        setContinuousLayout(true);
        setResizeWeight(0.45);
        setOneTouchExpandable(false);
        getAccessibleContext().setAccessibleName("Adjust panel distribution");
    }

    /**
     * Represents the noir divider.
     * Extends <code>BasicSplitPaneDivider</code>.
     */
    private static final class NoirDivider extends BasicSplitPaneDivider {
        /** Hovered stored as <code>boolean</code>. */
        private boolean hovered, dragging;
        /** Glow stored as <code>double</code>. */
        private double glow, from, target;
        /** Started stored as <code>long</code>. */
        private long started;
        /** Timer stored as <code>Timer</code>. */
        private final Timer timer = new Timer(16, e -> animate());
        /** Light stored as <code>Color</code>. */
        private static final Color LIGHT = new Color(246, 216, 167);

        /**
         * Creates a new <code>NoirDivider</code>.
         *
         * @param ui UI (<code>BasicSplitPaneUI</code>)
         */
        NoirDivider(BasicSplitPaneUI ui) {
            super(ui);
            setBorder(null);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    setCursor(Cursor.getPredefinedCursor(vertical()
                            ? Cursor.N_RESIZE_CURSOR : Cursor.E_RESIZE_CURSOR));
                    transition();
                }
                @Override public void mouseExited(MouseEvent e) {
                    hovered = false;
                    transition();
                }
                @Override public void mousePressed(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e) && splitPane.isEnabled()) {
                        dragging = true;
                        transition();
                    }
                }
                @Override public void mouseReleased(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e)) {
                        dragging = false;
                        hovered = contains(e.getPoint());
                        transition();
                    }
                }
            });
        }

        /**
         * Returns the result of the vertical operation.
         *
         * @return the result of the check
         */
        private boolean vertical() {
            return splitPane.getOrientation() == JSplitPane.VERTICAL_SPLIT;
        }

        /**
         * Performs the transition operation.
         */
        private void transition() {
            target = !splitPane.isEnabled() ? 0 : dragging ? 1 : hovered ? 0.65 : 0;
            if (!isShowing()) {
                timer.stop();
                glow = target;
                repaint();
                return;
            }
            from = glow;
            started = System.nanoTime();
            timer.restart();
        }

        /**
         * Performs the animate operation.
         */
        private void animate() {
            double t = Math.min(1, (System.nanoTime() - started) / 180_000_000.0);
            glow = from + (target - from) * (1 - Math.pow(1 - t, 3));
            if (t >= 1 || !isShowing()) {
                glow = target;
                timer.stop();
            }
            repaint();
        }

        /**
         * Removes the notify.
         */
        @Override public void removeNotify() {
            timer.stop();
            hovered = dragging = false;
            glow = from = target = 0;
            super.removeNotify();
        }

        /**
         * Paints the value or state handled by this method.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override public void paint(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                if (w <= 0 || h <= 0) return;
                boolean vertical = vertical();
                int x = w / 2, y = h / 2;
                double p = splitPane.isEnabled() ? glow : 0;
                Color bg = blend(NoirTheme.BACKGROUND, NoirTheme.DARK_CRIMSON, p);
                g.setColor(bg);
                g.fillRect(0, 0, w, h);
                g.setColor(blend(NoirTheme.INNER_BORDER, NoirTheme.GOLD, p));
                if (vertical) g.drawLine(0, y, w, y);
                else g.drawLine(x, 0, x, h);
                if (p > 0) {
                    int length = Math.min(vertical ? w : h, 60 + (int)(100 * p));
                    Color clear = new Color(246, 216, 167, 0);
                    Color bright = new Color(246, 216, 167, (int)(150 * p));
                    if (vertical) {
                        g.setPaint(new GradientPaint(x - length / 2f, y, clear, x, y, bright, true));
                        g.fillRect(x - length / 2, y - 2, length, 5);
                    } else {
                        g.setPaint(new GradientPaint(x, y - length / 2f, clear, x, y, bright, true));
                        g.fillRect(x - 2, y - length / 2, 5, length);
                    }
                }
                int grip = 42 + (int)(14 * p);
                g.setColor(bg);
                if (vertical) g.fillRoundRect(x - grip / 2, y - 4, grip, 8, 5, 5);
                else g.fillRoundRect(x - 4, y - grip / 2, 8, grip, 5, 5);
                g.setColor(blend(NoirTheme.GOLD, LIGHT, p));
                double spacing = 5 + p;
                for (int i = -3; i <= 3; i++) {
                    int offset = (int)Math.round(i * spacing);
                    g.fillOval(x + (vertical ? offset : 0) - 1,
                            y + (vertical ? 0 : offset) - 1, 3, 3);
                }
            } finally { g.dispose(); }
        }

        /**
         * Returns the result of the blend operation.
         *
         * @param a a (<code>Color</code>)
         * @param b b (<code>Color</code>)
         * @param p p (<code>double</code>)
         * @return the resulting <code>Color</code> value
         */
        private static Color blend(Color a, Color b, double p) {
            return new Color((int)Math.round(a.getRed() + (b.getRed() - a.getRed()) * p),
                    (int)Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * p),
                    (int)Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * p));
        }
    }
}
