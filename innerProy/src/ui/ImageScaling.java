package ui;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/**
 * Image scaling shared by the profile picture picker and the in-game portraits.
 */
public final class ImageScaling {

    private ImageScaling() {
    }

    /**
     * Scales an image down, keeping its aspect ratio, so neither side exceeds
     * <code>maxSide</code>. Smaller images are returned unchanged.
     *
     * @param source source image (<code>BufferedImage</code>)
     * @param maxSide maximum width and height in pixels (<code>int</code>)
     * @return the source, or a bicubic ARGB copy that fits
     */
    public static BufferedImage resizeIfNecessary(BufferedImage source, int maxSide) {
        int originalWidth = source.getWidth();
        int originalHeight = source.getHeight();
        if (originalWidth <= maxSide && originalHeight <= maxSide) {
            return source;
        }

        double factor = Math.min((double) maxSide / originalWidth, (double) maxSide / originalHeight);
        int width = Math.max(1, (int) Math.round(originalWidth * factor));
        int height = Math.max(1, (int) Math.round(originalHeight * factor));
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = result.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.drawImage(source, 0, 0, width, height, null);
        g2.dispose();
        return result;
    }
}
