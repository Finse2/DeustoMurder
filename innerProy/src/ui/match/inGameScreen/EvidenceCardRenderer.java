// En esta clase ha colaborado ChatGPT.
package ui.match.inGameScreen;

import model.Actor;
import model.Card;
import model.Room;
import model.Weapon;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Objects;

/**
 * Creates the high-resolution front of a public evidence card once.
 * Rendering an animation frame then only scales an existing image.
 */
final class EvidenceCardRenderer {
    static final Color GOLD = new Color(211, 176, 115);
    static final Color IVORY = new Color(246, 224, 184);
    static final Color INK = new Color(36, 24, 27);
    static final Color PANEL = new Color(29, 23, 26);
    static final int WIDTH = 260;
    static final int HEIGHT = 364;
    private static final Font TITLE = new Font("Georgia", Font.BOLD, 25);
    private static final Font CATEGORY = new Font("SansSerif", Font.BOLD, 15);
    private static final Font FOOTER = new Font("SansSerif", Font.PLAIN, 12);

    enum Kind {
        SUSPECT("Suspects"), WEAPON("Weapons"), LOCATION("Locations");
        final String plural;
        Kind(String plural) { this.plural = plural; }
    }

    private EvidenceCardRenderer() {}

    static Kind kind(Card card) {
        Objects.requireNonNull(card);
        if (card instanceof Actor) return Kind.SUSPECT;
        if (card instanceof Weapon) return Kind.WEAPON;
        if (card instanceof Room) return Kind.LOCATION;
        throw new IllegalArgumentException("Unknown evidence card");
    }

    static String name(Card card) {
        if (card instanceof Actor actor) return actor.getName();
        if (card instanceof Weapon weapon) return weapon.getName();
        if (card instanceof Room room) return room.getName();
        throw new IllegalArgumentException("Unknown evidence card");
    }

    static BufferedImage createFront(Card card) {
        BufferedImage artwork = card.getMainBackgroundImage();
        if (artwork == null) artwork = card.getFrontCircleImage();
        return createFront(kind(card), name(card), artwork);
    }

    /** Renders the same card front for illustrative tutorial evidence. */
    static BufferedImage createFront(Kind kind, String name, BufferedImage artwork) {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(name);
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            quality(g);
            Shape outline = new RoundRectangle2D.Double(2, 2, WIDTH - 4, HEIGHT - 4, 20, 20);
            g.setPaint(new GradientPaint(0, 0, new Color(235, 213, 171),
                    WIDTH, HEIGHT, new Color(152, 116, 77)));
            g.fill(outline);
            g.setColor(GOLD);
            g.setStroke(new BasicStroke(3));
            g.draw(outline);
            g.setColor(INK);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new RoundRectangle2D.Double(12, 12, WIDTH - 24, HEIGHT - 24, 12, 12));

            Color accent = switch (kind) {
                case SUSPECT -> new Color(94, 37, 49);
                case WEAPON -> new Color(92, 59, 31);
                case LOCATION -> new Color(36, 67, 68);
            };
            paintCategory(g, kind, accent);
            paintIllustration(g, name, artwork, accent);
            paintLabel(g, name, accent);
            paintCorners(g);
        } finally {
            g.dispose();
        }
        return image;
    }

    private static void paintCategory(Graphics2D g, Kind kind, Color accent) {
        g.setColor(accent);
        g.fillRoundRect(22, 23, WIDTH - 44, 38, 9, 9);
        g.setColor(IVORY);
        centered(g, kind.name(), CATEGORY, WIDTH / 2.0, 47, WIDTH - 52);
    }

    private static void paintIllustration(Graphics2D g, String name, BufferedImage artwork, Color accent) {
        int x = 25, y = 73, w = WIDTH - 50, h = 213;
        Shape frame = new RoundRectangle2D.Double(x, y, w, h, 12, 12);
        g.setColor(accent.darker());
        g.fill(frame);
        Shape oldClip = g.getClip();
        g.clip(frame);
        if (artwork != null && artwork.getWidth() > 0 && artwork.getHeight() > 0) {
            // Contain the artwork instead of cropping important details.
            double scale = Math.min((w - 10.0) / artwork.getWidth(),
                    (h - 10.0) / artwork.getHeight());
            int iw = Math.max(1, (int) Math.round(artwork.getWidth() * scale));
            int ih = Math.max(1, (int) Math.round(artwork.getHeight() * scale));
            g.drawImage(artwork, x + (w - iw) / 2, y + (h - ih) / 2, iw, ih, null);
        } else {
            g.setColor(GOLD);
            g.draw(new Ellipse2D.Double(WIDTH / 2.0 - 57, y + h / 2.0 - 57, 114, 114));
            g.draw(new Ellipse2D.Double(WIDTH / 2.0 - 48, y + h / 2.0 - 48, 96, 96));
            String label = name;
            String initial = label.isEmpty() ? "?" : label.substring(0, 1);
            centered(g, initial, TITLE.deriveFont(52f), WIDTH / 2.0,
                    y + h / 2.0 + 17, w - 24);
        }
        g.setClip(oldClip);
        g.setColor(accent);
        g.setStroke(new BasicStroke(2));
        g.draw(frame);
    }

    private static void paintLabel(Graphics2D g, String name, Color accent) {
        g.setColor(accent);
        centered(g, name, TITLE, WIDTH / 2.0, 314, WIDTH - 42);
        g.drawLine(33, 325, WIDTH - 33, 325);
        centered(g, "PUBLIC EVIDENCE", FOOTER, WIDTH / 2.0, 344, WIDTH - 42);
    }

    private static void paintCorners(Graphics2D g) {
        g.setColor(INK);
        for (int x : new int[]{16, WIDTH - 16}) {
            for (int y : new int[]{16, HEIGHT - 16}) {
                Path2D diamond = new Path2D.Double();
                diamond.moveTo(x, y - 4);
                diamond.lineTo(x + 4, y);
                diamond.lineTo(x, y + 4);
                diamond.lineTo(x - 4, y);
                diamond.closePath();
                g.fill(diamond);
            }
        }
    }

    private static void centered(Graphics2D g, String text, Font font,
                                 double x, double y, int maxWidth) {
        g.setFont(font);
        while (g.getFontMetrics().stringWidth(text) > maxWidth
                && g.getFont().getSize2D() > 9) {
            g.setFont(g.getFont().deriveFont(g.getFont().getSize2D() - 1));
        }
        FontMetrics metrics = g.getFontMetrics();
        Shape previous = g.getClip();
        g.clip(new Rectangle2D.Double(x - maxWidth / 2.0, y - metrics.getAscent() - 1,
                maxWidth, metrics.getHeight() + 2));
        g.drawString(text, (float) (x - metrics.stringWidth(text) / 2.0), (float) y);
        g.setClip(previous);
    }

    static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
}
