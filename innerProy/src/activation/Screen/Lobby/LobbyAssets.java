package activation.Screen.Lobby;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** Decodes immutable sprites on the scene's asset worker. All anchors are in decoded pixels. */
final class LobbyAssets {
    /** Characters stored as <code>String[]</code>. */
    static final String[] CHARACTERS = {"detective", "aristocrat", "businessman", "professor", "heiress", "butler"};
    /** States stored as <code>String[]</code>. */
    static final String[] STATES = {"idle", "walk_forward", "walk_diagonal_left", "walk_diagonal_right",
            "turn_left", "turn_right", "walk_away"};
    /** Root stored as <code>Path</code>. */
    private final Path root;

    /**
     * Creates a new <code>LobbyAssets</code>.
     * Updates <code>this.root</code>.
     *
     * @param root root (<code>Path</code>)
     */
    LobbyAssets(Path root) {
        this.root = root;
    }

    /**
     * Opens the value or state handled by this method.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>InputStream</code> value
     * @throws IOException if an input or output operation fails
     */
    private InputStream open(String name) throws IOException {
        if (root != null) return Files.newInputStream(root.resolve(name));
        for (String prefix : new String[]{"/", "/ressources/", "/innerProy/ressources/"}) {
            InputStream resource = LobbyAssets.class.getResourceAsStream(prefix + name);
            if (resource != null) return resource;
        }
        Path project = utils.AppPaths.resolve("innerProy", "ressources", name);
        return Files.newInputStream(Files.isRegularFile(project) ? project : utils.AppPaths.resolve("ressources", name));
    }

    /**
     * Reads the image.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    BufferedImage readImage(String name) {
        try (InputStream in = open(name)) {
            return ImageIO.read(in);
        } catch (IOException | RuntimeException ex) {
            return null;
        }
    }

    /**
     * Represents the data record for frame.
     * @param image image (<code>BufferedImage</code>)
     * @param reflection reflection (<code>BufferedImage</code>)
     */
    record Frame(BufferedImage image, BufferedImage reflection) {}

    /**
     * Represents the data record for clip.
     * @param frames frames (<code>Frame[]</code>)
     * @param fps fps (<code>double</code>)
     * @param loop loop (<code>boolean</code>)
     * @param width width (<code>int</code>)
     * @param height height (<code>int</code>)
     * @param anchorX anchor x (<code>double</code>)
     * @param anchorY anchor y (<code>double</code>)
     * @param bodyHeight body height (<code>double</code>)
     * @param speed speed (<code>double</code>)
     */
    record Clip(Frame[] frames, double fps, boolean loop, int width, int height,
                double anchorX, double anchorY, double bodyHeight, double speed) {
        /**
         * Returns the result of the duration operation.
         *
         * @return the resulting <code>double</code> value
         */
        double duration() { return frames.length / fps; }
        /**
         * Returns the result of the frame operation.
         *
         * @param seconds seconds (<code>double</code>)
         * @return the resulting <code>Frame</code> value
         */
        Frame frame(double seconds) {
            long index = (long) Math.floor(Math.max(0, seconds) * fps);
            return frames[loop ? (int) (index % frames.length) : (int) Math.min(frames.length - 1L, index)];
        }
    }

    /**
     * Represents the data record for character sprites.
     * @param clips clips (<code>Map&lt;String, Clip&gt;</code>)
     * @param fallback fallback (<code>boolean</code>)
     */
    record CharacterSprites(Map<String, Clip> clips, boolean fallback) {
        /**
         * Returns the result of the clip operation.
         * Delegates to <code>clips.getOrDefault</code>.
         *
         * @param state state (<code>String</code>)
         * @return the resulting <code>Clip</code> value
         */
        Clip clip(String state) {
            return clips.getOrDefault(state, clips.getOrDefault("static", clips.get("idle")));
        }
    }

    /**
     * Loads the character.
     *
     * @param character character (<code>int</code>)
     * @return the resulting <code>CharacterSprites</code> value
     */
    CharacterSprites loadCharacter(int character) {
        String base = "lobby/characters/" + CHARACTERS[character] + "/";
        Properties props = new Properties();
        try (InputStream in = open(base + "metadata.properties")) {
            props.load(in);
        } catch (IOException | IllegalArgumentException ignored) {
            // A directly supplied static image can still stand in for a damaged sequence.
        }
        Map<String, Clip> clips = new HashMap<>();
        for (String state : STATES) {
            Clip clip = loadClip(base, state, props);
            if (clip != null) clips.put(state, clip);
        }
        if (!clips.containsKey("idle")) {
            BufferedImage still = readImage(base + "idle/000.png");
            if (still != null && !visiblePixels(still)) still = null;
            if (still == null) still = readImage(base + "static.png");
            if (still != null && !visiblePixels(still)) still = null;
            if (still == null && !clips.isEmpty()) still = clips.values().iterator().next().frames[0].image;
            if (still == null) return FALLBACK;
            clips.put("idle", staticClip(still));
        }
        Clip idle = clips.get("idle");
        clips.put("static", new Clip(new Frame[]{idle.frames()[0]}, 1, false, idle.width, idle.height,
                idle.anchorX, idle.anchorY, idle.bodyHeight, 0));
        return new CharacterSprites(Map.copyOf(clips), false);
    }

    /**
     * Loads the clip.
     *
     * @param base base (<code>String</code>)
     * @param state state (<code>String</code>)
     * @param props props (<code>Properties</code>)
     * @return the resulting <code>Clip</code> value
     */
    private Clip loadClip(String base, String state, Properties props) {
        String key = state + ".";
        try {
            int count = Integer.parseInt(props.getProperty(key + "count", "0"));
            if (count < 1 || count > 240) return null;
            int w = Integer.parseInt(props.getProperty(key + "width"));
            int h = Integer.parseInt(props.getProperty(key + "height"));
            double fps = Double.parseDouble(props.getProperty(key + "fps"));
            double ax = Double.parseDouble(props.getProperty(key + "anchorX"));
            double ay = Double.parseDouble(props.getProperty(key + "anchorY"));
            double body = Double.parseDouble(props.getProperty(key + "bodyHeight", Double.toString(ay)));
            double speed = Double.parseDouble(props.getProperty(key + "speed", "1.1"));
            if (w < 1 || h < 1 || w > 2048 || h > 2048 || !(fps > 0 && fps <= 120)
                    || !(ax >= 0 && ax <= w && ay > 0 && ay <= h && body > 0 && body <= h)
                    || !Double.isFinite(speed)) return null;
            // Native photo scale rarely needs more than 320 pixels of body height at 1080p.
            int maxHeight = Boolean.getBoolean("deusto.lobby.lowQuality") ? 192 : 320;
            double scale = Math.min(1, (double) maxHeight / h);
            int dw = Math.max(1, (int) Math.round(w * scale)), dh = Math.max(1, (int) Math.round(h * scale));
            Frame[] frames = new Frame[count];
            Frame first = null;
            for (int i = 0; i < count; i++) {
                if (Thread.currentThread().isInterrupted()) return null;
                BufferedImage image = readImage(base + state + "/" + String.format(java.util.Locale.ROOT, "%03d.png", i));
                if (image == null || image.getWidth() != w || image.getHeight() != h || !image.getColorModel().hasAlpha()) continue;
                if (!visiblePixels(image)) continue;
                frames[i] = makeFrame(image, dw, dh, ay * dh / h);
                if (first == null) first = frames[i];
            }
            if (first == null) return null;
            for (int i = 0; i < count; i++) {
                if (frames[i] == null) frames[i] = i == 0 ? first : frames[i - 1];
            }
            return new Clip(frames, fps, Boolean.parseBoolean(props.getProperty(key + "loop", "true")),
                    dw, dh, ax * dw / w, ay * dh / h, body * dh / h, speed);
        } catch (IllegalArgumentException | NullPointerException ex) {
            return null;
        }
    }

    /**
     * Returns the result of the visible pixels operation.
     *
     * @param image image (<code>BufferedImage</code>)
     * @return the result of the check
     */
    private static boolean visiblePixels(BufferedImage image) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) if ((image.getRGB(x,y) >>> 24) != 0) return true;
        }
        return false;
    }

    /**
     * Returns the result of the make frame operation.
     *
     * @param source source (<code>BufferedImage</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param ground ground (<code>double</code>)
     * @return the resulting <code>Frame</code> value
     */
    private static Frame makeFrame(BufferedImage source, int w, int h, double ground) {
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, w, h, null);
        g.dispose();
        // A small filtered copy supplies softness; attenuation is baked from sole to head.
        int rw = Math.max(1, w / 5), rh = Math.max(1, h / 5);
        BufferedImage reflection = new BufferedImage(rw, rh, BufferedImage.TYPE_INT_ARGB_PRE);
        g = reflection.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, 0, 0, rw, rh, 0, Math.min(h, (int) Math.round(ground)), w, 0, null);
        g.setComposite(AlphaComposite.DstIn);
        g.setPaint(new GradientPaint(0, 0, new Color(0,0,0,56), 0, rh * .87f, new Color(0,0,0,0)));
        g.fillRect(0, 0, rw, rh);
        g.dispose();
        return new Frame(image, reflection);
    }

    /**
     * Returns the result of the static clip operation.
     *
     * @param image image (<code>BufferedImage</code>)
     * @return the resulting <code>Clip</code> value
     */
    static Clip staticClip(BufferedImage image) {
        int w = image.getWidth(), h = image.getHeight();
        return new Clip(new Frame[]{makeFrame(image, w, h, h)}, 1, true, w, h, w / 2.0, h, h, 1.1);
    }

    // A labelled silhouette keeps a player selectable even when their entire asset pack is absent.
    /** Fallback stored as <code>CharacterSprites</code>. */
    static final CharacterSprites FALLBACK = new CharacterSprites(Map.of("idle", staticClip(silhouette())), true);

    /**
     * Returns the result of the silhouette operation.
     *
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage silhouette() {
        BufferedImage out = new BufferedImage(80, 200, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(42, 39, 38));
        g.fillOval(29, 3, 22, 29);
        Path2D p = new Path2D.Double();
        double[] points = {35,28, 22,36, 15,46, 9,100, 16,105, 23,70, 22,116,
                25,190, 21,199, 34,199, 40,127, 46,193, 46,199, 59,199, 55,189,
                59,115, 57,70, 65,105, 72,101, 64,46, 58,36, 45,30};
        p.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) p.lineTo(points[i], points[i+1]);
        p.closePath();
        g.fill(p);
        g.setColor(new Color(150, 128, 93));
        g.draw(p);
        g.dispose();
        return out;
    }
}
