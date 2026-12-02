package ui.noir;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.Random;

/** Cinematic, indeterminate loading screen for the lobby-to-match transition. */
public final class MatchLoadingScreen extends JWindow {
    private static final int FADE_IN_MS = 180;
    private static final int FADE_OUT_MS = 220;
    private final long openedAt = System.nanoTime();
    private final LoadingPanel panel = new LoadingPanel();
    private final Timer animation = new Timer(16, e -> animate());
    private long finishedAt = -1;
    private boolean translucent;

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

    public void open() {
        setVisible(true);
        animation.start();
    }

    public void finish() {
        if (finishedAt >= 0) return;
        finishedAt = System.nanoTime();
        panel.repaint();
    }

    private void animate() {
        if (finishedAt >= 0) {
            float progress = Math.min(1f, elapsed(finishedAt) / FADE_OUT_MS);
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

    private static float elapsed(long since) {
        return (System.nanoTime() - since) / 1_000_000f;
    }

    @Override public void dispose() {
        animation.stop();
        super.dispose();
    }

    private final class LoadingPanel extends JPanel {
        private final float[][] particles = new float[64][4];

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

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) { g.dispose(); return; }
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            float time = elapsed(openedAt) / 1000f;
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
            label(g, finishedAt < 0 ? "Preparing your investigation..." : "Case file ready",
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
            label(g, "EVERYONE IS A SUSPECT", NoirTheme.SECONDARY_TEXT,
                    NoirTheme.SUBTITLE_FONT.deriveFont(12f), 232);
            g.dispose();

            Graphics2D fade = (Graphics2D) graphics.create();
            float alpha = Math.max(0f, 1f - elapsed(openedAt) / FADE_IN_MS);
            if (finishedAt >= 0 && !translucent) {
                alpha = Math.min(1f, elapsed(finishedAt) / FADE_OUT_MS);
            }
            if (alpha > 0) {
                fade.setColor(new Color(0f, 0f, 0f, alpha));
                fade.fillRect(0, 0, w, h);
            }
            fade.dispose();
        }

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
            icon.rotate(Math.sin(time * 1.7) * .10);
            icon.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            icon.draw(new Ellipse2D.Double(-26, -32, 54, 54));
            icon.draw(new Line2D.Double(20, 14, 43, 37));
            icon.setColor(new Color(241, 229, 207, 100));
            icon.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            icon.draw(new Arc2D.Double(-20, -26, 42, 42, 92, 75, Arc2D.OPEN));
            icon.dispose();
        }

        private void label(Graphics2D g, String text, Color color, Font font, int y) {
            g.setColor(color);
            g.setFont(font);
            g.drawString(text, -g.getFontMetrics().stringWidth(text) / 2f, y);
        }
    }
}
