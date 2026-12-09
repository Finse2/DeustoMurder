package game.dice;

import game.core.Game;

import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Represents the game randomizer.
 */
public class GameRandomizer {

    // IMPLEMENTACIONES

    /*
    Generar índices aleatorios para seleccionar elementos
    Seleccionar una carta de cada para la solución secreta
    Barajar una baraja de cartas
    Generar resultados aleatorios reproducibles durante las pruebas
    Permitir usar una seed para repetir una secuencia aleatoria
    Proporcionar una fuente de aleatoriedad compartida a otros componentes
     */

    /** Random stored as <code>Random</code>. */
    private final Random random;

    /**
     * Creates a new <code>GameRandomizer</code>.
     * Updates <code>this.random</code>.
     */
    public GameRandomizer() {
        this.random = new Random();
    }

    /**
     * Creates a new <code>GameRandomizer</code>.
     * Updates <code>this.random</code>.
     *
     * @param seed seed (<code>long</code>)
     */
    public GameRandomizer (long seed) {
        this.random = new Random(seed);
    }

    // GENERAR UN NÚMERO RANDOM

    /**
     * Returns the result of the next int operation.
     *
     * @param min min (<code>int</code>)
     * @param max max (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    public int nextInt(int min, int max) {
        if (min > max) {
            throw new IllegalArgumentException("Minimum cannot be greater than maximum");
        }

        return random.nextInt(max - min + 1) + min;
    }

    //SLECCIONAR UN NÚMERO RANDOM

    /**
     * Selects the random.
     *
     * @param <T> type parameter used by this method
     * @param elements elements (<code>List&lt;T&gt;</code>)
     * @return the resulting <code>T</code> value
     */
    public <T> T selectRandom (List<T> elements) {
        if (elements == null || elements.isEmpty()) {
            throw new IllegalArgumentException("Elements cannot be null or empty");
        }

        int index = random.nextInt(elements.size());

        return elements.get(index);
    }

    //BARAJAR UNA LISTA

    /**
     * Performs the shuffle operation.
     *
     * @param <T> type parameter used by this method
     * @param elements elements (<code>List&lt;T&gt;</code>)
     */
    public <T> void shuffle (List <T> elements) {

        if (elements == null || elements.isEmpty()) {throw new IllegalArgumentException("Cannot shuffle elements");
        }
        Collections.shuffle(elements);
    }

}
