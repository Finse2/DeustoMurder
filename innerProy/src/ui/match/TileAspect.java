package ui.match;

import model.Piece;
import model.board.Tile;
import utils.AllPaths.DefaultCardModels.ActorsData;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.util.Objects;

/**
 * Represents the tile aspect.
 * Extends <code>JPanel</code>.
 */
class TileAspect extends JPanel {
    /**
     * Enumerates the supported tile direction.
     */
    enum TileDirection {/** Enumeration value for north. */ NORTH, /** Enumeration value for south. */ SOUTH, /** Enumeration value for east. */ EAST, /** Enumeration value for west. */ WEST}

    /** Size stored as <code>int</code>. */
    static final int SIZE = 30;

    /** Tile stored as <code>Tile</code>. */
    private final Tile tile;
    /** Color stored as <code>Color</code>. */
    private Color color = Color.WHITE;
    /** Reachable stored as <code>boolean</code>. */
    private boolean reachable;
    /** Highlight enabled stored as <code>boolean</code>. */
    private boolean highlightEnabled = true;
    /** Token hidden stored as <code>boolean</code>. */
    private boolean tokenHidden;

    /**
     * Sets the token hidden.
     *
     * @param hidden hidden (<code>boolean</code>)
     */
    void setTokenHidden(boolean hidden) {
        tokenHidden = hidden;
        repaint();
    }
    /** Active player name stored as <code>String</code>. */
    private String activePlayerName;
    /** X stored as <code>int</code>. */
    private int x;
    /** Y stored as <code>int</code>. */
    private int y;

    /**
     * Creates a new <code>TileAspect</code>.
     *
     * @param tile tile (<code>Tile</code>)
     */
    TileAspect(Tile tile) {
        this(tile, 0, 0);
    }

    /**
     * Creates a new <code>TileAspect</code>.
     *
     * @param tile tile (<code>Tile</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    TileAspect(Tile tile, int x, int y) {
        this.tile = tile;
        this.x = x;
        this.y = y;
        setBounds(x, y, SIZE, SIZE);
        setBackground(color);
        setGridLineThickness(1);
    }

    /**
     * Returns the tile.
     * Reads <code>tile</code>.
     *
     * @return the tile
     */
    Tile getTile() {
        return tile;
    }

    /**
     * Sets the tile color.
     *
     * @param color color (<code>Color</code>)
     */
    void setTileColor(Color color) {
        if (color == null) {
            throw new IllegalArgumentException("Tile color cannot be null");
        }
        this.color = color;
        setOpaque(false);
        repaint();
    }

    /**
     * Sets the highlight enabled.
     *
     * @param enabled enabled (<code>boolean</code>)
     */
    void setHighlightEnabled(boolean enabled) {
        this.highlightEnabled = enabled;
        repaint();
    }

    /**
     * Sets the grid line thickness.
     * Delegates to <code>setBorder</code>.
     *
     * @param thickness thickness (<code>int</code>)
     */
    void setGridLineThickness(int thickness) {
        setBorder(BorderFactory.createLineBorder(
                new Color(145, 145, 145), Math.max(1, thickness)));
    }

    /**
     * Sets the reachable.
     *
     * @param value value (<code>boolean</code>)
     */
    void setReachable(boolean value) {
        reachable = value;
        repaint();
    }

    /**
     * Sets the active player.
     *
     * @param playerName player name (<code>String</code>)
     */
    void setActivePlayer(String playerName) {
        activePlayerName = playerName;
        repaint();
    }

    /**
     * Performs the darker operation.
     */
    void darker() {
        color = color.darker();
        setBackground(color);
    }

    // Recursive tile creation
    /**
     * Performs the concatenate operation.
     * Delegates to <code>concatenate</code>.
     *
     * @param root root (<code>JPanel</code>)
     * @param direction direction (<code>TileDirection</code>)
     */
    void concatenate(JPanel root, TileDirection direction) {
        concatenate(root, direction, 1);
    }

    /**
     * Performs the concatenate operation.
     *
     * @param root root (<code>JPanel</code>)
     * @param direction direction (<code>TileDirection</code>)
     * @param numberOfTiles number of tiles (<code>int</code>)
     */
    void concatenate(JPanel root, TileDirection direction, int numberOfTiles) {
        if (numberOfTiles <= 0) return;

        int newX = x;
        int newY = y;

        switch (direction) {
            case NORTH -> newY -= SIZE;
            case SOUTH -> newY += SIZE;
            case EAST -> newX += SIZE;
            case WEST -> newX -= SIZE;
        }

        TileAspect newTile = new TileAspect(new Tile(null), newX, newY);
        root.add(newTile);
        newTile.concatenate(root, direction, numberOfTiles - 1);
        root.revalidate();
        root.repaint();
    }

    /**
     * Returns the player portrait.
     *
     * @param piece piece (<code>Piece</code>)
     * @return the player portrait
     */
    static Image getPlayerPortrait(Piece piece) {
        if (piece == null || piece.getOwner() == null) return null;

        String name = piece.getOwner().getName();
        for (ActorsData data : ActorsData.values()) {
            if (data.getName().equalsIgnoreCase(name)) {
                Image portrait = data.getMainBackgroundImage();
                return portrait != null ? portrait : data.getFrontCircleImage();
            }
        }
        // Fallback for players whose display name differs from the actor name.
        for (ActorsData data : ActorsData.values()) {
            if (Objects.equals(data.getColor(), piece.getColor())) {
                Image portrait = data.getMainBackgroundImage();
                return portrait != null ? portrait : data.getFrontCircleImage();
            }
        }
        return null;
    }

    /**
     * Paints the tile indicator.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    private void paintTileIndicator(Graphics graphics) {
        if (Color.WHITE.equals(color)) return;

        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);

            int width = Math.max(1, getWidth() - 4);
            int height = Math.max(1, getHeight() - 4);

            g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 65));
            g2.fillRoundRect(2, 2, width, height, 6, 6);

            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.3f));
            g2.drawRoundRect(2, 2, width, height, 6, 6);

            int size = Math.max(2, Math.min(getWidth(), getHeight()) / 5);
            g2.fillOval((getWidth() - size) / 2,
                    (getHeight() - size) / 2, size, size);
        } finally {
            g2.dispose();
        }
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        paintTileIndicator(graphics);

        if (reachable && highlightEnabled) {
            Graphics2D overlay = (Graphics2D) graphics.create();
            try {
                overlay.setColor(new Color(60, 205, 115, 105));
                overlay.fillRect(2, 2, Math.max(0, getWidth() - 4),
                        Math.max(0, getHeight() - 4));
            } finally {
                overlay.dispose();
            }
        }

        Piece piece = tile.getPieceOnThisTile();
        if (piece == null || tokenHidden) return;

        int tileSize = Math.min(getWidth(), getHeight());
        int margin = Math.max(3, tileSize / 12);
        int tokenSize = tileSize - margin * 2;
        int tokenX = (getWidth() - tokenSize) / 2;
        int tokenY = (getHeight() - tokenSize) / 2;

        boolean activePlayer = piece.getOwner() != null
                && activePlayerName != null
                && Objects.equals(piece.getOwner().getName(), activePlayerName);

        PlayerTokenRenderer.paint(graphics, tokenX, tokenY, tokenSize,
                piece.getColor(), getPlayerPortrait(piece), activePlayer);
    }

    // PLAYER CAMERA FOCUS
    // Drawn by BoardLayout above all tiles, so rings are not clipped to a tile.
    /**
     * Paints the camera focus.
     *
     * @param graphics graphics (<code>Graphics</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param tileSize tile size (<code>int</code>)
     * @param color color (<code>Color</code>)
     * @param progress progress (<code>double</code>)
     */
    static void paintCameraFocus(Graphics graphics, int x, int y,
                                 int tileSize, Color color, double progress) {
        if (tileSize <= 0 || progress >= 1.0) return;
        Color tint = color == null ? new Color(214, 179, 113) : color;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            float fade = (float) Math.min(1.0, (1.0 - progress) * 2.5);
            float radius = Math.max(6f, tileSize * 1.45f);
            g.setPaint(new java.awt.RadialGradientPaint(x, y, radius,
                    new float[]{0f, .55f, 1f},
                    new Color[]{new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 0),
                            new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), (int)(70 * fade)),
                            new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 0)}));
            g.fill(new java.awt.geom.Ellipse2D.Double(x-radius, y-radius, radius*2, radius*2));
            // Two expanding rings, with a bright golden edge on the inner ring.
            for (int i = 0; i < 2; i++) {
                double phase = progress * 2.0 - i * .38;
                if (phase < 0) continue;
                phase %= 1.0;
                double r = tileSize * (.62 + phase * .88);
                int alpha = (int) (200 * (1.0 - phase) * fade);
                g.setColor(new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha));
                g.setStroke(new BasicStroke(Math.max(1.4f, tileSize * .065f)));
                g.draw(new java.awt.geom.Ellipse2D.Double(x-r, y-r, 2*r, 2*r));
            }
            double inner = tileSize * .55;
            g.setColor(new Color(244, 215, 164, (int)(210 * fade)));
            g.setStroke(new BasicStroke(Math.max(1.2f, tileSize * .045f)));
            g.draw(new java.awt.geom.Ellipse2D.Double(x-inner, y-inner, inner*2, inner*2));
        } finally {
            g.dispose();
        }
    }

}
