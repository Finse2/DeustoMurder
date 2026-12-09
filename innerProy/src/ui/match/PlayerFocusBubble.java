package ui.match;

import java.awt.*;
import java.awt.geom.*;
import java.util.Locale;

/**
 * Represents the player focus bubble.
 */
final class PlayerFocusBubble {
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = new Color(183, 154, 116);
    /** Light stored as <code>Color</code>. */
    private static final Color LIGHT = new Color(255, 221, 161);
    /** Ink stored as <code>Color</code>. */
    private static final Color INK = new Color(16, 13, 16);
    /** Text stored as <code>Color</code>. */
    private static final Color TEXT = new Color(241, 229, 207);
    /** Name font stored as <code>Font</code>. */
    private static final Font NAME_FONT = new Font("Georgia", Font.BOLD, 15);
    /** Caption font stored as <code>Font</code>. */
    private static final Font CAPTION_FONT = new Font("Monospaced", Font.PLAIN, 9);

    /**
     * Creates a new <code>PlayerFocusBubble</code>.
     */
    private PlayerFocusBubble() {}

    /**
     * Paints the atmosphere.
     *
     * @param graphics graphics (<code>Graphics</code>)
     * @param viewport viewport (<code>Rectangle</code>)
     * @param center center (<code>Point</code>)
     * @param tileSize tile size (<code>int</code>)
     * @param progress progress (<code>double</code>)
     * @param elapsedMs elapsed ms (<code>double</code>)
     */
    static void paintAtmosphere(Graphics graphics, Rectangle viewport, Point center,
                                int tileSize, double progress, double elapsedMs) {
        if (!valid(viewport, center, tileSize, progress)) return;
        double fade = ease(clamp(elapsedMs / 260, 0, 1)) * fadeOut(progress);
        if (fade <= 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.clip(viewport);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setComposite(AlphaComposite.SrcOver.derive((float) fade));
            float radius = (float) Math.max(72, tileSize * 2.8);
            g.setPaint(new RadialGradientPaint(center.x, center.y, radius,
                    new float[]{0f, .29f, .65f, 1f},
                    new Color[]{new Color(10, 7, 10, 0), new Color(10, 7, 10, 0),
                            new Color(10, 7, 10, 95), new Color(10, 7, 10, 166)}));
            g.fill(viewport);

            double pulse = .9 + .1 * Math.sin(progress * Math.PI * 4);
            double spread = Math.max(44, tileSize * 2.1);
            double top = Math.max(viewport.y - 20, center.y - Math.max(100, tileSize * 4.5));
            double landing = center.y + tileSize * .30;
            if (landing - top > 4) {
                paintBeam(g, center.x - spread, top, center.x, landing, tileSize, pulse);
                paintBeam(g, center.x + spread, top, center.x, landing, tileSize, pulse);
            }
            float halo = (float) Math.max(12, tileSize * .85);
            g.setPaint(new RadialGradientPaint(center.x, center.y, halo,
                    new float[]{0f, .55f, 1f},
                    new Color[]{new Color(255, 222, 159, 16),
                            new Color(255, 220, 147, (int) (50 * pulse)),
                            new Color(255, 220, 147, 0)}));
            g.fill(new Ellipse2D.Double(center.x - halo, center.y - halo, 2 * halo, 2 * halo));
        } finally { g.dispose(); }
    }

    /**
     * Paints the beam.
     *
     * @param g graphics context used for rendering
     * @param sx sx (<code>double</code>)
     * @param sy sy (<code>double</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param tileSize tile size (<code>int</code>)
     * @param pulse pulse (<code>double</code>)
     */
    private static void paintBeam(Graphics2D g, double sx, double sy, double x,
                                  double y, int tileSize, double pulse) {
        double width = Math.max(9, tileSize * .55);
        Path2D beam = new Path2D.Double();
        beam.moveTo(sx - 3, sy);
        beam.lineTo(sx + 3, sy);
        beam.lineTo(x + width, y);
        beam.quadTo(x, y + width * .28, x - width, y);
        beam.closePath();
        g.setPaint(new GradientPaint((float) sx, (float) sy, new Color(255, 220, 158, 0),
                (float) x, (float) y, new Color(255, 220, 158, (int) (53 * pulse))));
        g.fill(beam);
        Path2D core = new Path2D.Double();
        core.moveTo(sx, sy);
        core.lineTo(x + width * .38, y);
        core.lineTo(x - width * .38, y);
        core.closePath();
        g.setPaint(new GradientPaint((float) sx, (float) sy, new Color(255, 239, 193, 0),
                (float) x, (float) y, new Color(255, 239, 193, (int) (27 * pulse))));
        g.fill(core);
    }

    /**
     * Paints the value or state handled by this method.
     *
     * @param graphics graphics (<code>Graphics</code>)
     * @param viewport viewport (<code>Rectangle</code>)
     * @param center center (<code>Point</code>)
     * @param tileSize tile size (<code>int</code>)
     * @param nickname nickname (<code>String</code>)
     * @param progress progress (<code>double</code>)
     */
    static void paint(Graphics graphics, Rectangle viewport, Point center,
                      int tileSize, String nickname, double progress) {
        if (!valid(viewport, center, tileSize, progress) || nickname == null || nickname.isBlank()
                || viewport.width < 100 || viewport.height < 95) return;
        progress = clamp(progress, 0, 1);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.clip(viewport);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(NAME_FONT);
            FontMetrics fm = g.getFontMetrics();
            String text = nickname.toUpperCase(Locale.ROOT);
            int available = viewport.width - 56;
            if (fm.stringWidth(text) > available) {
                while (!text.isEmpty() && fm.stringWidth(text + "…") > available) {
                    text = text.substring(0, text.offsetByCodePoints(text.length(), -1));
                }
                text += "…";
            }
            int w = Math.min(viewport.width - 24, Math.max(154, fm.stringWidth(text) + 32));
            int h = 47;
            double left = viewport.x + 10, right = viewport.getMaxX() - 10;
            double top = viewport.y + 10, bottom = viewport.getMaxY() - 10;
            double r = Math.max(5, tileSize * .54);
            boolean below = center.y - r - h - 26 < top;
            double x = clamp(center.x + 17 - w / 2.0, left, right - w);
            double y = clamp(below ? center.y + r + 26 : center.y - r - h - 26, top, bottom - h);
            y = clamp(y + Math.sin(progress * Math.PI * 4) * 1.5, top, bottom - h);
            double bx = clamp(center.x, x + 12, x + w - 12);
            double by = below ? y : y + h;
            double ay = center.y + (below ? r : -r);
            double knee = (ay + by) / 2;
            double line = ease(clamp(.25 + progress / .18, 0, 1));
            double fade = fadeOut(progress);
            Path2D path = new Path2D.Double();
            path.moveTo(center.x, ay);
            path.lineTo(center.x, mix(ay, knee, Math.min(1, line * 2)));
            if (line > .5) path.lineTo(mix(center.x, bx, line * 2 - 1), mix(knee, by, line * 2 - 1));
            g.setComposite(AlphaComposite.SrcOver.derive((float) fade));
            g.setColor(INK);
            g.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(path);
            g.setColor(GOLD);
            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(path);
            g.setColor(LIGHT);
            g.fill(new Ellipse2D.Double(center.x - 2, ay - 2, 4, 4));

            double p = clamp(.35 + progress / .24, 0, 1);
            double back = 1 + 2.70158 * Math.pow(p - 1, 3) + 1.70158 * Math.pow(p - 1, 2);
            double scale = .84 + .16 * back;
            g.setComposite(AlphaComposite.SrcOver.derive((float) (fade * (.65 + .35 * p))));
            g.translate(bx, by);
            g.scale(scale, scale);
            g.translate(-bx, -by);
            RoundRectangle2D shape = new RoundRectangle2D.Double(x, y, w, h, 8, 8);
            g.setColor(new Color(0, 0, 0, 125));
            g.fill(new RoundRectangle2D.Double(x + 2, y + 3, w, h, 8, 8));
            g.setPaint(new GradientPaint((float) x, (float) y, new Color(54, 35, 40),
                    (float) x, (float) (y + h), new Color(21, 16, 19)));
            g.fill(shape);
            g.setColor(GOLD);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(shape);
            g.setColor(new Color(112, 81, 61));
            g.setStroke(new BasicStroke(.8f));
            g.draw(new RoundRectangle2D.Double(x + 4, y + 4, w - 8, h - 8, 5, 5));
            g.setColor(GOLD);
            g.fill(new Rectangle2D.Double(x + 8, y + 8, 2, h - 16));
            g.setFont(CAPTION_FONT);
            String caption = w >= 150 ? "INVESTIGATOR / FOCUS" : "INVESTIGATOR";
            FontMetrics cf = g.getFontMetrics();
            if (cf.stringWidth(caption) > w - 24) caption = "FOCUS";
            g.drawString(caption, (float) (x + 16), (float) (y + 17));
            g.setColor(new Color(112, 81, 61));
            g.draw(new Line2D.Double(x + 16, y + 22, x + w - 10, y + 22));
            g.setFont(NAME_FONT);
            g.setColor(TEXT);
            g.drawString(text, (float) (x + 16), (float) (y + 27 + fm.getAscent()));
            double spark = Math.max(0, 1 - Math.abs(progress - .33) / .14);
            if (spark > 0) {
                double sx = x + w - 5, sy = y + 5, size = 5 * spark;
                g.setColor(new Color(255, 232, 173, (int) (235 * spark)));
                g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(sx - size, sy, sx + size, sy));
                g.draw(new Line2D.Double(sx, sy - size, sx, sy + size));
            }
        } finally { g.dispose(); }
    }

    /**
     * Returns the result of the valid operation.
     *
     * @param viewport viewport (<code>Rectangle</code>)
     * @param center center (<code>Point</code>)
     * @param tileSize tile size (<code>int</code>)
     * @param progress progress (<code>double</code>)
     * @return the result of the check
     */
    private static boolean valid(Rectangle viewport, Point center, int tileSize, double progress) {
        return viewport != null && !viewport.isEmpty() && center != null && viewport.contains(center)
                && tileSize > 0 && Double.isFinite(progress) && progress < 1;
    }
    /**
     * Returns the result of the fade out operation.
     * Delegates to <code>clamp</code>.
     *
     * @param progress progress (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double fadeOut(double progress) { return clamp((1 - progress) / .20, 0, 1); }
    /**
     * Returns the result of the clamp operation.
     * Delegates to <code>Math.max</code>.
     *
     * @param value value (<code>double</code>)
     * @param min min (<code>double</code>)
     * @param max max (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double clamp(double value, double min, double max) { return Math.max(min, Math.min(max, value)); }
    /**
     * Returns the result of the mix operation.
     *
     * @param a a (<code>double</code>)
     * @param b b (<code>double</code>)
     * @param p p (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double mix(double a, double b, double p) { return a + (b - a) * p; }
    /**
     * Returns the result of the ease operation.
     *
     * @param p p (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double ease(double p) { return 1 - Math.pow(1 - p, 3); }
}
