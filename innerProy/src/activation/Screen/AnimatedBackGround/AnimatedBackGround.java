package activation.Screen.AnimatedBackGround;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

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
    private static final int TRANSITION_MS = 1450;
    private static final int REVEAL_MS = 600;
    private final Timer cinematicTimer = new Timer(16, e -> updateCinematic());
    private boolean cinematic;
    private long cinematicStarted;
    private double cinematicProgress;
    private BufferedImage menuSnapshot;
    private Runnable cinematicFinished;

    public void playCinematicTransition(Runnable onFinished) {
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
            menuSnapshot = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = menuSnapshot.createGraphics();
            try {
                g.setClip(0, 0, getWidth(), getHeight());
                super.paintChildren(g);
            } finally { g.dispose(); }
        }
        cinematic = true;
        cinematicStarted = System.nanoTime();
        cinematicProgress = 0;
        cinematicFinished = onFinished;
        cinematicTimer.start();
        repaint();
    }

    private void updateCinematic() {
        if (!cinematic) { cinematicTimer.stop(); return; }
        cinematicProgress = Math.min(1, elapsed(cinematicStarted) / TRANSITION_MS);
        if (cinematicProgress >= .38) menuSnapshot = null;
        repaint();
        if (cinematicProgress >= 1 && cinematicFinished != null) {
            Runnable callback = cinematicFinished;
            cinematicFinished = null;
            callback.run();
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

    public static void revealWindow(JFrame window) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> revealWindow(window));
            return;
        }
        if (!window.isDisplayable()) return;
        JLayeredPane layer = window.getLayeredPane();
        long started = System.nanoTime();
        JComponent veil = new JComponent() {
            @Override public boolean contains(int x, int y) { return false; }
            @Override protected void paintComponent(Graphics graphics) {
                graphics.setColor(alpha(INK, 1 - smooth(elapsed(started) / REVEAL_MS)));
                graphics.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        veil.setOpaque(false);
        veil.setBounds(0, 0, layer.getWidth(), layer.getHeight());
        layer.add(veil, Integer.valueOf(1000));
        Timer reveal = new Timer(16, null);
        reveal.addActionListener(e -> {
            if (!window.isShowing() || elapsed(started) >= REVEAL_MS) {
                reveal.stop();
                layer.remove(veil);
                layer.repaint();
            } else {
                veil.setBounds(0, 0, layer.getWidth(), layer.getHeight());
                veil.repaint();
            }
        });
        reveal.start();
        layer.repaint();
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
        menuSnapshot = null;
        if (task != null) { task.cancel(false); task = null; }
    }

    public void disposePlayback() { stopPlayback(); decoder.shutdownNow(); }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            BufferedImage frame = currentFrame;
            if (frame != null) {
                double scale = Math.max((double) w / frame.getWidth(), (double) h / frame.getHeight());
                double zoom = cinematic ? 1 + .14 * smooth(cinematicProgress) : 1;
                int iw = (int) Math.ceil(frame.getWidth() * scale * zoom);
                int ih = (int) Math.ceil(frame.getHeight() * scale * zoom);
                int x = (w-iw)/2, y = (h-ih)/2;
                if (cinematic) x -= (int) ((iw - w) * .10 * smooth(cinematicProgress));
                g.drawImage(frame, x, y, iw, ih, null);
            }
            if (stillMode) {
                g.setPaint(new LinearGradientPaint(0, 0, w, 0, new float[]{0f,.35f,.7f,1f},
                        new Color[]{new Color(16,13,16,245),new Color(16,13,16,215),new Color(16,13,16,36),new Color(16,13,16,0)}));
                g.fillRect(0,0,w,h);
                g.setPaint(new GradientPaint(0,h*.72f,new Color(16,13,16,0),0,h,new Color(16,13,16,190)));
                g.fillRect(0,0,w,h);
            }
            if (cinematic) {
                double fade = smooth((cinematicProgress - .22) / .78);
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
                float opacity = (float) (1 - smooth(cinematicProgress / .38));
                g.setComposite(AlphaComposite.SrcOver.derive(opacity));
                g.drawImage(menuSnapshot, 0, 0, w, h, null);
                g.setComposite(AlphaComposite.SrcOver);
            }
            double opacity = smooth((cinematicProgress - .52) / .35);
            if (opacity <= 0) return;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setComposite(AlphaComposite.SrcOver.derive((float) opacity));
            int cy = h / 2;
            g.setColor(GOLD);
            g.setFont(new Font("Monospaced", Font.PLAIN, 11));
            centered(g, "D E U S T O   M U R D E R", w, cy - 48);
            g.setColor(new Color(241, 229, 207));
            g.setFont(new Font("Georgia", Font.PLAIN, 30));
            centered(g, "Entering the Courtyard", w, cy - 7);
            g.setFont(new Font("Arial", Font.PLAIN, 13));
            g.setColor(new Color(163, 143, 125));
            centered(g, "Establishing your investigation...", w, cy + 19);
            int barWidth = Math.min(220, Math.max(0, w - 40));
            int barX = (w - barWidth) / 2, barY = cy + 42;
            g.setColor(new Color(78, 48, 56));
            g.fillRoundRect(barX, barY, barWidth, 3, 3, 3);
            Shape previousClip = g.getClip();
            g.clipRect(barX, barY, barWidth, 3);
            int segment = Math.max(1, barWidth / 3);
            double phase = (elapsed(cinematicStarted) % 1200) / 1200.0;
            int x = barX - segment + (int) ((barWidth + segment) * phase);
            g.setColor(GOLD);
            g.fillRoundRect(x, barY, segment, 3, 3, 3);
            g.setClip(previousClip);
        } finally { g.dispose(); }
    }

    private static void centered(Graphics2D g, String text, int width, int baseline) {
        g.drawString(text, (width - g.getFontMetrics().stringWidth(text)) / 2, baseline);
    }
}
