package activation.Screen.AnimatedBackGround;

import javax.imageio.ImageIO;
import ui.noir.MenuAnimationClock;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import java.util.function.BooleanSupplier;

/**
 * Represents the animated back ground.
 * Extends <code>JPanel</code>.
 */
public class AnimatedBackGround extends JPanel {
    /** Current frame stored as <code>BufferedImage</code>. */
    private BufferedImage currentFrame;
    /** Still frame stored as <code>BufferedImage</code>. */
    private BufferedImage stillFrame;
    /** Still path stored as <code>Path</code>. */
    private Path stillPath;
    /** Still mode stored as <code>boolean</code>. */
    private boolean stillMode;
    /** Decoder stored as <code>ScheduledExecutorService</code>. */
    private final ScheduledExecutorService decoder = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "MenuAnimation");
        thread.setDaemon(true);
        return thread;
    });
    /** Generation stored as <code>AtomicInteger</code>. */
    private final AtomicInteger generation = new AtomicInteger();
    /** Task stored as <code>ScheduledFuture&lt;?&gt;</code>. */
    private ScheduledFuture<?> task;
    /** Ink stored as <code>Color</code>. */
    private static final Color INK = new Color(16, 13, 16);
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = new Color(183, 154, 116);
    /** Transition ms stored as <code>int</code>. */
    private static final int TRANSITION_MS = 3550;
    // Set these to match the original video. All indices are zero-based.
    /** Menu fps stored as <code>int</code>. */
    private static final int MENU_FPS = Math.max(1, Math.min(60, Integer.getInteger("deusto.menu.fps", 30)));
    /** Storm flashes stored as <code>boolean</code>. */
    private static final boolean STORM_FLASHES = !Boolean.getBoolean("deusto.menu.noFlashes");
    /** Storm presence stored as <code>boolean</code>. */
    private static final boolean STORM_PRESENCE = !Boolean.getBoolean("deusto.menu.noPresence");
    /** Storm random stored as <code>Random</code>. */
    private final Random stormRandom = new Random();
    /** Next strike stored as <code>long</code>. */
    private long nextStrike, strikeAt, thunderAt;
    /** Strike count stored as <code>int</code>. */
    private int strikeCount, thunderVariant;
    /** Presence stored as <code>boolean</code>. */
    private boolean presence;
    /** Fog sprite stored as <code>BufferedImage</code>. */
    private BufferedImage fogSprite;
    /** Scaled fog stored as <code>BufferedImage[]</code>. */
    private final BufferedImage[] scaledFog = new BufferedImage[3];
    /** Fog w stored as <code>int</code>. */
    private int fogW, fogH;
    /** Lightning bolt stored as <code>Path2D.Double</code>. */
    private Path2D.Double lightningBolt;
    /** Thunder clips stored as <code>Clip[]</code>. */
    private Clip[] thunderClips;
    /** Thunder loading stored as <code>boolean</code>. */
    private boolean thunderLoading, thunderFailed;
    /**
     * Returns the result of the menu audio operation.
     *
     * @param file file (<code>String</code>)
     * @return the resulting <code>Path</code> value
     */
    private static Path menuAudio(String file) {
        Path resources = utils.AppPaths.resolve("innerProy", "ressources");
        Path cinematic = resources.resolve("CinematicMenu").resolve("audio").resolve(file);
        return !Boolean.getBoolean("deusto.menu.legacyFrames") && Files.isRegularFile(cinematic)
                ? cinematic : resources.resolve("audio").resolve(file);
    }
    /** Thunder audio stored as <code>Path[]</code>. */
    private static final Path[] THUNDER_AUDIO = {
            menuAudio("menu_thunder_01.wav"),
            menuAudio("menu_thunder_02.wav")};
    /** First frame stored as <code>int</code>. */
    private static final int FIRST_FRAME = Integer.getInteger("deusto.menu.firstFrame", 0);
    /** Idle end frame stored as <code>int</code>. */
    private static final int IDLE_END_FRAME = Integer.getInteger("deusto.menu.idleEndFrame", 42);
    /** Entry frame stored as <code>int</code>. */
    private static final int ENTRY_FRAME = Integer.getInteger("deusto.menu.entryFrame", 120);
    /** Arch ms stored as <code>int</code>. */
    private static final int ARCH_MS = 1050;
    /** Entry door x stored as <code>double</code>. */
    private static final double ENTRY_DOOR_X = .55;
    /** Entry door y stored as <code>double</code>. */
    private static final double ENTRY_DOOR_Y = .62;
    /** Sequence stored as <code>FrameSequence</code>. */
    private FrameSequence sequence;
    /** Shot ms stored as <code>int</code>. */
    private static final int SHOT_MS = 850;
    /** Dissolve ms stored as <code>int</code>. */
    private static final int DISSOLVE_MS = 260;
    /** Story mode stored as <code>boolean</code>. */
    private boolean storyMode;
    /** Continuous mode stored as <code>boolean</code>. */
    private boolean continuousMode;
    /** Threshold ms stored as <code>int</code>. */
    private static final int THRESHOLD_MS = 2600;
    /** Unlock ms stored as <code>int</code>. */
    private static final int UNLOCK_MS = 1120, DOOR_OPEN_MS = 1490;
    /** Threshold active stored as <code>boolean</code>. */
    private boolean thresholdActive, unlockPlayed, doorPlayed;
    /** Threshold clips stored as <code>Clip[]</code>. */
    private final Clip[] thresholdClips = new Clip[2];
    /** Threshold audio requested stored as <code>boolean</code>. */
    private boolean thresholdAudioRequested;
    /** Threshold audio stored as <code>Path[]</code>. */
    private static final Path[] THRESHOLD_AUDIO = {
            menuAudio("menu_unlock.wav"), menuAudio("menu_door_open.wav")};
    /** Approach millis stored as <code>int</code>. */
    private int approachMillis = 4200;
    /** Scene door x stored as <code>double</code>. */
    private double sceneDoorX = .662, sceneDoorY = .586, sceneMaxZoom = 1.38;
    /** Continuous started stored as <code>long</code>. */
    private long continuousStarted;
    /** Accelerated scene stored as <code>java.awt.image.VolatileImage</code>. */
    private java.awt.image.VolatileImage acceleratedScene;
    /** Accelerated source stored as <code>BufferedImage</code>. */
    private BufferedImage acceleratedSource;
    /** Accelerated config stored as <code>GraphicsConfiguration</code>. */
    private GraphicsConfiguration acceleratedConfig;
    /** Splash seeds stored as <code>double[][]</code>. */
    private final double[][] splashSeeds = new double[18][4];
    /** Story future stored as <code>CompletableFuture&lt;List&lt;BufferedImage&gt;&gt;</code>. */
    private CompletableFuture<List<BufferedImage>> storyFuture;
    /** Story shots stored as <code>List&lt;BufferedImage&gt;</code>. */
    private List<BufferedImage> storyShots;
    /** Story started stored as <code>long</code>. */
    private long storyStarted, storyWaiting;
    /** Story index stored as <code>int</code>. */
    private int storyIndex;
    /** Story mix stored as <code>float</code>. */
    private float storyMix;
    /** Story rasters stored as <code>BufferedImage[]</code>. */
    private BufferedImage[] storyRasters;
    /** Story raster w stored as <code>int</code>. */
    private int storyRasterW, storyRasterH;

    /** Sequence mode stored as <code>boolean</code>. */
    private boolean sequenceMode, sequenceEntry;
    /** Displayed frame stored as <code>int</code>. */
    private int displayedFrame = -1, firstFrame, idleEndFrame, entryFrame;
    /** Frame cursor stored as <code>double</code>. */
    private double frameCursor;
    /** Loop fade ms stored as <code>int</code>. */
    private static final int LOOP_FADE_MS = 360;
    /** Loop fade started stored as <code>long</code>. */
    private long loopFadeStarted, lastFrameAdvance;
    /** Loop blend stored as <code>float</code>. */
    private float loopBlend;
    /** Loop start image stored as <code>BufferedImage</code>. */
    private BufferedImage loopStartImage;
    /** Entering after blend stored as <code>boolean</code>. */
    private boolean enteringAfterBlend;
    /** Entry wait started stored as <code>long</code>. */
    private long entryWaitStarted;
    /** Frame tick stored as <code>long</code>. */
    private long frameTick, archStarted;
    /** Entry start frame stored as <code>int</code>. */
    private int entryStartFrame;
    /** Frame shade stored as <code>BufferedImage</code>. */
    private BufferedImage frameShade;
    /** Menu render stored as <code>BufferedImage</code>. */
    private BufferedImage menuRender, menuRenderSource;
    /** Menu render w stored as <code>int</code>. */
    private int menuRenderW, menuRenderH, menuLogicalW, menuLogicalH;
    /** Menu render config stored as <code>GraphicsConfiguration</code>. */
    private GraphicsConfiguration menuRenderConfig;
    /** Debug fps stored as <code>boolean</code>. */
    private static final boolean DEBUG_FPS = Boolean.getBoolean("deusto.menu.debugFps");
    /** Fps started stored as <code>long</code>. */
    private long fpsStarted;
    /** Fps paints stored as <code>int</code>. */
    private int fpsPaints, fpsChanges;
    /** Fps last frame stored as <code>BufferedImage</code>. */
    private BufferedImage fpsLastFrame;

    /** Door x stored as <code>double</code>. */
    private static final double DOOR_X = .622;
    /** Door y stored as <code>double</code>. */
    private static final double DOOR_Y = .622;
    /** Walk cycle seconds stored as <code>double</code>. */
    private static final double WALK_CYCLE_SECONDS = 14.0;
    /** Walk min zoom stored as <code>double</code>. */
    private static final double WALK_MIN_ZOOM = 1.10;
    /** Walk max zoom stored as <code>double</code>. */
    private static final double WALK_MAX_ZOOM = 1.29;
    /** Max zoom stored as <code>double</code>. */
    private static final double MAX_ZOOM = 1.55;
    /** Frame ms stored as <code>int</code>. */
    private static final int FRAME_MS = 16;
    /** Reveal ms stored as <code>int</code>. */
    private static final int REVEAL_MS = 1200;
    /** Asset wait limit ms stored as <code>int</code>. */
    private static final int ASSET_WAIT_LIMIT_MS = 5000;
    /** Loading ms stored as <code>int</code>. */
    private static final int LOADING_MS = 4400;
    /** Completion ms stored as <code>int</code>. */
    private static final int COMPLETION_MS = 600;
    /** Loading messages stored as <code>String[]</code>. */
    private static final String[] LOADING_MESSAGES = {
            "Loading network packets...",
            "Loading environment content...",
            "Preparing investigator profiles...",
            "Initializing the Courtyard..."
    };
    /** Cinematic timer stored as <code>MenuAnimationClock.Subscription</code>. */
    private final MenuAnimationClock.Subscription cinematicTimer = MenuAnimationClock.subscribe(this::updateCinematic);
    /** Cinematic stored as <code>boolean</code>. */
    private boolean cinematic;
    /** Cinematic started stored as <code>long</code>. */
    private long cinematicStarted;
    /** Cinematic progress stored as <code>double</code>. */
    private double cinematicProgress;
    /** Menu snapshot stored as <code>BufferedImage</code>. */
    private BufferedImage menuSnapshot;
    /** Cinematic finished stored as <code>Runnable</code>. */
    private Runnable cinematicFinished;
    /** Connection ready stored as <code>BooleanSupplier</code>. */
    private BooleanSupplier connectionReady = () -> true;
    /** Loading tick stored as <code>long</code>. */
    private long loadingTick;
    /** Loading elapsed stored as <code>double</code>. */
    private double loadingElapsed;
    /** Completion elapsed stored as <code>double</code>. */
    private double completionElapsed;
    /** Loading stored as <code>boolean</code>. */
    private boolean loading;
    /** Loading backdrop stored as <code>BufferedImage</code>. */
    private BufferedImage loadingBackdrop;
    /** Scene texture stored as <code>BufferedImage</code>. */
    private BufferedImage sceneTexture;
    /**
     * Represents the data record for camera.
     * @param zoom zoom (<code>double</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param focus focus (<code>double</code>)
     */
    private record Camera(double zoom, double x, double y, double focus) {}
    /** Camera raster stored as <code>BufferedImage</code>. */
    private BufferedImage cameraRaster, sampledTexture;
    /** Output pixels stored as <code>int[]</code>. */
    private int[] outputPixels, texturePixels, xIndex, xNext, xWeight;
    /** Render threads stored as <code>int</code>. */
    private static final int RENDER_THREADS = Math.max(1, Math.min(6, Runtime.getRuntime().availableProcessors()));
    /** Render pool stored as <code>ForkJoinPool</code>. */
    private final ForkJoinPool renderPool = new ForkJoinPool(Math.max(1, RENDER_THREADS - 1));
    /** Row scratch a stored as <code>int[][]</code>. */
    private int[][] rowScratchA, rowScratchB;
    /** Shade mask stored as <code>byte[]</code>. */
    private byte[] shadeMask;
    /** Native width stored as <code>int</code>. */
    private int nativeWidth, nativeHeight;

    /** Rain audio stored as <code>Path</code>. */
    private static final Path RAIN_AUDIO = menuAudio("menu_rain.wav");
    /** Motion enabled stored as <code>boolean</code>. */
    private boolean motionEnabled = true;
    /** Atmosphere timer stored as <code>MenuAnimationClock.Subscription</code>. */
    private final MenuAnimationClock.Subscription atmosphereTimer = MenuAnimationClock.subscribe(this::updateAtmosphere);
    /**
     * Updates the atmosphere.
     */
    private void updateAtmosphere() {
        if (!isShowing() || cinematic || !stillMode || !motionEnabled) {
            atmosphereTimer.stop();
        } else {
            updateStorm();
            updateMansion();
            syncSteps();
            repaint();
        }
    }
    /** Atmosphere started stored as <code>long</code>. */
    private long atmosphereStarted = System.nanoTime();
    /** Frozen time stored as <code>double</code>. */
    private double frozenTime;
    /** Entry time stored as <code>double</code>. */
    private double entryTime;
    /** Rain stored as <code>double[][]</code>. */
    private final double[][] rain = new double[210][5];
    /** Rain paths stored as <code>Path2D.Float[]</code>. */
    private final Path2D.Float[] rainPaths = {new Path2D.Float(), new Path2D.Float(), new Path2D.Float()};
    /** Rain strokes stored as <code>BasicStroke[]</code>. */
    private static final BasicStroke[] RAIN_STROKES = {
            new BasicStroke(.65f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND),
            new BasicStroke(.65f + .40f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND),
            new BasicStroke(.65f + 2 * .40f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)};
    /** Rain color stored as <code>Color</code>. */
    private static final Color RAIN_COLOR = new Color(192, 207, 220);
    /** Splash color stored as <code>Color</code>. */
    private static final Color SPLASH_COLOR = new Color(179,193,201);
    /** Splash stroke stored as <code>BasicStroke</code>. */
    private static final BasicStroke SPLASH_STROKE = new BasicStroke(.75f);
    /** Splash shape stored as <code>java.awt.geom.Ellipse2D.Double</code>. */
    private final java.awt.geom.Ellipse2D.Double splashShape = new java.awt.geom.Ellipse2D.Double();
    /** Audio loader stored as <code>ExecutorService</code>. */
    private final ExecutorService audioLoader = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Menu rain audio");
        thread.setDaemon(true);
        return thread;
    });
    /** Rain clip stored as <code>Clip</code>. */
    private Clip rainClip, stepsClip;
    /** Steps loading stored as <code>boolean</code>. */
    private boolean stepsLoading, stepsFailed;
    /** Steps audio stored as <code>Path</code>. */
    private static final Path STEPS_AUDIO = menuAudio("menu_steps.wav");
    /** Audio loading stored as <code>boolean</code>. */
    private boolean audioLoading, disposed, audioFailed, muted;
    /** Rain volume stored as <code>int</code>. */
    private int rainVolume = 80;

    /**
     * Sets the ambient preferences.
     *
     * @param soundVolume sound volume (<code>int</code>)
     * @param muted muted (<code>boolean</code>)
     * @param animations animations (<code>boolean</code>)
     */
    public void setAmbientPreferences(int soundVolume, boolean muted, boolean animations) {
        requireEdt();
        this.rainVolume = Math.max(0, Math.min(100, soundVolume));
        this.muted = muted;
        if (motionEnabled != animations) {
            if (!animations) frozenTime = atmosphereTime();
            else atmosphereStarted = System.nanoTime() - (long) (frozenTime * 1_000_000_000L);
            motionEnabled = animations;
        }
        frameTick = System.nanoTime();
        syncAtmosphere();
        repaint();
    }

    /**
     * Returns the result of the atmosphere time operation.
     *
     * @return the resulting <code>double</code> value
     */
    private double atmosphereTime() {
        return motionEnabled ? (System.nanoTime() - atmosphereStarted) / 1_000_000_000.0 : frozenTime;
    }
    /**
     * Performs the sync atmosphere operation.
     */
    private void syncAtmosphere() {
        boolean active = !disposed && isShowing() && stillMode && !cinematic && currentFrame != null;
        if (active && nextStrike == 0) nextStrike = System.nanoTime() + 4_800_000_000L;
        if (active && !muted && rainVolume > 0) {
            loadThunder();
            if (continuousMode) {
                loadThresholdAudio();
                if (motionEnabled) loadMansionAudio();
            }
        }
        if (!isShowing() || loading || muted || rainVolume == 0 || !motionEnabled) stopThresholdAudio();
        if (!isShowing() || loading || muted || rainVolume == 0 || !motionEnabled) stopThunder();
        if ((!active && !cinematic) || !motionEnabled) resetMansion(false);
        if (muted || rainVolume == 0 || !isShowing() || cinematic) {
            if (mansionClip != null) mansionClip.stop();
        }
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
        syncSteps();
        if (mansionClip != null && mansionClip.isOpen() && mansionClip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) mansionClip.getControl(FloatControl.Type.MASTER_GAIN);
            float db = (float)(20*Math.log10(Math.max(.001,.30*rainVolume/100.0)));
            setGainIfChanged(gain, db);
        }
        if (rainClip == null) return;
        if (rainClip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) rainClip.getControl(FloatControl.Type.MASTER_GAIN);
            double envelope = cinematic ? 1 - smooth((cinematicProgress - (thresholdActive ? .34 : .62)) / (thresholdActive ? .42 : .36)) : 1;
            float db = (float) (20 * Math.log10(Math.max(.001, .65 * rainVolume / 100.0 * envelope)));
            setGainIfChanged(gain, db);
        }
        if (audible) {
            if (!rainClip.isRunning()) rainClip.loop(Clip.LOOP_CONTINUOUSLY);
        } else rainClip.stop();
    }
    /**
     * Sets the gain if changed.
     *
     * @param gain gain (<code>FloatControl</code>)
     * @param db db (<code>float</code>)
     */
    private static void setGainIfChanged(FloatControl gain, float db) {
        float bounded = Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db));
        if (Math.abs(gain.getValue() - bounded) > .05f) gain.setValue(bounded);
    }
    /**
     * Performs the sync steps operation.
     */
    private void syncSteps() {
        boolean walking = !thresholdActive && !disposed && isShowing() && stillMode && motionEnabled && cinematic && (continuousMode || storyMode || sequenceEntry && sequenceMode)
                && !loading && archStarted == 0 && loopFadeStarted == 0
                && lastFrameAdvance != 0 && elapsed(lastFrameAdvance) < 220
                && !muted && rainVolume > 0;
        if (!continuousMode && !thresholdActive && !disposed && isShowing() && stillMode && !muted && rainVolume > 0 && !loading
                && stepsClip == null && !stepsLoading && !stepsFailed) {
            stepsLoading = true;
            audioLoader.execute(() -> {
                Clip loaded = null;
                try (AudioInputStream input = AudioSystem.getAudioInputStream(STEPS_AUDIO.toFile())) {
                    loaded = AudioSystem.getClip();
                    loaded.open(input);
                } catch (Exception ex) {
                    if (loaded != null) loaded.close();
                    loaded = null;
                    System.err.println("Menu steps audio unavailable: " + ex.getMessage());
                }
                Clip result = loaded;
                SwingUtilities.invokeLater(() -> {
                    stepsLoading = false;
                    if (disposed) { if (result != null) result.close(); return; }
                    stepsClip = result;
                    stepsFailed = result == null;
                    syncSteps();
                });
            });
        }
        if (stepsClip == null) return;
        if (walking) {
            if (stepsClip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) stepsClip.getControl(FloatControl.Type.MASTER_GAIN);
                float db = (float) (20 * Math.log10(Math.max(.001, .55 * rainVolume / 100.0)));
                setGainIfChanged(gain, db);
            }
            if (!stepsClip.isRunning()) stepsClip.loop(Clip.LOOP_CONTINUOUSLY);
        } else if (stepsClip.isRunning()) {
            stepsClip.stop();
            stepsClip.setFramePosition(0);
        }
    }
    /**
     * Loads the threshold audio.
     */
    private void loadThresholdAudio() {
        if (thresholdAudioRequested || disposed) return;
        thresholdAudioRequested = true;
        audioLoader.execute(() -> {
            Clip[] loaded = new Clip[THRESHOLD_AUDIO.length];
            for (int i = 0; i < loaded.length; i++) {
                try (AudioInputStream input = AudioSystem.getAudioInputStream(THRESHOLD_AUDIO[i].toFile())) {
                    loaded[i] = AudioSystem.getClip();
                    loaded[i].open(input);
                } catch (Exception ex) {
                    if (loaded[i] != null) loaded[i].close();
                    loaded[i] = null;
                    System.err.println("Threshold audio unavailable: " + ex.getMessage());
                }
            }
            SwingUtilities.invokeLater(() -> {
                if (disposed) { for (Clip c : loaded) if (c != null) c.close(); return; }
                System.arraycopy(loaded, 0, thresholdClips, 0, loaded.length);
            });
        });
    }

    /**
     * Performs the play threshold cue operation.
     *
     * @param index index (<code>int</code>)
     * @param volume volume (<code>double</code>)
     */
    private void playThresholdCue(int index, double volume) {
        if (disposed || !isShowing() || muted || rainVolume == 0 || !motionEnabled || loading) return;
        Clip clip = thresholdClips[index];
        if (clip == null || !clip.isOpen()) return;
        clip.stop();
        clip.setFramePosition(0);
        if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            float db = (float) (20 * Math.log10(Math.max(.001, volume * rainVolume / 100.0)));
            setGainIfChanged(gain, db);
        }
        clip.start();
    }

    /**
     * Stops the threshold audio.
     */
    private void stopThresholdAudio() {
        for (Clip clip : thresholdClips) if (clip != null && clip.isRunning()) clip.stop();
    }

    /**
     * Stops the atmosphere.
     */
    private void stopAtmosphere() {
        stopThresholdAudio();
        atmosphereTimer.stop();
        stopThunder();
        if (rainClip != null) rainClip.stop();
        if (stepsClip != null) { stepsClip.stop(); stepsClip.setFramePosition(0); }
    }

    /**
     * Loads the thunder.
     */
    private void loadThunder() {
        if (thunderClips != null || thunderLoading || thunderFailed || disposed) return;
        thunderLoading = true;
        audioLoader.execute(() -> {
            Clip[] clips = new Clip[THUNDER_AUDIO.length];
            for (int i = 0; i < clips.length; i++) {
                try (AudioInputStream input = AudioSystem.getAudioInputStream(THUNDER_AUDIO[i].toFile())) {
                    clips[i] = AudioSystem.getClip();
                    clips[i].open(input);
                } catch (Exception ex) {
                    if (clips[i] != null) clips[i].close();
                    clips[i] = null;
                    System.err.println("Thunder audio unavailable: " + ex.getMessage());
                }
            }
            SwingUtilities.invokeLater(() -> {
                thunderLoading = false;
                if (disposed) { for (Clip c : clips) if (c != null) c.close(); return; }
                thunderClips = clips;
                thunderFailed = java.util.Arrays.stream(clips).allMatch(java.util.Objects::isNull);
            });
        });
    }

    /**
     * Stops the thunder.
     */
    private void stopThunder() {
        thunderAt = 0;
        if (thunderClips != null) for (Clip clip : thunderClips) if (clip != null) clip.stop();
    }

    /** Living mansion stored as <code>boolean</code>. */
    private static final boolean LIVING_MANSION = !Boolean.getBoolean("deusto.menu.noLivingMansion");
    /** Living debug stored as <code>boolean</code>. */
    private static final boolean LIVING_DEBUG = Boolean.getBoolean("deusto.menu.livingDebug");
    /** Mansion random stored as <code>Random</code>. */
    private final Random mansionRandom = new Random();
    /** Mansion stored as <code>MansionEffects</code>. */
    private MansionEffects mansion = new MansionEffects();
    /** Mansion next stored as <code>long</code>. */
    private long mansionNext, mansionStarted;
    /** Mansion event stored as <code>int</code>. */
    private int mansionEvent = -1, previousMansionEvent = -1;
    /** Mansion cue played stored as <code>boolean</code>. */
    private boolean mansionCuePlayed, mansionAudioRequested;
    /** Mansion clip stored as <code>Clip</code>. */
    private Clip mansionClip;

    /**
     * Updates the mansion.
     */
    private void updateMansion() {
        if (!LIVING_MANSION || !continuousMode || !stillMode || cinematic || loading || disposed
                || !isShowing() || !motionEnabled || currentFrame == null) return;
        long now = System.nanoTime();
        if (mansionNext == 0) mansionNext = now + (LIVING_DEBUG ? 1200 : 6500 + mansionRandom.nextInt(4500)) * 1_000_000L;
        if (mansionEvent >= 0) {
            double age = elapsed(mansionStarted);
            if (mansionEvent == 2 && age >= 650 && !mansionCuePlayed) {
                mansionCuePlayed = true;
                if (!muted && rainVolume > 0) playMansionCue();
            }
            if (age >= mansionDuration(mansionEvent)) {
                if (mansionClip != null && mansionClip.isRunning()) mansionClip.stop();
                mansionEvent = -1;
                mansionNext = now + (LIVING_DEBUG ? 1800 : 12000 + mansionRandom.nextInt(15000)) * 1_000_000L;
            }
        } else if (now >= mansionNext) {
            int event;
            if (LIVING_DEBUG) event = (previousMansionEvent + 1) % 3;
            else {
                do { event = mansionRandom.nextInt(3); } while (event == previousMansionEvent);
            }
            if (event == 2 && !STORM_PRESENCE) event = previousMansionEvent == 0 ? 1 : 0;
            mansionEvent = previousMansionEvent = event;
            mansionStarted = now;
            mansionCuePlayed = false;
            if (LIVING_DEBUG) System.out.println("[Living Mansion] " + new String[]{"Window blackout", "Lantern flicker", "Window shadow"}[event]);
        }
    }

    /**
     * Returns the result of the mansion duration operation.
     *
     * @param event event (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    private static int mansionDuration(int event) {
        return event == 0 ? 4200 : event == 1 ? 3000 : 3400;
    }

    /**
     * Resets the mansion.
     *
     * @param preserveVisual preserve visual (<code>boolean</code>)
     */
    private void resetMansion(boolean preserveVisual) {
        if (mansionClip != null) mansionClip.stop();
        if (!preserveVisual) {
            mansionNext = mansionStarted = 0;
            mansionEvent = -1;
            mansionCuePlayed = false;
        }
    }

    /**
     * Loads the mansion audio.
     */
    private void loadMansionAudio() {
        if (mansionAudioRequested || disposed || !LIVING_MANSION || !STORM_PRESENCE) return;
        mansionAudioRequested = true;
        Path path = menuAudio("menu_presence.wav");
        if (!Files.isRegularFile(path)) return;
        audioLoader.execute(() -> {
            Clip clip = null;
            try (AudioInputStream input = AudioSystem.getAudioInputStream(path.toFile())) {
                clip = AudioSystem.getClip();
                clip.open(input);
            } catch (Exception ex) {
                if (clip != null) clip.close();
                clip = null;
            }
            Clip result = clip;
            SwingUtilities.invokeLater(() -> {
                if (disposed) { if (result != null) result.close(); return; }
                mansionClip = result;
            });
        });
    }

    /**
     * Performs the play mansion cue operation.
     */
    private void playMansionCue() {
        if (mansionClip == null || !mansionClip.isOpen() || !isShowing() || cinematic || muted || rainVolume == 0) return;
        mansionClip.stop();
        mansionClip.setFramePosition(0);
        if (mansionClip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) mansionClip.getControl(FloatControl.Type.MASTER_GAIN);
            float db = (float) (20 * Math.log10(Math.max(.001, .30 * rainVolume / 100.0)));
            setGainIfChanged(gain, db);
        }
        mansionClip.start();
    }

    /**
     * Paints the mansion.
     *
     * @param g graphics context used for rendering
     * @param source source (<code>BufferedImage</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param iw iw (<code>double</code>)
     * @param ih ih (<code>double</code>)
     * @param opacity opacity (<code>double</code>)
     */
    private void paintMansion(Graphics2D g, BufferedImage source, double x, double y, double iw, double ih, double opacity) {
        if (!LIVING_MANSION || !continuousMode || !motionEnabled || opacity <= .001) return;
        boolean flashShadow = !cinematic && STORM_FLASHES && STORM_PRESENCE && presence && strikeAt != 0 && elapsed(strikeAt) < 1100;
        if (mansionEvent < 0 && !flashShadow) return;
        mansion.prepare(source);
        double age = mansionStarted == 0 ? 0 : elapsed(mansionStarted);
        if (mansionEvent == 0) {
            double dim = smooth(age / 650) * (1 - smooth((age - 3000) / 1200));
            mansion.window.draw(g, x,y,iw,ih,opacity * .91 * dim, mansion.window.dark);
        } else if (mansionEvent == 1) {
            double envelope = smooth(age / 300) * (1 - smooth((age - 2300) / 700));
            double flicker = .38 + .29 * Math.sin(age * .009) + .20 * Math.sin(age * .014 + 1.2);
            double dim = opacity * envelope * Math.max(.10, Math.min(.90, flicker));
            mansion.lamp.draw(g,x,y,iw,ih,dim,mansion.lamp.dark);
            mansion.reflection.draw(g,x,y,iw,ih,dim*.62,mansion.reflection.dark);
        } else if (mansionEvent == 2 && STORM_PRESENCE) {
            double progress = Math.max(0, Math.min(1, age / 3400));
            double strength = smooth(progress / .18) * (1 - smooth((progress - .78) / .22));
            mansion.drawShadow(g,x,y,iw,ih,progress,opacity * strength * .95);
        }
        if (flashShadow && mansionEvent != 2) {
            double ageFlash = elapsed(strikeAt);
            double strength = smooth(ageFlash / 120) * (1 - smooth((ageFlash - 170) / 850));
            mansion.drawShadow(g,x,y,iw,ih,.52,opacity*.88*strength);
        }
    }

    /**
     * Represents the mansion effects.
     */
    private static final class MansionEffects {
        /** Source stored as <code>BufferedImage</code>. */
        BufferedImage source;
        /** Window stored as <code>WarmRegion</code>. */
        WarmRegion window, shadowWindow, lamp, reflection;
        /** Shadows stored as <code>BufferedImage[]</code>. */
        BufferedImage[] shadows;
        /**
         * Performs the prepare operation.
         *
         * @param image image (<code>BufferedImage</code>)
         */
        void prepare(BufferedImage image) {
            if (source == image) return;
            source = image;
            // Coordinates are normalized to the Continuous Storm artwork, not the window size.
            window = new WarmRegion(image, .619, .147, .651, .302);
            shadowWindow = new WarmRegion(image, .652, .165, .682, .324);
            lamp = new WarmRegion(image, .849, .528, .884, .625);
            reflection = new WarmRegion(image, .842, .795, .893, .990);
            shadows = new BufferedImage[48];
            for (int i=0;i<shadows.length;i++) shadows[i] = shadowWindow.shadow(i/(double)(shadows.length-1));
        }
        /**
         * Draws the shadow.
         *
         * @param g graphics context used for rendering
         * @param x x (<code>double</code>)
         * @param y y (<code>double</code>)
         * @param iw iw (<code>double</code>)
         * @param ih ih (<code>double</code>)
         * @param progress progress (<code>double</code>)
         * @param opacity opacity (<code>double</code>)
         */
        void drawShadow(Graphics2D g,double x,double y,double iw,double ih,double progress,double opacity) {
            double index = Math.max(0, Math.min(shadows.length-1,progress*(shadows.length-1)));
            int lo = (int)index, hi = Math.min(shadows.length-1,lo+1);
            double mix = index-lo;
            shadowWindow.draw(g,x,y,iw,ih,opacity*(1-mix),shadows[lo]);
            if (mix>.001) shadowWindow.draw(g,x,y,iw,ih,opacity*mix,shadows[hi]);
        }
        /**
         * Clears the value or state handled by this method.
         */
        void clear() { source = null; window = shadowWindow = lamp = reflection = null; shadows = null; }
    }

    /**
     * Represents the warm region.
     */
    private static final class WarmRegion {
        /** Nx stored as <code>double</code>. */
        final double nx,ny,nw,nh;
        /** Dark stored as <code>BufferedImage</code>. */
        final BufferedImage dark;
        /** Width stored as <code>int</code>. */
        final int width,height;

        /**
         * Creates a new <code>WarmRegion</code>.
         *
         * @param source source (<code>BufferedImage</code>)
         * @param x0 x0 (<code>double</code>)
         * @param y0 y0 (<code>double</code>)
         * @param x1 x1 (<code>double</code>)
         * @param y1 y1 (<code>double</code>)
         */
        WarmRegion(BufferedImage source,double x0,double y0,double x1,double y1) {
            int sw=source.getWidth(),sh=source.getHeight();
            int sx=Math.min(sw-1,(int)Math.floor(sw*x0)), sy=Math.min(sh-1,(int)Math.floor(sh*y0));
            width=Math.max(1,Math.min(sw-sx,(int)Math.ceil(sw*x1)-sx));
            height=Math.max(1,Math.min(sh-sy,(int)Math.ceil(sh*y1)-sy));
            nx=sx/(double)sw; ny=sy/(double)sh; nw=width/(double)sw; nh=height/(double)sh;
            dark=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB_PRE);
            int[] pixels=source.getRGB(sx,sy,width,height,null,0,width);
            for (int j=0;j<height;j++) for(int i=0;i<width;i++) {
                int p=pixels[j*width+i],r=p>>16&255,gr=p>>8&255,b=p&255;
                double warm=smooth((r-b-12)/65.0)*smooth((r-35)/100.0)*smooth((gr-20)/65.0);
                double feather=smooth(Math.min(i,width-1-i)/Math.max(1.0,width*.10))*smooth(Math.min(j,height-1-j)/Math.max(1.0,height*.09));
                int a=(int)Math.round(255*warm*feather);
                // Darken the actual warm highlights, leaving the stone and window bars visible.
                dark.setRGB(i,j,(a<<24)|(Math.max(8,r/9)<<16)|(Math.max(9,gr/8)<<8)|Math.max(13,b/5));
            }
        }

        /**
         * Returns the result of the shadow operation.
         *
         * @param progress progress (<code>double</code>)
         * @return the resulting <code>BufferedImage</code> value
         */
        BufferedImage shadow(double progress) {
            BufferedImage image=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g=image.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                double cx=width*(-.28+1.56*progress), cy=height*.64;
                double head=width*.20;
                g.setColor(new Color(10,11,16,220));
                g.fill(new java.awt.geom.Ellipse2D.Double(cx-head*.5,cy-height*.25,head,head*1.25));
                Path2D.Double body=new Path2D.Double();
                body.moveTo(cx-head*.45,cy-height*.12);
                body.curveTo(cx-width*.29,cy-height*.10,cx-width*.26,cy+height*.19,cx-width*.24,cy+height*.28);
                body.lineTo(cx+width*.24,cy+height*.28);
                body.curveTo(cx+width*.26,cy+height*.19,cx+width*.29,cy-height*.10,cx+head*.45,cy-height*.12);
                body.closePath();g.fill(body);
                g.setComposite(AlphaComposite.DstIn);
                g.drawImage(dark,0,0,null);
            } finally {g.dispose();}
            return image;
        }
        /**
         * Draws the value or state handled by this method.
         *
         * @param target target (<code>Graphics2D</code>)
         * @param x x (<code>double</code>)
         * @param y y (<code>double</code>)
         * @param iw iw (<code>double</code>)
         * @param ih ih (<code>double</code>)
         * @param opacity opacity (<code>double</code>)
         * @param image image (<code>BufferedImage</code>)
         */
        void draw(Graphics2D target,double x,double y,double iw,double ih,double opacity,BufferedImage image) {
            if (opacity<=.001) return;
            Graphics2D g=(Graphics2D)target.create();
            try {
                g.setComposite(AlphaComposite.SrcOver.derive((float)Math.min(1,opacity)));
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                AffineTransform transform=AffineTransform.getTranslateInstance(x+nx*iw,y+ny*ih);
                transform.scale(nw*iw/width,nh*ih/height);
                g.drawImage(image,transform,null);
            } finally {g.dispose();}
        }
    }
    /**
     * Updates the storm.
     */
    private void updateStorm() {
        if (!isShowing() || disposed || !motionEnabled || loading) return;
        long now = System.nanoTime();
        if (nextStrike != 0 && now >= nextStrike && (!cinematic || cinematicProgress < .50)) {
            strikeAt = now;
            strikeCount++;
            presence = STORM_PRESENCE && strikeCount % 3 == 2;
            thunderVariant = thresholdActive ? 0 : stormRandom.nextInt(THUNDER_AUDIO.length);
            thunderAt = now + (thunderVariant == 0 ? 250 + stormRandom.nextInt(350) : 1000 + stormRandom.nextInt(800)) * 1_000_000L;
            nextStrike = cinematic ? 0 : now + (11_000 + stormRandom.nextInt(8_000)) * 1_000_000L;
            lightningBolt = new Path2D.Double();
            double bx = (continuousMode ? .88 : .80) + stormRandom.nextDouble() * .075, by = -.025;
            lightningBolt.moveTo(bx, by);
            for (int i=0;i<8;i++) {
                by += .024 + stormRandom.nextDouble()*.016;
                bx += (i%2==0?1:-1)*(.005+stormRandom.nextDouble()*.023);
                lightningBolt.lineTo(bx, by);
            }
            lightningBolt.moveTo(bx, by);
            lightningBolt.lineTo(bx-.035, by+.040);
        }
        if (thunderAt != 0 && now >= thunderAt) {
            thunderAt = 0;
            if (!muted && rainVolume > 0 && thunderClips != null) {
                Clip clip = thunderClips[thunderVariant];
                if (clip != null) {
                    clip.stop(); clip.setFramePosition(0);
                    if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                        FloatControl gain = (FloatControl)clip.getControl(FloatControl.Type.MASTER_GAIN);
                        float db = (float)(20*Math.log10(Math.max(.001, .55*rainVolume/100.0)));
                        setGainIfChanged(gain, db);
                    }
                    clip.start();
                }
            }
        }
    }
    /**
     * Returns the result of the fog texture operation.
     *
     * @return the resulting <code>BufferedImage</code> value
     */
    private BufferedImage fogTexture() {
        if (fogSprite != null) return fogSprite;
        int w=384,h=96;
        fogSprite = new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=fogSprite.createGraphics();
        Random random=new Random(129);
        try {
            for(int i=0;i<22;i++) {
                float cx=38+random.nextFloat()*308, cy=25+random.nextFloat()*45;
                float rx=28+random.nextFloat()*55, ry=10+random.nextFloat()*18;
                Graphics2D q=(Graphics2D)g.create();
                q.translate(cx,cy); q.scale(rx,ry);
                q.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Float(0,0),1,
                        new float[]{0f,.45f,1f},new Color[]{new Color(158,174,184,30),new Color(143,159,171,13),new Color(143,159,171,0)}));
                q.fill(new java.awt.geom.Ellipse2D.Float(-1,-1,2,2)); q.dispose();
            }
        } finally { g.dispose(); }
        return fogSprite;
    }
    /**
     * Paints the storm.
     *
     * @param g graphics context used for rendering
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param time time (<code>double</code>)
     * @param outside outside (<code>double</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param iw iw (<code>double</code>)
     * @param ih ih (<code>double</code>)
     */
    private void paintStorm(Graphics2D g,int w,int h,double time,double outside,double x,double y,double iw,double ih) {
        if(outside<=.001) return;
        Graphics2D fx=(Graphics2D)g.create();
        try {
            // Low, drifting mist: a small cached texture, no full-screen procedural blur.
            BufferedImage fog=fogTexture();
            fx.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            if(fogW!=w||fogH!=h||scaledFog[0]==null) {
                fogW=w;fogH=h;
                for(int i=0;i<3;i++) {
                    int fw=Math.max(1,(int)(w*.72)),fh=Math.max(1,(int)(h*(.15+i*.035)));
                    scaledFog[i]=new BufferedImage(fw,fh,BufferedImage.TYPE_INT_ARGB_PRE);
                    Graphics2D cache=scaledFog[i].createGraphics();
                    cache.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    cache.drawImage(fog,0,0,fw,fh,null);cache.dispose();
                }
            }
            for(int i=0;i<3;i++) {
                double f=(i*.397+time*(.016+i*.004))%1;
                int fw=(int)(w*.72),fh=(int)(h*(.15+i*.035));
                int px=(int)(f*(w+fw)-fw),py=(int)(h*(.72+i*.065));
                fx.setComposite(AlphaComposite.SrcOver.derive((float)(outside*(.28+i*.07))));
                fx.drawImage(scaledFog[i],px,py,null);
            }
            fx.setComposite(AlphaComposite.SrcOver);
            if(!STORM_FLASHES||strikeAt==0) return;
            double age=elapsed(strikeAt);
            if(age<0||age>1100) return;
            // One softened pulse, no rapid strobe. Text and controls are painted later.
            double flash=smooth(age/120.0)*(1-smooth((age-170)/850.0))*outside*(thunderVariant==0?1:.62);
            if(flash<=.001) return;
            fx.setPaint(new GradientPaint(w*.72f,0,alpha(new Color(174,199,236),.27*flash),w*.42f,h,alpha(new Color(109,139,173),.065*flash)));
            fx.fillRect(0,0,w,h);
            if(lightningBolt!=null && age<320) {
                Shape bolt = AffineTransform.getScaleInstance(w,h).createTransformedShape(lightningBolt);
                double strength=flash*(1-smooth((age-130)/190.0));
                fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                fx.setStroke(new BasicStroke(Math.max(2f,w/340f),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                fx.setColor(alpha(new Color(142,178,235),.16*strength)); fx.draw(bolt);
                fx.setStroke(new BasicStroke(Math.max(1f,w/1300f),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                fx.setColor(alpha(new Color(228,237,255),.86*strength));fx.draw(bolt);
            }
            if(presence && !cinematic && continuousMode && !LIVING_MANSION) {
                // A tiny shadow inside the warm upper window, not a foreground cartoon silhouette.
                double px=x+iw*.657, py=y+ih*.251, size=ih*.032;
                fx.setColor(alpha(new Color(11,10,12),.65*flash));
                fx.fill(new java.awt.geom.Ellipse2D.Double(px-size*.12,py-size*.62,size*.24,size*.24));
                fx.fill(new java.awt.geom.RoundRectangle2D.Double(px-size*.20,py-size*.38,size*.40,size*.68,size*.16,size*.16));
            } else if(presence && !cinematic && !continuousMode) {
                // A distant shadow, revealed only during an occasional strike. Coordinates relative to the source frame.
                double px=x+iw*.745,py=y+ih*.678, size=Math.max(12,ih*.072);
                fx.setColor(alpha(new Color(8,10,14),.84*flash));
                fx.fill(new java.awt.geom.Ellipse2D.Double(px-size*.12,py-size*.92,size*.24,size*.24));
                Path2D.Double coat=new Path2D.Double();
                coat.moveTo(px-size*.12,py-size*.68);coat.quadTo(px-size*.31,py-size*.57,px-size*.24,py-size*.04);
                coat.lineTo(px+size*.23,py-size*.04);coat.quadTo(px+size*.31,py-size*.55,px+size*.12,py-size*.68);coat.closePath();
                fx.fill(coat);
            }
        } finally { fx.dispose(); }
    }

    /**
     * Returns the result of the prepare scene texture operation.
     *
     * @param source source (<code>BufferedImage</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage prepareSceneTexture(BufferedImage source) {
        // Preserve the actual texture resolution. No invented pixels or enlargement
        // of a previously rendered screen.
        int w = source.getWidth(), h = source.getHeight();
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(source, 0, 0, w, h, null);
        } finally { g.dispose(); }
        result.setAccelerationPriority(1f);
        return result;
    }

    /**
     * Performs the play cinematic transition operation.
     * Delegates to <code>playCinematicTransition</code>.
     *
     * @param onFinished on finished (<code>Runnable</code>)
     */
    public void playCinematicTransition(Runnable onFinished) {
        playCinematicTransition(() -> true, onFinished);
    }

    /**
     * Performs the play cinematic transition operation.
     *
     * @param ready ready (<code>BooleanSupplier</code>)
     * @param onFinished on finished (<code>Runnable</code>)
     */
    public void playCinematicTransition(BooleanSupplier ready, Runnable onFinished) {
        requireEdt();
        entryTime = atmosphereTime();
        CompletableFuture<List<BufferedImage>> keepStory = storyFuture;
        List<BufferedImage> keepShots = storyShots;
        boolean wasStory = storyMode;
        boolean wasContinuous = continuousMode;
        storyFuture = null; // Transfer ownership across stopPlayback.
        FrameSequence keep = sequenceMode && displayedFrame >= 0 ? sequence : null;
        int lastFrame = displayedFrame;
        long savedStrike = strikeAt, savedNextStrike = nextStrike, savedThunder = thunderAt;
        boolean useThreshold = wasContinuous && stillMode;
        long previousFade = loopFadeStarted;
        float previousBlend = loopBlend;
        BufferedImage previousStart = loopStartImage;
        boolean wasStill = stillMode;
        if (keep != null) sequence = null;
        stopPlayback(useThreshold);
        thresholdActive = useThreshold;
        stillMode = wasStill;
        storyMode = wasStory;
        continuousMode = wasContinuous;
        storyFuture = keepStory;
        storyShots = keepShots;
        storyWaiting = System.nanoTime();
        strikeAt = savedStrike; nextStrike = savedNextStrike;
        if (useThreshold) thunderAt = savedThunder;
        if (keep != null) {
            sequence = keep;
            sequenceMode = sequenceEntry = true;
            displayedFrame = entryStartFrame = lastFrame;
            frameCursor = lastFrame;
            loopFadeStarted = previousFade;
            loopBlend = previousBlend;
            loopStartImage = previousStart;
            enteringAfterBlend = previousFade != 0;
            entryWaitStarted = 0;
            lastFrameAdvance = 0;
            frameTick = System.nanoTime();
            archStarted = 0;
            sequence.request(enteringAfterBlend ? firstFrame : lastFrame, 1);
        }
        if (currentFrame == null && stillPath != null) {
            try {
                stillFrame = ImageIO.read(stillPath.toFile());
                currentFrame = stillFrame;
                sceneTexture = stillFrame;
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
        nextStrike = strikeAt == 0 || elapsed(strikeAt) > 4000
                ? cinematicStarted + (thresholdActive ? 380_000_000L : 600_000_000L) : 0;
        if (thresholdActive && !muted && rainVolume > 0) loadThresholdAudio();
        cinematicProgress = 0;
        connectionReady = java.util.Objects.requireNonNull(ready);
        cinematicFinished = onFinished;
        cinematicTimer.start();
        syncAtmosphere();
        repaint();
    }

    /**
     * Updates the cinematic.
     */
    private void updateCinematic() {
        if (!cinematic) { cinematicTimer.stop(); return; }
        long now = System.nanoTime();
        if (!loading) {
            updateStorm();
            cinematicProgress = thresholdActive ? updateThreshold(now) : continuousMode ? updateContinuous(now) : storyMode ? updateStory(now) : sequenceEntry ? updateEntryFrames(now)
                    : Math.min(1, elapsed(cinematicStarted) / TRANSITION_MS);
            if (cinematicProgress >= .20) menuSnapshot = null;
            syncSteps();
            if (cinematicProgress > (thresholdActive ? .34 : .62) && rainClip != null) syncAtmosphere();
            if (cinematicProgress >= 1) {
                loading = true;
                resetMansion(false);
                storyRasters = null;
                stopThunder();
                stopThresholdAudio();
                if (stepsClip != null) { stepsClip.stop(); stepsClip.setFramePosition(0); }
                if (sequence != null) { sequence.close(); sequence = null; }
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

    /**
     * Returns the result of the elapsed operation.
     *
     * @param start start (<code>long</code>)
     * @return the resulting <code>double</code> value
     */
    private static double elapsed(long start) {
        return (System.nanoTime() - start) / 1_000_000.0;
    }

    /**
     * Returns the result of the smooth operation.
     *
     * @param value value (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double smooth(double value) {
        double t = Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }

    /**
     * Returns the result of the alpha operation.
     *
     * @param color color (<code>Color</code>)
     * @param opacity opacity (<code>double</code>)
     * @return the resulting <code>Color</code> value
     */
    private static Color alpha(Color color, double opacity) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(),
                (int) Math.round(255 * Math.max(0, Math.min(1, opacity))));
    }

    /**
     * Returns the result of the capture window operation.
     * Delegates to <code>captureRoot</code>.
     *
     * @param window window (<code>JFrame</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    public static BufferedImage captureWindow(JFrame window) {
        return captureRoot(window.getRootPane());
    }

    /**
     * Returns the result of the capture root operation.
     *
     * @param root root (<code>JRootPane</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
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
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            root.paint(g);
        } finally {
            g.dispose();
            manager.setDoubleBufferingEnabled(buffered);
        }
        return image;
    }

    /**
     * Returns the result of the compatible image operation.
     *
     * @param gc gc (<code>GraphicsConfiguration</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage compatibleImage(GraphicsConfiguration gc, int w, int h) {
        return gc == null ? new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
                : gc.createCompatibleImage(w, h, Transparency.OPAQUE);
    }

    /**
     * Returns the result of the fit raster operation.
     *
     * @param source source (<code>BufferedImage</code>)
     * @param gc gc (<code>GraphicsConfiguration</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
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

    /**
     * Performs the reveal window operation.
     * Delegates to <code>revealWindow</code>.
     *
     * @param window window (<code>JFrame</code>)
     */
    public static void revealWindow(JFrame window) {
        revealWindow(window, null, () -> true, null);
    }

    /**
     * Performs the reveal window operation.
     *
     * @param window window (<code>JFrame</code>)
     * @param previousFrame previous frame (<code>BufferedImage</code>)
     * @param assetsReady assets ready (<code>BooleanSupplier</code>)
     * @param onRevealed on revealed (<code>Runnable</code>)
     */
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

    /**
     * Creates a new <code>AnimatedBackGround</code>.
     */
    public AnimatedBackGround() {
        setLayout(new BorderLayout());
        setBackground(INK);
        setDoubleBuffered(true);
        Random random = new Random(2026);
        for (double[] drop : rain) {
            drop[0] = random.nextDouble(); drop[1] = random.nextDouble();
            drop[2] = .45 + random.nextDouble() * .95;
            drop[3] = .5 + random.nextDouble() * .8;
            drop[4] = random.nextDouble();
        }
        for(double[] d:splashSeeds) {
            d[0]=random.nextDouble(); d[1]=random.nextDouble();
            d[2]=.46+random.nextDouble()*.62;d[3]=random.nextDouble();
        }
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) syncAtmosphere();
        });
    }

    /**
     * Shows the still.
     *
     * @param requestedImage requested image (<code>Path</code>)
     */
    public void showStill(Path requestedImage) {
        requireEdt();
        stopPlayback();
        stillMode = true;
        startMenuFrames(requestedImage);
        Path parent = requestedImage.getParent();
        Path nested = parent == null ? requestedImage : parent.resolve("CinematicMenu").resolve("MainMenuBackground.png");
        final Path image = !Boolean.getBoolean("deusto.menu.legacyFrames")
                && "MainMenuBackground.png".equalsIgnoreCase(requestedImage.getFileName().toString())
                && Files.isRegularFile(nested) ? nested : requestedImage;
        if (image.equals(stillPath) && stillFrame != null) {
            currentFrame = stillFrame;
            syncAtmosphere();
            repaint();
            return;
        }
        stillPath = image;
        stillFrame = null;
        sceneTexture = null;
        currentFrame = null;
        int id = generation.get();
        boolean prepareMansion = continuousMode && LIVING_MANSION;
        task = decoder.schedule(() -> {
            try {
                BufferedImage frame = ImageIO.read(image.toFile());
                if (frame == null) throw new IOException("Invalid image: " + image);
                BufferedImage texture = prepareMansion || frame.getType() == BufferedImage.TYPE_INT_RGB ? frame : prepareSceneTexture(frame);
                MansionEffects prepared = new MansionEffects();
                if (prepareMansion) prepared.prepare(frame);
                SwingUtilities.invokeLater(() -> {
                    if (id != generation.get()) return;
                    mansion = prepared;
                    stillPath = image;
                    stillFrame = frame;
                    if (!sequenceMode && (!storyMode || storyShots == null)) currentFrame = frame;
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

    /**
     * Performs the play loop operation.
     * Delegates to <code>play</code>.
     *
     * @param folder folder (<code>Path</code>)
     * @param fps fps (<code>int</code>)
     */
    public void playLoop(Path folder, int fps) { play(folder, fps, true, null); }
    /**
     * Performs the play once operation.
     * Delegates to <code>play</code>.
     *
     * @param folder folder (<code>Path</code>)
     * @param fps fps (<code>int</code>)
     * @param onFinished on finished (<code>Runnable</code>)
     */
    public void playOnce(Path folder, int fps, Runnable onFinished) { play(folder, fps, false, onFinished); }

    /**
     * Performs the play operation.
     *
     * @param folder folder (<code>Path</code>)
     * @param fps fps (<code>int</code>)
     * @param loop loop (<code>boolean</code>)
     * @param onFinished on finished (<code>Runnable</code>)
     */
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

    /**
     * Performs the require edt operation.
     */
    private void requireEdt() {
        if (!SwingUtilities.isEventDispatchThread())
            throw new IllegalStateException("Animation changes must run on the Swing EDT");
    }
    /**
     * Stops the playback.
     * Delegates to <code>stopPlayback</code>.
     */
    public void stopPlayback() { stopPlayback(false); }
    /**
     * Stops the playback.
     *
     * @param preserveExterior preserve exterior (<code>boolean</code>)
     */
    private void stopPlayback(boolean preserveExterior) {
        generation.incrementAndGet();
        resetMansion(preserveExterior);
        thresholdActive = unlockPlayed = doorPlayed = false;
        if (storyFuture != null) storyFuture.cancel(false);
        storyFuture = null;
        storyShots = null;
        storyMode = false;
        continuousMode = false;
        continuousStarted = 0;
        if (acceleratedScene != null) {acceleratedScene.flush(); acceleratedScene=null;}
        acceleratedSource=null; acceleratedConfig=null;
        storyStarted = storyWaiting = 0;
        storyIndex = 0; storyMix = 0;
        storyRasters = null;
        if (sequence != null) { sequence.close(); sequence = null; }
        sequenceMode = sequenceEntry = false;
        displayedFrame = -1;
        frameTick = archStarted = loopFadeStarted = lastFrameAdvance = entryWaitStarted = 0;
        strikeAt = nextStrike = thunderAt = 0;
        strikeCount = 0; presence = false;
        loopBlend = 0;
        loopStartImage = null;
        enteringAfterBlend = false;
        stillMode = false;
        if (preserveExterior) {
            atmosphereTimer.stop();
            stopThresholdAudio();
            if (stepsClip != null && stepsClip.isRunning()) stepsClip.stop();
        } else stopAtmosphere();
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
        if (!preserveExterior) {
            if (menuRender != null) menuRender.flush();
            if (frameShade != null) frameShade.flush();
            menuRender = menuRenderSource = frameShade = null;
            menuRenderConfig = null;
        }
        fpsLastFrame = null;
        fpsStarted = 0; fpsPaints = fpsChanges = 0;
        paintStatsStart = paintCost = maxPaintCost = 0; paintCount = 0;
        if (task != null) { task.cancel(false); task = null; }
    }
    /**
     * Performs the dispose playback operation.
     */
    public void disposePlayback() {
        disposed = true;
        stopPlayback();
        loadingBackdrop = sceneTexture = cameraRaster = sampledTexture = frameShade = null;
        menuRender = menuRenderSource = fpsLastFrame = null;
        currentFrame = stillFrame = null;
        outputPixels = texturePixels = xIndex = xNext = xWeight = null;
        rowScratchA = rowScratchB = null;
        renderPool.shutdownNow();
        shadeMask = null;
        if (rainClip != null) { rainClip.close(); rainClip = null; }
        if (stepsClip != null) { stepsClip.close(); stepsClip = null; }
        if (thunderClips != null) { for (Clip c : thunderClips) if (c != null) c.close(); thunderClips = null; }
        fogSprite = null;
        java.util.Arrays.fill(scaledFog,null);
        for (int i = 0; i < thresholdClips.length; i++) {
            if (thresholdClips[i] != null) thresholdClips[i].close();
            thresholdClips[i] = null;
        }
        if (mansionClip != null) { mansionClip.close(); mansionClip = null; }
        mansion.clear();
        audioLoader.shutdownNow();
        decoder.shutdownNow();
    }
    /**
     * Starts the menu frames.
     *
     * @param fallback fallback (<code>Path</code>)
     */
    private void startMenuFrames(Path fallback) {
        if (!"MainMenuBackground.png".equalsIgnoreCase(fallback.getFileName().toString())) return;
        Path parent = fallback.getParent();
        if (parent == null) return;
        Path cinematicRoot = parent.resolve("CinematicMenu");
        Path sceneConfig = cinematicRoot.resolve("scene.properties");
        if (!Boolean.getBoolean("deusto.menu.legacyFrames") && Files.isRegularFile(sceneConfig)
                && Files.isRegularFile(cinematicRoot.resolve("MainMenuBackground.png"))) {
            java.util.Properties config = new java.util.Properties();
            try (var input = Files.newInputStream(sceneConfig)) {
                config.load(input);
                if ("continuous".equalsIgnoreCase(config.getProperty("mode"))) {
                    approachMillis = (int) number(config, "approachMillis", 4200, 1000, 10000);
                    sceneDoorX = number(config, "doorX", .662, .05, .95);
                    sceneDoorY = number(config, "doorY", .586, .05, .95);
                    sceneMaxZoom = number(config, "maxZoom", 1.38, 1, 1.5);
                    continuousMode = true;
                    return;
                }
            } catch (IOException ex) {
                System.err.println("Cannot read cinematic scene: " + ex.getMessage());
            }
        }
        Path cinematicFolder = cinematicRoot.resolve("entry");
        if (!Boolean.getBoolean("deusto.menu.legacyFrames") && Files.isDirectory(cinematicFolder)) {
            startStory(cinematicFolder);
            return;
        }
        String configured = System.getProperty("deusto.menu.frames", "NewMenuFrames");
        Path folder = parent.resolve(configured);
        if (!Files.isDirectory(folder)) {
            Path alternative = parent.resolve("menuFrames2");
            if (!Files.isDirectory(alternative)) return;
            folder = alternative;
        }
        FrameSequence candidate = new FrameSequence(folder, Math.max(0, FIRST_FRAME), loaded -> {
            if (disposed || cinematic || sequence != loaded) return;
            int last = loaded.size() - 1;
            if (last < 2) { loaded.close(); sequence = null; return; }
            firstFrame = Math.max(0, Math.min(FIRST_FRAME, last - 2));
            entryFrame = Math.max(firstFrame + 2, Math.min(ENTRY_FRAME, last));
            idleEndFrame = Math.max(firstFrame + 1, Math.min(IDLE_END_FRAME, entryFrame - 1));
            BufferedImage first = loaded.frame(firstFrame);
            if (first == null) { loaded.close(); sequence = null; return; }
            currentFrame = first;
            sequenceMode = true;
            displayedFrame = firstFrame;
            frameCursor = firstFrame;
            lastFrameAdvance = 0;
            frameTick = System.nanoTime();
            loaded.request(firstFrame, 1);
            syncAtmosphere();
            repaint();
        });
        sequence = candidate;
        candidate.start();
    }
    /**
     * Returns the result of the number operation.
     *
     * @param props props (<code>java.util.Properties</code>)
     * @param key key (<code>String</code>)
     * @param fallback fallback (<code>double</code>)
     * @param min min (<code>double</code>)
     * @param max max (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double number(java.util.Properties props, String key, double fallback, double min, double max) {
        try {
            double value = Double.parseDouble(props.getProperty(key, Double.toString(fallback)));
            return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
        } catch (NumberFormatException ex) { return fallback; }
    }
    /**
     * Updates the threshold.
     *
     * @param now now (<code>long</code>)
     * @return the resulting <code>double</code> value
     */
    private double updateThreshold(long now) {
        double ms = Math.max(0, (now - cinematicStarted) / 1_000_000.0);
        if (!motionEnabled) return Math.min(1, ms / 220.0);
        if (!unlockPlayed && ms >= UNLOCK_MS) {
            unlockPlayed = true;
            if (ms < UNLOCK_MS + 200) playThresholdCue(0, .88);
        }
        if (!doorPlayed && ms >= DOOR_OPEN_MS) {
            doorPlayed = true;
            if (ms < DOOR_OPEN_MS + 200) playThresholdCue(1, .77);
        }
        return Math.min(1, ms / THRESHOLD_MS);
    }
    /**
     * Updates the continuous.
     *
     * @param now now (<code>long</code>)
     * @return the resulting <code>double</code> value
     */
    private double updateContinuous(long now) {
        if (archStarted != 0) return .76 + .24 * Math.min(1, elapsed(archStarted) / ARCH_MS);
        if (!motionEnabled) { archStarted = now; return .76; }
        if (continuousStarted == 0) continuousStarted = now;
        double t = (now - continuousStarted) / 1_000_000.0 / approachMillis;
        if (t >= 1) { archStarted = now; return .76; }
        lastFrameAdvance = now;
        return .76 * Math.max(0, t);
    }
    /**
     * Starts the story.
     *
     * @param folder folder (<code>Path</code>)
     */
    private void startStory(Path folder) {
        storyMode = true;
        CompletableFuture<List<BufferedImage>> future = CompletableFuture.supplyAsync(() -> {
            try (Stream<Path> files = Files.list(folder)) {
                List<Path> paths = files.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().matches("(?i)frame_\\d+\\.(png|jpg|jpeg)"))
                        .sorted().toList();
                if (paths.size() < 2 || paths.size() > 32) throw new IOException("Expected 2-32 cinematic keyframes");
                List<BufferedImage> images = new ArrayList<>();
                for (Path path : paths) {
                    BufferedImage image = ImageIO.read(path.toFile());
                    if (image == null) throw new IOException("Unreadable keyframe: " + path);
                    images.add(prepareSceneTexture(image));
                }
                return List.copyOf(images);
            } catch (IOException ex) {
                throw new CompletionException(ex);
            }
        }, decoder);
        storyFuture = future;
        future.whenComplete((images, error) -> SwingUtilities.invokeLater(() -> {
            if (disposed || storyFuture != future) return;
            if (error != null) {
                System.err.println("Cinematic keyframes unavailable: " + error.getMessage());
                return;
            }
            storyShots = images;
            if (!cinematic) {
                currentFrame = images.get(0);
                syncAtmosphere();
            }
            repaint();
        }));
    }
    /**
     * Updates the story.
     *
     * @param now now (<code>long</code>)
     * @return the resulting <code>double</code> value
     */
    private double updateStory(long now) {
        if (archStarted != 0) return .76 + .24 * Math.min(1, elapsed(archStarted) / ARCH_MS);
        if (storyShots == null) {
            if (storyFuture == null || storyFuture.isCompletedExceptionally() || storyFuture.isCancelled()
                    || elapsed(storyWaiting) > 5000) {
                archStarted = now;
                return .76;
            }
            return 0;
        }
        if (!motionEnabled) {
            archStarted = now;
            return .76;
        }
        if (storyStarted == 0) storyStarted = now;
        int last = storyShots.size() - 1;
        double time = (now - storyStarted) / 1_000_000.0;
        double length = last * SHOT_MS + 450.0;
        storyIndex = Math.min(last, (int) (time / SHOT_MS));
        double local = time - storyIndex * SHOT_MS;
        storyMix = storyIndex < last ? (float) smooth((local - (SHOT_MS - DISSOLVE_MS)) / DISSOLVE_MS) : 0;
        currentFrame = storyShots.get(storyIndex);
        if (time >= length) {
            archStarted = now;
            storyMix = 0;
            return .76;
        }
        // Cadence is approximate; this is a cinematic montage, not motion capture.
        lastFrameAdvance = now;
        return .76 * Math.min(1, time / length);
    }
    /**
     * Returns the result of the story raster operation.
     *
     * @param index index (<code>int</code>)
     * @param dw dw (<code>int</code>)
     * @param dh dh (<code>int</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    private BufferedImage storyRaster(int index, int dw, int dh) {
        if (storyRasters == null || storyRasterW != dw || storyRasterH != dh) {
            storyRasters = new BufferedImage[storyShots.size()];
            storyRasterW = dw; storyRasterH = dh;
        }
        if (storyRasters[index] == null) {
            // Only current and next shot stay expanded at monitor resolution.
            for (int i = 0; i < storyRasters.length; i++) {
                if (Math.abs(i - index) > 1) storyRasters[i] = null;
            }
            BufferedImage source = storyShots.get(index);
            BufferedImage image = compatibleImage(getGraphicsConfiguration(), dw, dh);
            Graphics2D buffer = image.createGraphics();
            try {
                buffer.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                double scale = Math.max(dw / (double) source.getWidth(), dh / (double) source.getHeight());
                int iw = (int)Math.ceil(source.getWidth() * scale), ih = (int)Math.ceil(source.getHeight() * scale);
                buffer.drawImage(source, (dw-iw)/2, (dh-ih)/2, iw, ih, null);
            } finally { buffer.dispose(); }
            image.setAccelerationPriority(1f);
            storyRasters[index] = image;
        }
        return storyRasters[index];
    }
    /**
     * Paints the story.
     *
     * @param g graphics context used for rendering
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param progress progress (<code>double</code>)
     * @param time time (<code>double</code>)
     */
    private void paintStory(Graphics2D g, int w, int h, double progress, double time) {
        AffineTransform tx = g.getTransform();
        int dw = Math.max(1, (int)Math.ceil(w * Math.abs(tx.getScaleX())));
        int dh = Math.max(1, (int)Math.ceil(h * Math.abs(tx.getScaleY())));
        int index = Math.min(storyIndex, storyShots.size()-1);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(storyRaster(index,dw,dh),0,0,w,h,null);
        if (storyMix > 0 && index < storyShots.size()-1) {
            g.setComposite(AlphaComposite.SrcOver.derive(storyMix));
            g.drawImage(storyRaster(index+1,dw,dh),0,0,w,h,null);
            g.setComposite(AlphaComposite.SrcOver);
        }
        paintFrameShade(g,w,h,1-smooth(progress/.26));
        double outside = 1-smooth((progress-.47)/.40);
        if (motionEnabled) {
            // The artwork already contains rain; the live overlay is deliberately restrained.
            paintStorm(g,w,h,time,outside*.75,0,0,w,h);
            paintRain(g,w,h,time,outside*.55);
        }
        paintEntrance(g,w,h,progress,w*.50,h*.58);
    }
    /**
     * Updates the menu frames.
     */
    private void updateMenuFrames() {
        if (!sequenceMode || sequence == null || cinematic || !motionEnabled) return;
        long now = System.nanoTime();
        double dt = Math.min(.25, Math.max(0, (now - frameTick) / 1e9));
        frameTick = now;
        if (loopFadeStarted != 0) {
            updateLoopBlend(now);
            return;
        }
        frameCursor = Math.min(idleEndFrame, frameCursor + MENU_FPS * dt);
        int desired = Math.min(idleEndFrame, (int) frameCursor);
        sequence.request(desired, 1);
        presentFrame(desired);
        if (frameCursor >= idleEndFrame) {
            BufferedImage first = sequence.frame(firstFrame);
            if (first != null) {
                loopStartImage = first;
                loopFadeStarted = now;
                loopBlend = 0;
                sequence.request(firstFrame, 1);
            }
        }
    }
    /**
     * Performs the present frame operation.
     *
     * @param desired desired (<code>int</code>)
     */
    private void presentFrame(int desired) {
        int index = sequence.latestReady(displayedFrame, desired);
        if (index > displayedFrame) {
            BufferedImage next = sequence.frame(index);
            if (next != null) {
                currentFrame = next;
                displayedFrame = index;
                lastFrameAdvance = System.nanoTime();
            }
        }
    }
    /**
     * Updates the loop blend.
     *
     * @param now now (<code>long</code>)
     * @return the result of the check
     */
    private boolean updateLoopBlend(long now) {
        loopBlend = (float) smooth(elapsed(loopFadeStarted) / LOOP_FADE_MS);
        if (loopBlend < 1) return false;
        currentFrame = loopStartImage;
        loopStartImage = null;
        loopBlend = 0;
        loopFadeStarted = 0;
        displayedFrame = firstFrame;
        frameCursor = firstFrame;
        frameTick = now;
        lastFrameAdvance = 0;
        sequence.request(firstFrame, 1);
        return true;
    }
    /**
     * Updates the entry frames.
     *
     * @param now now (<code>long</code>)
     * @return the resulting <code>double</code> value
     */
    private double updateEntryFrames(long now) {
        if (archStarted != 0) return .76 + .24 * Math.min(1, elapsed(archStarted) / ARCH_MS);
        if (sequence == null || sequence.isClosed()) {
            archStarted = now;
            return .76;
        }
        if (enteringAfterBlend) {
            if (updateLoopBlend(now)) {
                enteringAfterBlend = false;
                entryStartFrame = firstFrame;
                cinematicStarted = now;
            }
            return 0;
        }
        double dt = Math.min(.25, Math.max(0, (now - frameTick) / 1e9));
        frameTick = now;
        frameCursor = Math.min(entryFrame, frameCursor + MENU_FPS * dt);
        int desired = Math.min(entryFrame, (int) frameCursor);
        sequence.request(desired, 1);
        presentFrame(desired);
        if (desired >= entryFrame && entryWaitStarted == 0) entryWaitStarted = now;
        if (displayedFrame >= entryFrame || (entryWaitStarted != 0 && elapsed(entryWaitStarted) > 1800)) {
            archStarted = now;
            return .76;
        }
        return .76 * Math.max(0, (displayedFrame - entryStartFrame) / (double) Math.max(1, entryFrame - entryStartFrame));
    }

    /**
     * Paints the threshold.
     *
     * @param g graphics context used for rendering
     * @param frame frame (<code>BufferedImage</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param p p (<code>double</code>)
     * @param time time (<code>double</code>)
     */
    private void paintThreshold(Graphics2D g, BufferedImage frame, int w, int h, double p, double time) {
        double scale = Math.max(w / (double) frame.getWidth(), h / (double) frame.getHeight());
        double iw = frame.getWidth() * scale, ih = frame.getHeight() * scale;
        double x = (w-iw)/2, y = (h-ih)/2;
        drawCachedMenu(g, frame, w, h, x, y, iw, ih);
        if (!motionEnabled) {
            g.setColor(alpha(INK, smooth(p)));
            g.fillRect(0, 0, w, h);
            return;}
        double ms = p * THRESHOLD_MS;
        double outside = 1 - smooth((ms-880)/820);
        paintMansion(g, frame, x, y, iw, ih, 1-smooth(ms/700));
        paintStorm(g, w, h, time, outside, x, y, iw, ih);
        paintRain(g, w, h, time, outside);
        paintWetGround(g, w, h, time, outside);
        double dark = smooth((ms-700)/530);
        g.setColor(alpha(INK, .95 * dark));
        g.fillRect(0,0,w,h);
        // The real doorway anchors the frame; no photographic enlargement.
        double t = smooth((ms-910)/550);
        double opening = smooth((ms-DOOR_OPEN_MS)/630.0);
        if (t > .001) {
            Graphics2D door = (Graphics2D) g.create();
            try {
                door.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                door.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                double cx = x + iw*sceneDoorX, cy = y + ih*sceneDoorY;
                cx += (w*.5-cx)*t; cy += (h*.5-cy)*t;
                double fit = Math.min(w/900.0,h/600.0);
                double width = (42+108*t)*fit, height=(78+140*t)*fit;
                door.translate(cx,cy);
                door.scale(width/150.0,height/218.0);
                double visibility = smooth((ms-960)/390) * (1-smooth((ms-2110)/490));
                door.setComposite(AlphaComposite.SrcOver.derive((float)visibility));
                Path2D.Double outer = thresholdArch(150,218), inner = thresholdArch(133,201);
                door.setColor(new Color(20,15,16)); door.fill(outer);
                door.setStroke(new BasicStroke(1.7f)); door.setColor(new Color(158,123,81)); door.draw(outer);
                door.setColor(new Color(68,45,34)); door.setStroke(new BasicStroke(6)); door.draw(inner);
                door.setColor(new Color(230,193,137)); door.setStroke(new BasicStroke(1.1f)); door.draw(inner);
                Graphics2D inside = (Graphics2D)door.create();
                try {
                    inside.clip(inner);
                    // A symbolic aperture, not a second low-resolution photograph.
                    inside.setColor(new Color(8,7,9)); inside.fillRect(-134,-202,268,404);
                    double gap = 133*opening;
                    if (gap > .1) {
                        inside.setPaint(new GradientPaint(0,-201,new Color(72,49,32),0,100,new Color(9,8,10)));
                        inside.fill(new java.awt.geom.Rectangle2D.Double(-gap,-201,2*gap,402));
                    }
                    for (int side : new int[]{-1,1}) {
                        Graphics2D leaf=(Graphics2D)inside.create();
                        try {
                            leaf.scale(side,1); leaf.translate(gap,0); leaf.scale(Math.max(.001,1-opening),1);
                            leaf.setPaint(new GradientPaint(0,0,new Color(45,28,23),133,0,new Color(21,15,15)));
                            leaf.fillRect(0,-201,133,402);
                            leaf.setColor(new Color(98,69,44)); leaf.setStroke(new BasicStroke(1.3f));
                            for(int yy:new int[]{-100,47}) {
                                leaf.draw(new java.awt.geom.RoundRectangle2D.Double(19,yy,93,123,4,4));
                                leaf.setColor(new Color(63,40,30));
                                leaf.draw(new java.awt.geom.RoundRectangle2D.Double(25,yy+6,81,111,3,3));
                                leaf.setColor(new Color(98,69,44));
                            }
                            leaf.setColor(new Color(170,134,85)); leaf.drawLine(1,-201,1,201);
                            leaf.fill(new java.awt.geom.Ellipse2D.Double(9,1,7,7));
                        } finally {leaf.dispose();}
                    }
                } finally {inside.dispose();}
                door.setColor(new Color(220,177,110)); door.setStroke(new BasicStroke(1.2f));
                door.draw(inner);
                door.setColor(new Color(131,101,70)); door.drawLine(-150,218,150,218);
                // Keyhole glint at the unlock cue.
                double glint = Math.sin(Math.PI * Math.max(0, Math.min(1,(ms-UNLOCK_MS)/370.0)));
                if (glint>0) {
                    door.setColor(alpha(new Color(245,210,149),glint*.75));
                    door.setStroke(new BasicStroke(1)); door.drawLine(-8,4,8,4); door.drawLine(0,-4,0,12);
                }
            } finally {door.dispose();}
        }
        double fade = smooth((ms-2130)/470);
        g.setColor(alpha(INK,fade)); g.fillRect(0,0,w,h);
        if (DEBUG_FPS) reportContinuousFps();
    }

    /**
     * Returns the result of the threshold arch operation.
     *
     * @param halfWidth half width (<code>double</code>)
     * @param halfHeight half height (<code>double</code>)
     * @return the resulting <code>Path2D.Double</code> value
     */
    private static Path2D.Double thresholdArch(double halfWidth, double halfHeight) {
        double shoulder = -halfHeight + halfWidth;
        Path2D.Double arch = new Path2D.Double();
        arch.moveTo(-halfWidth, halfHeight);
        arch.lineTo(-halfWidth, shoulder);
        arch.curveTo(-halfWidth,-halfHeight,halfWidth,-halfHeight,halfWidth,shoulder);
        arch.lineTo(halfWidth,halfHeight); arch.closePath();
        return arch;
    }

    /**
     * Paints the continuous.
     *
     * @param g graphics context used for rendering
     * @param frame frame (<code>BufferedImage</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param p p (<code>double</code>)
     * @param time time (<code>double</code>)
     */
    private void paintContinuous(Graphics2D g, BufferedImage frame, int w, int h, double p, double time) {
        if (!cinematic) {
            paintSequenceFrame(g, frame, w, h, 0, time);
            if (motionEnabled) paintWetGround(g, w, h, time, 1);
            return;
        }
        double u = motionEnabled ? Math.max(0, Math.min(1, p / .76)) : 0;
        // Smooth start and stop; the camera translates and scales a single rigid image.
        double travel = u*u*u*(10 + u*(-15 + 6*u));
        double scale = Math.max(w / (double)frame.getWidth(), h / (double)frame.getHeight())
                * Math.exp(Math.log(sceneMaxZoom) * travel);
        double iw = frame.getWidth()*scale, ih = frame.getHeight()*scale;
        double x = (w-iw)/2, y = (h-ih)/2;
        double sway = Math.sin(Math.PI*u) * Math.sin(u*approachMillis/1000.0*Math.PI*3.6);
        double lateral = Math.sin(Math.PI*u) * Math.sin(u*approachMillis/1000.0*Math.PI*1.8);
        x += (w*.51-iw*sceneDoorX-x)*travel + lateral*w*.0014;
        y += (h*.54-ih*sceneDoorY-y)*travel + sway*h*.0020;
        x = Math.max(w-iw,Math.min(0,x));
        y = Math.max(h-ih,Math.min(0,y));
        // One draw from the source image, never from a previously scaled frame.
        drawContinuousTexture(g,frame,w,h,x,y,iw,ih,scale);
        paintFrameShade(g,w,h,1-smooth(p/.26));
        double outside=1-smooth((p-.52)/.38);
        if(motionEnabled) {
            paintStorm(g,w,h,time,outside,x,y,iw,ih);
            paintRain(g,w,h,time,outside);
            paintWetGround(g,w,h,time,outside);
        }
        paintEntrance(g,w,h,p,x+iw*sceneDoorX,y+ih*sceneDoorY);
        if (DEBUG_FPS) reportContinuousFps();
    }
    /**
     * Draws the continuous texture.
     *
     * @param g graphics context used for rendering
     * @param source source (<code>BufferedImage</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param iw iw (<code>double</code>)
     * @param ih ih (<code>double</code>)
     * @param scale scale (<code>double</code>)
     */
    private void drawContinuousTexture(Graphics2D g, BufferedImage source, int w, int h,
                                       double x, double y, double iw, double ih, double scale) {
        GraphicsConfiguration gc = g.getDeviceConfiguration();
        if (!Boolean.getBoolean("deusto.menu.forceSoftware") && gc != null
                && gc.getDevice().getType() == GraphicsDevice.TYPE_RASTER_SCREEN) {
            if (acceleratedScene == null || acceleratedSource != source || acceleratedConfig != gc) {
                if (acceleratedScene != null) acceleratedScene.flush();
                acceleratedScene = gc.createCompatibleVolatileImage(source.getWidth(),source.getHeight(),Transparency.OPAQUE);
                acceleratedSource = source; acceleratedConfig = gc;
                uploadScene(source);
            }
            int status = acceleratedScene.validate(gc);
            if (status == java.awt.image.VolatileImage.IMAGE_INCOMPATIBLE) {
                acceleratedScene.flush(); acceleratedScene = null;
            } else if (acceleratedScene.getCapabilities().isAccelerated()) {
                if (status == java.awt.image.VolatileImage.IMAGE_RESTORED) uploadScene(source);
                if (!acceleratedScene.contentsLost()) {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    AffineTransform placement = AffineTransform.getTranslateInstance(x,y);
                    placement.scale(scale,scale);
                    g.drawImage(acceleratedScene,placement,null);
                    if (!acceleratedScene.contentsLost()) return;
                }
            }
        }
        AffineTransform device = g.getTransform();
        double sx = Math.abs(device.getScaleX()), sy = Math.abs(device.getScaleY());
        if(sx<=0||sy<=0||device.getShearX()!=0||device.getShearY()!=0) {
            g.drawImage(source,(int)Math.floor(x),(int)Math.floor(y),(int)Math.ceil(iw),(int)Math.ceil(ih),null);
            return;
        }
        int dw=Math.max(1,(int)Math.ceil(w*sx)),dh=Math.max(1,(int)Math.ceil(h*sy));
        drawProjectedRaster(g,source,dw,dh,sx,sy,x*sx,y*sy,iw*sx,ih*sy,0);
    }

    /**
     * Performs the upload scene operation.
     *
     * @param source source (<code>BufferedImage</code>)
     */
    private void uploadScene(BufferedImage source) {
        Graphics2D g=acceleratedScene.createGraphics();
        try {g.setComposite(AlphaComposite.Src);g.drawImage(source,0,0,null);}
        finally {g.dispose();}
    }
    /**
     * Performs the report continuous fps operation.
     */
    private void reportContinuousFps() {
        long now=System.nanoTime();
        if(fpsStarted==0) fpsStarted=now;
        fpsPaints++;
        double seconds=(now-fpsStarted)/1e9;
        if(seconds>=2) {
            System.out.printf("[Cinematic] Paints/s: %.1f (continuous camera, no JPEG decoding)%n",fpsPaints/seconds);
            fpsStarted=now;fpsPaints=0;
        }
    }
    /**
     * Paints the wet ground.
     *
     * @param g graphics context used for rendering
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param time time (<code>double</code>)
     * @param opacity opacity (<code>double</code>)
     */
    private void paintWetGround(Graphics2D g,int w,int h,double time,double opacity) {
        if(opacity<=.001) return;
        Graphics2D fx=(Graphics2D)g.create();
        try {
            fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            fx.setStroke(SPLASH_STROKE);
            for(double[] d:splashSeeds) {
                double f=(time*d[2]+d[3])%1;
                if(f>.36) continue;
                double t=f/.36, z=d[1];
                double px=w*d[0],py=h*(.79+.19*z);
                double rx=(1.5+9*t)*(.45+z)*h/900.0,ry=rx*.24;
                fx.setColor(alpha(SPLASH_COLOR,opacity*.15*Math.sin(Math.PI*t)));
                splashShape.setFrame(px-rx,py-ry,rx*2,ry*2);
                fx.draw(splashShape);
            }
        } finally {fx.dispose();}
    }

    /**
     * Draws the cached menu.
     *
     * @param g graphics context used for rendering
     * @param frame frame (<code>BufferedImage</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param iw iw (<code>double</code>)
     * @param ih ih (<code>double</code>)
     */
    private void drawCachedMenu(Graphics2D g, BufferedImage frame, int w, int h,
                                double x, double y, double iw, double ih) {
        // Compose the opaque menu only when the source frame changes. Rain is still rendered each tick.
        AffineTransform transform = g.getTransform();
        int dw = Math.max(1, (int) Math.ceil(w * Math.abs(transform.getScaleX())));
        int dh = Math.max(1, (int) Math.ceil(h * Math.abs(transform.getScaleY())));
        GraphicsConfiguration gc = getGraphicsConfiguration();
        if (menuRender == null || menuRenderW != dw || menuRenderH != dh || menuLogicalW != w || menuLogicalH != h || menuRenderConfig != gc) {
            if (menuRender != null) menuRender.flush();
            menuRenderConfig = gc;
            menuRender = gc == null ? new BufferedImage(dw, dh, BufferedImage.TYPE_INT_RGB)
                    : gc.createCompatibleImage(dw, dh, Transparency.OPAQUE);
            menuRender.setAccelerationPriority(1f);
            menuRenderW = dw; menuRenderH = dh; menuLogicalW = w; menuLogicalH = h;
            menuRenderSource = null;
        }
        if (menuRenderSource != frame) {
            Graphics2D buffer = menuRender.createGraphics();
            try {
                buffer.scale(dw / (double) w, dh / (double) h);
                buffer.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                buffer.drawImage(frame, (int)Math.floor(x), (int)Math.floor(y), (int)Math.ceil(iw), (int)Math.ceil(ih), null);
                paintFrameShade(buffer, w, h, 1);
            } finally { buffer.dispose(); }
            menuRenderSource = frame;
        }
        g.drawImage(menuRender, 0, 0, w, h, null);
    }
    /**
     * Paints the sequence frame.
     *
     * @param g graphics context used for rendering
     * @param frame frame (<code>BufferedImage</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param p p (<code>double</code>)
     * @param time time (<code>double</code>)
     */
    private void paintSequenceFrame(Graphics2D g, BufferedImage frame, int w, int h, double p, double time) {
        double scale = Math.max(w / (double) frame.getWidth(), h / (double) frame.getHeight());
        double iw = frame.getWidth() * scale, ih = frame.getHeight() * scale;
        double x = (w - iw) / 2, y = (h - ih) / 2;
        if (!cinematic && loopStartImage == null) {
            drawCachedMenu(g, frame, w, h, x, y, iw, ih);
        } else {
            g.drawImage(frame, (int)Math.floor(x), (int)Math.floor(y), (int)Math.ceil(iw), (int)Math.ceil(ih), null);
            if (loopStartImage != null && loopBlend > 0) {
                double fit = Math.max(w / (double)loopStartImage.getWidth(), h / (double)loopStartImage.getHeight());
                int bw = (int)Math.ceil(loopStartImage.getWidth()*fit), bh = (int)Math.ceil(loopStartImage.getHeight()*fit);
                g.setComposite(AlphaComposite.SrcOver.derive(loopBlend));
                g.drawImage(loopStartImage, (w-bw)/2, (h-bh)/2, bw, bh, null);
                g.setComposite(AlphaComposite.SrcOver);
            }
            paintFrameShade(g, w, h, cinematic ? 1 - smooth(p / .26) : 1);
        }
        double outside = cinematic ? 1 - smooth((p - .47) / .40) : 1;
        if (motionEnabled) {
            if (!cinematic) paintMansion(g, frame, x, y, iw, ih, 1);
            paintStorm(g, w, h, time, outside, x, y, iw, ih);
            paintRain(g, w, h, time, storyMode ? outside*.55 : outside);
        }
        if (cinematic) paintEntrance(g, w, h, p, x + iw * ENTRY_DOOR_X, y + ih * ENTRY_DOOR_Y);
        if (DEBUG_FPS) {
            long now = System.nanoTime();
            if (fpsStarted == 0) fpsStarted = now;
            fpsPaints++;
            if (fpsLastFrame != frame) { fpsChanges++; fpsLastFrame = frame; }
            double seconds = (now - fpsStarted) / 1e9;
            if (seconds >= 2) {
                System.out.printf("[Menu] Paints/s: %.1f | New source frames/s: %.1f%n", fpsPaints/seconds, fpsChanges/seconds);
                fpsStarted = now; fpsPaints = fpsChanges = 0;
            }
        }
    }

    /**
     * Paints the frame shade.
     *
     * @param g graphics context used for rendering
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param shade shade (<code>double</code>)
     */
    private void paintFrameShade(Graphics2D g, int w, int h, double shade) {
        if (shade <= .001) return;
        if (frameShade == null || frameShade.getWidth() != w || frameShade.getHeight() != h) {
            frameShade = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D mask = frameShade.createGraphics();
            try {
                mask.setPaint(new LinearGradientPaint(0, 0, w, 0, new float[]{0f, .35f, .70f, 1f},
                        new Color[]{alpha(INK, continuousMode ? .70 : .96), alpha(INK, continuousMode ? .47 : .84),
                                alpha(INK, continuousMode ? .06 : .14), alpha(INK, 0)}));
                mask.fillRect(0, 0, w, h);
                mask.setPaint(new GradientPaint(0, h * .72f, alpha(INK, 0), 0, h, alpha(INK, continuousMode ? .45 : .74)));
                mask.fillRect(0, 0, w, h);
            } finally { mask.dispose(); }
        }
        g.setComposite(AlphaComposite.SrcOver.derive((float) shade));
        g.drawImage(frameShade, 0, 0, null);
        g.setComposite(AlphaComposite.SrcOver);
    }
    /**
     * Represents the frame sequence.
     * Implements <code>AutoCloseable</code>.
     */
    private static final class FrameSequence implements AutoCloseable {
        /** Folder stored as <code>Path</code>. */
        private final Path folder;
        /** Initial stored as <code>int</code>. */
        private final int initial;
        /** On ready stored as <code>java.util.function.Consumer&lt;FrameSequence&gt;</code>. */
        private final java.util.function.Consumer<FrameSequence> onReady;
        /** Thread count stored as <code>int</code>. */
        private final int threadCount = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2));
        /** Workers stored as <code>ExecutorService</code>. */
        private final ExecutorService workers = Executors.newFixedThreadPool(threadCount, r -> {
            Thread t = new Thread(r, "Menu frame decoder"); t.setDaemon(true); return t;
        });
        /** Cache stored as <code>Map&lt;Integer, BufferedImage&gt;</code>. */
        private final Map<Integer, BufferedImage> cache = new HashMap<>();
        /** In flight stored as <code>Set&lt;Integer&gt;</code>. */
        private final Set<Integer> inFlight = new HashSet<>();
        /** Failed stored as <code>Set&lt;Integer&gt;</code>. */
        private final Set<Integer> failed = new HashSet<>();
        /** Paths stored as <code>List&lt;Path&gt;</code>. */
        private List<Path> paths = List.of();
        /** Wanted stored as <code>int</code>. */
        private int wanted, start, capacity = 8, end;
        /** Closed stored as <code>boolean</code>. */
        private volatile boolean closed;
        /** Ready sent stored as <code>boolean</code>. */
        private boolean readySent;
        /** Prebuffer stored as <code>int</code>. */
        private int prebuffer;
        /** Budget bytes stored as <code>long</code>. */
        private long budgetBytes;

        /**
         * Creates a new <code>FrameSequence</code>.
         *
         * @param folder folder (<code>Path</code>)
         * @param initial initial (<code>int</code>)
         * @param onReady on ready (<code>java.util.function.Consumer&lt;FrameSequence&gt;</code>)
         */
        FrameSequence(Path folder, int initial, java.util.function.Consumer<FrameSequence> onReady) {
            this.folder = folder; this.initial = initial; this.onReady = onReady;
        }
        /**
         * Starts the value or state handled by this method.
         * Delegates to <code>workers.execute</code>.
         */
        void start() {
            workers.execute(() -> {
                try {
                    List<Path> found;
                    try (Stream<Path> files = Files.list(folder)) {
                        found = files.filter(Files::isRegularFile)
                                .filter(f -> f.getFileName().toString().matches("(?i)frame_\\d+\\.(jpg|jpeg|png)"))
                                .sorted().toList();
                    }
                    if (found.size() < 3) throw new IOException("Not enough frames in " + folder);
                    int begin = Math.max(0, Math.min(initial, found.size() - 3));
                    BufferedImage first = read(found.get(begin));
                    long bytes = Math.max(1L, 4L * first.getWidth() * first.getHeight());
                    long heap = Runtime.getRuntime().maxMemory();
                    long budget = Math.min(896L << 20, heap / 3);
                    synchronized (this) {
                        if (closed) return;
                        paths = found; start = wanted = begin;
                        budgetBytes = budget;
                        end = Math.max(start + 2, Math.min(ENTRY_FRAME, found.size() - 1));
                        int total = end - start + 1;
                        capacity = (int) Math.max(3, Math.min(total, budget / bytes));
                        prebuffer = Math.min(total, Math.max(2, Math.min(24, capacity)));
                        cache.put(start, first);
                    }
                    for (int i = 1; i < threadCount; i++) workers.execute(this::decodeLoop);
                    decodeLoop();
                } catch (Exception ex) {
                    if (!closed) System.err.println("Menu frame sequence unavailable: " + ex.getMessage());
                    close();
                }
            });
        }
        /**
         * Reads the value or state handled by this method.
         *
         * @param path path (<code>Path</code>)
         * @return the resulting <code>BufferedImage</code> value
         * @throws IOException if an input or output operation fails
         */
        private static BufferedImage read(Path path) throws IOException {
            // File is read once; MemoryCacheImageInputStream avoids ImageIO temporary disk caches.
            BufferedImage image;
            try (var stream = new javax.imageio.stream.MemoryCacheImageInputStream(Files.newInputStream(path))) {
                var readers = ImageIO.getImageReaders(stream);
                if (!readers.hasNext()) throw new IOException("Unsupported image: " + path);
                var reader = readers.next();
                try {
                    reader.setInput(stream, true, true);
                    image = reader.read(0);
                } finally { reader.dispose(); }
            }
            if (image == null) throw new IOException("Invalid frame: " + path);
            if (image.getType() != BufferedImage.TYPE_INT_RGB) {
                BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D g = rgb.createGraphics();
                try { g.drawImage(image, 0, 0, null); } finally { g.dispose(); }
                image = rgb;
            }
            image.setAccelerationPriority(1f);
            return image;
        }
        /**
         * Reports whether closed applies.
         * Reads <code>closed</code>.
         * Execution is synchronized on the method's monitor.
         *
         * @return whether closed applies
         */
        synchronized boolean isClosed() { return closed; }
        /**
         * Returns the result of <code>paths.size</code>.
         * Execution is synchronized on the method's monitor.
         *
         * @return the resulting <code>int</code> value
         */
        synchronized int size() { return paths.size(); }
        /**
         * Returns the result of the frame operation.
         * Delegates to <code>cache.get</code>.
         * Execution is synchronized on the method's monitor.
         *
         * @param index index (<code>int</code>)
         * @return the resulting <code>BufferedImage</code> value
         */
        synchronized BufferedImage frame(int index) { return cache.get(index); }
        /**
         * Returns the result of the latest ready operation.
         * Execution is synchronized on the method's monitor.
         *
         * @param current current (<code>int</code>)
         * @param desired desired (<code>int</code>)
         * @return the resulting <code>int</code> value
         */
        synchronized int latestReady(int current, int desired) {
            for (int i = desired; i > current; i--) if (cache.containsKey(i)) return i;
            return current;
        }
        /**
         * Performs the request operation.
         * Execution is synchronized on the method's monitor.
         *
         * @param index index (<code>int</code>)
         * @param dir dir (<code>int</code>)
         */
        synchronized void request(int index, int dir) {
            if (closed || paths.isEmpty()) return;
            int next = Math.max(start, Math.min(end, index));
            if (next == wanted) return;
            wanted = next;
            notifyAll();
        }
        /**
         * Returns the result of the pinned operation.
         *
         * @param i i (<code>int</code>)
         * @return the result of the check
         */
        private boolean pinned(int i) { return i == start; }
        /**
         * Returns the result of the available operation.
         *
         * @param i i (<code>int</code>)
         * @return the result of the check
         */
        private boolean available(int i) { return cache.containsKey(i) || inFlight.contains(i) || failed.contains(i); }
        /**
         * Returns the result of the next job operation.
         *
         * @return the resulting <code>int</code> value
         */
        private int nextJob() {
            int target = readySent ? wanted : start;
            int slots = capacity - (target > start ? 1 : 0);
            int limit = Math.min(end, target + slots - 1);
            for (int i = target; i <= limit; i++) if (!available(i)) return i;
            return -1;
        }
        /**
         * Performs the evict operation.
         *
         * @param incoming incoming (<code>int</code>)
         */
        private void evict(int incoming) {
            if (cache.containsKey(incoming)) return;
            while (cache.size() >= capacity) {
                int victim = -1;
                for (int k : cache.keySet()) {
                    if (pinned(k) || k == wanted) continue;
                    if (victim < 0 || (k < wanted && victim >= wanted)
                            || ((k < wanted) == (victim < wanted) && Math.abs(k-wanted)>Math.abs(victim-wanted))) victim=k;
                }
                if (victim < 0) return;
                cache.remove(victim);
            }
        }
        /**
         * Notifies the ready.
         */
        private void notifyReady() {
            if (readySent) return;
            for (int i = start; i < start + prebuffer; i++) if (!cache.containsKey(i) && !failed.contains(i)) return;
            readySent = true;
            SwingUtilities.invokeLater(() -> onReady.accept(this));
        }
        /**
         * Performs the decode loop operation.
         */
        private void decodeLoop() {
            while (!Thread.currentThread().isInterrupted()) {
                int job;
                Path path;
                synchronized (this) {
                    while (!closed && (job = nextJob()) < 0) {
                        try { wait(); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); return; }
                    }
                    if (closed) return;
                    job = nextJob();
                    if (job < 0) continue;
                    path = paths.get(job); inFlight.add(job);
                }
                BufferedImage decoded = null;
                try { decoded = read(path); }
                catch (IOException ex) { System.err.println("Skipping unreadable menu frame: " + path); }
                synchronized (this) {
                    inFlight.remove(job);
                    if (closed) return;
                    if (decoded == null) failed.add(job);
                    else if (pinned(job) || job >= wanted && job < wanted + capacity - (wanted > start ? 1 : 0)) {
                        long bytes = 4L * decoded.getWidth() * decoded.getHeight();
                        capacity = (int) Math.max(3, Math.min(capacity, budgetBytes / Math.max(1L, bytes)));
                        prebuffer = Math.min(prebuffer, capacity);
                        evict(job);
                        if (cache.size() < capacity || cache.containsKey(job)) cache.put(job, decoded);
                    }
                    notifyReady();
                    notifyAll();
                }
            }
        }

        /**
         * Closes the resources managed by this object.
         * Execution is synchronized on the method's monitor.
         */
        @Override public synchronized void close() {
            if (closed) return;
            closed = true; cache.clear(); notifyAll(); workers.shutdownNow();
        }
    }

    /**
     * Returns the result of the walking camera operation.
     *
     * @param time time (<code>double</code>)
     * @return the resulting <code>Camera</code> value
     */
    private static Camera walkingCamera(double time) {
        // Smooth closed route: a forward approach, lateral curve and a return.
        // Every point of the photograph shares the same camera transform.
        double orbit = 2 * Math.PI * time / WALK_CYCLE_SECONDS;
        double step = orbit * 24;
        double distance = .5 - .5 * Math.cos(orbit);
        double zoom = WALK_MIN_ZOOM + (WALK_MAX_ZOOM - WALK_MIN_ZOOM) * distance;
        double x = (.033 + .034 * distance) * Math.sin(orbit) + .0022 * Math.sin(step * .5);
        double y = -.012 * Math.sin(orbit) + .0025 * Math.cos(step);
        return new Camera(zoom, x, y, 0);
    }

    /**
     * Returns the result of the entrance camera operation.
     *
     * @param start start (<code>Camera</code>)
     * @param progress progress (<code>double</code>)
     * @param time time (<code>double</code>)
     * @param motion motion (<code>boolean</code>)
     * @return the resulting <code>Camera</code> value
     */
    private static Camera entranceCamera(Camera start, double progress, double time, boolean motion) {
        double approach = smooth(progress / .76);
        double align = smooth(progress / .76);
        // Retain a little of the current walk velocity before handing over to the entrance.
        Camera moving = motion ? walkingCamera(time) : start;
        double zoom = moving.zoom * Math.exp(Math.log(MAX_ZOOM / moving.zoom) * approach);
        double settle = 1 - align;
        double bob = motion ? .0022 * Math.sin(time * Math.PI * 3.3) * Math.sin(Math.PI * approach) : 0;
        return new Camera(zoom, moving.x * settle, moving.y * settle + bob, align);
    }

    /** Debug performance stored as <code>boolean</code>. */
    private static final boolean DEBUG_PERFORMANCE = Boolean.getBoolean("deusto.menu.debugPerformance");
    /** Paint stats start stored as <code>long</code>. */
    private long paintStatsStart, paintCost, maxPaintCost;
    /** Paint count stored as <code>int</code>. */
    private int paintCount;

    /**
     * Paints the value or state handled by this method.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override public void paint(Graphics graphics) {
        if (!DEBUG_PERFORMANCE) { super.paint(graphics); return; }
        long start = System.nanoTime();
        try { super.paint(graphics); }
        finally {
            long now = System.nanoTime(), cost = now - start;
            if (paintStatsStart == 0) paintStatsStart = start;
            paintCost += cost; maxPaintCost = Math.max(maxPaintCost, cost); paintCount++;
            if (now - paintStatsStart >= 2_000_000_000L) {
                System.out.printf(java.util.Locale.ROOT,
                        "[Menu paint] paints/s=%.1f | avg=%.2f ms | max=%.2f ms | size=%dx%d%n",
                        paintCount * 1e9 / (now-paintStatsStart), paintCost/(paintCount*1e6), maxPaintCost/1e6, getWidth(), getHeight());
                paintStatsStart=now; paintCost=maxPaintCost=0; paintCount=0;
            }
        }
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override protected void paintComponent(Graphics graphics) {
        if (loading) {
            graphics.setColor(INK);
            graphics.fillRect(0,0,getWidth(),getHeight());
            return;
        }
        if (currentFrame == null) super.paintComponent(graphics);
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
            if (thresholdActive && frame != null) {
                paintThreshold(g, frame, w, h, p, time);
            } else if (continuousMode && frame != null) {
                paintContinuous(g, frame, w, h, p, time);
            } else if (storyMode && cinematic && storyShots != null) {
                paintStory(g, w, h, p, time);
            } else if (frame != null) {
                if (sequenceMode) {
                    paintSequenceFrame(g, frame, w, h, p, time);
                } else if (!stillMode) {
                    double scale = Math.max((double) w / frame.getWidth(), (double) h / frame.getHeight());
                    drawCamera(g, frame, w, h, scale, 0, 0, 0);
                } else {
                    double scale = Math.max(w / (double)frame.getWidth(), h / (double)frame.getHeight());
                    paintSequenceFrame(g, frame, w, h, p, time);
                }
            }
            if (cinematic && (!stillMode || frame == null)) {
                g.setColor(alpha(INK, smooth((p - .70) / .30)));
                g.fillRect(0, 0, w, h);
            }
        } finally { g.dispose(); }
    }

    /**
     * Performs the prepare raster operation.
     *
     * @param texture texture (<code>BufferedImage</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     */
    private void prepareRaster(BufferedImage texture, int w, int h) {
        if (sampledTexture != texture) {
            sampledTexture = texture;
            texturePixels = texture.getType() == BufferedImage.TYPE_INT_RGB
                    ? ((DataBufferInt) texture.getRaster().getDataBuffer()).getData()
                    : texture.getRGB(0, 0, texture.getWidth(), texture.getHeight(), null, 0, texture.getWidth());
        }
        if (cameraRaster != null && nativeWidth == w && nativeHeight == h) return;
        nativeWidth = w;
        nativeHeight = h;
        cameraRaster = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        outputPixels = ((DataBufferInt) cameraRaster.getRaster().getDataBuffer()).getData();
        xIndex = new int[w]; xNext = new int[w]; xWeight = new int[w];
        rowScratchA = new int[RENDER_THREADS][w];
        rowScratchB = new int[RENDER_THREADS][w];
        shadeMask = new byte[w * h];
        int[] horizontal = new int[w];
        for (int i = 0; i < w; i++) {
            double f = i / (double) Math.max(1, w - 1);
            horizontal[i] = (int) Math.round(f <= .35 ? 245 + (215 - 245) * f / .35
                    : f <= .7 ? 215 + (36 - 215) * (f - .35) / .35 : 36 * (1 - f) / .30);
        }
        for (int j = 0; j < h; j++) {
            int v = (int) Math.round(190 * Math.max(0, (j / (double) Math.max(1, h - 1) - .72) / .28));
            for (int i = 0; i < w; i++) shadeMask[j * w + i] = (byte)(255 - (255 - horizontal[i]) * (255 - v) / 255);
        }
    }

    /**
     * Paints the rigid camera.
     *
     * @param g graphics context used for rendering
     * @param texture texture (<code>BufferedImage</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param camera camera (<code>Camera</code>)
     * @param shade shade (<code>double</code>)
     */
    private void paintRigidCamera(Graphics2D g, BufferedImage texture, int w, int h,
                                  Camera camera, double shade) {
        AffineTransform device = g.getTransform();
        double sx = Math.max(1, device.getScaleX()), sy = Math.max(1, device.getScaleY());
        int dw = Math.max(1, (int) Math.ceil(w * sx)), dh = Math.max(1, (int) Math.ceil(h * sy));
        prepareRaster(texture, dw, dh);
        // One uniform affine projection. The original photograph is never sheared or warped per row.
        int sw = texture.getWidth(), sh = texture.getHeight();
        double scale = Math.max(w / (double) sw, h / (double) sh) * camera.zoom;
        double iw = sw * scale * sx, ih = sh * scale * sy;
        double x = (dw - iw) / 2, y = (dh - ih) / 2;
        x += (dw / 2.0 - iw * DOOR_X - x) * camera.focus + camera.x * dw;
        y += (dh / 2.0 - ih * DOOR_Y - y) * camera.focus + camera.y * dh;
        x = Math.max(dw - iw, Math.min(0, x));
        y = Math.max(dh - ih, Math.min(0, y));
        drawProjectedRaster(g,texture,dw,dh,sx,sy,x,y,iw,ih,shade);
    }

    /**
     * Draws the projected raster.
     *
     * @param g graphics context used for rendering
     * @param texture texture (<code>BufferedImage</code>)
     * @param dw dw (<code>int</code>)
     * @param dh dh (<code>int</code>)
     * @param sx sx (<code>double</code>)
     * @param sy sy (<code>double</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param iw iw (<code>double</code>)
     * @param ih ih (<code>double</code>)
     * @param shade shade (<code>double</code>)
     */
    private void drawProjectedRaster(Graphics2D g,BufferedImage texture,int dw,int dh,
                                     double sx,double sy,double x,double y,double iw,double ih,double shade) {
        prepareRaster(texture,dw,dh);
        int sw=texture.getWidth(),sh=texture.getHeight();
        double invX = sw / iw, invY = sh / ih;
        for (int i = 0; i < dw; i++) {
            double sample = Math.max(0, Math.min(sw - 1.0, (i + .5 - x) * invX - .5));
            int ix = (int) sample;
            xIndex[i] = ix;
            xNext[i] = Math.min(sw - 1, ix + 1);
            xWeight[i] = (int) ((sample - ix) * 256);
        }
        int amount = (int) Math.round(Math.max(0, Math.min(1, shade)) * 256);
        final double offsetY = y;
        int bands = dw * (long) dh >= 1_000_000L && !renderPool.isShutdown() ? RENDER_THREADS : 1;
        if (bands == 1) renderBand(0, 0, dh, dw, sw, sh, offsetY, invY, amount);
        else renderPool.invoke(new RecursiveAction() {
            @Override protected void compute() {
                RecursiveAction[] tasks = new RecursiveAction[bands];
                for (int k = 0; k < bands; k++) {
                    final int band = k;
                    tasks[k] = new RecursiveAction() {
                        @Override protected void compute() {
                            renderBand(band, band * dh / bands, (band + 1) * dh / bands,
                                    dw, sw, sh, offsetY, invY, amount);
                        }
                    };
                }
                invokeAll(tasks);
            }
        });
        Graphics2D nativeG = (Graphics2D) g.create();
        try {
            nativeG.scale(1 / sx, 1 / sy);
            nativeG.drawImage(cameraRaster, 0, 0, null);
        } finally { nativeG.dispose(); }
    }

    /**
     * Renders the band.
     *
     * @param band band (<code>int</code>)
     * @param first first (<code>int</code>)
     * @param last last (<code>int</code>)
     * @param dw dw (<code>int</code>)
     * @param sw sw (<code>int</code>)
     * @param sh sh (<code>int</code>)
     * @param y y (<code>double</code>)
     * @param invY inv y (<code>double</code>)
     * @param amount amount (<code>int</code>)
     */
    private void renderBand(int band, int first, int last, int dw, int sw, int sh,
                            double y, double invY, int amount) {
        int ia = -1, ib = -1;
        int ink = INK.getRGB();
        int[] rowA = rowScratchA[band], rowB = rowScratchB[band];
        for (int j = first; j < last; j++) {
            double sample = Math.max(0, Math.min(sh - 1.0, (j + .5 - y) * invY - .5));
            int iy = (int) sample, next = Math.min(sh - 1, iy + 1), wy = (int) ((sample - iy) * 256);
            if (ia != iy) {
                if (ib == iy) { int[] tmp = rowA; rowA = rowB; rowB = tmp; ia = iy; ib = -1; }
                else { sampleRow(rowA, iy, sw, dw); ia = iy; }
            }
            if (ib != next) { sampleRow(rowB, next, sw, dw); ib = next; }
            int dest = j * dw;
            if (amount == 0) {
                if (wy == 0) System.arraycopy(rowA, 0, outputPixels, dest, dw);
                else for (int i = 0; i < dw; i++) outputPixels[dest + i] = mixRgb(rowA[i], rowB[i], wy);
            } else if (amount == 256) {
                for (int i = 0; i < dw; i++) outputPixels[dest + i] = mixRgb(mixRgb(rowA[i], rowB[i], wy), ink, shadeMask[dest + i] & 255);
            } else {
                for (int i = 0; i < dw; i++) outputPixels[dest + i] = mixRgb(mixRgb(rowA[i], rowB[i], wy), ink, ((shadeMask[dest + i] & 255) * amount) >>> 8);
            }
        }
    }
    /**
     * Performs the sample row operation.
     *
     * @param row row (<code>int[]</code>)
     * @param y y (<code>int</code>)
     * @param width width (<code>int</code>)
     * @param length length (<code>int</code>)
     */
    private void sampleRow(int[] row, int y, int width, int length) {
        int base = y * width;
        for (int i = 0; i < length; i++) {
            int x = xIndex[i], weight = xWeight[i];
            row[i] = mixRgb(texturePixels[base + x], texturePixels[base + xNext[i]], weight);
        }
    }
    /**
     * Returns the result of the mix RGB operation.
     *
     * @param a a (<code>int</code>)
     * @param b b (<code>int</code>)
     * @param weight weight (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    private static int mixRgb(int a, int b, int weight) {
        int inverse = 256 - weight;
        return ((((a & 0xff00ff) * inverse + (b & 0xff00ff) * weight) >>> 8) & 0xff00ff)
                | ((((a & 0x00ff00) * inverse + (b & 0x00ff00) * weight) >>> 8) & 0x00ff00);
    }
    /**
     * Paints the entrance.
     * Delegates to <code>paintEntrance</code>.
     *
     * @param g graphics context used for rendering
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param p p (<code>double</code>)
     */
    private static void paintEntrance(Graphics2D g, int w, int h, double p) {
        paintEntrance(g, w, h, p, w / 2.0, h / 2.0);
    }
    /**
     * Paints the entrance.
     *
     * @param g graphics context used for rendering
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param p p (<code>double</code>)
     * @param cx cx (<code>double</code>)
     * @param cy cy (<code>double</code>)
     */
    private static void paintEntrance(Graphics2D g, int w, int h, double p, double cx, double cy) {
        double t = smooth((p - .76) / .24);
        if (t <= 0) return;
        if (p >= .995) { g.setColor(INK); g.fillRect(0, 0, w, h); return; }
        double growth = Math.exp(Math.log(23) * t);
        double aw = w * .041 * growth, ah = h * .113 * growth;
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
    /**
     * Draws the camera.
     *
     * @param g graphics context used for rendering
     * @param frame frame (<code>BufferedImage</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param scale scale (<code>double</code>)
     * @param focus focus (<code>double</code>)
     * @param offsetX offset x (<code>double</code>)
     * @param offsetY offset y (<code>double</code>)
     */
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
    /**
     * Paints the rain.
     *
     * @param g graphics context used for rendering
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param time time (<code>double</code>)
     * @param opacity opacity (<code>double</code>)
     */
    private void paintRain(Graphics2D g, int w, int h, double time, double opacity) {
        if (opacity <= .001) return;
        Graphics2D r = (Graphics2D) g.create();
        try {
            // Three depth layers, each drawn in one batched path.
            r.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int layer = 0; layer < 3; layer++) {
                Path2D.Float lines = rainPaths[layer];
                lines.reset();
                for (int i = layer; i < rain.length; i += 3) {
                    double[] d = rain[i];
                    double speed = (.65 + layer * .45) * d[2];
                    double x = (d[0] + time * .06 * speed) % 1 * w;
                    double y = (d[1] + time * speed) % 1 * (h + 90) - 70;
                    double length = (12 + layer * 14) * d[3] * h / 900.0;
                    lines.moveTo(x, y);
                    lines.lineTo(x + length * .16, y + length);
                }
                r.setStroke(RAIN_STROKES[layer]);
                r.setColor(alpha(RAIN_COLOR, opacity * (.16 + layer * .055)));
                r.draw(lines);
            }
        } finally { r.dispose(); }
    }

    /**
     * Paints the children.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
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
    /**
     * Paints the courtyard loading.
     *
     * @param g graphics context used for rendering
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     */
    private void paintCourtyardLoading(Graphics2D g, int w, int h) {
        if (w <= 0 || h <= 0) return;
        double t = (loadingElapsed + completionElapsed) / 1000.0;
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
    /**
     * Performs the centered operation.
     * Delegates to <code>g.drawString</code>.
     *
     * @param g graphics context used for rendering
     * @param text text (<code>String</code>)
     * @param width width (<code>int</code>)
     * @param baseline baseline (<code>int</code>)
     */
    private static void centered(Graphics2D g, String text, int width, int baseline) {
        g.drawString(text, (width - g.getFontMetrics().stringWidth(text)) / 2, baseline);
    }
}
