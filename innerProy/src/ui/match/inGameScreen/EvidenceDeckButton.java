// En esta clase ha colaborado ChatGPT.
package ui.match.inGameScreen;

import game.cosmetics.Cosmetics;

import javax.swing.JButton;
import javax.swing.Timer;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/**
 * Compact face-down deck used to unfold the public evidence stack.
 * The component stores only the public card count, never any card identities.
 * Standard JButton actions are retained for mouse and keyboard interaction.
 */
public final class EvidenceDeckButton extends JButton {

    private static final long serialVersionUID = 1L;

    private static final int WIDTH = 155;
    private static final int HEIGHT = 44;
    private static final int FRAME_INTERVAL_MS = 16;
    private static final long TRANSITION_NS = 180_000_000L;

    private static final Color GOLD = new Color(211, 176, 115);
    private static final Color LIGHT_GOLD = new Color(249, 220, 167);
    private static final Color BURGUNDY = new Color(102, 45, 61);
    private static final Color DARK_BURGUNDY = new Color(38, 23, 34);
    private static final Color SHADOW = new Color(0, 0, 0, 105);
    private static final Font MONOGRAM = new Font("Georgia", Font.BOLD, 32);
    private static final Font BADGE_FONT = new Font("SansSerif", Font.BOLD, 11);

    // Rasterize the decorative back once. Frames only transform the cached image.
    private static final BufferedImage CARD_BACK = createCardBack();

    /** Shared, immutable-by-convention artwork for the evidence archive. */
    static BufferedImage cardBackImage() {
        return Cosmetics.backOr(CARD_BACK);
    }

    private final Timer animationTimer;

    private int clueCount = -1;
    private double openness;
    private double fromOpenness;
    private double targetOpenness;
    private double compression;
    private double fromCompression;
    private double targetCompression;
    private long transitionStart;

    public EvidenceDeckButton() {
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setFocusable(true);
        setBorder(null);
        setMargin(new Insets(0, 0, 0, 0));
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setMinimumSize(new Dimension(95, HEIGHT));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setName("publicEvidenceDeck");

        getAccessibleContext().setAccessibleName("Public evidence deck");
        getAccessibleContext().setAccessibleDescription(
                "Unfold or fold the public evidence stack.");

        animationTimer = new Timer(FRAME_INTERVAL_MS, event -> updateAnimation());
        animationTimer.setCoalesce(true);

        // A button model handles rollover, press, release and selected state.
        // No separate mouse-click implementation is needed.
        getModel().addChangeListener(event -> retargetAnimation());

        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent event) {
                retargetAnimation();
                repaint();
            }

            @Override
            public void focusLost(FocusEvent event) {
                retargetAnimation();
                repaint();
            }
        });

        addPropertyChangeListener("enabled", event -> {
            setCursor(isEnabled()
                    ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                    : Cursor.getDefaultCursor());
            retargetAnimation();
            repaint();
        });
    }

    /**
     * Updates the exact number of public clues, including an empty archive.
     * The owner invokes this on the Swing event dispatch thread.
     *
     * @param count nonnegative number of public cards
     */
    public void setClueCount(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("Negative evidence count");
        }

        clueCount = count;
        getAccessibleContext().setAccessibleDescription(
                count + " public cards. Unfold or fold the evidence stack.");
        repaint();
    }

    /**
     * Changes the animation destination without jumping from an unfinished frame.
     * The selected state keeps the deck open while the evidence stack is unfolded.
     */
    private void retargetAnimation() {
        double nextOpen = isEnabled()
                && (getModel().isRollover() || isSelected() || hasFocus())
                ? 1.0 : 0.0;
        double nextPress = isEnabled()
                && getModel().isArmed() && getModel().isPressed()
                ? 1.0 : 0.0;

        if (nextOpen == targetOpenness && nextPress == targetCompression) {
            return;
        }

        if (animationTimer.isRunning()) {
            interpolate(System.nanoTime());
        }

        fromOpenness = openness;
        fromCompression = compression;
        targetOpenness = nextOpen;
        targetCompression = nextPress;
        transitionStart = System.nanoTime();

        if (isShowing()) {
            animationTimer.start();
        } else {
            openness = targetOpenness;
            compression = targetCompression;
            animationTimer.stop();
        }

        repaint();
    }

    private boolean interpolate(long now) {
        double progress = clamp((now - transitionStart) / (double) TRANSITION_NS);
        double eased = progress * progress * (3.0 - 2.0 * progress);

        openness = mix(fromOpenness, targetOpenness, eased);
        compression = mix(fromCompression, targetCompression, eased);
        return progress >= 1.0;
    }

    private void updateAnimation() {
        if (!isShowing()) {
            animationTimer.stop();
            openness = targetOpenness;
            compression = targetCompression;
            return;
        }

        if (interpolate(System.nanoTime())) {
            animationTimer.stop();
        }

        repaint();
    }

    @Override
    public void removeNotify() {
        animationTimer.stop();
        openness = targetOpenness;
        compression = targetCompression;
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }

        Graphics2D g = (Graphics2D) graphics.create();

        try {
            enableQuality(g);

            // Keep the entire deck and counter visible in a narrow header.
            double scale = Math.min(getWidth() / (double) WIDTH,
                    getHeight() / (double) HEIGHT);
            g.translate((getWidth() - WIDTH * scale) / 2.0,
                    (getHeight() - HEIGHT * scale) / 2.0);
            g.scale(scale, scale);

            if (!isEnabled()) {
                g.setComposite(AlphaComposite.SrcOver.derive(0.42f));
            }

            paintFocus(g);
            paintTableShadow(g);
            paintDeck(g);
            paintCount(g);
        } finally {
            g.dispose();
        }
    }

    private void paintFocus(Graphics2D g) {
        if (!hasFocus() || !isEnabled()) {
            return;
        }

        g.setColor(GOLD);
        g.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND, 10f, new float[]{2f, 3f}, 0f));
        g.draw(new RoundRectangle2D.Double(2, 2, WIDTH - 4, HEIGHT - 4, 9, 9));
    }

    private void paintTableShadow(Graphics2D g) {
        double width = 61 + openness * 13;
        g.setPaint(new RadialGradientPaint(
                new Point2D.Double(65, 34),
                (float) (width / 2),
                new float[]{0f, 1f},
                new Color[]{SHADOW, new Color(0, 0, 0, 0)}));
        g.fill(new Ellipse2D.Double(65 - width / 2, 28, width, 14));
    }

    private void paintDeck(Graphics2D g) {
        int visibleCards = clueCount < 0 ? 3 : Math.min(3, clueCount);
        if (visibleCards == 0) {
            paintEmptySlot(g);
            return;
        }

        double centerX = 65;
        double centerY = 22 - openness * 1.5 + compression * 2;
        double spacing = 6 + openness * 8;
        double angle = 8 + openness * 14;

        if (visibleCards >= 2) {
            paintSingleCard(g, centerX - spacing, centerY + 1, -angle);
        }

        if (visibleCards == 3) {
            paintSingleCard(g, centerX + spacing, centerY + 1, angle);
        }

        // Paint the top card last to preserve the physical stacking order.
        double topX = visibleCards == 2 ? centerX + spacing * 0.55 : centerX;
        paintSingleCard(g, topX, centerY - 1.2, 0);
    }

    private void paintSingleCard(Graphics2D graphics, double x, double y,
                                 double angle) {
        Graphics2D g = (Graphics2D) graphics.create();

        try {
            g.translate(x, y);
            g.rotate(Math.toRadians(angle));
            double scale = 0.94 + openness * 0.04 - compression * 0.07;
            g.scale(scale, scale);

            g.setColor(SHADOW);
            g.fill(new RoundRectangle2D.Double(-11, -14, 24, 33, 4, 4));
            g.drawImage(cardBackImage(), -12, -16, 24, 33, null);

            // A subtle highlight on the active deck follows the same easing.
            if (openness > 0) {
                g.setColor(new Color(249, 220, 167,
                        (int) (openness * 100)));
                g.setStroke(new BasicStroke(0.7f));
                g.draw(new RoundRectangle2D.Double(-11.5, -15.5, 23, 32, 3, 3));
            }
        } finally {
            g.dispose();
        }
    }

    private void paintEmptySlot(Graphics2D g) {
        g.setColor(new Color(211, 176, 115, 100));
        g.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND, 10f, new float[]{2f, 2f}, 0f));
        g.draw(new RoundRectangle2D.Double(53, 6, 24, 32, 4, 4));
    }

    private void paintCount(Graphics2D g) {
        String label = clueCount < 0 ? "\u2013" : Integer.toString(clueCount);
        g.setFont(BADGE_FONT);
        FontMetrics metrics = g.getFontMetrics();

        int width = Math.max(22, metrics.stringWidth(label) + 10);
        int x = 119 - width / 2;
        int y = 11;

        g.setPaint(new GradientPaint(x, y, new Color(75, 43, 42),
                x, y + 22, new Color(33, 24, 27)));
        g.fillRoundRect(x, y, width, 22, 12, 12);
        g.setColor(isSelected() ? LIGHT_GOLD : GOLD);
        g.setStroke(new BasicStroke(0.9f));
        g.drawRoundRect(x, y, width, 22, 12, 12);
        g.drawString(label, x + (width - metrics.stringWidth(label)) / 2f,
                y + (22 - metrics.getHeight()) / 2f + metrics.getAscent());
    }

    /**
     * Creates a decorative card back consistent with EvidenceFlightOverlay.
     * No game assets or private card data are required.
     */
    private static BufferedImage createCardBack() {
        BufferedImage image = new BufferedImage(200, 280, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();

        try {
            enableQuality(g);
            g.scale(2, 2);

            Shape outline = new RoundRectangle2D.Double(1, 1, 98, 138, 10, 10);
            g.setPaint(new GradientPaint(0, 0, BURGUNDY,
                    100, 140, DARK_BURGUNDY));
            g.fill(outline);

            // A clipped diamond pattern adds texture without painting outside the card.
            Shape oldClip = g.getClip();
            g.clip(outline);
            g.setColor(new Color(211, 176, 115, 30));
            g.setStroke(new BasicStroke(0.8f));

            for (int x = -140; x < 150; x += 13) {
                g.drawLine(x, 0, x + 140, 140);
                g.drawLine(x, 0, x - 140, 140);
            }

            g.setClip(oldClip);
            g.setColor(GOLD);
            g.setStroke(new BasicStroke(2f));
            g.draw(outline);
            g.setStroke(new BasicStroke(0.9f));
            g.draw(new RoundRectangle2D.Double(7, 7, 86, 126, 6, 6));
            g.draw(new RoundRectangle2D.Double(11, 11, 78, 118, 4, 4));

            Path2D diamond = new Path2D.Double();
            diamond.moveTo(50, 20);
            diamond.lineTo(85, 70);
            diamond.lineTo(50, 120);
            diamond.lineTo(15, 70);
            diamond.closePath();
            g.setColor(new Color(43, 24, 34, 235));
            g.fill(diamond);
            g.setColor(GOLD);
            g.draw(diamond);

            g.setFont(MONOGRAM);
            FontMetrics metrics = g.getFontMetrics();
            g.drawString("DM", (100 - metrics.stringWidth("DM")) / 2f,
                    70 + (metrics.getAscent() - metrics.getDescent()) / 2f);

            paintCorner(g, 15, 15);
            paintCorner(g, 85, 15);
            paintCorner(g, 15, 125);
            paintCorner(g, 85, 125);
        } finally {
            g.dispose();
        }

        return image;
    }

    private static void paintCorner(Graphics2D g, int x, int y) {
        Path2D corner = new Path2D.Double();
        corner.moveTo(x, y - 3);
        corner.lineTo(x + 3, y);
        corner.lineTo(x, y + 3);
        corner.lineTo(x - 3, y);
        corner.closePath();
        g.fill(corner);
    }

    private static void enableQuality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private static double mix(double start, double end, double progress) {
        return start + (end - start) * progress;
    }
}
