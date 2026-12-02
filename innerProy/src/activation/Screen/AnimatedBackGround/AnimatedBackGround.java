package activation.Screen.AnimatedBackGround;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.geom.AffineTransform;
import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import java.util.function.BooleanSupplier;

public class AnimatedBackGround extends JPanel {
    private BufferedImage currentFrame;
    private BufferedImage stillFrame;
    private Path stillPath;
    private boolean stillMode;
    private final ScheduledExecutorService decoder = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "MenuAnimation");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicInteger generation = new AtomicInteger();
    private ScheduledFuture<?> task;
    private static final Color INK = new Color(16, 13, 16);
    private static final Color GOLD = new Color(183, 154, 116);
    private static final int TRANSITION_MS = 3550;
    private static final double DOOR_X = .622;
    private static final double DOOR_Y = .622;
    private static final double MAX_ZOOM = 9.0;
    private static final int FRAME_MS = 16;
    private static final int REVEAL_MS = 1200;
    private static final int ASSET_WAIT_LIMIT_MS = 5000;
    private static final int LOADING_MS = 4400;
    private static final int COMPLETION_MS = 600;
    private static final String[] LOADING_MESSAGES = {
            "Loading network packets...",
            "Loading environment content...",
            "Preparing investigator profiles...",
            "Initializing the Courtyard..."
    };
    private final Timer cinematicTimer = new Timer(FRAME_MS, e -> updateCinematic());
    private boolean cinematic;
    private long cinematicStarted;
    private double cinematicProgress;
    private BufferedImage menuSnapshot;
    private Runnable cinematicFinished;
    private BooleanSupplier connectionReady = () -> true;
    private long loadingTick;
    private double loadingElapsed;
    private double completionElapsed;
    private boolean loading;
    private BufferedImage loadingBackdrop;

    public void playCinematicTransition(Runnable onFinished) {
        playCinematicTransition(() -> true, onFinished);
    }

    public void playCinematicTransition(BooleanSupplier ready, Runnable onFinished) {
        requireEdt();
        stopPlayback();
        if (currentFrame == null && stillPath != null) {
            try {
                stillFrame = ImageIO.read(stillPath.toFile());
                currentFrame = stillFrame;
            } catch (IOException ex) {
                System.err.println("Cannot load transition background: " + ex.getMessage());
            }
        }
        if (getWidth() > 0 && getHeight() > 0) {
            GraphicsConfiguration gc = getGraphicsConfiguration();
            AffineTransform device = gc == null ? new AffineTransform() : gc.getDefaultTransform();
            double sx = device.getScaleX(), sy = device.getScaleY();
            menuSnapshot = new BufferedImage(Math.max(1, (int) Math.ceil(getWidth() * sx)),
                    Math.max(1, (int) Math.ceil(getHeight() * sy)), BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = menuSnapshot.createGraphics();
            try {
                g.scale(sx, sy);
                g.setClip(0, 0, getWidth(), getHeight());
                super.paintChildren(g);
            } finally { g.dispose(); }
        }
        cinematic = true;
        cinematicStarted = System.nanoTime();
        cinematicProgress = 0;
        connectionReady = java.util.Objects.requireNonNull(ready);
        cinematicFinished = onFinished;
        cinematicTimer.start();
        repaint();
    }

    private void updateCinematic() {
        if (!cinematic) { cinematicTimer.stop(); return; }
        long now = System.nanoTime();
        if (!loading) {
            cinematicProgress = Math.min(1, elapsed(cinematicStarted) / TRANSITION_MS);
            if (cinematicProgress >= .20) menuSnapshot = null;
            if (cinematicProgress >= 1) {
                loading = true;
                loadingTick = now;
            }
            repaint();
            return;
        }
        double delta = Math.min(34, Math.max(0, (now - loadingTick) / 1_000_000.0));
        loadingTick = now;
        if (loadingElapsed < LOADING_MS) {
            loadingElapsed = Math.min(LOADING_MS, loadingElapsed + delta);
        } else if (connectionReady.getAsBoolean()) {
            completionElapsed = Math.min(COMPLETION_MS, completionElapsed + delta);
        }
        repaint();
        if (completionElapsed >= COMPLETION_MS) {
            Runnable callback = cinematicFinished;
            cinematicFinished = null;
            cinematicTimer.stop();
            if (callback != null) callback.run();
        }
    }

    private static double elapsed(long start) {
        return (System.nanoTime() - start) / 1_000_000.0;
    }

    private static double smooth(double value) {
        double t = Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }

    private static Color alpha(Color color, double opacity) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(),
                (int) Math.round(255 * Math.max(0, Math.min(1, opacity))));
    }

    public static BufferedImage captureWindow(JFrame window) {
        return captureRoot(window.getRootPane());
    }

    private static BufferedImage captureRoot(JRootPane root) {
        GraphicsConfiguration gc = root.getGraphicsConfiguration();
        AffineTransform device = gc == null ? new AffineTransform() : gc.getDefaultTransform();
        double sx = device.getScaleX(), sy = device.getScaleY();
        int w = Math.max(1, (int) Math.ceil(root.getWidth() * sx));
        int h = Math.max(1, (int) Math.ceil(root.getHeight() * sy));
        BufferedImage image = compatibleImage(gc, w, h);
        Graphics2D g = image.createGraphics();
        RepaintManager manager = RepaintManager.currentManager(root);
        boolean buffered = manager.isDoubleBufferingEnabled();
        try {
            manager.setDoubleBufferingEnabled(false);
            g.setColor(INK);
            g.fillRect(0, 0, w, h);
            g.scale(sx, sy);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            root.paint(g);
        } finally {
            g.dispose();
            manager.setDoubleBufferingEnabled(buffered);
        }
        return image;
    }

    private static BufferedImage compatibleImage(GraphicsConfiguration gc, int w, int h) {
        return gc == null ? new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
                : gc.createCompatibleImage(w, h, Transparency.OPAQUE);
    }

    private static BufferedImage fitRaster(BufferedImage source, GraphicsConfiguration gc, int w, int h) {
        if (source.getWidth() == w && source.getHeight() == h) return source;
        BufferedImage result = compatibleImage(gc, w, h);
        Graphics2D g = result.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(source, 0, 0, w, h, null);
        } finally { g.dispose(); }
        return result;
    }

    public static void revealWindow(JFrame window) {
        revealWindow(window, null, () -> true, null);
    }

    public static void revealWindow(JFrame window, BufferedImage previousFrame,
                                    BooleanSupplier assetsReady, Runnable onRevealed) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> revealWindow(window, previousFrame, assetsReady, onRevealed));
            return;
        }
        if (!window.isDisplayable()) window.addNotify();
        window.validate();
        JRootPane root = window.getRootPane();
        Component previousGlass = root.getGlassPane();
        boolean previousGlassVisible = previousGlass.isVisible();
        final double[] progress = {0};
        final long[] revealStarted = {0};
        final long[] waitingSince = {0};
        final BufferedImage[] destination = {null};
        JComponent veil = new JComponent() {
            private BufferedImage oldRaster, newRaster, newSource;
            private int rasterW, rasterH;

            @Override protected void paintComponent(Graphics graphics) {
                int w = getWidth(), h = getHeight();
                if (w <= 0 || h <= 0) return;
                double t = smooth(progress[0]);
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    if (previousFrame == null) {
                        g.setColor(alpha(INK, 1 - t));
                        g.fillRect(0, 0, w, h);
                        return;
                    }
                    AffineTransform tx = g.getTransform();
                    double sx = tx.getScaleX(), sy = tx.getScaleY();
                    if (sx <= 0 || sy <= 0 || tx.getShearX() != 0 || tx.getShearY() != 0) {
                        sx = sy = 1;
                    }
                    int dw = Math.max(1, (int) Math.ceil(w * sx));
                    int dh = Math.max(1, (int) Math.ceil(h * sy));
                    GraphicsConfiguration gc = getGraphicsConfiguration();
                    if (oldRaster == null || rasterW != dw || rasterH != dh) {
                        oldRaster = fitRaster(previousFrame, gc, dw, dh);
                        newRaster = null;
                        rasterW = dw;
                        rasterH = dh;
                    }
                    if (destination[0] != null && (newRaster == null || newSource != destination[0])) {
                        newSource = destination[0];
                        newRaster = fitRaster(newSource, gc, dw, dh);
                    }
                    // Draw in physical pixels: the curtain slides rather than scales.
                    g.scale(1 / sx, 1 / sy);
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    if (t <= 0 || newRaster == null) {
                        g.drawImage(oldRaster, 0, 0, null);
                        return;
                    }
                    int middle = dw / 2;
                    int left = (int) Math.round(middle * (1 - t));
                    int right = dw - (int) Math.round((dw - middle) * (1 - t));
                    int shiftLeft = middle - left, shiftRight = right - middle;
                    if (right > left) {
                        g.drawImage(newRaster, left, 0, right, dh, left, 0, right, dh, null);
                    }
                    if (left > 0) {
                        g.drawImage(oldRaster, 0, 0, left, dh, shiftLeft, 0, middle, dh, null);
                    }
                    if (right < dw) {
                        g.drawImage(oldRaster, right, 0, dw, dh, middle, 0, dw - shiftRight, dh, null);
                    }
                    double glow = Math.sin(Math.PI * t);
                    if (glow > .001) {
                        int band = Math.max(12, Math.min(42, dw / 50));
                        Color bright = alpha(GOLD, .85 * glow);
                        Color transparent = alpha(GOLD, 0);
                        g.setPaint(new GradientPaint(left - band, 0, transparent, left, 0, bright));
                        g.fillRect(left - band, 0, band, dh);
                        g.setPaint(new GradientPaint(right, 0, bright, right + band, 0, transparent));
                        g.fillRect(right, 0, band, dh);
                    }
                } finally { g.dispose(); }
            }
        };
        // Both scenes are cached while the curtain moves; no live lobby repaint is needed.
        veil.setOpaque(previousFrame != null);
        veil.addMouseListener(new java.awt.event.MouseAdapter() {});
        veil.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {});
        veil.addMouseWheelListener(e -> e.consume());
        root.setGlassPane(veil);
        veil.setVisible(true);
        root.doLayout();
        Runnable removeVeil = () -> {
            veil.setVisible(false);
            if (root.getGlassPane() == veil) {
                root.setGlassPane(previousGlass);
                previousGlass.setVisible(previousGlassVisible);
            }
            destination[0] = null;
            root.repaint();
        };
        Timer reveal = new Timer(FRAME_MS, null);
        reveal.setCoalesce(true);
        reveal.addActionListener(e -> {
            if (!window.isDisplayable() || !window.isShowing()) {
                reveal.stop();
                removeVeil.run();
                return;
            }
            long now = System.nanoTime();
            if (waitingSince[0] == 0) waitingSince[0] = now;
            if (revealStarted[0] == 0) {
                if (!assetsReady.getAsBoolean() && elapsed(waitingSince[0]) < ASSET_WAIT_LIMIT_MS) return;
                if (previousFrame != null) {
                    // Capture the prepared lobby once without the curtain. No EDT yield in between.
                    veil.setVisible(false);
                    try { destination[0] = captureRoot(root); }
                    finally { veil.setVisible(true); root.doLayout(); }
                }
                revealStarted[0] = System.nanoTime();
                veil.repaint();
                return;
            }
            progress[0] = Math.min(1, elapsed(revealStarted[0]) / REVEAL_MS);
            if (progress[0] >= 1) {
                reveal.stop();
                removeVeil.run();
                if (onRevealed != null) onRevealed.run();
            } else veil.repaint();
        });
        reveal.start();
        root.repaint();
    }

    public AnimatedBackGround() {
        setLayout(new BorderLayout());
        setBackground(new Color(16, 13, 16));
    }

    public void showStill(Path image) {
        requireEdt();
        stopPlayback();
        stillMode = true;
        if (image.equals(stillPath) && stillFrame != null) {
            currentFrame = stillFrame;
            repaint();
            return;
        }
        stillPath = image;
        stillFrame = null;
        currentFrame = null;
        int id = generation.get();
        task = decoder.schedule(() -> {
            try {
                BufferedImage frame = ImageIO.read(image.toFile());
                if (frame == null) throw new IOException("Invalid image: " + image);
                SwingUtilities.invokeLater(() -> {
                    if (id != generation.get()) return;
                    stillPath = image;
                    stillFrame = frame;
                    currentFrame = frame;
                    repaint();
                });
            } catch (IOException ex) {
                System.err.println("Cannot load menu background: " + ex.getMessage());
            }
        }, 0, TimeUnit.MILLISECONDS);
        repaint();
    }

    public void playLoop(Path folder, int fps) { play(folder, fps, true, null); }
    public void playOnce(Path folder, int fps, Runnable onFinished) { play(folder, fps, false, onFinished); }

    private void play(Path folder, int fps, boolean loop, Runnable onFinished) {
        requireEdt();
        if (fps <= 0) throw new IllegalArgumentException("FPS must be greater than zero");
        List<Path> frames;
        try (Stream<Path> stream = Files.list(folder)) {
            frames = stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().matches("frame_\\d+\\.jpg"))
                    .sorted().toList();
        } catch (IOException ex) {
            if (!loop && onFinished != null) {
                stopPlayback();
                SwingUtilities.invokeLater(onFinished);
                return;
            }
            throw new IllegalStateException("Cannot read animation folder: " + folder, ex);
        }
        if (frames.isEmpty()) {
            if (!loop && onFinished != null) {
                stopPlayback();
                SwingUtilities.invokeLater(onFinished);
                return;
            }
            throw new IllegalArgumentException("No frames found in folder: " + folder);
        }
        stopPlayback();
        stillMode = false;
        int id = generation.get();
        AtomicInteger position = new AtomicInteger();
        task = decoder.scheduleAtFixedRate(() -> {
            if (id != generation.get()) return;
            int index = position.getAndIncrement();
            if (loop) index %= frames.size();
            else if (index >= frames.size()) return;
            BufferedImage image = null;
            try {
                image = ImageIO.read(frames.get(index).toFile());
            } catch (IOException ex) {
                System.err.println("Cannot read frame: " + ex.getMessage());
            }
            boolean last = !loop && index == frames.size() - 1;
            BufferedImage decoded = image;
            SwingUtilities.invokeLater(() -> {
                if (id != generation.get()) return;
                if (decoded != null) { currentFrame = decoded; repaint(); }
                if (last) {
                    if (task != null) { task.cancel(false); task = null; }
                    if (onFinished != null) {
                        Timer hold = new Timer(150, e -> {
                            if (id == generation.get()) onFinished.run();
                        });
                        hold.setRepeats(false);
                        hold.start();
                    }
                }
            });
        }, 0, 1_000_000_000L / fps, TimeUnit.NANOSECONDS);
    }

    private void requireEdt() {
        if (!SwingUtilities.isEventDispatchThread())
            throw new IllegalStateException("Animation changes must run on the Swing EDT");
    }

    public void stopPlayback() {
        generation.incrementAndGet();
        cinematicTimer.stop();
        cinematic = false;
        cinematicProgress = 0;
        cinematicFinished = null;
        connectionReady = () -> true;
        loading = false;
        loadingElapsed = 0;
        completionElapsed = 0;
        loadingTick = 0;
        menuSnapshot = null;
        if (task != null) { task.cancel(false); task = null; }
    }

    public void disposePlayback() { stopPlayback(); loadingBackdrop = null; decoder.shutdownNow(); }

    @Override protected void paintComponent(Graphics graphics) {
        if (!loading || loadingElapsed < 350) super.paintComponent(graphics);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            if (loading) return;
            BufferedImage frame = currentFrame;
            if (frame != null) {
                double scale = Math.max((double) w / frame.getWidth(), (double) h / frame.getHeight());
                double t = cinematic ? smooth(cinematicProgress / .94) : 0;
                double zoom = Math.exp(Math.log(MAX_ZOOM) * t);
                double iw = frame.getWidth() * scale * zoom;
                double ih = frame.getHeight() * scale * zoom;
                double x = (w - iw) / 2.0;
                double y = (h - ih) / 2.0;
                if (cinematic) {
                    double focus = smooth(cinematicProgress / .48);
                    double dx = w / 2.0 - iw * DOOR_X;
                    double dy = h / 2.0 - ih * DOOR_Y;
                    x += (dx - x) * focus;
                    y += (dy - y) * focus;
                    x = Math.max(w - iw, Math.min(0, x));
                    y = Math.max(h - ih, Math.min(0, y));
                }
                java.awt.geom.AffineTransform transform = new java.awt.geom.AffineTransform();
                transform.translate(x, y);
                transform.scale(iw / frame.getWidth(), ih / frame.getHeight());
                g.drawImage(frame, transform, null);
            }
            if (stillMode) {
                g.setComposite(AlphaComposite.SrcOver.derive((float) (cinematic
                        ? 1 - smooth(cinematicProgress / .30) : 1)));
                g.setPaint(new LinearGradientPaint(0, 0, w, 0, new float[]{0f,.35f,.7f,1f},
                        new Color[]{new Color(16,13,16,245),new Color(16,13,16,215),new Color(16,13,16,36),new Color(16,13,16,0)}));
                g.fillRect(0,0,w,h);
                g.setPaint(new GradientPaint(0,h*.72f,new Color(16,13,16,0),0,h,new Color(16,13,16,190)));
                g.fillRect(0,0,w,h);
                g.setComposite(AlphaComposite.SrcOver);
            }
            if (cinematic) {
                double fade = smooth((cinematicProgress - .78) / .22);
                g.setColor(alpha(INK, fade));
                g.fillRect(0, 0, w, h);
            }
        } finally { g.dispose(); }
    }

    @Override protected void paintChildren(Graphics graphics) {
        if (!cinematic) { super.paintChildren(graphics); return; }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            int w = getWidth(), h = getHeight();
            if (menuSnapshot != null) {
                float opacity = (float) (1 - smooth(cinematicProgress / .20));
                g.setComposite(AlphaComposite.SrcOver.derive(opacity));
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(menuSnapshot, 0, 0, w, h, null);
                g.setComposite(AlphaComposite.SrcOver);
            }
            if (loading) paintCourtyardLoading(g, w, h);
        } finally { g.dispose(); }
    }

    private void paintCourtyardLoading(Graphics2D g, int w, int h) {
        if (w <= 0 || h <= 0) return;
        double t = Math.max(0, elapsed(cinematicStarted) - TRANSITION_MS) / 1000.0;
        float opacity = (float) smooth(loadingElapsed / 350.0);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setComposite(AlphaComposite.SrcOver.derive(opacity));
        if (loadingBackdrop == null || loadingBackdrop.getWidth() != w || loadingBackdrop.getHeight() != h) {
            loadingBackdrop = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D background = loadingBackdrop.createGraphics();
            try {
                background.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(w / 2.0, h * .45),
                        Math.max(w, h) * .68f, new float[]{0f, .52f, 1f},
                        new Color[]{new Color(53, 26, 32), new Color(25, 19, 23), INK}));
                background.fillRect(0, 0, w, h);
            } finally { background.dispose(); }
        }
        g.drawImage(loadingBackdrop, 0, 0, null);
        for (int i = 0; i < 48; i++) {
            double px = ((i * .61803398875) % 1) * w;
            double py = ((i * .4371 - t * .012 + 100) % 1) * h;
            g.setColor(alpha(GOLD, .08 + .12 * (.5 + .5 * Math.sin(t * 2 + i))));
            g.fill(new java.awt.geom.Ellipse2D.Double(px, py, i % 3 == 0 ? 2 : 1, i % 3 == 0 ? 2 : 1));
        }
        Graphics2D ui = (Graphics2D) g.create();
        try {
            double scale = Math.min(w / 1000.0, h / 600.0);
            ui.translate(w / 2.0, h / 2.0);
            ui.scale(scale, scale);
            ui.setColor(alpha(GOLD, .45));
            ui.drawRoundRect(-425, -252, 850, 504, 8, 8);
            ui.setColor(new Color(78, 48, 56));
            ui.drawRoundRect(-417, -244, 834, 488, 6, 6);
            ui.setColor(GOLD);
            ui.setFont(new Font("Monospaced", Font.PLAIN, 13));
            centered(ui, "D E U S T O   M U R D E R", 0, -199);
            ui.setColor(new Color(163, 143, 125));
            ui.setFont(new Font("Monospaced", Font.PLAIN, 10));
            centered(ui, "C O N F I D E N T I A L   I N V E S T I G A T I O N", 0, -176);

            Graphics2D emblem = (Graphics2D) ui.create();
            try {
                emblem.translate(0, -93);
                emblem.setColor(alpha(GOLD, .22));
                emblem.drawOval(-48, -48, 96, 96);
                emblem.drawOval(-55, -55, 110, 110);
                emblem.setColor(GOLD);
                emblem.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                emblem.draw(new java.awt.geom.Arc2D.Double(-55, -55, 110, 110, -(t * 110), 80, java.awt.geom.Arc2D.OPEN));
                java.awt.geom.Path2D diamond = new java.awt.geom.Path2D.Double();
                diamond.moveTo(0, -34); diamond.lineTo(26, 0); diamond.lineTo(0, 34); diamond.lineTo(-26, 0); diamond.closePath();
                emblem.draw(diamond);
                emblem.fillOval(-6, -12, 12, 12);
                emblem.fillPolygon(new int[]{-3, 3, 6, -6}, new int[]{-4, -4, 15, 15}, 4);
            } finally { emblem.dispose(); }

            ui.setColor(new Color(241, 229, 207));
            ui.setFont(new Font("Georgia", Font.PLAIN, 38));
            centered(ui, "Entering the Courtyard", 0, 12);
            boolean completing = completionElapsed > 0;
            String message = completing ? "Connection established. Welcome, Detective."
                    : loadingElapsed >= LOADING_MS ? "Waiting for server confirmation..."
                    : LOADING_MESSAGES[Math.min(LOADING_MESSAGES.length - 1,
                    (int) (loadingElapsed * LOADING_MESSAGES.length / LOADING_MS))];
            ui.setColor(new Color(163, 143, 125));
            ui.setFont(new Font("Arial", Font.PLAIN, 16));
            centered(ui, message, 0, 48);
            double progress = .95 * loadingElapsed / LOADING_MS + .05 * Math.min(1, completionElapsed / 420.0);
            int percent = (int) Math.floor(progress * 100 + 1e-8);
            int bw = 440, bh = 8, bx = -bw / 2, by = 81;
            Shape track = new java.awt.geom.RoundRectangle2D.Double(bx, by, bw, bh, bh, bh);
            ui.setColor(new Color(78, 48, 56));
            ui.fill(track);
            Graphics2D bar = (Graphics2D) ui.create();
            try {
                bar.clip(track);
                bar.setPaint(new GradientPaint(bx, by, new Color(112, 42, 54), bx + bw, by, GOLD));
                bar.fill(new java.awt.geom.RoundRectangle2D.Double(bx, by, bw * progress, bh, bh, bh));
                if (progress > .01) {
                    bar.setColor(alpha(new Color(241, 229, 207), .75));
                    bar.fill(new java.awt.geom.Rectangle2D.Double(bx + bw * progress - 2, by, 2, bh));
                }
            } finally { bar.dispose(); }
            ui.setColor(GOLD);
            ui.setFont(new Font("Monospaced", Font.BOLD, 13));
            ui.drawString("LOADING COURTYARD", bx, 115);
            String value = percent + "%";
            ui.drawString(value, bx + bw - ui.getFontMetrics().stringWidth(value), 115);
            ui.setColor(new Color(163, 143, 125));
            ui.setFont(new Font("Monospaced", Font.PLAIN, 11));
            centered(ui, "EVERYONE IS A SUSPECT", 0, 206);
        } finally { ui.dispose(); }
    }

    private static void centered(Graphics2D g, String text, int width, int baseline) {
        g.drawString(text, (width - g.getFontMetrics().stringWidth(text)) / 2, baseline);
    }
}
