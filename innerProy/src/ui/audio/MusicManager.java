
package ui.audio;

import javax.sound.sampled.*;
import java.io.BufferedInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class MusicManager implements AutoCloseable {

    private static final Logger LOGGER =
            Logger.getLogger(MusicManager.class.getName());

    private static final MusicManager INSTANCE =
            new MusicManager();

    private static final Path MUSIC_DIRECTORY =
            Path.of(
                    "innerProy",
                    "ressources",
                    "audio",
                    "music"
            );

    // AVAILABLE SOUNDTRACKS

    public enum Track {

        MENU("menu.wav"),

        INVESTIGATION("investigation.wav"),

        TENSION("tension.wav"),

        VICTORY("victory.wav"),

        DEFEAT("defeat.wav");

        private final String fileName;

        Track(String fileName) {
            this.fileName = fileName;
        }

        public String getFileName() {
            return fileName;
        }
    }

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor(runnable -> {

                Thread thread = new Thread(
                        runnable,
                        "DeustoMurder-Music"
                );

                thread.setDaemon(true);

                return thread;
            });

    private final Object lock = new Object();

    private Clip currentClip;

    private Track currentTrack;

    private Track requestedTrack;

    private int musicVolume = 65;

    private boolean muted;

    private boolean paused;

    private boolean closed;

    private boolean looping;

    private long playbackVersion;

    private MusicManager() {
    }

    public static MusicManager getInstance() {
        return INSTANCE;
    }

    // ==============================
    // PLAY MUSIC
    // ==============================

    public void play(Track track) {
        play(track, true);
    }

    public void play(Track track, boolean loop) {

        Objects.requireNonNull(track, "Music track");

        synchronized (lock) {

            if (closed) {
                return;
            }

            // Avoid restarting the same soundtrack.

            if (requestedTrack == track
                    && looping == loop) {
                return;
            }

            if (currentTrack == track
                    && currentClip != null
                    && looping == loop
                    && (currentClip.isRunning()
                    || paused || muted
                    || musicVolume == 0)) {

                return;
            }

            requestedTrack = track;

            looping = loop;

            long version = ++playbackVersion;

            executor.execute(
                    () -> loadAndPlay(track, loop, version)
            );
        }
    }

    private void loadAndPlay(
            Track track,
            boolean loop,
            long version
    ) {

        Clip newClip = null;

        synchronized (lock) {

            if (closed || version != playbackVersion) {
                return;
            }
        }

        try (
                InputStream source =
                        openMusicResource(track.getFileName());

                BufferedInputStream buffered =
                        new BufferedInputStream(source);

                AudioInputStream original =
                        AudioSystem.getAudioInputStream(buffered)
        ) {

            AudioFormat sourceFormat =
                    original.getFormat();

            AudioFormat decodedFormat =
                    new AudioFormat(
                            AudioFormat.Encoding.PCM_SIGNED,
                            sourceFormat.getSampleRate(),
                            16,
                            sourceFormat.getChannels(),
                            sourceFormat.getChannels() * 2,
                            sourceFormat.getSampleRate(),
                            false
                    );

            try (
                    AudioInputStream decoded =
                            AudioSystem.getAudioInputStream(
                                    decodedFormat,
                                    original
                            )
            ) {

                newClip = AudioSystem.getClip();

                newClip.open(decoded);
            }

            synchronized (lock) {

                if (closed || version != playbackVersion) {

                    newClip.close();

                    return;
                }

                closeCurrentClip();

                currentClip = newClip;

                currentTrack = track;

                requestedTrack = null;

                looping = loop;

                applyVolume();

                if (!muted && !paused && musicVolume > 0) {

                    startCurrentClip();
                }
            }

        } catch (Exception exception) {

            synchronized (lock) {

                if (currentClip == newClip) {

                    closeCurrentClip();

                    currentTrack = null;

                } else if (newClip != null) {

                    newClip.close();
                }

                if (version == playbackVersion) {

                    requestedTrack = null;
                }
            }

            LOGGER.log(
                    Level.WARNING,
                    "Unable to load music: " + track,
                    exception
            );
        }
    }

    private void startCurrentClip() {

        if (currentClip == null
                || !currentClip.isOpen()
                || muted
                || paused
                || musicVolume == 0) {

            return;
        }

        if (looping) {

            currentClip.loop(
                    Clip.LOOP_CONTINUOUSLY
            );

        } else {

            currentClip.start();
        }
    }

    // ==============================
    // SOUNDTRACK SHORTCUTS
    // ==============================

    public void playMenuMusic() {
        play(Track.MENU);
    }

    public void playInvestigationMusic() {
        play(Track.INVESTIGATION);
    }

    public void playTensionMusic() {
        play(Track.TENSION);
    }

    public void playVictoryMusic() {
        play(Track.VICTORY, false);
    }

    public void playDefeatMusic() {
        play(Track.DEFEAT, false);
    }

    // ==============================
    // PAUSE AND RESUME
    // ==============================

    public void pause() {

        synchronized (lock) {

            paused = true;

            if (currentClip != null) {

                currentClip.stop();
            }
        }
    }

    public void resume() {

        synchronized (lock) {

            if (closed) {
                return;
            }

            paused = false;

            startCurrentClip();
        }
    }

    public boolean isPaused() {

        synchronized (lock) {

            return paused;
        }
    }

    // ==============================
    // MUSIC VOLUME
    // ==============================

    public void setVolume(int volume) {

        synchronized (lock) {

            int previousVolume = musicVolume;

            musicVolume = Math.max(
                    0,
                    Math.min(100, volume)
            );

            applyVolume();

            if (currentClip == null) {
                return;
            }

            if (musicVolume == 0) {

                currentClip.stop();

            } else if (previousVolume == 0) {

                startCurrentClip();
            }
        }
    }

    public int getVolume() {

        synchronized (lock) {

            return musicVolume;
        }
    }

    private void applyVolume() {

        if (currentClip == null
                || !currentClip.isOpen()) {

            return;
        }

        if (!currentClip.isControlSupported(
                FloatControl.Type.MASTER_GAIN
        )) {

            return;
        }

        FloatControl control =
                (FloatControl) currentClip.getControl(
                        FloatControl.Type.MASTER_GAIN
                );

        float volume = muted
                ? 0f
                : musicVolume / 100f;

        float decibels = volume <= 0f

                ? control.getMinimum()

                : (float) (
                20 * Math.log10(volume)
        );

        control.setValue(
                Math.max(
                        control.getMinimum(),
                        Math.min(
                                control.getMaximum(),
                                decibels
                        )
                )
        );
    }

    // ==============================
    // MUTE
    // ==============================

    public void setMuted(boolean muted) {

        synchronized (lock) {

            if (this.muted == muted) {
                return;
            }

            this.muted = muted;

            if (currentClip == null) {
                return;
            }

            if (muted) {

                currentClip.stop();

            } else {

                applyVolume();

                startCurrentClip();
            }
        }
    }

    public boolean isMuted() {

        synchronized (lock) {

            return muted;
        }
    }

    // ==============================
    // MUSIC INFORMATION
    // ==============================

    public Track getCurrentTrack() {

        synchronized (lock) {

            return currentTrack;
        }
    }

    public boolean isPlaying() {

        synchronized (lock) {

            return currentClip != null
                    && currentClip.isRunning();
        }
    }

    // ==============================
    // STOP MUSIC
    // ==============================

    public void stop() {

        synchronized (lock) {

            playbackVersion++;

            requestedTrack = null;

            closeCurrentClip();

            currentTrack = null;

            paused = false;
        }
    }

    private void closeCurrentClip() {

        if (currentClip == null) {
            return;
        }

        Clip previousClip = currentClip;

        currentClip = null;

        previousClip.stop();

        previousClip.close();
    }

    // ==============================
    // RESOURCE LOADING
    // ==============================

    private InputStream openMusicResource(
            String fileName
    ) throws Exception {

        InputStream resource =
                MusicManager.class.getResourceAsStream(
                        "/audio/music/" + fileName
                );

        if (resource != null) {

            return resource;
        }

        Path file =
                MUSIC_DIRECTORY.resolve(fileName);

        if (Files.isRegularFile(file)) {

            return Files.newInputStream(file);
        }

        throw new FileNotFoundException(
                "Music file not found: " + fileName
        );
    }

    // ==============================
    // APPLICATION SHUTDOWN
    // ==============================

    @Override
    public void close() {

        synchronized (lock) {

            if (closed) {
                return;
            }

            closed = true;

            stop();

            executor.shutdownNow();
        }
    }
}
