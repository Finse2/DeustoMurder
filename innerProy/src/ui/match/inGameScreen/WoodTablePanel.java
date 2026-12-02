package ui.match.inGameScreen;

import javax.swing.JPanel;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/** A cached, subdued cinematic background; the board retains a warm table surface. */
public final class WoodTablePanel extends JPanel {
    private static final int TEXTURE_SIZE = 256;
    private static final TexturePaint ROOM = texture(false);
    private static final TexturePaint TABLE = texture(true);
    private final boolean table;
    private Paint light;
    private int cachedWidth = -1, cachedHeight = -1;

    public WoodTablePanel(LayoutManager layout) { this(layout, true); }
    public WoodTablePanel(LayoutManager layout, boolean table) {
        super(layout);
        this.table = table;
        setOpaque(true);
        setBackground(InvestigationSkin.INK);
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (w != cachedWidth || h != cachedHeight) {
            cachedWidth = w; cachedHeight = h;
            float radius = Math.max(1f, (float) Math.hypot(w, h) * .63f);
            light = new RadialGradientPaint(new Point2D.Float(w * .5f, h * .38f), radius,
                    new float[]{0f, .52f, 1f},
                    table ? new Color[]{new Color(112, 78, 44, 75), new Color(46, 22, 23, 25), new Color(7, 5, 9, 155)}
                            : new Color[]{new Color(84, 34, 48, 65), new Color(46, 17, 29, 25), new Color(4, 3, 8, 165)});
        }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setPaint(table ? TABLE : ROOM); g.fillRect(0, 0, w, h);
            g.setPaint(light); g.fillRect(0, 0, w, h);
            if (table && w > 16 && h > 16) {
                g.setColor(new Color(191, 157, 111, 30)); g.drawRect(5, 5, w - 11, h - 11);
            }
        } finally { g.dispose(); }
    }

    private static TexturePaint texture(boolean table) {
        BufferedImage image = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(table ? 1039 : 20261202);
        for (int y = 0; y < TEXTURE_SIZE; y++) for (int x = 0; x < TEXTURE_SIZE; x++) {
            int grain = random.nextInt(7) - 3;
            int wave = table ? (int) Math.round(2 * Math.sin(y * Math.PI / 16) + Math.sin((x + y) * Math.PI / 64)) : 0;
            int r = (table ? 33 : 20) + grain + wave;
            int gg = (table ? 22 : 14) + grain + wave;
            int b = (table ? 21 : 20) + grain + wave;
            image.setRGB(x, y, (r << 16) | (gg << 8) | b);
        }
        return new TexturePaint(image, new Rectangle(0, 0, TEXTURE_SIZE, TEXTURE_SIZE));
    }
}
