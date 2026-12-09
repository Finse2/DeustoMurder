package ui.match.cardDisplayer;
import model.Actor;
import model.Card;
import model.Room;
import model.Weapon;
import ui.noir.NoirTheme;
import ui.match.inGameScreen.InGameScreen;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
/**
 * Represents the card renderer.
 * Extends <code>JPanel</code>.
 */
public class CardRenderer extends JPanel {

    /** Left stored as <code>double</code>. */
    private static final double LEFT = 100;

    /** Top stored as <code>double</code>. */
    private static final double TOP = 150;

    /** Corner radius stored as <code>double</code>. */
    private static final double CORNER_RADIUS = NoirTheme.CARD_RADIUS;

    /** Light gold stored as <code>Color</code>. */
    private static final Color LIGHT_GOLD = new Color(236, 210, 165);

    /** Shine duration stored as <code>int</code>. */
    private static final int SHINE_DURATION = 650;

    /** Shine started at stored as <code>long</code>. */
    private long shineStartedAt;

    /** Shine timer stored as <code>Timer</code>. */
    private final Timer shineTimer =
            new Timer(16, e -> updateShine());

    /** Card stored as <code>Card</code>. */
    private final Card card;

    /** Image stored as <code>BufferedImage</code>. */
    private final BufferedImage image;

    /** Circle image stored as <code>BufferedImage</code>. */
    private final BufferedImage circleImage;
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

    /** Group stored as <code>CardGroupRenderer</code>. */
    private CardGroupRenderer group;

    /** Inspection open stored as <code>boolean</code>. */
    private boolean inspectionOpen = false;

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
        this.image = card.getMainBackgroundImage() != null ? card.getMainBackgroundImage() : readImage(card.getAspectToRender());
        this.circleImage = card.getFrontCircleImage() != null ? card.getFrontCircleImage() : card.getCircleImageToRender() == null ? null : readImage(card.getCircleImageToRender());
        this.height = height;
        this.width = width;
        this.rotationDegrees = rotationDegrees;
        setOpaque(false);
        setToolTipText(card.getNameToRender());
        installMouseListeners();
    }

    /**
     * Performs the install mouse listeners operation.
     */
    private void installMouseListeners() {
        MouseAdapter adapter = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent event) {
                updateHover(event);
            }
            @Override
            public void mouseMoved(MouseEvent event) {
                updateHover(event);
            }
            @Override
            public void mouseDragged(MouseEvent event) {
                updateHover(event);
            }
            @Override
            public void mouseExited(MouseEvent event) {
                hover = false;
                setCursor(Cursor.getDefaultCursor());
                repaint();
            }
            @Override
            public void mouseClicked(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event)
                        && !event.isShiftDown()
                        && contains(event.getX(), event.getY())
                        && isInGameHand()) {
                    CardInspectionOverlay.open(CardRenderer.this);
                }
            }
            @Override
            public void mousePressed(MouseEvent event) {
                updateHover(event);
                if (!hover || !SwingUtilities.isLeftMouseButton(event)) {
                    return;
                }
                // Normal click: inspect the card.
                // Shift + click: original selection behavior.
                if (isInGameHand() && !event.isShiftDown()) {
                    return;
                }
                if (group != null) {
                    group.selectCard(CardRenderer.this);
                } else {
                    setSelected(!isSelected);
                }
            }
        };
        addMouseListener(adapter);
        addMouseMotionListener(adapter);
    }

    /**
     * Paints the shine.
     *
     * @param graphics graphics (<code>Graphics2D</code>)
     */
    private void paintShine(Graphics2D graphics) {
        if (!shineTimer.isRunning()) return;
        Graphics2D g2 = (Graphics2D) graphics.create();
        double progress = getShineProgress();
        float band = Math.max(12f, width * 0.3f);
        float x = (float) (LEFT - height * 0.5 - band
                + (width + height * 0.5 + band * 2) * progress);
        g2.setPaint(new LinearGradientPaint(
                x, (float) TOP,
                x + band, (float) (TOP + band * 0.5),
                new float[]{0f, 0.5f, 1f},
                new Color[]{
                        new Color(236, 210, 165, 0),
                        new Color(255, 230, 185, 90),
                        new Color(236, 210, 165, 0)
                }
        ));
        g2.fill(createCardShape());
        g2.dispose();
    }

    /**
     * Starts the shine.
     */
    private void startShine() {
        if (!isShowing() || inspectionOpen) return;
        shineStartedAt = System.nanoTime();
        shineTimer.restart();
        repaint();
    }

    /**
     * Updates the shine.
     */
    private void updateShine() {
        if (!isShowing() || inspectionOpen
                || getShineProgress() >= 1.0) {
            shineTimer.stop();
        }
        repaint();
    }

    /**
     * Returns the shine progress.
     * Delegates to <code>Math.min</code>.
     *
     * @return the shine progress
     */
    private double getShineProgress() {
        return Math.min(1.0,
                (System.nanoTime() - shineStartedAt)
                        / 1_000_000.0 / SHINE_DURATION);
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override

    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        // Hide the original card while it is inspected.
        if (inspectionOpen) {
            return;
        }
        Graphics2D g2 = (Graphics2D) graphics.create();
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
            g2.rotate(
                    Math.toRadians(rotationDegrees),
                    LEFT + width / 2.0,
                    TOP + height / 2.0
            );
            Shape cardShape = createCardShape();
            paintShadow(g2);
            paintBackground(g2, cardShape);
            Shape previousClip = g2.getClip();
            g2.clip(cardShape);
            paintCategory(g2);
            paintMainImage(g2);
            paintName(g2);
            paintCircularImage(g2);
            if (hover) {
                paintHoverEffect(g2, cardShape);
            }
            paintShine(g2);
            g2.setClip(previousClip);
            paintFrame(g2, cardShape);
            if (isSelected) {
                paintSelectionIndicator(g2);
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * Creates the card shape.
     *
     * @return the resulting <code>Shape</code> value
     */
    private Shape createCardShape() {
        return new RoundRectangle2D.Double(
                LEFT,
                TOP,
                width,
                height,
                CORNER_RADIUS,
                CORNER_RADIUS
        );
    }

    /**
     * Paints the shadow.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     */
    private void paintShadow(Graphics2D g2) {
        g2.setColor(new Color(0, 0, 0, 100));
        g2.fill(new RoundRectangle2D.Double(
                LEFT + 3,
                TOP + 4,
                width,
                height,
                CORNER_RADIUS,
                CORNER_RADIUS
        ));
    }

    /**
     * Paints the background.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param cardShape card shape (<code>Shape</code>)
     */
    private void paintBackground(
            Graphics2D g2,
            Shape cardShape
    ) {
        g2.setPaint(new GradientPaint(
                (float) LEFT,
                (float) TOP,
                getCategoryBackground(),
                (float) LEFT,
                (float) (TOP + height),
                NoirTheme.BACKGROUND
        ));
        g2.fill(cardShape);
    }

    /**
     * Paints the category.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     */
    private void paintCategory(Graphics2D g2) {
        String category = getCategoryName();
        g2.setColor(getCategoryAccent());
        drawCenteredText(
                g2,
                category,
                NoirTheme.CARD_CATEGORY_FONT,
                LEFT + width / 2.0,
                TOP + height * 0.095,
                width - 18
        );
        g2.setColor(new Color(183, 154, 116, 100));
        g2.drawLine(
                (int) LEFT + 10,
                (int) (TOP + height * 0.125),
                (int) (LEFT + width - 10),
                (int) (TOP + height * 0.125)
        );
    }

    /**
     * Paints the main image.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     */
    private void paintMainImage(Graphics2D g2) {
        double x = LEFT + 7;
        double y = TOP + height * 0.16;
        double imageWidth = width - 14;
        double imageHeight = height * 0.58;
        if (imageWidth <= 0 || imageHeight <= 0) {
            return;
        }
        Shape picture = new RoundRectangle2D.Double(
                x,
                y,
                imageWidth,
                imageHeight,
                8,
                8
        );
        Shape previousClip = g2.getClip();
        g2.clip(picture);
        drawCover(
                g2,
                image,
                x,
                y,
                imageWidth,
                imageHeight
        );
        g2.setPaint(new GradientPaint(
                (float) x,
                (float) (y + imageHeight * 0.5),
                new Color(0, 0, 0, 0),
                (float) x,
                (float) (y + imageHeight),
                new Color(0, 0, 0, 100)
        ));
        g2.fill(picture);
        g2.setClip(previousClip);
        g2.setColor(new Color(183, 154, 116, 110));
        g2.setStroke(new BasicStroke(1f));
        g2.draw(picture);
    }

    /**
     * Paints the circular image.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     */
    private void paintCircularImage(Graphics2D g2) {
        if (circleImage == null) {
            return;
        }
        double centerX = LEFT + width / 2.0;
        double centerY = TOP + height * 0.755;
        double radius = Math.max(
                8, width * 0.115
        );
        double size = radius * 2;
        Shape badge = new Ellipse2D.Double(
                centerX - radius,
                centerY - radius,
                size,
                size
        );
        g2.setColor(new Color(0, 0, 0, 110));
        g2.fill(new Ellipse2D.Double(
                centerX - radius,
                centerY - radius + 2,
                size,
                size
        ));
        g2.setColor(NoirTheme.BACKGROUND);
        g2.fill(badge);
        Shape previousClip = g2.getClip();
        g2.clip(badge);
        drawContain(
                g2,
                circleImage,
                centerX - radius + 2,
                centerY - radius + 2,
                size - 4,
                size - 4
        );
        g2.setClip(previousClip);
        g2.setPaint(new GradientPaint(
                (float) (centerX - radius),
                (float) (centerY - radius),
                LIGHT_GOLD,
                (float) (centerX + radius),
                (float) (centerY + radius),
                NoirTheme.BORDER
        ));
        g2.setStroke(new BasicStroke(1.7f));
        g2.draw(badge);
    }

    /**
     * Paints the name.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     */
    private void paintName(Graphics2D g2) {
        String name = card.getNameToRender();
        if (name == null || name.isBlank()) {
            name = "Unknown";
        }
        double centerX = LEFT + width / 2.0;
        double nameY = TOP + height * 0.91;
        g2.setColor(NoirTheme.TEXT);
        drawCenteredText(
                g2,
                name,
                NoirTheme.CARD_TITLE_FONT,
                centerX,
                nameY,
                width - 16
        );
    }

    /**
     * Paints the hover effect.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param cardShape card shape (<code>Shape</code>)
     */
    private void paintHoverEffect(
            Graphics2D g2,
            Shape cardShape
    ) {
        g2.setPaint(new GradientPaint(
                (float) LEFT,
                (float) TOP,
                new Color(236, 210, 165, 30),
                (float) LEFT,
                (float) (TOP + height),
                new Color(236, 210, 165, 5)
        ));
        g2.fill(cardShape);
    }

    /**
     * Paints the frame.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param cardShape card shape (<code>Shape</code>)
     */
    private void paintFrame(
            Graphics2D g2,
            Shape cardShape
    ) {
        Color start;
        Color end;
        float thickness;
        if (isSelected) {
            start = LIGHT_GOLD;
            end = NoirTheme.GOLD;
            thickness = 3f;
        } else if (hover) {
            start = LIGHT_GOLD;
            end = NoirTheme.BORDER;
            thickness = 2f;
        } else {
            start = NoirTheme.GOLD;
            end = NoirTheme.BORDER;
            thickness = 1.2f;
        }
        g2.setPaint(new GradientPaint(
                (float) LEFT,
                (float) TOP,
                start,
                (float) (LEFT + width),
                (float) (TOP + height),
                end
        ));
        g2.setStroke(new BasicStroke(thickness));
        g2.draw(cardShape);
    }

    /**
     * Paints the selection indicator.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     */
    private void paintSelectionIndicator(Graphics2D g2) {
        int size = 14;
        int x = (int) (LEFT + width - size - 3);
        int y = (int) TOP + 3;
        g2.setColor(LIGHT_GOLD);
        g2.fillOval(x, y, size, size);
        g2.setColor(NoirTheme.BACKGROUND);
        g2.setStroke(new BasicStroke(
                1.7f,
                BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND
        ));
        g2.drawLine(
                x + 3, y + 7,
                x + 6, y + 10
        );
        g2.drawLine(
                x + 6, y + 10,
                x + 11, y + 4
        );
    }

    /**
     * Draws the centered text.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param text text (<code>String</code>)
     * @param font font (<code>Font</code>)
     * @param centerX center x (<code>double</code>)
     * @param baseline baseline (<code>double</code>)
     * @param maxWidth max width (<code>double</code>)
     */
    private void drawCenteredText(
            Graphics2D g2,
            String text,
            Font font,
            double centerX,
            double baseline,
            double maxWidth
    ) {
        int fontSize = font.getSize();
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        while (fm.stringWidth(text) > maxWidth && fontSize > 8) {
            fontSize--;
            g2.setFont(font.deriveFont((float) fontSize)
            );
            fm = g2.getFontMetrics();
        }
        if (fm.stringWidth(text) > maxWidth) {
            while (!text.isEmpty() && fm.stringWidth(text + "…") > maxWidth) {
                text = text.substring(
                        0,
                        text.length() - 1
                );
            }
            text += "…";
        }
        g2.drawString(
                text,
                (float) (centerX - fm.stringWidth(text) / 2.0),
                (float) baseline
        );
    }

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
        String type = card.getCardType();
        return type == null ? "EVIDENCE" : type.toUpperCase(Locale.ROOT);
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

    /**
     * Reads the image.
     *
     * @param path path (<code>Path</code>)
     * @return the resulting <code>BufferedImage</code> value
     * @throws IOException if an input or output operation fails
     */
    private static BufferedImage readImage(
            Path path
    ) throws IOException {
        if (path == null) {
            throw new IOException(
                    "Missing card image path"
            );
        }
        BufferedImage result = ImageIO.read(utils.AppPaths.resolve(path).toFile());
        if (result == null) {
            throw new IOException("Unsupported card image: " + path
            );
        }
        return result;
    }

    /**
     * Draws the cover.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param source source (<code>BufferedImage</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param w w (<code>double</code>)
     * @param h h (<code>double</code>)
     */
    private static void drawCover(
            Graphics2D g2,
            BufferedImage source,
            double x,
            double y,
            double w,
            double h
    ) {
        double scale = Math.max(
                w / source.getWidth(),
                h / source.getHeight()
        );
        int destW = (int) Math.ceil(source.getWidth() * scale);
        int destH = (int) Math.ceil(source.getHeight() * scale);
        int destX = (int) Math.round(x + (w - destW) / 2);
        int destY = (int) Math.round(y + (h - destH) / 2);
        g2.drawImage(
                source,
                destX,
                destY,
                destW,
                destH,
                null
        );
    }

    /**
     * Draws the contain.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param source source (<code>BufferedImage</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param w w (<code>double</code>)
     * @param h h (<code>double</code>)
     */
    private static void drawContain(
            Graphics2D g2,
            BufferedImage source,
            double x,
            double y,
            double w,
            double h
    ) {
        double scale = Math.min(w / source.getWidth(),
                h / source.getHeight()
        );
        int destW = (int) Math.round(source.getWidth() * scale);
        int destH = (int) Math.round(source.getHeight() * scale);
        int destX = (int) Math.round(x + (w - destW) / 2);
        int destY = (int) Math.round(y + (h - destH) / 2);
        g2.drawImage(
                source,
                destX,
                destY,
                destW,
                destH,
                null
        );
    }

    /**
     * Returns the result of the contains operation.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @return the result of the check
     */
    @Override

    public boolean contains(int x, int y) {
        if (inspectionOpen) {
            return false;
        }
        double angle = Math.toRadians(
                rotationDegrees);
        double cx = LEFT + width / 2.0;
        double cy = TOP + height / 2.0;
        double dx = x - cx;
        double dy = y - cy;
        double rx = cx
                + dx * Math.cos(angle)
                + dy * Math.sin(angle);
        double ry = cy
                - dx * Math.sin(angle)
                + dy * Math.cos(angle);
        return createCardShape().contains(rx, ry);
    }

    /**
     * Returns the tool tip text.
     *
     * @param event event (<code>MouseEvent</code>)
     * @return the tool tip text
     */
    @Override

    public String getToolTipText(MouseEvent event) {
        if (inspectionOpen) {
            return null;
        }
        if (isInGameHand()) {
            return card.getNameToRender() + " · Click to inspect";
        }
        return super.getToolTipText(event);
    }

    /**
     * Updates the hover.
     *
     * @param event event (<code>MouseEvent</code>)
     */
    private void updateHover(MouseEvent event) {
        boolean inside = contains(
                event.getX(),
                event.getY()
        );
        if (hover == inside) {
            return;
        }
        hover = inside;
        if (hover) startShine();
        setCursor(
                hover
                        ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor()
        );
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

    /**
     * Reports whether selected applies.
     * Reads <code>isSelected</code>.
     *
     * @return whether selected applies
     */
    public boolean isSelected() {
        return isSelected;
    }

    /**
     * Sets the group.
     * Updates <code>this.group</code>.
     *
     * @param group group (<code>CardGroupRenderer</code>)
     */
    void setGroup(CardGroupRenderer group) {
        this.group = group;
    }

    /**
     * Sets the selected.
     *
     * @param selected selected (<code>boolean</code>)
     */
    public void setSelected(boolean selected) {
        if (group != null) {
            group.setCardSelected(this, selected);
        } else {
            applySelected(selected);
        }
    }

    /**
     * Applies the selected.
     *
     * @param selected selected (<code>boolean</code>)
     */
    void applySelected(boolean selected) {
        if (isSelected == selected) {
            return;
        }
        isSelected = selected;
        repaint();
    }

    /**
     * Reports whether in game hand applies.
     *
     * @return whether in game hand applies
     */
    private boolean isInGameHand() {
        return SwingUtilities.getWindowAncestor(this)
                instanceof InGameScreen && SwingUtilities.getAncestorOfClass(
                PlayersCardsRenderer.class,
                this) != null;
    }

    /**
     * Returns the result of the inspection center operation.
     *
     * @return the resulting <code>Point</code> value
     */
    Point inspectionCenter() {
        return new Point(
                (int) Math.round(LEFT + width / 2.0),
                (int) Math.round(TOP + height / 2.0)
        );
    }

    /**
     * Sets the inspection open.
     *
     * @param open open (<code>boolean</code>)
     */
    void setInspectionOpen(boolean open) {
        inspectionOpen = open;
        shineTimer.stop();
        hover = false;
        setCursor(Cursor.getDefaultCursor());
        repaint();
        if (getParent() != null) {
            getParent().repaint();
        }
    }

    /**
     * Removes the notify.
     */
    @Override

    public void removeNotify() {
        shineTimer.stop();
        hover = false;
        super.removeNotify();
    }

    /**
     * Paints the deal back.
     * Delegates to <code>CardInspectionOverlay.paintBack</code>.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     */
    private void paintDealBack(Graphics2D g2) {
        CardInspectionOverlay.paintBack(
                g2,
                LEFT,
                TOP,
                width,
                height,
                CORNER_RADIUS
        );
    }

    /** Render the real card artwork for a read-only presentation outside the hand. */
    public BufferedImage renderSnapshot(boolean back) {
        BufferedImage snapshot = new BufferedImage(width + 8, height + 8,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = snapshot.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.translate(2, 2);
            paintInspectionFace(g, back);
        } finally {
            g.dispose();
        }
        return snapshot;
    }

    /**
     * Paints the inspection face.
     *
     * @param graphics graphics (<code>Graphics2D</code>)
     * @param back back (<code>boolean</code>)
     */
    void paintInspectionFace(
            Graphics2D graphics,
            boolean back
    ) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(-LEFT, -TOP);
            paintShadow(g);
            if (back) {
                paintDealBack(g);
                return;
            }
            Shape shape = createCardShape();
            paintBackground(g, shape);
            Shape previousClip = g.getClip();
            g.clip(shape);
            paintCategory(g);
            paintMainImage(g);
            paintName(g);
            paintCircularImage(g);
            g.setClip(previousClip);
            paintFrame(g, shape);
        } finally {
            g.dispose();
        }
    }
}
