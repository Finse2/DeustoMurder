

package ui.match.cardDisplayer;

import game.cosmetics.Cosmetics;


import ui.settings.AnimationFrameRate;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;


/**
 * Represents the card inspection overlay.
 * Extends <code>JComponent</code>.
 */
public final class CardInspectionOverlay extends JComponent {



    // NOIR THEME



    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD =
            new Color(205, 169, 105);


    /** Cream stored as <code>Color</code>. */
    private static final Color CREAM =
            new Color(238, 222, 192);



    // ANIMATION SETTINGS



    /** Open ms stored as <code>int</code>. */
    private static final int OPEN_MS = 850;


    /** Close ms stored as <code>int</code>. */
    private static final int CLOSE_MS = 450;


    /** Flip ms stored as <code>int</code>. */
    private static final int FLIP_MS = 800;


    /** Layer stored as <code>Integer</code>. */
    private static final Integer LAYER = 570;



    // COMPONENTS



    /** Source stored as <code>CardRenderer</code>. */
    private final CardRenderer source;


    /** Layers stored as <code>JLayeredPane</code>. */
    private final JLayeredPane layers;


    /** Previous focus stored as <code>Component</code>. */
    private final Component previousFocus;


    /** Timer stored as <code>Timer</code>. */
    private final Timer timer = AnimationFrameRate.timer(e -> tick());


    /** Resize listener stored as <code>ComponentAdapter</code>. */
    private final ComponentAdapter resizeListener =
            new ComponentAdapter() {


                @Override
                public void componentResized(
                        ComponentEvent e
                ) {


                    resizeOverlay();
                }
            };


    /** Source listener stored as <code>HierarchyListener</code>. */
    private final HierarchyListener sourceListener =
            e -> {


                if ((e.getChangeFlags()
                        & HierarchyEvent.SHOWING_CHANGED) != 0


                        && !sourceIsShowing()) {


                    disposeOverlay();
                }
            };



    // ANIMATION STATE


    /** Motion start stored as <code>long</code>. */
    private long motionStart;


    /** Flip start stored as <code>long</code>. */
    private long flipStart;


    /** Openness stored as <code>double</code>. */
    private double openness;


    /** Motion from stored as <code>double</code>. */
    private double motionFrom;


    /** Angle stored as <code>double</code>. */
    private double angle;


    /** Flip from stored as <code>double</code>. */
    private double flipFrom;


    /** Flip to stored as <code>double</code>. */
    private double flipTo;


    /** Tilt x stored as <code>double</code>. */
    private double tiltX;


    /** Tilt y stored as <code>double</code>. */
    private double tiltY;


    /** Target x stored as <code>double</code>. */
    private double targetX;


    /** Target y stored as <code>double</code>. */
    private double targetY;


    /** Closing stored as <code>boolean</code>. */
    private boolean closing;


    /** Flipping stored as <code>boolean</code>. */
    private boolean flipping;


    /** Disposed stored as <code>boolean</code>. */
    private boolean disposed;


    /** Hit shape stored as <code>Shape</code>. */
    private Shape hitShape;



    // CONSTRUCTOR



    /**
     * Creates a new <code>CardInspectionOverlay</code>.
     *
     * @param source source (<code>CardRenderer</code>)
     * @param layers layers (<code>JLayeredPane</code>)
     */
    private CardInspectionOverlay(


            CardRenderer source,


            JLayeredPane layers


    ) {


        this.source = source;


        this.layers = layers;


        previousFocus = KeyboardFocusManager
                .getCurrentKeyboardFocusManager()
                .getFocusOwner();


        setOpaque(false);


        setFocusable(true);


        setFocusTraversalKeysEnabled(false);


        // MOUSE INTERACTION


        MouseAdapter mouse = new MouseAdapter() {


            @Override
            public void mouseMoved(MouseEvent e) {


                boolean inside = hitShape != null
                        && hitShape.contains(e.getPoint());


                setCursor(Cursor.getPredefinedCursor(


                        inside


                                ? Cursor.HAND_CURSOR


                                : Cursor.DEFAULT_CURSOR
                ));


                Rectangle2D r = targetCard();


                targetX = inside


                        ? clampSigned(


                        (e.getX() - r.getCenterX())
                                / Math.max(
                                1,
                                r.getWidth() / 2
                        )
                )


                        : 0;


                targetY = inside


                        ? clampSigned(


                        (e.getY() - r.getCenterY())
                                / Math.max(
                                1,
                                r.getHeight() / 2
                        )
                )


                        : 0;


                if (!timer.isRunning()) {


                    timer.start();
                }
            }


            @Override
            public void mouseExited(MouseEvent e) {


                targetX = 0;


                targetY = 0;


                if (!disposed && !timer.isRunning()) {


                    timer.start();
                }
            }


            @Override
            public void mouseClicked(MouseEvent e) {


                if (!SwingUtilities.isLeftMouseButton(e)
                        || closing
                        || openness < 0.99) {


                    return;
                }


                if (hitShape != null
                        && hitShape.contains(e.getPoint())) {


                    flip();


                } else {


                    closeAnimated();
                }
            }


            @Override
            public void mouseWheelMoved(
                    MouseWheelEvent e
            ) {


                e.consume();
            }
        };


        addMouseListener(mouse);


        addMouseMotionListener(mouse);


        addMouseWheelListener(mouse);


        // KEYBOARD CONTROLS


        bindKey(


                KeyEvent.VK_ESCAPE,


                "closeInspection",


                this::closeAnimated
        );


        bindKey(


                KeyEvent.VK_SPACE,


                "flipInspection",


                this::flip
        );


        bindKey(


                KeyEvent.VK_ENTER,


                "flipInspectionEnter",


                this::flip
        );
    }



    // OPEN INSPECTION



    /**
     * Opens the value or state handled by this method.
     *
     * @param source source (<code>CardRenderer</code>)
     */
    static void open(CardRenderer source) {


        JRootPane root =
                SwingUtilities.getRootPane(source);


        if (root == null || !source.isShowing()) {


            return;
        }


        JLayeredPane layers =
                root.getLayeredPane();


        // Prevent duplicate overlays.


        for (Component component : layers.getComponents()) {


            if (component instanceof CardInspectionOverlay) {


                return;
            }
        }


        CardInspectionOverlay overlay =
                new CardInspectionOverlay(
                        source,
                        layers
                );


        // Load banner and curtain texture once.


        BackAssets.preload();


        layers.add(
                overlay,
                LAYER,
                0
        );


        layers.addComponentListener(
                overlay.resizeListener
        );


        source.addHierarchyListener(
                overlay.sourceListener
        );


        overlay.resizeOverlay();


        source.setInspectionOpen(true);


        overlay.motionStart = System.nanoTime();


        overlay.timer.start();


        overlay.requestFocusInWindow();


        SwingUtilities.invokeLater(() -> {


            if (!overlay.disposed) {


                overlay.requestFocusInWindow();
            }
        });
    }



    // KEYBOARD BINDINGS



    /**
     * Performs the bind key operation.
     *
     * @param key key (<code>int</code>)
     * @param name name (<code>String</code>)
     * @param callback callback (<code>Runnable</code>)
     */
    private void bindKey(


            int key,


            String name,


            Runnable callback


    ) {


        getInputMap(WHEN_FOCUSED).put(


                KeyStroke.getKeyStroke(key, 0),


                name
        );


        getActionMap().put(


                name,


                new AbstractAction() {


                    @Override
                    public void actionPerformed(
                            ActionEvent e
                    ) {


                        callback.run();
                    }
                }
        );
    }



    // WINDOW MANAGEMENT



    /**
     * Returns the result of <code>source.isShowing</code>.
     *
     * @return the result of the check
     */
    private boolean sourceIsShowing() {


        return source.isShowing();
    }


    /**
     * Performs the resize overlay operation.
     */
    private void resizeOverlay() {


        setBounds(


                0,


                0,


                layers.getWidth(),


                layers.getHeight()
        );


        repaint();
    }



    // FLIP ANIMATION



    /**
     * Performs the flip operation.
     */
    private void flip() {


        if (disposed
                || closing
                || flipping
                || openness < 0.99) {


            return;
        }


        flipFrom = angle;


        flipTo = angle < Math.PI / 2


                ? Math.PI


                : 0;


        flipStart = System.nanoTime();


        flipping = true;


        timer.start();
    }



    // CLOSE ANIMATION



    /**
     * Closes the animated.
     */
    private void closeAnimated() {


        if (disposed || closing) {


            return;
        }


        closing = true;


        motionFrom = openness;


        motionStart = System.nanoTime();


        targetX = 0;


        targetY = 0;


        flipping = false;


        flipFrom = angle;


        timer.start();
    }


    // ANIMATION LOOP


    /**
     * Performs the tick operation.
     */
    private void tick() {


        if (disposed) {


            timer.stop();


            return;
        }


        if (!isShowing() || !sourceIsShowing()) {


            disposeOverlay();


            return;
        }


        long now = System.nanoTime();


        double t = clamp(


                (now - motionStart)
                        / 1_000_000.0


                        / (closing
                        ? CLOSE_MS
                        : OPEN_MS)
        );


        if (closing) {


            openness =
                    motionFrom * (1 - smooth(t));


            angle =
                    flipFrom * (1 - smooth(t));


            if (t >= 1) {


                disposeOverlay();


                return;
            }


        } else {


            // Cubic ease-out.


            openness =
                    1 - Math.pow(1 - t, 3);


            if (flipping) {


                double f = clamp(


                        (now - flipStart)


                                / 1_000_000.0


                                / FLIP_MS
                );


                angle = lerp(


                        flipFrom,


                        flipTo,


                        smooth(f)
                );


                if (f >= 1) {


                    angle = flipTo;


                    flipping = false;
                }
            }
        }


        // Smooth mouse movement.


        tiltX += (targetX - tiltX) * 0.16;


        tiltY += (targetY - tiltY) * 0.16;


        repaint();


        // Avoid running the timer unnecessarily.


        if (!closing


                && t >= 1


                && !flipping


                && Math.abs(tiltX - targetX) < 0.002


                && Math.abs(tiltY - targetY) < 0.002) {


            tiltX = targetX;


            tiltY = targetY;


            timer.stop();
        }
    }


    // TARGET CARD SIZE


    /**
     * Returns the result of the target card operation.
     *
     * @return the resulting <code>Rectangle2D</code> value
     */
    private Rectangle2D targetCard() {


        double availableHeight = Math.max(


                1,


                getHeight() - 150.0
        );


        double h = Math.min(


                570,


                Math.min(


                        availableHeight,


                        getWidth() * 0.72


                                * source.height


                                / Math.max(
                                1.0,
                                source.width
                        )
                )
        );


        double w = h * source.width


                / Math.max(
                1.0,
                source.height
        );


        return new Rectangle2D.Double(


                (getWidth() - w) / 2,


                (getHeight() - h) / 2,


                w,


                h
        );
    }


    // CINEMATIC RENDERING


    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override
    protected void paintComponent(Graphics graphics) {


        super.paintComponent(graphics);


        if (disposed


                || getWidth() <= 0
                || getHeight() <= 0
                || !sourceIsShowing()) {


            return;
        }


        Graphics2D g = (Graphics2D) graphics.create();


        try {


            quality(g);


            int w = getWidth();


            int h = getHeight();


            // DARK BACKGROUND


            g.setColor(new Color(

                    7,

                    5,

                    6,

                    (int) (210 * openness)
            ));


            g.fillRect(0, 0, w, h);


            // CINEMATIC SPOTLIGHT


            float radius = Math.max(
                    1,
                    Math.min(w, h) * 0.54f
            );


            g.setPaint(new RadialGradientPaint(


                    w / 2f,


                    h / 2f,


                    radius,


                    new float[]{
                            0f,
                            0.55f,
                            1f
                    },


                    new Color[]{


                            new Color(208, 151, 73, (int) (42 * openness)
                            ),


                            new Color(
                                    106,
                                    47,
                                    38,
                                    (int) (19 * openness)
                            ),


                            new Color(0, 0, 0, 0)
                    }
            ));


            g.fillRect(0, 0, w, h);



            // CARD POSITION


            Rectangle2D target = targetCard();


            Point origin = SwingUtilities.convertPoint(

                    source,

                    source.inspectionCenter(),

                    layers
            );


            double cx = lerp(

                    origin.x,

                    target.getCenterX(),

                    openness
            );


            double cy = lerp(

                    origin.y,


                    target.getCenterY(),

                    openness
            );


            double scale = lerp(
                    1,
                    target.getWidth() / Math.max(1.0, source.width
                    ),

                    openness
            );


            // ROTATION AND MOUSE TILT


            double roll = Math.toRadians(


                    lerp(


                            source.rotationDegrees,


                            tiltX * 2.7,

                            openness
                    )
            );


            AffineTransform transform =
                    new AffineTransform();


            transform.translate(cx, cy);


            transform.rotate(roll);


            transform.shear(


                    tiltX * 0.032 * openness,


                    tiltY * 0.018 * openness
            );


            // Horizontal scale simulates a 3D flip.


            transform.scale(


                    scale * Math.max(


                            0.025,


                            Math.abs(Math.cos(angle))
                    ),


                    scale * (1 - 0.025 * Math.abs(tiltY) * openness
                    )
            );


            transform.translate(
                    -source.width / 2.0,
                    -source.height / 2.0
            );


            // Detect clicks on the transformed card.


            hitShape = transform.createTransformedShape(

                    new RoundRectangle2D.Double(
                            0,
                            0,
                            source.width,
                            source.height,
                            10,
                            10
                    )
            );


            // RENDER CARD


            Graphics2D cardGraphics = (Graphics2D) g.create();


            try {
                cardGraphics.transform(transform);


                // Display front or back depending
                // on the current rotation.


                source.paintInspectionFace(
                        cardGraphics,
                        angle > Math.PI / 2
                );


                // DYNAMIC GOLDEN REFLECTION


                Shape shape =
                        new RoundRectangle2D.Double(0, 0, source.width, source.height, 10, 10);


                cardGraphics.clip(shape);

                float lightX = (float) (source.width * (0.5 + 0.4 * tiltX));


                float lightY = (float) (source.height * (0.5 + 0.4 * tiltY));


                cardGraphics.setPaint(

                        new RadialGradientPaint(
                                lightX,
                                lightY,
                                Math.max(1, source.height * 0.52f
                                ),

                                new float[]{0, 1},

                                new Color[]{
                                        new Color(255, 215, 145, (int) (28 * openness)),
                                        new Color(255, 215, 145, 0)

                                }
                        )
                );


                cardGraphics.fill(shape);


            } finally {


                cardGraphics.dispose();
            }


            // CINEMATIC TITLE AND CONTROLS


            if (openness > 0.65) {
                g.setComposite(AlphaComposite.SrcOver.derive((float) clamp((openness - 0.65) / 0.35))
                );


                g.setColor(GOLD);


                g.setFont(new Font("Georgia", Font.PLAIN, 13));


                int titleY = Math.max(23, (int) target.getY() - 31);


                center(
                        g,
                        "C O N F I D E N T I A L   E V I D E N C E",
                        w / 2,
                        titleY
                );


                g.drawLine(
                        w / 2 - 105,
                        titleY + 9,
                        w / 2 + 105,
                        titleY + 9
                );


                int footerY = Math.min(h - 27, (int) target.getMaxY() + 31);

                g.setColor(CREAM);


                g.setFont(new Font("Georgia", Font.BOLD, 15));


                center(
                        g,
                        angle > Math.PI / 2 ? "CASE FILE · REVERSE" : "EVIDENCE · FRONT", w / 2,
                        footerY
                );
                g.setColor(GOLD);

                g.setFont(new Font("Arial", Font.PLAIN, 11));

                center(
                        g,
                        "CLICK / SPACE TO FLIP"
                                + "     ·     "
                                + "ESC / CLICK OUTSIDE TO CLOSE",
                        w / 2,
                        footerY + 18
                );
            }

        } finally {
            g.dispose();
        }
    }


    // CLEANUP


    /**
     * Performs the dispose overlay operation.
     */
    private void disposeOverlay() {

        if (disposed) {
            return;
        }

        disposed = true;

        timer.stop();

        layers.removeComponentListener(
                resizeListener
        );

        source.removeHierarchyListener(
                sourceListener
        );

        source.setInspectionOpen(false);

        if (getParent() == layers) {
            layers.remove(this);
        }
        layers.revalidate();

        layers.repaint();

        if (previousFocus != null && previousFocus.isShowing()) {

            previousFocus.requestFocusInWindow();
        }
    }


    /**
     * Removes the notify.
     */
    @Override
    public void removeNotify() {

        if (!disposed) {

            disposed = true;

            timer.stop();

            layers.removeComponentListener(
                    resizeListener
            );

            source.removeHierarchyListener(
                    sourceListener
            );

            source.setInspectionOpen(false);
        }


        super.removeNotify();
    }


    // RENDERING QUALITY


    /**
     * Performs the quality operation.
     *
     * @param g graphics context used for rendering
     */
    private static void quality(Graphics2D g) {


        g.setRenderingHint(


                RenderingHints.KEY_ANTIALIASING,


                RenderingHints.VALUE_ANTIALIAS_ON
        );


        g.setRenderingHint(


                RenderingHints.KEY_INTERPOLATION,


                RenderingHints.VALUE_INTERPOLATION_BICUBIC
        );


        g.setRenderingHint(


                RenderingHints.KEY_TEXT_ANTIALIASING,


                RenderingHints.VALUE_TEXT_ANTIALIAS_ON
        );
    }


    // MATHEMATICAL UTILITIES


    /**
     * Returns the result of the clamp operation.
     * Delegates to <code>Math.max</code>.
     *
     * @param t t (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double clamp(double t) {


        return Math.max(0, Math.min(1, t));
    }


    /**
     * Returns the result of the clamp signed operation.
     * Delegates to <code>Math.max</code>.
     *
     * @param t t (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double clampSigned(double t) {


        return Math.max(-1, Math.min(1, t));
    }


    /**
     * Returns the result of the lerp operation.
     *
     * @param a a (<code>double</code>)
     * @param b b (<code>double</code>)
     * @param t t (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double lerp(
            double a,
            double b,
            double t
    ) {
        return a + (b - a) * t;
    }


    /**
     * Returns the result of the smooth operation.
     *
     * @param t t (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double smooth(double t) {

        return t * t * (3 - 2 * t);
    }


    /**
     * Performs the center operation.
     * Delegates to <code>g.drawString</code>.
     *
     * @param g graphics context used for rendering
     * @param text text (<code>String</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    private static void center(
            Graphics2D g,
            String text,
            int x,
            int y


    ) {


        g.drawString(
                text,
                x - g.getFontMetrics()
                        .stringWidth(text) / 2, y
        );
    }


    // CARD REVERSE


    /**
     * Paints the back.
     *
     * @param graphics graphics (<code>Graphics2D</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param radius radius (<code>double</code>)
     */
    static void paintBack(
            Graphics2D graphics,
            double x,
            double y,
            int w,
            int h,
            double radius


    ) {
        if (Cosmetics.customBack()) { Cosmetics.paintBack(graphics, x, y, w, h); return; }



        if (w <= 0 || h <= 0) {
            return;
        }


        Graphics2D g = (Graphics2D) graphics.create();


        try {


            quality(g);


            Shape shape =
                    new RoundRectangle2D.Double(
                            x,
                            y,
                            w,
                            h,
                            radius,
                            radius
                    );


            g.clip(shape);


            // BURGUNDY BACKGROUND


            g.setPaint(new GradientPaint(

                    (float) x,
                    (float) y,
                    new Color(72, 20, 30),
                    (float) x,
                    (float) (y + h),
                    new Color(16, 8, 11)
            ));


            g.fill(shape);


            // ORIGINAL CURTAIN TEXTURE


            if (BackAssets.TEXTURE != null) {


                drawImage(
                        g,
                        BackAssets.TEXTURE,
                        x,
                        y,
                        w,
                        h,
                        true
                );
            }


            // CINEMATIC GRADIENT


            g.setPaint(new GradientPaint(

                    (float) x,

                    (float) y,

                    new Color(0, 0, 0, 25),

                    (float) (x + w),

                    (float) (y + h),

                    new Color(0, 0, 0, 130)
            ));


            g.fill(shape);


            // DOUBLE GOLD FRAME


            double inset = Math.max(3, w * 0.055
            );


            g.setColor(GOLD);


            g.setStroke(new BasicStroke(1.3f));

            g.draw(new RoundRectangle2D.Double(
                    x + inset,
                    y + inset,
                    w - 2 * inset,
                    h - 2 * inset,

                    radius,
                    radius
            ));
            g.setColor(new Color(205, 169, 105, 110));

            g.setStroke(new BasicStroke(0.7f));

            g.draw(new RoundRectangle2D.Double(
                    x + inset + 3,
                    y + inset + 3,
                    w - 2 * inset - 6,
                    h - 2 * inset - 6,
                    radius,
                    radius
            ));


            // ORIGINAL DEUSTOMURDER BANNER


            if (BackAssets.LOGO != null) {


                drawImage(

                        g,
                        BackAssets.LOGO,
                        x + w * 0.09,
                        y + h * 0.24,
                        w * 0.82,
                        h * 0.52,
                        false
                );


            } else {

                // Fallback if the image is missing.

                g.setColor(CREAM);

                g.setFont(new Font("Georgia", Font.BOLD, Math.max(9, w / 7)
                ));


                center(
                        g,
                        "DEUSTO",
                        (int) (x + w / 2),
                        (int) (y + h * 0.48)
                );


                center(
                        g,
                        "MURDER",
                        (int) (x + w / 2),
                        (int) (y + h * 0.60)
                );
            }


            // DECORATIVE TEXT


            g.setColor(GOLD);
            g.setFont(new Font("Georgia", Font.PLAIN, Math.max(7, w / 13)));

            center(
                    g,
                    "CASE FILE",
                    (int) (x + w / 2),
                    (int) (y + h * 0.17)
            );
            center(
                    g,
                    "CLASSIFIED",
                    (int) (x + w / 2),
                    (int) (y + h * 0.87)
            );


        } finally {g.dispose();}


        // OUTER METALLIC FRAME


        Graphics2D frame = (Graphics2D) graphics.create();


        try {
            quality(frame);
            frame.setColor(GOLD);
            frame.setStroke(new BasicStroke(1.7f));
            frame.draw(new RoundRectangle2D.Double(

                    x,
                    y,
                    w,
                    h,
                    radius,
                    radius
            ));
        } finally {
            frame.dispose();
        }
    }


    // IMAGE RENDERING


    /**
     * Draws the image.
     *
     * @param g graphics context used for rendering
     * @param image image (<code>BufferedImage</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param w w (<code>double</code>)
     * @param h h (<code>double</code>)
     * @param cover cover (<code>boolean</code>)
     */
    private static void drawImage(
            Graphics2D g,
            BufferedImage image,
            double x,
            double y,
            double w,
            double h,
            boolean cover
    ) {
        double scale = cover
                ? Math.max(
                w / image.getWidth(),
                h / image.getHeight()
        ) : Math.min(
                w / image.getWidth(),
                h / image.getHeight()
        );
        AffineTransform transform = new AffineTransform();

        transform.translate(
                x + (w - image.getWidth() * scale) / 2,

                y + (h - image.getHeight() * scale) / 2
        );
        transform.scale(scale, scale);
        g.drawImage(
                image,
                transform,
                null
        );
    }


    // RESOURCE CACHE


    /**
     * Represents the back assets.
     */
    private static final class BackAssets {

        /** Logo stored as <code>BufferedImage</code>. */
        static final BufferedImage LOGO = load("deustomurder_logo.png");

        /** Texture stored as <code>BufferedImage</code>. */
        static final BufferedImage TEXTURE = load("curtain/curtain_texture.png");

        /**
         * Performs the preload operation.
         */
        static void preload() {

            // Class initialization loads and caches
            // both images only once.
        }


        /**
         * Loads the value or state handled by this method.
         *
         * @param name name (<code>String</code>)
         * @return the resulting <code>BufferedImage</code> value
         */
        private static BufferedImage load(String name) {

            // First try the application classpath.

            try (
                    InputStream in = CardInspectionOverlay.class.getResourceAsStream("/" + name)
            ) {
                if (in != null) {
                    BufferedImage image = ImageIO.read(in);
                    if (image != null) {
                        return image;
                    }
                }

            } catch (IOException ignored) {
            }


            // Fallback for execution from IntelliJ.

            Path[] possiblePaths = {

                    utils.AppPaths.resolve(
                            "innerProy",
                            "ressources",
                            name
                    ),
                    utils.AppPaths.resolve(
                            "ressources",
                            name)
            };


            for (Path path : possiblePaths) {
                if (Files.isRegularFile(path)) {

                    try {
                        BufferedImage image = ImageIO.read(path.toFile());

                        if (image != null) {
                            return image;
                        }

                    } catch (IOException ignored) {

                    }
                }
            }
            System.err.println(
                    "[CARD INSPECTION] Resource not found: " + name
            );
            return null;
        }
    }
}
