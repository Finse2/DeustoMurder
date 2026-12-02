package ui.noir;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
public final class NoirToastManager {
    private static final int WIDTH = 320;
    private static final int HEIGHT = 82;
    private static final int MARGIN = 18;
    private static final int GAP = 10;
    private static final int MAX_TOASTS = 3;
    private static final int DURATION = 5000;
    private static final int ANIMATION_DURATION = 220;
    private final JLayeredPane layeredPane;
    private final List<ToastPanel> notifications =
            new ArrayList<>();
    public enum Type {
        INFO(NoirTheme.GOLD, "\u24D8"),
        SUCCESS(NoirTheme.SUCCESS, "\u2713"),
        WARNING(new Color(220, 170, 90), "!"),
        ERROR(NoirTheme.DANGER, "\u00D7"),
        TURN(NoirTheme.GOLD, "\u25B6"),
        EVIDENCE(new Color(101, 187, 135), "+"),
        ACHIEVEMENT(new Color(230, 189, 99), "\u2605");
        private final Color color;
        private final String symbol;
        Type(Color color, String symbol) {
            this.color = color;
            this.symbol = symbol;
        }
    }
    public NoirToastManager(JLayeredPane layeredPane) {
        this.layeredPane = layeredPane;
        layeredPane.addComponentListener(
                new ComponentAdapter() {
                    @Override
                    public void componentResized(ComponentEvent e) {
                        updatePositions();
                    }
                }
        );
    }
    public void show(
            Type type,
            String title,
            String message
    ) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(
                    () -> show(type, title, message)
            );
            return;
        }
        while (notifications.size() >= MAX_TOASTS) {
            ToastPanel oldest = notifications.get(0);
            removeToast(oldest);
        }
        ToastPanel toast = new ToastPanel(
                type,
                title,
                message
        );
        notifications.add(toast);
        layeredPane.add(
                toast,
                JLayeredPane.POPUP_LAYER,
                0
        );
        updatePositions();
        toast.start();
        layeredPane.repaint();
    }
    private void updatePositions() {
        int width = Math.max(
                1,
                Math.min(
                        WIDTH,
                        layeredPane.getWidth() - MARGIN * 2
                )
        );
        int x = Math.max(
                0,
                layeredPane.getWidth() - width - MARGIN
        );
        int y = MARGIN;
        for (int i = notifications.size() - 1; i >= 0; i--) {
            ToastPanel toast = notifications.get(i);
            toast.setBounds(
                    x,
                    y,
                    width,
                    HEIGHT
            );
            y += HEIGHT + GAP;
        }
        layeredPane.repaint();
    }
    private void removeToast(ToastPanel toast) {
        toast.stop();
        notifications.remove(toast);
        layeredPane.remove(toast);
        updatePositions();
        layeredPane.revalidate();
        layeredPane.repaint();
    }
    public void clear() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::clear);
            return;
        }
        for (ToastPanel toast : new ArrayList<>(notifications)) {
            removeToast(toast);
        }
    }
    private final class ToastPanel extends JPanel {
        private final Type type;
        private final Timer timer;
        private long createdAt;
        private long closingAt = -1;
        private float opacity = 0f;
        private float progress = 1f;
        private ToastPanel(
                Type type,
                String title,
                String message
        ) {
            this.type = type;
            setLayout(new BorderLayout(10, 0));
            setOpaque(false);
            setBorder(
                    BorderFactory.createEmptyBorder(
                            10, 12, 14, 10
                    )
            );
            JLabel icon = type == Type.SUCCESS ? new JLabel() {
                @Override protected void paintComponent(Graphics graphics) {
                    paintSuccessIcon(graphics, getWidth(), getHeight());
                }
            } : new JLabel(type.symbol, SwingConstants.CENTER);
            icon.setFont(new Font("Dialog", Font.BOLD, 24));
            icon.setForeground(type.color);
            icon.setPreferredSize(new Dimension(38, 38));
            add(icon, BorderLayout.WEST);
            JPanel content = new JPanel(
                    new BorderLayout(0, 4)
            );
            content.setOpaque(false);
            JLabel titleLabel = new JLabel(title);
            titleLabel.setFont(
                    new Font("Arial", Font.BOLD, 12)
            );
            titleLabel.setForeground(type.color);
            JTextArea messageLabel = new JTextArea(message);
            messageLabel.setFont(NoirTheme.BODY_FONT);
            messageLabel.setForeground(NoirTheme.TEXT);
            messageLabel.setOpaque(false);
            messageLabel.setEditable(false);
            messageLabel.setFocusable(false);
            messageLabel.setLineWrap(true);
            messageLabel.setWrapStyleWord(true);
            messageLabel.setBorder(null);
            content.add(titleLabel, BorderLayout.NORTH);
            content.add(messageLabel, BorderLayout.CENTER);
            add(content, BorderLayout.CENTER);
            JButton closeButton = new JButton("\u00D7");
            closeButton.setFont(
                    new Font("Arial", Font.PLAIN, 18)
            );
            closeButton.setForeground(
                    NoirTheme.SECONDARY_TEXT
            );
            closeButton.setContentAreaFilled(false);
            closeButton.setBorderPainted(false);
            closeButton.setFocusPainted(false);
            closeButton.setPreferredSize(
                    new Dimension(22, 24)
            );
            closeButton.setCursor(
                    Cursor.getPredefinedCursor(
                            Cursor.HAND_CURSOR
                    )
            );
            closeButton.setToolTipText(
                    "Dismiss notification"
            );
            closeButton.addActionListener(
                    event -> close()
            );
            JPanel closePanel = new JPanel(
                    new BorderLayout()
            );
            closePanel.setOpaque(false);
            closePanel.add(
                    closeButton,
                    BorderLayout.NORTH
            );
            add(closePanel, BorderLayout.EAST);
            timer = new Timer(
                    16,
                    event -> updateAnimation()
            );
        }
        private void start() {
            createdAt = System.currentTimeMillis();
            timer.start();
        }
        private void stop() {
            timer.stop();
        }
        private void close() {
            if (closingAt == -1) {
                closingAt = System.currentTimeMillis();
            }
        }
        private void updateAnimation() {
            long now = System.currentTimeMillis();
            long elapsed = now - createdAt;
            progress = Math.max(
                    0f,
                    1f - (float) elapsed / DURATION
            );
            if (closingAt == -1) {
                opacity = Math.min(
                        1f,
                        (float) elapsed / ANIMATION_DURATION
                );
                if (elapsed >= DURATION) {
                    close();
                }
            }
            if (closingAt != -1) {
                long closingElapsed = now - closingAt;
                opacity = Math.max(
                        0f,
                        1f - (float) closingElapsed
                                / ANIMATION_DURATION
                );
                if (opacity <= 0f) {
                    removeToast(this);
                    return;
                }
            }
            repaint();
        }
        @Override
        public void paint(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(
                    AlphaComposite.getInstance(
                            AlphaComposite.SRC_OVER,
                            opacity
                    )
            );
            super.paint(g2);
            g2.dispose();
        }
        private void paintSuccessIcon(Graphics graphics, int width, int height) {
            if (width <= 0 || height <= 0) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                double elapsed = createdAt == 0 ? 0 : Math.max(0, System.currentTimeMillis() - createdAt);
                double ring = Math.min(1, elapsed / 260.0);
                double tick = Math.max(0, Math.min(1, (elapsed - 180) / 480.0));
                double pulse = Math.max(0, Math.min(1, (elapsed - 660) / 300.0));
                double flash = elapsed >= 660 && elapsed < 960 ? Math.sin(Math.PI * pulse) : 0;
                double scale = Math.min(1, Math.min(width, height) / 38.0);
                g.translate(width / 2.0, height / 2.0);
                g.scale(scale, scale);
                Color c = type.color;
                g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 24 + (int)(35 * flash)));
                g.fillOval(-16, -16, 32, 32);
                g.setColor(c);
                g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new java.awt.geom.Arc2D.Double(-15, -15, 30, 30, 90, -360 * ring, java.awt.geom.Arc2D.OPEN));
                if (tick > 0) {
                    double first = Math.min(1, tick / .34);
                    double second = Math.max(0, (tick - .34) / .66);
                    java.awt.geom.Path2D path = new java.awt.geom.Path2D.Double();
                    path.moveTo(-8, 0);
                    path.lineTo(-8 + 5 * first, 5 * first);
                    if (second > 0) path.lineTo(-3 + 12 * second, 5 - 13 * second);
                    g.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.setColor(new Color((int)(c.getRed() + (255 - c.getRed()) * flash * .7),
                            (int)(c.getGreen() + (255 - c.getGreen()) * flash * .7),
                            (int)(c.getBlue() + (255 - c.getBlue()) * flash * .7)));
                    g.draw(path);
                }
            } finally { g.dispose(); }
        }
        private void paintCountdown(Graphics2D g2, int width, int height) {
            int x = 12, y = height - 11, trackWidth = width - 28;
            if (trackWidth <= 0 || y < 0) return;
            g2.setColor(NoirTheme.SURFACE);
            g2.fillRoundRect(x, y, trackWidth, 3, 3, 3);
            int remaining = Math.min(trackWidth, Math.max(0, Math.round(trackWidth * progress)));
            if (remaining == 0) return;
            Graphics2D bar = (Graphics2D) g2.create();
            try {
                bar.clip(new java.awt.geom.RoundRectangle2D.Float(x, y, remaining, 3, 3, 3));
                Color base = type.color;
                double pulse = progress < 0.2f
                        ? 0.5 + 0.5 * Math.sin((1 - progress) * 10 * Math.PI) : 0;
                double brightness = 0.28 + 0.22 * pulse;
                Color tip = new Color(
                        (int) (base.getRed() + (255 - base.getRed()) * brightness),
                        (int) (base.getGreen() + (255 - base.getGreen()) * brightness),
                        (int) (base.getBlue() + (255 - base.getBlue()) * brightness));
                bar.setPaint(new GradientPaint(x, y, base, x + remaining, y, tip));
                bar.fillRect(x, y, remaining, 3);
                int band = Math.min(20, remaining);
                int end = x + remaining;
                bar.setPaint(new GradientPaint(end - band, y, new Color(255, 255, 255, 0),
                        end, y, new Color(255, 255, 255, 100 + (int) (90 * pulse))));
                bar.fillRect(end - band, y, band, 3);
            } finally {
                bar.dispose();
            }
        }
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );
            int width = getWidth();
            int height = getHeight();
            g2.setColor(new Color(0, 0, 0, 80));
            g2.fillRoundRect(
                    3, 3,
                    width - 3,
                    height - 3,
                    12, 12
            );
            g2.setColor(NoirTheme.PANEL);
            g2.fillRoundRect(
                    0, 0,
                    width - 4,
                    height - 4,
                    10, 10
            );
            g2.setColor(type.color);
            g2.drawRoundRect(
                    0, 0,
                    width - 5,
                    height - 5,
                    10, 10
            );
            g2.fillRoundRect(
                    3, 12,
                    3, height - 28,
                    3, 3
            );
            paintCountdown(g2, width, height);
            g2.dispose();
        }
    }
}
