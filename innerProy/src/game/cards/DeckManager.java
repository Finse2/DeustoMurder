
package game.cards;

import game.core.GameConfig;
import model.Card;
import model.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Represents the deck manager.
 */
public class DeckManager {

    /** Deck stored as <code>List&lt;Card&gt;</code>. */
    private final List<Card> deck;
    /** Dealt stored as <code>boolean</code>. */
    private boolean dealt;

    /**
     * Creates a new <code>DeckManager</code>.
     *
     * @param cards cards (<code>List&lt;Card&gt;</code>)
     */
    public DeckManager(List<Card> cards) {
        if (cards == null || cards.contains(null)) {
            throw new IllegalArgumentException("The deck cannot be null or contain null cards");
        }

        // El constructor rechaza colecciones nulas y cartas nulas antes de
        // crear la copia.
        // La lista interna constituye el conjunto de cartas todavía no
        // extraídas.
        // El estado inicial indica que no se ha repartido ninguna mano.
        // shuffleDeck modifica esa lista interna y rechaza llamadas
        // posteriores al reparto.
        // La copia permite modificar el mazo sin alterar la colección entregada por el inicializador.
        // El indicador dealt registra si ya se ha efectuado el reparto de la partida.
        deck = new ArrayList<>(cards);
        dealt = false;
    }

    // BARAJAR EL MAZO REAL (NO LA LISTA ORIGINAL)

    /**
     * Performs the shuffle deck operation.
     */
    public void shuffleDeck() {
        if (dealt) {
            throw new IllegalStateException("Cannot shuffle after dealing cards");
        }
        Collections.shuffle(deck);
    }

    // REPARTIR CUATRO CARTAS POR JUGADOR, UNA POR RONDA

    /**
     * Performs the deal cards operation.
     *
     * @param players players (<code>List&lt;Player&gt;</code>)
     */
    public void dealCards(List<Player> players) {
        if (players == null || players.isEmpty()) {
            throw new IllegalArgumentException("The player list cannot be null or empty");
        }
        if (dealt) {
            throw new IllegalStateException("Cards have already been dealt");
        }

        // Una lista de participantes vacía tampoco es válida.
        // El indicador dealt se comprueba antes de examinar a los jugadores.
        // HashSet permite detectar participantes repetidos mientras se recorre
        // la lista.
        // La exigencia de manos vacías evita acumular cartas de una partida
        // anterior.
        // Se comprueba que las manos estén vacías y que no haya jugadores repetidos
        // antes de retirar ninguna carta, evitando un reparto parcial por esos errores.
        Set<Player> uniquePlayers = new HashSet<>();
        for (Player player : players) {
            if (player == null || !uniquePlayers.add(player)) {
                throw new IllegalArgumentException("Players cannot be null or repeated");
            }
            if (!player.getCards().isEmpty()) {
                throw new IllegalStateException("Players must have empty hands before dealing");
            }
        }

        // GameConfig centraliza la cantidad de cartas que corresponde a cada
        // participante.
        // El cálculo multiplica ese valor por el número de jugadores.
        // El mensaje de error incluye las cantidades necesaria y disponible
        // para facilitar el diagnóstico.
        // Hasta superar esta validación no comienza la extracción.
        // El tamaño mínimo del mazo depende del número de participantes.
        // Se comprueba la capacidad total antes de comenzar a modificar las manos.
        int requiredCards = players.size() * GameConfig.CARDS_PER_PLAYER;
        if (deck.size() < requiredCards) {
            throw new IllegalStateException(
                    "Not enough cards: required " + requiredCards + ", available " + deck.size()
            );
        }

        // El bucle exterior controla cuántas cartas recibe cada mano; el
        // interior recorre los jugadores en su orden original. removeFirst
        // reduce el tamaño de la lista interna tras cada entrega.
        // El indicador dealt pasa a verdadero cuando se ha completado el
        // reparto entero.
        // El método no vuelve a barajar automáticamente antes de entregar las
        // cartas.
        // Cada pasada entrega una carta a todos los participantes.
        // Retirar la primera carta del mazo impide que una misma carta se reparta dos veces.
        for (int i = 0; i < GameConfig.CARDS_PER_PLAYER; i++) {
            for (Player player : players) {
                player.addCard(deck.removeFirst());
            }
        }

        dealt = true;
    }

    // EXTRAER UNA ÚNICA VEZ LAS CARTAS QUE NO FUERON REPARTIDAS

    /**
     * Returns the remaining cards.
     *
     * @return the remaining cards
     */
    public List<Card> getRemainingCards() {
        // getRemainingCards devuelve una copia del contenido que todavía no se
        // ha repartido y después borra ese contenido interno. getDeck, por el
        // contrario, consulta mediante una copia sin vaciar la lista.
        // getRemainingDeckSize permite conocer el número actual de cartas sin
        // copiar la colección.
        // Las cartas que quedan tras el reparto se transfieren al llamador.
        // Se vacía el mazo para que una segunda extracción no entregue las mismas pistas.
        List<Card> remaining = new ArrayList<>(deck);
        deck.clear();
        return remaining;
    }

    // DEVOLVER UNA COPIA DEL MAZO ACTUAL

    /**
     * Returns the deck.
     *
     * @return the deck
     */
    public List<Card> getDeck() {
        return new ArrayList<>(deck);
    }

    /**
     * Returns the remaining deck size.
     * Delegates to <code>deck.size</code>.
     *
     * @return the remaining deck size
     */
    public int getRemainingDeckSize() {
        return deck.size();
    }
}
