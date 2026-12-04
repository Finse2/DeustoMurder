
package ui.settings;

import ui.audio.AudioManager;
import ui.audio.MusicManager;

import javax.swing.SwingUtilities;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class SettingsManager {

    private static final Logger LOGGER =
            Logger.getLogger(
                    SettingsManager.class.getName()
            );

    private static final SettingsManager INSTANCE =
            new SettingsManager();

    private final GameSettings settings =
            new GameSettings();

    private final CopyOnWriteArrayList<Consumer<GameSettings>>
            listeners = new CopyOnWriteArrayList<>();

    private SettingsManager() {
    }

    // SINGLETON

    public static SettingsManager getInstance() {
        return INSTANCE;
    }

    // CURRENT SETTINGS

    public synchronized GameSettings getSettings() {

        return new GameSettings(settings);
    }

    // APPLY SETTINGS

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

    public void applyCurrentSettings() {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    this::applyCurrentSettings
            );

            return;
        }

        GameSettings current = getSettings();

        applyAudioSettings(current);

        notifyListeners(current);
    }

    // AUDIO SETTINGS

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

    public void addSettingsListener(
            Consumer<GameSettings> listener
    ) {

        Objects.requireNonNull(listener);

        listeners.addIfAbsent(listener);
    }

    public void removeSettingsListener(
            Consumer<GameSettings> listener
    ) {

        listeners.remove(listener);
    }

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

    public void resetDefaults() {

        GameSettings defaults = getSettings();

        defaults.resetDefaults();

        applySettings(defaults);
    }

    // RELOAD SAVED SETTINGS

    public void reloadSettings() {

        GameSettings loaded =
                new GameSettings();

        applySettings(loaded);
    }

    // AUDIO GETTERS

    public synchronized int getMusicVolume() {

        return settings.getMusicVolume();
    }

    public synchronized int getSoundVolume() {

        return settings.getSoundVolume();
    }

    public synchronized boolean isMuted() {

        return settings.isMuted();
    }

    // DISPLAY GETTERS

    public synchronized int getBrightness() {

        return settings.getBrightness();
    }

    public synchronized boolean isFullscreen() {

        return settings.isFullscreen();
    }

    // GAMEPLAY GETTERS

    public synchronized boolean isHighlightMoves() {

        return settings.isHighlightMoves();
    }

    public synchronized boolean isMovementAnimations() {

        return settings.isMovementAnimations();
    }

    // NETWORK GETTERS

    public synchronized String getPlayerName() {

        return settings.getPlayerName();
    }

    public synchronized String getServerAddress() {

        return settings.getServerAddress();
    }

    public synchronized int getServerPort() {

        return settings.getServerPort();
    }
}
