package ui.noir;

import javax.swing.*;
import java.awt.*;
import java.awt.event.HierarchyEvent;
import java.awt.font.TextLayout;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** Resolution-independent main-menu wordmark and investigator seal. */
public final class NoirDetectiveIdentity extends JComponent {
    /** W stored as <code>int</code>. */
    private static final int W = 350, H = 166, SEAL = 116;
    /** Cx stored as <code>int</code>. */
    private static final int CX = 290, CY = 86;
    /** Intro ns stored as <code>long</code>. */
    private static final long INTRO_NS = 1_250_000_000L;
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = new Color(192, 157, 111);
    /** Light stored as <code>Color</code>. */
    private static final Color LIGHT = new Color(245, 231, 205);
    /** Dark gold stored as <code>Color</code>. */
    private static final Color DARK_GOLD = new Color(116, 79, 45);
    /** Serif stored as <code>Font</code>. */
    private static final Font SERIF = titleFont();
    /** Mono stored as <code>Font</code>. */
    private static final Font MONO = new Font("Monospaced", Font.PLAIN, 9);
    /** Timer stored as <code>Timer</code>. */
    private final Timer timer = new Timer(16, e -> tick());
    /** Motion stored as <code>boolean</code>. */
    private boolean motion = true;
    /** Epoch stored as <code>long</code>. */
    private long epoch;
    /** Introduced stored as <code>boolean</code>. */
    private boolean introduced;
    /** Top stored as <code>BufferedImage</code>. */
    private BufferedImage top, bottom, ornaments, outerRing, innerRing, sealCore;
    /** Cache scale x stored as <code>double</code>. */
    private double cacheScaleX, cacheScaleY;
    /** Cache config stored as <code>GraphicsConfiguration</code>. */
    private GraphicsConfiguration cacheConfig;

    /**
     * Creates a new <code>NoirDetectiveIdentity</code>.
     */
    public NoirDetectiveIdentity() {
        Dimension size = new Dimension(W, H);
        setPreferredSize(size);
        setMaximumSize(size);
        setMinimumSize(size);
        setAlignmentX(Component.LEFT_ALIGNMENT);
        setOpaque(false);
        setFocusable(false);
        setName("Deusto Murder — Confidential Investigation");
        timer.setCoalesce(true);
        timer.setInitialDelay(0);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
            if (isShowing()) startAnimation(true);
            else timer.stop();
        });
    }

    /**
     * Returns the result of the title font operation.
     *
     * @return the resulting <code>Font</code> value
     */
    private static Font titleFont() {
        Font georgia = new Font("Georgia", Font.PLAIN, 51);
        return georgia.getFamily().equalsIgnoreCase("Georgia") ? georgia : new Font("Serif", Font.PLAIN, 51);
    }

    /**
     * Sets the animations enabled.
     *
     * @param enabled enabled (<code>boolean</code>)
     */
    public void setAnimationsEnabled(boolean enabled) {
        if (motion == enabled) return;
        motion = enabled;
        if (!enabled) {
            timer.stop();
            introduced = true;
            repaint();
        } else if (isShowing()) startAnimation(false);
    }

    /**
     * Starts the animation.
     *
     * @param intro intro (<code>boolean</code>)
     */
    private void startAnimation(boolean intro) {
        if (!motion || !isShowing()) { introduced = true; repaint(); return; }
        epoch = System.nanoTime();
        introduced = !intro;
        GraphicsConfiguration gc = getGraphicsConfiguration();
        int refresh = gc == null ? 0 : gc.getDevice().getDisplayMode().getRefreshRate();
        int override = Integer.getInteger("deusto.menu.identityFps", 0);
        int fps = Math.max(30, Math.min(240, override > 0 ? override : refresh > 0 ? refresh : 60));
        timer.setDelay(Math.max(1, (int) Math.round(1000.0 / fps)));
        timer.start();
        repaint();
    }

    /**
     * Performs the tick operation.
     */
    private void tick() {
        if (!motion || !isShowing()) { timer.stop(); return; }
        if (!introduced) {
            introduced = System.nanoTime() - epoch >= INTRO_NS;
            repaint();
        } else {
            // Only the seal changes after the introductory title animation.
            repaint(CX - SEAL / 2 - 2, CY - SEAL / 2 - 2, SEAL + 4, SEAL + 4);
        }
    }

    /**
     * Removes the notify.
     */
    @Override public void removeNotify() {
        timer.stop();
        releaseTextures();
        super.removeNotify();
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            if (getWidth() <= 0 || getHeight() <= 0) return;
            configure(g);
            ensureTextures(g);
            double seconds = motion && epoch != 0 ? Math.max(0, (System.nanoTime() - epoch) / 1e9) : 0;
            double p = introduced || !motion || epoch == 0 ? 1 : Math.min(1, seconds / 1.25);
            drawTexture(g, ornaments, 0, 0, W, H, (float) smooth(p / .45));
            double sp = smooth((p - .05) / .70);
            double outerAngle = motion ? seconds * Math.PI / 18 : 0;
            double innerAngle = motion ? -seconds * Math.PI / 12 : 0;
            Graphics2D seal = (Graphics2D) g.create();
            try {
                seal.translate(CX, CY);
                float opacity = (float) (sp * (.86 + (motion ? .08 * Math.sin(seconds * 1.6) : 0)));
                drawTexture(seal, sealCore, -SEAL / 2, -SEAL / 2, SEAL, SEAL, (float) sp);
                drawRing(seal, outerRing, outerAngle, opacity);
                drawRing(seal, innerRing, innerAngle, opacity);
            } finally { seal.dispose(); }
            revealWord(g, top, smooth((p - .12) / .50));
            revealWord(g, bottom, smooth((p - .32) / .60));
        } finally { g.dispose(); }
    }

    /**
     * Performs the reveal word operation.
     *
     * @param g graphics context used for rendering
     * @param image image (<code>BufferedImage</code>)
     * @param p p (<code>double</code>)
     */
    private void revealWord(Graphics2D g, BufferedImage image, double p) {
        if (p <= 0) return;
        Graphics2D layer = (Graphics2D) g.create();
        try {
            layer.clip(new Rectangle2D.Double(0, 0, W * p, H));
            layer.translate(0, 4 * (1 - p));
            drawTexture(layer, image, 0, 0, W, H, (float) p);
        } finally { layer.dispose(); }
    }

    /**
     * Draws the ring.
     *
     * @param g graphics context used for rendering
     * @param texture texture (<code>BufferedImage</code>)
     * @param angle angle (<code>double</code>)
     * @param opacity opacity (<code>float</code>)
     */
    private void drawRing(Graphics2D g, BufferedImage texture, double angle, float opacity) {
        Graphics2D ring = (Graphics2D) g.create();
        try {
            ring.rotate(angle % (Math.PI * 2));
            drawTexture(ring, texture, -SEAL / 2, -SEAL / 2, SEAL, SEAL, opacity);
        } finally { ring.dispose(); }
    }

    /**
     * Draws the texture.
     *
     * @param g graphics context used for rendering
     * @param image image (<code>BufferedImage</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param alpha alpha (<code>float</code>)
     */
    private static void drawTexture(Graphics2D g, BufferedImage image, int x, int y, int w, int h, float alpha) {
        if (alpha <= 0) return;
        Composite previous = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive(Math.min(1, alpha)));
        g.drawImage(image, x, y, w, h, null);
        g.setComposite(previous);
    }

    /**
     * Ensures the textures.
     *
     * @param g graphics context used for rendering
     */
    private void ensureTextures(Graphics2D g) {
        AffineTransform tx = g.getTransform();
        double sx = Math.max(1, Math.hypot(tx.getScaleX(), tx.getShearY()));
        double sy = Math.max(1, Math.hypot(tx.getScaleY(), tx.getShearX()));
        GraphicsConfiguration gc = g.getDeviceConfiguration();
        if (top != null && cacheScaleX == sx && cacheScaleY == sy && cacheConfig == gc) return;
        releaseTextures();
        cacheScaleX = sx; cacheScaleY = sy; cacheConfig = gc;
        top = texture(W, H, a -> drawWord(a, "DEUSTO", 78, LIGHT, new Color(190, 173, 146)));
        bottom = texture(W, H, a -> drawWord(a, "MURDER", 133, new Color(222, 192, 146), DARK_GOLD));
        ornaments = texture(W, H, this::drawOrnaments);
        outerRing = texture(SEAL, SEAL, this::drawOuterRing);
        innerRing = texture(SEAL, SEAL, this::drawInnerRing);
        sealCore = texture(SEAL, SEAL, this::drawSealCore);
    }

    /**
     * Returns the result of the texture operation.
     *
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param painter painter (<code>java.util.function.Consumer&lt;Graphics2D&gt;</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    private BufferedImage texture(int w, int h, java.util.function.Consumer<Graphics2D> painter) {
        int pw = Math.max(1, (int) Math.ceil(w * cacheScaleX));
        int ph = Math.max(1, (int) Math.ceil(h * cacheScaleY));
        BufferedImage image = cacheConfig != null
                ? cacheConfig.createCompatibleImage(pw, ph, Transparency.TRANSLUCENT)
                : new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = image.createGraphics();
        try {
            g.setComposite(AlphaComposite.Clear);
            g.fillRect(0, 0, pw, ph);
            g.setComposite(AlphaComposite.SrcOver);
            g.scale(pw / (double) w, ph / (double) h);
            configure(g);
            painter.accept(g);
        } finally { g.dispose(); }
        return image;
    }

    /**
     * Performs the release textures operation.
     */
    private void releaseTextures() {
        for (BufferedImage image : new BufferedImage[]{top, bottom, ornaments, outerRing, innerRing, sealCore})
            if (image != null) image.flush();
        top = bottom = ornaments = outerRing = innerRing = sealCore = null;
        cacheConfig = null;
    }

    /**
     * Draws the word.
     *
     * @param g graphics context used for rendering
     * @param text text (<code>String</code>)
     * @param baseline baseline (<code>int</code>)
     * @param upper upper (<code>Color</code>)
     * @param lower lower (<code>Color</code>)
     */
    private static void drawWord(Graphics2D g, String text, int baseline, Color upper, Color lower) {
        Font font = SERIF.deriveFont(java.util.Map.of(java.awt.font.TextAttribute.TRACKING, .035f));
        TextLayout layout = new TextLayout(text, font, g.getFontRenderContext());
        Shape outline = layout.getOutline(null);
        Rectangle2D bounds = outline.getBounds2D();
        double scale = Math.min(1, 237 / Math.max(1, bounds.getWidth()));
        AffineTransform placement = AffineTransform.getTranslateInstance(1 - bounds.getX() * scale, baseline);
        placement.scale(scale, 1);
        Shape shape = placement.createTransformedShape(outline);
        g.setColor(new Color(0, 0, 0, 130));
        g.fill(AffineTransform.getTranslateInstance(1, 2).createTransformedShape(shape));
        g.setPaint(new GradientPaint(0, baseline - 40, upper, 0, baseline + 2, lower));
        g.fill(shape);
        g.setColor(new Color(248, 224, 185, 90));
        g.setStroke(new BasicStroke(.45f));
        g.draw(shape);
    }

    /**
     * Draws the ornaments.
     *
     * @param g graphics context used for rendering
     */
    private void drawOrnaments(Graphics2D g) {
        g.setFont(MONO);
        g.setColor(GOLD);
        g.drawString("T H E   I N V E S T I G A T I O N   B E G I N S", 1, 13);
        g.setStroke(new BasicStroke(.7f));
        g.setPaint(new GradientPaint(0, 150, new Color(190, 153, 110, 150), W, 150, new Color(190, 153, 110, 8)));
        g.draw(new Line2D.Double(1, 151, W - 1, 151));
        g.setColor(GOLD);
        diamond(g, 4, 151, 3);
        g.setFont(MONO.deriveFont(8f));
        g.setColor(new Color(177, 147, 110, 185));
        String label = "CASE / 001";
        g.drawString(label, CX - g.getFontMetrics().stringWidth(label) / 2f, 148);
    }

    /**
     * Draws the outer ring.
     *
     * @param g graphics context used for rendering
     */
    private void drawOuterRing(Graphics2D g) {
        g.translate(SEAL / 2.0, SEAL / 2.0);
        g.setStroke(new BasicStroke(.75f));
        g.setColor(new Color(190, 155, 110, 115));
        circle(g, 51); circle(g, 46);
        for (int i = 0; i < 60; i++) {
            double a = i * Math.PI / 30;
            double r = i % 5 == 0 ? 43 : 47;
            g.setColor(new Color(210, 178, 130, i % 5 == 0 ? 220 : 105));
            g.draw(new Line2D.Double(Math.cos(a) * r, Math.sin(a) * r, Math.cos(a) * 50, Math.sin(a) * 50));
        }
        g.setColor(GOLD);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            diamond(g, Math.cos(a) * 53, Math.sin(a) * 53, 3);
        }
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(-50, -50, 100, 100, 15, 41, Arc2D.OPEN));
        g.draw(new Arc2D.Double(-50, -50, 100, 100, 195, 41, Arc2D.OPEN));
    }

    /**
     * Draws the inner ring.
     *
     * @param g graphics context used for rendering
     */
    private void drawInnerRing(Graphics2D g) {
        g.translate(SEAL / 2.0, SEAL / 2.0);
        g.setColor(new Color(177, 137, 88, 130));
        g.setStroke(new BasicStroke(.75f));
        circle(g, 38); circle(g, 31);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            diamond(g, Math.cos(a) * 35, Math.sin(a) * 35, 2.5);
        }
        g.setColor(new Color(228, 198, 155, 175));
        g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 3; i++)
            g.draw(new Arc2D.Double(-38, -38, 76, 76, i * 120 + 10, 25, Arc2D.OPEN));
    }

    /**
     * Draws the seal core.
     *
     * @param g graphics context used for rendering
     */
    private void drawSealCore(Graphics2D g) {
        g.translate(SEAL / 2.0, SEAL / 2.0);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), 55,
                new float[]{0, .55f, 1}, new Color[]{new Color(30, 18, 19, 235), new Color(28, 17, 18, 220), new Color(13, 11, 12, 0)}));
        g.fill(new Ellipse2D.Double(-55, -55, 110, 110));
        g.setStroke(new BasicStroke(.8f));
        g.setColor(new Color(181, 139, 90, 150));
        Path2D frame = new Path2D.Double();
        frame.moveTo(0, -26); frame.lineTo(26, 0); frame.lineTo(0, 26); frame.lineTo(-26, 0); frame.closePath();
        g.draw(frame);
        g.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(new GradientPaint(-13, -15, LIGHT, 16, 20, DARK_GOLD));
        g.draw(new Ellipse2D.Double(-15, -16, 25, 25));
        g.setStroke(new BasicStroke(3.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(6, 6, 19, 19));
        g.setStroke(new BasicStroke(.8f));
        g.draw(new Arc2D.Double(-11, -12, 17, 17, 75, 96, Arc2D.OPEN));
        g.setColor(new Color(224, 190, 140, 180));
        g.fill(new Ellipse2D.Double(-4, -7, 4, 4));
        Path2D key = new Path2D.Double();
        key.moveTo(-2, -4); key.lineTo(-5, 2); key.lineTo(1, 2); key.closePath();
        g.fill(key);
    }

    /**
     * Performs the circle operation.
     * Delegates to <code>g.draw</code>.
     *
     * @param g graphics context used for rendering
     * @param r r (<code>double</code>)
     */
    private static void circle(Graphics2D g, double r) {
        g.draw(new Ellipse2D.Double(-r, -r, r * 2, r * 2));
    }

    /**
     * Performs the diamond operation.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param r r (<code>double</code>)
     */
    private static void diamond(Graphics2D g, double x, double y, double r) {
        Path2D p = new Path2D.Double();
        p.moveTo(x, y - r); p.lineTo(x + r, y); p.lineTo(x, y + r); p.lineTo(x - r, y); p.closePath();
        g.draw(p);
    }

    /**
     * Returns the result of the smooth operation.
     *
     * @param v v (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double smooth(double v) {
        double p = Math.max(0, Math.min(1, v));
        return p * p * (3 - 2 * p);
    }

    /**
     * Performs the configure operation.
     *
     * @param g graphics context used for rendering
     */
    private static void configure(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }
}
