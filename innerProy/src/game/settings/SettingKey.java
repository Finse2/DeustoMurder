
package game.settings;

import java.util.Objects;

/**
 * Enumerates the supported setting key.
 */
public enum SettingKey {

    // AUDIO

    /** Enumeration value for master volume. */
    MASTER_VOLUME(
            "audio.master_volume",
            Type.INTEGER,
            "100",
            0,
            100
    ),

    /** Enumeration value for music volume. */
    MUSIC_VOLUME(
            "audio.music_volume",
            Type.INTEGER,
            "60",
            0,
            100
    ),

    /** Enumeration value for sound effects volume. */
    SOUND_EFFECTS_VOLUME(
            "audio.sfx_volume",
            Type.INTEGER,
            "80",
            0,
            100
    ),

    /** Enumeration value for mute audio. */
    MUTE_AUDIO(
            "audio.muted",
            Type.BOOLEAN,
            "false"
    ),

    // GRAPHICS

    /** Enumeration value for fullscreen. */
    FULLSCREEN(
            "graphics.fullscreen",
            Type.BOOLEAN,
            "false"
    ),

    /** Enumeration value for animations enabled. */
    ANIMATIONS_ENABLED(
            "graphics.animations",
            Type.BOOLEAN,
            "true"
    ),

    /** Enumeration value for window width. */
    WINDOW_WIDTH(
            "graphics.window_width",
            Type.INTEGER,
            "1280",
            640,
            7680
    ),

    /** Enumeration value for window height. */
    WINDOW_HEIGHT(
            "graphics.window_height",
            Type.INTEGER,
            "720",
            480,
            4320
    ),

    // INTERFACE

    /** Enumeration value for language. */
    LANGUAGE(
            "interface.language",
            Type.STRING,
            "en"
    ),

    /** Enumeration value for theme. */
    THEME(
            "interface.theme",
            Type.STRING,
            "noir"
    ),

    /** Enumeration value for achievement notifications. */
    ACHIEVEMENT_NOTIFICATIONS(
            "interface.achievement_notifications",
            Type.BOOLEAN,
            "true"
    ),

    /** Enumeration value for game notifications. */
    GAME_NOTIFICATIONS(
            "interface.game_notifications",
            Type.BOOLEAN,
            "true"
    ),

    /** Enumeration value for UI scale. */
    UI_SCALE(
            "interface.scale",
            Type.DOUBLE,
            "1.0",
            0.75,
            2.0
    ),

    // NETWORKING

    /** Enumeration value for preferred port. */
    PREFERRED_PORT(
            "network.preferred_port",
            Type.INTEGER,
            "5000",
            1024,
            65535
    ),

    /** Enumeration value for last server address. */
    LAST_SERVER_ADDRESS(
            "network.last_server_address",
            Type.STRING,
            ""
    ),

    /** Enumeration value for last server port. */
    LAST_SERVER_PORT(
            "network.last_server_port",
            Type.INTEGER,
            "5000",
            1,
            65535
    ),

    // GAMEPLAY

    /** Enumeration value for confirm accusations. */
    CONFIRM_ACCUSATIONS(
            "gameplay.confirm_accusations",
            Type.BOOLEAN,
            "true"
    ),

    /** Enumeration value for show hints. */
    SHOW_HINTS(
            "gameplay.show_hints",
            Type.BOOLEAN,
            "true"
    ),

    // ACCESSIBILITY

    /** Enumeration value for reduced motion. */
    REDUCED_MOTION(
            "accessibility.reduced_motion",
            Type.BOOLEAN,
            "false"
    ),

    /** Enumeration value for high contrast. */
    HIGH_CONTRAST(
            "accessibility.high_contrast",
            Type.BOOLEAN,
            "false"
    ),
    /** Enumeration value for brightness. */
    BRIGHTNESS(
            "graphics.brightness",
            Type.INTEGER,
            "100",
            0,
            100
    ),

    /** Enumeration value for highlight possible moves. */
    HIGHLIGHT_POSSIBLE_MOVES(
            "gameplay.highlight_possible_moves",
            Type.BOOLEAN,
            "true"
    ),

    /** Enumeration value for default server address. */
    DEFAULT_SERVER_ADDRESS(
            "network.default_server_address",
            Type.STRING,
            "127.0.0.1"
    ),

    /** Enumeration value for default server port. */
    DEFAULT_SERVER_PORT(
            "network.default_server_port",
            Type.INTEGER,
            "5000",
            1,
            65535
    )
    ;



    // SETTING TYPES

    /**
     * Enumerates the supported type.
     */
    public enum Type {

        /** Enumeration value for string. */
        STRING,
        /** Enumeration value for integer. */
        INTEGER,
        /** Enumeration value for boolean. */
        BOOLEAN,
        /** Enumeration value for double. */
        DOUBLE
    }

    // FIELDS

    /** Key stored as <code>String</code>. */
    private final String key;

    /** Type stored as <code>Type</code>. */
    private final Type type;

    /** Default value stored as <code>String</code>. */
    private final String defaultValue;

    /** Minimum stored as <code>Double</code>. */
    private final Double minimum;

    /** Maximum stored as <code>Double</code>. */
    private final Double maximum;

    // CONSTRUCTORS

    /**
     * Creates a new <code>SettingKey</code>.
     *
     * @param key key (<code>String</code>)
     * @param type type (<code>Type</code>)
     * @param defaultValue default value (<code>String</code>)
     */
    SettingKey(
            String key,
            Type type,
            String defaultValue
    ) {

        this.key = key;

        this.type = type;

        this.defaultValue = defaultValue;

        this.minimum = null;

        this.maximum = null;
    }

    /**
     * Creates a new <code>SettingKey</code>.
     *
     * @param key key (<code>String</code>)
     * @param type type (<code>Type</code>)
     * @param defaultValue default value (<code>String</code>)
     * @param minimum minimum (<code>double</code>)
     * @param maximum maximum (<code>double</code>)
     */
    SettingKey(
            String key,
            Type type,
            String defaultValue,
            double minimum,
            double maximum
    ) {

        this.key = key;

        this.type = type;

        this.defaultValue = defaultValue;

        this.minimum = minimum;

        this.maximum = maximum;
    }

    // GETTERS

    /**
     * Returns the key.
     * Reads <code>key</code>.
     *
     * @return the key
     */
    public String getKey() {
        return key;
    }

    /**
     * Returns the type.
     * Reads <code>type</code>.
     *
     * @return the type
     */
    public Type getType() {
        return type;
    }

    /**
     * Returns the default value.
     * Reads <code>defaultValue</code>.
     *
     * @return the default value
     */
    public String getDefaultValue() {
        return defaultValue;
    }

    /**
     * Returns the minimum.
     * Reads <code>minimum</code>.
     *
     * @return the minimum
     */
    public Double getMinimum() {
        return minimum;
    }

    /**
     * Returns the maximum.
     * Reads <code>maximum</code>.
     *
     * @return the maximum
     */
    public Double getMaximum() {
        return maximum;
    }

    // VALIDATION

    /**
     * Validates the value or state handled by this method.
     *
     * @param value value (<code>String</code>)
     */
    public void validate(String value) {

        Objects.requireNonNull(value);

        switch (type) {

            case STRING -> {

                if (value.length() > 4096) {

                    throw new IllegalArgumentException(
                            key + " value is too long."
                    );
                }
            }

            case BOOLEAN -> {

                if (!value.equals("true")
                        && !value.equals("false")) {

                    throw new IllegalArgumentException(
                            key + " requires a boolean."
                    );
                }
            }

            case INTEGER -> {

                try {

                    validateRange(
                            Integer.parseInt(value)
                    );

                } catch (NumberFormatException e) {

                    throw new IllegalArgumentException(
                            key + " requires an integer.",
                            e
                    );
                }
            }

            case DOUBLE -> {

                try {

                    validateRange(
                            Double.parseDouble(value)
                    );

                } catch (NumberFormatException e) {

                    throw new IllegalArgumentException(
                            key + " requires a number.",
                            e
                    );
                }
            }
        }
    }

    /**
     * Validates the range.
     *
     * @param value value (<code>double</code>)
     */
    private void validateRange(double value) {

        if (!Double.isFinite(value)) {

            throw new IllegalArgumentException(
                    key + " requires a finite number."
            );
        }

        if (minimum != null && value < minimum) {

            throw new IllegalArgumentException(
                    key + " must be at least "
                            + minimum
            );
        }

        if (maximum != null && value > maximum) {

            throw new IllegalArgumentException(
                    key + " must not exceed "
                            + maximum
            );
        }
    }
}
