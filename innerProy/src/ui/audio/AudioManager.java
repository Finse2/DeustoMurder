package ui.audio;

import javax.sound.sampled.*;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Represents the audio manager.
 * Implements <code>AutoCloseable</code>.
 */
public final class AudioManager implements AutoCloseable {

    /** Logger stored as <code>Logger</code>. */
    private static final Logger LOGGER = Logger.getLogger(AudioManager.class.getName());

    /** Instance stored as <code>AudioManager</code>. */
    private static final AudioManager INSTANCE = new AudioManager();

    /** Audio directory stored as <code>Path</code>. */
    private static final Path AUDIO_DIRECTORY = utils.AppPaths.resolve("innerProy", "ressources", "audio");

    /** Max simultaneous sounds stored as <code>int</code>. */
    private static final int MAX_SIMULTANEOUS_SOUNDS = 8;

    /** Default cooldown stored as <code>long</code>. */
    private static final long DEFAULT_COOLDOWN = 100;

    /** Audio cache stored as <code>Map&lt;String, AudioData&gt;</code>. */
    private final Map<String, AudioData> audioCache =
            new ConcurrentHashMap<>();

    /** Last playback stored as <code>Map&lt;String, Long&gt;</code>. */
    private final Map<String, Long> lastPlayback =
            new ConcurrentHashMap<>();

    /** Active clips stored as <code>Set&lt;Clip&gt;</code>. */
    private final Set<Clip> activeClips =
            ConcurrentHashMap.newKeySet();

    /** Failed files stored as <code>Set&lt;String&gt;</code>. */
    private final Set<String> failedFiles =
            ConcurrentHashMap.newKeySet();

    /** Available sounds stored as <code>Semaphore</code>. */
    private final Semaphore availableSounds =
            new Semaphore(MAX_SIMULTANEOUS_SOUNDS);

    /** Executor stored as <code>ExecutorService</code>. */
    private final ExecutorService executor =
            new ThreadPoolExecutor(
                    1,
                    2,
                    30,
                    TimeUnit.SECONDS,
                    new ArrayBlockingQueue<>(32),
                    runnable -> {

                        Thread thread = new Thread(
                                runnable,
                                "DeustoMurder-Audio"
                        );

                        thread.setDaemon(true);

                        return thread;
                    },
                    new ThreadPoolExecutor.AbortPolicy()
            );

    /** Audio lock stored as <code>Object</code>. */
    private final Object audioLock = new Object();
    /** Looping clips stored as <code>Map&lt;String, Clip&gt;</code>. */
    private final Map<String, Clip> loopingClips = new ConcurrentHashMap<>();

    /** Loop requests stored as <code>Map&lt;String, Object&gt;</code>. */
    private final Map<String, Object> loopRequests = new ConcurrentHashMap<>();

    /** Sound volume stored as <code>int</code>. */
    private volatile int soundVolume = 80;

    /** Muted stored as <code>boolean</code>. */
    private volatile boolean muted;

    /** Closed stored as <code>boolean</code>. */
    private volatile boolean closed;

    /** Playback version stored as <code>long</code>. */
    private long playbackVersion;

    /**
     * Creates a new <code>AudioManager</code>.
     */
    private AudioManager() {
    }

    /**
     * Returns the instance.
     * Reads <code>INSTANCE</code>.
     *
     * @return the instance
     */
    public static AudioManager getInstance() {
        return INSTANCE;
    }

    /**
     * Performs the play loop internal operation.
     *
     * @param fileName file name (<code>String</code>)
     * @param request request (<code>Object</code>)
     */
    private void playLoopInternal(
            String fileName,
            Object request
    ) {

        Clip clip = null;

        boolean registered = false;

        try {

            synchronized (audioLock) {
                if (closed || muted || soundVolume == 0 || loopRequests.get(fileName) != request) return;
            }
            AudioData data = loadAudio(fileName);

            clip = AudioSystem.getClip();

            clip.open(
                    data.format(),
                    data.bytes(),
                    0,
                    data.bytes().length
            );

            synchronized (audioLock) {

                if (closed
                        || muted
                        || soundVolume == 0
                        || loopRequests.get(fileName) != request) {

                    return;
                }

                Clip currentClip = clip;

                activeClips.add(clip);
                registered = true;

                loopingClips.put(fileName, clip);

                clip.addLineListener(event -> {

                    if (event.getType() == LineEvent.Type.STOP
                            || event.getType() == LineEvent.Type.CLOSE) {

                        loopingClips.remove(fileName, currentClip);
                        loopRequests.remove(fileName, request);

                        releaseClip(currentClip);
                    }
                });

                applyVolume(clip);

                clip.loop(Clip.LOOP_CONTINUOUSLY);
            }

        } catch (Exception exception) {

            loopRequests.remove(fileName, request);

            if (registered) {

                loopingClips.remove(fileName, clip);
                releaseClip(clip);

            }

            LOGGER.log(
                    Level.WARNING,
                    "Unable to loop sound: " + fileName,
                    exception
            );

        } finally {

            if (!registered) {

                loopRequests.remove(fileName, request);

                try {

                    if (clip != null) {
                        clip.close();
                    }

                } finally {

                    availableSounds.release();
                }
            }
        }
    }

    /**
     * Performs the play loop operation.
     *
     * @param fileName file name (<code>String</code>)
     */
    public void playLoop(String fileName) {

        synchronized (audioLock) {

            if (closed || muted || soundVolume == 0) {
                return;
            }

            if (fileName == null || fileName.isBlank()) {
                return;
            }

            if (failedFiles.contains(fileName)) {
                return;
            }

            if (loopRequests.containsKey(fileName)) {
                return;
            }

            if (!availableSounds.tryAcquire()) {
                return;
            }

            Object request = new Object();

            loopRequests.put(fileName, request);

            try {

                executor.execute(
                        () -> playLoopInternal(fileName, request)
                );

            } catch (RejectedExecutionException exception) {

                loopRequests.remove(fileName, request);
                availableSounds.release();
            }
        }
    }

    /**
     * Stops the loop.
     *
     * @param fileName file name (<code>String</code>)
     */
    public void stopLoop(String fileName) {

        synchronized (audioLock) {

            loopRequests.remove(fileName);

            Clip clip = loopingClips.remove(fileName);

            if (clip != null) {

                releaseClip(clip);
            }
        }
    }

    // PLAY SOUND

    /**
     * Performs the play operation.
     * Delegates to <code>play</code>.
     *
     * @param fileName file name (<code>String</code>)
     */
    public void play(String fileName) {
        play(fileName, DEFAULT_COOLDOWN);
    }

    /**
     * Performs the play operation.
     *
     * @param fileName file name (<code>String</code>)
     * @param cooldownMillis cooldown millis (<code>long</code>)
     */
    public void play(
            String fileName,
            long cooldownMillis
    ) {

        if (closed || muted || soundVolume == 0) {
            return;
        }

        if (fileName == null || fileName.isBlank()) {
            return;
        }

        if (failedFiles.contains(fileName)) {
            return;
        }

        long now = System.nanoTime();

        long cooldown = TimeUnit.MILLISECONDS.toNanos(
                Math.max(0, cooldownMillis)
        );

        synchronized (lastPlayback) {

            Long previous = lastPlayback.get(fileName);

            if (previous != null
                    && now - previous < cooldown) {

                return;
            }

            lastPlayback.put(fileName, now);
        }

        if (!availableSounds.tryAcquire()) {
            return;
        }

        synchronized (audioLock) {
            if (closed || muted || soundVolume == 0) {
                availableSounds.release();
                return;
            }
            long version = playbackVersion;
            try {
                executor.execute(() -> playInternal(fileName, version));
            } catch (RejectedExecutionException exception) {
                availableSounds.release();
            }
        }
    }

    // INTERNAL PLAYBACK

    /**
     * Performs the play internal operation.
     *
     * @param fileName file name (<code>String</code>)
     * @param version version (<code>long</code>)
     */
    private void playInternal(String fileName, long version) {
        Clip clip = null;
        boolean registered = false;
        try {
            synchronized (audioLock) {
                if (closed || muted || soundVolume == 0 || version != playbackVersion) return;
            }
            AudioData data = loadAudio(fileName);
            clip = AudioSystem.getClip();
            clip.open(data.format(), data.bytes(), 0, data.bytes().length);
            synchronized (audioLock) {
                if (closed || muted || soundVolume == 0
                        || version != playbackVersion) return;
                Clip currentClip = clip;
                activeClips.add(clip);
                registered = true;
                clip.addLineListener(event -> {
                    if (event.getType() == LineEvent.Type.STOP
                            || event.getType() == LineEvent.Type.CLOSE) {
                        releaseClip(currentClip);
                    }
                });
                applyVolume(clip);
                clip.start();
            }
        } catch (Exception exception) {
            if (registered) releaseClip(clip);
            LOGGER.log(Level.FINE, "Unable to play sound: " + fileName, exception);
        } finally {
            if (!registered) {
                try {
                    if (clip != null) clip.close();
                } finally {
                    availableSounds.release();
                }
            }
        }
    }

    // AUDIO CACHE

    /**
     * Loads the audio.
     *
     * @param fileName file name (<code>String</code>)
     * @return the resulting <code>AudioData</code> value
     * @throws Exception if the operation reports this exception
     */
    private AudioData loadAudio(String fileName)
            throws Exception {

        AudioData cached = audioCache.get(fileName);

        if (cached != null) {
            return cached;
        }

        try (
                InputStream source = openAudioResource(fileName);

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

                byte[] bytes = decoded.readAllBytes();

                AudioData data = new AudioData(
                        decodedFormat,
                        bytes
                );

                AudioData previous =
                        audioCache.putIfAbsent(fileName, data);

                return previous != null
                        ? previous
                        : data;
            }

        } catch (Exception exception) {

            if (failedFiles.add(fileName)) {

                LOGGER.log(Level.WARNING,
                        "Audio file unavailable: " + fileName, exception);
            }

            throw exception;
        }
    }

    // RESOURCE LOADING

    /**
     * Opens the audio resource.
     *
     * @param fileName file name (<code>String</code>)
     * @return the resulting <code>InputStream</code> value
     * @throws Exception if the operation reports this exception
     */
    private InputStream openAudioResource(String fileName)
            throws Exception {

        Path baseDirectory =
                AUDIO_DIRECTORY.toAbsolutePath().normalize();

        Path file = baseDirectory
                .resolve(fileName)
                .normalize();

        if (!file.startsWith(baseDirectory)) {

            throw new IllegalArgumentException(
                    "Invalid audio path"
            );
        }

        InputStream resource =
                AudioManager.class.getResourceAsStream(
                        "/audio/" + fileName
                );

        if (resource != null) {
            return resource;
        }

        if (Files.isRegularFile(file)) {

            return Files.newInputStream(file);
        }

        throw new java.io.FileNotFoundException(
                fileName
        );
    }

    // VOLUME

    /**
     * Sets the sound volume.
     *
     * @param volume volume (<code>int</code>)
     */
    public void setSoundVolume(int volume) {

        synchronized (audioLock) {

            soundVolume = Math.max(
                    0,
                    Math.min(100, volume)
            );

            if (soundVolume == 0) {

                stopAll();

            } else {

                updateActiveVolumes();
            }
        }
    }

    /**
     * Returns the sound volume.
     * Reads <code>soundVolume</code>.
     *
     * @return the sound volume
     */
    public int getSoundVolume() {
        return soundVolume;
    }

    /**
     * Applies the volume.
     *
     * @param clip clip (<code>Clip</code>)
     */
    private void applyVolume(Clip clip) {

        if (!clip.isControlSupported(
                FloatControl.Type.MASTER_GAIN
        )) {

            return;
        }

        FloatControl control =
                (FloatControl) clip.getControl(
                        FloatControl.Type.MASTER_GAIN
                );

        float volume = muted
                ? 0f
                : soundVolume / 100f;

        float decibels = volume <= 0f
                ? control.getMinimum()
                : (float) (20 * Math.log10(volume));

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

    /**
     * Updates the active volumes.
     */
    private void updateActiveVolumes() {

        for (Clip clip : activeClips) {

            if (clip.isOpen()) {
                try {
                    applyVolume(clip);
                } catch (IllegalStateException | IllegalArgumentException ex) {
                    LOGGER.log(Level.FINE, "Clip closed during volume update", ex);
                }
            }
        }
    }

    // MUTE

    /**
     * Sets the muted.
     *
     * @param muted muted (<code>boolean</code>)
     */
    public void setMuted(boolean muted) {

        synchronized (audioLock) {

            this.muted = muted;

            if (muted) {

                stopAll();

            } else {

                updateActiveVolumes();
            }
        }
    }

    /**
     * Reports whether muted applies.
     * Reads <code>muted</code>.
     *
     * @return whether muted applies
     */
    public boolean isMuted() {
        return muted;
    }

    // RELEASE SOUND

    /**
     * Performs the release clip operation.
     *
     * @param clip clip (<code>Clip</code>)
     */
    private void releaseClip(Clip clip) {

        if (activeClips.remove(clip)) {

            try {

                if (clip.isOpen()) {
                    clip.close();
                }

            } finally {

                availableSounds.release();
            }
        }
    }

    // STOP ALL SOUNDS

    /**
     * Stops the all.
     */
    public void stopAll() {

        synchronized (audioLock) {

            playbackVersion++;
            loopRequests.clear();

            loopingClips.clear();

            for (Clip clip : activeClips) {

                releaseClip(clip);
            }
        }
    }
    // CACHE MANAGEMENT

    /**
     * Clears the cache.
     */
    public void clearCache() {

        audioCache.clear();

        failedFiles.clear();

        lastPlayback.clear();
    }

    /**
     * Returns the cached sound count.
     * Delegates to <code>audioCache.size</code>.
     *
     * @return the cached sound count
     */
    public int getCachedSoundCount() {

        return audioCache.size();
    }

    /**
     * Returns the active sound count.
     * Delegates to <code>activeClips.size</code>.
     *
     * @return the active sound count
     */
    public int getActiveSoundCount() {

        return activeClips.size();
    }

    // APPLICATION SHUTDOWN

    /**
     * Closes the resources managed by this object.
     */
    @Override
    public void close() {

        synchronized (audioLock) {

            if (closed) {
                return;
            }

            closed = true;

            stopAll();

            // Each queued task owns a permit. Let it finish cleanup.
            executor.shutdown();

            clearCache();
        }
    }

    // INTERNAL AUDIO DATA

    /**
     * Represents the data record for audio data.
     * @param format format (<code>AudioFormat</code>)
     * @param bytes bytes (<code>byte[]</code>)
     */
    private record AudioData(
            AudioFormat format,
            byte[] bytes
    ) {
    }
}
