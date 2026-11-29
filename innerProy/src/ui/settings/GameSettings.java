
package ui.settings;

import java.util.prefs.Preferences;
import java.util.prefs.BackingStoreException;

public final class GameSettings {

    private static final Preferences PREFS =
            Preferences.userNodeForPackage(GameSettings.class);

    // DEFAULT VALUES

    private static final int DEFAULT_MUSIC_VOLUME = 65;
    private static final int DEFAULT_SOUND_VOLUME = 80;
    private static final int DEFAULT_BRIGHTNESS = 100;

    private static final boolean DEFAULT_MUTED = false;
    private static final boolean DEFAULT_FULLSCREEN = false;
    private static final boolean DEFAULT_HIGHLIGHT_MOVES = true;
    private static final boolean DEFAULT_MOVEMENT_ANIMATIONS = true;

    private static final String DEFAULT_PLAYER_NAME = "";
    private static final String DEFAULT_SERVER_ADDRESS = "127.0.0.1";
    private static final int DEFAULT_SERVER_PORT = 5000;

    // AUDIO SETTINGS

    private int musicVolume;
    private int soundVolume;
    private boolean muted;

    // DISPLAY SETTINGS

    private int brightness;
    private boolean fullscreen;

    // GAMEPLAY SETTINGS

    private boolean highlightMoves;
    private boolean movementAnimations;

    // NETWORK SETTINGS

    private String playerName;
    private String serverAddress;
    private int serverPort;

    // CONSTRUCTOR

    public GameSettings() {

        resetDefaults();

        load();
    }

    public GameSettings(GameSettings other) {

        copyFrom(other);
    }

    public void copyFrom(GameSettings other) {

        setMusicVolume(other.getMusicVolume());
        setSoundVolume(other.getSoundVolume());
        setMuted(other.isMuted());

        setBrightness(other.getBrightness());
        setFullscreen(other.isFullscreen());

        setHighlightMoves(other.isHighlightMoves());
        setMovementAnimations(other.isMovementAnimations());

        setPlayerName(other.getPlayerName());
        setServerAddress(other.getServerAddress());
        setServerPort(other.getServerPort());
    }

    // AUDIO GETTERS AND SETTERS

    public int getMusicVolume() {
        return musicVolume;
    }

    public void setMusicVolume(int musicVolume) {

        this.musicVolume = clamp(
                musicVolume, 0, 100
        );
    }

    public int getSoundVolume() {
        return soundVolume;
    }

    public void setSoundVolume(int soundVolume) {

        this.soundVolume = clamp(
                soundVolume, 0, 100
        );
    }

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    // DISPLAY GETTERS AND SETTERS

    public int getBrightness() {
        return brightness;
    }

    public void setBrightness(int brightness) {

        this.brightness = clamp(
                brightness, 20, 100
        );
    }

    public boolean isFullscreen() {
        return fullscreen;
    }

    public void setFullscreen(boolean fullscreen) {
        this.fullscreen = fullscreen;
    }

    // GAMEPLAY GETTERS AND SETTERS

    public boolean isHighlightMoves() {
        return highlightMoves;
    }

    public void setHighlightMoves(boolean highlightMoves) {

        this.highlightMoves = highlightMoves;
    }

    public boolean isMovementAnimations() {
        return movementAnimations;
    }

    public void setMovementAnimations(
            boolean movementAnimations
    ) {

        this.movementAnimations = movementAnimations;
    }

    // NETWORK GETTERS AND SETTERS

    public String getPlayerName() {
        return playerName;
    }

    public void setPlayerName(String playerName) {

        this.playerName = playerName == null
                ? ""
                : playerName.trim();
    }

    public String getServerAddress() {
        return serverAddress;
    }

    public void setServerAddress(String serverAddress) {

        this.serverAddress =
                serverAddress == null || serverAddress.isBlank()
                        ? DEFAULT_SERVER_ADDRESS
                        : serverAddress.trim();
    }

    public int getServerPort() {
        return serverPort;
    }

    public void setServerPort(int serverPort) {

        if (serverPort < 1 || serverPort > 65535) {

            throw new IllegalArgumentException(
                    "Server port must be between 1 and 65535"
            );
        }

        this.serverPort = serverPort;
    }

    // LOAD SAVED SETTINGS

    public void load() {

        setMusicVolume(
                PREFS.getInt(
                        "musicVolume",
                        DEFAULT_MUSIC_VOLUME
                )
        );

        setSoundVolume(
                PREFS.getInt(
                        "soundVolume",
                        DEFAULT_SOUND_VOLUME
                )
        );

        setMuted(
                PREFS.getBoolean(
                        "muted",
                        DEFAULT_MUTED
                )
        );

        setBrightness(
                PREFS.getInt(
                        "brightness",
                        DEFAULT_BRIGHTNESS
                )
        );

        setFullscreen(
                PREFS.getBoolean(
                        "fullscreen",
                        DEFAULT_FULLSCREEN
                )
        );

        setHighlightMoves(
                PREFS.getBoolean(
                        "highlightMoves",
                        DEFAULT_HIGHLIGHT_MOVES
                )
        );

        setMovementAnimations(
                PREFS.getBoolean(
                        "movementAnimations",
                        DEFAULT_MOVEMENT_ANIMATIONS
                )
        );

        setPlayerName(
                PREFS.get(
                        "playerName",
                        DEFAULT_PLAYER_NAME
                )
        );

        setServerAddress(
                PREFS.get(
                        "serverAddress",
                        DEFAULT_SERVER_ADDRESS
                )
        );

        int savedPort = PREFS.getInt(
                "serverPort",
                DEFAULT_SERVER_PORT
        );

        setServerPort(
                savedPort >= 1 && savedPort <= 65535
                        ? savedPort
                        : DEFAULT_SERVER_PORT
        );
    }

    // SAVE SETTINGS

    public void save() {

        PREFS.putInt(
                "musicVolume", musicVolume
        );

        PREFS.putInt(
                "soundVolume", soundVolume
        );

        PREFS.putBoolean(
                "muted", muted
        );

        PREFS.putInt(
                "brightness", brightness
        );

        PREFS.putBoolean(
                "fullscreen", fullscreen
        );

        PREFS.putBoolean(
                "highlightMoves", highlightMoves
        );

        PREFS.putBoolean(
                "movementAnimations", movementAnimations
        );

        PREFS.put(
                "playerName", playerName
        );

        PREFS.put(
                "serverAddress", serverAddress
        );

        PREFS.putInt(
                "serverPort", serverPort
        );

        try {

            PREFS.flush();

        } catch (BackingStoreException e) {

            System.err.println(
                    "[SETTINGS] Unable to save preferences."
            );

            e.printStackTrace();
        }
    }

    // RESTORE DEFAULT SETTINGS

    public void resetDefaults() {

        musicVolume = DEFAULT_MUSIC_VOLUME;
        soundVolume = DEFAULT_SOUND_VOLUME;
        muted = DEFAULT_MUTED;

        brightness = DEFAULT_BRIGHTNESS;
        fullscreen = DEFAULT_FULLSCREEN;

        highlightMoves = DEFAULT_HIGHLIGHT_MOVES;
        movementAnimations = DEFAULT_MOVEMENT_ANIMATIONS;

        playerName = DEFAULT_PLAYER_NAME;
        serverAddress = DEFAULT_SERVER_ADDRESS;
        serverPort = DEFAULT_SERVER_PORT;
    }

    // EFFECTIVE AUDIO VOLUME

    public int getEffectiveMusicVolume() {

        return muted ? 0 : musicVolume;
    }

    public int getEffectiveSoundVolume() {

        return muted ? 0 : soundVolume;
    }

    // AUXILIARY METHODS

    private static int clamp(
            int value,
            int minimum,
            int maximum
    ) {

        return Math.max(
                minimum,
                Math.min(maximum, value)
        );
    }
}
