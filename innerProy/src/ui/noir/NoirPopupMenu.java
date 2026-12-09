package ui.noir;

import javax.swing.*;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.plaf.basic.BasicMenuItemUI;
import java.awt.*;

/**
 * Represents the noir popup menu.
 * Extends <code>JPopupMenu</code>.
 */
public final class NoirPopupMenu extends JPopupMenu {
    /**
     * Enumerates the supported menu icon.
     */
    public enum MenuIcon { /** Enumeration value for import. */ IMPORT, /** Enumeration value for export. */ EXPORT, /** Enumeration value for summary. */ SUMMARY, /** Enumeration value for settings. */ SETTINGS, /** Enumeration value for delete. */ DELETE }

    /** Open duration stored as <code>int</code>. */
    private static final int OPEN_DURATION = 220;
    /** Item duration stored as <code>int</code>. */
    private static final int ITEM_DURATION = 180;
    /** Item delay stored as <code>int</code>. */
    private static final int ITEM_DELAY = 45;
    /** Selection progress stored as <code>String</code>. */
    private static final String SELECTION_PROGRESS = "noir.selectionProgress";
    /** Opening progress stored as <code>double</code>. */
    private double openingProgress = 1.0;
    /** Opening started at stored as <code>long</code>. */
    private long openingStartedAt;
    /** Opening timer stored as <code>Timer</code>. */
    private final Timer openingTimer = new Timer(16, e -> updateOpeningAnimation());
    /** Selection timer stored as <code>Timer</code>. */
    private final Timer selectionTimer = new Timer(16, e -> updateSelectionAnimation());

    /**
     * Creates a new <code>NoirPopupMenu</code>.
     *
     * @param title title (<code>String</code>)
     */
    public NoirPopupMenu(String title) {
        setBackground(NoirTheme.PANEL);
        setOpaque(true);
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(NoirTheme.GOLD, 1),
                BorderFactory.createEmptyBorder(7, 7, 7, 7)));
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        if (title != null && !title.isBlank()) {
            JLabel header = new JLabel(title.toUpperCase());
            header.setFont(new Font("Monospaced", Font.BOLD, 11));
            header.setForeground(NoirTheme.GOLD);
            header.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
            header.setAlignmentX(Component.LEFT_ALIGNMENT);
            add(header);
            addDivider();
        }
        installOpeningAnimation();
    }

    /**
     * Performs the install opening animation operation.
     * Delegates to <code>addPopupMenuListener</code>.
     */
    private void installOpeningAnimation() {
        addPopupMenuListener(new PopupMenuListener() {
            @Override public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                openingProgress = 0.0;
                openingStartedAt = System.nanoTime();
                openingTimer.restart();
                repaint();
            }
            @Override public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
                stopOpeningAnimation();
                stopSelectionAnimation();
            }
            @Override public void popupMenuCanceled(PopupMenuEvent e) {
                stopOpeningAnimation();
                stopSelectionAnimation();
            }
        });
    }

    /**
     * Updates the opening animation.
     */
    private void updateOpeningAnimation() {
        if (!isShowing()) {
            stopOpeningAnimation();
            return;
        }
        double elapsed = (System.nanoTime() - openingStartedAt) / 1_000_000.0;
        double progress = Math.min(1.0, elapsed / OPEN_DURATION);
        openingProgress = 1.0 - Math.pow(1.0 - progress, 3);
        repaint();
        if (elapsed >= totalOpeningDuration()) stopOpeningAnimation();
    }

    /**
     * Returns the result of the total opening duration operation.
     *
     * @return the resulting <code>int</code> value
     */
    private int totalOpeningDuration() {
        int count = 0;
        for (Component component : getComponents()) {
            if (component instanceof JMenuItem && component.isVisible()) count++;
        }
        return Math.max(OPEN_DURATION, ITEM_DURATION + Math.min(180, Math.max(0, count - 1) * ITEM_DELAY));
    }

    /**
     * Returns the result of the item opening progress operation.
     *
     * @param item item (<code>JMenuItem</code>)
     * @return the resulting <code>double</code> value
     */
    private double itemOpeningProgress(JMenuItem item) {
        if (!openingTimer.isRunning()) return 1.0;
        int index = 0;
        for (Component component : getComponents()) {
            if (component == item) break;
            if (component instanceof JMenuItem && component.isVisible()) index++;
        }
        double elapsed = (System.nanoTime() - openingStartedAt) / 1_000_000.0;
        double t = Math.max(0, Math.min(1, (elapsed - Math.min(180, index * ITEM_DELAY)) / ITEM_DURATION));
        return 1 - Math.pow(1 - t, 3);
    }

    /**
     * Stops the opening animation.
     */
    private void stopOpeningAnimation() {
        openingTimer.stop();
        openingProgress = 1.0;
        repaint();
    }

    /**
     * Returns the result of the selection progress operation.
     *
     * @param item item (<code>JMenuItem</code>)
     * @return the resulting <code>double</code> value
     */
    private double selectionProgress(JMenuItem item) {
        Object progress = item.getClientProperty(SELECTION_PROGRESS);
        return progress instanceof Double value ? value : 0.0;
    }

    /**
     * Updates the selection animation.
     */
    private void updateSelectionAnimation() {
        if (!isShowing()) {
            stopSelectionAnimation();
            return;
        }
        boolean animating = false;
        for (Component component : getComponents()) {
            if (!(component instanceof JMenuItem item)) continue;
            double target = item.isEnabled() && item.getModel().isArmed() ? 1.0 : 0.0;
            double progress = selectionProgress(item);
            progress += (target - progress) * 0.28;
            if (Math.abs(target - progress) < 0.005) progress = target;
            else animating = true;
            item.putClientProperty(SELECTION_PROGRESS, progress);
        }
        repaint();
        if (!animating) selectionTimer.stop();
    }

    /**
     * Stops the selection animation.
     */
    private void stopSelectionAnimation() {
        selectionTimer.stop();
        for (Component component : getComponents()) {
            if (component instanceof JMenuItem item)
                item.putClientProperty(SELECTION_PROGRESS, 0.0);
        }
        repaint();
    }

    /**
     * Returns the result of the blend operation.
     *
     * @param from from (<code>Color</code>)
     * @param to to (<code>Color</code>)
     * @param progress progress (<code>double</code>)
     * @return the resulting <code>Color</code> value
     */
    private static Color blend(Color from, Color to, double progress) {
        return new Color(
                (int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * progress),
                (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * progress),
                (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * progress));
    }

    /**
     * Reports whether painting origin applies.
     *
     * @return whether painting origin applies
     */
    @Override protected boolean isPaintingOrigin() { return true; }

    /**
     * Paints the children.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override protected void paintChildren(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            int visibleHeight = (int) Math.ceil(getHeight() * openingProgress);
            g2.clipRect(0, 0, getWidth(), visibleHeight);
            float alpha = (float) Math.min(1.0, 0.35 + openingProgress * 0.65);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            super.paintChildren(g2);
        } finally {
            g2.dispose();
        }
    }

    /**
     * Adds the action.
     *
     * @param title title (<code>String</code>)
     * @param icon icon (<code>MenuIcon</code>)
     * @param action action (<code>Runnable</code>)
     */
    public void addAction(String title, MenuIcon icon, Runnable action) {
        JMenuItem item = new JMenuItem(title) {
            @Override public void paint(Graphics graphics) {
                double progress = itemOpeningProgress(this);
                if (progress >= 1) {
                    super.paint(graphics);
                    return;
                }
                Graphics2D g2 = (Graphics2D) graphics.create();
                try {
                    Composite composite = g2.getComposite();
                    float alpha = composite instanceof AlphaComposite ac ? ac.getAlpha() : 1f;
                    g2.setComposite(AlphaComposite.SrcOver.derive((float) (alpha * progress)));
                    g2.translate((1 - progress) * -6, 0);
                    super.paint(g2);
                } finally { g2.dispose(); }
            }

            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    double progress = selectionProgress(this);
                    g2.setColor(blend(NoirTheme.PANEL, NoirTheme.DARK_CRIMSON, progress));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                    if (progress > 0) {
                        g2.setPaint(new GradientPaint(0, 0, new Color(220, 180, 110, (int) (30 * progress)),
                                getWidth(), getHeight(), new Color(220, 180, 110, 0)));
                        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                        int height = (int) Math.round(Math.max(0, getHeight() - 12) * progress);
                        Color gold = NoirTheme.GOLD;
                        g2.setColor(new Color(gold.getRed(), gold.getGreen(), gold.getBlue(), (int) (255 * progress)));
                        g2.fillRoundRect(0, (getHeight() - height) / 2, 3, height, 3, 3);
                    }
                } finally {
                    g2.dispose();
                }
                super.paintComponent(graphics);
            }
        };
        item.setUI(new BasicMenuItemUI() {
            @Override protected void installDefaults() {
                super.installDefaults();
                selectionForeground = NoirTheme.TEXT;
                selectionBackground = NoirTheme.DARK_CRIMSON;
            }
            @Override protected void paintBackground(Graphics g, JMenuItem menuItem, Color backgroundColor) {}
        });
        item.setOpaque(false);
        item.setForeground(NoirTheme.TEXT);
        item.setFont(new Font("Georgia", Font.PLAIN, 13));
        item.setIcon(new ActionIcon(icon));
        item.setIconTextGap(12);
        item.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        item.setPreferredSize(new Dimension(215, 40));
        item.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        item.setAlignmentX(Component.LEFT_ALIGNMENT);
        item.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        item.getModel().addChangeListener(e -> {
            if (isShowing() && !selectionTimer.isRunning()) selectionTimer.start();
        });
        item.addActionListener(event -> {
            setVisible(false);
            if (action != null) action.run();
        });
        add(item);
    }

    /**
     * Adds the divider.
     */
    public void addDivider() {
        JSeparator separator = new JSeparator() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(NoirTheme.INNER_BORDER);
                g.drawLine(7, getHeight() / 2, getWidth() - 7, getHeight() / 2);
            }
        };
        separator.setPreferredSize(new Dimension(215, 9));
        separator.setMaximumSize(new Dimension(Integer.MAX_VALUE, 9));
        separator.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(separator);
    }

    /**
     * Represents the action icon.
     * Implements <code>Icon</code>.
     */
    private static final class ActionIcon implements Icon {
        /** Type stored as <code>MenuIcon</code>. */
        private final MenuIcon type;
        /**
         * Creates a new <code>ActionIcon</code>.
         * Updates <code>this.type</code>.
         *
         * @param type type (<code>MenuIcon</code>)
         */
        private ActionIcon(MenuIcon type) { this.type = type; }
        /**
         * Returns the icon width.
         *
         * @return the icon width
         */
        @Override public int getIconWidth() { return 20; }
        /**
         * Returns the icon height.
         *
         * @return the icon height
         */
        @Override public int getIconHeight() { return 20; }
        /**
         * Paints the icon.
         *
         * @param component component (<code>Component</code>)
         * @param graphics graphics (<code>Graphics</code>)
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         */
        @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            try {
                g2.translate(x, y);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(NoirTheme.GOLD);
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                if (type == null) return;
                switch (type) {
                    case IMPORT -> {
                        g2.drawLine(10, 2, 10, 13);
                        g2.drawLine(5, 8, 10, 13);
                        g2.drawLine(10, 13, 15, 8);
                        g2.drawLine(3, 13, 3, 18);
                        g2.drawLine(3, 18, 17, 18);
                        g2.drawLine(17, 18, 17, 13);
                    }
                    case EXPORT -> {
                        g2.drawLine(10, 2, 10, 13);
                        g2.drawLine(5, 7, 10, 2);
                        g2.drawLine(10, 2, 15, 7);
                        g2.drawLine(3, 13, 3, 18);
                        g2.drawLine(3, 18, 17, 18);
                        g2.drawLine(17, 18, 17, 13);
                    }
                    case SUMMARY -> {
                        g2.drawLine(2, 2, 2, 18);
                        g2.drawLine(2, 18, 18, 18);
                        g2.fillRoundRect(5, 11, 3, 5, 1, 1);
                        g2.fillRoundRect(10, 6, 3, 10, 1, 1);
                        g2.fillRoundRect(15, 2, 3, 14, 1, 1);
                    }
                    case SETTINGS -> {
                        g2.drawLine(2, 5, 18, 5);
                        g2.drawLine(2, 10, 18, 10);
                        g2.drawLine(2, 15, 18, 15);
                        g2.fillOval(5, 2, 6, 6);
                        g2.fillOval(11, 7, 6, 6);
                        g2.fillOval(5, 12, 6, 6);
                    }
                    case DELETE -> {
                        g2.drawLine(3, 5, 17, 5);
                        g2.drawLine(7, 2, 13, 2);
                        g2.drawRoundRect(5, 5, 10, 13, 2, 2);
                        g2.drawLine(8, 8, 8, 15);
                        g2.drawLine(12, 8, 12, 15);
                    }
                }
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * Removes the notify.
     */
    @Override public void removeNotify() {
        stopOpeningAnimation();
        stopSelectionAnimation();
        super.removeNotify();
    }
}
