package game.core;

import game.accusations.AccusationValidator;
import game.dice.Dice;
import game.dice.GameRandomizer;
import game.history.GameEvent;
import game.history.GameEventProcessorThread;
import game.history.GameHistory;
import game.history.GameHistoryWriterThread;
import game.statistics.StatisticsManager;
import game.turns.DicePathfinder;
import game.turns.MoveValidator;
import game.turns.RoundManager;
import game.turns.ServerMovementValidator;
import game.turns.TurnTimerThread;

import model.Actor;
import model.Card;
import model.Piece;
import model.Player;
import model.Room;
import model.Weapon;
import model.board.Tile;

import ui.match.BoardLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Represents the game.
 */
public class Game {

    /** Initializer stored as <code>GameInitializer</code>. */
    private final GameInitializer initializer;

    /** Rooms stored as <code>List&lt;Room&gt;</code>. */
    private List<Room> rooms;
    /** Actors stored as <code>List&lt;Actor&gt;</code>. */
    private List<Actor> actors;
    /** Weapons stored as <code>List&lt;Weapon&gt;</code>. */
    private List<Weapon> weapons;

    /** Solution list stored as <code>List&lt;Card&gt;</code>. */
    private List<Card> solutionList;
    /** Deck stored as <code>List&lt;Card&gt;</code>. */
    private List<Card> deck;
    /** Clues stored as <code>List&lt;Card&gt;</code>. */
    private List<Card> clues;

    /** Players stored as <code>List&lt;Player&gt;</code>. */
    private final List<Player> players;
    /** Current player stored as <code>Player</code>. */
    private Player currentPlayer;

    /** Game state stored as <code>GameState</code>. */
    private GameState gameState;
    /** Round manager stored as <code>RoundManager</code>. */
    private RoundManager roundManager;
    /** Move validator stored as <code>MoveValidator</code>. */
    private MoveValidator moveValidator;
    /** Accusation validator stored as <code>AccusationValidator</code>. */
    private AccusationValidator accusationValidator;
    /** Board stored as <code>BoardLayout</code>. */
    private BoardLayout board;

    /** Server movement validator stored as <code>ServerMovementValidator</code>. */
    private final ServerMovementValidator serverMovementValidator =
            new ServerMovementValidator();

    /** Dice stored as <code>Dice</code>. */
    private final Dice dice;

    /** Dice rolled stored as <code>boolean</code>. */
    private boolean diceRolled;
    /** Movement completed stored as <code>boolean</code>. */
    private boolean movementCompleted;
    /** Remaining moves stored as <code>int</code>. */
    private int remainingMoves;

    /** Default turn seconds stored as <code>int</code>. */
    private static final int DEFAULT_TURN_SECONDS = 60;

    /** Turn duration seconds stored as <code>int</code>. */
    private int turnDurationSeconds = DEFAULT_TURN_SECONDS;
    /** Turn timer stored as <code>TurnTimerThread</code>. */
    private TurnTimerThread turnTimer;

    /** Turn time listeners stored as <code>List&lt;Consumer&lt;Integer&gt;&gt;</code>. */
    private final List<Consumer<Integer>> turnTimeListeners =
            new CopyOnWriteArrayList<>();

    /** Game history stored as <code>GameHistory</code>. */
    private final GameHistory gameHistory;
    /** Statistics manager stored as <code>StatisticsManager</code>. */
    private final StatisticsManager statisticsManager;

    /** History writer stored as <code>GameHistoryWriterThread</code>. */
    private GameHistoryWriterThread historyWriter;
    /** Event processor stored as <code>GameEventProcessorThread</code>. */
    private GameEventProcessorThread eventProcessor;

    /** Initialized stored as <code>boolean</code>. */
    private boolean initialized;
    /** Game is over stored as <code>boolean</code>. */
    private boolean gameIsOver;

    /**
     * Creates a new <code>Game</code>.
     */
    public Game() {
        initializer = new GameInitializer();
        dice = new Dice(new GameRandomizer());

        gameHistory = new GameHistory();
        statisticsManager = new StatisticsManager();

        players = new ArrayList<>();
        rooms = new ArrayList<>();
        actors = new ArrayList<>();
        weapons = new ArrayList<>();

        solutionList = new ArrayList<>();
        deck = new ArrayList<>();
        clues = new ArrayList<>();

        initialized = false;
        gameIsOver = false;
    }

    /**
     * Returns the result of <code>startGame</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>GameStartResult</code> value
     */
    public synchronized GameStartResult startGame() {
        return startGame(true);
    }

    /**
     * Starts the game.
     * Execution is synchronized on the method's monitor.
     *
     * @param startTimer start timer (<code>boolean</code>)
     * @return the resulting <code>GameStartResult</code> value
     */
    public synchronized GameStartResult startGame(boolean startTimer) {
        if (initialized || gameIsOver) {
            return GameStartResult.failure(
                    "The game has already been initialized or closed."
            );
        }

        GameStartResult result = initializer.initialize(this);

        if (result.isSuccessful() && currentPlayer != null) {
            resetTurnState();

            recordTurnEvent(
                    GameEvent.Type.TURN_STARTED,
                    currentPlayer
            );

            if (startTimer) {
                beginTurnTimer();
            }
        }

        return result;
    }

    /**
     * Performs the configure operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param rooms rooms (<code>List&lt;Room&gt;</code>)
     * @param actors actors (<code>List&lt;Actor&gt;</code>)
     * @param weapons weapons (<code>List&lt;Weapon&gt;</code>)
     * @param solution solution (<code>List&lt;Card&gt;</code>)
     * @param deck deck (<code>List&lt;Card&gt;</code>)
     * @param clues clues (<code>List&lt;Card&gt;</code>)
     * @param gameState game state (<code>GameState</code>)
     * @param roundManager round manager (<code>RoundManager</code>)
     * @param moveValidator move validator (<code>MoveValidator</code>)
     * @param accusationValidator accusation validator (<code>AccusationValidator</code>)
     */
    synchronized void configure(
            List<Room> rooms,
            List<Actor> actors,
            List<Weapon> weapons,
            List<Card> solution,
            List<Card> deck,
            List<Card> clues,
            GameState gameState,
            RoundManager roundManager,
            MoveValidator moveValidator,
            AccusationValidator accusationValidator
    ) {
        this.rooms = new ArrayList<>(rooms);
        this.actors = new ArrayList<>(actors);
        this.weapons = new ArrayList<>(weapons);

        this.solutionList = new ArrayList<>(solution);
        this.deck = new ArrayList<>(deck);
        this.clues = new ArrayList<>(clues);

        this.gameState = gameState;
        this.roundManager = roundManager;
        this.moveValidator = moveValidator;
        this.accusationValidator = accusationValidator;

        currentPlayer = roundManager.getCurrentPlayer();

        initialized = true;
        gameIsOver = false;

        resetTurnState();
    }

    /**
     * Adds the player.
     * Execution is synchronized on the method's monitor.
     *
     * @param player player (<code>Player</code>)
     */
    public synchronized void addPlayer(Player player) {
        if (initialized || gameIsOver) {
            throw new IllegalStateException(
                    "Players cannot be added after starting the game."
            );
        }

        if (player == null) {
            throw new IllegalArgumentException(
                    "Player cannot be null."
            );
        }

        if (players.contains(player)) {
            throw new IllegalArgumentException(
                    "Player already exists."
            );
        }

        players.add(player);
    }

    /**
     * Sets the board.
     * Execution is synchronized on the method's monitor.
     *
     * @param board board (<code>BoardLayout</code>)
     */
    public synchronized void setBoard(BoardLayout board) {
        if (initialized || gameIsOver) {
            throw new IllegalStateException(
                    "Board cannot be changed after initialization."
            );
        }

        this.board = board;
    }

    /**
     * Reports whether running applies.
     *
     * @return whether running applies
     */
    private boolean isRunning() {
        return initialized
                && !gameIsOver
                && gameState != null
                && gameState.canContinue();
    }

    /**
     * Reports whether current player applies.
     * Execution is synchronized on the method's monitor.
     *
     * @param player player (<code>Player</code>)
     * @return whether current player applies
     */
    public synchronized boolean isCurrentPlayer(Player player) {
        return isRunning()
                && player != null
                && player == currentPlayer
                && !player.isEliminated();
    }

    /**
     * Resets the turn state.
     */
    private void resetTurnState() {
        diceRolled = false;
        movementCompleted = false;
        remainingMoves = 0;
    }

    /**
     * Returns the result of <code>rollDice</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>int</code> value
     */
    public synchronized int rollDice() {
        return rollDice(null);
    }

    /**
     * Rolls the dice.
     * Execution is synchronized on the method's monitor.
     *
     * @param forcedTotal forced total (<code>Integer</code>)
     * @return the resulting <code>int</code> value
     */
    public synchronized int rollDice(Integer forcedTotal) {
        if (!isRunning()) {
            throw new IllegalStateException(
                    "The game is not running."
            );
        }

        if (currentPlayer == null || currentPlayer.isEliminated()) {
            throw new IllegalStateException(
                    "There is no active player."
            );
        }

        if (requiresAccusation()) {
            throw new IllegalStateException(
                    "You must make your final accusation."
            );
        }

        if (diceRolled || movementCompleted) {
            throw new IllegalStateException(
                    "The dice have already been rolled this turn."
            );
        }

        remainingMoves = forcedTotal == null ? dice.roll() : dice.forceTotal(forcedTotal);
        diceRolled = true;

        return remainingMoves;
    }

    /**
     * Reports whether the rolled dice is present.
     * Reads <code>diceRolled</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether the rolled dice is present
     */
    public synchronized boolean hasRolledDice() {
        return diceRolled;
    }

    /**
     * Reports whether the completed movement is present.
     * Reads <code>movementCompleted</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether the completed movement is present
     */
    public synchronized boolean hasCompletedMovement() {
        return movementCompleted;
    }

    /**
     * Returns the remaining moves.
     * Reads <code>remainingMoves</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the remaining moves
     */
    public synchronized int getRemainingMoves() {
        return remainingMoves;
    }

    /**
     * Returns the player room name.
     * Execution is synchronized on the method's monitor.
     *
     * @param player player (<code>Player</code>)
     * @return the player room name
     */
    public synchronized String getPlayerRoomName(Player player) {
        if (player == null
                || player.getPiece() == null
                || !players.contains(player)
                || player.isEliminated()) {
            return null;
        }

        Piece piece = player.getPiece();

        if (board == null) {
            return serverMovementValidator.getRoomName(player);
        }

        int x = piece.getX();
        int y = piece.getY();

        if (x < 0
                || x >= BoardLayout.GRID_COLUMNS
                || y < 0
                || y >= BoardLayout.GRID_ROWS) {
            return null;
        }

        Tile tile = board.getTileAt(x, y);

        if (tile == null
                || !tile.isRoomPosition()
                || tile.getRoom() == null) {
            return null;
        }

        return tile.getRoom().getName();
    }

    /**
     * Returns the current room name.
     * Delegates to <code>getPlayerRoomName</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the current room name
     */
    public synchronized String getCurrentRoomName() {
        return getPlayerRoomName(currentPlayer);
    }

    /**
     * Returns the result of the requires accusation operation.
     * Execution is synchronized on the method's monitor.
     *
     * @return the result of the check
     */
    public synchronized boolean requiresAccusation() {
        return isRunning()
                && currentPlayer != null
                && !currentPlayer.isEliminated()
                && GameSetup.isAccusationRoom(
                getCurrentRoomName()
        );
    }

    /**
     * Checks whether this object can make accusation.
     * Execution is synchronized on the method's monitor.
     *
     * @param player player (<code>Player</code>)
     * @return whether the requested make accusation operation is possible
     */
    public synchronized boolean canMakeAccusation(Player player) {
        return isCurrentPlayer(player)
                && requiresAccusation();
    }

    /**
     * Returns the result of <code>canMakeAccusation</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether the requested make accusation operation is possible
     */
    public synchronized boolean canMakeAccusation() {
        return canMakeAccusation(currentPlayer);
    }

    /**
     * Reports whether valid move applies.
     * Execution is synchronized on the method's monitor.
     *
     * @param player player (<code>Player</code>)
     * @param piece piece (<code>Piece</code>)
     * @param destinationX destination x (<code>int</code>)
     * @param destinationY destination y (<code>int</code>)
     * @return whether valid move applies
     */
    public synchronized boolean isValidMove(
            Player player,
            Piece piece,
            int destinationX,
            int destinationY
    ) {
        if (!isCurrentPlayer(player)
                || piece == null
                || piece != player.getPiece()
                || !diceRolled
                || movementCompleted
                || remainingMoves <= 0
                || requiresAccusation()) {
            return false;
        }

        if (destinationX < 0
                || destinationX >= BoardLayout.GRID_COLUMNS
                || destinationY < 0
                || destinationY >= BoardLayout.GRID_ROWS) {
            return false;
        }

        if (board == null) {
            return serverMovementValidator.shortestDistance(
                    player,
                    players,
                    destinationX,
                    destinationY,
                    remainingMoves
            ) > 0;
        }

        if (!board.canMovePiece(
                piece,
                destinationX,
                destinationY
        )) {
            return false;
        }

        return DicePathfinder.shortestDistance(
                board,
                piece,
                destinationX,
                destinationY,
                remainingMoves
        ) > 0;
    }

    /**
     * Moves the piece.
     * Execution is synchronized on the method's monitor.
     *
     * @param player player (<code>Player</code>)
     * @param destinationX destination x (<code>int</code>)
     * @param destinationY destination y (<code>int</code>)
     * @return the result of the check
     */
    public synchronized boolean movePiece(
            Player player,
            int destinationX,
            int destinationY
    ) {
        if (player == null || player.getPiece() == null) {
            return false;
        }

        Piece piece = player.getPiece();

        if (!isValidMove(
                player,
                piece,
                destinationX,
                destinationY
        )) {
            return false;
        }

        int originX = piece.getX();
        int originY = piece.getY();

        if (board == null) {
            piece.setPosition(destinationX, destinationY);
        } else {
            board.movePiece(
                    piece,
                    originX,
                    originY,
                    destinationX,
                    destinationY
            );
        }

        movementCompleted = true;
        remainingMoves = 0;

        String destinationRoom = getPlayerRoomName(player);

        String description =
                "Player moved from ("
                        + originX + ", " + originY
                        + ") to ("
                        + piece.getX() + ", "
                        + piece.getY() + ")";

        if (destinationRoom != null) {
            description += " | Room: " + destinationRoom;
        }

        recordEvent(
                GameEvent.Type.PLAYER_MOVED,
                player,
                description
        );

        return true;
    }

    /**
     * Returns the card name.
     *
     * @param card card (<code>Card</code>)
     * @return the card name
     */
    private String getCardName(Card card) {
        if (card instanceof Actor actor) {
            return actor.getName();
        }

        if (card instanceof Weapon weapon) {
            return weapon.getName();
        }

        if (card instanceof Room room) {
            return room.getName();
        }

        return null;
    }

    /**
     * Returns the result of the same card operation.
     *
     * @param first first (<code>Card</code>)
     * @param second second (<code>Card</code>)
     * @return the result of the check
     */
    private boolean sameCard(Card first, Card second) {
        if (first == null
                || second == null
                || first.getClass() != second.getClass()) {
            return false;
        }

        String firstName = getCardName(first);
        String secondName = getCardName(second);

        return firstName != null
                && secondName != null
                && firstName.equalsIgnoreCase(secondName);
    }

    /**
     * Finds the canonical card.
     *
     * @param selectedCard selected card (<code>Card</code>)
     * @return the resulting <code>Card</code> value
     */
    private Card findCanonicalCard(Card selectedCard) {
        if (selectedCard == null) {
            return null;
        }

        for (Card card : solutionList) {
            if (sameCard(card, selectedCard)) {
                return card;
            }
        }

        for (Card card : deck) {
            if (sameCard(card, selectedCard)) {
                return card;
            }
        }

        for (Card card : clues) {
            if (sameCard(card, selectedCard)) {
                return card;
            }
        }

        for (Player player : players) {
            for (Card card : player.getCards()) {
                if (sameCard(card, selectedCard)) {
                    return card;
                }
            }
        }

        return null;
    }

    /**
     * Checks the accusation.
     * Execution is synchronized on the method's monitor.
     *
     * @param room room (<code>Card</code>)
     * @param actor actor (<code>Card</code>)
     * @param weapon weapon (<code>Card</code>)
     * @return the result of the check
     */
    public synchronized boolean checkAccusation(
            Card room,
            Card actor,
            Card weapon
    ) {
        if (!canMakeAccusation()) {
            return false;
        }

        if (!(room instanceof Room selectedRoom)
                || !(actor instanceof Actor)
                || !(weapon instanceof Weapon)) {
            return false;
        }

        if (GameSetup.isAccusationRoom(selectedRoom.getName())) {
            return false;
        }

        Card canonicalRoom = findCanonicalCard(room);
        Card canonicalActor = findCanonicalCard(actor);
        Card canonicalWeapon = findCanonicalCard(weapon);

        if (canonicalRoom == null
                || canonicalActor == null
                || canonicalWeapon == null) {
            return false;
        }

        Player player = currentPlayer;

        recordEvent(
                GameEvent.Type.ACCUSATION_MADE,
                player,
                "Final accusation submitted."
        );

        boolean correct = accusationValidator.isCorrectAccusation(
                canonicalRoom,
                canonicalActor,
                canonicalWeapon,
                solutionList
        );

        recordEvent(
                correct
                        ? GameEvent.Type.ACCUSATION_CORRECT
                        : GameEvent.Type.ACCUSATION_INCORRECT,
                player,
                correct
                        ? "Final accusation was correct."
                        : "Final accusation was incorrect."
        );

        if (correct) {
            gameState.setWinner(player);

            finishGame(
                    player.getName()
                            + " solved the murder."
            );
        } else {
            eliminatePlayer(player);
        }

        return correct;
    }

    /**
     * Returns the result of the eliminate player operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param player player (<code>Player</code>)
     * @return the result of the check
     */
    public synchronized boolean eliminatePlayer(Player player) {
        if (!isRunning()
                || player == null
                || !players.contains(player)
                || player.isEliminated()) {
            return false;
        }

        player.eliminate();

        // Eliminated players retain their original private cards.

        recordEvent(
                GameEvent.Type.CUSTOM,
                player,
                player.getName() + " has been eliminated."
        );

        if (player == currentPlayer) {
            stopTurnTimer();
            remainingMoves = 0;
        }

        if (board != null) {
            board.repaint();
        }

        if (getActivePlayerCount() == 0) {
            finishWithoutWinner();
        }

        return true;
    }

    /**
     * Returns the result of <code>eliminatePlayer</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the result of the check
     */
    public synchronized boolean eliminateCurrentPlayer() {
        return eliminatePlayer(currentPlayer);
    }

    /**
     * Returns the active player count.
     * Execution is synchronized on the method's monitor.
     *
     * @return the active player count
     */
    public synchronized int getActivePlayerCount() {
        int count = 0;

        for (Player player : players) {
            if (!player.isEliminated()) {
                count++;
            }
        }

        return count;
    }

    /**
     * Returns the active players.
     * Execution is synchronized on the method's monitor.
     *
     * @return the active players
     */
    public synchronized List<Player> getActivePlayers() {
        List<Player> activePlayers = new ArrayList<>();

        for (Player player : players) {
            if (!player.isEliminated()) {
                activePlayers.add(player);
            }
        }

        return List.copyOf(activePlayers);
    }

    /**
     * Finishes the without winner.
     * Execution is synchronized on the method's monitor.
     *
     * @return the result of the check
     */
    public synchronized boolean finishWithoutWinner() {
        if (!isRunning() || getActivePlayerCount() != 0) {
            return false;
        }

        gameState.setWinner(null);

        finishGame(
                "The investigation ended without a winner."
        );

        return true;
    }

    /**
     * Sets the turn duration seconds.
     * Execution is synchronized on the method's monitor.
     *
     * @param seconds seconds (<code>int</code>)
     */
    public synchronized void setTurnDurationSeconds(int seconds) {
        if (seconds <= 0) {
            throw new IllegalArgumentException(
                    "Seconds must be positive."
            );
        }

        if (initialized) {
            throw new IllegalStateException(
                    "Configure turn time before starting the game."
            );
        }

        turnDurationSeconds = seconds;
    }

    /**
     * Returns the turn duration seconds.
     * Reads <code>turnDurationSeconds</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the turn duration seconds
     */
    public synchronized int getTurnDurationSeconds() {
        return turnDurationSeconds;
    }

    /**
     * Returns the turn remaining seconds.
     * Execution is synchronized on the method's monitor.
     *
     * @return the turn remaining seconds
     */
    public synchronized int getTurnRemainingSeconds() {
        return turnTimer == null
                ? 0
                : turnTimer.getRemainingSeconds();
    }

    /**
     * Adds the turn time listener.
     *
     * @param listener listener to use for notifications
     */
    public void addTurnTimeListener(Consumer<Integer> listener) {
        turnTimeListeners.add(
                Objects.requireNonNull(listener)
        );

        listener.accept(getTurnRemainingSeconds());
    }

    /**
     * Removes the turn time listener.
     * Delegates to <code>turnTimeListeners.remove</code>.
     *
     * @param listener listener to use for notifications
     */
    public void removeTurnTimeListener(Consumer<Integer> listener) {
        turnTimeListeners.remove(listener);
    }

    /**
     * Notifies the turn time.
     *
     * @param seconds seconds (<code>int</code>)
     */
    private void notifyTurnTime(int seconds) {
        for (Consumer<Integer> listener : turnTimeListeners) {
            try {
                listener.accept(seconds);
            } catch (RuntimeException exception) {
                System.err.println(
                        "[TURN TIMER] " + exception.getMessage()
                );
            }
        }
    }

    /**
     * Performs the begin turn timer operation.
     * Execution is synchronized on the method's monitor.
     */
    private synchronized void beginTurnTimer() {
        stopTurnTimer();

        if (!isRunning()
                || currentPlayer == null
                || currentPlayer.isEliminated()) {
            return;
        }

        TurnTimerThread timer = new TurnTimerThread(
                turnDurationSeconds,
                this::notifyTurnTime,
                () -> timerExpired(
                        (TurnTimerThread) Thread.currentThread()
                )
        );

        turnTimer = timer;
        timer.start();
    }

    /**
     * Stops the turn timer.
     * Execution is synchronized on the method's monitor.
     */
    private synchronized void stopTurnTimer() {
        if (turnTimer != null) {
            TurnTimerThread previousTimer = turnTimer;
            turnTimer = null;

            previousTimer.stopTimer();
        }
    }

    /**
     * Performs the timer expired operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param expiredTimer expired timer (<code>TurnTimerThread</code>)
     */
    private synchronized void timerExpired(TurnTimerThread expiredTimer) {
        if (turnTimer != expiredTimer || !isRunning()) {
            return;
        }

        if (currentPlayer == null) {
            stopTurnTimer();
            return;
        }

        Player expiredPlayer = currentPlayer;

        if (requiresAccusation()) {
            recordEvent(
                    GameEvent.Type.CUSTOM,
                    expiredPlayer,
                    "Player failed to accuse before time expired."
            );

            eliminatePlayer(expiredPlayer);

            if (gameIsOver) {
                return;
            }
        } else {
            recordEvent(
                    GameEvent.Type.CUSTOM,
                    expiredPlayer,
                    "Turn time expired."
            );
        }

        advanceTurn(true);
    }

    /**
     * Pauses the turn timer.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void pauseTurnTimer() {
        if (turnTimer != null) {
            turnTimer.pauseTimer();
        }
    }

    /**
     * Resumes the turn timer.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void resumeTurnTimer() {
        if (turnTimer != null) {
            turnTimer.resumeTimer();
        }
    }

    /**
     * Records the event.
     *
     * @param type type (<code>GameEvent.Type</code>)
     * @param player player (<code>Player</code>)
     * @param description description (<code>String</code>)
     */
    private void recordEvent(
            GameEvent.Type type,
            Player player,
            String description
    ) {
        Integer playerID =
                player == null ? null : player.getPlayerID();

        String playerName =
                player == null ? null : player.getName();

        gameHistory.record(
                type,
                playerID,
                playerName,
                description
        );

        if (eventProcessor != null) {
            eventProcessor.addEvent(
                    new GameEvent(
                            type,
                            playerID,
                            playerName,
                            description
                    )
            );
        }
    }

    /**
     * Records the turn event.
     *
     * @param type type (<code>GameEvent.Type</code>)
     * @param player player (<code>Player</code>)
     */
    private void recordTurnEvent(
            GameEvent.Type type,
            Player player
    ) {
        if (player == null) {
            return;
        }

        recordEvent(
                type,
                player,
                type == GameEvent.Type.TURN_STARTED
                        ? "Turn started."
                        : "Turn ended."
        );
    }

    /**
     * Performs the next turn operation.
     * Delegates to <code>nextTurn</code>.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void nextTurn() {
        nextTurn(true);
    }

    /**
     * Performs the next turn operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param startTimer start timer (<code>boolean</code>)
     */
    public synchronized void nextTurn(boolean startTimer) {
        if (!isRunning()) {
            return;
        }

        if (requiresAccusation()) {
            return;
        }

        advanceTurn(startTimer);
    }

    /**
     * Performs the advance turn operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param startTimer start timer (<code>boolean</code>)
     */
    private synchronized void advanceTurn(boolean startTimer) {
        if (!isRunning() || roundManager == null) {
            return;
        }

        if (getActivePlayerCount() == 0) {
            finishWithoutWinner();
            return;
        }

        if (!roundManager.areTurnsActive()) {
            return;
        }

        stopTurnTimer();

        if (currentPlayer != null) {
            recordTurnEvent(
                    GameEvent.Type.TURN_ENDED,
                    currentPlayer
            );
        }

        resetTurnState();

        roundManager.nextTurn();

        currentPlayer = roundManager.getCurrentPlayer();

        if (currentPlayer == null) {
            if (getActivePlayerCount() == 0) {
                finishWithoutWinner();
            }

            return;
        }

        recordTurnEvent(
                GameEvent.Type.TURN_STARTED,
                currentPlayer
        );

        if (startTimer) {
            beginTurnTimer();
        }
    }

    /**
     * Finishes the administratively.
     * Execution is synchronized on the method's monitor.
     *
     * @param winner winner (<code>Player</code>)
     */
    public synchronized void finishAdministratively(Player winner) {
        if (!isRunning()) throw new IllegalStateException("No active match.");
        if (winner != null && (!players.contains(winner) || winner.isEliminated())) {
            throw new IllegalArgumentException("Winner is not an active player.");
        }
        gameState.setWinner(winner);
        finishGame("Match ended by administrator.");
    }

    /**
     * Closes the game.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void closeGame() {
        if (gameIsOver) {
            return;
        }

        finishGame("Game closed.");
    }

    /**
     * Finishes the game.
     * Execution is synchronized on the method's monitor.
     *
     * @param description description (<code>String</code>)
     */
    private synchronized void finishGame(String description) {
        if (gameIsOver) {
            return;
        }

        gameIsOver = true;

        stopTurnTimer();
        resetTurnState();

        currentPlayer = null;

        if (gameState != null) {
            gameState.finish();
        }

        if (roundManager != null) {
            roundManager.stopTurns();
        }

        recordEvent(
                GameEvent.Type.GAME_FINISHED,
                null,
                description
        );

        if (historyWriter != null) {
            historyWriter.stopWriter();
        }

        stopEventProcessor();

        if (board != null) {
            board.repaint();
        }
    }

    /**
     * Returns the pieces.
     * Execution is synchronized on the method's monitor.
     *
     * @return the pieces
     */
    public synchronized List<Piece> getPieces() {
        List<Piece> pieces = new ArrayList<>();

        for (Player player : players) {
            if (player.getPiece() != null
                    && !player.isEliminated()) {
                pieces.add(player.getPiece());
            }
        }

        return pieces;
    }

    /**
     * Returns the rooms.
     * Delegates to <code>List.copyOf</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the rooms
     */
    public synchronized List<Room> getRooms() {
        return List.copyOf(rooms);
    }

    /**
     * Returns the actors.
     * Delegates to <code>List.copyOf</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the actors
     */
    public synchronized List<Actor> getActors() {
        return List.copyOf(actors);
    }

    /**
     * Returns the weapons.
     * Delegates to <code>List.copyOf</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the weapons
     */
    public synchronized List<Weapon> getWeapons() {
        return List.copyOf(weapons);
    }

    /**
     * Returns the deck.
     * Delegates to <code>List.copyOf</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the deck
     */
    public synchronized List<Card> getDeck() {
        return List.copyOf(deck);
    }

    /**
     * Returns the clues.
     * Delegates to <code>List.copyOf</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the clues
     */
    public synchronized List<Card> getClues() {
        return List.copyOf(clues);
    }

    /**
     * Returns the solution cards.
     * Execution is synchronized on the method's monitor.
     *
     * @return the solution cards
     */
    public synchronized List<Card> getSolutionCards() {
        if (!initialized) {
            throw new IllegalStateException(
                    "Game has not been initialized."
            );
        }

        return List.copyOf(solutionList);
    }

    /**
     * Returns the solution.
     * Execution is synchronized on the method's monitor.
     *
     * @return the solution
     */
    public synchronized List<Card> getSolution() {
        if (!gameIsOver) {
            throw new IllegalStateException(
                    "The solution cannot be revealed before the game ends."
            );
        }

        return List.copyOf(solutionList);
    }

    /**
     * Returns the players.
     * Delegates to <code>List.copyOf</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the players
     */
    public synchronized List<Player> getPlayers() {
        return List.copyOf(players);
    }

    /**
     * Returns the current player.
     * Reads <code>currentPlayer</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the current player
     */
    public synchronized Player getCurrentPlayer() {
        return currentPlayer;
    }

    /**
     * Returns the winner.
     * Execution is synchronized on the method's monitor.
     *
     * @return the winner
     */
    public synchronized Player getWinner() {
        return gameState == null
                ? null
                : gameState.getWinner();
    }

    /**
     * Reports whether game over applies.
     * Reads <code>gameIsOver</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether game over applies
     */
    public synchronized boolean isGameOver() {
        return gameIsOver;
    }

    /**
     * Reports whether initialized applies.
     * Reads <code>initialized</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether initialized applies
     */
    public synchronized boolean isInitialized() {
        return initialized;
    }

    /**
     * Returns the game state.
     * Reads <code>gameState</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the game state
     */
    public synchronized GameState getGameState() {
        return gameState;
    }

    /**
     * Returns the round manager.
     * Reads <code>roundManager</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the round manager
     */
    public synchronized RoundManager getRoundManager() {
        return roundManager;
    }

    /**
     * Returns the move validator.
     * Reads <code>moveValidator</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the move validator
     */
    public synchronized MoveValidator getMoveValidator() {
        return moveValidator;
    }

    /**
     * Returns the board.
     * Reads <code>board</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the board
     */
    public synchronized BoardLayout getBoard() {
        return board;
    }

    /**
     * Returns the dice.
     * Reads <code>dice</code>.
     *
     * @return the dice
     */
    public Dice getDice() {
        return dice;
    }

    /**
     * Returns the game history.
     * Reads <code>gameHistory</code>.
     *
     * @return the game history
     */
    public GameHistory getGameHistory() {
        return gameHistory;
    }

    /**
     * Returns the statistics manager.
     * Reads <code>statisticsManager</code>.
     *
     * @return the statistics manager
     */
    public StatisticsManager getStatisticsManager() {
        return statisticsManager;
    }

    /**
     * Starts the history writer.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void startHistoryWriter() {
        if (gameIsOver
                || historyWriter != null && historyWriter.isAlive()) {
            return;
        }

        historyWriter = new GameHistoryWriterThread(
                gameHistory,
                utils.AppPaths.writable(
                        "data/history/game-history.csv"
                )
        );

        historyWriter.setDaemon(true);
        historyWriter.start();
    }

    /**
     * Starts the event processor.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void startEventProcessor() {
        if (gameIsOver
                || eventProcessor != null && eventProcessor.isAlive()) {
            return;
        }

        eventProcessor = new GameEventProcessorThread();
        eventProcessor.start();
    }

    /**
     * Stops the event processor.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void stopEventProcessor() {
        if (eventProcessor != null) {
            eventProcessor.stopProcessor();
            eventProcessor = null;
        }
    }
}