package ui.noir;
import javax.swing.*;
import java.awt.*;
public final class NoirConnectionPanel extends JPanel {
    private static final Color GREEN =
            new Color(101, 187, 135);
    private static final Color YELLOW =
            new Color(223, 177, 93);
    private static final Color ORANGE =
            new Color(223, 134, 81);
    private static final Color RED =
            new Color(212, 82, 88);
    private static final Color OFFLINE =
            new Color(130, 120, 120);
    private static final Color INACTIVE_BAR =
            new Color(57, 44, 48);
    private long ping = -1;
    private boolean connected = false;
    private double animatedPing = -1;
    private static final int SIGNAL_PULSE_MS = 480;
    private long signalPulseStartedAt;
    private final JLabel titleLabel;
    private final JLabel statusLabel;
    private final JLabel pingLabel;
    private final SignalIndicator signalIndicator;
    private final Timer animationTimer;
    public NoirConnectionPanel() {
        setLayout(new BorderLayout(8, 0));
        setBackground(NoirTheme.BACKGROUND);
        setPreferredSize(new Dimension(0, 62));
        setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(
                                1, 0, 0, 0,
                                NoirTheme.BORDER
                        ),
                        BorderFactory.createEmptyBorder(
                                10, 10, 10, 10
                        )
                )
        );
        signalIndicator = new SignalIndicator();
        signalIndicator.setPreferredSize(
                new Dimension(30, 30)
        );
        titleLabel = new JLabel("SERVER CONNECTION");
        titleLabel.setFont(
                new Font("Arial", Font.BOLD, 10)
        );
        titleLabel.setForeground(NoirTheme.GOLD);
        statusLabel = new JLabel("Offline");
        statusLabel.setFont(
                new Font("Arial", Font.PLAIN, 10)
        );
        statusLabel.setForeground(OFFLINE);
        JPanel information = new JPanel();
        information.setOpaque(false);
        information.setLayout(
                new BoxLayout(
                        information,
                        BoxLayout.Y_AXIS
                )
        );
        information.add(titleLabel);
        information.add(
                Box.createVerticalStrut(5)
        );
        information.add(statusLabel);
        pingLabel = new JLabel(
                "\u2014",
                SwingConstants.RIGHT
        );
        pingLabel.setFont(
                new Font("Georgia", Font.BOLD, 17)
        );
        pingLabel.setForeground(OFFLINE);
        add(signalIndicator, BorderLayout.WEST);
        add(information, BorderLayout.CENTER);
        add(pingLabel, BorderLayout.EAST);
        animationTimer = new Timer(
                16,
                e -> animatePing()
        );
        updateAppearance();
    }
    public void setPing(long milliseconds) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(
                    () -> setPing(milliseconds)
            );
            return;
        }
        if (milliseconds < 0) {
            setDisconnected();
            return;
        }
        connected = true;
        ping = milliseconds;
        if (animatedPing < 0) {
            animatedPing = milliseconds;
        }
        signalPulseStartedAt = System.nanoTime();
        updateAppearance();
        animationTimer.start();
    }
    public void setDisconnected() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(
                    this::setDisconnected
            );
            return;
        }
        connected = false;
        ping = -1;
        animatedPing = -1;
        signalPulseStartedAt = 0;
        animationTimer.stop();
        updateAppearance();
    }
    public void setConnecting() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(
                    this::setConnecting
            );
            return;
        }
        connected = false;
        ping = -1;
        animatedPing = -1;
        signalPulseStartedAt = 0;
        animationTimer.stop();
        updateAppearance();
        statusLabel.setText("Connecting...");
        statusLabel.setForeground(YELLOW);
        pingLabel.setForeground(YELLOW);
    }
    private void animatePing() {
        if (!connected) {
            animationTimer.stop();
            return;
        }
        double difference = ping - animatedPing;
        if (Math.abs(difference) < 0.5) {
            animatedPing = ping;
        } else {
            animatedPing += difference * 0.15;
        }
        pingLabel.setText(
                Math.round(animatedPing) + " ms"
        );
        signalIndicator.repaint();
        if (animatedPing == ping && getSignalPulseProgress() >= 1.0) {
            animationTimer.stop();
        }
    }
    private double getSignalPulseProgress() {
        if (signalPulseStartedAt == 0) return 1.0;
        return Math.min(1.0, (System.nanoTime() - signalPulseStartedAt)
                / 1_000_000.0 / SIGNAL_PULSE_MS);
    }
    private Color getPulsingBarColor(Color base, int index) {
        double t = getSignalPulseProgress();
        double local = (t - index * 0.12) / 0.55;
        double glow = local > 0 && local < 1 ? Math.sin(Math.PI * local) * 0.5 : 0;
        return new Color(
                (int) Math.round(base.getRed() + (255 - base.getRed()) * glow),
                (int) Math.round(base.getGreen() + (255 - base.getGreen()) * glow),
                (int) Math.round(base.getBlue() + (255 - base.getBlue()) * glow));
    }
    private void updateAppearance() {
        Color color = getConnectionColor();
        pingLabel.setForeground(color);
        statusLabel.setForeground(color);
        statusLabel.setText(
                getConnectionStatus()
        );
        pingLabel.setText(
                connected
                        ? Math.round(animatedPing) + " ms"
                        : "\u2014"
        );
        setToolTipText(
                connected
                        ? "Server latency: " + ping + " ms"
                        : "No latency measurement available"
        );
        signalIndicator.repaint();
        repaint();
    }
    private Color getConnectionColor() {
        if (!connected) {
            return OFFLINE;
        }
        if (ping < 60) {
            return GREEN;
        }
        if (ping < 150) {
            return YELLOW;
        }
        if (ping < 300) {
            return ORANGE;
        }
        return RED;
    }
    private String getConnectionStatus() {
        if (!connected) {
            return "Offline";
        }
        if (ping < 60) {
            return "Stable connection";
        }
        if (ping < 150) {
            return "Moderate latency";
        }
        if (ping < 300) {
            return "High latency";
        }
        return "Poor connection";
    }
    private int getSignalBars() {
        if (!connected) {
            return 0;
        }
        if (ping < 60) {
            return 4;
        }
        if (ping < 150) {
            return 3;
        }
        if (ping < 300) {
            return 2;
        }
        return 1;
    }
    private final class SignalIndicator extends JComponent {
        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g2 =
                    (Graphics2D) graphics.create();
            try {
                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );
                int activeBars = getSignalBars();
                Color activeColor =
                        getConnectionColor();
                int barWidth = 5;
                int gap = 2;
                int totalWidth =
                        4 * barWidth + 3 * gap;
                int startX =
                        (getWidth() - totalWidth) / 2;
                int bottomY =
                        getHeight() / 2 + 12;
                for (int i = 0; i < 4; i++) {
                    int barHeight = 7 + i * 6;
                    int x = startX
                            + i * (barWidth + gap);
                    int y = bottomY - barHeight;
                    g2.setColor(
                            i < activeBars
                                    ? getPulsingBarColor(activeColor, i)
                                    : INACTIVE_BAR
                    );
                    g2.fillRoundRect(
                            x,
                            y,
                            barWidth,
                            barHeight,
                            3, 3
                    );
                }
            } finally {
                g2.dispose();
            }
        }
    }
    public long getPing() {
        return ping;
    }
    public boolean isConnected() {
        return connected;
    }
    @Override
    public void removeNotify() {
        signalPulseStartedAt = 0;
        animationTimer.stop();
        if (connected) {
            animatedPing = ping;
            updateAppearance();
        }
        super.removeNotify();
    }
}
