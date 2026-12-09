
package ui.settings;

import ui.audio.AudioManager;
import ui.audio.MusicManager;

import javax.swing.SwingUtilities;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Represents the settings manager.
 */
public final class SettingsManager {

    /** Logger stored as <code>Logger</code>. */
    private static final Logger LOGGER =
            Logger.getLogger(
                    SettingsManager.class.getName()
            );

    /** Instance stored as <code>SettingsManager</code>. */
    private static final SettingsManager INSTANCE =
            new SettingsManager();

    /** Settings stored as <code>GameSettings</code>. */
    private final GameSettings settings =
            new GameSettings();

    /** Listeners stored as <code>CopyOnWriteArrayList&lt;Consumer&lt;GameSettings&gt;&gt;</code>. */
    private final CopyOnWriteArrayList<Consumer<GameSettings>>
            listeners = new CopyOnWriteArrayList<>();

    /**
     * Creates a new <code>SettingsManager</code>.
     */
    private SettingsManager() {
    }

    // SINGLETON

    /**
     * Returns the instance.
     * Reads <code>INSTANCE</code>.
     *
     * @return the instance
     */
    public static SettingsManager getInstance() {
        return INSTANCE;
    }

    // CURRENT SETTINGS

    /**
     * Returns the settings.
     * Execution is synchronized on the method's monitor.
     *
     * @return the settings
     */
    public synchronized GameSettings getSettings() {

        return new GameSettings(settings);
    }

    // APPLY SETTINGS

    /**
     * Applies the settings.
     *
     * @param newSettings new settings (<code>GameSettings</code>)
     */
    public void applySettings(GameSettings newSettings) {

        Objects.requireNonNull(
                newSettings,
                "Game settings cannot be null"
        );

        GameSettings snapshot =
                new GameSettings(newSettings);

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> applySettings(snapshot)
            );

            return;
        }

        synchronized (this) {

            settings.copyFrom(snapshot);

            settings.save();
        }

        applyCurrentSettings();
    }

    // APPLY CURRENT SETTINGS

    /**
     * Applies the current settings.
     */
    public void applyCurrentSettings() {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    this::applyCurrentSettings
            );

            return;
        }

        GameSettings current = getSettings();

        AnimationFrameRate.apply(current.getRenderFps());
        applyAudioSettings(current);

        notifyListeners(current);
    }

    // AUDIO SETTINGS

    /**
     * Applies the audio settings.
     *
     * @param current current (<code>GameSettings</code>)
     */
    private void applyAudioSettings(
            GameSettings current
    ) {

        AudioManager audio =
                AudioManager.getInstance();

        MusicManager music =
                MusicManager.getInstance();

        if (current.isMuted()) {

            audio.setMuted(true);

            music.setMuted(true);
        }

        audio.setSoundVolume(
                current.getSoundVolume()
        );

        music.setVolume(
                current.getMusicVolume()
        );

        if (!current.isMuted()) {

            audio.setMuted(false);

            music.setMuted(false);
        }
    }

    // SETTINGS LISTENERS

    /**
     * Adds the settings listener.
     *
     * @param listener listener to use for notifications
     */
    public void addSettingsListener(
            Consumer<GameSettings> listener
    ) {

        Objects.requireNonNull(listener);

        listeners.addIfAbsent(listener);
    }

    /**
     * Removes the settings listener.
     * Delegates to <code>listeners.remove</code>.
     *
     * @param listener listener to use for notifications
     */
    public void removeSettingsListener(
            Consumer<GameSettings> listener
    ) {

        listeners.remove(listener);
    }

    /**
     * Notifies the listeners.
     *
     * @param current current (<code>GameSettings</code>)
     */
    private void notifyListeners(
            GameSettings current
    ) {

        for (Consumer<GameSettings> listener
                : listeners) {

            try {

                listener.accept(
                        new GameSettings(current)
                );

            } catch (RuntimeException exception) {

                LOGGER.log(
                        Level.WARNING,
                        "Unable to apply settings listener",
                        exception
                );
            }
        }
    }

    // RESTORE DEFAULT SETTINGS

    /**
     * Resets the defaults.
     */
    public void resetDefaults() {

        GameSettings defaults = getSettings();

        defaults.resetDefaults();

        applySettings(defaults);
    }

    // RELOAD SAVED SETTINGS

    /**
     * Performs the reload settings operation.
     */
    public void reloadSettings() {

        GameSettings loaded =
                new GameSettings();

        applySettings(loaded);
    }

    // AUDIO GETTERS

    /**
     * Returns the music volume.
     * Delegates to <code>settings.getMusicVolume</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the music volume
     */
    public synchronized int getMusicVolume() {

        return settings.getMusicVolume();
    }

    /**
     * Returns the sound volume.
     * Delegates to <code>settings.getSoundVolume</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the sound volume
     */
    public synchronized int getSoundVolume() {

        return settings.getSoundVolume();
    }

    /**
     * Reports whether muted applies.
     * Delegates to <code>settings.isMuted</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether muted applies
     */
    public synchronized boolean isMuted() {

        return settings.isMuted();
    }

    // DISPLAY GETTERS

    /**
     * Returns the brightness.
     * Delegates to <code>settings.getBrightness</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the brightness
     */
    public synchronized int getBrightness() {

        return settings.getBrightness();
    }

    /**
     * Reports whether fullscreen applies.
     * Delegates to <code>settings.isFullscreen</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether fullscreen applies
     */
    public synchronized boolean isFullscreen() {

        return settings.isFullscreen();
    }

    // GAMEPLAY GETTERS

    /**
     * Reports whether highlight moves applies.
     * Delegates to <code>settings.isHighlightMoves</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether highlight moves applies
     */
    public synchronized boolean isHighlightMoves() {

        return settings.isHighlightMoves();
    }

    /**
     * Reports whether movement animations applies.
     * Delegates to <code>settings.isMovementAnimations</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether movement animations applies
     */
    public synchronized boolean isMovementAnimations() {

        return settings.isMovementAnimations();
    }

    // NETWORK GETTERS

    /**
     * Returns the player name.
     * Delegates to <code>settings.getPlayerName</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the player name
     */
    public synchronized String getPlayerName() {

        return settings.getPlayerName();
    }

    /**
     * Returns the server address.
     * Delegates to <code>settings.getServerAddress</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the server address
     */
    public synchronized String getServerAddress() {

        return settings.getServerAddress();
    }

    /**
     * Returns the server port.
     * Delegates to <code>settings.getServerPort</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the server port
     */
    public synchronized int getServerPort() {

        return settings.getServerPort();
    }
}
