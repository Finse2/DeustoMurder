package ui.audio;

import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;
import java.util.Objects;
import java.util.concurrent.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class MusicManager implements AutoCloseable {
    private static final Logger LOGGER = Logger.getLogger(MusicManager.class.getName());
    private static final MusicManager INSTANCE = new MusicManager(MusicManager::loadClip);
    private static final Path MUSIC_DIRECTORY = utils.AppPaths.resolve("innerProy", "ressources", "audio", "music");
    private static final long FADE_NANOS = 1_200_000_000L;
    private static final long INTENSITY_NANOS = 900_000_000L;

    public enum Track {
        MENU("menu.wav"), INVESTIGATION("investigation.wav"), TENSION("tension.wav"),
        VICTORY("victory.wav"), DEFEAT("defeat.wav");
        private final String fileName;
        Track(String fileName) { this.fileName = fileName; }
        public String getFileName() { return fileName; }
    }

    @FunctionalInterface interface ClipLoader { Clip load(Track track) throws Exception; }
    private static final class Voice {
        final Clip clip;
        final Track track;
        final boolean looping;
        final FloatControl gain;
        float level, from, to;
        long fadeAt;
        Voice(Clip clip, Track track, boolean looping) {
            this.clip = clip;
            this.track = track;
            this.looping = looping;
            gain = clip.isControlSupported(FloatControl.Type.MASTER_GAIN)
                    ? (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN) : null;
        }
        void fade(float target, long now) { from = level; to = target; fadeAt = now; }
        void update(long now) {
            double p = Math.max(0, Math.min(1, (now - fadeAt) / (double) FADE_NANOS));
            level = (float) (from + (to - from) * (p * p * (3 - 2 * p)));
        }
        boolean ended() { return !looping && clip.getFramePosition() >= clip.getFrameLength(); }
    }

    private final Object lock = new Object();
    private final ClipLoader clipLoader;
    private final ExecutorService loader = Executors.newSingleThreadExecutor(r -> daemon(r, "DeustoMurder-Music-Loader"));
    private final ScheduledExecutorService fades = Executors.newSingleThreadScheduledExecutor(r -> daemon(r, "DeustoMurder-Music-Fade"));
    private Voice current, retiring;
    private Track requestedTrack;
    private boolean requestedLoop, muted, paused, closed;
    private int musicVolume = 65;
    private long playbackVersion;
    private float menuIntensity = 1f, menuFrom = 1f, menuTarget = 1f;
    private long menuFadeAt;

    MusicManager(ClipLoader clipLoader) {
        this.clipLoader = Objects.requireNonNull(clipLoader);
        fades.scheduleWithFixedDelay(this::tick, 0, 25, TimeUnit.MILLISECONDS);
    }
    private static Thread daemon(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        return t;
    }
    public static MusicManager getInstance() { return INSTANCE; }

    public void play(Track track) { play(track, true); }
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
    private void updateIntensity(long now) {
        double p = Math.max(0, Math.min(1, (now - menuFadeAt) / (double) INTENSITY_NANOS));
        menuIntensity = (float) (menuFrom + (menuTarget - menuFrom) * (p * p * (3 - 2 * p)));
    }
    // Multiplier applies only to MENU, never to the existing match/result tracks.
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
    private boolean audible() { return !muted && !paused && musicVolume > 0; }
    private void applyGain(Voice v) {
        if (v == null || v.gain == null || !v.clip.isOpen()) return;
        double scale = v.track == Track.MENU ? menuIntensity : 1;
        double amp = muted || paused ? 0 : musicVolume / 100.0 * v.level * scale;
        float db = amp <= .0001 ? v.gain.getMinimum() : (float)(20 * Math.log10(amp));
        db = Math.max(v.gain.getMinimum(), Math.min(v.gain.getMaximum(), db));
        if (Math.abs(v.gain.getValue() - db) > .05f) v.gain.setValue(db);
    }
    private void start(Voice v) {
        if (v == null || !audible() || !v.clip.isOpen() || v.clip.isRunning() || v.ended()) return;
        applyGain(v);
        if (v.looping) v.clip.loop(Clip.LOOP_CONTINUOUSLY); else v.clip.start();
    }
    private void stopVoices() {
        if (current != null) current.clip.stop();
        if (retiring != null) { closeVoice(retiring); retiring = null; }
    }
    private void resumeVoice() { if (audible()) start(current); }

    public void playMenuMusic() { play(Track.MENU); }
    public void playInvestigationMusic() { play(Track.INVESTIGATION); }
    public void playTensionMusic() { play(Track.TENSION); }
    public void playVictoryMusic() { play(Track.VICTORY, false); }
    public void playDefeatMusic() { play(Track.DEFEAT, false); }
    public void pause() { synchronized (lock) { paused = true; stopVoices(); } }
    public void resume() { synchronized (lock) { if (!closed) { paused = false; resumeVoice(); } } }
    public boolean isPaused() { synchronized (lock) { return paused; } }
    public void setVolume(int volume) {
        synchronized (lock) {
            musicVolume = Math.max(0, Math.min(100, volume));
            if (!audible()) stopVoices();
            else { applyGain(current); applyGain(retiring); resumeVoice(); }
        }
    }
    public int getVolume() { synchronized (lock) { return musicVolume; } }
    public void setMuted(boolean muted) {
        synchronized (lock) {
            if (this.muted == muted) return;
            this.muted = muted;
            if (muted) stopVoices(); else resumeVoice();
        }
    }
    public boolean isMuted() { synchronized (lock) { return muted; } }
    public Track getCurrentTrack() { synchronized (lock) { return current == null ? null : current.track; } }
    public boolean isPlaying() { synchronized (lock) { return current != null && current.clip.isRunning(); } }
    public void stop() {
        synchronized (lock) {
            ++playbackVersion; requestedTrack = null;
            closeVoice(current); closeVoice(retiring); current = retiring = null; paused = false;
        }
    }
    private static void closeVoice(Voice voice) { if (voice != null) closeClip(voice.clip); }
    private static void closeClip(Clip clip) {
        if (clip == null) return;
        try { clip.stop(); } catch (RuntimeException ignored) { }
        try { clip.close(); } catch (RuntimeException ignored) { }
    }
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
    private static InputStream openMusicResource(String fileName) throws IOException {
        InputStream resource = MusicManager.class.getResourceAsStream("/audio/music/" + fileName);
        if (resource != null) return resource;
        for (Path dir : new Path[]{MUSIC_DIRECTORY, utils.AppPaths.resolve("ressources", "audio", "music")}) {
            Path file = dir.resolve(fileName);
            if (Files.isRegularFile(file)) return Files.newInputStream(file);
        }
        throw new FileNotFoundException("Music file not found: " + fileName);
    }
    @Override public void close() {
        synchronized (lock) {
            if (closed) return;
            closed = true; stop(); loader.shutdownNow(); fades.shutdownNow();
        }
    }
}
