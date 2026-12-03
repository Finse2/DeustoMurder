
package Networking;

import Networking.client.GameClient;
import Networking.common.Packet;
import Networking.common.ChatChannel;
import Networking.common.GameActionType;
import Networking.packets.GameActionPacket;
import Networking.packets.CardShowPacket;
import Networking.packets.ChatMessagePacket;
import Networking.packets.GameOverPacket;
import Networking.packets.GameStartPacket;
import Networking.packets.JoinAcceptedPacket;
import Networking.packets.PlayerJoinedPacket;
import Networking.packets.LobbyStatePacket;
import Networking.packets.LobbyReturnPacket;
import Networking.packets.LobbyPortraitPacket;
import Networking.packets.PlayerMovePacket;
import Networking.match.NetworkMatchResult;

import app.ApplicationContext;

import java.io.IOException;
import java.io.Serializable;
import java.util.UUID;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class Client {

    public interface Listener {

        default void onConnected(int playerID) {}

        default void onConnected(int playerID, boolean supportsLobbyState) {
            onConnected(playerID);
        }

        default void onLobbyState(LobbyStatePacket snapshot) {}

        default void onLobbyReturn(LobbyReturnPacket packet) {}

        default void onGameOverPacket(GameOverPacket packet) {}

        default void onPlayerJoined(
                int playerID,
                String playerName,
                String computerName
        ) {}

        default void onPlayerJoined(
                int playerID,
                String playerName,
                String computerName,
                UUID profileId
        ) {
            onPlayerJoined(playerID, playerName, computerName);
        }

        default void onPlayerMoved(
                int playerID,
                int x,
                int y,
                int distance
        ) {}

        default void onCardShown(
                Serializable card,
                String fromUser,
                String targetUser,
                int targetPlayerID
        ) {}

        default void onGameStarted() {}

        default void onGameAction(GameActionPacket packet) {}

        default void onGameStarted(GameStartPacket packet) {
            onGameStarted();
        }

        default void onMatchCompleted(NetworkMatchResult result) {}

        default void onGameOver(String winner) {}

        default void onChatMessage(
                int playerID,
                String senderName,
                String text
        ) {}

        default void onDisconnected() {}

        default void onError(Exception exception) {
            exception.printStackTrace();
        }
    }

    private final GameClient client;
    private final Listener listener;

    private final List<BiConsumer<String, String>> chatListeners =
            new CopyOnWriteArrayList<>();

    private final List<Consumer<ChatMessagePacket>> chatPacketListeners =
            new CopyOnWriteArrayList<>();

    public Client(String host, int port) {
        this(host, port, null);
    }

    public Client(String host, int port, Listener listener) {
        this.listener = listener;

        this.client = new GameClient(
                host,
                port,
                new GameClient.PacketListener() {

                    @Override
                    public void onPacket(Packet packet) {
                        dispatch(packet);
                    }

                    @Override
                    public void onDisconnected() {
                        if (Client.this.listener != null) {
                            Client.this.listener.onDisconnected();
                        }
                    }

                    @Override
                    public void onError(Exception exception) {
                        if (Client.this.listener != null) {
                            Client.this.listener.onError(exception);
                        }
                    }
                }
        );
    }

    public void connect(
            String userName,
            String computerName
    ) throws IOException {
        connectWithPortrait(userName, computerName, null);
    }

    public void connectWithPortrait(
            String userName,
            String computerName,
            int[] portrait
    ) throws IOException {

        ApplicationContext context = ApplicationContext.getInstance();

        if (!context.isInitialized()) {
            throw new IllegalStateException(
                    "Application context is not initialized."
            );
        }

        connect(
                userName,
                computerName,
                context.getLocalPlayerId(),
                portrait
        );
    }

    public void connect(
            String userName,
            String computerName,
            UUID profileId
    ) throws IOException {
        connect(userName, computerName, profileId, null);
    }

    public void connect(
            String userName,
            String computerName,
            UUID profileId,
            int[] portrait
    ) throws IOException {
        client.connect(
                userName,
                computerName,
                Objects.requireNonNull(profileId),
                portrait
        );
    }

    public void updateLobbyPortrait(int[] pixels) {
        if (client.supportsLobbyState()) {
            client.sendPacket(new LobbyPortraitPacket(pixels));
        }
    }

    public void startGame() {
        client.sendPacket(new GameStartPacket(true));
    }

    public void movePlayer(int x, int y, int distance) {
        client.sendPacket(
                new PlayerMovePacket(
                        x,
                        y,
                        distance,
                        client.getPlayerID()
                )
        );
    }

    public void sendGameAction(
            GameActionType actionType,
            int x,
            int y
    ) {
        requireConnection();

        client.sendPacket(
                new GameActionPacket(
                        actionType,
                        client.getPlayerID(),
                        x,
                        y
                )
        );
    }

    public void sendGameAction(
            GameActionType actionType,
            String actorName,
            String weaponName,
            String roomName
    ) {
        requireConnection();

        if (actionType != GameActionType.MAKE_SUGGESTION
                && actionType != GameActionType.MAKE_ACCUSATION) {
            throw new IllegalArgumentException("Invalid investigation action.");
        }

        if (actorName == null || actorName.isBlank()
                || weaponName == null || weaponName.isBlank()
                || roomName == null || roomName.isBlank()) {
            throw new IllegalArgumentException(
                    "Actor, weapon and room are required."
            );
        }

        client.sendPacket(
                new GameActionPacket(
                        actionType,
                        client.getPlayerID(),
                        actorName,
                        weaponName,
                        roomName
                )
        );
    }

    public void requestSecretPassage() {
        sendGameAction(GameActionType.USE_SECRET_PASSAGE, 0, 0);
    }

    public void makeSuggestion(
            String actorName,
            String weaponName,
            String roomName
    ) {
        sendGameAction(
                GameActionType.MAKE_SUGGESTION,
                actorName,
                weaponName,
                roomName
        );
    }

    public void makeAccusation(
            String actorName,
            String weaponName,
            String roomName
    ) {
        sendGameAction(
                GameActionType.MAKE_ACCUSATION,
                actorName,
                weaponName,
                roomName
        );
    }

    private void requireConnection() {
        if (!client.isConnected()) {
            throw new IllegalStateException("Client is not connected.");
        }
    }

    public void showCard(Serializable card, int targetPlayerID) {
        client.sendPacket(
                new CardShowPacket(card, null, null, targetPlayerID)
        );
    }

    /** Return from the completed match without closing the connection. */
    public void requestLobbyReturn(UUID matchId) {
        requireConnection();
        Objects.requireNonNull(matchId, "matchId");
        if (!matchId.equals(client.getCurrentMatchId())) {
            throw new IllegalStateException("This match is no longer active on this connection.");
        }
        client.sendPacket(LobbyReturnPacket.request(matchId));
    }

    public void endGame(String winner) {
        client.sendPacket(new GameOverPacket(true, winner));
    }

    public void endGame(
            int winnerID,
            String winnerName,
            String murderer,
            String weapon,
            String room
    ) {
        UUID matchId = client.getCurrentMatchId();

        if (matchId == null) {
            throw new IllegalStateException("There is no current match.");
        }

        client.sendPacket(
                new GameOverPacket(
                        matchId,
                        winnerID,
                        winnerName,
                        murderer,
                        weapon,
                        room
                )
        );
    }

    public void sendChatMessage(String message) {
        if (message == null
                || message.isBlank()
                || message.strip().length() > 500) {
            throw new IllegalArgumentException(
                    "Message must contain 1 to 500 characters"
            );
        }

        client.sendPacket(
                new ChatMessagePacket(-1, null, message.strip())
        );
    }

    public void sendPrivateMessage(String recipient, String message) {
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException("Recipient cannot be empty");
        }

        if (message == null
                || message.isBlank()
                || message.strip().length() > 500) {
            throw new IllegalArgumentException(
                    "Message must contain 1 to 500 characters"
            );
        }

        client.sendPacket(
                new ChatMessagePacket(
                        -1,
                        null,
                        message.strip(),
                        ChatChannel.PRIVATE,
                        recipient.trim()
                )
        );
    }

    public void addChatPacketListener(Consumer<ChatMessagePacket> listener) {
        chatPacketListeners.add(Objects.requireNonNull(listener));
    }

    public void removeChatPacketListener(Consumer<ChatMessagePacket> listener) {
        chatPacketListeners.remove(listener);
    }

    public void addChatListener(BiConsumer<String, String> listener) {
        chatListeners.add(Objects.requireNonNull(listener));
    }

    public void removeChatListener(BiConsumer<String, String> listener) {
        chatListeners.remove(listener);
    }

    public void disconnect() {
        client.disconnect();
    }

    public boolean isConnected() {
        return client.isConnected();
    }

    public int getPlayerID() {
        return client.getPlayerID();
    }

    public UUID getCurrentMatchId() {
        return client.getCurrentMatchId();
    }

    public UUID getProfileId() {
        return client.getProfileId();
    }

    private void dispatch(Packet packet) {

        if (packet instanceof ChatMessagePacket chatPacket) {

            for (Consumer<ChatMessagePacket> chatListener : chatPacketListeners) {
                chatListener.accept(chatPacket);
            }

            if (chatPacket.getChannel() == ChatChannel.GENERAL) {

                if (listener != null) {
                    listener.onChatMessage(
                            chatPacket.getSenderID(),
                            chatPacket.getSenderName(),
                            chatPacket.getMessage()
                    );
                }

                for (BiConsumer<String, String> chatListener : chatListeners) {
                    chatListener.accept(
                            chatPacket.getSenderName(),
                            chatPacket.getMessage()
                    );
                }
            }

            return;
        }

        if (listener == null) {
            return;
        }

        if (packet instanceof JoinAcceptedPacket acceptedPacket) {
            listener.onConnected(
                    acceptedPacket.getPlayerID(),
                    acceptedPacket.supportsLobbyState()
            );
        } else if (packet instanceof LobbyStatePacket snapshot) {
            listener.onLobbyState(snapshot);

        } else if (packet instanceof LobbyReturnPacket returnPacket) {
            if (!returnPacket.isRequest()) {
                listener.onLobbyReturn(returnPacket);
            }
        } else if (packet instanceof PlayerJoinedPacket joinedPacket) {
            listener.onPlayerJoined(
                    joinedPacket.getPlayerID(),
                    joinedPacket.getPlayerName(),
                    joinedPacket.getComputerName(),
                    joinedPacket.getProfileId()
            );

        } else if (packet instanceof PlayerMovePacket movePacket) {
            listener.onPlayerMoved(
                    movePacket.getPlayerID(),
                    movePacket.getPlayerPosX(),
                    movePacket.getPlayerPosY(),
                    movePacket.getMoveDistance()
            );

        } else if (packet instanceof GameActionPacket actionPacket) {
            listener.onGameAction(actionPacket);

        } else if (packet instanceof CardShowPacket cardShowPacket) {
            listener.onCardShown(
                    cardShowPacket.getShowCard(),
                    cardShowPacket.getUser(),
                    cardShowPacket.getTargetUser(),
                    cardShowPacket.getTargetUserID()
            );

        } else if (packet instanceof GameStartPacket startPacket
                && startPacket.isConfirmed()) {
            listener.onGameStarted(startPacket);

        } else if (packet instanceof GameOverPacket gameOverPacket
                && gameOverPacket.isConfirmed()
                && Objects.equals(
                client.getCurrentMatchId(),
                gameOverPacket.getMatchId()
        )) {
            listener.onGameOver(gameOverPacket.getWinner());
            listener.onGameOverPacket(gameOverPacket);
            listener.onMatchCompleted(gameOverPacket.getMatchResult());
        }
    }
}
