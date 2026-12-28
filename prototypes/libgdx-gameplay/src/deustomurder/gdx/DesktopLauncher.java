package deustomurder.gdx;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;

import java.io.File;

/**
 * Entry point. Options:
 *   --res DIR        folder innerProy/ressources of the game (default ../../innerProy/ressources)
 *   --seed N         fixed seed for a repeatable match
 *   --play           start with the user in control of David
 *   --size WxH       window size (default 1280x720)
 *   --fullscreen     use the whole screen
 *   --shots DIR      capture one PNG per phase of a match and close (used to check the prototype)
 *   --video DIR      render a whole match at 60 frames per second to DIR/frames.i420 and DIR/cues.tsv
 *   --seconds N      stop --video after N seconds
 *   --bench N        measure N seconds without a frame limit and print the result
 *   --selftest N     play N matches between bots without a window and report the result
 */
public final class DesktopLauncher {

    private DesktopLauncher() {
    }

    public static void main(String[] args) {
        String resources = "../../innerProy/ressources";
        String shots = null, video = null;
        long seed = System.nanoTime();
        boolean play = false, fullscreen = false;
        int selftest = 0, width = 1280, height = 720;
        float bench = 0, seconds = 0;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--res" -> resources = args[++i];
                case "--seed" -> seed = Long.parseLong(args[++i]);
                case "--play" -> play = true;
                case "--fullscreen" -> fullscreen = true;
                case "--size" -> {
                    String[] size = args[++i].split("x");
                    width = Integer.parseInt(size[0]);
                    height = Integer.parseInt(size[1]);
                }
                case "--shots" -> shots = args[++i];
                case "--video" -> video = args[++i];
                case "--seconds" -> seconds = Float.parseFloat(args[++i]);
                case "--bench" -> bench = Float.parseFloat(args[++i]);
                case "--selftest" -> selftest = Integer.parseInt(args[++i]);
                default -> throw new IllegalArgumentException("Opción desconocida: " + args[i]);
            }
        }
        if (selftest > 0) {
            System.exit(Simulator.run(selftest, seed));
            return;
        }

        boolean unlimited = bench > 0 || video != null;
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("DeustoMurder · simulación de partida en libGDX");
        config.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 3, 3);
        if (fullscreen) config.setFullscreenMode(Lwjgl3ApplicationConfiguration.getDisplayMode());
        else config.setWindowedMode(width, height);
        if (video != null) {
            // The picture is rendered off screen; an undecorated hidden window keeps its exact size.
            config.setDecorated(false);
            config.setInitialVisible(false);
        }
        config.useVsync(!unlimited);
        config.setForegroundFPS(unlimited ? 0 : Lwjgl3ApplicationConfiguration.getDisplayMode().refreshRate);
        config.setIdleFPS(unlimited ? 0 : 30);
        new Lwjgl3Application(new GameplaySim(new GameplaySim.Options(new File(resources).getAbsolutePath(),
                seed, play, shots, video, bench, seconds)), config);
    }
}
