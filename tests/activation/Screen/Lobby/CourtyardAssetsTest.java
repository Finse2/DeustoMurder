package activation.Screen.Lobby;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

/** Tiny RGBA fixtures exercise the production decoder without changing any packaged art. */
final class CourtyardAssetsTest {
    static void run(Path root) throws Exception {
        LobbyAssets assets = new LobbyAssets(root);
        check(assets.loadCharacter(0).fallback(), "A missing model did not use the labelled stand-in");
        Path directory = root.resolve("lobby/characters/detective");
        try {
            Path idle = Files.createDirectories(directory.resolve("idle"));
            Path turn = Files.createDirectories(directory.resolve("turn_left"));
            String metadata = properties("idle", 3, 8, true) + properties("turn_left", 2, 24, false);
            Files.writeString(directory.resolve("metadata.properties"), metadata);
            writeFrame(idle.resolve("000.png"), Color.RED);
            Files.write(idle.resolve("001.png"), new byte[]{1, 2, 3});
            writeFrame(idle.resolve("002.png"), Color.GREEN);
            writeFrame(turn.resolve("000.png"), Color.BLUE);
            writeFrame(turn.resolve("001.png"), Color.YELLOW);
            var sprites = assets.loadCharacter(0);
            check(!sprites.fallback(), "One damaged frame discarded a valid character");
            var clip = sprites.clip("idle");
            check(clip.frames().length == 3 && clip.fps() == 8, "Frame metadata was ignored");
            check(clip.anchorX() == 4 && clip.anchorY() == 15, "Foot anchor moved during decoding");
            check(color(clip, 0) == Color.RED.getRGB(), "Incorrect first frame");
            check(color(clip, .13) == Color.RED.getRGB(), "Corrupt interior frame did not use previous good frame");
            check(color(clip, .26) == Color.GREEN.getRGB(), "Time did not advance to a later intact frame");
            check(color(clip, .375) == Color.RED.getRGB(), "Loop did not wrap at the metadata duration");
            check(color(sprites.clip("turn_left"), 10) == Color.YELLOW.getRGB(), "One-shot clip failed to hold last frame");
            check(sprites.clip("walk_forward").frames().length == 1, "Missing walk did not fall back to one static sprite");
            ImageIO.write(new BufferedImage(8, 16, BufferedImage.TYPE_INT_ARGB), "png", idle.resolve("001.png").toFile());
            check(color(assets.loadCharacter(0).clip("idle"), .13) == Color.RED.getRGB(),
                    "Fully transparent frame made a previously visible actor disappear");

            Files.writeString(directory.resolve("metadata.properties"), "idle.count=broken\n");
            writeFrame(directory.resolve("static.png"), Color.PINK);
            Files.delete(idle.resolve("000.png"));
            sprites = assets.loadCharacter(0);
            check(!sprites.fallback() && sprites.clip("idle").frames().length == 1, "Static model fallback failed");
            check(color(sprites.clip("walk_forward"), 20) == Color.PINK.getRGB(), "Wrong static fallback frame");
            Files.write(directory.resolve("static.png"), new byte[]{0});
            check(assets.loadCharacter(0).fallback(), "Unreadable model remained active");
        } finally {
            try (var paths = Files.walk(root.resolve("lobby"))) {
                for (Path file : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
        System.out.println("Courtyard image decoding and fallback checks passed.");
    }

    private static String properties(String state, int count, int fps, boolean loop) {
        return """
                %1$s.count=%2$d
                %1$s.fps=%3$d
                %1$s.loop=%4$b
                %1$s.width=8
                %1$s.height=16
                %1$s.anchorX=4
                %1$s.anchorY=15
                """.formatted(state, count, fps, loop);
    }

    private static void writeFrame(Path path, Color color) throws IOException {
        BufferedImage image = new BufferedImage(8, 16, BufferedImage.TYPE_INT_ARGB);
        for (int x = 2; x < 6; x++) for (int y = 1; y < 15; y++) image.setRGB(x, y, color.getRGB());
        ImageIO.write(image, "png", path.toFile());
    }

    private static int color(LobbyAssets.Clip clip, double seconds) {
        return clip.frame(seconds).image().getRGB(4, 8);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
