package Networking.match;

import Networking.Client;
import Networking.common.GameActionType;
import Networking.packets.GameActionPacket;
import Networking.packets.GameStartPacket;

import game.core.Game;
import game.core.GameSetup;
import game.turns.DicePathfinder;
import game.turns.TurnRules;

import model.Actor;
import model.Card;
import model.Piece;
import model.Player;
import model.Room;
import model.Weapon;
import model.board.Tile;

import ui.chat.Chat;
import ui.match.AccusationCard;
import ui.match.BoardLayout;
import ui.match.RefutationDialog;
import ui.match.cardDisplayer.PlayersCardsRenderer;
import ui.match.inGameScreen.GameActionsPanel;
import ui.match.inGameScreen.InGameScreen;
import ui.noir.NoirToastManager;

import utils.AllPaths.DefaultCardModels.ActorsData;
import utils.AllPaths.DefaultCardModels.RoomsData;
import utils.AllPaths.DefaultCardModels.WeaponsData;

import javax.swing.SwingUtilities;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

//Clase hecha con ayuda de ChatGPT
public final class PlayableMatchController implements AutoCloseable {

    private enum Step {
        WAIT_ROLL,
        WAIT_DICE_RESULT,
        ANIMATING_DICE,
        MOVING,
        WAIT_MOVE_RESULT,
        ANIMATING_MOVE,
        WAIT_SECRET_PASSAGE,
        WAIT_SUGGESTION,
        WAIT_ACCUSATION,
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

    private final TurnRules turnRules = new TurnRules();

    private final List<Player> players = new ArrayList<>();
    private final List<Card> publicClues = new ArrayList<>();
    private final List<Card> revealedCards = new ArrayList<>();

    private final int localPlayerID;

    private final ArrayDeque<GameActionPacket> pendingActions =
            new ArrayDeque<>();

    private Step step = Step.WAIT_ROLL;
    private Step previousStep;

    private Player displayedPlayer;
    private Player localPlayer;
    private RefutationDialog refutationDialog;
    private int refutationRequestID = -1;

    private Map<Point, Integer> reachable = Map.of();

    private int currentPlayerID = -1;
    private int rolledTotal;
    private int firstDie;
    private int secondDie;

    private int remainingTurnSeconds = 60;
    private int totalTurnSeconds = 60;

    private boolean closed;
    private boolean initialized;
    private boolean adminPaused;

    private Point lastHoveredTile;
    private MouseAdapter boardMouseListener;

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

        actions = screen.getActionsPanel();
        localPlayerID = client.getPlayerID();

        actions.setOnDiceRequested(this::requestRoll);
        actions.setOnDiceRolled(this::diceFinished);
        actions.setOnEndTurnRequested(this::requestEndTurn);

        actions.setOnSuggestionConfirmed(this::requestSuggestion);
        actions.setOnAccusationConfirmed(this::requestAccusation);
        actions.setOnSecretPassageRequested(this::requestSecretPassage);

        installBoardListeners();
        disableActions();
    }

    public void initializeMatch(GameStartPacket packet) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> initializeMatch(packet));
            return;
        }

        if (closed || initialized || packet == null) {
            return;
        }

        players.clear();
        players.addAll(game.getPlayers());

        currentPlayerID = packet.getCurrentPlayerID();

        localPlayer = findPlayer(localPlayerID);
        displayedPlayer = findPlayer(currentPlayerID);

        if (localPlayer == null || displayedPlayer == null) {
            throw new IllegalStateException(
                    "The initial player state is invalid."
            );
        }

        List<Card> receivedCards = new ArrayList<>();

        for (GameStartPacket.CardData data : packet.getCards()) {
            receivedCards.add(decodeCard(data));
        }

        localPlayer.setCards(receivedCards);

        decorateCards(localPlayer.getCards());
        refreshLocalHand();
        initializePublicClues(packet);

        initialized = true;

        beginTurn();

        System.out.println("[MATCH] Local player: " + localPlayerID);
        System.out.println("[MATCH] Current player: " + currentPlayerID);
        System.out.println("[MATCH] Cards received: " + receivedCards.size());
    }

    private Player findPlayer(int playerID) {
        for (Player player : players) {
            if (player.getPlayerID() == playerID) {
                return player;
            }
        }

        return null;
    }

    private String playerName(int playerID) {
        Player player = findPlayer(playerID);

        return player == null
                ? "Unknown detective"
                : player.getName();
    }

    private String getRoomName(Player player) {
        if (player == null
                || player.isEliminated()
                || player.getPiece() == null) {
            return null;
        }

        Piece piece = player.getPiece();

        int x = piece.getX();
        int y = piece.getY();

        if (x < 0
                || x >= BoardLayout.GRID_COLUMNS
                || y < 0
                || y >= BoardLayout.GRID_ROWS) {
            return null;
        }

        Tile tile = board.getTileAt(x, y);

        if (!tile.isRoomPosition() || tile.getRoom() == null) {
            return null;
        }

        return tile.getRoom().getName();
    }

    private Card decodeCard(GameStartPacket.CardData data) {
        switch (data.type()) {
            case "Actor" -> {
                for (Actor actor : GameSetup.createActors()) {
                    if (actor.getName().equalsIgnoreCase(data.name())) {
                        return actor;
                    }
                }
            }

            case "Room" -> {
                for (Room room : GameSetup.createRoomCards()) {
                    if (room.getName().equalsIgnoreCase(data.name())) {
                        return room;
                    }
                }
            }

            case "Weapon" -> {
                for (Weapon weapon : GameSetup.createWeapons()) {
                    if (weapon.getName().equalsIgnoreCase(data.name())) {
                        return weapon;
                    }
                }
            }
        }

        throw new IllegalArgumentException(
                "Unknown card: " + data.name()
        );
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

                    card.setCardBackGroundColor(
                            new Color(60, 35, 25)
                    );

                    break;
                }

            } else if (card instanceof Room room) {

                RoomsData data = RoomsData.fromRoomName(
                        room.getName()
                );

                card.setNameToRender(room.getName());

                card.setRenderImages(
                        data.getMainBackgroundImage(),
                        data.getFrontCircleImage()
                );

                card.setCardBackGroundColor(
                        new Color(20, 50, 70)
                );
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
                "[MATCH] Public clues received: "
                        + publicClues.size()
        );
    }

    private void refreshLocalHand() {
        if (localPlayer == null || closed) {
            return;
        }

        hand.setCards(localPlayer.getCards().toArray());

        screen.updateEvidenceCount(
                localPlayer.getCards().size()
        );
    }

    public List<Card> getRevealedCards() {
        return List.copyOf(revealedCards);
    }

    private boolean hasPendingTurnChange() {
        return pendingActions.stream().anyMatch(packet ->
                packet.getActionType() == GameActionType.TURN_CHANGED
                        || packet.getActionType() == GameActionType.ACCUSATION_CORRECT
                        || packet.getActionType() == GameActionType.MATCH_WITHOUT_WINNER
        );
    }

    private boolean isCurrentTurn() {
        return initialized
                && !adminPaused
                && !closed
                && localPlayer != null
                && !localPlayer.isEliminated()
                && localPlayerID == currentPlayerID
                && step != Step.OVER
                && remainingTurnSeconds > 0
                && !hasPendingTurnChange()
                && client.isConnected();
    }

    private void disableActions() {
        actions.getDiceButton().setEnabled(false);
        actions.getEndTurnButton().setEnabled(false);
        actions.getAccusationButton().setEnabled(false);
        actions.getSuggestionButton().setEnabled(false);
        actions.getSecretPassageButton().setEnabled(false);
    }

    private void updateActions() {
        disableActions();

        if (!isCurrentTurn() || board.isMovementAnimating()) {
            return;
        }

        boolean ready = step == Step.WAIT_ROLL
                || step == Step.MOVING
                || step == Step.FINISHED;

        if (!ready) {
            return;
        }

        actions.getDiceButton().setEnabled(
                step == Step.WAIT_ROLL
                        && turnRules.canRollDice()
        );

        actions.getSecretPassageButton().setEnabled(
                step == Step.WAIT_ROLL
                        && turnRules.canUseSecretPassage()
        );

        actions.getEndTurnButton().setEnabled(
                (step == Step.MOVING || step == Step.FINISHED)
                        && turnRules.canEndTurn()
        );

        actions.getSuggestionButton().setEnabled(
                turnRules.canMakeSuggestion()
        );

        actions.getAccusationButton().setEnabled(
                turnRules.canMakeAccusation()
        );

        actions.setSuggestionRoom(
                turnRules.canMakeSuggestion()
                        ? turnRules.getCurrentRoom()
                        : null
        );
    }

    private void updatePhase() {
        if (step == Step.OVER || closed) {
            return;
        }

        if (adminPaused) {
            screen.getTurnHUD().setPhase("ADMINISTRATIVE PAUSE");
            return;
        }
        if (localPlayer != null && localPlayer.isEliminated()) {
            screen.getTurnHUD().setPhase("SPECTATING");
            return;
        }

        if (remainingTurnSeconds <= 0) {
            screen.getTurnHUD().setPhase("TURN EXPIRED");
            return;
        }

        if (!isCurrentTurn()) {
            screen.getTurnHUD().setPhase("WAITING FOR PLAYER");
            return;
        }

        if (turnRules.requiresAccusation()) {
            screen.getTurnHUD().setPhase("FINAL ACCUSATION REQUIRED");
            return;
        }

        if (step == Step.WAIT_ROLL) {
            screen.getTurnHUD().setPhase(
                    turnRules.canUseSecretPassage()
                            ? "ROLL DICE OR USE PASSAGE"
                            : "ROLL THE DICE"
            );

        } else if (step == Step.MOVING) {

            screen.getTurnHUD().setPhase("SELECT DESTINATION");

        } else if (step == Step.FINISHED) {

            screen.getTurnHUD().setPhase(
                    turnRules.canMakeSuggestion()
                            ? "MAKE A SUGGESTION OR END TURN"
                            : "END YOUR TURN"
            );
        }
    }

    private void clearReachableTiles() {
        reachable = Map.of();
        lastHoveredTile = null;

        board.clearPreviewPath();
        board.setReachableTiles(Set.of());
    }

    private void requestRoll() {
        if (!isCurrentTurn()
                || step != Step.WAIT_ROLL
                || !turnRules.canRollDice()) {
            return;
        }

        step = Step.WAIT_DICE_RESULT;

        disableActions();

        screen.getTurnHUD().setPhase("WAITING FOR DICE");

        try {
            client.sendGameAction(
                    GameActionType.ROLL_DICE,
                    0,
                    0
            );

        } catch (IllegalStateException exception) {

            step = Step.WAIT_ROLL;

            updateActions();

            connectionError("Unable to request the dice roll.");
        }
    }

    private void requestEndTurn() {
        if (!isCurrentTurn()
                || board.isMovementAnimating()
                || !turnRules.canEndTurn()) {
            return;
        }

        if (step != Step.FINISHED && step != Step.MOVING) {
            return;
        }

        previousStep = step;
        step = Step.WAIT_TURN_RESULT;

        disableActions();
        clearReachableTiles();

        actions.closeInvestigationDialogs();

        screen.getTurnHUD().setPhase("ENDING TURN");

        try {
            client.sendGameAction(
                    GameActionType.END_TURN,
                    0,
                    0
            );

        } catch (IllegalStateException exception) {

            restorePreviousStep();

            connectionError("Unable to end your turn.");
        }
    }

    private void requestSecretPassage() {
        if (!isCurrentTurn()
                || step != Step.WAIT_ROLL
                || !turnRules.canUseSecretPassage()) {
            return;
        }

        previousStep = step;
        step = Step.WAIT_SECRET_PASSAGE;

        disableActions();
        clearReachableTiles();

        screen.getTurnHUD().setPhase("USING SECRET PASSAGE");

        try {
            client.requestSecretPassage();

        } catch (IllegalStateException exception) {

            restorePreviousStep();

            connectionError("Unable to use the secret passage.");
        }
    }

    private void requestSuggestion(
            AccusationCard.AccusationSelection selection
    ) {
        if (!isCurrentTurn()
                || selection == null
                || step != Step.FINISHED
                || !turnRules.canMakeSuggestion()) {
            return;
        }

        if (selection.actor() == null
                || selection.weapon() == null
                || selection.room() == null) {
            return;
        }

        String currentRoom = turnRules.getCurrentRoom();

        if (currentRoom == null
                || !currentRoom.equalsIgnoreCase(
                selection.room().getName()
        )) {

            screen.showNotification(
                    NoirToastManager.Type.WARNING,
                    "INVALID SUGGESTION",
                    "You must select your current room."
            );

            return;
        }

        previousStep = step;
        step = Step.WAIT_SUGGESTION;

        disableActions();

        screen.getTurnHUD().setPhase("VERIFYING SUGGESTION");

        try {
            client.makeSuggestion(
                    selection.actor().getName(),
                    selection.weapon().getName(),
                    currentRoom
            );

        } catch (IllegalStateException | IllegalArgumentException exception) {

            restorePreviousStep();

            connectionError("Unable to submit your suggestion.");
        }
    }

    private void requestAccusation(
            AccusationCard.AccusationSelection selection
    ) {
        if (!isCurrentTurn()
                || selection == null
                || step != Step.FINISHED
                && step != Step.WAIT_ROLL
                || !turnRules.canMakeAccusation()) {
            return;
        }

        if (selection.actor() == null
                || selection.weapon() == null
                || selection.room() == null) {
            return;
        }

        if (GameSetup.isAccusationRoom(
                selection.room().getName()
        )) {
            screen.showNotification(
                    NoirToastManager.Type.WARNING,
                    "INVALID ACCUSATION",
                    "The accusation room cannot be the crime location."
            );

            return;
        }

        previousStep = step;
        step = Step.WAIT_ACCUSATION;

        disableActions();
        clearReachableTiles();

        screen.getTurnHUD().setPhase("VERIFYING ACCUSATION");

        try {
            client.makeAccusation(
                    selection.actor().getName(),
                    selection.weapon().getName(),
                    selection.room().getName()
            );

        } catch (IllegalStateException | IllegalArgumentException exception) {

            restorePreviousStep();

            connectionError("Unable to submit your final accusation.");
        }
    }

    private void restorePreviousStep() {
        if (closed || step == Step.OVER) {
            return;
        }

        step = previousStep == null
                ? Step.FINISHED
                : previousStep;

        previousStep = null;

        if (step == Step.MOVING) {
            updateReachableTiles();
        }

        updateActions();
        updatePhase();
    }

    private void connectionError(String message) {
        screen.getTurnHUD().setPhase("CONNECTION ERROR");

        chat.addSystemMessage(message);

        screen.showNotification(
                NoirToastManager.Type.ERROR,
                "CONNECTION ERROR",
                message
        );
    }

    public void handleGameAction(GameActionPacket packet) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(
                    () -> handleGameAction(packet)
            );

            return;
        }

        if (closed
                || !initialized
                || packet == null
                || packet.getActionType() == null) {
            return;
        }

        if (step == Step.OVER) {
            return;
        }

        if (packet.getActionType()
                == GameActionType.TURN_TIMER_UPDATE) {

            boolean turnChangePending =
                    pendingActions.stream().anyMatch(action ->
                            action.getActionType()
                                    == GameActionType.TURN_CHANGED
                    );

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
                    && last.getActionType()
                    == GameActionType.TURN_TIMER_UPDATE
                    && last.getPlayerID() == packet.getPlayerID()) {

                pendingActions.removeLast();
            }
        }

        pendingActions.addLast(packet);

        if (hasPendingTurnChange()) {
            disableActions();
        }

        processPendingActions();
    }

    private void processPendingActions() {
        while (!closed && !pendingActions.isEmpty()) {

            if (step == Step.ANIMATING_DICE
                    || step == Step.ANIMATING_MOVE) {
                return;
            }

            if (step == Step.OVER) {
                pendingActions.clear();
                return;
            }

            GameActionPacket packet =
                    pendingActions.removeFirst();

            switch (packet.getActionType()) {

                case DICE_RESULT -> applyDiceResult(
                        packet.getPlayerID(),
                        packet.getX(),
                        packet.getY()
                );

                case ADMIN_PAUSE_STATE -> {
                    adminPaused = packet.getX() == 1;
                    if (adminPaused) {
                        clearReachableTiles();
                        actions.closeInvestigationDialogs();
                    } else if (step == Step.MOVING) updateReachableTiles();
                    updateActions();
                    updatePhase();
                }
                case ADMIN_ACTION_REJECTED -> {
                    if (packet.getPlayerID() == localPlayerID) {
                        if (step == Step.WAIT_DICE_RESULT) step = Step.WAIT_ROLL;
                        else if (step == Step.WAIT_MOVE_RESULT || step == Step.WAIT_TURN_RESULT
                                || step == Step.WAIT_SECRET_PASSAGE || step == Step.WAIT_SUGGESTION
                                || step == Step.WAIT_ACCUSATION) restorePreviousStep();
                        updateActions();
                        updatePhase();
                    }
                }
                case ADMIN_TELEPORT -> applyAdministrativeTeleport(packet);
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

                case END_TURN_REJECTED -> rejectInvestigationAction(
                        packet,
                        Step.WAIT_TURN_RESULT,
                        "TURN REJECTED",
                        "You cannot end your turn yet."
                );

                case SECRET_PASSAGE_ACCEPTED ->
                        applySecretPassage(packet);

                case SECRET_PASSAGE_REJECTED ->
                        rejectInvestigationAction(
                                packet,
                                Step.WAIT_SECRET_PASSAGE,
                                "PASSAGE UNAVAILABLE",
                                "The secret passage cannot be used."
                        );

                case SUGGESTION_ACCEPTED ->
                        applySuggestion(packet);

                case SUGGESTION_REJECTED ->
                        rejectInvestigationAction(
                                packet,
                                Step.WAIT_SUGGESTION,
                                "SUGGESTION REJECTED",
                                "This suggestion is not permitted."
                        );

                case REFUTATION_CHOICE_REQUEST -> openRefutationChoice(packet);
                case REFUTATION_CHOICE_CLOSED -> closeRefutationChoice(packet);
                case REFUTATION_CHOICE_REJECTED -> retryRefutationChoice(packet);

                case SUGGESTION_REFUTED ->
                        applySuggestionRefuted(packet);

                case SUGGESTION_NOT_REFUTED ->
                        applySuggestionNotRefuted(packet);

                case ACCUSATION_REJECTED ->
                        rejectInvestigationAction(
                                packet,
                                Step.WAIT_ACCUSATION,
                                "ACCUSATION REJECTED",
                                "This accusation is not permitted."
                        );

                case ACCUSATION_CORRECT ->
                        applyCorrectAccusation(packet.getPlayerID());

                case ACCUSATION_INCORRECT ->
                        applyIncorrectAccusation(packet.getPlayerID());

                case PLAYER_ELIMINATED ->
                        applyElimination(packet.getPlayerID());

                case MATCH_WITHOUT_WINNER ->
                        finishMatchWithoutWinner();

                case TURN_TIMER_UPDATE ->
                        applyTimerUpdate(
                                packet.getPlayerID(),
                                packet.getX(),
                                packet.getY()
                        );

                default -> {
                }
            }
        }
    }

    private void rejectInvestigationAction(
            GameActionPacket packet,
            Step expectedStep,
            String title,
            String message
    ) {
        if (packet.getPlayerID() != localPlayerID
                || step != expectedStep) {
            return;
        }

        restorePreviousStep();

        screen.showNotification(
                NoirToastManager.Type.WARNING,
                title,
                message
        );
    }

    private void applyDiceResult(
            int playerID,
            int first,
            int second
    ) {
        if (closed
                || playerID != currentPlayerID
                || first < 1
                || first > 6
                || second < 1
                || second > 6) {
            return;
        }

        if (step != Step.WAIT_ROLL
                && step != Step.WAIT_DICE_RESULT) {
            return;
        }

        if (!turnRules.registerDiceRoll()) {
            synchronizationError(
                    "Unexpected dice result."
            );

            return;
        }

        firstDie = first;
        secondDie = second;

        rolledTotal = first + second;

        step = Step.ANIMATING_DICE;

        disableActions();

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
            System.err.println(
                    "[MATCH] Dice animation result mismatch."
            );
        }

        rolledTotal = firstDie + secondDie;

        screen.getTurnHUD().setDiceResult(
                firstDie,
                secondDie
        );

        step = Step.MOVING;

        Player current = findPlayer(currentPlayerID);

        if (current != null) {
            String result = current.getName()
                    + " rolled "
                    + firstDie
                    + " + "
                    + secondDie
                    + " = "
                    + rolledTotal;

            chat.addSystemMessage(result);

            screen.showNotification(
                    NoirToastManager.Type.INFO,
                    "DICE ROLLED",
                    result
            );
        }

        if (isCurrentTurn()) {
            updateReachableTiles();
        } else {
            clearReachableTiles();
        }

        updateActions();
        updatePhase();

        SwingUtilities.invokeLater(
                this::processPendingActions
        );
    }

    private void updateReachableTiles() {
        clearReachableTiles();

        if (!isCurrentTurn()
                || step != Step.MOVING
                || !turnRules.canMove()) {
            return;
        }

        Player current = findPlayer(currentPlayerID);

        if (current == null || current.isEliminated()) {
            return;
        }

        reachable = DicePathfinder.distances(
                board,
                current.getPiece(),
                rolledTotal
        );

        board.setReachableTiles(reachable.keySet());

        if (reachable.isEmpty()) {
            step = Step.FINISHED;

            screen.getTurnHUD().setRemainingMoves(0);

            screen.showNotification(
                    NoirToastManager.Type.WARNING,
                    "NO AVAILABLE MOVES",
                    "There are no reachable tiles."
            );

            chat.addSystemMessage(
                    "There are no available destinations."
            );
        }

        updateActions();
        updatePhase();
    }

    private void installBoardListeners() {
        if (boardMouseListener != null) {
            return;
        }

        boardMouseListener = new MouseAdapter() {

            @Override
            public void mouseClicked(MouseEvent event) {
                if (!SwingUtilities.isLeftMouseButton(event)
                        || event.isShiftDown()) {
                    return;
                }

                Point pixel = SwingUtilities.convertPoint(
                        event.getComponent(),
                        event.getPoint(),
                        board
                );

                selectDestination(
                        board.pixelToTile(pixel)
                );
            }

            @Override
            public void mouseMoved(MouseEvent event) {
                Point pixel = SwingUtilities.convertPoint(
                        event.getComponent(),
                        event.getPoint(),
                        board
                );

                previewDestination(
                        board.pixelToTile(pixel)
                );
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
        if (!isCurrentTurn()
                || step != Step.MOVING
                || !turnRules.canMove()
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
        if (!isCurrentTurn()
                || step != Step.MOVING
                || !turnRules.canMove()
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

        previousStep = step;
        step = Step.WAIT_MOVE_RESULT;

        disableActions();
        clearReachableTiles();

        screen.getTurnHUD().setPhase("VALIDATING MOVEMENT");

        try {
            client.sendGameAction(
                    GameActionType.MOVE_PLAYER,
                    destination.x,
                    destination.y
            );

        } catch (IllegalStateException exception) {

            restorePreviousStep();

            connectionError("Unable to request movement.");
        }
    }

    private void rejectMovement(int playerID) {
        if (closed
                || playerID != localPlayerID
                || step != Step.WAIT_MOVE_RESULT) {
            return;
        }

        step = Step.MOVING;
        previousStep = null;

        updateReachableTiles();

        screen.showNotification(
                NoirToastManager.Type.WARNING,
                "MOVEMENT REJECTED",
                "The server rejected your movement."
        );
    }

    private void applyAdministrativeTeleport(GameActionPacket packet) {
        Player p = findPlayer(packet.getPlayerID());
        if (closed || p == null || p.isEliminated()) return;
        Piece piece = p.getPiece();
        try {
            board.movePiece(piece, piece.getX(), piece.getY(), packet.getX(), packet.getY());
        } catch (RuntimeException exception) {
            synchronizationError("Administrative teleport could not be applied.");
            return;
        }
        if (p.getPlayerID() == currentPlayerID) {
            turnRules.registerAdministrativeTeleport(getRoomName(p));
            step = Step.FINISHED;
            previousStep = null;
            rolledTotal = 0;
            clearReachableTiles();
            screen.getTurnHUD().setRemainingMoves(0);
        }
        updateActions();
        updatePhase();
    }

    private void applyMovement(int playerID, int x, int y) {
        if (closed || playerID != currentPlayerID) {
            return;
        }

        if (step != Step.MOVING
                && step != Step.WAIT_MOVE_RESULT
                && step != Step.FINISHED) {
            return;
        }

        Player player = findPlayer(playerID);

        if (player == null || player.isEliminated()) {
            return;
        }

        Piece piece = player.getPiece();

        Point origin = new Point(
                piece.getX(),
                piece.getY()
        );

        Point destination = new Point(x, y);

        if (!board.canMovePiece(piece, x, y)) {
            synchronizationError("The destination is unavailable.");
            return;
        }

        List<Point> path = DicePathfinder.findPath(
                board,
                piece,
                destination,
                rolledTotal
        );

        String originRoom = getRoomName(player);

        step = Step.ANIMATING_MOVE;
        previousStep = null;

        disableActions();
        clearReachableTiles();

        screen.getTurnHUD().setPhase("MOVING");

        Runnable onFinished = () -> finishMovement(
                player,
                origin,
                destination,
                originRoom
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
            Point destination,
            String originRoom
    ) {
        if (closed || step != Step.ANIMATING_MOVE) {
            return;
        }

        try {
            board.movePiece(
                    player.getPiece(),
                    origin.x,
                    origin.y,
                    destination.x,
                    destination.y
            );

        } catch (RuntimeException exception) {

            synchronizationError(
                    "Unable to apply the confirmed movement."
            );

            SwingUtilities.invokeLater(
                    this::processPendingActions
            );

            return;
        }

        String destinationRoom = getRoomName(player);

        if (!turnRules.registerMovement(
                destinationRoom,
                originRoom != null
        )) {
            synchronizationError(
                    "Unable to synchronize the movement rules."
            );

            SwingUtilities.invokeLater(
                    this::processPendingActions
            );

            return;
        }

        step = Step.FINISHED;
        rolledTotal = 0;

        clearReachableTiles();

        screen.getTurnHUD().setRemainingMoves(0);

        chat.addSystemMessage(
                player.getName()
                        + " moved to ("
                        + destination.x
                        + ", "
                        + destination.y
                        + ")."
        );

        if (destinationRoom != null) {

            screen.showNotification(
                    NoirToastManager.Type.SUCCESS,
                    "LOCATION ENTERED",
                    player.getName()
                            + " entered "
                            + destinationRoom
                            + "."
            );

            if (GameSetup.isAccusationRoom(destinationRoom)
                    && player.getPlayerID() == localPlayerID) {

                screen.showNotification(
                        NoirToastManager.Type.WARNING,
                        "FINAL ACCUSATION REQUIRED",
                        "You must accuse before time expires."
                );
            }

        } else if (player.getPlayerID() == localPlayerID) {

            screen.showNotification(
                    NoirToastManager.Type.INFO,
                    "MOVEMENT COMPLETED",
                    "Your detective has reached the destination."
            );
        }

        updateActions();
        updatePhase();

        SwingUtilities.invokeLater(
                this::processPendingActions
        );
    }

    private void applySecretPassage(GameActionPacket packet) {
        int playerID = packet.getPlayerID();

        if (closed || playerID != currentPlayerID) {
            return;
        }

        Player player = findPlayer(playerID);

        if (player == null || player.isEliminated()) {
            return;
        }

        Piece piece = player.getPiece();

        int x = packet.getX();
        int y = packet.getY();

        String originRoom = getRoomName(player);
        String destinationRoom = packet.getRoomName();

        if (!board.canMovePiece(piece, x, y)
                || !turnRules.registerSecretPassage(destinationRoom)) {

            synchronizationError(
                    "Invalid secret passage destination."
            );

            return;
        }

        try {
            board.movePiece(
                    piece,
                    piece.getX(),
                    piece.getY(),
                    x,
                    y
            );

        } catch (RuntimeException exception) {

            synchronizationError(
                    "Unable to apply the confirmed secret passage."
            );

            return;
        }

        step = Step.FINISHED;
        previousStep = null;
        rolledTotal = 0;

        clearReachableTiles();

        screen.getTurnHUD().setRemainingMoves(0);

        screen.showNotification(
                NoirToastManager.Type.SUCCESS,
                "SECRET PASSAGE",
                player.getName()
                        + " travelled from "
                        + originRoom
                        + " to "
                        + destinationRoom
                        + "."
        );

        updateActions();
        updatePhase();
    }

    private void applySuggestion(GameActionPacket packet) {
        if (packet.getPlayerID() != currentPlayerID) {
            return;
        }

        if (!turnRules.registerSuggestion(
                packet.getRoomName()
        )) {
            synchronizationError(
                    "Unexpected suggestion result."
            );

            return;
        }

        step = Step.WAIT_SUGGESTION;

        disableActions();

        if (packet.getPlayerID() == localPlayerID) {

            screen.getTurnHUD().setPhase("RESOLVING SUGGESTION");

            screen.showNotification(
                    NoirToastManager.Type.INFO,
                    "SUGGESTION ACCEPTED",
                    "Checking the other detectives' evidence."
            );
        }
    }

    private void openRefutationChoice(GameActionPacket packet) {
        if (packet.getPlayerID() != localPlayerID || localPlayer == null
                || localPlayer.isEliminated() || currentPlayerID == localPlayerID
                || step != Step.WAIT_SUGGESTION || remainingTurnSeconds <= 0
                || packet.getX() <= 0 || packet.getY() <= 0) return;
        if (refutationDialog != null && refutationRequestID == packet.getX()) return;
        closeRefutationChoice();
        List<Card> matches = localPlayer.getCards().stream()
                .filter(card -> matchesRefutationCard(card, packet)).toList();
        if (matches.isEmpty()) {
            System.err.println("[MATCH] No matching local card for refutation request.");
            return;
        }
        int requestID = packet.getX();
        refutationRequestID = requestID;
        String theory = packet.getActorName() + " / " + packet.getWeaponName() + " / " + packet.getRoomName();
        refutationDialog = new RefutationDialog(screen, playerName(currentPlayerID), theory, matches,
                Math.min(packet.getY(), remainingTurnSeconds), card ->
                client.selectRefutationCard(requestID, card.getCardType(), RefutationDialog.nameOf(card)));
        refutationDialog.setVisible(true);
    }

    private boolean matchesRefutationCard(Card card, GameActionPacket packet) {
        return card instanceof Actor actor && actor.getName().equalsIgnoreCase(packet.getActorName())
                || card instanceof Weapon weapon && weapon.getName().equalsIgnoreCase(packet.getWeaponName())
                || card instanceof Room room && room.getName().equalsIgnoreCase(packet.getRoomName());
    }

    private void closeRefutationChoice(GameActionPacket packet) {
        if (packet.getPlayerID() == localPlayerID && packet.getX() == refutationRequestID) {
            closeRefutationChoice();
        }
    }

    private void retryRefutationChoice(GameActionPacket packet) {
        if (packet.getPlayerID() == localPlayerID && packet.getX() == refutationRequestID
                && refutationDialog != null) {
            refutationDialog.allowRetry();
        }
    }

    private void closeRefutationChoice() {
        RefutationDialog dialog = refutationDialog;
        refutationDialog = null;
        refutationRequestID = -1;
        if (dialog != null) dialog.dispose();
    }

    private void applySuggestionRefuted(
            GameActionPacket packet
    ) {
        if (packet.getPlayerID() != currentPlayerID) {
            return;
        }

        closeRefutationChoice();
        int investigatorID = packet.getPlayerID();
        int refutingPlayerID = packet.getX();

        String refutingName = playerName(refutingPlayerID);
        Card animationFace = null;

        if (investigatorID == localPlayerID
                && packet.getCardType() != null
                && packet.getCardName() != null) {

            try {
                Card revealed = decodeCard(
                        new GameStartPacket.CardData(
                                packet.getCardType(),
                                packet.getCardName()
                        )
                );

                decorateCards(List.of(revealed));
                animationFace = revealed;

                boolean alreadyKnown =
                        revealedCards.stream().anyMatch(card ->
                                card.getCardType().equalsIgnoreCase(
                                        revealed.getCardType()
                                )
                                        && Objects.equals(
                                        card.getNameToRender(),
                                        revealed.getNameToRender()
                                )
                        );

                if (!alreadyKnown) {
                    revealedCards.add(revealed);

                    localPlayer.addDetectiveNote(revealed);
                }

                String message =
                        refutingName
                                + " revealed "
                                + packet.getCardName()
                                + " ("
                                + packet.getCardType()
                                + ").";

                chat.addSystemMessage(message);

                screen.showNotification(
                        NoirToastManager.Type.SUCCESS,
                        "PRIVATE EVIDENCE REVEALED",
                        message
                );

            } catch (RuntimeException exception) {

                System.err.println(
                        "[MATCH] Unable to display revealed card: "
                                + exception.getMessage()
                );

                screen.showNotification(
                        NoirToastManager.Type.WARNING,
                        "EVIDENCE RECEIVED",
                        packet.getCardName()
                );
            }

        } else {

            screen.showNotification(
                    NoirToastManager.Type.INFO,
                    "SUGGESTION REFUTED",
                    refutingName
                            + " has refuted "
                            + playerName(investigatorID)
                            + "'s suggestion."
            );
        }

        // Presentation only: do not delay or modify authoritative network state.
        screen.animateRefutation(refutingPlayerID, investigatorID, animationFace, null);
        step = Step.FINISHED;
        previousStep = null;

        updateActions();
        updatePhase();
    }

    private void applySuggestionNotRefuted(
            GameActionPacket packet
    ) {
        if (packet.getPlayerID() != currentPlayerID) {
            return;
        }

        closeRefutationChoice();
        screen.showNotification(
                NoirToastManager.Type.INFO,
                "NO REFUTATION",
                "No eligible detective could refute the suggestion."
        );

        step = Step.FINISHED;
        previousStep = null;

        updateActions();
        updatePhase();
    }

    private void applyCorrectAccusation(int playerID) {
        String winner = playerName(playerID);

        finishMatchInterface();

        screen.showNotification(
                NoirToastManager.Type.SUCCESS,
                "CASE SOLVED",
                winner + " has solved the murder."
        );

        screen.getTurnHUD().setPhase("CASE CLOSED");
    }

    private void applyIncorrectAccusation(int playerID) {
        if (playerID != currentPlayerID) {
            return;
        }

        screen.notifyAccusationIncorrect(
                playerName(playerID)
        );

        step = Step.FINISHED;
        previousStep = null;

        disableActions();

        actions.closeInvestigationDialogs();

        screen.getTurnHUD().setPhase("ACCUSATION FAILED");
    }

    private void applyElimination(int playerID) {
        Player eliminated = findPlayer(playerID);

        if (eliminated == null || eliminated.isEliminated()) {
            return;
        }

        eliminated.eliminate();
        if (playerID == localPlayerID || playerID == currentPlayerID) {
            closeRefutationChoice();
        }

        board.removePiece(
                eliminated.getPiece()
        );

        if (playerID == currentPlayerID) {

            disableActions();
            clearReachableTiles();

            step = Step.FINISHED;
            previousStep = null;

            actions.closeInvestigationDialogs();
        }

        if (playerID == localPlayerID) {

            actions.closeInvestigationDialogs();

            screen.showNotification(
                    NoirToastManager.Type.ERROR,
                    "DETECTIVE ELIMINATED",
                    "You have been eliminated. You can spectate the investigation."
            );

            screen.getTurnHUD().setPhase("SPECTATING");

        } else {

            screen.showNotification(
                    NoirToastManager.Type.WARNING,
                    "PLAYER ELIMINATED",
                    eliminated.getName()
                            + " has been eliminated."
            );
        }

        refreshActivePlayers();

        if (isCurrentTurn() && step == Step.MOVING) {
            updateReachableTiles();
        }

        updateActions();
        updatePhase();
    }

    private void refreshActivePlayers() {
        List<Player> activePlayers =
                players.stream()
                        .filter(player -> !player.isEliminated())
                        .toList();

        Player active = findPlayer(currentPlayerID);

        if (active != null && active.isEliminated()) {
            active = null;
        }

        screen.updateMockPlayers(
                activePlayers,
                active
        );
    }

    private void finishMatchWithoutWinner() {
        finishMatchInterface();

        screen.getTurnHUD().setPhase("CASE UNSOLVED");

        screen.showNotification(
                NoirToastManager.Type.WARNING,
                "INVESTIGATION OVER",
                "All detectives have been eliminated. No winner."
        );
    }

    private void finishMatchInterface() {
        closeRefutationChoice();
        step = Step.OVER;
        previousStep = null;

        currentPlayerID = -1;
        displayedPlayer = null;

        remainingTurnSeconds = 0;
        rolledTotal = 0;

        disableActions();
        clearReachableTiles();

        actions.closeInvestigationDialogs();

        board.cancelMovementAnimation();
        board.setActivePlayer(null);

        screen.getTurnHUD().setRemainingMoves(0);

        screen.getTurnHUD().updateTimer(
                0,
                totalTurnSeconds
        );

        pendingActions.clear();
    }

    private void beginTurn() {
        if (closed || step == Step.OVER) {
            return;
        }
        closeRefutationChoice();

        Player current = findPlayer(currentPlayerID);

        if (current == null || current.isEliminated()) {
            synchronizationError(
                    "The current player is unavailable."
            );

            return;
        }

        board.cancelMovementAnimation();

        actions.closeInvestigationDialogs();
        actions.clearDiceResult();

        clearReachableTiles();

        previousStep = null;
        displayedPlayer = current;

        firstDie = 0;
        secondDie = 0;
        rolledTotal = 0;

        remainingTurnSeconds = totalTurnSeconds;

        turnRules.beginTurn(
                getRoomName(current)
        );

        step = turnRules.requiresAccusation()
                ? Step.FINISHED
                : Step.WAIT_ROLL;

        refreshActivePlayers();

        screen.getTurnHUD().startTurn(
                current.getName()
        );

        screen.getTurnHUD().updateTimer(
                remainingTurnSeconds,
                totalTurnSeconds
        );

        screen.setTitle(
                "DeustoMurder | "
                        + current.getName()
                        + "'s turn"
        );

        if (isCurrentTurn()) {

            chat.addSystemMessage(
                    "It's your turn, Detective."
            );

        } else {

            chat.addSystemMessage(
                    "It's "
                            + current.getName()
                            + "'s turn."
            );
        }

        updateActions();
        updatePhase();
    }

    private void applyTurnChange(
            int nextPlayerID,
            int previousPlayerID,
            boolean timeExpired
    ) {
        if (closed
                || !initialized
                || step == Step.OVER
                || previousPlayerID != currentPlayerID) {
            return;
        }

        Player next = findPlayer(nextPlayerID);

        if (next == null || next.isEliminated()) {
            synchronizationError(
                    "Invalid next player."
            );

            return;
        }

        Player previous = findPlayer(previousPlayerID);

        if (previous != null) {

            if (timeExpired) {

                chat.addSystemMessage(
                        previous.getName()
                                + " ran out of time."
                );

                if (previousPlayerID == localPlayerID
                        && !previous.isEliminated()) {

                    screen.showNotification(
                            NoirToastManager.Type.WARNING,
                            "TIME EXPIRED",
                            "Your turn has ended."
                    );
                }

            } else {

                chat.addSystemMessage(
                        previous.getName()
                                + " has ended their turn."
                );
            }
        }

        currentPlayerID = nextPlayerID;

        beginTurn();

        System.out.println(
                "[MATCH] New current player: "
                        + next.getName()
        );
    }

    private void applyTimerUpdate(
            int playerID,
            int remainingSeconds,
            int totalSeconds
    ) {
        if (closed
                || !initialized
                || step == Step.OVER
                || playerID != currentPlayerID
                || totalSeconds <= 0) {
            return;
        }

        totalTurnSeconds = totalSeconds;

        remainingTurnSeconds = Math.max(
                0,
                Math.min(
                        remainingSeconds,
                        totalSeconds
                )
        );

        screen.getTurnHUD().updateTimer(
                remainingTurnSeconds,
                totalTurnSeconds
        );

        if (remainingTurnSeconds == 0) {
            closeRefutationChoice();

            disableActions();
            clearReachableTiles();

            actions.closeInvestigationDialogs();

            screen.getTurnHUD().setPhase(
                    localPlayer != null
                            && localPlayer.isEliminated()
                            ? "SPECTATING"
                            : "TURN EXPIRED"
            );

        } else {

            updateActions();
        }
    }

    private void synchronizationError(String message) {
        System.err.println(
                "[MATCH] Synchronization error: "
                        + message
        );

        step = Step.FINISHED;

        disableActions();
        clearReachableTiles();

        screen.getTurnHUD().setPhase(
                "SYNCHRONIZATION ERROR"
        );

        screen.showNotification(
                NoirToastManager.Type.ERROR,
                "SYNCHRONIZATION ERROR",
                message
        );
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
        component.removeMouseListener(
                boardMouseListener
        );

        component.removeMouseMotionListener(
                boardMouseListener
        );

        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                removeBoardListeners(child);
            }
        }
    }

    @Override
    public void close() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::close);
            return;
        }

        if (closed) {
            return;
        }

        closed = true;
        pendingActions.clear();
        uninstallBoardListeners();
        chat.bind(null);
        finishMatchInterface();
        game.closeGame();

        actions.setOnDiceRequested(null);
        actions.setOnDiceRolled(null);
        actions.setOnEndTurnRequested(null);

        actions.setOnSuggestionConfirmed(null);
        actions.setOnAccusationConfirmed(null);
        actions.setOnSecretPassageRequested(null);

        screen.getTurnHUD().startTurn(null);

        screen.getTurnHUD().setPhase(
                "MATCH CLOSED"
        );
    }
}