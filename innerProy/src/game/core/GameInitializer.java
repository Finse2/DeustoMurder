
package game.core;

import game.accusations.AccusationValidator;
import game.cards.DeckManager;
import game.dice.GameRandomizer;
import game.history.GameEvent;
import game.turns.MoveValidator;
import game.turns.RoundManager;
import model.*;
import ui.match.BoardLayout;
import utils.AllPaths.BoardRooms;

import java.util.ArrayList;
import java.util.List;

public class GameInitializer {

    private final GameStartValidator startValidator;
    private final GameRandomizer randomizer;

    public GameInitializer() {
        startValidator = new GameStartValidator();
        randomizer = new GameRandomizer();
    }

    public GameStartResult initialize(Game game) {
        if (game == null) {
            return GameStartResult.failure("Game cannot be null");
        }

        List<Player> players = game.getPlayers();
        List<Room> rooms = new ArrayList<>(GameSetup.createRooms());
        rooms.removeIf(room ->
                BoardRooms.NAME_SALA_ACUSACION.equalsIgnoreCase(room.getName()));

        List<Actor> actors = GameSetup.createActors();
        List<Weapon> weapons = GameSetup.createWeapons();

        String error = startValidator.validate(
                players, rooms, actors, weapons, game.isInitialized()
        );

        if (error != null) {
            return GameStartResult.failure(error);
        }

        try {
            List<Card> solution = List.of(
                    randomizer.selectRandom(rooms),
                    randomizer.selectRandom(actors),
                    randomizer.selectRandom(weapons)
            );

            List<Card> cards = new ArrayList<>();
            cards.addAll(rooms);
            cards.addAll(actors);
            cards.addAll(weapons);
            cards.removeAll(solution);

            DeckManager deckManager = new DeckManager(cards);
            deckManager.shuffleDeck();

            List<Card> shuffledDeck = deckManager.getDeck();

            deckManager.dealCards(players);

            List<Card> clues = deckManager.getRemainingCards();
            GameState gameState = new GameState(players);
            RoundManager roundManager = new RoundManager(players);
            AccusationValidator accusationValidator =
                    new AccusationValidator();

            BoardLayout board = game.getBoard();

            MoveValidator moveValidator = board == null
                    ? null
                    : new MoveValidator(board, roundManager);

            gameState.start();
            roundManager.startTurns();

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
