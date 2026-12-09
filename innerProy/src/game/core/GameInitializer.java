
package game.core;

import game.accusations.AccusationValidator;
import game.cards.DeckManager;
import game.dice.GameRandomizer;
import game.history.GameEvent;
import game.turns.MoveValidator;
import game.turns.RoundManager;
import model.*;
import ui.match.BoardLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents the game initializer.
 */
public class GameInitializer {

    /** Start validator stored as <code>GameStartValidator</code>. */
    private final GameStartValidator startValidator;
    /** Randomizer stored as <code>GameRandomizer</code>. */
    private final GameRandomizer randomizer;

    /**
     * Creates a new <code>GameInitializer</code>.
     */
    public GameInitializer() {
        startValidator = new GameStartValidator();
        randomizer = new GameRandomizer();
    }

    /**
     * Initializes the value or state handled by this method.
     *
     * @param game game (<code>Game</code>)
     * @return the resulting <code>GameStartResult</code> value
     */
    public GameStartResult initialize(Game game) {
        if (game == null) {
            return GameStartResult.failure("Game cannot be null");
        }

        List<Player> players = game.getPlayers();
        List<Room> rooms = GameSetup.createRooms();
        // El inicializador concentra la preparación inicial de una partida.
        // La instancia de Game proporciona los jugadores y el tablero
        // disponible.
        // GameSetup proporciona los actores, las armas y las salas, en lugar
        // de exigir que el llamador construya manualmente cada categoría.
        // El conjunto de salas transitables y el conjunto de cartas de sala se obtienen por separado.
        // Así se distingue la configuración del tablero de los lugares que pueden formar parte de la solución.
        List<Room> roomCards = GameSetup.createRoomCards();
        List<Actor> actors = GameSetup.createActors();
        List<Weapon> weapons = GameSetup.createWeapons();

        // Si Game es nulo, se devuelve un resultado de error inmediatamente.
        // El validador comprueba también si la partida ya fue inicializada.
        // El resultado contiene el texto de la condición que no se cumple.
        // Se evita continuar con una configuración rechazada.
        // La validación se realiza antes de generar la solución o modificar las manos de los jugadores.
        // Si alguna condición inicial falla, se devuelve el motivo sin empezar el reparto.
        String error = startValidator.validate(
                players, roomCards, actors, weapons, game.isInitialized()
        );

        if (error != null) {
            return GameStartResult.failure(error);
        }

        try {
            // El generador aleatorio selecciona cada carta dentro de su categoría.
            // Se forma una lista de todas las cartas potencialmente repartibles y
            // se elimina de ella la solución.
            // El mazo restante pasa al gestor encargado de barajar y repartir.
            // La solución se construye escogiendo una carta de cada categoría.
            // Las tres cartas quedan reservadas y posteriormente se retiran del mazo distribuible.
            List<Card> solution = List.of(
                    randomizer.selectRandom(roomCards),
                    randomizer.selectRandom(actors),
                    randomizer.selectRandom(weapons)
            );

            List<Card> cards = new ArrayList<>();
            cards.addAll(roomCards);
            cards.addAll(actors);
            cards.addAll(weapons);
            cards.removeAll(solution);

            DeckManager deckManager = new DeckManager(cards);
            deckManager.shuffleDeck();

            // El gestor de cartas recibe una lista que no contiene las tres cartas
            // reservadas.
            // Después de barajar, se obtiene el orden del mazo mediante getDeck.
            // Las manos se rellenan con dealCards y las cartas sobrantes se
            // extraen mediante getRemainingCards.
            // Se conserva una copia del orden completo del mazo barajado antes de repartir las manos.
            // Las cartas que sobren después del reparto se convierten en pistas.
            List<Card> shuffledDeck = deckManager.getDeck();
            deckManager.dealCards(players);

            List<Card> clues = deckManager.getRemainingCards();

            GameState gameState = new GameState(players);
            RoundManager roundManager = new RoundManager(players);
            AccusationValidator accusationValidator =
                    new AccusationValidator();

            BoardLayout board = game.getBoard();

            // Se crean GameState y RoundManager con los participantes de la
            // partida.
            // El validador de acusaciones no depende de la interfaz gráfica.
            // MoveValidator solo se construye si existe un tablero, lo que permite
            // inicializar el resto de componentes sin esa referencia.
            // El validador de movimientos necesita un tablero sobre el que comprobar las posiciones.
            // Si no existe esa referencia, se deja sin configurar en lugar de construirlo con un tablero nulo.
            MoveValidator moveValidator = board == null
                    ? null
                    : new MoveValidator(board, roundManager);

            gameState.start();
            roundManager.startTurns();

            // Se activan el estado de partida y la secuencia de turnos antes de
            // configurar Game.
            // Después se registra el evento GAME_STARTED en el historial.
            // Las excepciones de ejecución se convierten en un GameStartResult de
            // error que incluye su mensaje, sin afirmar que se deshagan todos los
            // cambios previos.
            // Se reúnen la solución, el mazo, las pistas y los gestores de reglas en el objeto Game.
            // El evento de inicio se registra después de configurar esos componentes.
            game.configure(
                    rooms, actors, weapons, solution, shuffledDeck, clues,
                    gameState, roundManager, moveValidator, accusationValidator
            );

            game.getGameHistory().record(
                    GameEvent.Type.GAME_STARTED,
                    null,
                    null,
                    "The game has started"
            );

            return GameStartResult.success();

        } catch (RuntimeException exception) {
            return GameStartResult.failure(
                    "Game initialization failed: " + exception.getMessage()
            );
        }
    }
}
