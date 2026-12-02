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
                int iw = (int) Math.ceil(frame.getWidth() * scale), ih = (int) Math.ceil(frame.getHeight() * scale);
                g.drawImage(frame, (w-iw)/2, (h-ih)/2, iw, ih, null);
            }
            if (stillMode) {
                g.setPaint(new LinearGradientPaint(0, 0, w, 0, new float[]{0f,.35f,.7f,1f},
                        new Color[]{new Color(16,13,16,245),new Color(16,13,16,215),new Color(16,13,16,36),new Color(16,13,16,0)}));
                g.fillRect(0,0,w,h);
                g.setPaint(new GradientPaint(0,h*.72f,new Color(16,13,16,0),0,h,new Color(16,13,16,190)));
                g.fillRect(0,0,w,h);
            }
        } finally { g.dispose(); }
    }
}
