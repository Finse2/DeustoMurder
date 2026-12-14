package Networking.match;

import game.replay.PublicReplay;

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
/**
 * Represents the playable match controller.
 * Implements <code>AutoCloseable</code>.
 */
public final class PlayableMatchController implements AutoCloseable {

    /**
     * Enumerates the supported step.
     */
    private enum Step {
        /** Enumeration value for wait roll. */
        WAIT_ROLL,
        /** Enumeration value for wait dice result. */
        WAIT_DICE_RESULT,
        /** Enumeration value for animating dice. */
        ANIMATING_DICE,
        /** Enumeration value for moving. */
        MOVING,
        /** Enumeration value for wait move result. */
        WAIT_MOVE_RESULT,
        /** Enumeration value for animating move. */
        ANIMATING_MOVE,
        /** Enumeration value for wait secret passage. */
        WAIT_SECRET_PASSAGE,
        /** Enumeration value for wait suggestion. */
        WAIT_SUGGESTION,
        /** Enumeration value for wait accusation. */
        WAIT_ACCUSATION,
        /** Enumeration value for finished. */
        FINISHED,
        /** Enumeration value for wait turn result. */
        WAIT_TURN_RESULT,
        /** Enumeration value for over. */
        OVER
    }

    /** Game stored as <code>Game</code>. */
    private final Game game;
    /** Client stored as <code>Client</code>. */
    private final Client client;
    /** Screen stored as <code>InGameScreen</code>. */
    private final InGameScreen screen;
    /** Board stored as <code>BoardLayout</code>. */
    private final BoardLayout board;
    /** Hand stored as <code>PlayersCardsRenderer</code>. */
    private final PlayersCardsRenderer hand;
    /** Chat stored as <code>Chat</code>. */
    private final Chat chat;
    /** Actions stored as <code>GameActionsPanel</code>. */
    private final GameActionsPanel actions;

    /** Turn rules stored as <code>TurnRules</code>. */
    private final TurnRules turnRules = new TurnRules();

    /** Players stored as <code>List&lt;Player&gt;</code>. */
    private final List<Player> players = new ArrayList<>();
    /** Public clues stored as <code>List&lt;Card&gt;</code>. */
    private final List<Card> publicClues = new ArrayList<>();
    /** Revealed cards stored as <code>List&lt;Card&gt;</code>. */
    private final List<Card> revealedCards = new ArrayList<>();

    /** Local player ID stored as <code>int</code>. */
    private final int localPlayerID;

    /** Pending actions stored as <code>ArrayDeque&lt;GameActionPacket&gt;</code>. */
    private final ArrayDeque<GameActionPacket> pendingActions =
            new ArrayDeque<>();

    /** Step stored as <code>Step</code>. */
    private Step step = Step.WAIT_ROLL;
    /** Previous step stored as <code>Step</code>. */
    private Step previousStep;

    /** Displayed player stored as <code>Player</code>. */
    private Player displayedPlayer;
    /** Local player stored as <code>Player</code>. */
    private Player localPlayer;
    /** Refutation dialog stored as <code>RefutationDialog</code>. */
    private RefutationDialog refutationDialog;
    /** Refutation request ID stored as <code>int</code>. */
    private int refutationRequestID = -1;

    /** Reachable stored as <code>Map&lt;Point, Integer&gt;</code>. */
    private Map<Point, Integer> reachable = Map.of();

    /** Current player ID stored as <code>int</code>. */
    private int currentPlayerID = -1;
    /** Rolled total stored as <code>int</code>. */
    private int rolledTotal;
    /** First die stored as <code>int</code>. */
    private int firstDie;
    /** Second die stored as <code>int</code>. */
    private int secondDie;

    /** Remaining turn seconds stored as <code>int</code>. */
    private int remainingTurnSeconds = 150;
    /** Total turn seconds stored as <code>int</code>. */
    private int totalTurnSeconds = 150;

    /** Closed stored as <code>boolean</code>. */
    private boolean closed;
    /** Initialized stored as <code>boolean</code>. */
    private boolean initialized;
    /** Admin paused stored as <code>boolean</code>. */
    private boolean adminPaused;
    private java.util.UUID openingMatch;
    private boolean readySent;
    private boolean waitingForStart = true;

    /** Last hovered tile stored as <code>Point</code>. */
    private Point lastHoveredTile;
    /** Board mouse listener stored as <code>MouseAdapter</code>. */
    private MouseAdapter boardMouseListener;

    /**
     * Creates a new <code>PlayableMatchController</code>.
     *
     * @param game game (<code>Game</code>)
     * @param client client (<code>Client</code>)
     * @param screen screen (<code>InGameScreen</code>)
     * @param board board (<code>BoardLayout</code>)
     * @param hand hand (<code>PlayersCardsRenderer</code>)
     * @param chat chat (<code>Chat</code>)
     */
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

    /**
     * Initializes the match.
     *
     * @param packet packet (<code>GameStartPacket</code>)
     */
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
        // Conceal the hand before MainScreen makes the game window visible.
        openingMatch = packet.getMatchId();
        screen.prepareOpeningDeal(this::openingDealFinished);

        initialized = true;
        recordReplay(PublicReplay.Event.START, -1);

        beginTurn();

        System.out.println("[MATCH] Local player: " + localPlayerID);
        System.out.println("[MATCH] Current player: " + currentPlayerID);
        System.out.println("[MATCH] Cards received: " + receivedCards.size());
    }

    /** Animate the initial deal after the lobby loading screen has closed. */
    public void playOpeningDeal() {
        if (closed || !initialized || localPlayer == null || step != Step.WAIT_ROLL) {
            screen.skipOpeningDeal();
            openingDealFinished();
            return;
        }
        if (!screen.isOpeningDealPending()) {
            openingDealFinished();
            return;
        }
        screen.playOpeningDeal(players.stream().map(Player::getPlayerID).toList(),
                localPlayerID, localPlayer.getCards().size(), publicClues.size());
    }

    /** Restore controls from the latest authoritative state, not a stale snapshot. */
    private void openingDealFinished() {
        if (closed || !initialized || step == Step.OVER) return;
        if (!readySent && client.isConnected()) {
            readySent = true;
            try { client.ready(openingMatch); }
            catch (IllegalStateException lost) { connectionError("Unable to confirm match readiness."); return; }
        }
        if (step == Step.MOVING) updateReachableTiles();
        updateActions();
        updatePhase();
    }

    private boolean canRequestAction() {
        return !screen.isOpeningDealPending() && isCurrentTurn();
    }

    /**
     * Finds the player.
     *
     * @param playerID player ID (<code>int</code>)
     * @return the resulting <code>Player</code> value
     */
    private Player findPlayer(int playerID) {
        for (Player player : players) {
            if (player.getPlayerID() == playerID) {
                return player;
            }
        }

        return null;
    }

    /**
     * Returns the result of the player name operation.
     *
     * @param playerID player ID (<code>int</code>)
     * @return the resulting <code>String</code> value
     */
    private String playerName(int playerID) {
        Player player = findPlayer(playerID);

        return player == null
                ? "Unknown detective"
                : player.getName();
    }

    /**
     * Returns the room name.
     *
     * @param player player (<code>Player</code>)
     * @return the room name
     */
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

    /**
     * Returns the result of the decode card operation.
     *
     * @param data data (<code>GameStartPacket.CardData</code>)
     * @return the resulting <code>Card</code> value
     */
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

    /**
     * Performs the decorate cards operation.
     *
     * @param cards cards (<code>List&lt;Card&gt;</code>)
     */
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

    /**
     * Initializes the public clues.
     *
     * @param packet packet (<code>GameStartPacket</code>)
     */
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

    /**
     * Refreshes the local hand.
     */
    private void refreshLocalHand() {
        if (localPlayer == null || closed) {
            return;
        }

        hand.setCards(localPlayer.getCards().toArray());

        screen.updateEvidenceCount(
                localPlayer.getCards().size()
        );
    }

    /**
     * Returns the revealed cards.
     * Delegates to <code>List.copyOf</code>.
     *
     * @return the revealed cards
     */
    public List<Card> getRevealedCards() {
        return List.copyOf(revealedCards);
    }

    /**
     * Reports whether the pending turn change is present.
     *
     * @return whether the pending turn change is present
     */
    private boolean hasPendingTurnChange() {
        return pendingActions.stream().anyMatch(packet ->
                packet.getActionType() == GameActionType.TURN_CHANGED
                        || packet.getActionType() == GameActionType.ACCUSATION_CORRECT
                        || packet.getActionType() == GameActionType.MATCH_WITHOUT_WINNER
        );
    }

    /**
     * Reports whether current turn applies.
     *
     * @return whether current turn applies
     */
    private boolean isCurrentTurn() {
        return initialized
                && !waitingForStart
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

    /**
     * Disables the actions.
     */
    private void disableActions() {
        actions.getDiceButton().setEnabled(false);
        actions.getEndTurnButton().setEnabled(false);
        actions.getAccusationButton().setEnabled(false);
        actions.getSuggestionButton().setEnabled(false);
        actions.getSecretPassageButton().setEnabled(false);
    }

    /**
     * Updates the actions.
     */
    private void updateActions() {
        disableActions();

        if (!canRequestAction() || board.isMovementAnimating()) {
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

    /**
     * Updates the phase.
     */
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

        if (screen.isOpeningDealPending()) {
            screen.getTurnHUD().setPhase("DEALING THE EVIDENCE");
            return;
        }
        if (waitingForStart) {
            screen.getTurnHUD().setPhase("WAITING FOR DETECTIVES");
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

    /**
     * Clears the reachable tiles.
     */
    private void clearReachableTiles() {
        reachable = Map.of();
        lastHoveredTile = null;

        board.clearPreviewPath();
        board.setReachableTiles(Set.of());
    }

    /**
     * Performs the request roll operation.
     */
    private void requestRoll() {
        if (!canRequestAction()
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

    /**
     * Performs the request end turn operation.
     */
    private void requestEndTurn() {
        if (!canRequestAction()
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

    /**
     * Performs the request secret passage operation.
     */
    private void requestSecretPassage() {
        if (!canRequestAction()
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

    /**
     * Performs the request suggestion operation.
     *
     * @param selection selection (<code>AccusationCard.AccusationSelection</code>)
     */
    private void requestSuggestion(
            AccusationCard.AccusationSelection selection
    ) {
        if (!canRequestAction()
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

    /**
     * Performs the request accusation operation.
     *
     * @param selection selection (<code>AccusationCard.AccusationSelection</code>)
     */
    private void requestAccusation(
            AccusationCard.AccusationSelection selection
    ) {
        if (!canRequestAction()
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

    /**
     * Restores the previous step.
     */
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

    /**
     * Performs the connection error operation.
     *
     * @param message message (<code>String</code>)
     */
    private void connectionError(String message) {
        screen.getTurnHUD().setPhase("CONNECTION ERROR");

        chat.addSystemMessage(message);

        screen.showNotification(
                NoirToastManager.Type.ERROR,
                "CONNECTION ERROR",
                message
        );
    }

    /**
     * Handles the game action.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     */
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

    /**
     * Processes the pending actions.
     */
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

    /**
     * Performs the reject investigation action operation.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     * @param expectedStep expected step (<code>Step</code>)
     * @param title title (<code>String</code>)
     * @param message message (<code>String</code>)
     */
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

    /**
     * Applies the dice result.
     *
     * @param playerID player ID (<code>int</code>)
     * @param first first (<code>int</code>)
     * @param second second (<code>int</code>)
     */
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
        recordReplay(PublicReplay.Event.DICE, playerID);

        step = Step.ANIMATING_DICE;

        disableActions();

        screen.getTurnHUD().setPhase("ROLLING DICE");

        screen.getDiceRollPanel().playServerRoll(
                firstDie,
                secondDie
        );
    }

    /**
     * Performs the dice finished operation.
     *
     * @param first first (<code>int</code>)
     * @param second second (<code>int</code>)
     */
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

    /**
     * Updates the reachable tiles.
     */
    private void updateReachableTiles() {
        clearReachableTiles();

        if (!canRequestAction()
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

    /**
     * Performs the install board listeners operation.
     */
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

    /**
     * Registers the board listeners.
     *
     * @param component component (<code>Component</code>)
     */
    private void registerBoardListeners(Component component) {
        component.addMouseListener(boardMouseListener);
        component.addMouseMotionListener(boardMouseListener);

        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                registerBoardListeners(child);
            }
        }
    }

    /**
     * Performs the preview destination operation.
     *
     * @param destination destination (<code>Point</code>)
     */
    private void previewDestination(Point destination) {
        if (!canRequestAction()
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

    /**
     * Selects the destination.
     *
     * @param destination destination (<code>Point</code>)
     */
    private void selectDestination(Point destination) {
        if (!canRequestAction()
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

    /**
     * Performs the reject movement operation.
     *
     * @param playerID player ID (<code>int</code>)
     */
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

    /**
     * Applies the administrative teleport.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     */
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

    /**
     * Applies the movement.
     *
     * @param playerID player ID (<code>int</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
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

    /**
     * Finishes the movement.
     *
     * @param player player (<code>Player</code>)
     * @param origin origin (<code>Point</code>)
     * @param destination destination (<code>Point</code>)
     * @param originRoom origin room (<code>String</code>)
     */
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

        recordReplay(PublicReplay.Event.MOVE, player.getPlayerID());
        if (player.getPlayerID() == localPlayerID) {
            screen.recordCaffeineRoomEntry(originRoom, destinationRoom);
        }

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

    /**
     * Applies the secret passage.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     */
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

        recordReplay(PublicReplay.Event.PASSAGE, playerID);
        if (playerID == localPlayerID) {
            screen.recordCaffeineRoomEntry(originRoom, getRoomName(player));
        }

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

    /**
     * Applies the suggestion.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     */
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
        recordReplay(PublicReplay.Event.SUGGESTION, packet.getPlayerID());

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

    /**
     * Opens the refutation choice.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     */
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
        screen.skipOpeningDeal();
        int requestID = packet.getX();
        refutationRequestID = requestID;
        String theory = packet.getActorName() + " / " + packet.getWeaponName() + " / " + packet.getRoomName();
        refutationDialog = new RefutationDialog(screen, playerName(currentPlayerID), theory, matches,
                Math.min(packet.getY(), remainingTurnSeconds), card ->
                client.selectRefutationCard(requestID, card.getCardType(), RefutationDialog.nameOf(card)));
        refutationDialog.setVisible(true);
    }

    /**
     * Returns the result of the matches refutation card operation.
     *
     * @param card card (<code>Card</code>)
     * @param packet packet (<code>GameActionPacket</code>)
     * @return the result of the check
     */
    private boolean matchesRefutationCard(Card card, GameActionPacket packet) {
        return card instanceof Actor actor && actor.getName().equalsIgnoreCase(packet.getActorName())
                || card instanceof Weapon weapon && weapon.getName().equalsIgnoreCase(packet.getWeaponName())
                || card instanceof Room room && room.getName().equalsIgnoreCase(packet.getRoomName());
    }

    /**
     * Closes the refutation choice.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     */
    private void closeRefutationChoice(GameActionPacket packet) {
        if (packet.getPlayerID() == localPlayerID && packet.getX() == refutationRequestID) {
            closeRefutationChoice();
        }
    }

    /**
     * Performs the retry refutation choice operation.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     */
    private void retryRefutationChoice(GameActionPacket packet) {
        if (packet.getPlayerID() == localPlayerID && packet.getX() == refutationRequestID
                && refutationDialog != null) {
            refutationDialog.allowRetry();
        }
    }

    /**
     * Closes the refutation choice.
     */
    private void closeRefutationChoice() {
        RefutationDialog dialog = refutationDialog;
        refutationDialog = null;
        refutationRequestID = -1;
        if (dialog != null) dialog.dispose();
    }

    /**
     * Applies the suggestion refuted.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     */
    private void applySuggestionRefuted(
            GameActionPacket packet
    ) {
        if (packet.getPlayerID() != currentPlayerID) {
            return;
        }

        closeRefutationChoice();
        int investigatorID = packet.getPlayerID();
        int refutingPlayerID = packet.getX();
        recordReplay(PublicReplay.Event.REFUTATION, refutingPlayerID);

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

    /**
     * Applies the suggestion not refuted.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     */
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

    /**
     * Applies the correct accusation.
     *
     * @param playerID player ID (<code>int</code>)
     */
    private void applyCorrectAccusation(int playerID) {
        String winner = playerName(playerID);
        recordReplay(PublicReplay.Event.ACCUSATION, playerID);

        finishMatchInterface();

        screen.showNotification(
                NoirToastManager.Type.SUCCESS,
                "CASE SOLVED",
                winner + " has solved the murder."
        );

        screen.getTurnHUD().setPhase("CASE CLOSED");
    }

    /**
     * Applies the incorrect accusation.
     *
     * @param playerID player ID (<code>int</code>)
     */
    private void applyIncorrectAccusation(int playerID) {
        if (playerID != currentPlayerID) {
            return;
        }

        recordReplay(PublicReplay.Event.ACCUSATION, playerID);
        screen.notifyAccusationIncorrect(
                playerName(playerID)
        );

        step = Step.FINISHED;
        previousStep = null;

        disableActions();

        actions.closeInvestigationDialogs();

        screen.getTurnHUD().setPhase("ACCUSATION FAILED");
    }

    /**
     * Applies the elimination.
     *
     * @param playerID player ID (<code>int</code>)
     */
    private void applyElimination(int playerID) {
        Player eliminated = findPlayer(playerID);

        if (eliminated == null || eliminated.isEliminated()) {
            return;
        }

        eliminated.eliminate();
        recordReplay(PublicReplay.Event.ELIMINATION, playerID);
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

    /**
     * Refreshes the active players.
     */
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

    /**
     * Finishes the match without winner.
     */
    private void finishMatchWithoutWinner() {
        finishMatchInterface();

        screen.getTurnHUD().setPhase("CASE UNSOLVED");

        screen.showNotification(
                NoirToastManager.Type.WARNING,
                "INVESTIGATION OVER",
                "All detectives have been eliminated. No winner."
        );
    }

    /**
     * Finishes the match interface.
     */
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

    /**
     * Performs the begin turn operation.
     */
    private void recordReplay(PublicReplay.Event event, int actorId) {
        try {
            screen.recordPublicReplay(event, actorId, currentPlayerID, players.stream()
                    .map(p -> new PublicReplay.Piece(p.getPlayerID(), p.getName(), p.getPiece().getX(),
                            p.getPiece().getY(), p.isEliminated())).toList());
        } catch (RuntimeException ex) { System.err.println("[REPLAY] " + ex.getMessage()); }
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
        recordReplay(PublicReplay.Event.TURN, currentPlayerID);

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

    /**
     * Applies the turn change.
     *
     * @param nextPlayerID next player ID (<code>int</code>)
     * @param previousPlayerID previous player ID (<code>int</code>)
     * @param timeExpired time expired (<code>boolean</code>)
     */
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

    /**
     * Applies the timer update.
     *
     * @param playerID player ID (<code>int</code>)
     * @param remainingSeconds remaining seconds (<code>int</code>)
     * @param totalSeconds total seconds (<code>int</code>)
     */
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

        if (waitingForStart) {
            waitingForStart = false;
            if (screen.isOpeningDealPending()) screen.skipOpeningDeal();
            updatePhase();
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

    /**
     * Performs the synchronization error operation.
     *
     * @param message message (<code>String</code>)
     */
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

    /**
     * Performs the uninstall board listeners operation.
     */
    private void uninstallBoardListeners() {
        if (boardMouseListener == null) {
            return;
        }

        removeBoardListeners(board);

        boardMouseListener = null;
        lastHoveredTile = null;

        board.clearPreviewPath();
    }

    /**
     * Removes the board listeners.
     *
     * @param component component (<code>Component</code>)
     */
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

    /**
     * Closes the resources managed by this object.
     */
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