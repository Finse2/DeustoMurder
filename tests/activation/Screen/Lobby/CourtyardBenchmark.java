package activation.Screen.Lobby;

import ui.lobby.LobbyRoster;
import mockClasses.LobbyDemo;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

/** Software Java2D scene cost, independent of monitor refresh, vsync and timer scheduling. */
public final class CourtyardBenchmark {
    private static final double STEP = 1.0 / 60;

    public static void main(String[] args) throws Exception {
        int width = 1280;
        int height = 900;
        boolean snapshot = args.length == 2 && args[0].equals("--snapshot");
        if (args.length > 0 && !snapshot) throw new IllegalArgumentException("Use --snapshot <file.png> or no arguments");
        List<LobbyRoster.Entry> members = LobbyDemo.fullRoster();
        BufferedImage surface = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        long before = retainedHeap();
        long start = System.nanoTime();
        LobbyScene scene = onEdt(() -> {
            LobbyScene result = new LobbyScene();
            result.setSize(width, height);
            result.setAutomatic(false);
            result.setRoster(members, null);
            return result;
        });
        waitForAssets(scene);
        long ready = System.nanoTime();
        if (snapshot) {
            onEdt(() -> {
                Graphics2D graphics = surface.createGraphics();
                scene.paint(graphics);
                graphics.dispose();
                return null;
            });
            ImageIO.write(surface, "png", Path.of(args[1]).toFile());
            onEdt(() -> { scene.close(); return null; });
            return;
        }
        System.out.printf(Locale.ROOT, "%s %s, %s, %d logical processors, %dx%d RGB, %.0f ms assets ready%n",
                System.getProperty("java.vm.name"), System.getProperty("java.version"),
                System.getProperty("os.name"), Runtime.getRuntime().availableProcessors(),
                width, height, (ready - start) / 1e6);
        onEdt(() -> {
            Graphics2D graphics = surface.createGraphics();
            try {
                for (int i = 0; i < 60; i++) draw(scene, graphics);
                for (boolean effects : new boolean[]{true, false}) {
                    scene.setEffects(effects, effects);
                    measure("idle", effects, scene, graphics, 240);
                    scene.setRoster(List.of(), null);
                    for (int i = 0; i < 400; i++) scene.advance(.05);
                    scene.setRoster(members, null);
                    measure("arrival", effects, scene, graphics, 90);
                    for (int i = 0; i < 400; i++) scene.advance(.05);
                }
            } finally {
                graphics.dispose();
            }
            return null;
        });
        long after = retainedHeap();
        System.out.printf(Locale.ROOT, "JVM used heap after requested GC %.1f MiB, change from pre-scene %.1f MiB%n",
                after / 1048576.0, (after - before) / 1048576.0);
        // Two replacements exercise the other costumes while keeping the lobby at four players.
        List<LobbyRoster.Entry> rotated = members.stream().map(member -> {
            if (member.slot() > 1) return member;
            return new LobbyRoster.Entry(member.playerID() + 100, member.name(), member.computerName(),
                    member.profileId(), member.slot(), 2 + member.slot(), member.host(), false, member.picture());
        }).toList();
        onEdt(() -> { scene.setRoster(rotated, null); return null; });
        waitForAssets(scene);
        System.out.printf(Locale.ROOT, "JVM used heap after all six roles have visited %.1f MiB%n",
                retainedHeap() / 1048576.0);
        // Keep the scene and target strongly reachable through all GC samples.
        java.lang.ref.Reference.reachabilityFence(scene);
        java.lang.ref.Reference.reachabilityFence(surface);
        onEdt(() -> { scene.close(); return null; });
    }

    private static void measure(String phase, boolean effects, LobbyScene scene, Graphics2D graphics, int frames) {
        if (scene.actors().size() != 4) throw new AssertionError("Expected four actors in " + phase);
        var thread = ManagementFactory.getThreadMXBean();
        boolean cpu = thread.isCurrentThreadCpuTimeSupported() && thread.isThreadCpuTimeEnabled();
        long cpuStart = cpu ? thread.getCurrentThreadCpuTime() : 0;
        long[] nanos = new long[frames];
        int late = 0;
        long total = 0;
        for (int i = 0; i < frames; i++) {
            long start = System.nanoTime();
            draw(scene, graphics);
            nanos[i] = System.nanoTime() - start;
            total += nanos[i];
            if (nanos[i] > 16_666_667) late++;
        }
        long cpuTime = cpu ? thread.getCurrentThreadCpuTime() - cpuStart : 0;
        Arrays.sort(nanos);
        System.out.printf(Locale.ROOT,
                "%s effects=%s n=%d wall mean=%.2f ms p50=%.2f ms p95=%.2f ms over16.67ms=%d EDT CPU=%.2f ms/frame%n",
                phase, effects, frames, total / (1e6 * frames), nanos[frames / 2] / 1e6,
                nanos[(int) Math.ceil(frames * .95) - 1] / 1e6, late, cpu ? cpuTime / (1e6 * frames) : Double.NaN);
    }

    private static void draw(LobbyScene scene, Graphics2D graphics) {
        scene.advance(STEP);
        scene.paint(graphics);
    }

    private static void waitForAssets(LobbyScene scene) throws Exception {
        long deadline = System.nanoTime() + 120_000_000_000L;
        while (!onEdt(scene::assetsReady)) {
            if (System.nanoTime() > deadline) throw new AssertionError("Asset load timed out");
            Thread.sleep(20);
        }
    }

    private static long retainedHeap() throws InterruptedException {
        System.gc();
        Thread.sleep(100);
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static <T> T onEdt(Callable<T> callable) throws Exception {
        FutureTask<T> task = new FutureTask<>(callable);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }
}
