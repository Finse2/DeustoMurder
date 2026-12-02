
package Networking.match;

import Networking.common.GameActionType;
import Networking.packets.GameActionPacket;
import Networking.Client;
import Networking.packets.GameStartPacket;
import game.core.Game;
import game.core.GameSetup;
import model.Piece;
import model.Actor;
import model.Card;
import model.Player;
import model.Room;
import model.Weapon;
import ui.chat.Chat;
import ui.noir.NoirToastManager;
import ui.match.BoardLayout;
import ui.match.cardDisplayer.PlayersCardsRenderer;
import ui.match.inGameScreen.GameActionsPanel;
import ui.match.inGameScreen.InGameScreen;
import utils.AllPaths.DefaultCardModels.ActorsData;
import utils.AllPaths.DefaultCardModels.RoomsData;
import utils.AllPaths.DefaultCardModels.WeaponsData;

import game.turns.DicePathfinder;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;


import javax.swing.SwingUtilities;

import java.awt.Color;
import java.awt.Point;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class PlayableMatchController implements AutoCloseable {

    private enum Step {
        WAIT_ROLL,
        WAIT_DICE_RESULT,
        ANIMATING_DICE,
        MOVING,
        WAIT_MOVE_RESULT,
        ANIMATING_MOVE,
        FINISHED,
        WAIT_TURN_RESULT,
        OVER
    }

    private final Game game;
    private final Client client;
    private final InGameScreen screen;
    private final BoardLayout board;
    private final PlayersCardsRenderer hand;
    private final Chat chat;
    private final GameActionsPanel actions;
    private final List<Player> players = new ArrayList<>();
    private final List<Card> publicClues = new ArrayList<>();
    private final int localPlayerID;

    private Step step = Step.WAIT_ROLL;
    private Player displayedPlayer;
    private Map<Point, Integer> reachable = Map.of();
    private int rolledTotal;
    private int currentPlayerID = -1;
    private Player localPlayer;
    private boolean closed;
    private boolean initialized;
    private int firstDie;
    private int secondDie;
    private Point lastHoveredTile;
    private MouseAdapter boardMouseListener;
    private Step previousStep;
    private int remainingTurnSeconds = 90;
    private int totalTurnSeconds = 90;

    private final ArrayDeque<GameActionPacket> pendingActions =
            new ArrayDeque<>();

    public PlayableMatchController(
            Game game,
            Client client,
            InGameScreen screen,
            BoardLayout board,
            PlayersCardsRenderer hand,
            Chat chat
    ) {
        this.game = Objects.requireNonNull(game);
        this.client = Objects.requireNonNull(client);
        this.screen = Objects.requireNonNull(screen);
        this.board = Objects.requireNonNull(board);
        this.hand = Objects.requireNonNull(hand);
        this.chat = Objects.requireNonNull(chat);
        this.actions = screen.getActionsPanel();
        this.localPlayerID = client.getPlayerID();
        actions.setOnDiceRequested(this::requestRoll);
        actions.setOnDiceRolled(this::diceFinished);
        actions.setOnEndTurnRequested(this::requestEndTurn);

        installBoardListeners();
    }

    private Player findPlayer(int playerID) {
        for (Player player : players) {
            if (player.getPlayerID() == playerID) {
                return player;
            }
        }
        return null;
    }

    private Card decodeCard(GameStartPacket.CardData data) {
        switch (data.type()) {
            case "Actor" -> {
                for (Actor actor : GameSetup.createActors()) {
                    if (actor.getName().equals(data.name())) {
                        return actor;
                    }
                }
            }
            case "Room" -> {
                for (Room room : GameSetup.createRooms()) {
                    if (room.getName().equals(data.name())) {
                        return room;
                    }
                }
            }
            case "Weapon" -> {
                for (Weapon weapon : GameSetup.createWeapons()) {
                    if (weapon.getName().equals(data.name())) {
                        return weapon;
                    }
                }
            }
        }
        throw new IllegalArgumentException(
                "Unknown card: " + data.name()
        );
    }

    private void decorateDealtCards() {
        if (localPlayer == null) {
            return;
        }
        decorateCards(localPlayer.getCards());
    }

    private void decorateCards(List<Card> cards) {
        for (Card card : cards) {
            if (card instanceof Actor actor) {
                for (ActorsData data : ActorsData.values()) {
                    if (!data.getName().equalsIgnoreCase(actor.getName())) {
                        continue;
                    }
                    card.setNameToRender(data.getName());
                    card.setRenderImages(
                            data.getMainBackgroundImage(),
                            data.getFrontCircleImage()
                    );
                    card.setCardBackGroundColor(
                            data.getColor().darker().darker()
                    );
                    break;
                }
            } else if (card instanceof Weapon weapon) {
                for (WeaponsData data : WeaponsData.values()) {
                    if (!data.getName().equalsIgnoreCase(weapon.getName())) {
                        continue;
                    }
                    card.setNameToRender(data.getName());
                    card.setRenderImages(
                            data.getMainBackgroundImage(),
                            data.getFrontCircleImage()
                    );
                    card.setCardBackGroundColor(new Color(60, 35, 25));
                    break;
                }
            } else if (card instanceof Room room) {
                RoomsData data = RoomsData.fromRoomName(room.getName());
                card.setNameToRender(room.getName());
                card.setRenderImages(
                        data.getMainBackgroundImage(),
                        data.getFrontCircleImage()
                );
                card.setCardBackGroundColor(new Color(20, 50, 70));
            }
        }
    }

    private void initializePublicClues(GameStartPacket packet) {
        publicClues.clear();
        for (GameStartPacket.CardData data : packet.getClues()) {
            publicClues.add(decodeCard(data));
        }

        decorateCards(publicClues);
        screen.setPublicClues(publicClues);

        System.out.println(
                "[MATCH] Public clues received: " + publicClues.size()
        );
    }

    private void refreshLocalHand() {
        if (localPlayer == null || closed) {
            return;
        }
        hand.setCards(localPlayer.getCards().toArray());
        screen.updateEvidenceCount(localPlayer.getCards().size());
    }

    private boolean isCurrentTurn() {
        return !closed
                && localPlayerID == currentPlayerID
                && step != Step.OVER
                && remainingTurnSeconds > 0;
    }

    private void requestRoll() {
        if (!isCurrentTurn() || step != Step.WAIT_ROLL) {
            return;
        }

        step = Step.WAIT_DICE_RESULT;

        actions.getDiceButton().setEnabled(false);

        screen.getTurnHUD().setPhase("WAITING FOR DICE");

        try {
            client.sendGameAction(GameActionType.ROLL_DICE, 0, 0
            );
        } catch (IllegalStateException e) {
            step = Step.WAIT_ROLL;

            actions.getDiceButton().setEnabled(
                    client.isConnected());

            screen.getTurnHUD().setPhase("CONNECTION ERROR");

            chat.addSystemMessage("Unable to request the dice roll.");
        }
    }



    private void requestEndTurn() {
        if (!initialized || !isCurrentTurn() || board.isMovementAnimating()) {
            return;
        }

        if (step != Step.FINISHED && step != Step.MOVING) {
            return;
        }

        previousStep = step;
        step = Step.WAIT_TURN_RESULT;

        actions.getEndTurnButton().setEnabled(false);
        actions.getDiceButton().setEnabled(false);
        actions.getAccusationButton().setEnabled(false);

        lastHoveredTile = null;

        board.clearPreviewPath();
        board.setReachableTiles(java.util.Set.of());

        screen.getTurnHUD().setPhase("ENDING TURN");

        try {
            client.sendGameAction(
                    GameActionType.END_TURN, 0, 0);
        } catch (IllegalStateException e) {restoreEndTurnState();

            screen.getTurnHUD().setPhase("CONNECTION ERROR");

            chat.addSystemMessage("Unable to end your turn.");
        }
    }

    private void restoreEndTurnState() {
        if (closed || step != Step.WAIT_TURN_RESULT) {
            return;
        }

        step = previousStep != null ? previousStep : Step.FINISHED;

        previousStep = null;

        if (step == Step.MOVING) {
            updateReachableTiles();
        } else {
            screen.getTurnHUD().setPhase("MOVEMENT COMPLETED");
        }

        actions.getEndTurnButton().setEnabled(
                isCurrentTurn() && client.isConnected()
        );
    }


    public void handleGameAction(GameActionPacket packet) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> handleGameAction(packet));
            return;
        }

        if (closed || !initialized || packet == null || packet.getActionType() == null) {
            return;
        }
        if (packet.getActionType() == GameActionType.TURN_TIMER_UPDATE) {
            boolean turnChangePending = pendingActions.stream().anyMatch(action -> action.getActionType() == GameActionType.TURN_CHANGED);
            if (!turnChangePending
                    && packet.getPlayerID() == currentPlayerID) {
                applyTimerUpdate(
                        packet.getPlayerID(),
                        packet.getX(),
                        packet.getY()
                );
                return;
            }
            GameActionPacket last = pendingActions.peekLast();
            if (last != null
                    && last.getActionType() == GameActionType.TURN_TIMER_UPDATE
                    && last.getPlayerID() == packet.getPlayerID()) {
                pendingActions.removeLast();
            }
        }

        pendingActions.addLast(packet);
        processPendingActions();
    }


    private void processPendingActions() {
        while (!closed && !pendingActions.isEmpty()) {
            if (step == Step.ANIMATING_DICE || step == Step.ANIMATING_MOVE) {
                return;
            }

            GameActionPacket packet = pendingActions.removeFirst();

            switch (packet.getActionType()) {
                case DICE_RESULT -> applyDiceResult(
                        packet.getPlayerID(),
                        packet.getX(),
                        packet.getY()
                );

                case MOVE_ACCEPTED -> applyMovement(
                        packet.getPlayerID(),
                        packet.getX(),
                        packet.getY()
                );
                case MOVE_REJECTED -> rejectMovement(
                        packet.getPlayerID()
                );
                case TURN_CHANGED -> applyTurnChange(
                        packet.getPlayerID(),
                        packet.getX(),
                        packet.getY() == 1
                );
                case END_TURN_REJECTED -> {
                    if (packet.getPlayerID() == localPlayerID
                            && step == Step.WAIT_TURN_RESULT) {
                        restoreEndTurnState();
                        chat.addSystemMessage("The server rejected your end turn request.");
                    }
                }
                case TURN_TIMER_UPDATE -> applyTimerUpdate(
                        packet.getPlayerID(),
                        packet.getX(),
                        packet.getY()
                );
                default -> {}
            }
        }
    }


    private void applyDiceResult(
            int playerID,
            int first,
            int second
    ) {
        if (closed || playerID != currentPlayerID) {
            return;
        }

        if (step != Step.WAIT_ROLL && step != Step.WAIT_DICE_RESULT) {
            return;
        }

        if (first < 1 || first > 6 || second < 1 || second > 6) {
            return;
        }

        firstDie = first;
        secondDie = second;
        rolledTotal = first + second;

        step = Step.ANIMATING_DICE;

        actions.getDiceButton().setEnabled(false);

        screen.getTurnHUD().setPhase("ROLLING DICE");

        screen.getDiceRollPanel().playServerRoll(
                firstDie,
                secondDie
        );
    }


    private void diceFinished(int first, int second) {
        if (closed || step != Step.ANIMATING_DICE) {
            return;
        }

        if (first != firstDie || second != secondDie) {
            System.err.println("[MATCH] Invalid animation result.");

        }

        rolledTotal = firstDie + secondDie;

        screen.getTurnHUD().setDiceResult(
                firstDie,
                secondDie
        );

        step = Step.MOVING;

        Player current = findPlayer(currentPlayerID);

        if (current != null) {
            chat.addSystemMessage(
                    current.getName() + " rolled "
                            + firstDie + " + "
                            + secondDie + " = "
                            + rolledTotal
            );

            screen.showNotification(
                    NoirToastManager.Type.INFO,
                    "DICE ROLLED",
                    current.getName() + " rolled "
                            + firstDie + " + "
                            + secondDie + " = "
                            + rolledTotal
            );
        }

        if (isCurrentTurn()) {
            updateReachableTiles();
        } else {
            reachable = Map.of();
            board.setReachableTiles(reachable.keySet());
            screen.getTurnHUD().setPhase("WAITING FOR PLAYER");
        }

        System.out.println("[MATCH] Dice result: "
                + firstDie + " + "
                + secondDie + " = "
                + rolledTotal
        );
        SwingUtilities.invokeLater(this::processPendingActions);
    }




    private void updateReachableTiles() {
        reachable = Map.of();
        lastHoveredTile = null;
        board.clearPreviewPath();

        if (closed || !isCurrentTurn() || step != Step.MOVING) {board.setReachableTiles(reachable.keySet());
            return;
        }

        Player current = findPlayer(currentPlayerID);

        if (current == null) {board.setReachableTiles(reachable.keySet());
            return;
        }

        reachable = DicePathfinder.distances(
                board,
                current.getPiece(),
                rolledTotal
        );

        board.setReachableTiles(reachable.keySet());

        actions.getEndTurnButton().setEnabled(isCurrentTurn());

        System.out.println("[MATCH] Reachable tiles: " + reachable.size()
        );

        if (reachable.isEmpty()) {
            step = Step.FINISHED;

            screen.getTurnHUD().setRemainingMoves(0);
            screen.getTurnHUD().setPhase("NO AVAILABLE MOVES");

            screen.showNotification(
                    NoirToastManager.Type.WARNING,
                    "NO AVAILABLE MOVES",
                    "There are no reachable tiles."
            );

            chat.addSystemMessage("There are no available destinations.");
            return;
        }

        screen.getTurnHUD().setPhase("SELECT DESTINATION");

        chat.addSystemMessage("Select a highlighted tile to move.");
    }



    private void installBoardListeners() {
        if (boardMouseListener != null) {
            return;
        }
        boardMouseListener = new MouseAdapter() {

            @Override
            public void mouseClicked(MouseEvent event) {
                if (!SwingUtilities.isLeftMouseButton(event)) {
                    return;
                }
                Point pixel = SwingUtilities.convertPoint(
                        event.getComponent(),
                        event.getPoint(),
                        board
                );
                Point destination = board.pixelToTile(pixel);
                selectDestination(destination);
            }

            @Override
            public void mouseMoved(MouseEvent event) {
                Point pixel = SwingUtilities.convertPoint(
                        event.getComponent(),
                        event.getPoint(),
                        board
                );

                Point destination = board.pixelToTile(pixel);
                previewDestination(destination);
            }

            @Override
            public void mouseExited(MouseEvent event) {
                Point pixel = SwingUtilities.convertPoint(
                        event.getComponent(),
                        event.getPoint(),
                        board
                );

                if (board.pixelToTile(pixel) == null) {
                    lastHoveredTile = null;
                    board.clearPreviewPath();
                }
            }
        };

        registerBoardListeners(board);
    }


    private void registerBoardListeners(Component component) {
        component.addMouseListener(boardMouseListener);
        component.addMouseMotionListener(boardMouseListener);

        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                registerBoardListeners(child);
            }
        }
    }


    private void previewDestination(Point destination) {
        if (!initialized
                || !isCurrentTurn()
                || step != Step.MOVING
                || !board.isHighlightMovesEnabled()
                || board.isMovementAnimating()
                || destination == null
                || !reachable.containsKey(destination)) {

            lastHoveredTile = null;
            board.clearPreviewPath();
            return;
        }

        if (destination.equals(lastHoveredTile)) {
            return;
        }

        Player current = findPlayer(currentPlayerID);

        if (current == null) {
            lastHoveredTile = null;
            board.clearPreviewPath();
            return;
        }

        List<Point> path = DicePathfinder.findPath(
                board,
                current.getPiece(),
                destination,
                rolledTotal
        );

        lastHoveredTile = new Point(destination);
        board.setPreviewPath(path);
    }



    private void selectDestination(Point destination) {
        if (!initialized
                || !isCurrentTurn()
                || step != Step.MOVING
                || board.isMovementAnimating()
                || destination == null) {
            return;
        }

        if (!reachable.containsKey(destination)) {
            screen.showNotification(
                    NoirToastManager.Type.WARNING,
                    "INVALID MOVE",
                    "This destination is not reachable."
            );
            return;
        }

        step = Step.WAIT_MOVE_RESULT;
        lastHoveredTile = null;
        actions.getEndTurnButton().setEnabled(false);

        board.clearPreviewPath();
        board.setReachableTiles(java.util.Set.of());

        screen.getTurnHUD().setPhase("VALIDATING MOVEMENT");

        try {
            client.sendGameAction(
                    GameActionType.MOVE_PLAYER,
                    destination.x,
                    destination.y
            );

            System.out.println("[MATCH] Requested destination: " + destination.x + ", " + destination.y);

        } catch (IllegalStateException e) {
            step = Step.MOVING;
            actions.getEndTurnButton().setEnabled(
                    isCurrentTurn() && client.isConnected()
            );
            board.setReachableTiles(reachable.keySet());
            screen.getTurnHUD().setPhase("CONNECTION ERROR");

            chat.addSystemMessage("Unable to request movement.");
        }
    }


    private void rejectMovement(int playerID) {
        if (closed
                || playerID != localPlayerID
                || step != Step.WAIT_MOVE_RESULT) {
            return;
        }

        step = Step.MOVING;
        lastHoveredTile = null;

        board.clearPreviewPath();
        updateReachableTiles();

        screen.showNotification(
                NoirToastManager.Type.WARNING,
                "MOVEMENT REJECTED",
                "The server rejected your movement."
        );
    }


    private void applyMovement(int playerID, int x, int y) {
        if (closed || !initialized || playerID != currentPlayerID) {
            return;
        }

        if (step != Step.MOVING
                && step != Step.WAIT_MOVE_RESULT
                && step != Step.ANIMATING_DICE) {
            return;
        }

        Player player = findPlayer(playerID);

        if (player == null) {
            return;
        }

        Piece piece = player.getPiece();
        Point origin = new Point(piece.getX(), piece.getY());
        Point destination = new Point(x, y);

        if (origin.equals(destination)) {
            return;
        }

        if (!board.canMovePiece(piece, x, y)) {
            System.err.println("[MATCH] Board state mismatch.");
            screen.getTurnHUD().setPhase("SYNCHRONIZATION ERROR");
            return;
        }

        List<Point> path = DicePathfinder.findPath(
                board,
                piece,
                destination,
                rolledTotal
        );

        step = Step.ANIMATING_MOVE;
        reachable = Map.of();
        lastHoveredTile = null;

        board.clearPreviewPath();
        board.setReachableTiles(reachable.keySet());

        actions.getDiceButton().setEnabled(false);
        actions.getEndTurnButton().setEnabled(false);
        actions.getAccusationButton().setEnabled(false);

        screen.getTurnHUD().setPhase("MOVING");

        Runnable onFinished = () -> finishMovement(
                player,
                origin,
                destination
        );

        if (path.size() < 2) {
            onFinished.run();
            return;
        }

        board.animatePieceMovement(
                piece,
                path,
                onFinished
        );
    }


    private void finishMovement(
            Player player,
            Point origin,
            Point destination
    ) {
        if (closed || step != Step.ANIMATING_MOVE) {
            return;
        }

        board.movePiece(
                player.getPiece(),
                origin.x,
                origin.y,
                destination.x,
                destination.y
        );

        step = Step.FINISHED;
        reachable = Map.of();
        lastHoveredTile = null;
        actions.getEndTurnButton().setEnabled(isCurrentTurn());

        board.setReachableTiles(reachable.keySet());
        board.clearPreviewPath();

        screen.getTurnHUD().setRemainingMoves(0);

        chat.addSystemMessage(
                player.getName() + " moved to ("
                        + destination.x + ", "
                        + destination.y + ")."
        );

        if (isCurrentTurn()) {
            screen.getTurnHUD().setPhase("MOVEMENT COMPLETED");

            screen.showNotification(
                    NoirToastManager.Type.INFO,
                    "MOVEMENT COMPLETED",
                    "Your detective has reached the destination."
            );
        } else {
            screen.getTurnHUD().setPhase("WAITING FOR PLAYER");
        }

        System.out.println("[MATCH] Movement completed: "
                + player.getName()
                + " -> (" + destination.x
                + ", " + destination.y + ")");

        SwingUtilities.invokeLater(this::processPendingActions);
    }


    private void beginTurn() {
        if (closed) {
            return;
        }

        Player current = findPlayer(currentPlayerID);

        if (current == null) {
            throw new IllegalStateException("Current player not found: " + currentPlayerID);
        }

        board.cancelMovementAnimation();
        actions.clearDiceResult();
        previousStep = null;
        lastHoveredTile = null;
        board.clearPreviewPath();

        displayedPlayer = current;

        firstDie = 0;
        secondDie = 0;
        rolledTotal = 0;

        reachable = Map.of();
        step = Step.WAIT_ROLL;

        board.setReachableTiles(reachable.keySet());

        actions.getEndTurnButton().setEnabled(false);
        actions.getAccusationButton().setEnabled(false);
        actions.getDiceButton().setEnabled(isCurrentTurn());

        screen.updateMockPlayers(players, current);

        screen.getTurnHUD().startTurn(current.getName());

        remainingTurnSeconds = totalTurnSeconds;

        screen.getTurnHUD().updateTimer(
                remainingTurnSeconds,
                totalTurnSeconds
        );

        screen.setTitle("DeustoMurder | " + current.getName() + "'s turn");

        if (isCurrentTurn()) {
            screen.getTurnHUD().setPhase("ROLL THE DICE");
            chat.addSystemMessage("It's your turn, Detective. Get ready to roll the dice.");
        } else {
            screen.getTurnHUD().setPhase("WAITING FOR PLAYER");
            chat.addSystemMessage("It's " + current.getName() + "'s turn."
            );
        }
    }

    private void applyTurn(int playerID) {
        if (closed) {
            return;
        }

        Player nextPlayer = findPlayer(playerID);

        if (nextPlayer == null) {
            throw new IllegalArgumentException("Unknown player: " + playerID
            );
        }
        currentPlayerID = playerID;
        beginTurn();
    }



    private void applyTurnChange(
            int nextPlayerID,
            int previousPlayerID,
            boolean timeExpired
    ) {
        if (closed || !initialized || previousPlayerID != currentPlayerID) {
            return;
        }

        Player next = findPlayer(nextPlayerID);

        if (next == null) {
            System.err.println("[MATCH] Unknown next player: " + nextPlayerID);
            return;
        }

        Player previous = findPlayer(previousPlayerID);

        if (previous != null) {
            if (timeExpired) {
                chat.addSystemMessage(
                        previous.getName() + " ran out of time."
                );

                if (previousPlayerID == localPlayerID) {
                    screen.showNotification(
                            NoirToastManager.Type.WARNING,
                            "TIME EXPIRED",
                            "Your turn has ended."
                    );
                }
            } else {
                chat.addSystemMessage(
                        previous.getName() + " has ended their turn."
                );
            }
        }

        previousStep = null;

        applyTurn(nextPlayerID);

        System.out.println("[MATCH] New current player: " + next.getName());
    }

    private void applyTimerUpdate(
            int playerID,
            int remainingSeconds,
            int totalSeconds
    ) {
        if (closed || !initialized
                || playerID != currentPlayerID
                || totalSeconds <= 0) {
            return;
        }

        totalTurnSeconds = totalSeconds;

        remainingTurnSeconds = Math.max(0, Math.min(remainingSeconds, totalSeconds));

        screen.getTurnHUD().updateTimer(
                remainingTurnSeconds,
                totalTurnSeconds
        );

        if (remainingTurnSeconds == 0) {
            actions.getDiceButton().setEnabled(false);
            actions.getEndTurnButton().setEnabled(false);
            actions.getAccusationButton().setEnabled(false);

            lastHoveredTile = null;

            board.clearPreviewPath();
            board.setReachableTiles(java.util.Set.of());

            screen.getTurnHUD().setPhase("TURN EXPIRED");
        }
    }

    public void initializeMatch(GameStartPacket packet) {
        if (closed || initialized) {
            return;
        }

        players.clear();
        players.addAll(game.getPlayers());

        currentPlayerID = packet.getCurrentPlayerID();

        localPlayer = findPlayer(localPlayerID);
        displayedPlayer = findPlayer(currentPlayerID);

        if (localPlayer == null) {
            throw new IllegalStateException("Local player not found.");
        }

        if (displayedPlayer == null) {
            throw new IllegalStateException("Current player not found.");
        }

        List<Card> receivedCards = new ArrayList<>();

        for (GameStartPacket.CardData data : packet.getCards()) {
            receivedCards.add(decodeCard(data));
        }

        localPlayer.setCards(receivedCards);

        decorateDealtCards();
        refreshLocalHand();
        initializePublicClues(packet);

        initialized = true;

        applyTurn(packet.getCurrentPlayerID());

        System.out.println("[MATCH] Local player: " + localPlayerID);
        System.out.println("[MATCH] Current player: " + currentPlayerID);
        System.out.println("[MATCH] Cards received: " + receivedCards.size());
        System.out.println("[MATCH] Is my turn: " + isCurrentTurn());
    }



    private void uninstallBoardListeners() {
        if (boardMouseListener == null) {
            return;
        }
        removeBoardListeners(board);
        boardMouseListener = null;
        lastHoveredTile = null;
        board.clearPreviewPath();
    }

    private void removeBoardListeners(Component component) {
        component.removeMouseListener(boardMouseListener);
        component.removeMouseMotionListener(boardMouseListener);

        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                removeBoardListeners(child);
            }
        }
    }


    @Override
    public void close() {
        if (closed) {
            return;
        }

        closed = true;
        uninstallBoardListeners();
        step = Step.OVER;

        rolledTotal = 0;
        reachable = Map.of();
        displayedPlayer = null;
        currentPlayerID = -1;

        board.cancelMovementAnimation();
        board.setReachableTiles(reachable.keySet());
        board.setActivePlayer(null);

        actions.getDiceButton().setEnabled(false);
        actions.getEndTurnButton().setEnabled(false);
        actions.getAccusationButton().setEnabled(false);

        actions.setOnDiceRequested(null);
        actions.setOnDiceRolled(null);

        screen.getTurnHUD().startTurn(null);
        screen.getTurnHUD().setPhase("MATCH CLOSED");

        pendingActions.clear();
        previousStep = null;
        actions.setOnEndTurnRequested(null);

        remainingTurnSeconds = 0;
        screen.getTurnHUD().updateTimer(0, totalTurnSeconds);
    }

}
