package ui.audio;

import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;
import java.util.Objects;
import java.util.concurrent.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Represents the music manager.
 * Implements <code>AutoCloseable</code>.
 */
public final class MusicManager implements AutoCloseable {
    /** Logger stored as <code>Logger</code>. */
    private static final Logger LOGGER = Logger.getLogger(MusicManager.class.getName());
    /** Instance stored as <code>MusicManager</code>. */
    private static final MusicManager INSTANCE = new MusicManager(MusicManager::loadClip);
    /** Music directory stored as <code>Path</code>. */
    private static final Path MUSIC_DIRECTORY = utils.AppPaths.resolve("innerProy", "ressources", "audio", "music");
    /** Fade nanos stored as <code>long</code>. */
    private static final long FADE_NANOS = 1_200_000_000L;
    /** Intensity nanos stored as <code>long</code>. */
    private static final long INTENSITY_NANOS = 900_000_000L;

    /**
     * Enumerates the supported track.
     */
    public enum Track {
        /** Enumeration value for menu. */
        MENU("menu.wav"), /** Enumeration value for investigation. */ INVESTIGATION("investigation.wav"), /** Enumeration value for tension. */ TENSION("tension.wav"),
        /** Enumeration value for victory. */
        VICTORY("victory.wav"), /** Enumeration value for defeat. */ DEFEAT("defeat.wav");
        /** File name stored as <code>String</code>. */
        private final String fileName;
        /**
         * Creates a new <code>Track</code>.
         * Updates <code>this.fileName</code>.
         *
         * @param fileName file name (<code>String</code>)
         */
        Track(String fileName) { this.fileName = fileName; }
        /**
         * Returns the file name.
         * Reads <code>fileName</code>.
         *
         * @return the file name
         */
        public String getFileName() { return fileName; }
    }

    /**
     * Defines the contract for clip loader.
     */
    @FunctionalInterface interface ClipLoader { /**
     * Loads the value or state handled by this method.
     *
     * @param track track (<code>Track</code>)
     * @return the resulting <code>Clip</code> value
     * @throws Exception if the operation reports this exception
     */
    Clip load(Track track) throws Exception; }
    /**
     * Represents the voice.
     */
    private static final class Voice {
        /** Clip stored as <code>Clip</code>. */
        final Clip clip;
        /** Track stored as <code>Track</code>. */
        final Track track;
        /** Looping stored as <code>boolean</code>. */
        final boolean looping;
        /** Gain stored as <code>FloatControl</code>. */
        final FloatControl gain;
        /** Level stored as <code>float</code>. */
        float level, from, to;
        /** Fade at stored as <code>long</code>. */
        long fadeAt;
        /**
         * Creates a new <code>Voice</code>.
         *
         * @param clip clip (<code>Clip</code>)
         * @param track track (<code>Track</code>)
         * @param looping looping (<code>boolean</code>)
         */
        Voice(Clip clip, Track track, boolean looping) {
            this.clip = clip;
            this.track = track;
            this.looping = looping;
            gain = clip.isControlSupported(FloatControl.Type.MASTER_GAIN)
                    ? (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN) : null;
        }
        /**
         * Performs the fade operation.
         *
         * @param target target (<code>float</code>)
         * @param now now (<code>long</code>)
         */
        void fade(float target, long now) { from = level; to = target; fadeAt = now; }
        /**
         * Updates the value or state handled by this method.
         *
         * @param now now (<code>long</code>)
         */
        void update(long now) {
            double p = Math.max(0, Math.min(1, (now - fadeAt) / (double) FADE_NANOS));
            level = (float) (from + (to - from) * (p * p * (3 - 2 * p)));
        }
        /**
         * Returns the result of the ended operation.
         *
         * @return the result of the check
         */
        boolean ended() { return !looping && clip.getFramePosition() >= clip.getFrameLength(); }
    }

    /** Lock stored as <code>Object</code>. */
    private final Object lock = new Object();
    /** Clip loader stored as <code>ClipLoader</code>. */
    private final ClipLoader clipLoader;
    /** Loader stored as <code>ExecutorService</code>. */
    private final ExecutorService loader = Executors.newSingleThreadExecutor(r -> daemon(r, "DeustoMurder-Music-Loader"));
    /** Fades stored as <code>ScheduledExecutorService</code>. */
    private final ScheduledExecutorService fades = Executors.newSingleThreadScheduledExecutor(r -> daemon(r, "DeustoMurder-Music-Fade"));
    /** Current stored as <code>Voice</code>. */
    private Voice current, retiring;
    /** Requested track stored as <code>Track</code>. */
    private Track requestedTrack;
    /** Requested loop stored as <code>boolean</code>. */
    private boolean requestedLoop, muted, paused, closed;
    /** Music volume stored as <code>int</code>. */
    private int musicVolume = 65;
    /** Playback version stored as <code>long</code>. */
    private long playbackVersion;
    /** Menu intensity stored as <code>float</code>. */
    private float menuIntensity = 1f, menuFrom = 1f, menuTarget = 1f;
    /** Menu fade at stored as <code>long</code>. */
    private long menuFadeAt;

    /**
     * Creates a new <code>MusicManager</code>.
     *
     * @param clipLoader clip loader (<code>ClipLoader</code>)
     */
    MusicManager(ClipLoader clipLoader) {
        this.clipLoader = Objects.requireNonNull(clipLoader);
        fades.scheduleWithFixedDelay(this::tick, 0, 25, TimeUnit.MILLISECONDS);
    }
    /**
     * Returns the result of the daemon operation.
     *
     * @param r r (<code>Runnable</code>)
     * @param name name (<code>String</code>)
     * @return the resulting <code>Thread</code> value
     */
    private static Thread daemon(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        return t;
    }
    /**
     * Returns the instance.
     * Reads <code>INSTANCE</code>.
     *
     * @return the instance
     */
    public static MusicManager getInstance() { return INSTANCE; }

    /**
     * Performs the play operation.
     * Delegates to <code>play</code>.
     *
     * @param track track (<code>Track</code>)
     */
    public void play(Track track) { play(track, true); }
    /**
     * Performs the play operation.
     *
     * @param track track (<code>Track</code>)
     * @param loop loop (<code>boolean</code>)
     */
    public void play(Track track, boolean loop) {
        Objects.requireNonNull(track, "Music track");
        synchronized (lock) {
            if (closed) return;
            if (requestedTrack == track && requestedLoop == loop) return;
            if (current != null && current.track == track && current.looping == loop && !current.ended()) {
                // Also cancel a different track that is still being decoded.
                if (requestedTrack != null) { ++playbackVersion; requestedTrack = null; }
                start(current);
                return;
            }
            requestedTrack = track;
            requestedLoop = loop;
            long version = ++playbackVersion;
            loader.execute(() -> loadAndPlay(track, loop, version));
        }
    }

    /**
     * Loads the and play.
     *
     * @param track track (<code>Track</code>)
     * @param loop loop (<code>boolean</code>)
     * @param version version (<code>long</code>)
     */
    private void loadAndPlay(Track track, boolean loop, long version) {
        synchronized (lock) { if (closed || version != playbackVersion) return; }
        Clip clip = null;
        try {
            clip = clipLoader.load(track);
            synchronized (lock) {
                if (closed || version != playbackVersion) return;
                Voice next = new Voice(clip, track, loop);
                long now = System.nanoTime();
                // Only crossfade when both lines support real hardware/software gain.
                closeVoice(retiring);
                retiring = null;
                if (current != null && current.clip.isRunning() && current.gain != null
                        && next.gain != null && audible()) {
                    current.update(now);
                    current.fade(0f, now);
                    retiring = current;
                } else closeVoice(current);
                current = next;
                clip = null; // ownership transferred
                next.level = next.gain == null ? 1f : 0f;
                next.fade(1f, now);
                requestedTrack = null;
                applyGain(next);
                start(next);
            }
        } catch (Exception ex) {
            synchronized (lock) {
                if (version == playbackVersion) {
                    requestedTrack = null;
                    if (current != null && current.track == track && clip == null) {
                        closeVoice(current);
                        current = retiring; retiring = null;
                        if (current != null) current.fade(1f, System.nanoTime());
                    }
                }
            }
            LOGGER.log(Level.WARNING, "Unable to play music: " + track, ex);
        } finally { closeClip(clip); }
    }

    /**
     * Performs the tick operation.
     */
    private void tick() {
        synchronized (lock) {
            if (closed) return;
            try {
                long now = System.nanoTime();
                updateIntensity(now);
                if (current != null) { current.update(now); applyGain(current); }
                if (retiring != null) {
                    retiring.update(now);
                    if (retiring.level <= .0001f || !retiring.clip.isOpen()) {
                        closeVoice(retiring); retiring = null;
                    } else applyGain(retiring);
                }
            } catch (RuntimeException ex) { LOGGER.log(Level.FINE, "Music fade update failed", ex); }
        }
    }
    /**
     * Updates the intensity.
     *
     * @param now now (<code>long</code>)
     */
    private void updateIntensity(long now) {
        double p = Math.max(0, Math.min(1, (now - menuFadeAt) / (double) INTENSITY_NANOS));
        menuIntensity = (float) (menuFrom + (menuTarget - menuFrom) * (p * p * (3 - 2 * p)));
    }
    // Multiplier applies only to MENU, never to the existing match/result tracks.
    /**
     * Sets the menu intensity.
     *
     * @param intensity intensity (<code>float</code>)
     */
    public void setMenuIntensity(float intensity) {
        synchronized (lock) {
            if (closed) return;
            float target = Float.isFinite(intensity) ? Math.max(0f, Math.min(1f, intensity)) : 1f;
            if (menuTarget == target) return;
            long now = System.nanoTime();
            updateIntensity(now);
            menuFrom = menuIntensity; menuTarget = target; menuFadeAt = now;
        }
    }
    /**
     * Returns the result of the audible operation.
     *
     * @return the result of the check
     */
    private boolean audible() { return !muted && !paused && musicVolume > 0; }
    /**
     * Applies the gain.
     *
     * @param v v (<code>Voice</code>)
     */
    private void applyGain(Voice v) {
        if (v == null || v.gain == null || !v.clip.isOpen()) return;
        double scale = v.track == Track.MENU ? menuIntensity : 1;
        double amp = muted || paused ? 0 : musicVolume / 100.0 * v.level * scale;
        float db = amp <= .0001 ? v.gain.getMinimum() : (float)(20 * Math.log10(amp));
        db = Math.max(v.gain.getMinimum(), Math.min(v.gain.getMaximum(), db));
        if (Math.abs(v.gain.getValue() - db) > .05f) v.gain.setValue(db);
    }
    /**
     * Starts the value or state handled by this method.
     *
     * @param v v (<code>Voice</code>)
     */
    private void start(Voice v) {
        if (v == null || !audible() || !v.clip.isOpen() || v.clip.isRunning() || v.ended()) return;
        applyGain(v);
        if (v.looping) v.clip.loop(Clip.LOOP_CONTINUOUSLY); else v.clip.start();
    }
    /**
     * Stops the voices.
     */
    private void stopVoices() {
        if (current != null) current.clip.stop();
        if (retiring != null) { closeVoice(retiring); retiring = null; }
    }
    /**
     * Resumes the voice.
     */
    private void resumeVoice() { if (audible()) start(current); }

    /**
     * Performs the play menu music operation.
     * Delegates to <code>play</code>.
     */
    public void playMenuMusic() { play(Track.MENU); }
    /**
     * Performs the play investigation music operation.
     * Delegates to <code>play</code>.
     */
    public void playInvestigationMusic() { play(Track.INVESTIGATION); }
    /**
     * Performs the play tension music operation.
     * Delegates to <code>play</code>.
     */
    public void playTensionMusic() { play(Track.TENSION); }
    /**
     * Performs the play victory music operation.
     * Delegates to <code>play</code>.
     */
    public void playVictoryMusic() { play(Track.VICTORY, false); }
    /**
     * Performs the play defeat music operation.
     * Delegates to <code>play</code>.
     */
    public void playDefeatMusic() { play(Track.DEFEAT, false); }
    /**
     * Pauses the value or state handled by this method.
     */
    public void pause() { synchronized (lock) { paused = true; stopVoices(); } }
    /**
     * Resumes the value or state handled by this method.
     */
    public void resume() { synchronized (lock) { if (!closed) { paused = false; resumeVoice(); } } }
    /**
     * Reports whether paused applies.
     *
     * @return whether paused applies
     */
    public boolean isPaused() { synchronized (lock) { return paused; } }
    /**
     * Sets the volume.
     *
     * @param volume volume (<code>int</code>)
     */
    public void setVolume(int volume) {
        synchronized (lock) {
            musicVolume = Math.max(0, Math.min(100, volume));
            if (!audible()) stopVoices();
            else { applyGain(current); applyGain(retiring); resumeVoice(); }
        }
    }
    /**
     * Returns the volume.
     *
     * @return the volume
     */
    public int getVolume() { synchronized (lock) { return musicVolume; } }
    /**
     * Sets the muted.
     *
     * @param muted muted (<code>boolean</code>)
     */
    public void setMuted(boolean muted) {
        synchronized (lock) {
            if (this.muted == muted) return;
            this.muted = muted;
            if (muted) stopVoices(); else resumeVoice();
        }
    }
    /**
     * Reports whether muted applies.
     *
     * @return whether muted applies
     */
    public boolean isMuted() { synchronized (lock) { return muted; } }
    /**
     * Returns the current track.
     *
     * @return the current track
     */
    public Track getCurrentTrack() { synchronized (lock) { return current == null ? null : current.track; } }
    /**
     * Reports whether playing applies.
     *
     * @return whether playing applies
     */
    public boolean isPlaying() { synchronized (lock) { return current != null && current.clip.isRunning(); } }
    /**
     * Stops the value or state handled by this method.
     */
    public void stop() {
        synchronized (lock) {
            ++playbackVersion; requestedTrack = null;
            closeVoice(current); closeVoice(retiring); current = retiring = null; paused = false;
        }
    }
    /**
     * Closes the voice.
     *
     * @param voice voice (<code>Voice</code>)
     */
    private static void closeVoice(Voice voice) { if (voice != null) closeClip(voice.clip); }
    /**
     * Closes the clip.
     *
     * @param clip clip (<code>Clip</code>)
     */
    private static void closeClip(Clip clip) {
        if (clip == null) return;
        try { clip.stop(); } catch (RuntimeException ignored) { }
        try { clip.close(); } catch (RuntimeException ignored) { }
    }
    /**
     * Loads the clip.
     *
     * @param track track (<code>Track</code>)
     * @return the resulting <code>Clip</code> value
     * @throws Exception if the operation reports this exception
     */
    private static Clip loadClip(Track track) throws Exception {
        Clip clip = null;
        try (InputStream source = openMusicResource(track.getFileName());
             BufferedInputStream buffered = new BufferedInputStream(source);
             AudioInputStream original = AudioSystem.getAudioInputStream(buffered)) {
            AudioFormat f = original.getFormat();
            AudioFormat target = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                    f.getSampleRate(), 16, f.getChannels(), f.getChannels() * 2, f.getSampleRate(), false);
            try (AudioInputStream decoded = AudioSystem.getAudioInputStream(target, original)) {
                clip = AudioSystem.getClip();
                clip.open(decoded);
                return clip;
            }
        } catch (Exception ex) { closeClip(clip); throw ex; }
    }
    /**
     * Opens the music resource.
     *
     * @param fileName file name (<code>String</code>)
     * @return the resulting <code>InputStream</code> value
     * @throws IOException if an input or output operation fails
     */
    private static InputStream openMusicResource(String fileName) throws IOException {
        InputStream resource = MusicManager.class.getResourceAsStream("/audio/music/" + fileName);
        if (resource != null) return resource;
        for (Path dir : new Path[]{MUSIC_DIRECTORY, utils.AppPaths.resolve("ressources", "audio", "music")}) {
            Path file = dir.resolve(fileName);
            if (Files.isRegularFile(file)) return Files.newInputStream(file);
        }
        throw new FileNotFoundException("Music file not found: " + fileName);
    }
    /**
     * Closes the resources managed by this object.
     */
    @Override public void close() {
        synchronized (lock) {
            if (closed) return;
            closed = true; stop(); loader.shutdownNow(); fades.shutdownNow();
        }
    }
}
