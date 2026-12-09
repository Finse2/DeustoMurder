package ui.noir;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.Random;

/** Cinematic, indeterminate loading screen for the lobby-to-match transition. */
public final class MatchLoadingScreen extends JWindow {
    /** Fade in ms stored as <code>int</code>. */
    private static final int FADE_IN_MS = 380;
    /** Min display ms stored as <code>int</code>. */
    private static final int MIN_DISPLAY_MS = 3500;
    /** Ready hold ms stored as <code>int</code>. */
    private static final int READY_HOLD_MS = 850;
    /** Fade out ms stored as <code>int</code>. */
    private static final int FADE_OUT_MS = 550;
    /** Opened at stored as <code>long</code>. */
    private long openedAt;
    /** Last tick stored as <code>long</code>. */
    private long lastTick;
    /** Animation nanos stored as <code>long</code>. */
    private long animationNanos;
    /** Panel stored as <code>LoadingPanel</code>. */
    private final LoadingPanel panel = new LoadingPanel();
    /** Animation stored as <code>Timer</code>. */
    private final Timer animation = ui.settings.AnimationFrameRate.timer(e -> animate());
    /** Ready at stored as <code>long</code>. */
    private long readyAt = -1;
    /** Finished at stored as <code>long</code>. */
    private long finishedAt = -1;
    /** Fade started at stored as <code>long</code>. */
    private long fadeStartedAt = -1;
    /** Translucent stored as <code>boolean</code>. */
    private boolean translucent;

    /**
     * Creates a new <code>MatchLoadingScreen</code>.
     *
     * @param reference reference (<code>Window</code>)
     */
    public MatchLoadingScreen(Window reference) {
        super(reference.getGraphicsConfiguration());
        setFocusableWindowState(false);
        setAutoRequestFocus(false);
        setBackground(NoirTheme.BACKGROUND);
        setContentPane(panel);
        setBounds(reference.getBounds());
        translucent = getGraphicsConfiguration().getDevice().isWindowTranslucencySupported(
                GraphicsDevice.WindowTranslucency.TRANSLUCENT);
        setAlwaysOnTop(true);
    }

    /**
     * Opens the value or state handled by this method.
     */
    public void open() {
        openedAt = System.nanoTime();
        lastTick = openedAt;
        animationNanos = 0;
        setVisible(true);
        animation.start();
    }

    /**
     * Finishes the value or state handled by this method.
     */
    public void finish() {
        if (readyAt >= 0) return;
        readyAt = animationNanos;
        panel.repaint();
    }

    /**
     * Performs the animate operation.
     */
    private void animate() {
        long now = System.nanoTime();
        animationNanos += Math.min(40_000_000L, Math.max(0L, now - lastTick));
        lastTick = now;
        if (readyAt >= 0 && finishedAt < 0 && elapsed(0) >= MIN_DISPLAY_MS) {
            finishedAt = animationNanos;
        }
        if (finishedAt >= 0 && fadeStartedAt < 0 && elapsed(finishedAt) >= READY_HOLD_MS) {
            fadeStartedAt = animationNanos;
        }
        if (fadeStartedAt >= 0) {
            float progress = ease(Math.min(1f, elapsed(fadeStartedAt) / FADE_OUT_MS));
            if (progress >= 1f) {
                dispose();
                return;
            }
            if (translucent) {
                try {
                    setOpacity(1f - progress);
                } catch (UnsupportedOperationException | IllegalComponentStateException ex) {
                    translucent = false;
                }
            }
        }
        panel.repaint();
    }

    /**
     * Returns the result of the ease operation.
     *
     * @param t t (<code>float</code>)
     * @return the resulting <code>float</code> value
     */
    private static float ease(float t) {
        return t * t * (3f - 2f * t);
    }

    /**
     * Returns the result of the elapsed operation.
     *
     * @param since since (<code>long</code>)
     * @return the resulting <code>float</code> value
     */
    private float elapsed(long since) {
        return (animationNanos - since) / 1_000_000f;
    }

    /**
     * Performs the dispose operation.
     */
    @Override public void dispose() {
        animation.stop();
        super.dispose();
    }

    /**
     * Represents the loading panel.
     * Extends <code>JPanel</code>.
     */
    private final class LoadingPanel extends JPanel {
        /** Particles stored as <code>float[][]</code>. */
        private final float[][] particles = new float[64][4];

        /**
         * Creates a new <code>LoadingPanel</code>.
         */
        LoadingPanel() {
            setOpaque(true);
            setBackground(NoirTheme.BACKGROUND);
            setDoubleBuffered(true);
            Random random = new Random(2026);
            for (float[] p : particles) {
                p[0] = random.nextFloat();
                p[1] = random.nextFloat();
                p[2] = 0.6f + random.nextFloat() * 1.7f;
                p[3] = random.nextFloat() * 6.28f;
            }
        }

        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) { g.dispose(); return; }
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            float time = openedAt == 0 ? 0f : elapsed(0) / 1000f;
            g.setPaint(new RadialGradientPaint(new Point2D.Float(w / 2f, h * 0.43f),
                    Math.max(w, h) * 0.70f, new float[]{0f, .43f, 1f},
                    new Color[]{new Color(61, 30, 36), NoirTheme.PANEL, NoirTheme.BACKGROUND}));
            g.fillRect(0, 0, w, h);

            for (float[] p : particles) {
                float y = ((p[1] - time * .018f + 100f) % 1f) * h;
                int alpha = 18 + (int)(28 * (1 + Math.sin(time + p[3])));
                g.setColor(new Color(183, 154, 116, alpha));
                g.fill(new Ellipse2D.Float(p[0] * w, y, p[2], p[2]));
            }
            float scale = Math.min(w / 1100f, h / 660f);
            g.translate(w / 2.0, h / 2.0);
            g.scale(scale, scale);
            g.setColor(new Color(183, 154, 116, 100));
            g.setStroke(new BasicStroke(1f));
            g.draw(new RoundRectangle2D.Double(-460, -282, 920, 564, 8, 8));
            g.setColor(NoirTheme.INNER_BORDER);
            g.draw(new RoundRectangle2D.Double(-450, -272, 900, 544, 6, 6));
            label(g, "D E U S T O   M U R D E R", NoirTheme.GOLD,
                    NoirTheme.SUBTITLE_FONT.deriveFont(Font.BOLD, 15f), -235);
            label(g, "C O N F I D E N T I A L   I N V E S T I G A T I O N", NoirTheme.SECONDARY_TEXT,
                    NoirTheme.SUBTITLE_FONT.deriveFont(11f), -209);

            drawMagnifier(g, time);
            label(g, finishedAt < 0 ? "Opening the case" : "The investigation begins",
                    NoirTheme.TEXT, NoirTheme.TITLE_FONT.deriveFont(Font.PLAIN, 36f), 38);
            label(g, finishedAt < 0 ? (time < 1.15f ? "Preparing your investigation..." : "Stand by, Detective...") : "Case file ready",
                    NoirTheme.SECONDARY_TEXT, NoirTheme.BODY_FONT.deriveFont(15f), 70);

            Shape track = new RoundRectangle2D.Double(-175, 101, 350, 5, 5, 5);
            g.setColor(NoirTheme.INNER_BORDER);
            g.fill(track);
            Graphics2D bar = (Graphics2D) g.create();
            bar.clip(track);
            if (finishedAt >= 0) {
                bar.setColor(NoirTheme.GOLD);
                bar.fill(track);
            } else {
                float x = -270 + (time * 220f % 440f);
                bar.setPaint(new GradientPaint(x, 101, NoirTheme.DARK_CRIMSON,
                        x + 100, 101, NoirTheme.GOLD));
                bar.fill(new RoundRectangle2D.Float(x, 101, 100, 5, 5, 5));
            }
            bar.dispose();
            label(g, finishedAt < 0 ? "LOADING CASE FILE" : "CASE FILE READY", NoirTheme.GOLD,
                    NoirTheme.SUBTITLE_FONT.deriveFont(Font.BOLD, 11f), 130);
            drawEvidenceSeal(g, time);
            label(g, "EVERYONE IS A SUSPECT", NoirTheme.SECONDARY_TEXT,
                    NoirTheme.SUBTITLE_FONT.deriveFont(12f), 232);
            g.dispose();

            Graphics2D fade = (Graphics2D) graphics.create();
            float alpha = 1f - ease(Math.min(1f, openedAt == 0 ? 0f : elapsed(0) / FADE_IN_MS));
            if (fadeStartedAt >= 0 && !translucent) {
                alpha = ease(Math.min(1f, elapsed(fadeStartedAt) / FADE_OUT_MS));
            }
            if (alpha > 0) {
                fade.setColor(new Color(0f, 0f, 0f, alpha));
                fade.fillRect(0, 0, w, h);
            }
            fade.dispose();
        }

        /**
         * Draws the magnifier.
         *
         * @param g graphics context used for rendering
         * @param time time (<code>float</code>)
         */
        private void drawMagnifier(Graphics2D g, float time) {
            Graphics2D icon = (Graphics2D) g.create();
            icon.translate(0, -89);
            icon.setColor(new Color(183, 154, 116, 38));
            icon.setStroke(new BasicStroke(1f));
            icon.draw(new Ellipse2D.Double(-66, -66, 132, 132));
            icon.draw(new Ellipse2D.Double(-57, -57, 114, 114));
            icon.setColor(NoirTheme.GOLD);
            icon.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            icon.draw(new Arc2D.Double(-66, -66, 132, 132, -time * 90, 68, Arc2D.OPEN));
            Graphics2D radar = (Graphics2D) icon.create();
            radar.rotate(-time * 1.9);
            for (int i = 0; i < 36; i++) {
                double angle = i * Math.PI / 18;
                double inner = i % 3 == 0 ? 72 : 76;
                radar.setColor(new Color(183, 154, 116, i % 3 == 0 ? 120 : 44));
                radar.setStroke(new BasicStroke(1f));
                radar.draw(new Line2D.Double(Math.cos(angle) * inner, Math.sin(angle) * inner,
                        Math.cos(angle) * 80, Math.sin(angle) * 80));
            }
            for (int i = 0; i < 20; i++) {
                radar.setColor(new Color(183, 154, 116, 2 + i * 2));
                radar.fill(new Arc2D.Double(-56, -56, 112, 112, 40 + i * 3, 3, Arc2D.PIE));
            }
            radar.dispose();
            icon.rotate(Math.sin(time * 1.7) * .10);
            icon.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            icon.draw(new Ellipse2D.Double(-26, -32, 54, 54));
            icon.draw(new Line2D.Double(20, 14, 43, 37));
            Graphics2D scan = (Graphics2D) icon.create();
            scan.clip(new Ellipse2D.Double(-24, -30, 50, 50));
            float y = -30 + (time * 34 % 50);
            scan.setPaint(new GradientPaint(0, y - 11, new Color(183, 154, 116, 0),
                    0, y, new Color(241, 229, 207, 135)));
            scan.fill(new Rectangle2D.Float(-25, y - 11, 52, 11));
            scan.setColor(new Color(241, 229, 207, 145));
            scan.setStroke(new BasicStroke(1f));
            scan.draw(new Line2D.Float(-25, y, 27, y));
            scan.dispose();
            icon.setColor(new Color(241, 229, 207, 100));
            icon.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            icon.draw(new Arc2D.Double(-20, -26, 42, 42, 92, 75, Arc2D.OPEN));
            icon.dispose();
        }

        /**
         * Draws the evidence seal.
         *
         * @param g graphics context used for rendering
         * @param time time (<code>float</code>)
         */
        private void drawEvidenceSeal(Graphics2D g, float time) {
            Graphics2D seal = (Graphics2D) g.create();
            seal.translate(0, 176);
            if (finishedAt < 0) {
                // Decorative file indicators, not a measure of network progress.
                for (int i = 0; i < 3; i++) {
                    float glow = (float) (.35 + .35 * Math.sin(time * 4 - i * 1.15));
                    seal.setColor(new Color(183, 154, 116, 38 + (int)(glow * 120)));
                    int x = -46 + i * 36;
                    seal.drawRoundRect(x, -12, 20, 25, 3, 3);
                    for (int j = 0; j < 3; j++) seal.drawLine(x + 4, -5 + j * 5, x + 15, -5 + j * 5);
                }
            } else {
                float p = Math.min(1f, elapsed(finishedAt) / 260f);
                float eased = 1f - (float)Math.pow(1f - p, 3);
                seal.setComposite(AlphaComposite.SrcOver.derive(eased));
                seal.rotate(Math.toRadians(-7));
                float size = 1f + .38f * (1f - eased);
                seal.scale(size, size);
                seal.setColor(new Color(101, 187, 135, 32));
                seal.fillRoundRect(-100, -16, 200, 32, 5, 5);
                seal.setColor(NoirTheme.SUCCESS);
                seal.setStroke(new BasicStroke(1.6f));
                seal.drawRoundRect(-100, -16, 200, 32, 5, 5);
                label(seal, "CASE OPENED", NoirTheme.SUCCESS,
                        NoirTheme.SUBTITLE_FONT.deriveFont(Font.BOLD, 15f), 5);
            }
            seal.dispose();
        }

        /**
         * Performs the label operation.
         *
         * @param g graphics context used for rendering
         * @param text text (<code>String</code>)
         * @param color color (<code>Color</code>)
         * @param font font (<code>Font</code>)
         * @param y y (<code>int</code>)
         */
        private void label(Graphics2D g, String text, Color color, Font font, int y) {
            g.setColor(color);
            g.setFont(font);
            g.drawString(text, -g.getFontMetrics().stringWidth(text) / 2f, y);
        }
    }
}
