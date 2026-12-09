package game.dice;

import game.core.Game;
import game.core.GameConfig;

/**
 * Represents the dice.
 */
public class Dice {

    // IMPLEMENTACIONES:

    /*
    Generar resultado de una tirada
    Simular dos dados
    Devolver el resultado de cada dado
    Calcular la suma de los resultados
    Permitir consultar el resultado de la última tirada
    Respetar el rango de valores permitido para cada dado
     */

    /** Randomizer stored as <code>GameRandomizer</code>. */
    private final GameRandomizer randomizer;

    /** Last roll stored as <code>int</code>. */
    private int lastRoll;

    /** First die stored as <code>int</code>. */
    private int firstDie;
    /** Second die stored as <code>int</code>. */
    private int secondDie;

    /**
     * Creates a new <code>Dice</code>.
     */
    public Dice () {
        this(new GameRandomizer());
    }

    /**
     * Creates a new <code>Dice</code>.
     *
     * @param randomizer randomizer (<code>GameRandomizer</code>)
     */
    public Dice (GameRandomizer randomizer) {

        if (randomizer == null) {
            throw new IllegalArgumentException("Randomizer cannot be null");
        }

        this.randomizer = randomizer;
    }

    // LANZAR LOS DOS DADOS

    /**
     * Rolls the value or state handled by this method.
     *
     * @return the resulting <code>int</code> value
     */
    public int roll() {
        firstDie = randomizer.nextInt(GameConfig.DICE_MIN, GameConfig.DICE_MAX);
        secondDie =  randomizer.nextInt(GameConfig.DICE_MIN, GameConfig.DICE_MAX);

        lastRoll = firstDie + secondDie;

        return lastRoll;
    }

    /**
     * Returns the result of the force total operation.
     *
     * @param total total (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    public int forceTotal(int total) {
        if (total < 2 || total > 12) throw new IllegalArgumentException("Dice total must be 2-12.");
        firstDie = Math.min(6, total - 1);
        secondDie = total - firstDie;
        lastRoll = total;
        return total;
    }

    /**
     * Returns the first die.
     * Reads <code>firstDie</code>.
     *
     * @return the first die
     */
    public int getFirstDie () {
        return firstDie;
    }

    /**
     * Returns the second die.
     * Reads <code>secondDie</code>.
     *
     * @return the second die
     */
    public int getSecondDie () {
        return secondDie;
    }

    /**
     * Returns the last roll.
     * Reads <code>lastRoll</code>.
     *
     * @return the last roll
     */
    public int getLastRoll () {
        return lastRoll;
    }
}
