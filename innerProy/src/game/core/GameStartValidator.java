
package game.core;

import model.Actor;
import model.Player;
import model.Room;
import model.Weapon;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static game.core.GameConfig.CARDS_PER_PLAYER;
import static game.core.GameConfig.MAX_PLAYERS;
import static game.core.GameConfig.MIN_PLAYERS;

/**
 * Represents the game start validator.
 */
public class GameStartValidator {

    // Este método devuelve null cuando las condiciones de inicio se
    // cumplen.
    // En caso contrario devuelve una descripción del primer problema
    // detectado.
    // No genera la solución, no baraja cartas y no modifica las manos.
    // Primero comprueba que la partida no haya sido inicializada
    // previamente.
    // Las colecciones de jugadores, salas, actores y armas deben existir
    // antes de consultar sus tamaños.
    // Los límites de participantes se obtienen de las constantes de
    // GameConfig y no se duplican como números dentro de esta clase.
    // Devuelve el primer motivo que impide inicializar la partida, o null si la configuración es válida.
    // El llamador puede mostrar el diagnóstico sin tener que interpretar una excepción.
    /**
     * Validates the value or state handled by this method.
     *
     * @param players players (<code>List&lt;Player&gt;</code>)
     * @param rooms rooms (<code>List&lt;Room&gt;</code>)
     * @param actors actors (<code>List&lt;Actor&gt;</code>)
     * @param weapons weapons (<code>List&lt;Weapon&gt;</code>)
     * @param alreadyInitialized already initialized (<code>boolean</code>)
     * @return the resulting <code>String</code> value
     */
    public String validate(
            List<Player> players,
            List<Room> rooms,
            List<Actor> actors,
            List<Weapon> weapons,
            boolean alreadyInitialized
    ) {
        if (alreadyInitialized) {
            return "The game has already been initialized";
        }
        if (players == null || rooms == null || actors == null || weapons == null) {
            return "Game lists cannot be null";
        }
        if (players.size() < MIN_PLAYERS || players.size() > MAX_PLAYERS) {
            return "The number of players must be between " + MIN_PLAYERS + " and " + MAX_PLAYERS;
        }

        // El conjunto de jugadores vistos permite detectar repeticiones
        // durante un único recorrido.
        // Un participante nulo también se rechaza antes de consultar su mano.
        // Si alguna mano contiene cartas, no se considera un estado de inicio
        // válido.
        // Después de comprobar los jugadores, se validan las tres colecciones
        // de cartas por separado.
        // Ninguna categoría puede estar vacía ni contener elementos nulos.
        // Estas condiciones son necesarias para escoger una solución con una
        // carta de cada tipo.
        // El reparto requiere participantes diferentes y sin cartas de una partida anterior.
        // La comprobación se realiza antes de la selección aleatoria de la solución.
        Set<Player> uniquePlayers = new HashSet<>();
        for (Player player : players) {
            if (player == null || !uniquePlayers.add(player)) {
                return "Players cannot be null or repeated";
            }
            if (!player.getCards().isEmpty()) {
                return "All players must have empty hands before starting";
            }
        }

        if (rooms.isEmpty() || rooms.contains(null)) {
            return "Rooms cannot be empty or contain null values";
        }
        if (actors.isEmpty() || actors.contains(null)) {
            return "Actors cannot be empty or contain null values";
        }
        if (weapons.isEmpty() || weapons.contains(null)) {
            return "Weapons cannot be empty or contain null values";
        }

        // TRES CARTAS SE RESERVAN PARA LA SOLUCIÓN (UNA DE CADA TIPO).
        int availableCards = rooms.size() + actors.size() + weapons.size() - 3;
        // El total disponible para repartir es la suma de las tres categorías
        // menos las cartas reservadas para la solución.
        // La cantidad requerida se obtiene multiplicando los participantes por
        // las cartas por jugador.
        // Un mazo insuficiente produce un mensaje que informa de ambas
        // cantidades.
        // La variante isValid reutiliza validate y transforma la ausencia de
        // mensaje en un booleano.
        // Así el llamador puede elegir entre consultar únicamente la validez o
        // mostrar el motivo concreto de rechazo.
        // La validación de capacidad es la última comprobación del método.
        // Si hay cartas suficientes y las comprobaciones anteriores se
        // cumplen, se devuelve null.
        // El cálculo descuenta previamente las cartas reservadas para el caso.
        // Solo las cartas restantes pueden satisfacer la cantidad exigida por las manos.
        int requiredCards = players.size() * CARDS_PER_PLAYER;
        if (availableCards < requiredCards) {
            return "Not enough cards to deal " + CARDS_PER_PLAYER +
                    " to each of " + players.size() + " players: " +
                    "required " + requiredCards + ", available " + availableCards;
        }

        return null;
    }

    /**
     * Reports whether valid applies.
     *
     * @param players players (<code>List&lt;Player&gt;</code>)
     * @param rooms rooms (<code>List&lt;Room&gt;</code>)
     * @param actors actors (<code>List&lt;Actor&gt;</code>)
     * @param weapons weapons (<code>List&lt;Weapon&gt;</code>)
     * @param alreadyInitialized already initialized (<code>boolean</code>)
     * @return whether valid applies
     */
    public boolean isValid(
            List<Player> players,
            List<Room> rooms,
            List<Actor> actors,
            List<Weapon> weapons,
            boolean alreadyInitialized
    ) {
        return validate(players, rooms, actors, weapons, alreadyInitialized) == null;
    }
}
