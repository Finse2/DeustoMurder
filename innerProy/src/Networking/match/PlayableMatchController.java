
package Networking.match;

import Networking.Client;
import game.core.Game;
import model.Player;
import ui.chat.Chat;
import ui.match.BoardLayout;
import ui.match.cardDisplayer.PlayersCardsRenderer;
import ui.match.inGameScreen.GameActionsPanel;
import ui.match.inGameScreen.InGameScreen;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class PlayableMatchController implements AutoCloseable {

    private enum Step {
        WAIT_ROLL,
        MOVING,
        ANIMATING_MOVE,
        FINISHED,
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

    private final int localPlayerID;

    private Step step = Step.WAIT_ROLL;

    private Player displayedPlayer;

    private Map<Point, Integer> reachable = Map.of();

    private int rolledTotal;

    private boolean closed;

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
    }

    @Override
    public void close() {

        if (closed) {
            return;
        }

        closed = true;
        step = Step.OVER;
    }
}
