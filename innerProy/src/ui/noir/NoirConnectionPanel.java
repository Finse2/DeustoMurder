package ui.noir;

import javax.swing.*;
import java.awt.*;

/**
 * Represents the noir connection panel.
 * Extends <code>JPanel</code>.
 */
public final class NoirConnectionPanel extends JPanel {
    /** Green stored as <code>Color</code>. */
    private static final Color GREEN = new Color(101, 187, 135);
    /** Yellow stored as <code>Color</code>. */
    private static final Color YELLOW = new Color(223, 177, 93);
    /** Orange stored as <code>Color</code>. */
    private static final Color ORANGE = new Color(223, 134, 81);
    /** Red stored as <code>Color</code>. */
    private static final Color RED = new Color(212, 82, 88);
    /** Offline stored as <code>Color</code>. */
    private static final Color OFFLINE = new Color(130, 120, 120);
    /** Inactive bar stored as <code>Color</code>. */
    private static final Color INACTIVE_BAR = new Color(57, 44, 48);
    /** Ping stored as <code>long</code>. */
    private long ping = -1;
    /** Connected stored as <code>boolean</code>. */
    private boolean connected = false;
    /** Animated ping stored as <code>double</code>. */
    private double animatedPing = -1;
    /** Signal pulse ms stored as <code>int</code>. */
    private static final int SIGNAL_PULSE_MS = 480;
    /** Signal pulse started at stored as <code>long</code>. */
    private long signalPulseStartedAt;
    /** Title label stored as <code>JLabel</code>. */
    private final JLabel titleLabel;
    /** Status label stored as <code>JLabel</code>. */
    private final JLabel statusLabel;
    /** Ping label stored as <code>JLabel</code>. */
    private final JLabel pingLabel;
    /** Signal indicator stored as <code>SignalIndicator</code>. */
    private final SignalIndicator signalIndicator;
    /** Animation timer stored as <code>Timer</code>. */
    private final Timer animationTimer;

    /**
     * Creates a new <code>NoirConnectionPanel</code>.
     */
    public NoirConnectionPanel() {
        setLayout(new BorderLayout(8, 0));
        setBackground(NoirTheme.BACKGROUND);
        setPreferredSize(new Dimension(0, 62));
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, NoirTheme.BORDER),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));
        signalIndicator = new SignalIndicator();
        signalIndicator.setPreferredSize(new Dimension(30, 30));
        titleLabel = new JLabel("SERVER CONNECTION");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 10));
        titleLabel.setForeground(NoirTheme.GOLD);
        statusLabel = new JLabel("Offline");
        statusLabel.setFont(new Font("Arial", Font.PLAIN, 10));
        statusLabel.setForeground(OFFLINE);
        JPanel information = new JPanel();
        information.setOpaque(false);
        information.setLayout(new BoxLayout(information, BoxLayout.Y_AXIS));
        information.add(titleLabel);
        information.add(Box.createVerticalStrut(5));
        information.add(statusLabel);
        pingLabel = new JLabel("\u2014", SwingConstants.RIGHT);
        pingLabel.setFont(new Font("Georgia", Font.BOLD, 17));
        pingLabel.setForeground(OFFLINE);
        add(signalIndicator, BorderLayout.WEST);
        add(information, BorderLayout.CENTER);
        add(pingLabel, BorderLayout.EAST);
        animationTimer = new Timer(16, e -> animatePing());
        updateAppearance();
    }

    /**
     * Sets the ping.
     *
     * @param milliseconds milliseconds (<code>long</code>)
     */
    public void setPing(long milliseconds) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> setPing(milliseconds));
            return;
        }
        if (milliseconds < 0) {
            setDisconnected();
            return;
        }
        connected = true;
        ping = milliseconds;
        if (animatedPing < 0) { animatedPing = milliseconds; }
        signalPulseStartedAt = System.nanoTime();
        updateAppearance();
        animationTimer.start();
    }
    /**
     * Sets the disconnected.
     */
    public void setDisconnected() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::setDisconnected);
            return;
        }
        connected = false;
        ping = -1;
        animatedPing = -1;
        signalPulseStartedAt = 0;
        animationTimer.stop();
        updateAppearance();
    }
    /**
     * Sets the connecting.
     */
    public void setConnecting() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::setConnecting);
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
    /** TCP session is alive, but no current RTT sample is available. */
    public void setAwaitingPing(boolean supported) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> setAwaitingPing(supported));
            return;
        }
        setDisconnected();
        statusLabel.setText(supported ? "Measuring latency..." : "Connected / ping unavailable");
        statusLabel.setForeground(YELLOW);
        pingLabel.setForeground(YELLOW);
        setToolTipText(supported ? "Waiting for a server echo" : "The server does not support latency measurement");
    }

    /**
     * Performs the animate ping operation.
     */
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
        pingLabel.setText(Math.round(animatedPing) + " ms");
        signalIndicator.repaint();
        if (animatedPing == ping && getSignalPulseProgress() >= 1.0) { animationTimer.stop(); }
    }
    /**
     * Returns the signal pulse progress.
     *
     * @return the signal pulse progress
     */
    private double getSignalPulseProgress() {
        if (signalPulseStartedAt == 0) return 1.0;
        return Math.min(1.0, (System.nanoTime() - signalPulseStartedAt) / 1_000_000.0 / SIGNAL_PULSE_MS);
    }
    /**
     * Returns the pulsing bar color.
     *
     * @param base base (<code>Color</code>)
     * @param index index (<code>int</code>)
     * @return the pulsing bar color
     */
    private Color getPulsingBarColor(Color base, int index) {
        double t = getSignalPulseProgress();
        double local = (t - index * 0.12) / 0.55;
        double glow = local > 0 && local < 1 ? Math.sin(Math.PI * local) * 0.5 : 0;
        return new Color((int) Math.round(base.getRed() + (255 - base.getRed()) * glow),
                (int) Math.round(base.getGreen() + (255 - base.getGreen()) * glow),
                (int) Math.round(base.getBlue() + (255 - base.getBlue()) * glow));
    }
    /**
     * Updates the appearance.
     */
    private void updateAppearance() {
        Color color = getConnectionColor();
        pingLabel.setForeground(color);
        statusLabel.setForeground(color);
        statusLabel.setText(getConnectionStatus());
        pingLabel.setText(connected ? Math.round(animatedPing) + " ms" : "\u2014");
        setToolTipText(connected ? "Server latency: " + ping + " ms" : "No latency measurement available");
        signalIndicator.repaint();
        repaint();
    }
    /**
     * Returns the connection color.
     *
     * @return the connection color
     */
    private Color getConnectionColor() {
        if (!connected) { return OFFLINE; }
        if (ping < 60) { return GREEN; }
        if (ping < 150) { return YELLOW; }
        if (ping < 300) { return ORANGE; }
        return RED;
    }
    /**
     * Returns the connection status.
     *
     * @return the connection status
     */
    private String getConnectionStatus() {
        if (!connected) { return "Offline"; }
        if (ping < 60) { return "Stable connection"; }
        if (ping < 150) { return "Moderate latency"; }
        if (ping < 300) { return "High latency"; }
        return "Poor connection";
    }
    /**
     * Returns the signal bars.
     *
     * @return the signal bars
     */
    private int getSignalBars() {
        if (!connected) { return 0; }
        if (ping < 60) { return 4; }
        if (ping < 150) { return 3; }
        if (ping < 300) { return 2; }
        return 1;
    }
    /**
     * Represents the signal indicator.
     * Extends <code>JComponent</code>.
     */
    private final class SignalIndicator extends JComponent {
        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g2 = (Graphics2D) graphics.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int activeBars = getSignalBars();
                Color activeColor = getConnectionColor();
                int barWidth = 5;
                int gap = 2;
                int totalWidth = 4 * barWidth + 3 * gap;
                int startX = (getWidth() - totalWidth) / 2;
                int bottomY = getHeight() / 2 + 12;
                for (int i = 0; i < 4; i++) {
                    int barHeight = 7 + i * 6;
                    int x = startX + i * (barWidth + gap);
                    int y = bottomY - barHeight;
                    g2.setColor(i < activeBars ? getPulsingBarColor(activeColor, i) : INACTIVE_BAR);
                    g2.fillRoundRect(x, y, barWidth, barHeight, 3, 3);
                }
            } finally { g2.dispose(); }
        }
    }
    /**
     * Returns the ping.
     * Reads <code>ping</code>.
     *
     * @return the ping
     */
    public long getPing() { return ping; }
    /**
     * Reports whether connected applies.
     * Reads <code>connected</code>.
     *
     * @return whether connected applies
     */
    public boolean isConnected() { return connected; }
    /**
     * Removes the notify.
     */
    @Override public void removeNotify() {
        signalPulseStartedAt = 0;
        animationTimer.stop();
        if (connected) {
            animatedPing = ping;
            updateAppearance();
        }
        super.removeNotify();
    }
}
