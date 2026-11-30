/** package Networking.match;

import Networking.Client;
import Networking.common.GameActionType;
import Networking.packets.GameActionPacket;

import activation.Screen.Lobby.LobbyRoster;

import game.core.Game;
import game.history.GameEvent;
import game.turns.DicePathfinder;

import model.Actor;
import model.Card;
import model.Piece;
import model.Player;
import model.Room;
import model.Weapon;

import ui.SoundEffect;
import ui.chat.Chat;
import ui.match.AccusationCard;
import ui.match.BoardLayout;
import ui.match.cardDisplayer.PlayersCardsRenderer;
import ui.match.inGameScreen.GameActionsPanel;
import ui.match.inGameScreen.InGameScreen;
import ui.noir.NoirToastManager;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;




public final class NetworkPlayableMatchController
        implements AutoCloseable {

    @Override
    public void close() throws Exception {

    }

    private enum Step {
        WAIT_ROLL,
        MOVING,
        ANIMATING_MOVE,
        FINISHED,
        OVER
    }

    // ATRIBUTOS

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

}
*/