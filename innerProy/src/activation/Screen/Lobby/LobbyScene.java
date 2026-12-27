package activation.Screen.Lobby;

import ui.lobby.LobbyRoster;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;

/** Stationary photographic set with independent, depth-sorted actors. Mutate on the Swing EDT. */
public final class LobbyScene extends JPanel implements AutoCloseable {
    /**
     * Represents the data record for actor view.
     * @param id ID (<code>int</code>)
     * @param slot slot (<code>int</code>)
     * @param character character (<code>int</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param state state (<code>String</code>)
     * @param opacity opacity (<code>double</code>)
     */
    public record ActorView(int id, int slot, int character, double x, double y, String state, double opacity) {}

    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = new Color(187, 151, 91);
    /** Name font stored as <code>Font</code>. */
    private static final Font NAME_FONT = new Font("Georgia", Font.BOLD, 14);
    /** Status font stored as <code>Font</code>. */
    private static final Font STATUS_FONT = new Font("SansSerif", Font.PLAIN, 10);
    /** Shadow stored as <code>BufferedImage</code>. */
    private static final BufferedImage SHADOW = shadow();
    /** Depth stored as <code>Comparator&lt;LobbyActor&gt;</code>. */
    private static final Comparator<LobbyActor> DEPTH = Comparator.comparingDouble((LobbyActor a) -> a.y)
            .thenComparingInt(a -> a.player.slot());
    /** Assets stored as <code>LobbyAssets</code>. */
    private final LobbyAssets assets;
    /** Sprites stored as <code>LobbyAssets.CharacterSprites[]</code>. */
    private final LobbyAssets.CharacterSprites[] sprites = new LobbyAssets.CharacterSprites[LobbyAssets.CHARACTERS.length];
    /** Requested stored as <code>boolean[]</code>. */
    private final boolean[] requested = new boolean[LobbyAssets.CHARACTERS.length];
    /** Cast stored as <code>ArrayList&lt;LobbyActor&gt;</code>. */
    private final ArrayList<LobbyActor> cast = new ArrayList<>(CourtyardPath.SLOTS.length);
    /** Worker stored as <code>ExecutorService</code>. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Courtyard image loader");
        thread.setDaemon(true);
        return thread;
    });
    /** Timer stored as <code>Timer</code>. */
    private final Timer timer;
    /** Last tick stored as <code>long</code>. */
    private long lastTick;
    /** Initialized stored as <code>boolean</code>. */
    private boolean initialized, automatic = true, paused, closed, photoLoaded;
    /** Reduced motion stored as <code>boolean</code>. */
    private boolean reducedMotion;
    /** Shadows stored as <code>boolean</code>. */
    private boolean shadows = !Boolean.getBoolean("deusto.lobby.lowQuality");
    /** Reflections stored as <code>boolean</code>. */
    private boolean reflections = shadows;
    /** Photo stored as <code>BufferedImage</code>. */
    private BufferedImage photo, defaultAvatar, backdrop;
    /** Side stored as <code>int</code>. */
    private int side, left, top;
    /** Planter stored as <code>Shape</code>. */
    private Shape planter;
    /** Completion listener stored as <code>BiConsumer&lt;Integer, String&gt;</code>. */
    private BiConsumer<Integer, String> completionListener;

    /**
     * Creates a new <code>LobbyScene</code>.
     */
    public LobbyScene() { this(null); }
    /**
     * Creates a new <code>LobbyScene</code>.
     *
     * @param resourceRoot resource root (<code>Path</code>)
     */
    public LobbyScene(Path resourceRoot) {
        assets = new LobbyAssets(resourceRoot);
        setOpaque(true);
        setBackground(new Color(20, 22, 23));
        getAccessibleContext().setAccessibleName("The courtyard");
        timer = new Timer(Boolean.getBoolean("deusto.lobby.lowQuality") ? 33 : 16, e -> {
            long now = System.nanoTime();
            double dt = (now - lastTick) / 1_000_000_000.0;
            lastTick = now;
            advance(dt);
        });
        timer.setCoalesce(true);
        worker.execute(() -> {
            BufferedImage courtyard = assets.readImage("LobbyClaustro.png");
            BufferedImage avatar = assets.readImage("DefaultProfile.jpg");
            SwingUtilities.invokeLater(() -> {
                if (closed) return;
                photo = courtyard;
                defaultAvatar = avatar;
                photoLoaded = true;
                backdrop = null;
                repaint();
            });
        });
    }

    /** Seed an offline snapshot. A supplied local ID can walk in alongside the seated snapshot. */
    public void setRoster(List<LobbyRoster.Entry> players, Integer arrivingLocalId) {
        reconcile(players, arrivingLocalId, false);
    }
    /** Network snapshots carry explicit late-join information, even if several updates preceded the first paint. */
    public void setLiveRoster(List<LobbyRoster.Entry> players) { reconcile(players, null, true); }
    /**
     * Performs the reconcile operation.
     *
     * @param players players (<code>List&lt;LobbyRoster.Entry&gt;</code>)
     * @param local local (<code>Integer</code>)
     * @param live live (<code>boolean</code>)
     */
    private void reconcile(List<LobbyRoster.Entry> players, Integer local, boolean live) {
        if (closed) return;
        Set<Integer> present = new HashSet<>();
        for (LobbyRoster.Entry p : players) {
            if (validAssignment(p)) present.add(p.playerID());
        }
        if (reducedMotion) cast.removeIf(a -> !present.contains(a.player.playerID()));
        for (LobbyActor a : cast) if (!present.contains(a.player.playerID())) a.leave(sprites(a));
        for (LobbyRoster.Entry p : players) {
            if (!validAssignment(p)) continue;
            // The server can give a departing player's costume to a different aisle immediately.
            cast.removeIf(a -> a.phase == LobbyActor.Phase.LEAVING && a.player.slot() != p.slot()
                    && a.player.character() == p.character());
            LobbyActor atSlot = null;
            for (LobbyActor a : cast) if (a.player.slot() == p.slot()) { atSlot = a; break; }
            if (atSlot != null && atSlot.player.character() == p.character() && (atSlot.player.playerID() == p.playerID() ||
                    (atSlot.phase == LobbyActor.Phase.LEAVING && p.profileId() != null &&
                            Objects.equals(atSlot.player.profileId(), p.profileId())))) {
                atSlot.rejoin(p);
                continue;
            }
            // The server may reuse a slot before the departed actor reaches the arcade.
            if (atSlot != null) cast.remove(atSlot);
            boolean enter = live ? !p.initiallyPresent() : initialized || Objects.equals(local, p.playerID());
            cast.add(new LobbyActor(p, enter && !reducedMotion));
            requestCharacter(p.character());
        }
        initialized = true;
        cast.sort(DEPTH);
        repaint();
    }
    /**
     * Returns the result of the valid assignment operation.
     *
     * @param p p (<code>LobbyRoster.Entry</code>)
     * @return the result of the check
     */
    private static boolean validAssignment(LobbyRoster.Entry p) {
        return p.slot() >= 0 && p.slot() < CourtyardPath.SLOTS.length
                && p.character() >= 0 && p.character() < LobbyAssets.CHARACTERS.length;
    }
    /**
     * Performs the request character operation.
     *
     * @param character character (<code>int</code>)
     */
    private void requestCharacter(int character) {
        if (requested[character]) return;
        requested[character] = true;
        worker.execute(() -> {
            LobbyAssets.CharacterSprites loaded = assets.loadCharacter(character);
            SwingUtilities.invokeLater(() -> {
                if (!closed) { sprites[character] = loaded; repaint(); }
            });
        });
    }

    /**
     * Returns the result of the assets ready operation.
     *
     * @return the result of the check
     */
    public boolean assetsReady() {
        for (int i = 0; i < sprites.length; i++) if (requested[i] && sprites[i] == null) return false;
        return photoLoaded;
    }
    /**
     * Returns the result of the sprites operation.
     *
     * @param a a (<code>LobbyActor</code>)
     * @return the resulting <code>LobbyAssets.CharacterSprites</code> value
     */
    private LobbyAssets.CharacterSprites sprites(LobbyActor a) {
        LobbyAssets.CharacterSprites s = sprites[a.player.character()];
        return s == null ? LobbyAssets.FALLBACK : s;
    }

    /**
     * Returns the result of the actors operation.
     *
     * @return the resulting <code>List&lt;ActorView&gt;</code> value
     */
    public List<ActorView> actors() {
        return cast.stream().map(a -> new ActorView(a.player.playerID(), a.player.slot(), a.player.character(), a.x, a.y,
                a.phase.name(), a.opacity)).toList();
    }

    /**
     * Sets the animation completion listener.
     * Updates <code>completionListener</code>.
     *
     * @param listener listener to use for notifications
     */
    public void setAnimationCompletionListener(BiConsumer<Integer, String> listener) {
        completionListener = listener;
    }
    /**
     * Performs the advance operation.
     *
     * @param seconds seconds (<code>double</code>)
     */
    public void advance(double seconds) {
        if (closed || paused || !(seconds > 0) || !Double.isFinite(seconds)) return;
        for (int i = cast.size() - 1; i >= 0; i--) {
            LobbyActor actor = cast.get(i);
            // On a cold launch, start the walk when its first real frame can be displayed.
            if (automatic && actor.phase == LobbyActor.Phase.ENTERING && sprites[actor.player.character()] == null) continue;
            if (actor.advance(seconds, sprites(actor), completionListener)) cast.remove(i);
        }
        cast.sort(DEPTH);
        repaint();
    }
    /**
     * Sets the paused.
     *
     * @param value value (<code>boolean</code>)
     */
    public void setPaused(boolean value) { paused = value; schedule(); }
    /**
     * Sets the reduced motion.
     *
     * @param value value (<code>boolean</code>)
     */
    public void setReducedMotion(boolean value) {
        if (value && !reducedMotion) {
            cast.removeIf(a -> a.phase == LobbyActor.Phase.LEAVING);
            for (int i = 0; i < cast.size(); i++) cast.set(i, new LobbyActor(cast.get(i).player, false));
            cast.sort(DEPTH);
        }
        reducedMotion = value;
        schedule();
        repaint();
    }
    /**
     * Sets the automatic.
     *
     * @param value value (<code>boolean</code>)
     */
    public void setAutomatic(boolean value) { automatic = value; schedule(); }
    /**
     * Sets the effects.
     *
     * @param shadows shadows (<code>boolean</code>)
     * @param reflections reflections (<code>boolean</code>)
     */
    public void setEffects(boolean shadows, boolean reflections) {
        this.shadows = shadows;
        this.reflections = reflections;
        repaint();
    }
    /**
     * Performs the schedule operation.
     */
    private void schedule() {
        if (automatic && !paused && !reducedMotion && !closed && isShowing()) {
            if (!timer.isRunning()) { lastTick = System.nanoTime(); timer.start(); }
        } else timer.stop();
    }
    /**
     * Adds the notify.
     */
    @Override public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(this::schedule);
    }
    /**
     * Removes the notify.
     */
    @Override public void removeNotify() { timer.stop(); super.removeNotify(); }
    /**
     * Closes the resources managed by this object.
     */
    @Override public void close() {
        closed = true;
        timer.stop();
        worker.shutdownNow();
        cast.clear();
        Arrays.fill(sprites, null);
        photo = defaultAvatar = backdrop = null;
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (closed || getWidth() < 1 || getHeight() < 1) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            prepareBackdrop();
            g.drawImage(backdrop, 0, 0, null);
            g.clipRect(left, top, side, side);
            for (LobbyActor a : cast) if (reflections) paintFigure(g, a, true);
            for (LobbyActor a : cast) if (shadows) paintShadow(g, a);
            boolean planterRestored = false;
            for (LobbyActor a : cast) {
                if (!planterRestored && a.y >= .891) { restorePlanter(g); planterRestored = true; }
                paintFigure(g, a, false);
            }
            if (!planterRestored) restorePlanter(g);
            for (LobbyActor a : cast) if (a.opacity > .005) paintOverlay(g, a);
        } finally {
            g.dispose();
        }
    }

    /**
     * Performs the prepare backdrop operation.
     */
    private void prepareBackdrop() {
        int w = getWidth(), h = getHeight();
        if (backdrop != null && backdrop.getWidth() == w && backdrop.getHeight() == h) return;
        // Bottom-align a square exposure. Wide windows crop the roof; all four aisles stay in frame.
        side = Math.min(w, Math.max(1, (int) (h / .52)));
        left = (w - side) / 2;
        top = h - side;
        backdrop = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = backdrop.createGraphics();
        g.setPaint(new GradientPaint(0, 0, new Color(23,27,32), 0, h, new Color(49,40,35)));
        g.fillRect(0, 0, w, h);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (photo != null) g.drawImage(photo, left, top, side, side, null);
        g.setPaint(new GradientPaint(0, 0, new Color(8,11,14,145), 0, Math.min(h/3, 136), new Color(8,11,14,0)));
        g.fillRect(0, 0, w, Math.min(h/3, 136));
        g.dispose();
        // Trace the foreground bench and its foliage. Restore these photographed pixels over actors in the rear aisle.
        double[] edge = {.280,.848, .312,.843, .318,.827, .335,.827, .341,.813, .359,.818,
                .369,.806, .383,.815, .403,.809, .411,.817, .428,.811, .446,.821, .468,.816,
                .482,.825, .487,.774, .490,.755, .504,.748, .520,.766, .527,.782, .524,.830,
                .598,.833, .598,.856, .522,.873, .521,.889, .280,.879};
        Path2D p = new Path2D.Double();
        p.moveTo(left + edge[0]*side, top + edge[1]*side);
        for (int i = 2; i < edge.length; i+=2) p.lineTo(left + edge[i]*side, top + edge[i+1]*side);
        p.closePath();
        planter = p;
    }
    /**
     * Restores the planter.
     *
     * @param g graphics context used for rendering
     */
    private void restorePlanter(Graphics2D g) {
        if (photo == null || cast.isEmpty()) return;
        Shape previous = g.getClip();
        g.clip(planter);
        g.drawImage(backdrop, 0, 0, null);
        g.setClip(previous);
    }

    /**
     * Paints the figure.
     *
     * @param g graphics context used for rendering
     * @param a a (<code>LobbyActor</code>)
     * @param reflection reflection (<code>boolean</code>)
     */
    private void paintFigure(Graphics2D g, LobbyActor a, boolean reflection) {
        if (automatic && sprites[a.player.character()] == null) return;
        LobbyAssets.CharacterSprites pack = sprites(a);
        LobbyAssets.Clip clip = pack.clip(a.clipName(pack));
        double clock = a.animationTime + (a.phase == LobbyActor.Phase.IDLE ? a.idleOffset : 0);
        float alpha = (float) Math.min(1, a.travelled / .185);
        if (a.previousClip != null && a.animationTime < .16) {
            float blend = (float) (a.animationTime / .16);
            paintFrame(g, a, pack.clip(a.previousClip), a.previousFrameTime, reflection, alpha * (1-blend));
            alpha *= blend;
        }
        paintFrame(g, a, clip, clock, reflection, alpha);
    }

    /**
     * Paints the frame.
     *
     * @param g graphics context used for rendering
     * @param a a (<code>LobbyActor</code>)
     * @param clip clip (<code>LobbyAssets.Clip</code>)
     * @param clock clock (<code>double</code>)
     * @param reflection reflection (<code>boolean</code>)
     * @param alpha alpha (<code>float</code>)
     */
    private void paintFrame(Graphics2D g, LobbyActor a, LobbyAssets.Clip clip, double clock,
                            boolean reflection, float alpha) {
        LobbyAssets.Frame frame = clip.frame(clock);
        double s = side * CourtyardPath.bodyHeight(a.y) / clip.bodyHeight();
        int x = (int) Math.round(left + a.x * side - clip.anchorX() * s);
        int foot = (int) Math.round(top + a.y * side);
        int width = Math.max(1, (int) Math.round(clip.width() * s));
        if (alpha < 1) g.setComposite(AlphaComposite.SrcOver.derive(alpha));
        if (reflection) {
            g.drawImage(frame.reflection(), x, foot, width, (int) (clip.anchorY() * s * .37), null);
        } else {
            g.drawImage(frame.image(), x, foot - (int) Math.round(clip.anchorY() * s),
                    width, (int) Math.round(clip.height() * s), null);
        }
        if (alpha < 1) g.setComposite(AlphaComposite.SrcOver);
    }

    /**
     * Paints the shadow.
     *
     * @param g graphics context used for rendering
     * @param a a (<code>LobbyActor</code>)
     */
    private void paintShadow(Graphics2D g, LobbyActor a) {
        if (automatic && sprites[a.player.character()] == null) return;
        double h = side * CourtyardPath.bodyHeight(a.y);
        int w = (int) (h * .54), depth = Math.max(3, (int) (h * .09));
        g.drawImage(SHADOW, left + (int)(a.x*side) - w/2, top + (int)(a.y*side) - depth/2, w, depth, null);
    }
    /**
     * Returns the result of the shadow operation.
     *
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage shadow() {
        BufferedImage out = new BufferedImage(90, 24, BufferedImage.TYPE_INT_ARGB_PRE);
        for (int y = 0; y < 24; y++) for (int x = 0; x < 90; x++) {
            double r = Math.pow((x-45) / 44.0, 2) + Math.pow((y-12) / 11.0, 2);
            out.setRGB(x, y, ((int) (149 * Math.exp(-3*r) * Math.max(0, 1-r))) << 24);
        }
        return out;
    }

    /**
     * Paints the overlay.
     *
     * @param g graphics context used for rendering
     * @param actor actor (<code>LobbyActor</code>)
     */
    private void paintOverlay(Graphics2D g, LobbyActor actor) {
        int width = Math.max(56, Math.min(154, (int) (side * .180)));
        int height = Math.max(25, Math.min(42, (int) (width * .31)));
        int cx = left + (int) (actor.x * side);
        int x = Math.max(left + 2, Math.min(left + side - width - 2, cx - width/2));
        int y = Math.max(1, top + (int) ((actor.y - CourtyardPath.bodyHeight(actor.y)) * side) - height - 6);
        g.setComposite(AlphaComposite.SrcOver.derive((float) actor.opacity));
        g.setColor(new Color(20,24,25,225));
        g.fillRoundRect(x,y,width,height,10,10);
        g.setColor(GOLD);
        g.drawRoundRect(x,y,width-1,height-1,10,10);
        int d = height - 10, ix = x + 5, iy = y + 5;
        Shape circle = new Ellipse2D.Double(ix, iy, d, d);
        BufferedImage picture = actor.player.picture() == null ? defaultAvatar : actor.player.picture();
        g.setColor(new Color(94,80,64));
        g.fill(circle);
        if (picture != null) {
            Shape old = g.getClip();
            g.clip(circle);
            int crop = Math.min(picture.getWidth(), picture.getHeight());
            int sx = (picture.getWidth() - crop)/2, sy = (picture.getHeight() - crop)/2;
            g.drawImage(picture, ix, iy, ix+d, iy+d, sx, sy, sx+crop, sy+crop, null);
            g.setClip(old);
        }
        g.setColor(GOLD);
        g.draw(circle);
        int tx = ix + d + 6, available = x + width - tx - 4;
        g.setFont(NAME_FONT.deriveFont(Math.max(9f, height * .34f)));
        g.setColor(new Color(248,238,215));
        String name = actor.player.name() == null ? "Guest" : actor.player.name();
        g.drawString(ellipsize(name, g.getFontMetrics(), available), tx, y + height/2);
        g.setFont(STATUS_FONT.deriveFont(Math.max(8f, height * .235f)));
        g.setColor(new Color(218,191,141));
        String status = actor.player.host() ? "HOST" : "CONNECTED";
        if (sprites[actor.player.character()] != null && sprites(actor).fallback()) {
            status = actor.player.host() ? "HOST · STAND-IN" : "STAND-IN";
        }
        g.drawString(ellipsize(status, g.getFontMetrics(), available), tx, y + height - 6);
        g.setComposite(AlphaComposite.SrcOver);
    }
    /**
     * Returns the result of the ellipsize operation.
     *
     * @param text text (<code>String</code>)
     * @param fm fm (<code>FontMetrics</code>)
     * @param width width (<code>int</code>)
     * @return the resulting <code>String</code> value
     */
    private static String ellipsize(String text, FontMetrics fm, int width) {
        if (fm.stringWidth(text) <= width) return text;
        int lo = 0, hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (fm.stringWidth(text.substring(0,mid) + "…") <= width) lo = mid;
            else hi = mid-1;
        }
        if (lo > 0 && Character.isHighSurrogate(text.charAt(lo-1))) lo--;
        return text.substring(0,lo) + "…";
    }
}
