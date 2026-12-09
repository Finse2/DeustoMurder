
package ui.settings;

import java.util.prefs.Preferences;
import java.util.prefs.BackingStoreException;

/**
 * Represents the game settings.
 */
public final class GameSettings {

    /** Prefs stored as <code>Preferences</code>. */
    private static final Preferences PREFS =
            Preferences.userNodeForPackage(GameSettings.class);

    // DEFAULT VALUES

    /** Default music volume stored as <code>int</code>. */
    private static final int DEFAULT_MUSIC_VOLUME = 65;
    /** Default sound volume stored as <code>int</code>. */
    private static final int DEFAULT_SOUND_VOLUME = 80;
    /** Default brightness stored as <code>int</code>. */
    private static final int DEFAULT_BRIGHTNESS = 100;

    /** Default muted stored as <code>boolean</code>. */
    private static final boolean DEFAULT_MUTED = false;
    /** Default fullscreen stored as <code>boolean</code>. */
    private static final boolean DEFAULT_FULLSCREEN = false;
    /** Default highlight moves stored as <code>boolean</code>. */
    private static final boolean DEFAULT_HIGHLIGHT_MOVES = true;
    /** Default movement animations stored as <code>boolean</code>. */
    private static final boolean DEFAULT_MOVEMENT_ANIMATIONS = true;

    /** Default player name stored as <code>String</code>. */
    private static final String DEFAULT_PLAYER_NAME = "";
    /** Default server address stored as <code>String</code>. */
    private static final String DEFAULT_SERVER_ADDRESS = "127.0.0.1";
    /** Default server port stored as <code>int</code>. */
    private static final int DEFAULT_SERVER_PORT = 5000;

    // AUDIO SETTINGS

    /** Music volume stored as <code>int</code>. */
    private int musicVolume;
    /** Sound volume stored as <code>int</code>. */
    private int soundVolume;
    /** Muted stored as <code>boolean</code>. */
    private boolean muted;

    // DISPLAY SETTINGS

    /** Brightness stored as <code>int</code>. */
    private int brightness;
    private int renderFps;
    /** Fullscreen stored as <code>boolean</code>. */
    private boolean fullscreen;

    // GAMEPLAY SETTINGS

    /** Highlight moves stored as <code>boolean</code>. */
    private boolean highlightMoves;
    /** Movement animations stored as <code>boolean</code>. */
    private boolean movementAnimations;

    // NETWORK SETTINGS

    /** Player name stored as <code>String</code>. */
    private String playerName;
    /** Server address stored as <code>String</code>. */
    private String serverAddress;
    /** Server port stored as <code>int</code>. */
    private int serverPort;

    // CONSTRUCTOR

    /**
     * Creates a new <code>GameSettings</code>.
     */
    public GameSettings() {

        resetDefaults();

        load();
    }

    /**
     * Creates a new <code>GameSettings</code>.
     * Delegates to <code>copyFrom</code>.
     *
     * @param other other (<code>GameSettings</code>)
     */
    public GameSettings(GameSettings other) {

        copyFrom(other);
    }

    /**
     * Copies the from.
     *
     * @param other other (<code>GameSettings</code>)
     */
    public void copyFrom(GameSettings other) {

        setMusicVolume(other.getMusicVolume());
        setSoundVolume(other.getSoundVolume());
        setMuted(other.isMuted());

        setBrightness(other.getBrightness());
        setFullscreen(other.isFullscreen());
        setRenderFps(other.getRenderFps());

        setHighlightMoves(other.isHighlightMoves());
        setMovementAnimations(other.isMovementAnimations());

        setPlayerName(other.getPlayerName());
        setServerAddress(other.getServerAddress());
        setServerPort(other.getServerPort());
    }

    // AUDIO GETTERS AND SETTERS

    /**
     * Returns the music volume.
     * Reads <code>musicVolume</code>.
     *
     * @return the music volume
     */
    public int getMusicVolume() {
        return musicVolume;
    }

    /**
     * Sets the music volume.
     * Updates <code>this.musicVolume</code>.
     *
     * @param musicVolume music volume (<code>int</code>)
     */
    public void setMusicVolume(int musicVolume) {

        this.musicVolume = clamp(
                musicVolume, 0, 100
        );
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
     * Sets the sound volume.
     * Updates <code>this.soundVolume</code>.
     *
     * @param soundVolume sound volume (<code>int</code>)
     */
    public void setSoundVolume(int soundVolume) {

        this.soundVolume = clamp(
                soundVolume, 0, 100
        );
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

    /**
     * Sets the muted.
     * Updates <code>this.muted</code>.
     *
     * @param muted muted (<code>boolean</code>)
     */
    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    // DISPLAY GETTERS AND SETTERS

    /**
     * Returns the brightness.
     * Reads <code>brightness</code>.
     *
     * @return the brightness
     */
    public int getBrightness() {
        return brightness;
    }

    /**
     * Sets the brightness.
     * Updates <code>this.brightness</code>.
     *
     * @param brightness brightness (<code>int</code>)
     */
    public void setBrightness(int brightness) {

        this.brightness = clamp(
                brightness, 20, 100
        );
    }

    /**
     * Reports whether fullscreen applies.
     * Reads <code>fullscreen</code>.
     *
     * @return whether fullscreen applies
     */
    public boolean isFullscreen() {
        return fullscreen;
    }

    /**
     * Sets the fullscreen.
     * Updates <code>this.fullscreen</code>.
     *
     * @param fullscreen fullscreen (<code>boolean</code>)
     */
    public void setFullscreen(boolean fullscreen) {
        this.fullscreen = fullscreen;
    }

    /** Local animation refresh target, not a gameplay tick rate. */
    public int getRenderFps() { return renderFps; }

    public void setRenderFps(int value) {
        renderFps = AnimationFrameRate.normalize(value);
    }

    // GAMEPLAY GETTERS AND SETTERS

    /**
     * Reports whether highlight moves applies.
     * Reads <code>highlightMoves</code>.
     *
     * @return whether highlight moves applies
     */
    public boolean isHighlightMoves() {
        return highlightMoves;
    }

    /**
     * Sets the highlight moves.
     * Updates <code>this.highlightMoves</code>.
     *
     * @param highlightMoves highlight moves (<code>boolean</code>)
     */
    public void setHighlightMoves(boolean highlightMoves) {

        this.highlightMoves = highlightMoves;
    }

    /**
     * Reports whether movement animations applies.
     * Reads <code>movementAnimations</code>.
     *
     * @return whether movement animations applies
     */
    public boolean isMovementAnimations() {
        return movementAnimations;
    }

    /**
     * Sets the movement animations.
     * Updates <code>this.movementAnimations</code>.
     *
     * @param movementAnimations movement animations (<code>boolean</code>)
     */
    public void setMovementAnimations(
            boolean movementAnimations
    ) {

        this.movementAnimations = movementAnimations;
    }

    // NETWORK GETTERS AND SETTERS

    /**
     * Returns the player name.
     * Reads <code>playerName</code>.
     *
     * @return the player name
     */
    public String getPlayerName() {
        return playerName;
    }

    /**
     * Sets the player name.
     * Updates <code>this.playerName</code>.
     *
     * @param playerName player name (<code>String</code>)
     */
    public void setPlayerName(String playerName) {

        this.playerName = playerName == null
                ? ""
                : playerName.trim();
    }

    /**
     * Returns the server address.
     * Reads <code>serverAddress</code>.
     *
     * @return the server address
     */
    public String getServerAddress() {
        return serverAddress;
    }

    /**
     * Sets the server address.
     * Updates <code>this.serverAddress</code>.
     *
     * @param serverAddress server address (<code>String</code>)
     */
    public void setServerAddress(String serverAddress) {

        this.serverAddress =
                serverAddress == null || serverAddress.isBlank()
                        ? DEFAULT_SERVER_ADDRESS
                        : serverAddress.trim();
    }

    /**
     * Returns the server port.
     * Reads <code>serverPort</code>.
     *
     * @return the server port
     */
    public int getServerPort() {
        return serverPort;
    }

    /**
     * Sets the server port.
     *
     * @param serverPort server port (<code>int</code>)
     */
    public void setServerPort(int serverPort) {

        if (serverPort < 1 || serverPort > 65535) {

            throw new IllegalArgumentException(
                    "Server port must be between 1 and 65535"
            );
        }

        this.serverPort = serverPort;
    }

    // LOAD SAVED SETTINGS

    /**
     * Loads the value or state handled by this method.
     */
    public void load() {
        setRenderFps(PREFS.getInt("renderFps",
                Integer.getInteger("deusto.game.renderFps", AnimationFrameRate.DEFAULT_FPS)));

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

    /**
     * Saves the value or state handled by this method.
     */
    public void save() {
        PREFS.putInt("renderFps", renderFps);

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

    /**
     * Resets the defaults.
     */
    public void resetDefaults() {

        musicVolume = DEFAULT_MUSIC_VOLUME;
        soundVolume = DEFAULT_SOUND_VOLUME;
        muted = DEFAULT_MUTED;

        brightness = DEFAULT_BRIGHTNESS;
        renderFps = AnimationFrameRate.DEFAULT_FPS;
        fullscreen = DEFAULT_FULLSCREEN;

        highlightMoves = DEFAULT_HIGHLIGHT_MOVES;
        movementAnimations = DEFAULT_MOVEMENT_ANIMATIONS;

        playerName = DEFAULT_PLAYER_NAME;
        serverAddress = DEFAULT_SERVER_ADDRESS;
        serverPort = DEFAULT_SERVER_PORT;
    }

    // EFFECTIVE AUDIO VOLUME

    /**
     * Returns the effective music volume.
     *
     * @return the effective music volume
     */
    public int getEffectiveMusicVolume() {

        return muted ? 0 : musicVolume;
    }

    /**
     * Returns the effective sound volume.
     *
     * @return the effective sound volume
     */
    public int getEffectiveSoundVolume() {

        return muted ? 0 : soundVolume;
    }

    // AUXILIARY METHODS

    /**
     * Returns the result of the clamp operation.
     * Delegates to <code>Math.max</code>.
     *
     * @param value value (<code>int</code>)
     * @param minimum minimum (<code>int</code>)
     * @param maximum maximum (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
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
