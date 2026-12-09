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

public class Game {

    private final GameInitializer initializer;

    private List<Room> rooms;
    private List<Actor> actors;
    private List<Weapon> weapons;

    private List<Card> solutionList;
    private List<Card> deck;
    private List<Card> clues;

    private final List<Player> players;
    private Player currentPlayer;

    private GameState gameState;
    private RoundManager roundManager;
    private MoveValidator moveValidator;
    private AccusationValidator accusationValidator;
    private BoardLayout board;

    private final ServerMovementValidator serverMovementValidator =
            new ServerMovementValidator();

    private final Dice dice;

    private boolean diceRolled;
    private boolean movementCompleted;
    private int remainingMoves;

    private static final int DEFAULT_TURN_SECONDS = 60;

    private int turnDurationSeconds = DEFAULT_TURN_SECONDS;
    private TurnTimerThread turnTimer;

    private final List<Consumer<Integer>> turnTimeListeners =
            new CopyOnWriteArrayList<>();

    private final GameHistory gameHistory;
    private final StatisticsManager statisticsManager;

    private GameHistoryWriterThread historyWriter;
    private GameEventProcessorThread eventProcessor;

    private boolean initialized;
    private boolean gameIsOver;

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

    public synchronized GameStartResult startGame() {
        return startGame(true);
    }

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

    public synchronized void setBoard(BoardLayout board) {
        if (initialized || gameIsOver) {
            throw new IllegalStateException(
                    "Board cannot be changed after initialization."
            );
        }

        this.board = board;
    }

    private boolean isRunning() {
        return initialized
                && !gameIsOver
                && gameState != null
                && gameState.canContinue();
    }

    public synchronized boolean isCurrentPlayer(Player player) {
        return isRunning()
                && player != null
                && player == currentPlayer
                && !player.isEliminated();
    }

    private void resetTurnState() {
        diceRolled = false;
        movementCompleted = false;
        remainingMoves = 0;
    }

    public synchronized int rollDice() {
        return rollDice(null);
    }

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

    public synchronized boolean hasRolledDice() {
        return diceRolled;
    }

    public synchronized boolean hasCompletedMovement() {
        return movementCompleted;
    }

    public synchronized int getRemainingMoves() {
        return remainingMoves;
    }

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

    public synchronized String getCurrentRoomName() {
        return getPlayerRoomName(currentPlayer);
    }

    public synchronized boolean requiresAccusation() {
        return isRunning()
                && currentPlayer != null
                && !currentPlayer.isEliminated()
                && GameSetup.isAccusationRoom(
                getCurrentRoomName()
        );
    }

    public synchronized boolean canMakeAccusation(Player player) {
        return isCurrentPlayer(player)
                && requiresAccusation();
    }

    public synchronized boolean canMakeAccusation() {
        return canMakeAccusation(currentPlayer);
    }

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

    public synchronized boolean eliminateCurrentPlayer() {
        return eliminatePlayer(currentPlayer);
    }

    public synchronized int getActivePlayerCount() {
        int count = 0;

        for (Player player : players) {
            if (!player.isEliminated()) {
                count++;
            }
        }

        return count;
    }

    public synchronized List<Player> getActivePlayers() {
        List<Player> activePlayers = new ArrayList<>();

        for (Player player : players) {
            if (!player.isEliminated()) {
                activePlayers.add(player);
            }
        }

        return List.copyOf(activePlayers);
    }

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

    public synchronized int getTurnDurationSeconds() {
        return turnDurationSeconds;
    }

    public synchronized int getTurnRemainingSeconds() {
        return turnTimer == null
                ? 0
                : turnTimer.getRemainingSeconds();
    }

    public void addTurnTimeListener(Consumer<Integer> listener) {
        turnTimeListeners.add(
                Objects.requireNonNull(listener)
        );

        listener.accept(getTurnRemainingSeconds());
    }

    public void removeTurnTimeListener(Consumer<Integer> listener) {
        turnTimeListeners.remove(listener);
    }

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

    private synchronized void stopTurnTimer() {
        if (turnTimer != null) {
            TurnTimerThread previousTimer = turnTimer;
            turnTimer = null;

            previousTimer.stopTimer();
        }
    }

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

    public synchronized void pauseTurnTimer() {
        if (turnTimer != null) {
            turnTimer.pauseTimer();
        }
    }

    public synchronized void resumeTurnTimer() {
        if (turnTimer != null) {
            turnTimer.resumeTimer();
        }
    }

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

    public synchronized void nextTurn() {
        nextTurn(true);
    }

    public synchronized void nextTurn(boolean startTimer) {
        if (!isRunning()) {
            return;
        }

        if (requiresAccusation()) {
            return;
        }

        advanceTurn(startTimer);
    }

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

    public synchronized void finishAdministratively(Player winner) {
        if (!isRunning()) throw new IllegalStateException("No active match.");
        if (winner != null && (!players.contains(winner) || winner.isEliminated())) {
            throw new IllegalArgumentException("Winner is not an active player.");
        }
        gameState.setWinner(winner);
        finishGame("Match ended by administrator.");
    }

    public synchronized void closeGame() {
        if (gameIsOver) {
            return;
        }

        finishGame("Game closed.");
    }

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

    public synchronized List<Room> getRooms() {
        return List.copyOf(rooms);
    }

    public synchronized List<Actor> getActors() {
        return List.copyOf(actors);
    }

    public synchronized List<Weapon> getWeapons() {
        return List.copyOf(weapons);
    }

    public synchronized List<Card> getDeck() {
        return List.copyOf(deck);
    }

    public synchronized List<Card> getClues() {
        return List.copyOf(clues);
    }

    public synchronized List<Card> getSolutionCards() {
        if (!initialized) {
            throw new IllegalStateException(
                    "Game has not been initialized."
            );
        }

        return List.copyOf(solutionList);
    }

    public synchronized List<Card> getSolution() {
        if (!gameIsOver) {
            throw new IllegalStateException(
                    "The solution cannot be revealed before the game ends."
            );
        }

        return List.copyOf(solutionList);
    }

    public synchronized List<Player> getPlayers() {
        return List.copyOf(players);
    }

    public synchronized Player getCurrentPlayer() {
        return currentPlayer;
    }

    public synchronized Player getWinner() {
        return gameState == null
                ? null
                : gameState.getWinner();
    }

    public synchronized boolean isGameOver() {
        return gameIsOver;
    }

    public synchronized boolean isInitialized() {
        return initialized;
    }

    public synchronized GameState getGameState() {
        return gameState;
    }

    public synchronized RoundManager getRoundManager() {
        return roundManager;
    }

    public synchronized MoveValidator getMoveValidator() {
        return moveValidator;
    }

    public synchronized BoardLayout getBoard() {
        return board;
    }

    public Dice getDice() {
        return dice;
    }

    public GameHistory getGameHistory() {
        return gameHistory;
    }

    public StatisticsManager getStatisticsManager() {
        return statisticsManager;
    }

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

    public synchronized void startEventProcessor() {
        if (gameIsOver
                || eventProcessor != null && eventProcessor.isAlive()) {
            return;
        }

        eventProcessor = new GameEventProcessorThread();
        eventProcessor.start();
    }

    public synchronized void stopEventProcessor() {
        if (eventProcessor != null) {
            eventProcessor.stopProcessor();
            eventProcessor = null;
        }
    }
}