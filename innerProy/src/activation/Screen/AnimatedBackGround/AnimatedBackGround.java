package activation.Screen.AnimatedBackGround;

import javax.imageio.ImageIO;
import javax.sound.sampled.*;
import java.awt.event.HierarchyEvent;
import java.awt.geom.Path2D;
import java.util.Random;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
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
    private static final double WALK_CYCLE_SECONDS = 18.0;
    private static final double WALK_MIN_ZOOM = 1.24;
    private static final double MAX_ZOOM = 2.05;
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
    private BufferedImage sceneTexture;
    private byte[] shadeMask;
    private record Camera(double zoom, double x, double y, double parallax, double advance, double focus) {}
    private BufferedImage walkCache, cameraRaster, cachedTexture;
    private int rasterWidth, rasterHeight;
    private int[] walkPixels, cameraPixels, samplePixels, columns, weights, rowA, rowB;
    private BufferedImage sampleSource;

    private static final Path RAIN_AUDIO = Path.of("innerProy", "ressources", "audio", "menu_rain.wav");
    private boolean motionEnabled = true;
    private final Timer atmosphereTimer = new Timer(FRAME_MS, e -> {
        if (!isShowing() || cinematic || !stillMode || !motionEnabled) {
            ((Timer) e.getSource()).stop();
        } else repaint();
    });
    private long atmosphereStarted = System.nanoTime();
    private double frozenTime;
    private double entryTime;
    private final double[][] rain = new double[128][5];
    private final ExecutorService audioLoader = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Menu rain audio");
        thread.setDaemon(true);
        return thread;
    });
    private Clip rainClip;
    private boolean audioLoading, disposed, audioFailed, muted;
    private int rainVolume = 80;

    public void setAmbientPreferences(int soundVolume, boolean muted, boolean animations) {
        requireEdt();
        this.rainVolume = Math.max(0, Math.min(100, soundVolume));
        this.muted = muted;
        if (motionEnabled != animations) {
            if (!animations) frozenTime = atmosphereTime();
            else atmosphereStarted = System.nanoTime() - (long) (frozenTime * 1_000_000_000L);
            motionEnabled = animations;
        }
        syncAtmosphere();
        repaint();
    }

    private double atmosphereTime() {
        return motionEnabled ? (System.nanoTime() - atmosphereStarted) / 1_000_000_000.0 : frozenTime;
    }

    private void syncAtmosphere() {
        boolean active = !disposed && isShowing() && stillMode && !cinematic && currentFrame != null;
        if (active && motionEnabled) {
            if (!atmosphereTimer.isRunning()) atmosphereTimer.start();
        } else atmosphereTimer.stop();
        boolean audible = !disposed && isShowing() && stillMode && currentFrame != null
                && (!cinematic || (!loading && cinematicProgress < .98)) && !muted && rainVolume > 0;
        if (rainClip == null && audible && !audioLoading && !audioFailed) {
            audioLoading = true;
            audioLoader.execute(() -> {
                Clip loaded = null;
                try (AudioInputStream input = AudioSystem.getAudioInputStream(RAIN_AUDIO.toFile())) {
                    loaded = AudioSystem.getClip();
                    loaded.open(input);
                } catch (Exception ex) {
                    if (loaded != null) loaded.close();
                    loaded = null;
                    System.err.println("Menu rain audio unavailable: " + ex.getMessage());
                }
                Clip result = loaded;
                SwingUtilities.invokeLater(() -> {
                    audioLoading = false;
                    if (disposed) { if (result != null) result.close(); return; }
                    rainClip = result;
                    audioFailed = result == null;
                    syncAtmosphere();
                });
            });
        }
        if (rainClip == null) return;
        if (rainClip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) rainClip.getControl(FloatControl.Type.MASTER_GAIN);
            double envelope = cinematic ? 1 - smooth((cinematicProgress - .62) / .36) : 1;
            float db = (float) (20 * Math.log10(Math.max(.001, .65 * rainVolume / 100.0 * envelope)));
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
        }
        if (audible) {
            if (!rainClip.isRunning()) rainClip.loop(Clip.LOOP_CONTINUOUSLY);
        } else rainClip.stop();
    }

    private void stopAtmosphere() {
        atmosphereTimer.stop();
        if (rainClip != null) rainClip.stop();
    }

    private static BufferedImage prepareSceneTexture(BufferedImage source) {
        // Keep the genuine source resolution. The native walking cache is resampled once.
        BufferedImage result = new BufferedImage(source.getWidth(),
                source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(source, 0, 0, result.getWidth(), result.getHeight(), null);
        } finally { g.dispose(); }
        result.setAccelerationPriority(1f);
        return result;
    }

    public void playCinematicTransition(Runnable onFinished) {
        playCinematicTransition(() -> true, onFinished);
    }

    public void playCinematicTransition(BooleanSupplier ready, Runnable onFinished) {
        requireEdt();
        entryTime = atmosphereTime();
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
        syncAtmosphere();
        repaint();
    }

    private void updateCinematic() {
        if (!cinematic) { cinematicTimer.stop(); return; }
        long now = System.nanoTime();
        if (!loading) {
            cinematicProgress = Math.min(1, elapsed(cinematicStarted) / TRANSITION_MS);
            if (cinematicProgress >= .20) menuSnapshot = null;
            if (cinematicProgress > .62 && rainClip != null) syncAtmosphere();
            if (cinematicProgress >= 1) {
                loading = true;
                loadingTick = now;
                syncAtmosphere();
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
        setBackground(INK);
        setDoubleBuffered(true);
        atmosphereTimer.setCoalesce(true);
        cinematicTimer.setCoalesce(true);
        Random random = new Random(2026);
        for (double[] drop : rain) {
            drop[0] = random.nextDouble(); drop[1] = random.nextDouble();
            drop[2] = .45 + random.nextDouble() * .95;
            drop[3] = .5 + random.nextDouble() * .8;
            drop[4] = random.nextDouble();
        }
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) syncAtmosphere();
        });
    }

    public void showStill(Path image) {
        requireEdt();
        stopPlayback();
        stillMode = true;
        if (image.equals(stillPath) && stillFrame != null) {
            currentFrame = stillFrame;
            syncAtmosphere();
            repaint();
            return;
        }
        stillPath = image;
        stillFrame = null;
        sceneTexture = null;
        walkCache = cachedTexture = sampleSource = null;
        currentFrame = null;
        int id = generation.get();
        task = decoder.schedule(() -> {
            try {
                BufferedImage frame = ImageIO.read(image.toFile());
                if (frame == null) throw new IOException("Invalid image: " + image);
                BufferedImage texture = prepareSceneTexture(frame);
                SwingUtilities.invokeLater(() -> {
                    if (id != generation.get()) return;
                    stillPath = image;
                    stillFrame = frame;
                    currentFrame = frame;
                    sceneTexture = texture;
                    syncAtmosphere();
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
        stopAtmosphere();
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

    public void disposePlayback() {
        disposed = true;
        stopPlayback();
        loadingBackdrop = sceneTexture = walkCache = cameraRaster = cachedTexture = sampleSource = null;
        shadeMask = null;
        walkPixels = cameraPixels = samplePixels = columns = weights = rowA = rowB = null;
        if (rainClip != null) { rainClip.close(); rainClip = null; }
        audioLoader.shutdownNow();
        decoder.shutdownNow();
    }

    private static Camera walkingCamera(double time) {
        double orbit = 2 * Math.PI * time / WALK_CYCLE_SECONDS;
        double step = 2 * Math.PI * time * (30.0 / WALK_CYCLE_SECONDS);
        // A continuous closed route: lateral displacement and forward/backward travel.
        double travel = Math.sin(orbit);
        return new Camera(WALK_MIN_ZOOM,
                .065 * travel + .0025 * Math.sin(step * .5),
                .010 * Math.sin(orbit + .4) + .0025 * Math.cos(step),
                .036 * travel, .034 * Math.cos(orbit), 0);
    }

    private static Camera entranceCamera(Camera start, double progress, double time, boolean motion) {
        double approach = smooth(progress / .76);
        double align = smooth(progress / .52);
        double zoom = start.zoom * Math.exp(Math.log(MAX_ZOOM / start.zoom) * approach);
        double settle = 1 - smooth(progress / .72);
        double bob = motion ? .002 * Math.sin(time * Math.PI * 3.3) * Math.sin(Math.PI * approach) : 0;
        return new Camera(zoom, start.x * (1 - align), start.y * (1 - align) + bob,
                start.parallax * settle, start.advance * settle, align);
    }

    @Override protected void paintComponent(Graphics graphics) {
        if (!loading || loadingElapsed < 350) super.paintComponent(graphics);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || loading) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            BufferedImage frame = currentFrame;
            double p = cinematic ? cinematicProgress : 0;
            if (cinematic && p >= .995) {
                g.setColor(INK); g.fillRect(0, 0, w, h); return;
            }
            double time = cinematic ? entryTime + elapsed(cinematicStarted) / 1000.0 : atmosphereTime();
            if (frame != null) {
                if (!stillMode) {
                    double scale = Math.max((double) w / frame.getWidth(), (double) h / frame.getHeight());
                    drawCamera(g, frame, w, h, scale, 0, 0, 0);
                } else {
                    Camera start = walkingCamera(cinematic ? entryTime : time);
                    Camera camera = cinematic ? entranceCamera(start, p, time, motionEnabled) : start;
                    BufferedImage texture = sceneTexture != null ? sceneTexture : frame;
                    double shade = cinematic ? 1 - smooth(p / .26) : 1;
                    paintPerspective(g, texture, w, h, camera, shade);
                    paintRain(g, w, h, time, cinematic ? 1 - smooth((p - .47) / .40) : 1);
                    if (cinematic) paintEntrance(g, w, h, p);
                }
            }
            if (cinematic && (!stillMode || frame == null)) {
                g.setColor(alpha(INK, smooth((p - .70) / .30)));
                g.fillRect(0, 0, w, h);
            }
        } finally { g.dispose(); }
    }

    // Approximate depth: distant facade and sky travel less than the pavement.
    private static double depth(double y) {
        return .25 + .75 * smooth((y - .48) / .52);
    }

    private void prepareCameraRaster(BufferedImage texture, int dw, int dh) {
        if (cachedTexture == texture && rasterWidth == dw && rasterHeight == dh && walkCache != null) return;
        double scale = Math.max((double) dw / texture.getWidth(), (double) dh / texture.getHeight()) * WALK_MIN_ZOOM;
        int iw = (int) Math.ceil(texture.getWidth() * scale), ih = (int) Math.ceil(texture.getHeight() * scale);
        walkCache = new BufferedImage(iw, ih, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = walkCache.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(texture, 0, 0, iw, ih, null);
        } finally { g.dispose(); }
        walkPixels = ((DataBufferInt) walkCache.getRaster().getDataBuffer()).getData();
        cameraRaster = new BufferedImage(dw, dh, BufferedImage.TYPE_INT_RGB);
        cameraPixels = ((DataBufferInt) cameraRaster.getRaster().getDataBuffer()).getData();
        shadeMask = new byte[dw * dh];
        int[] horizontal = new int[dw];
        for (int i = 0; i < dw; i++) {
            double f = i / (double) dw;
            horizontal[i] = (int) Math.round(f <= .35 ? 245 + (215 - 245) * f / .35
                    : f <= .7 ? 215 + (36 - 215) * (f - .35) / .35 : 36 * (1 - f) / .30);
        }
        for (int j = 0; j < dh; j++) {
            int v = (int) Math.round(190 * Math.max(0, (j / (double) dh - .72) / .28));
            for (int i = 0; i < dw; i++) shadeMask[j * dw + i] = (byte)(255 - (255 - horizontal[i]) * (255 - v) / 255);
        }
        cachedTexture = texture;
        rasterWidth = dw; rasterHeight = dh;
    }

    private void paintPerspective(Graphics2D g, BufferedImage texture, int w, int h, Camera camera, double shade) {
        AffineTransform device = g.getTransform();
        double sx = Math.max(1, device.getScaleX()), sy = Math.max(1, device.getScaleY());
        int dw = (int) Math.ceil(w * sx), dh = (int) Math.ceil(h * sy);
        prepareCameraRaster(texture, dw, dh);
        double ratio = camera.zoom / WALK_MIN_ZOOM;
        double iw = walkCache.getWidth() * ratio, ih = walkCache.getHeight() * ratio;
        double x = (dw - iw) / 2, y = (dh - ih) / 2;
        x += (dw / 2.0 - iw * DOOR_X - x) * camera.focus + camera.x * dw;
        y += (dh / 2.0 - ih * DOOR_Y - y) * camera.focus + camera.y * dh;
        double mx = Math.min(Math.abs(camera.parallax) * dw, (iw - dw) / 2);
        double my = Math.min(Math.abs(camera.advance) * dh, (ih - dh) / 2);
        x = Math.max(dw - iw + mx, Math.min(-mx, x));
        y = Math.max(dh - ih + my, Math.min(-my, y));
        if (ratio == 1) {
            // Native pixel copies during the entire walking loop. No per-frame rescaling.
            int sw = walkCache.getWidth(), sh = walkCache.getHeight();
            for (int j = 0; j < dh; j++) {
                double d = depth(j / (double) dh);
                int ox = Math.max(0, Math.min(sw - dw, (int) Math.round(-x - camera.parallax * dw * d)));
                int oy = Math.max(0, Math.min(sh - 1, (int) Math.round(j - y - camera.advance * dh * d)));
                int sourceOffset = oy * sw + ox, dest = j * dw;
                if (shade <= .001) System.arraycopy(walkPixels, sourceOffset, cameraPixels, dest, dw);
                else if (shade >= .999) {
                    for (int i = 0; i < dw; i++) cameraPixels[dest + i] = mixRgb(walkPixels[sourceOffset + i], INK.getRGB(), shadeMask[dest + i] & 255);
                } else {
                    int amount = (int)(shade * 256);
                    for (int i = 0; i < dw; i++) cameraPixels[dest + i] = mixRgb(walkPixels[sourceOffset + i], INK.getRGB(), ((shadeMask[dest + i] & 255) * amount) >>> 8);
                }
            }
        } else {
            // Use the higher-resolution source during the approach, never a previously rendered screen.
            BufferedImage source = texture.getWidth() > walkCache.getWidth() ? texture : walkCache;
            if (sampleSource != source) {
                samplePixels = source == walkCache ? walkPixels
                        : source.getType() == BufferedImage.TYPE_INT_RGB
                        ? ((DataBufferInt) source.getRaster().getDataBuffer()).getData()
                        : source.getRGB(0, 0, source.getWidth(), source.getHeight(), null, 0, source.getWidth());
                sampleSource = source;
            }
            renderApproach(source, dw, dh, iw, ih, x, y, camera, shade);
        }
        Graphics2D nativeG = (Graphics2D) g.create();
        try {
            nativeG.scale(1 / sx, 1 / sy);
            nativeG.drawImage(cameraRaster, 0, 0, null);
        } finally { nativeG.dispose(); }
    }

    private static int mixRgb(int a, int b, int weight) {
        int inverse = 256 - weight;
        return ((((a & 0xff00ff) * inverse + (b & 0xff00ff) * weight) >>> 8) & 0xff00ff)
                | ((((a & 0x00ff00) * inverse + (b & 0x00ff00) * weight) >>> 8) & 0x00ff00);
    }

    private void sampleRow(int[] row, int y, int width, int length) {
        int start = y * width;
        for (int i = 0; i < length; i++) {
            int c = columns[i];
            row[i] = mixRgb(samplePixels[start + c], samplePixels[start + Math.min(width - 1, c + 1)], weights[i]);
        }
    }

    private void renderApproach(BufferedImage source, int dw, int dh, double iw, double ih,
                                double x, double y, Camera camera, double shade) {
        int sw = source.getWidth(), sh = source.getHeight();
        double scaleX = iw / sw, scaleY = ih / sh;
        int margin = (int) Math.ceil(Math.abs(camera.parallax) * dw) + 2;
        int length = dw + margin * 2;
        if (columns == null || columns.length < length) {
            columns = new int[length]; weights = new int[length]; rowA = new int[length]; rowB = new int[length];
        }
        for (int i = 0; i < length; i++) {
            double c = Math.max(0, Math.min(sw - 1, (i - margin + .5 - x) / scaleX - .5));
            columns[i] = (int) c; weights[i] = (int) ((c - columns[i]) * 256);
        }
        int ia = -1, ib = -1;
        for (int j = 0; j < dh; j++) {
            double d = depth(j / (double) dh);
            int offset = margin - (int) Math.round(camera.parallax * dw * d);
            double c = Math.max(0, Math.min(sh - 1, (j + .5 - y - camera.advance * dh * d) / scaleY - .5));
            int iy = (int) c, next = Math.min(sh - 1, iy + 1), wy = (int) ((c - iy) * 256);
            if (ia != iy) {
                if (ib == iy) { int[] tmp = rowA; rowA = rowB; rowB = tmp; ia = iy; ib = -1; }
                else { sampleRow(rowA, iy, sw, length); ia = iy; }
            }
            if (ib != next) { sampleRow(rowB, next, sw, length); ib = next; }
            int dest = j * dw;
            if (shade > .001) {
                int amount = (int)(shade * 256);
                for (int i = 0; i < dw; i++) cameraPixels[dest + i] = mixRgb(mixRgb(rowA[offset + i], rowB[offset + i], wy), INK.getRGB(), ((shadeMask[dest + i] & 255) * amount) >>> 8);
            } else if (wy == 0) System.arraycopy(rowA, offset, cameraPixels, dest, dw);
            else for (int i = 0; i < dw; i++) cameraPixels[dest + i] = mixRgb(rowA[offset + i], rowB[offset + i], wy);
        }
    }

    private static void paintEntrance(Graphics2D g, int w, int h, double p) {
        // A stylised arch wipe, not a literal 3D door opening. It replaces extreme digital zoom.
        double t = smooth((p - .76) / .24);
        if (t <= 0) return;
        if (p >= .995) { g.setColor(INK); g.fillRect(0, 0, w, h); return; }
        double growth = Math.exp(Math.log(23) * t);
        double aw = w * .041 * growth, ah = h * .113 * growth;
        double cx = w / 2.0, cy = h / 2.0;
        double left = cx - aw, right = cx + aw, top = cy - ah, bottom = cy + ah;
        double shoulder = top + Math.min(aw, ah * .68);
        Path2D.Double arch = new Path2D.Double();
        arch.moveTo(left, bottom); arch.lineTo(left, shoulder);
        arch.curveTo(left, top, right, top, right, shoulder);
        arch.lineTo(right, bottom); arch.closePath();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(alpha(INK, .72 * smooth(t / .40)));
        g.fill(arch);
        g.setColor(alpha(GOLD, .38 * Math.sin(Math.PI * t)));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(arch);
        double fade = smooth((p - .76) / .24);
        g.setColor(alpha(INK, fade));
        g.fillRect(0, 0, w, h);
    }

    private static void drawCamera(Graphics2D g, BufferedImage frame, int w, int h,
                                   double scale, double focus, double offsetX, double offsetY) {
        double iw = frame.getWidth() * scale, ih = frame.getHeight() * scale;
        double x = (w - iw) / 2, y = (h - ih) / 2;
        x += (w / 2.0 - iw * DOOR_X - x) * focus + offsetX * w;
        y += (h / 2.0 - ih * DOOR_Y - y) * focus + offsetY * h;
        x = Math.max(w - iw, Math.min(0, x));
        y = Math.max(h - ih, Math.min(0, y));
        // Crop the visible region before scaling: the GPU/software pipeline only sees
        // the part of the photograph that can actually appear inside the window.
        int sx = Math.max(0, (int) Math.floor(-x / scale));
        int sy = Math.max(0, (int) Math.floor(-y / scale));
        int ex = Math.min(frame.getWidth(), (int) Math.ceil((w - x) / scale));
        int ey = Math.min(frame.getHeight(), (int) Math.ceil((h - y) / scale));
        int dx = (int) Math.floor(x + sx * scale), dy = (int) Math.floor(y + sy * scale);
        int right = (int) Math.ceil(x + ex * scale), bottom = (int) Math.ceil(y + ey * scale);
        g.drawImage(frame, dx, dy, right, bottom, sx, sy, ex, ey, null);
    }

    private void paintRain(Graphics2D g, int w, int h, double time, double opacity) {
        if (opacity <= .001) return;
        Graphics2D r = (Graphics2D) g.create();
        try {
            // Three depth layers, each drawn in one batched path.
            r.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int layer = 0; layer < 3; layer++) {
                Path2D.Float lines = new Path2D.Float();
                for (int i = layer; i < rain.length; i += 3) {
                    double[] d = rain[i];
                    double speed = (.65 + layer * .45) * d[2];
                    double x = (d[0] + time * .06 * speed) % 1 * w;
                    double y = (d[1] + time * speed) % 1 * (h + 90) - 70;
                    double length = (12 + layer * 14) * d[3] * h / 900.0;
                    lines.moveTo(x, y);
                    lines.lineTo(x + length * .16, y + length);
                }
                r.setStroke(new BasicStroke(.65f + layer * .40f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                r.setColor(alpha(new Color(192, 207, 220), opacity * (.16 + layer * .055)));
                r.draw(lines);
            }
        } finally { r.dispose(); }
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
