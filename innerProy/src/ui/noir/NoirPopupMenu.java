package ui.noir;

import javax.swing.*;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.plaf.basic.BasicMenuItemUI;
import java.awt.*;

public final class NoirPopupMenu extends JPopupMenu {

    public enum MenuIcon {
        IMPORT, EXPORT, SUMMARY, SETTINGS, DELETE
    }

    private static final int OPEN_DURATION = 220;
    private double openingProgress = 1.0;
    private long openingStartedAt;
    private final Timer openingTimer = new Timer(16, e -> updateOpeningAnimation());

    public NoirPopupMenu(String title) {
        setBackground(NoirTheme.PANEL);
        setOpaque(true);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(NoirTheme.GOLD, 1),
                BorderFactory.createEmptyBorder(7, 7, 7, 7)
        ));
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

    private void installOpeningAnimation() {
        addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                openingProgress = 0.0;
                openingStartedAt = System.nanoTime();
                openingTimer.restart();
                repaint();
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
                stopOpeningAnimation();
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent e) {
                stopOpeningAnimation();
            }
        });
    }

    private void updateOpeningAnimation() {
        if (!isShowing()) {
            stopOpeningAnimation();
            return;
        }

        double elapsed = (System.nanoTime() - openingStartedAt) / 1_000_000.0;
        double progress = Math.min(1.0, elapsed / OPEN_DURATION);
        openingProgress = 1.0 - Math.pow(1.0 - progress, 3);

        repaint();

        if (progress >= 1.0) {
            stopOpeningAnimation();
        }
    }

    private void stopOpeningAnimation() {
        openingTimer.stop();
        openingProgress = 1.0;
        repaint();
    }

    @Override
    protected boolean isPaintingOrigin() {
        return true;
    }

    @Override
    protected void paintChildren(Graphics graphics) {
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

    public void addAction(String title, MenuIcon icon, Runnable action) {
        JMenuItem item = new JMenuItem(title) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();

                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                    boolean selected = getModel().isArmed();

                    g2.setColor(selected ? NoirTheme.DARK_CRIMSON : NoirTheme.PANEL);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);

                    if (selected) {
                        g2.setColor(NoirTheme.GOLD);
                        g2.fillRoundRect(0, 6, 3, Math.max(0, getHeight() - 12), 3, 3);

                        g2.setPaint(new GradientPaint(
                                0, 0,
                                new Color(220, 180, 110, 30),
                                getWidth(), getHeight(),
                                new Color(220, 180, 110, 0)
                        ));

                        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                    }
                } finally {
                    g2.dispose();
                }

                super.paintComponent(graphics);
            }
        };

        item.setUI(new BasicMenuItemUI() {
            @Override
            protected void installDefaults() {
                super.installDefaults();
                selectionForeground = NoirTheme.TEXT;
                selectionBackground = NoirTheme.DARK_CRIMSON;
            }

            @Override
            protected void paintBackground(Graphics g, JMenuItem menuItem, Color backgroundColor) {
            }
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

        item.addActionListener(event -> {
            setVisible(false);

            if (action != null) {
                action.run();
            }
        });

        add(item);
    }

    public void addDivider() {
        JSeparator separator = new JSeparator() {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(NoirTheme.INNER_BORDER);
                g.drawLine(7, getHeight() / 2, getWidth() - 7, getHeight() / 2);
            }
        };

        separator.setPreferredSize(new Dimension(215, 9));
        separator.setMaximumSize(new Dimension(Integer.MAX_VALUE, 9));
        separator.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(separator);
    }

    private static final class ActionIcon implements Icon {

        private final MenuIcon type;

        private ActionIcon(MenuIcon type) {
            this.type = type;
        }

        @Override
        public int getIconWidth() {
            return 20;
        }

        @Override
        public int getIconHeight() {
            return 20;
        }

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g2 = (Graphics2D) graphics.create();

            try {
                g2.translate(x, y);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(NoirTheme.GOLD);
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

                if (type == null) {
                    return;
                }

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

    @Override
    public void removeNotify() {
        stopOpeningAnimation();
        super.removeNotify();
    }
}