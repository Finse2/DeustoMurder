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

/**
 * Represents the client.
 */
public final class Client {
    /**
     * Defines the contract for listener.
     */
    public interface Listener {
        /**
         * Handles the connected event.
         *
         * @param playerID player ID (<code>int</code>)
         */
        default void onConnected(int playerID) {}
        /**
         * Handles the connected event.
         * Delegates to <code>onConnected</code>.
         *
         * @param playerID player ID (<code>int</code>)
         * @param supportsLobbyState supports lobby state (<code>boolean</code>)
         */
        default void onConnected(int playerID, boolean supportsLobbyState) { onConnected(playerID); }
        /**
         * Handles the lobby state event.
         *
         * @param snapshot snapshot (<code>LobbyStatePacket</code>)
         */
        default void onLobbyState(LobbyStatePacket snapshot) {}
        /**
         * Handles the lobby return event.
         *
         * @param packet packet (<code>LobbyReturnPacket</code>)
         */
        default void onLobbyReturn(LobbyReturnPacket packet) {}
        /**
         * Handles the game over packet event.
         *
         * @param packet packet (<code>GameOverPacket</code>)
         */
        default void onGameOverPacket(GameOverPacket packet) {}
        /**
         * Handles the player joined event.
         *
         * @param playerID player ID (<code>int</code>)
         * @param playerName player name (<code>String</code>)
         * @param computerName computer name (<code>String</code>)
         */
        default void onPlayerJoined(int playerID, String playerName, String computerName) {}
        /**
         * Handles the player joined event.
         * Delegates to <code>onPlayerJoined</code>.
         *
         * @param playerID player ID (<code>int</code>)
         * @param playerName player name (<code>String</code>)
         * @param computerName computer name (<code>String</code>)
         * @param profileId profile ID (<code>UUID</code>)
         */
        default void onPlayerJoined(int playerID, String playerName, String computerName, UUID profileId) {
            onPlayerJoined(playerID, playerName, computerName);
        }
        /**
         * Handles the player moved event.
         *
         * @param playerID player ID (<code>int</code>)
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         * @param distance distance (<code>int</code>)
         */
        default void onPlayerMoved(int playerID, int x, int y, int distance) {}
        /**
         * Handles the card shown event.
         *
         * @param card card (<code>Serializable</code>)
         * @param fromUser from user (<code>String</code>)
         * @param targetUser target user (<code>String</code>)
         * @param targetPlayerID target player ID (<code>int</code>)
         */
        default void onCardShown(Serializable card, String fromUser, String targetUser, int targetPlayerID) {}
        /**
         * Handles the game started event.
         */
        default void onGameStarted() {}
        /**
         * Handles the game action event.
         *
         * @param packet packet (<code>GameActionPacket</code>)
         */
        default void onGameAction(GameActionPacket packet) {}
        /**
         * Handles the game started event.
         * Delegates to <code>onGameStarted</code>.
         *
         * @param packet packet (<code>GameStartPacket</code>)
         */
        default void onGameStarted(GameStartPacket packet) { onGameStarted(); }
        /** GUI sessions acknowledge only after loading and the opening deal. */
        default boolean defersReady() { return false; }
        /**
         * Handles the match completed event.
         *
         * @param result result (<code>NetworkMatchResult</code>)
         */
        default void onMatchCompleted(NetworkMatchResult result) {}
        /**
         * Handles the game over event.
         *
         * @param winner winner (<code>String</code>)
         */
        default void onGameOver(String winner) {}
        /**
         * Handles the chat message event.
         *
         * @param playerID player ID (<code>int</code>)
         * @param senderName sender name (<code>String</code>)
         * @param text text (<code>String</code>)
         */
        default void onChatMessage(int playerID, String senderName, String text) {}
        /**
         * Handles the disconnected event.
         */
        default void onDisconnected() {}
        /**
         * Handles the error event.
         * Logs the exception through <code>utils.AppLog</code>.
         *
         * @param exception exception (<code>Exception</code>)
         */
        default void onError(Exception exception) { utils.AppLog.error(Client.class, "Network client error.", exception); }
    }

    /** Client stored as <code>GameClient</code>. */
    private final GameClient client;
    /** Listener stored as <code>Listener</code>. */
    private final Listener listener;
    private final java.util.concurrent.atomic.AtomicReference<Networking.bluetooth.BluetoothBridge> bluetooth = new java.util.concurrent.atomic.AtomicReference<>();
    /** Chat listeners stored as <code>List&lt;BiConsumer&lt;String, String&gt;&gt;</code>. */
    private final List<BiConsumer<String, String>> chatListeners = new CopyOnWriteArrayList<>();
    /** Chat packet listeners stored as <code>List&lt;Consumer&lt;ChatMessagePacket&gt;&gt;</code>. */
    private final List<Consumer<ChatMessagePacket>> chatPacketListeners = new CopyOnWriteArrayList<>();

    /**
     * Creates a new <code>Client</code>.
     *
     * @param host host (<code>String</code>)
     * @param port port (<code>int</code>)
     */
    public Client(String host, int port) { this(host, port, null); }
    /**
     * Creates a new <code>Client</code>.
     *
     * @param host host (<code>String</code>)
     * @param port port (<code>int</code>)
     * @param listener listener to use for notifications
     */
    public Client(String host, int port, Listener listener) {
        this(host, port, listener, false);
    }

    public Client(String host, int port, Listener listener, boolean bluetoothTransport) {
        this.listener = listener;
        this.client = new GameClient(host, port, new GameClient.PacketListener() {
            @Override public void onPacket(Packet packet) { dispatch(packet); }
            @Override public void onDisconnected() {
                closeBluetooth();
                if (Client.this.listener != null) { Client.this.listener.onDisconnected(); }
            }
            @Override public void onError(Exception exception) {
                if (Client.this.listener != null) { Client.this.listener.onError(exception); }
            }
        }, bluetoothTransport ? 90000 : 5000);
    }

    /**
     * Connects the value or state handled by this method.
     * Delegates to <code>connectWithPortrait</code>.
     *
     * @param userName user name (<code>String</code>)
     * @param computerName computer name (<code>String</code>)
     * @throws IOException if an input or output operation fails
     */
    public void connect(String userName, String computerName) throws IOException {
        connectWithPortrait(userName, computerName, null);
    }
    /**
     * Connects the with portrait.
     *
     * @param userName user name (<code>String</code>)
     * @param computerName computer name (<code>String</code>)
     * @param portrait portrait (<code>int[]</code>)
     * @throws IOException if an input or output operation fails
     */
    public void connectWithPortrait(String userName, String computerName, int[] portrait) throws IOException {
        ApplicationContext context = ApplicationContext.getInstance();
        if (!context.isInitialized()) { throw new IllegalStateException("Application context is not initialized."); }
        connect(userName, computerName, context.getLocalPlayerId(), portrait);
    }
    /**
     * Connects the value or state handled by this method.
     * Delegates to <code>connect</code>.
     *
     * @param userName user name (<code>String</code>)
     * @param computerName computer name (<code>String</code>)
     * @param profileId profile ID (<code>UUID</code>)
     * @throws IOException if an input or output operation fails
     */
    public void connect(String userName, String computerName, UUID profileId) throws IOException {
        connect(userName, computerName, profileId, null);
    }
    /**
     * Connects the value or state handled by this method.
     * Delegates to <code>client.connect</code>.
     *
     * @param userName user name (<code>String</code>)
     * @param computerName computer name (<code>String</code>)
     * @param profileId profile ID (<code>UUID</code>)
     * @param portrait portrait (<code>int[]</code>)
     * @throws IOException if an input or output operation fails
     */
    public void connect(String userName, String computerName, UUID profileId, int[] portrait) throws IOException {
        client.connect(userName, computerName, Objects.requireNonNull(profileId), portrait);
    }

    public void connectAsHost(UUID ticket, String name, String computer, UUID profile, int[] portrait)
            throws IOException {
        client.connect(name, computer, profile, portrait, Objects.requireNonNull(ticket));
    }

    public void ready(UUID matchId) {
        if (matchId != null && matchId.equals(client.getCurrentMatchId()))
            client.sendPacket(new Networking.packets.ReadyPacket(matchId));
    }
    /**
     * Updates the lobby portrait.
     *
     * @param pixels pixels (<code>int[]</code>)
     */
    public void updateLobbyPortrait(int[] pixels) {
        if (client.supportsLobbyState()) { client.sendPacket(new LobbyPortraitPacket(pixels)); }
    }
    /**
     * Starts the game.
     * Delegates to <code>client.sendPacket</code>.
     */
    public void startGame() { startGame(false); }
    public void startGame(boolean allowSpectators) { startGame(allowSpectators, 0, "DETECTIVE"); }
    public void startGame(boolean allowSpectators, int bots, String difficulty) {
        client.sendPacket(new GameStartPacket(true, allowSpectators, bots, difficulty));
    }
    /**
     * Moves the player.
     * Delegates to <code>client.sendPacket</code>.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param distance distance (<code>int</code>)
     */
    public void movePlayer(int x, int y, int distance) {
        client.sendPacket(new PlayerMovePacket(x, y, distance, client.getPlayerID()));
    }
    /**
     * Sends the game action.
     *
     * @param actionType action type (<code>GameActionType</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    public void sendGameAction(GameActionType actionType, int x, int y) {
        requireConnection();
        client.sendPacket(new GameActionPacket(actionType, client.getPlayerID(), x, y));
    }
    /**
     * Sends the game action.
     *
     * @param actionType action type (<code>GameActionType</code>)
     * @param actorName actor name (<code>String</code>)
     * @param weaponName weapon name (<code>String</code>)
     * @param roomName room name (<code>String</code>)
     */
    public void sendGameAction(GameActionType actionType, String actorName, String weaponName, String roomName) {
        requireConnection();
        if (actionType != GameActionType.MAKE_SUGGESTION && actionType != GameActionType.MAKE_ACCUSATION) {
            throw new IllegalArgumentException("Invalid investigation action.");
        }
        if (actorName == null || actorName.isBlank() || weaponName == null || weaponName.isBlank() || roomName == null || roomName.isBlank()) {
            throw new IllegalArgumentException("Actor, weapon and room are required.");
        }
        client.sendPacket(new GameActionPacket(actionType, client.getPlayerID(), actorName, weaponName, roomName));
    }
    /**
     * Performs the request secret passage operation.
     * Delegates to <code>sendGameAction</code>.
     */
    public void requestSecretPassage() { sendGameAction(GameActionType.USE_SECRET_PASSAGE, 0, 0); }
    /**
     * Performs the make suggestion operation.
     * Delegates to <code>sendGameAction</code>.
     *
     * @param actorName actor name (<code>String</code>)
     * @param weaponName weapon name (<code>String</code>)
     * @param roomName room name (<code>String</code>)
     */
    public void makeSuggestion(String actorName, String weaponName, String roomName) {
        sendGameAction(GameActionType.MAKE_SUGGESTION, actorName, weaponName, roomName);
    }
    /**
     * Performs the make accusation operation.
     * Delegates to <code>sendGameAction</code>.
     *
     * @param actorName actor name (<code>String</code>)
     * @param weaponName weapon name (<code>String</code>)
     * @param roomName room name (<code>String</code>)
     */
    public void makeAccusation(String actorName, String weaponName, String roomName) {
        sendGameAction(GameActionType.MAKE_ACCUSATION, actorName, weaponName, roomName);
    }
    /**
     * Selects the refutation card.
     *
     * @param requestID request ID (<code>int</code>)
     * @param cardType card type (<code>String</code>)
     * @param cardName card name (<code>String</code>)
     */
    public void selectRefutationCard(int requestID, String cardType, String cardName) {
        requireConnection();
        if (requestID <= 0 || cardType == null || cardType.isBlank()
                || cardName == null || cardName.isBlank()) {
            throw new IllegalArgumentException("A valid refutation choice is required.");
        }
        client.sendPacket(new GameActionPacket(GameActionType.SELECT_REFUTATION_CARD,
                client.getPlayerID(), requestID, 0, null, null, null, cardType, cardName));
    }
    /**
     * Performs the require connection operation.
     */
    private void requireConnection() {
        if (!client.isConnected()) { throw new IllegalStateException("Client is not connected."); }
    }
    /**
     * Shows the card.
     * Delegates to <code>client.sendPacket</code>.
     *
     * @param card card (<code>Serializable</code>)
     * @param targetPlayerID target player ID (<code>int</code>)
     */
    public void showCard(Serializable card, int targetPlayerID) {
        client.sendPacket(new CardShowPacket(card, null, null, targetPlayerID));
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
    /**
     * Performs the end game operation.
     * Delegates to <code>client.sendPacket</code>.
     *
     * @param winner winner (<code>String</code>)
     */
    public void endGame(String winner) { client.sendPacket(new GameOverPacket(true, winner)); }
    /**
     * Performs the end game operation.
     *
     * @param winnerID winner ID (<code>int</code>)
     * @param winnerName winner name (<code>String</code>)
     * @param murderer murderer (<code>String</code>)
     * @param weapon weapon (<code>String</code>)
     * @param room room (<code>String</code>)
     */
    public void endGame(int winnerID, String winnerName, String murderer, String weapon, String room) {
        UUID matchId = client.getCurrentMatchId();
        if (matchId == null) { throw new IllegalStateException("There is no current match."); }
        client.sendPacket(new GameOverPacket(matchId, winnerID, winnerName, murderer, weapon, room));
    }
    /**
     * Sends the chat message.
     *
     * @param message message (<code>String</code>)
     */
    public void sendChatMessage(String message) {
        if (message == null || message.isBlank() || message.strip().length() > 500) {
            throw new IllegalArgumentException("Message must contain 1 to 500 characters");
        }
        client.sendPacket(new ChatMessagePacket(-1, null, message.strip()));
    }
    /**
     * Sends the private message.
     *
     * @param recipient recipient (<code>String</code>)
     * @param message message (<code>String</code>)
     */
    public void sendPrivateMessage(String recipient, String message) {
        if (recipient == null || recipient.isBlank()) { throw new IllegalArgumentException("Recipient cannot be empty"); }
        if (message == null || message.isBlank() || message.strip().length() > 500) {
            throw new IllegalArgumentException("Message must contain 1 to 500 characters");
        }
        client.sendPacket(new ChatMessagePacket(-1, null, message.strip(), ChatChannel.PRIVATE, recipient.trim()));
    }
    /**
     * Adds the chat packet listener.
     * Delegates to <code>chatPacketListeners.add</code>.
     *
     * @param listener listener to use for notifications
     */
    public void addChatPacketListener(Consumer<ChatMessagePacket> listener) {
        chatPacketListeners.add(Objects.requireNonNull(listener));
    }
    /**
     * Removes the chat packet listener.
     * Delegates to <code>chatPacketListeners.remove</code>.
     *
     * @param listener listener to use for notifications
     */
    public void removeChatPacketListener(Consumer<ChatMessagePacket> listener) { chatPacketListeners.remove(listener); }
    /**
     * Adds the chat listener.
     * Delegates to <code>chatListeners.add</code>.
     *
     * @param listener listener to use for notifications
     */
    public void addChatListener(BiConsumer<String, String> listener) { chatListeners.add(Objects.requireNonNull(listener)); }
    /**
     * Removes the chat listener.
     * Delegates to <code>chatListeners.remove</code>.
     *
     * @param listener listener to use for notifications
     */
    public void removeChatListener(BiConsumer<String, String> listener) { chatListeners.remove(listener); }
    /** Attaches the BLE guest process to the lifetime of the client. */
    public void attachBluetooth(Networking.bluetooth.BluetoothBridge bridge) {
        if (!bluetooth.compareAndSet(null, bridge)) {
            bridge.close();
            throw new IllegalStateException("Bluetooth helper already attached.");
        }
    }
    private void closeBluetooth() {
        Networking.bluetooth.BluetoothBridge bridge = bluetooth.getAndSet(null);
        if (bridge != null) bridge.close();
    }
    /** Disconnects the client and releases its optional Bluetooth bridge. */
    public void disconnect() { try { client.disconnect(); } finally { closeBluetooth(); } }
    /**
     * Reports whether connected applies.
     * Delegates to <code>client.isConnected</code>.
     *
     * @return whether connected applies
     */
    public boolean isConnected() {
        return client.isConnected();
    }

    /**
     * Returns the result of <code>client.supportsPing</code>.
     *
     * @return the result of the check
     */
    public boolean supportsPing() { return client.supportsPing(); }
    /**
     * Returns the ping millis.
     * Delegates to <code>client.getPingMillis</code>.
     *
     * @return the ping millis
     */
    public long getPingMillis() { return client.getPingMillis(); }
    /**
     * Returns the player ID.
     * Delegates to <code>client.getPlayerID</code>.
     *
     * @return the player ID
     */
    public int getPlayerID() { return client.getPlayerID(); }
    /**
     * Returns the current match ID.
     * Delegates to <code>client.getCurrentMatchId</code>.
     *
     * @return the current match ID
     */
    public UUID getCurrentMatchId() { return client.getCurrentMatchId(); }
    /**
     * Returns the profile ID.
     * Delegates to <code>client.getProfileId</code>.
     *
     * @return the profile ID
     */
    public UUID getProfileId() { return client.getProfileId(); }

    /**
     * Dispatches the value or state handled by this method.
     *
     * @param packet packet (<code>Packet</code>)
     */
    private void dispatch(Packet packet) {
        if (packet instanceof ChatMessagePacket chatPacket) {
            for (Consumer<ChatMessagePacket> chatListener : chatPacketListeners) { chatListener.accept(chatPacket); }
            if (chatPacket.getChannel() == ChatChannel.GENERAL) {
                if (listener != null) {
                    listener.onChatMessage(chatPacket.getSenderID(), chatPacket.getSenderName(), chatPacket.getMessage());
                }
                for (BiConsumer<String, String> chatListener : chatListeners) {
                    chatListener.accept(chatPacket.getSenderName(), chatPacket.getMessage());
                }
            }
            return;
        }
        if (packet instanceof GameStartPacket start && start.isConfirmed()
                && (listener == null || !listener.defersReady())) ready(start.getMatchId());
        if (listener == null) { return; }
        if (packet instanceof JoinAcceptedPacket acceptedPacket) {
            listener.onConnected(acceptedPacket.getPlayerID(), acceptedPacket.supportsLobbyState());
        } else if (packet instanceof LobbyStatePacket snapshot) {
            listener.onLobbyState(snapshot);
        } else if (packet instanceof LobbyReturnPacket returnPacket) {
            if (!returnPacket.isRequest()) { listener.onLobbyReturn(returnPacket); }
        } else if (packet instanceof PlayerJoinedPacket joinedPacket) {
            listener.onPlayerJoined(joinedPacket.getPlayerID(), joinedPacket.getPlayerName(), joinedPacket.getComputerName(), joinedPacket.getProfileId());
        } else if (packet instanceof PlayerMovePacket movePacket) {
            listener.onPlayerMoved(movePacket.getPlayerID(), movePacket.getPlayerPosX(), movePacket.getPlayerPosY(), movePacket.getMoveDistance());
        } else if (packet instanceof GameActionPacket actionPacket) {
            listener.onGameAction(actionPacket);
        } else if (packet instanceof CardShowPacket cardShowPacket) {
            listener.onCardShown(cardShowPacket.getShowCard(), cardShowPacket.getUser(), cardShowPacket.getTargetUser(), cardShowPacket.getTargetUserID());
        } else if (packet instanceof GameStartPacket startPacket && startPacket.isConfirmed()) {
            listener.onGameStarted(startPacket);
        } else if (packet instanceof GameOverPacket gameOverPacket && gameOverPacket.isConfirmed()
                && Objects.equals(client.getCurrentMatchId(), gameOverPacket.getMatchId())) {
            listener.onGameOver(gameOverPacket.getWinner());
            listener.onGameOverPacket(gameOverPacket);
            listener.onMatchCompleted(gameOverPacket.getMatchResult());
        }
    }
}
