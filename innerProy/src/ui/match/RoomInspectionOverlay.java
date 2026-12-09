package ui.match;

import ui.settings.AnimationFrameRate;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * Represents the room inspection overlay.
 * Extends <code>JComponent</code>.
 */
public final class RoomInspectionOverlay extends JComponent {

    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = new Color(205, 169, 105);
    /** Cream stored as <code>Color</code>. */
    private static final Color CREAM = new Color(238, 222, 192);
    /** Open ms stored as <code>int</code>. */
    private static final int OPEN_MS = 480;
    /** Close ms stored as <code>int</code>. */
    private static final int CLOSE_MS = 330;
    /** Layer stored as <code>Integer</code>. */
    private static final Integer LAYER = 440;

    /** Layers stored as <code>JLayeredPane</code>. */
    private final JLayeredPane layers;
    /** Origin stored as <code>Rectangle</code>. */
    private final Rectangle origin;
    /** Photo stored as <code>BufferedImage</code>. */
    private final BufferedImage photo;
    /** Room name stored as <code>String</code>. */
    private final String roomName;
    /** Occupants stored as <code>String</code>. */
    private final String occupants;
    /** Previous focus stored as <code>Component</code>. */
    private final Component previousFocus;

    /** Timer stored as <code>Timer</code>. */
    private final Timer timer = AnimationFrameRate.timer(e -> tick());

    /** Resize listener stored as <code>ComponentAdapter</code>. */
    private final ComponentAdapter resizeListener = new ComponentAdapter() {
        @Override
        public void componentResized(ComponentEvent e) {
            resizeOverlay();
        }
    };

    /** Progress stored as <code>double</code>. */
    private double progress;
    /** Close from stored as <code>double</code>. */
    private double closeFrom;
    /** Started at stored as <code>long</code>. */
    private long startedAt;
    /** Closing stored as <code>boolean</code>. */
    private boolean closing;
    /** Disposed stored as <code>boolean</code>. */
    private boolean disposed;

    /**
     * Creates a new <code>RoomInspectionOverlay</code>.
     *
     * @param layers layers (<code>JLayeredPane</code>)
     * @param origin origin (<code>Rectangle</code>)
     * @param photo photo (<code>BufferedImage</code>)
     * @param roomName room name (<code>String</code>)
     * @param occupants occupants (<code>String</code>)
     */
    private RoomInspectionOverlay(JLayeredPane layers, Rectangle origin,
                                  BufferedImage photo, String roomName, String occupants) {
        this.layers = layers;
        this.origin = new Rectangle(origin);
        this.photo = photo;
        this.roomName = roomName;
        this.occupants = occupants;

        previousFocus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();

        setOpaque(false);
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                e.consume();
                closeAnimated();
            }
        });

        addMouseWheelListener(MouseWheelEvent::consume);

        getInputMap(WHEN_FOCUSED).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeRoom"
        );

        getActionMap().put("closeRoom", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                closeAnimated();
            }
        });
    }

    /**
     * Opens the value or state handled by this method.
     *
     * @param source source (<code>Component</code>)
     * @param roomBounds room bounds (<code>Rectangle</code>)
     * @param photo photo (<code>BufferedImage</code>)
     * @param roomName room name (<code>String</code>)
     * @param occupants occupants (<code>String</code>)
     * @return the result of the check
     */
    static boolean open(Component source, Rectangle roomBounds, BufferedImage photo,
                        String roomName, String occupants) {
        JRootPane root = SwingUtilities.getRootPane(source);

        if (root == null || !source.isShowing() || photo == null) {
            return false;
        }

        JLayeredPane layers = root.getLayeredPane();

        for (Component component : layers.getComponents()) {
            if (component instanceof RoomInspectionOverlay) {
                return false;
            }
        }

        Rectangle origin = SwingUtilities.convertRectangle(source, roomBounds, layers);

        RoomInspectionOverlay overlay = new RoomInspectionOverlay(
                layers, origin, photo, roomName, occupants
        );

        overlay.resizeOverlay();
        layers.add(overlay, LAYER, 0);
        layers.addComponentListener(overlay.resizeListener);
        layers.repaint();

        overlay.startedAt = System.nanoTime();
        overlay.timer.start();
        overlay.requestFocusInWindow();

        SwingUtilities.invokeLater(() -> {
            if (!overlay.disposed) {
                overlay.requestFocusInWindow();
            }
        });

        return true;
    }

    /**
     * Performs the resize overlay operation.
     */
    private void resizeOverlay() {
        setBounds(0, 0, layers.getWidth(), layers.getHeight());
        repaint();
    }

    /**
     * Closes the animated.
     */
    private void closeAnimated() {
        if (closing || disposed) {
            return;
        }

        closing = true;
        closeFrom = progress;
        startedAt = System.nanoTime();
        timer.restart();
    }

    /**
     * Performs the tick operation.
     */
    private void tick() {
        if (disposed || !isShowing()) {
            finish();
            return;
        }

        double t = Math.min(1, (System.nanoTime() - startedAt)
                / 1_000_000.0 / (closing ? CLOSE_MS : OPEN_MS));

        double eased = 1 - Math.pow(1 - t, 3);

        progress = closing ? closeFrom * (1 - eased) : eased;

        repaint();

        if (t >= 1) {
            timer.stop();

            if (closing) {
                finish();
            }
        }
    }

    /**
     * Returns the result of the target photo operation.
     *
     * @return the resulting <code>Rectangle2D</code> value
     */
    private Rectangle2D targetPhoto() {
        double maxW = Math.max(1, Math.min(900, getWidth() - 90));
        double maxH = Math.max(1, Math.min(520, getHeight() - 170));

        double scale = Math.min(maxW / photo.getWidth(), maxH / photo.getHeight());

        double w = photo.getWidth() * scale;
        double h = photo.getHeight() * scale;

        return new Rectangle2D.Double(
                (getWidth() - w) / 2,
                (getHeight() - h) / 2,
                w, h
        );
    }

    /**
     * Returns the result of the mix operation.
     *
     * @param a a (<code>double</code>)
     * @param b b (<code>double</code>)
     * @param t t (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        if (disposed || getWidth() <= 0 || getHeight() <= 0) {
            return;
        }

        Graphics2D g = (Graphics2D) graphics.create();

        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);

            g.setColor(new Color(8, 5, 7, (int) (215 * progress)));
            g.fillRect(0, 0, getWidth(), getHeight());

            Rectangle2D target = targetPhoto();

            double x = mix(origin.x, target.getX(), progress);
            double y = mix(origin.y, target.getY(), progress);
            double w = Math.max(1, mix(origin.width, target.getWidth(), progress));
            double h = Math.max(1, mix(origin.height, target.getHeight(), progress));

            Shape frame = new RoundRectangle2D.Double(x, y, w, h, 12, 12);

            g.setColor(new Color(0, 0, 0, (int) (120 * progress)));
            g.fill(new RoundRectangle2D.Double(x + 5, y + 8, w, h, 12, 12));

            Graphics2D imageGraphics = (Graphics2D) g.create();

            try {
                imageGraphics.clip(frame);

                imageGraphics.drawImage(
                        photo,
                        (int) Math.round(x),
                        (int) Math.round(y),
                        Math.max(1, (int) Math.round(w)),
                        Math.max(1, (int) Math.round(h)),
                        null
                );
            } finally {
                imageGraphics.dispose();
            }

            g.setColor(new Color(
                    GOLD.getRed(), GOLD.getGreen(), GOLD.getBlue(),
                    (int) (255 * progress)
            ));

            g.setStroke(new BasicStroke(2f));
            g.draw(frame);

            if (progress > .65) {
                float alpha = (float) Math.min(1, (progress - .65) / .35);
                g.setComposite(AlphaComposite.SrcOver.derive(alpha));

                int cx = getWidth() / 2;
                int top = (int) target.getY();
                int bottom = (int) target.getMaxY();

                g.setColor(GOLD);
                g.setFont(new Font("Monospaced", Font.BOLD, 12));
                center(g, "CONFIDENTIAL LOCATION / CASE FILE", cx, top - 42);

                g.setColor(CREAM);
                g.setFont(new Font("Georgia", Font.BOLD, 25));
                center(g, roomName, cx, top - 15);

                g.setFont(new Font("Georgia", Font.PLAIN, 15));
                center(g, occupants, cx, bottom + 28);

                g.setColor(GOLD);
                g.setFont(new Font("Arial", Font.PLAIN, 11));
                center(g, "CLICK / ESC TO RETURN TO THE BOARD", cx, bottom + 51);
            }
        } finally {
            g.dispose();
        }
    }

    /**
     * Performs the center operation.
     *
     * @param g graphics context used for rendering
     * @param text text (<code>String</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    private void center(Graphics2D g, String text, int x, int y) {
        FontMetrics fm = g.getFontMetrics();
        int max = Math.max(1, getWidth() - 36);

        if (fm.stringWidth(text) > max) {
            while (!text.isEmpty() && fm.stringWidth(text + "…") > max) {
                text = text.substring(0, text.length() - 1);
            }

            text += "…";
        }

        g.drawString(text, x - fm.stringWidth(text) / 2, y);
    }

    /**
     * Finishes the value or state handled by this method.
     */
    private void finish() {
        if (disposed) {
            return;
        }

        disposed = true;
        timer.stop();
        layers.removeComponentListener(resizeListener);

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
        disposed = true;
        timer.stop();
        layers.removeComponentListener(resizeListener);
        super.removeNotify();
    }
}