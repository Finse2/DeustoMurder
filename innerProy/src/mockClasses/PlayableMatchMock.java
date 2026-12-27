package mockClasses;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

import activation.Screen.Lobby.LobbyRoster;
import game.core.Game;
import game.core.GameSetup;
import game.core.GameStartResult;
import game.history.GameEvent;
import game.turns.DicePathfinder;
import model.Actor;
import model.Card;
import model.Piece;
import model.Player;
import model.Room;
import model.Weapon;
import model.board.BoardFactory;
import model.board.RawPiece;
import model.board.Tile;
import ui.noir.NoirToastManager;
import ui.SoundEffect;
import ui.chat.Chat;
import ui.match.AccusationCard;
import ui.match.BoardLayout;
import ui.match.cardDisplayer.PlayersCardsRenderer;
import ui.match.cardDisplayer.PlayersHandsRendererHeader;
import ui.match.inGameScreen.GameActionsPanel;
import ui.match.inGameScreen.InGameScreen;
import utils.AllPaths.DefaultCardModels.ActorsData;
import utils.AllPaths.DefaultCardModels.RoomsData;
import utils.AllPaths.DefaultCardModels.WeaponsData;

/**
 * Mock de una partida LOCAL. Los cuatro personajes son simulados y la misma
 * persona controla cada uno cuando le toca. No utiliza sockets ni servidores.
 *
 * Secuencia: jugadores se unen -> reparto -> tirada (5 s sin tocar = automatica)
 * -> clic en casilla verde -> boton Pasar turno -> siguiente jugador.
 */
public final class PlayableMatchMock {

    /**
     * Returns the last invalid move notification.
     * Reads <code>lastInvalidMoveNotification</code>.
     *
     * @return the last invalid move notification
     */
    public long getLastInvalidMoveNotification() {
        return lastInvalidMoveNotification;
    }

    /**
     * Sets the last invalid move notification.
     * Updates <code>this.lastInvalidMoveNotification</code>.
     *
     * @param lastInvalidMoveNotification last invalid move notification (<code>long</code>)
     */
    public void setLastInvalidMoveNotification(long lastInvalidMoveNotification) {
        this.lastInvalidMoveNotification = lastInvalidMoveNotification;
    }

    /**
     * Enumerates the supported step.
     */
    private enum Step {
        /** Enumeration value for joining. */
        JOINING,
        /** Enumeration value for wait roll. */
        WAIT_ROLL,
        /** Enumeration value for animating. */
        ANIMATING,
        /** Enumeration value for moving. */
        MOVING,
        /** Enumeration value for movement animating. */
        MOVEMENT_ANIMATING,
        /** Enumeration value for finished. */
        FINISHED
    }

    /** Game stored as <code>Game</code>. */
    private final Game game = new Game();
    /** Players stored as <code>List&lt;Player&gt;</code>. */
    private final List<Player> players = new ArrayList<>();
    /** Connected stored as <code>List&lt;Player&gt;</code>. */
    private final List<Player> connected = new ArrayList<>();
    /** Board stored as <code>BoardLayout</code>. */
    private final BoardLayout board;
    /** Chat stored as <code>Chat</code>. */
    private final Chat chat;
    /** Hand stored as <code>PlayersCardsRenderer</code>. */
    private final PlayersCardsRenderer hand;
    /** Screen stored as <code>InGameScreen</code>. */
    private final InGameScreen screen;
    /** Actions stored as <code>GameActionsPanel</code>. */
    private final GameActionsPanel actions;
    /** Step stored as <code>Step</code>. */
    private Step step = Step.JOINING;
    /** Rolled total stored as <code>int</code>. */
    private int rolledTotal;
    /** Reachable stored as <code>Map&lt;Point, Integer&gt;</code>. */
    private Map<Point, Integer> reachable = Map.of();
    /** Entered room this move stored as <code>Room</code>. */
    private Room enteredRoomThisMove;
    /** Last invalid move notification stored as <code>long</code>. */
    private long lastInvalidMoveNotification = 0;
    /** Last hovered tile stored as <code>Point</code>. */
    private Point lastHoveredTile;
    /** Displayed player stored as <code>Player</code>. */
    private Player displayedPlayer;
    /** Turn sync timer stored as <code>Timer</code>. */
    private final Timer turnSyncTimer = new Timer(100, event -> synchronizeTurn());


    /**
     * Creates a new <code>PlayableMatchMock</code>.
     */
    public PlayableMatchMock() {
        List<Actor> actors = GameSetup.createActors().subList(0, 4);
        int[][] startPositions = {{0, 5}, {22, 5}, {22, 15}, {0, 16}};
        RawPiece[] raw = new RawPiece[actors.size()];

        for (int i = 0; i < actors.size(); i++) {
            Player player = new Player(actors.get(i), new ArrayList<>(), i);
            players.add(player);
            game.addPlayer(player);
            raw[i] = new RawPiece(player.getPiece(), startPositions[i][0], startPositions[i][1]);
        }

        board = new BoardLayout(BoardLayout.GRID_ROWS, BoardLayout.GRID_COLUMNS,
                BoardFactory.createRawRooms(), raw);
        game.setBoardChangeListener(board::repaint);
        game.setTurnDurationSeconds(150); // Un minuto por turno.

        PlayersHandsRendererHeader[] headers = {
                new PlayersHandsRendererHeader(Actor.class, 0),
                new PlayersHandsRendererHeader(Weapon.class, 0),
                new PlayersHandsRendererHeader(Room.class, 0)
        };

        hand = new PlayersCardsRenderer(headers, new Object[0]);
        chat = new Chat(List.of(), players.getFirst().getName());
        screen = new InGameScreen(board, actors, hand, chat, game.getGameHistory(),new LobbyRoster());
        actions = screen.getActionsPanel();
        actions.showMockEndTurnButton(this::nextTurn);
        actions.getDiceButton().setEnabled(false);
        actions.setOnDiceRequested(this::requestRoll);
        actions.setOnDiceRolled(this::diceFinished);
        actions.setOnAccusationConfirmed(this::handleAccusation);
        actions.getAccusationButton().setEnabled(false);
        screen.updateMockPlayers(connected, null);
        installEntranceListener();
        installBoardClicks();
        screen.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                turnSyncTimer.stop();
                board.cancelMovementAnimation();
                game.closeGame();
            }
        });
        screen.setVisible(true);
        joinPlayersOneByOne();
    }

    /**
     * Handles the accusation.
     *
     * @param selection selection (<code>AccusationCard.AccusationSelection</code>)
     */
    private void handleAccusation(
            AccusationCard.AccusationSelection selection
    ) {

        if (!isCurrentTurn()
                || step != Step.FINISHED) {

            screen.showNotification(
                    NoirToastManager.Type.WARNING,
                    "ACCUSATION UNAVAILABLE",
                    "Finish your movement phase first."
            );

            return;
        }

        Player current = game.getCurrentPlayer();

        if (current == null) return;

        String playerName = current.getName();

        // FIND ORIGINAL ACTOR

        Actor actor = null;

        for (Actor candidate : game.getActors()) {

            if (candidate.getName().equals(
                    selection.actor().getName())) {

                actor = candidate;
                break;
            }
        }

        // FIND ORIGINAL WEAPON

        Weapon weapon = null;

        for (Weapon candidate : game.getWeapons()) {

            if (candidate.getName().equals(
                    selection.weapon().getName())) {

                weapon = candidate;
                break;
            }
        }

        // FIND ORIGINAL ROOM

        Room room = null;

        for (Room candidate : game.getRooms()) {

            if (candidate.getName().equals(
                    selection.room().getName())) {

                room = candidate;
                break;
            }
        }

        // VALIDATE SELECTION

        if (actor == null || weapon == null || room == null
                || !game.getRoundManager().isPlayerTurn(current)) {

            screen.showNotification(
                    NoirToastManager.Type.ERROR,
                    "INVALID ACCUSATION",
                    "The accusation could not be processed."
            );

            return;
        }

        // NOTIFY ACCUSATION

        SoundEffect.playAccusation();
        screen.notifyAccusationMade(playerName);

        // CHECK ACCUSATION

        boolean correct = game.checkAccusation(
                room,
                actor,
                weapon
        );

        // RESULT

        if (correct) {

            SoundEffect.playVictory();
            screen.notifyAccusationCorrect(playerName);

            chat.addSystemMessage(
                    playerName + " has solved the murder!"
            );

        } else {

            SoundEffect.playError();
            screen.notifyAccusationIncorrect(playerName);

            chat.addSystemMessage(
                    playerName + " made an incorrect accusation."
            );
        }

        // GAME FINISHED

        if (game.isGameOver()) {

            board.setReachableTiles(null);

            reachable = Map.of();

            step = Step.FINISHED;

            actions.getDiceButton().setEnabled(false);

            actions.getEndTurnButton().setEnabled(false);

            actions.getAccusationButton().setEnabled(false);

            return;
        }

        // NEXT PLAYER

        synchronized (game) {
            if (isCurrentTurn()) game.nextTurn();
        }
        synchronizeTurn();
    }

    /** Simula que cada jugador entra al lobby por separado, con aviso en chat. */
    private void joinPlayersOneByOne() {

        final int[] index = {0};

        Timer joinTimer = new Timer(650, event -> {

            if (!screen.isDisplayable()) {

                ((Timer) event.getSource()).stop();

                return;
            }

            Player player = players.get(index[0]);

            connected.add(player);

            chat.addParticipant(player.getName());

            chat.addSystemMessage(
                    player.getName()
                            + " has joined the investigation."
            );

            screen.updateMockPlayers(connected, null);

            // CONNECTION NOTIFICATION

            SoundEffect.playPlayerJoined();
            screen.notifyPlayerJoined(player.getName());

            index[0]++;

            // ALL PLAYERS CONNECTED

            if (index[0] == players.size()) {

                ((Timer) event.getSource()).stop();

                startGame();
            }
        });

        joinTimer.setInitialDelay(250);

        joinTimer.start();
    }

    /**
     * Starts the game.
     */
    private void startGame() {
        GameStartResult result = game.startGame();
        if (!result.isSuccessful()) {
            chat.addSystemMessage("Error al iniciar: " + result.getMessage());
            screen.showNotification(NoirToastManager.Type.ERROR, "START FAILED", result.getMessage());
            return;
        }

        // El modelo Game y DeckManager reparten 4 cartas al azar por jugador,
        // reservando antes la solucion. Solo agregamos imagenes para el renderer.
        decorateDealtCards();
        for (Player player : players) {
            chat.addSystemMessage("Se han repartido " + player.getCards().size()
                    + " cartas a " + player.getName() + ".");
        }
        screen.getHistoryPanel().bindTimer(game);
        beginTurn();
        turnSyncTimer.start();
        screen.notifyInvestigationReady(connected.size());
    }

    /** Synchronizes the mock with the backend timer, without advancing it twice. */
    private void synchronizeTurn() {
        if (!screen.isDisplayable() || game.isGameOver()) {
            turnSyncTimer.stop();
            return;
        }
        if (game.getCurrentPlayer() != displayedPlayer) {
            beginTurn();
        }
    }

    /**
     * Reports whether current turn applies.
     *
     * @return whether current turn applies
     */
    private boolean isCurrentTurn() {
        return displayedPlayer != null && !game.isGameOver()
                && screen.isDisplayable()
                && game.getCurrentPlayer() == displayedPlayer;
    }

    /**
     * Performs the begin turn operation.
     */
    private void beginTurn() {
        board.cancelMovementAnimation();
        board.clearPreviewPath();
        lastHoveredTile = null;
        Player current = game.getCurrentPlayer();
        if (current == null || game.isGameOver() || !screen.isDisplayable()) return;
        displayedPlayer = current;
        SoundEffect.playTurnStart();
        rolledTotal = 0;
        step = Step.WAIT_ROLL;
        reachable = Map.of();
        board.setReachableTiles(reachable.keySet());
        hand.setCards(current.getCards().toArray());
        screen.updateEvidenceCount(current.getCards().size());
        screen.updateMockPlayers(connected, current);
        screen.getTurnHUD().startTurn(
                current.getName()
        );
        screen.setTitle("DeustoMurder | " + current.getName() + "'s turn");
        actions.getEndTurnButton().setEnabled(false);
        actions.getDiceButton().setEnabled(false);
        actions.getAccusationButton().setEnabled(false);
        chat.addSystemMessage("Turno de " + current.getName()
                + ": agita los dados. Si no haces nada, "
                + "se lanzan automáticamente en 5 s.");

        // Entra en la animacion al comenzar el turno; el propio DiceRollPanel
        // fuerza el lanzamiento con rebotes tras 5 segundos sin raton.
        Timer autoOpen = new Timer(50, event -> {

            Timer timer = (Timer) event.getSource();

            if (!screen.isDisplayable()
                    || game.isGameOver()
                    || step != Step.WAIT_ROLL
                    || game.getCurrentPlayer() != current) {

                timer.stop();

                return;
            }

            if (screen.isTurnTransitionActive()
                    || screen.getDiceRollPanel().isVisible()
                    || screen.getDiceRollPanel().isHolding()
                    || screen.getDiceRollPanel().isRolling()) {

                return;
            }

            timer.stop();

            actions.getDiceButton().setEnabled(true);

            if (!screen.getDiceRollPanel().isVisible()) {

                actions.showDiceOnTable();
            }
        });

        autoOpen.setInitialDelay(250);

        autoOpen.start();
    }

    /**
     * Performs the request roll operation.
     */
    private void requestRoll() {
        if (step != Step.WAIT_ROLL || !isCurrentTurn()
                || screen.getDiceRollPanel().isHolding()
                || screen.getDiceRollPanel().isRolling()) return;
        step = Step.ANIMATING;
        screen.getTurnHUD().setPhase("ROLLING DICE");
        actions.getDiceButton().setEnabled(false);
        screen.getDiceRollPanel().prepareRoll();
    }

    /**
     * Performs the dice finished operation.
     *
     * @param first first (<code>int</code>)
     * @param second second (<code>int</code>)
     */
    private void diceFinished(int first, int second) {

        if (step != Step.ANIMATING || !isCurrentTurn()) return;

        rolledTotal = first + second;

        screen.getTurnHUD().setDiceResult(first, second);

        Player current = game.getCurrentPlayer();
        if (current == null) return;

        Piece piece = current.getPiece();

        reachable = DicePathfinder.distances(
                board,
                piece,
                rolledTotal
        );

        board.setReachableTiles(reachable.keySet());

        // NOIR NOTIFICATION

        screen.showNotification(
                NoirToastManager.Type.INFO,
                "DICE ROLLED",
                current.getName() + " rolled "
                        + first + " + " + second
                        + " = " + rolledTotal + "."
        );

        chat.addSystemMessage(
                current.getName() + " ha sacado "
                        + first + " + " + second
                        + " = " + rolledTotal
                        + ". Selecciona una casilla alcanzable para moverte."
        );

        step = Step.MOVING;

        if (reachable.isEmpty()) {

            screen.getTurnHUD().setRemainingMoves(0);

            chat.addSystemMessage(
                    "No hay casillas libres alcanzables. Puedes pasar turno."
            );

            screen.showNotification(
                    NoirToastManager.Type.WARNING,
                    "NO AVAILABLE MOVES",
                    "There are no reachable tiles. End your turn."
            );

            step = Step.FINISHED;

            actions.getEndTurnButton().setEnabled(true);
            actions.getAccusationButton().setEnabled(true);
        }
    }

    /** Listener del tablero: al pisar una entrada, salta automaticamente
     *  a la primera casilla azul disponible de la habitacion asociada.
     *  Si no queda espacio, el jugador permanece en la casilla de entrada.
     */
    private void installEntranceListener() {
        board.addEntranceListener(event -> {
            Tile tile = (Tile) event.getSource();
            Piece piece = tile.getPieceOnThisTile();
            Room room = tile.getAccessibleRoom();
            if (piece == null || room == null) return;

            try {
                board.enterRoom(piece, room);
                enteredRoomThisMove = room;
                SoundEffect.playRoomEntrance();
                chat.addSystemMessage(piece.getOwner().getName()
                        + " ha entrado automáticamente en " + room.getName() + ".");
            } catch (IllegalStateException fullRoom) {
                chat.addSystemMessage("No quedan posiciones libres en "
                        + room.getName() + "; la ficha permanece en la entrada.");
            }
        });
    }

    /**
     * Performs the install board clicks operation.
     */
    private void installBoardClicks() {

        MouseAdapter click = new MouseAdapter() {

            @Override
            public void mouseClicked(MouseEvent event) {

                if (!SwingUtilities.isLeftMouseButton(event)
                        || event.isShiftDown()) {
                    return;
                }

                Point inBoard = SwingUtilities.convertPoint(
                        (Component) event.getSource(),
                        event.getPoint(),
                        board
                );

                Point destination = board.pixelToTile(inBoard);

                if (destination != null) {
                    selectDestination(destination);
                }
            }

            @Override
            public void mouseMoved(MouseEvent event) {

                Point inBoard = SwingUtilities.convertPoint(
                        (Component) event.getSource(),
                        event.getPoint(),
                        board
                );

                Point destination = board.pixelToTile(inBoard);

                previewDestination(destination);
            }

            @Override
            public void mouseExited(MouseEvent event) {

                Point inBoard = SwingUtilities.convertPoint(
                        (Component) event.getSource(),
                        event.getPoint(),
                        board
                );

                if (!board.contains(inBoard)) {

                    lastHoveredTile = null;

                    board.clearPreviewPath();
                }
            }
        };

        installClickRecursively(board, click);
    }

    /**
     * Performs the install click recursively operation.
     *
     * @param component component (<code>Component</code>)
     * @param click click (<code>MouseAdapter</code>)
     */
    private void installClickRecursively(
            Component component,
            MouseAdapter click
    ) {

        component.addMouseListener(click);

        component.addMouseMotionListener(click);

        if (component instanceof Container container) {

            for (Component child : container.getComponents()) {

                installClickRecursively(child, click);
            }
        }
    }

    /**
     * Performs the preview destination operation.
     *
     * @param destination destination (<code>Point</code>)
     */
    private void previewDestination(Point destination) {

        if (!isCurrentTurn()
                || !board.isHighlightMovesEnabled()
                || step != Step.MOVING
                || board.isMovementAnimating()
                || destination == null
                || !reachable.containsKey(destination)) {

            lastHoveredTile = null;

            board.clearPreviewPath();

            return;
        }



        Player current = game.getCurrentPlayer();

        if (current == null) {

            lastHoveredTile = null;

            board.clearPreviewPath();

            return;
        }

        lastHoveredTile = new Point(destination);

        List<Point> path = DicePathfinder.findPath(
                board,
                current.getPiece(),
                destination,
                rolledTotal
        );

        board.setPreviewPath(path);
    }


    /**
     * Selects the destination.
     *
     * @param destination destination (<code>Point</code>)
     */
    private void selectDestination(Point destination) {

        if (!isCurrentTurn() || step != Step.MOVING
                || board.isMovementAnimating()) {

            return;
        }

        Integer pathLength = reachable.get(destination);

        // INVALID MOVEMENT

        if (pathLength == null) {

            chat.addSystemMessage(
                    "Movimiento rechazado: destino fuera de alcance, ocupado o bloqueado."
            );

            long now = System.currentTimeMillis();

            if (now - lastInvalidMoveNotification >= 2000) {

                screen.showNotification(
                        NoirToastManager.Type.WARNING,
                        "INVALID MOVE",
                        "Select a reachable, unoccupied tile."
                );

                SoundEffect.playError();
                lastInvalidMoveNotification = now;
            }

            return;
        }

        // CURRENT PLAYER

        Player current = game.getCurrentPlayer();

        if (current == null || game.isGameOver()) return;

        Piece piece = current.getPiece();

        Point origin = new Point(
                piece.getX(),
                piece.getY()
        );

        // FIND BFS PATH

        List<Point> path = DicePathfinder.findPath(
                board,
                piece,
                destination,
                rolledTotal
        );

        if (path.size() < 2) {

            screen.showNotification(
                    NoirToastManager.Type.ERROR,
                    "PATH NOT FOUND",
                    "The selected destination cannot be reached."
            );

            return;
        }

        // PREPARE MOVEMENT

        enteredRoomThisMove = null;
        step = Step.MOVEMENT_ANIMATING;

        screen.getTurnHUD().setPhase("MOVING INVESTIGATOR");

        board.clearPreviewPath();

        lastHoveredTile = null;

        actions.getEndTurnButton().setEnabled(false);

        actions.getAccusationButton().setEnabled(false);

        actions.getDiceButton().setEnabled(false);

        board.setReachableTiles(null);

        // START MOVEMENT ANIMATION

        if (board.isMovementAnimationsEnabled()) {
            SoundEffect.playMovement();
        }

        board.animatePieceMovement(
                piece,
                path,
                () -> {

                    if (!screen.isDisplayable()
                            || game.isGameOver()
                            || game.getCurrentPlayer() != current) {

                        return;
                    }

                    finishMovement(
                            current,
                            piece,
                            origin,
                            destination,
                            path.size() - 1
                    );
                }
        );
    }


    /**
     * Finishes the movement.
     *
     * @param current current (<code>Player</code>)
     * @param piece piece (<code>Piece</code>)
     * @param origin origin (<code>Point</code>)
     * @param destination destination (<code>Point</code>)
     * @param pathLength path length (<code>int</code>)
     */
    private void finishMovement(
            Player current,
            Piece piece,
            Point origin,
            Point destination,
            int pathLength
    ) {

        // EXECUTE REAL MOVEMENT

        board.movePiece(
                piece,
                origin.x,
                origin.y,
                destination.x,
                destination.y
        );

        // CLEAR AVAILABLE MOVEMENTS

        board.setReachableTiles(null);

        reachable = Map.of();

        step = Step.FINISHED;

        // ENABLE GAME ACTIONS

        actions.getEndTurnButton().setEnabled(true);

        actions.getAccusationButton().setEnabled(true);

        screen.getTurnHUD().setRemainingMoves(0);

        // GAME HISTORY

        game.getGameHistory().record(
                GameEvent.Type.PLAYER_MOVED,
                current.getPlayerID(),
                current.getName(),
                "De (" + origin.x + "," + origin.y
                        + ") a (" + piece.getX()
                        + "," + piece.getY()
                        + ") usando " + pathLength
                        + " de " + rolledTotal + " pasos"
        );

        // CHAT HISTORY

        chat.addSystemMessage(
                current.getName() + " se ha movido "
                        + pathLength + " casillas"
                        + (enteredRoomThisMove != null
                        ? " y esta dentro de "
                        + enteredRoomThisMove.getName()
                        : "")
                        + ". Ahora pulsa Pasar turno."
        );

        // MOVEMENT NOTIFICATIONS

        if (enteredRoomThisMove != null) {

            screen.showNotification(
                    NoirToastManager.Type.SUCCESS,
                    "LOCATION ENTERED",
                    current.getName() + " entered "
                            + enteredRoomThisMove.getName() + "."
            );

        } else {

            screen.showNotification(
                    NoirToastManager.Type.SUCCESS,
                    "MOVEMENT COMPLETED",
                    current.getName() + " moved "
                            + pathLength + " tiles."
            );
        }

        screen.showNotification(
                NoirToastManager.Type.INFO,
                "MOVEMENT PHASE COMPLETE",
                "You can now end the turn."
        );
    }



    /**
     * Performs the next turn operation.
     */
    private void nextTurn() {
        if (step != Step.FINISHED || !isCurrentTurn()) return;
        actions.getEndTurnButton().setEnabled(false);
        synchronized (game) {
            if (isCurrentTurn()) game.nextTurn();
        }
        synchronizeTurn();
    }

    /**
     * Performs the decorate dealt cards operation.
     */
    private void decorateDealtCards() {
        List<Room> rooms = GameSetup.createRooms();
        for (Player player : players) {
            for (Card card : player.getCards()) {
                if (card instanceof Actor actor) {
                    for (ActorsData data : ActorsData.values()) {
                        if (!data.getName().equalsIgnoreCase(actor.getName())) continue;
                        card.setNameToRender(data.getName());
                        card.setRenderImages(data.getMainBackgroundImage(), data.getFrontCircleImage());
                        card.setCardBackGroundColor(data.getColor().darker().darker());
                    }
                } else if (card instanceof Weapon weapon) {
                    for (WeaponsData data : WeaponsData.values()) {
                        if (!data.getName().equalsIgnoreCase(weapon.getName())) continue;
                        card.setNameToRender(data.getName());
                        card.setRenderImages(data.getMainBackgroundImage(), data.getFrontCircleImage());
                        card.setCardBackGroundColor(new Color(60, 35, 25));
                    }
                } else if (card instanceof Room room) {
                    int index = 0;
                    for (int i = 0; i < rooms.size(); i++) {
                        if (rooms.get(i).getName().equals(room.getName())) { index = i; break; }
                    }
                    RoomsData[] images = RoomsData.values();
                    RoomsData data = images[index % images.length];
                    card.setNameToRender(room.getName());
                    card.setRenderImages(data.getMainBackgroundImage(), data.getFrontCircleImage());
                    card.setCardBackGroundColor(new Color(20, 50, 70));
                }
            }
        }
    }

    /**
     * Entry point for <code>PlayableMatchMock</code>.
     * Delegates to <code>SwingUtilities.invokeLater</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(PlayableMatchMock::new);
    }
}
