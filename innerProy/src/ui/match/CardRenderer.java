
package ui.match;

import model.Actor;
import model.Card;
import model.Room;
import model.Weapon;
import ui.noir.NoirTheme;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * Represents the card renderer.
 * Extends <code>JPanel</code>.
 */
public class CardRenderer extends JPanel {

    /** Card x stored as <code>int</code>. */
    private static final int CARD_X = 100;
    /** Card y stored as <code>int</code>. */
    private static final int CARD_Y = 150;

    /** Card stored as <code>Card</code>. */
    private final Card card;
    /** Image stored as <code>BufferedImage</code>. */
    private final BufferedImage image;

    /** Height stored as <code>int</code>. */
    final int height;
    /** Width stored as <code>int</code>. */
    final int width;
    /** Rotation degrees stored as <code>int</code>. */
    final int rotationDegrees;

    /** Hover stored as <code>boolean</code>. */
    boolean hover = false;
    /** Is selected stored as <code>boolean</code>. */
    boolean isSelected = false;

    /**
     * Creates a new <code>CardRenderer</code>.
     *
     * @param card card (<code>Card</code>)
     * @param height height (<code>int</code>)
     * @param width width (<code>int</code>)
     * @param rotationDegrees rotation degrees (<code>int</code>)
     * @throws IOException if an input or output operation fails
     */
    public CardRenderer(
            Card card,
            int height,
            int width,
            int rotationDegrees
    ) throws IOException {

        this.card = card;
        this.height = height;
        this.width = width;
        this.rotationDegrees = rotationDegrees;

        this.image = ImageIO.read(
                utils.AppPaths.resolve(card.getAspectToRender()).toFile()
        );

        if (image == null) {
            throw new IOException(
                    "Unsupported card image: "
                            + card.getAspectToRender()
            );
        }

        setOpaque(false);

        MouseAdapter adapter = new MouseAdapter() {

            @Override
            public void mouseMoved(MouseEvent event) {
                updateHover(event);
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                updateHover(event);
            }

            @Override
            public void mouseEntered(MouseEvent event) {
                updateHover(event);
            }

            @Override
            public void mouseExited(MouseEvent event) {

                hover = false;

                setCursor(Cursor.getDefaultCursor());

                repaint();
            }

            @Override
            public void mousePressed(MouseEvent event) {

                updateHover(event);

                if (hover && SwingUtilities.isLeftMouseButton(event)) {

                    isSelected = !isSelected;

                    repaint();
                }
            }
        };

        addMouseListener(adapter);

        addMouseMotionListener(adapter);
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override
    public void paintComponent(Graphics graphics) {

        super.paintComponent(graphics);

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

            // ROTATION

            g2.rotate(
                    Math.toRadians(rotationDegrees),
                    CARD_X + width / 2.0,
                    CARD_Y + height / 2.0
            );

            int radius = Math.max(8, width / 10);

            Shape cardShape = new RoundRectangle2D.Float(
                    CARD_X,
                    CARD_Y,
                    width,
                    height,
                    radius,
                    radius
            );

            // CARD SHADOW

            g2.setColor(new Color(0, 0, 0, 110));

            g2.fillRoundRect(
                    CARD_X + 3,
                    CARD_Y + 5,
                    width,
                    height,
                    radius,
                    radius
            );

            // CARD BACKGROUND

            g2.setColor(NoirTheme.BACKGROUND);

            g2.fill(cardShape);

            Shape previousClip = g2.getClip();

            g2.clip(cardShape);

            // ORIGINAL CARD IMAGE

            paintCardImage(g2);

            // DARK GRADIENT

            g2.setPaint(new GradientPaint(
                    CARD_X,
                    CARD_Y + height / 3,
                    new Color(0, 0, 0, 0),
                    CARD_X,
                    CARD_Y + height,
                    new Color(12, 9, 12, 235)
            ));

            g2.fillRect(
                    CARD_X,
                    CARD_Y,
                    width,
                    height
            );

            // HOVER LIGHTING

            if (hover) {

                g2.setColor(
                        new Color(236, 210, 165, 22)
                );

                g2.fill(cardShape);
            }

            // CATEGORY HEADER

            paintCategory(g2);

            // CARD NAME

            paintCardName(g2);

            g2.setClip(previousClip);

            // OUTER BORDER

            Color borderColor;

            if (isSelected) {

                borderColor = new Color(236, 210, 165);

            } else if (hover) {

                borderColor = NoirTheme.GOLD;

            } else {

                borderColor = NoirTheme.BORDER;
            }

            g2.setColor(borderColor);

            g2.setStroke(
                    new BasicStroke(
                            isSelected ? 3f : hover ? 2f : 1.4f
                    )
            );

            g2.draw(cardShape);

            // INNER METALLIC FRAME

            g2.setColor(
                    new Color(183, 154, 116, 100)
            );

            g2.setStroke(new BasicStroke(1f));

            g2.drawRoundRect(
                    CARD_X + 4,
                    CARD_Y + 4,
                    width - 8,
                    height - 8,
                    radius,
                    radius
            );

        } finally {

            g2.dispose();
        }
    }

    // IMAGE RENDERING

    /**
     * Paints the card image.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     */
    private void paintCardImage(Graphics2D g2) {

        double scale = Math.max(
                (double) width / image.getWidth(),
                (double) height / image.getHeight()
        );

        int imageWidth = (int) Math.ceil(
                image.getWidth() * scale
        );

        int imageHeight = (int) Math.ceil(
                image.getHeight() * scale
        );

        int x = CARD_X + (width - imageWidth) / 2;

        int y = CARD_Y + (height - imageHeight) / 2;

        g2.drawImage(
                image,
                x,
                y,
                imageWidth,
                imageHeight,
                null
        );
    }

    // CATEGORY HEADER

    /**
     * Paints the category.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     */
    private void paintCategory(Graphics2D g2) {

        int headerHeight = Math.max(
                20, height / 9
        );

        g2.setColor(getCategoryBackground());

        g2.fillRect(
                CARD_X,
                CARD_Y,
                width,
                headerHeight
        );

        g2.setColor(getCategoryAccent());

        g2.drawLine(
                CARD_X,
                CARD_Y + headerHeight,
                CARD_X + width,
                CARD_Y + headerHeight
        );

        g2.setFont(new Font(
                "Georgia",
                Font.BOLD,
                Math.max(9, width / 10)
        ));

        String category = getCategoryName();

        FontMetrics fm = g2.getFontMetrics();

        int textX = CARD_X
                + (width - fm.stringWidth(category)) / 2;

        int textY = CARD_Y
                + (headerHeight
                + fm.getAscent()
                - fm.getDescent()) / 2;

        g2.drawString(
                category,
                textX,
                textY
        );
    }

    // CARD NAME

    /**
     * Paints the card name.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     */
    private void paintCardName(Graphics2D g2) {

        String name = card.getNameToRender();

        if (name == null || name.isBlank()) {
            name = "Unknown";
        }

        int footerHeight = Math.max(
                30, height / 5
        );

        int footerY = CARD_Y
                + height - footerHeight;

        g2.setColor(
                new Color(16, 13, 16, 220)
        );

        g2.fillRect(
                CARD_X,
                footerY,
                width,
                footerHeight
        );

        g2.setColor(NoirTheme.BORDER);

        g2.drawLine(
                CARD_X + 8,
                footerY,
                CARD_X + width - 8,
                footerY
        );

        int fontSize = Math.max(10, width / 8);

        Font font = new Font(
                "Georgia",
                Font.BOLD,
                fontSize
        );

        g2.setFont(font);

        FontMetrics fm = g2.getFontMetrics();

        while (fm.stringWidth(name) > width - 16
                && fontSize > 8) {

            fontSize--;

            g2.setFont(
                    font.deriveFont((float) fontSize)
            );

            fm = g2.getFontMetrics();
        }

        // FIT LONG NAMES

        if (fm.stringWidth(name) > width - 16) {

            while (!name.isEmpty()
                    && fm.stringWidth(name + "...") > width - 16) {

                name = name.substring(
                        0, name.length() - 1
                );
            }

            name += "...";
        }

        g2.setColor(NoirTheme.TEXT);

        int textX = CARD_X
                + (width - fm.stringWidth(name)) / 2;

        int textY = footerY
                + (footerHeight
                + fm.getAscent()
                - fm.getDescent()) / 2;

        g2.drawString(
                name,
                textX,
                textY
        );
    }

    // CATEGORY COLORS

    /**
     * Returns the category name.
     *
     * @return the category name
     */
    private String getCategoryName() {

        if (card instanceof Actor) {
            return "SUSPECT";
        }

        if (card instanceof Weapon) {
            return "WEAPON";
        }

        if (card instanceof Room) {
            return "LOCATION";
        }

        return "EVIDENCE";
    }

    /**
     * Returns the category background.
     *
     * @return the category background
     */
    private Color getCategoryBackground() {

        if (card instanceof Actor) {
            return NoirTheme.SUSPECT_CARD;
        }

        if (card instanceof Weapon) {
            return NoirTheme.WEAPON_CARD;
        }

        if (card instanceof Room) {
            return NoirTheme.LOCATION_CARD;
        }

        return NoirTheme.SURFACE;
    }

    /**
     * Returns the category accent.
     *
     * @return the category accent
     */
    private Color getCategoryAccent() {

        if (card instanceof Actor) {
            return NoirTheme.SUSPECT_ACCENT;
        }

        if (card instanceof Weapon) {
            return NoirTheme.WEAPON_ACCENT;
        }

        if (card instanceof Room) {
            return NoirTheme.LOCATION_ACCENT;
        }

        return NoirTheme.GOLD;
    }

    // HOVER DETECTION

    /**
     * Updates the hover.
     *
     * @param event event (<code>MouseEvent</code>)
     */
    private void updateHover(MouseEvent event) {

        double angle = Math.toRadians(
                rotationDegrees
        );

        double cx = CARD_X + width / 2.0;

        double cy = CARD_Y + height / 2.0;

        double dx = event.getX() - cx;

        double dy = event.getY() - cy;

        double x = cx
                + dx * Math.cos(angle)
                + dy * Math.sin(angle);

        double y = cy
                - dx * Math.sin(angle)
                + dy * Math.cos(angle);

        int radius = Math.max(8, width / 10);

        Shape shape = new RoundRectangle2D.Float(
                CARD_X,
                CARD_Y,
                width,
                height,
                radius,
                radius
        );

        boolean inside = shape.contains(x, y);

        if (hover != inside) {

            hover = inside;

            setCursor(
                    inside
                            ? Cursor.getPredefinedCursor(
                            Cursor.HAND_CURSOR
                    )
                            : Cursor.getDefaultCursor()
            );

            repaint();
        }
    }

    /**
     * Reports whether card selected applies.
     * Reads <code>isSelected</code>.
     *
     * @return whether card selected applies
     */
    public boolean isCardSelected() {
        return isSelected;
    }

    /**
     * Sets the card selected.
     *
     * @param selected selected (<code>boolean</code>)
     */
    public void setCardSelected(boolean selected) {

        isSelected = selected;

        repaint();
    }

    /**
     * Returns the card.
     * Reads <code>card</code>.
     *
     * @return the card
     */
    public Card getCard() {
        return card;
    }
}
