package ui.match;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Random;
import java.io.File;

/**
 * Represents the marble tile panel.
 * Extends <code>JPanel</code>.
 */
public final class MarbleTilePanel extends JPanel {

    /** Textures stored as <code>BufferedImage[]</code>. */
    private static final BufferedImage[] TEXTURES = loadTextures();
    /** Random stored as <code>Random</code>. */
    private static final Random RANDOM = new Random();

    /** Tile aspect stored as <code>TileAspect</code>. */
    private final TileAspect tileAspect;
    /** Style stored as <code>int</code>. */
    private final int style;
    /** Texture stored as <code>BufferedImage</code>. */
    private final BufferedImage texture;

    /**
     * Creates a new <code>MarbleTilePanel</code>.
     *
     * @param tileAspect tile aspect (<code>TileAspect</code>)
     */
    public MarbleTilePanel(TileAspect tileAspect) {
        this(tileAspect, RANDOM.nextInt(6) + 1);
    }

    /**
     * Creates a new <code>MarbleTilePanel</code>.
     *
     * @param tileAspect tile aspect (<code>TileAspect</code>)
     * @param style style (<code>int</code>)
     */
    public MarbleTilePanel(TileAspect tileAspect, int style) {

        if (tileAspect == null) {
            throw new IllegalArgumentException(
                    "TileAspect cannot be null"
            );
        }

        if (style < 1 || style > TEXTURES.length) {
            throw new IllegalArgumentException(
                    "Invalid marble style: " + style
            );
        }

        this.tileAspect = tileAspect;
        this.style = style;
        this.texture = TEXTURES[style - 1];

        setLayout(new BorderLayout());

        setPreferredSize(
                new Dimension(TileAspect.SIZE, TileAspect.SIZE)
        );

        tileAspect.setOpaque(false);
        add(tileAspect, BorderLayout.CENTER);
    }

    /**
     * Loads the textures.
     *
     * @return the resulting <code>BufferedImage[]</code> value
     */
    private static BufferedImage[] loadTextures() {

        BufferedImage[] result = new BufferedImage[6];

        for (int i = 0; i < result.length; i++) {

            String path = "innerProy/ressources/hallwayTileAspects/marble_"
                    + (i + 1) + ".png";

            File file = utils.AppPaths.resolve(path).toFile();

            System.out.println("Loading: " + file.getAbsolutePath());

            try {

                if (!file.exists()) {
                    throw new IOException(
                            "Missing texture: " + file.getAbsolutePath()
                    );
                }

                result[i] = ImageIO.read(file);

                if (result[i] == null) {
                    throw new IOException("Invalid image: " + path);
                }

            } catch (IOException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        return result;
    }

    /**
     * Paints the component.
     *
     * @param g graphics context used for rendering
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        g.drawImage(
                texture,
                0,
                0,
                getWidth(),
                getHeight(),
                this
        );
    }

    /**
     * Returns the tile aspect.
     * Reads <code>tileAspect</code>.
     *
     * @return the tile aspect
     */
    public TileAspect getTileAspect() {
        return tileAspect;
    }

    /**
     * Returns the style.
     * Reads <code>style</code>.
     *
     * @return the style
     */
    public int getStyle() {
        return style;
    }
}