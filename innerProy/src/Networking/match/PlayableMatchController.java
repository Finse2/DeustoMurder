
package Networking.match;


import Networking.packets.GameStartPacket;
import Networking.Client;
import game.core.Game;
import model.Player;
import ui.chat.Chat;
import ui.match.BoardLayout;
import ui.match.cardDisplayer.PlayersCardsRenderer;
import ui.match.inGameScreen.GameActionsPanel;
import ui.match.inGameScreen.InGameScreen;

import java.awt.Color;

import utils.AllPaths.DefaultCardModels.ActorsData;
import utils.AllPaths.DefaultCardModels.RoomsData;
import utils.AllPaths.DefaultCardModels.WeaponsData;

import game.core.GameSetup;

import model.Actor;
import model.Card;
import model.Room;
import model.Weapon;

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

    private int currentPlayerID = -1;

    private Player localPlayer;

    private final List<Card> publicClues = new ArrayList<>();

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
    private Player findPlayer(int playerID) {
        for (Player player : players) {
            if (player.getPlayerID() == playerID) {
                return player;}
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
        throw new IllegalArgumentException("Unknown card: " + data.name());
    }



    private void decorateDealtCards() {
        if (localPlayer == null) {
            return;}
        decorateCards(localPlayer.getCards());
    }

    private void decorateCards(List<Card> cards) {
        List<Room> rooms = GameSetup.createRooms();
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
                    card.setCardBackGroundColor(data.getColor().darker().darker());
                    break;}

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

                    card.setCardBackGroundColor(new Color(60, 35, 25)
                    );
                    break;}
            } else if (card instanceof Room room) {
                int index = 0;
                for (int i = 0; i < rooms.size(); i++) {
                    if (rooms.get(i).getName()
                            .equals(room.getName())) {
                        index = i;
                        break;}
                }

                RoomsData[] images = RoomsData.values();

                RoomsData data = images[index % images.length];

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

        // DECODE PUBLIC CLUES
        for (GameStartPacket.CardData data : packet.getClues()) {
            publicClues.add(decodeCard(data));
        }

        // DECORATE PUBLIC CLUES

        decorateCards(publicClues);

        // UPDATE PUBLIC CLUES PANEL

        screen.setPublicClues(publicClues);
        System.out.println("[MATCH] Public clues received: " + publicClues.size());
    }




    private void refreshLocalHand() {
        if (localPlayer == null || closed) {
            return;
        }
        hand.setCards(localPlayer.getCards().toArray());

        screen.updateEvidenceCount(localPlayer.getCards().size());
    }


    private boolean isCurrentTurn() {
        return !closed && localPlayerID == currentPlayerID && step != Step.OVER;
    }

    public void initializeMatch(GameStartPacket packet) {
        if (closed) {
            return;}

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

        step = Step.WAIT_ROLL;

        screen.updateMockPlayers(players, displayedPlayer);

        actions.getDiceButton().setEnabled(false);

        actions.getEndTurnButton().setEnabled(false);

        actions.getAccusationButton().setEnabled(false);

        System.out.println("[MATCH] Local player: " + localPlayerID);

        System.out.println("[MATCH] Current player: " + currentPlayerID);

        System.out.println("[MATCH] Cards received: " + receivedCards.size());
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
