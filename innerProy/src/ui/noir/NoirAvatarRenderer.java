package ui.noir;

import utils.AllPaths.DefaultCardModels.ActorsData;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Represents the noir avatar renderer.
 */
public final class NoirAvatarRenderer {

    /** Cache stored as <code>Map&lt;String, BufferedImage&gt;</code>. */
    private static final Map<String, BufferedImage> CACHE =
            new HashMap<>();

    /**
     * Creates a new <code>NoirAvatarRenderer</code>.
     */
    private NoirAvatarRenderer() {
    }

    /**
     * Returns the portrait.
     *
     * @param name name (<code>String</code>)
     * @return the portrait
     */
    private static BufferedImage getPortrait(String name) {

        if (name == null || name.isBlank()) {
            return null;
        }

        String key = name.toLowerCase(Locale.ROOT).trim();

        return CACHE.computeIfAbsent(
                key,
                NoirAvatarRenderer::findPortrait
        );
    }

    /**
     * Finds the portrait.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage findPortrait(String name) {

        for (ActorsData actor : ActorsData.values()) {

            if (actor.getName().equalsIgnoreCase(name)) {

                BufferedImage portrait =
                        actor.getMainBackgroundImage();

                return portrait != null
                        ? portrait
                        : actor.getFrontCircleImage();
            }
        }

        return null;
    }

    /**
     * Paints the value or state handled by this method.
     *
     * @param graphics graphics (<code>Graphics</code>)
     * @param name name (<code>String</code>)
     * @param accent accent (<code>Color</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param size size (<code>int</code>)
     */
    public static void paint(
            Graphics graphics,
            String name,
            Color accent,
            int x,
            int y,
            int size
    ) {

        if (size <= 6) return;

        if (accent == null) {
            accent = NoirTheme.GOLD;
        }

        Graphics2D g2 =
                (Graphics2D) graphics.create();

        try {

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC
            );

            g2.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON
            );

            // BACKGROUND

            g2.setColor(NoirTheme.SURFACE);

            g2.fillOval(x, y, size, size);

            int padding = 3;

            int innerSize = size - padding * 2;

            Shape circle = new Ellipse2D.Double(
                    x + padding,
                    y + padding,
                    innerSize,
                    innerSize
            );

            BufferedImage portrait = getPortrait(name);

            // PLAYER PORTRAIT

            if (portrait != null) {

                Shape previousClip = g2.getClip();

                g2.clip(circle);

                double scale = Math.max(
                        (double) innerSize / portrait.getWidth(),
                        (double) innerSize / portrait.getHeight()
                );

                int imageWidth = (int) Math.ceil(
                        portrait.getWidth() * scale
                );

                int imageHeight = (int) Math.ceil(
                        portrait.getHeight() * scale
                );

                g2.drawImage(
                        portrait,
                        x + (size - imageWidth) / 2,
                        y + (size - imageHeight) / 2,
                        imageWidth,
                        imageHeight,
                        null
                );

                g2.setClip(previousClip);

            } else {

                paintInitial(
                        g2, name, accent, x, y, size
                );
            }

            // OUTER FRAME

            g2.setColor(accent);

            g2.setStroke(new BasicStroke(1.5f));

            g2.drawOval(
                    x + 1,
                    y + 1,
                    size - 2,
                    size - 2
            );

        } finally {

            g2.dispose();
        }
    }

    /**
     * Paints the initial.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param name name (<code>String</code>)
     * @param accent accent (<code>Color</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param size size (<code>int</code>)
     */
    private static void paintInitial(
            Graphics2D g2,
            String name,
            Color accent,
            int x,
            int y,
            int size
    ) {

        String initial = name == null || name.isBlank()
                ? "?"
                : name.substring(0, 1)
                .toUpperCase(Locale.ROOT);

        g2.setFont(new Font(
                "Georgia",
                Font.BOLD,
                Math.max(10, size / 2)
        ));

        g2.setColor(accent);

        FontMetrics fm = g2.getFontMetrics();

        int textX = x
                + (size - fm.stringWidth(initial)) / 2;

        int textY = y
                + (size - fm.getHeight()) / 2
                + fm.getAscent();

        g2.drawString(initial, textX, textY);
    }
}