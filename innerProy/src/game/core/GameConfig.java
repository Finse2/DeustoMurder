
package game.core;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;

/**
 * Represents the game config.
 */
public final class GameConfig {

    /** Min players stored as <code>int</code>. */
    public static final int MIN_PLAYERS = 2;
    /** Max players stored as <code>int</code>. */
    public static final int MAX_PLAYERS = 6;
    /** Cards per player stored as <code>int</code>. */
    public static final int CARDS_PER_PLAYER = 4;
    /** Dice min stored as <code>int</code>. */
    public static final int DICE_MIN = 1;
    /** Dice max stored as <code>int</code>. */
    public static final int DICE_MAX = 6;
    /** Number of dices stored as <code>int</code>. */
    public static final int NUMBER_OF_DICES = 2;


    /** Actor names stored as <code>List&lt;String&gt;</code>. */
    public static final List<String> ACTOR_NAMES = List.of(
            "Garaizar",
            "Luka",
            "David",
            "Andrada",
            "Antal",
            "Bringas"
    );

    /** Player colors stored as <code>List&lt;Color&gt;</code>. */
    public static final List<Color> PLAYER_COLORS = List.of(
            Color.PINK,
            Color.MAGENTA,
            Color.BLUE,
            Color.RED,
            Color.GREEN,
            Color.YELLOW
    );

    /** Weapon names stored as <code>List&lt;String&gt;</code>. */
    public static final List<String> WEAPON_NAMES = List.of(
            "Machete",
            "Tiza",
            "Teclado",
            "Cable",
            "Silla",
            "Destornillador"
    );

    /**
     * Creates a new <code>GameConfig</code>.
     */
    private GameConfig() {
    }
}
