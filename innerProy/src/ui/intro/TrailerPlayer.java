package ui.intro;

import java.awt.Color;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import javafx.util.Duration;
import java.awt.GraphicsEnvironment;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javafx.application.Platform;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import utils.AppPaths;

/** Intro JavaFX sobre el menú Swing. Compatible con TrailerPlayer.play(volume, callback). */
public final class TrailerPlayer {
    private static final double CUT_MS = 14125;
    private final AtomicBoolean preparing = new AtomicBoolean();
    private boolean menuOpened; // Solo Swing
    private final JFrame cover = new JFrame("Deusto Murder");
    private final JFXPanel panel = new JFXPanel();
    private final AtomicBoolean finished = new AtomicBoolean();
    private final Runnable openMenu;
    private final Timer timeout;
    private MediaPlayer player; // Solo se accede desde el hilo JavaFX.

    private TrailerPlayer(Runnable openMenu) {
        this.openMenu = openMenu;
        // Margen para la intro de 20,9 s si el decodificador se bloquea.
        timeout = new Timer(35000, e -> finish());
        timeout.setRepeats(false);
    }

    private static Path findVideo() {
        for (String name : new String[]{"DeustoMurder_intro.mp4", "trailer.mp4"}) {
            for (String root : new String[]{"innerProy/ressources", "ressources"}) {
                Path file = AppPaths.resolve(root, "videos", name);
                if (Files.isRegularFile(file)) return file.toAbsolutePath();
            }
        }
        return null;
    }

    public static void play(int volume, Runnable openMenu) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> play(volume, openMenu));
            return;
        }
        Path file = findVideo();
        if (file == null || GraphicsEnvironment.isHeadless() || Boolean.getBoolean("deusto.intro.skip")) {
            if (file == null) System.err.println("No se encontró la intro en ressources/videos");
            openMenu.run();
            return;
        }
        System.out.println("Intro: " + file);
        new TrailerPlayer(openMenu).show(file, volume);
    }

    private void show(Path file, int volume) {
        cover.setUndecorated(true);
        cover.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        cover.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { finish(); }
        });
        panel.setBackground(Color.BLACK);
        panel.setOpaque(true);
        cover.setContentPane(panel);
        cover.setBounds(cover.getGraphicsConfiguration().getBounds());
        cover.setVisible(true);
        timeout.start();
        Platform.runLater(() -> {
            if (finished.get()) return;
            try {
                Media media = new Media(file.toUri().toString());
                media.setOnError(() -> fail(media.getError()));
                player = new MediaPlayer(media);
                player.setOnError(() -> fail(player.getError()));
                player.setOnEndOfMedia(this::finish);
                player.setVolume(Math.max(0, Math.min(100, volume)) / 100.0);
                MediaView view = new MediaView(player);
                view.setPreserveRatio(true);
                StackPane root = new StackPane(view);
                view.fitWidthProperty().bind(root.widthProperty());
                view.fitHeightProperty().bind(root.heightProperty());
                Scene scene = new Scene(root, javafx.scene.paint.Color.BLACK);
                scene.setOnKeyPressed(e -> {
                    switch (e.getCode()) {
                        case ESCAPE, SPACE, ENTER -> finish();
                        default -> { }
                    }
                });
                scene.setOnMouseClicked(e -> finish());
                panel.setScene(scene);
                SwingUtilities.invokeLater(panel::requestFocusInWindow);
                // A 48 fps el fotograma 678 aún conserva el aro sin botones grabados.
                player.setStopTime(Duration.millis(CUT_MS));
                player.currentTimeProperty().addListener((obs, previous, now) -> {
                    double ms = now.toMillis();
                    if (ms >= 12500 && preparing.compareAndSet(false, true)) {
                        SwingUtilities.invokeLater(() -> {
                            if (!finished.get()) prepareMenu();
                        });
                    }
                    if (ms >= CUT_MS) finish();
                });
                player.play();
            } catch (RuntimeException ex) {
                fail(ex);
            }
        });
    }

    private void fail(Throwable error) {
        if (error != null) error.printStackTrace();
        finish();
    }

    private void finish() {
        if (!finished.compareAndSet(false, true)) return;
        Platform.runLater(() -> {
            try {
                if (player != null) player.pause();
            } finally {
                SwingUtilities.invokeLater(this::reveal);
            }
        });
    }

    private void prepareMenu() {
        if (menuOpened) return;
        menuOpened = true;
        cover.setAlwaysOnTop(true);
        openMenu.run();
    }

    private void reveal() {
        timeout.stop();
        try {
            prepareMenu();
        } finally {
            SwingUtilities.invokeLater(this::expandLens);
        }
    }

    private void expandLens() {
        var device = cover.getGraphicsConfiguration().getDevice();
        boolean shaped = device.isWindowTranslucencySupported(
                java.awt.GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT);
        long start = System.nanoTime();
        Timer transition = new Timer(15, e -> {
            float t = Math.min(1f, (System.nanoTime() - start) / 280_000_000f);
            if (t < 1f) {
                try {
                    if (shaped) {
                        // Abrir el centro de la lupa para mostrar el menú real que hay detrás.
                        int w = cover.getWidth(), h = cover.getHeight();
                        double r = Math.hypot(w, h) * .51 * t;
                        Area mask = new Area(new java.awt.Rectangle(w, h));
                        mask.subtract(new Area(new Ellipse2D.Double(
                                w * .5 - r, h * .5 - r, 2 * r, 2 * r)));
                        cover.setShape(mask);
                    }
                    if (!shaped || t > .45f) {
                        cover.setOpacity(shaped ? (1f - t) / .55f : 1f - t);
                    }
                    return;
                } catch (UnsupportedOperationException | java.awt.IllegalComponentStateException ignored) {
                    // Sin efectos de ventana, mostrar directamente el menú.
                }
            }
            ((Timer) e.getSource()).stop();
            Platform.runLater(() -> {
                if (player != null) player.dispose();
            });
            cover.dispose();
        });
        transition.start();
    }
}
