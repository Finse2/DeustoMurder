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
 * Acts as an intermediate layer between the application and the underlying<br>
 * GameClient simplifying communication.<br>
 *<br>
 * Provides methods for:<br>
 * <br>
 *      managing connections,<br>
 *      sending game actions,<br>
 *      communicating with other players,<br>
 *      updating lobby information and<br>
 *      processing incoming network packets.<br>
 *<br>
 * Incoming packets are distributed through Listener interface.<br>
 * <br>
 * This allows other components to react to network events withougth having to handle the networking part.<br>
 *<br>
 * @see GameClient
 * @see Packet
 * @see Listener
 */
public final class Client {
    /**
     * Defines the callbacks associated with events received from the server, all methods implement default-s that can and may have to be manually over-written.<br>
     * Note : Implementations that modify Swing components should perform those modifications on the EDT (Event Dispatch Thread).<br>
     */
    public interface Listener {
        /**
         * Invoked when the server accepts the client's connection.
         * @param playerID identifier assigned to the connected player
         */
        default void onConnected(int playerID) {}

        /**
         * Invoked when the server accepts the client's connection,<br>
         * providing additional information about the server's lobby synchronization support.<br>
         * Delegates to the original callback for backward compatibility. <br>
         * <br>
         * @param playerID identifier assigned to the connected player
         * @param supportsLobbyState whether lobby synchronization is supported
         */
        default void onConnected(int playerID, boolean supportsLobbyState) { onConnected(playerID); }

        /**
         * Invoked when an updated snapshot of the lobby is received.<br>
         * @param snapshot packet containing the synchronized lobby state
         */
        default void onLobbyState(LobbyStatePacket snapshot) {}

        /**
         * Invoked when a lobby return notification is received.<br>
         * @param packet packet containing the lobby return information
         */
        default void onLobbyReturn(LobbyReturnPacket packet) {}

        /**
         * Invoked when a confirmed game-over packet associated with the current match is received.<br>
         * @param packet packet containing the game-over information
         */
        default void onGameOverPacket(GameOverPacket packet) {}

        /**
         * Invoked when a player joins the network session.<br>
         * @param playerID network identifier of joined player
         * @param playerName display name of joined player
         * @param computerName name of player's computer
         */
        default void onPlayerJoined(int playerID, String playerName, String computerName) {}

        /**
         * Invoked when a player joins the network session, including their persistent profile identifier.<br>
         * Delegates to the original callback for backward compatibility. <br>
         *
         * @param playerID network identifier of joined player
         * @param playerName display name of joined player
         * @param computerName name of player's computer
         * @param profileId unique identifier of player's profile
         */
        default void onPlayerJoined(int playerID, String playerName, String computerName, UUID profileId) {
            onPlayerJoined(playerID, playerName, computerName);
        }

        /**
         * Invoked when a player movement packet is received.<br>
         *
         * @param playerID identifier of the player who moved
         * @param x destination X coordinate
         * @param y destination Y coordinate
         * @param distance movement distance reported in the packet
         */
        default void onPlayerMoved(int playerID, int x, int y, int distance) {}

        /**
         * Invoked when a card-showing packet is received.<br>
         *
         * @param card serializable representation of the revealed card
         * @param fromUser name of the player revealing the card
         * @param targetUser name of the intended recipient
         * @param targetPlayerID network identifier of the recipient
         */
        default void onCardShown(Serializable card, String fromUser, String targetUser, int targetPlayerID) {}

        /**
         * Invoked when the server confirms the beginning of a match.<br>
         */
        default void onGameStarted() {}

        /**
         * Invoked when a game action packet is received from the server.<br>
         * @param packet packet describing the received game action
         */
        default void onGameAction(GameActionPacket packet) {}

        /**
         * Invoked when server confirms the beginning of a match, providing the complete game-start packet.<br>
         * @param packet packet containing match initialization information.
         */
        default void onGameStarted(GameStartPacket packet) { onGameStarted(); }

        /**
         * Invoked when server reports the completion of the current match.
         * @param result result containing the completed match information
         */
        default void onMatchCompleted(NetworkMatchResult result) {}

        /**
         * Invoked when server confirms that the current match has ended.
         * @param winner name of the winning player
         */
        default void onGameOver(String winner) {}

        /**
         * Invoked when a message is received through the general chat channel.
         *
         * @param playerID network identifier of the sender
         * @param senderName display name of the sender
         * @param text content of the received message
         */
        default void onChatMessage(int playerID, String senderName, String text) {}

        /**
         * Invoked when the underlying client reports that its connection has been closed.
         */
        default void onDisconnected() {}

        /**
         * Invoked when an exception is reported by the underlying networking implementation. <br>
         * By default, prints the exception's stack trace.<br>
         *
         * @param exception exception reported by the network client
         */
        default void onError(Exception exception) { exception.printStackTrace(); }
    }

    /** Underlying network client responsible for exchanging packets with the server. */
    private final GameClient client;

    /** Optional : Listener responsible for handling network events. */
    private final Listener listener;

    /** Thread-safe collection of Listeners -->  responsible for managing general chat messages. */
    private final List<BiConsumer<String, String>> chatListeners = new CopyOnWriteArrayList<>();

    /** Thread-safe collection of Listeners -->  responsible for managing complete chat packets. */
    private final List<Consumer<ChatMessagePacket>> chatPacketListeners = new CopyOnWriteArrayList<>();

    /**
     * Creates a client associated with the specified server without registering a general network event Listener.
     *
     * @param host address of the server
     * @param port port on which the server is listening
     */
    public Client(String host, int port) { this(host, port, null); }

    /**
     * Creates a client associated with the specified server and registers an<br>
     * optional listener that specifies how to handle network events.<br>
     *<br>
     * Initializes underlying GameClient and defines the functions<br>
     * responsible for processing incoming packets, disconnections and networking exceptions.<br>
     *<br>
     * @param host address of the server
     * @param port port on which the server is listening
     * @param listener listener responsible for handling network events, or null
     */
    public Client(String host, int port, Listener listener) {
        this.listener = listener;
        this.client = new GameClient(host, port, new GameClient.PacketListener() {
            /**
             * Forwards incoming packets to the client's packet dispatcher.
             * @param packet packet received from server
             */
            @Override public void onPacket(Packet packet) { dispatch(packet); }

            /**Notifies registered Listener when the underlying network connection is closed.*/
            @Override public void onDisconnected() {
                if (Client.this.listener != null) { Client.this.listener.onDisconnected(); }
            }

            /**Forwards networking exceptions to the registered listener, if a Listener has been previously specified.
             * @param exception exception reported by the network client
             */
            @Override public void onError(Exception exception) {
                if (Client.this.listener != null) { Client.this.listener.onError(exception); }
            }
        });
    }

    /**
     * Establishes connection using local player's profile identifier without providing a custom portrait.
     *
     * @param userName display name of the player
     * @param computerName name of the player's computer
     * @throws IOException if a networking error occurs while connecting
     * @throws IllegalStateException if the ApplicationContext is not initialized
     *
     * @see ApplicationContext
     */
    public void connect(String userName, String computerName) throws IOException {
        connectWithPortrait(userName, computerName, null);
    }

    /**
     * Establishes a connection using the local player's profile identifier and an optional portrait. <br>
     * The profile identifier is obtained from the shared ApplicationContext.
     *
     * @param userName display name of the player
     * @param computerName name of the player's computer
     * @param portrait array containing the portrait's pixel data, or null
     * @throws IOException if a networking error occurs while connecting
     * @throws IllegalStateException if the ApplicationContext is not initialized
     *
     * @see ApplicationContext
     */
    public void connectWithPortrait(String userName, String computerName, int[] portrait) throws IOException {
        ApplicationContext context = ApplicationContext.getInstance();
        if (!context.isInitialized()) { throw new IllegalStateException("Application context is not initialized."); }
        connect(userName, computerName, context.getLocalPlayerId(), portrait);
    }

    /**
     * Establishes connection using an explicitly provided profile identifier without providing a custom portrait.
     *
     * @param userName display name of the player
     * @param computerName name of the player's computer
     * @param profileId unique identifier of the player's profile
     * @throws IOException if a networking error occurs while connecting
     * @throws NullPointerException if the profile identifier is null
     */
    public void connect(String userName, String computerName, UUID profileId) throws IOException {
        connect(userName, computerName, profileId, null);
    }

    /**
     * Establishes a connection with the server using the player's identity and an optional portrait.<br>
     * Delegates connection process to the underlying GameClient, provided profile identifier must not be null <br>
     *
     * @param userName display name of the player
     * @param computerName name of the player's computer
     * @param profileId unique identifier of the player's profile
     * @param portrait array containing the portrait's pixel data, or null
     * @throws IOException if a networking error occurs while connecting
     * @throws NullPointerException if profile identifier is null
     */
    public void connect(String userName, String computerName, UUID profileId, int[] portrait) throws IOException {
        client.connect(userName, computerName, Objects.requireNonNull(profileId), portrait);
    }

    /**
     * Sends an updated player portrait to the server if:<br>
     *      -->     lobby state synchronization is supported by current connection.<br>
     * @param pixels array containing the updated portrait's pixel data
     */
    public void updateLobbyPortrait(int[] pixels) {
        if (client.supportsLobbyState()) { client.sendPacket(new LobbyPortraitPacket(pixels)); }
    }

    /**
     * Sends a game-start packet to the server to initiate the match.<br>
     * Does not directly initialize the local game. <br>
     */
    public void startGame() { client.sendPacket(new GameStartPacket(true)); }

    /**
     * Sends a player movement packet containing the destination coordinates, <br>
     * movement distance and network identifier of the local player.<br>
     * <br>
     * @param x destination X coordinate
     * @param y destination Y coordinate
     * @param distance movement distance associated with the action
     */
    public void movePlayer(int x, int y, int distance) {
        client.sendPacket(new PlayerMovePacket(x, y, distance, client.getPlayerID()));
    }

    /**
     * Sends a game action containing coordinate-based or numerical <br>
     * parameters to the server. <br>
     * <br>
     * @param actionType type of game action being requested
     * @param x X coordinate or first numerical action parameter
     * @param y Y coordinate or second numerical action parameter
     * @throws IllegalStateException if the client is not connected
     */
    public void sendGameAction(GameActionType actionType, int x, int y) {
        requireConnection();
        client.sendPacket(new GameActionPacket(actionType, client.getPlayerID(), x, y));
    }

    /**
     * Sends an investigation action containing an actor, a weapon and a room to the server.
     *
     * This method is restricted to suggestions and accusations.<br>
     * All three investigation elements must be provided (meaning neither can be null).<br>
     *
     * @param actionType investigation action being requested
     * @param actorName name of the suspected actor
     * @param weaponName name of the suspected weapon
     * @param roomName name of the suspected room
     * @throws IllegalStateException if the client is not connected
     * @throws IllegalArgumentException if the action is invalid or any investigation element is null / blank
     */
    public void sendGameAction(GameActionType actionType, String actorName, String weaponName, String roomName) {
        requireConnection();
        // restrict this overload to investigation-related actions.
        if (actionType != GameActionType.MAKE_SUGGESTION && actionType != GameActionType.MAKE_ACCUSATION) {
            throw new IllegalArgumentException("Invalid investigation action.");
        }
        // ensure that all three investigation elements are specified.
        if (actorName == null || actorName.isBlank() || weaponName == null || weaponName.isBlank() || roomName == null || roomName.isBlank()) {
            throw new IllegalArgumentException("Actor, weapon and room are required.");
        }
        client.sendPacket(new GameActionPacket(actionType, client.getPlayerID(), actorName, weaponName, roomName));
    }

    /**
     * Requests the use of a secret passage.<br>
     * The numerical parameters are set to zero because this action does not specify destination coordinates.<br>
     * As they are considered implicit (from a certain location, only a certain destination is accessible via passage jump)<br>
     * @throws IllegalStateException if the client is not connected
     */
    public void requestSecretPassage() { sendGameAction(GameActionType.USE_SECRET_PASSAGE, 0, 0); }

    /**
     * Sends suggestion to the server containing a possible combination of actor, weapon and room.
     *
     * @param actorName name of the suspected actor
     * @param weaponName name of the suspected weapon
     * @param roomName name of the suspected room
     * @throws IllegalStateException if the client is not connected
     * @throws IllegalArgumentException if any argument is null / blank
     */
    public void makeSuggestion(String actorName, String weaponName, String roomName) {
        sendGameAction(GameActionType.MAKE_SUGGESTION, actorName, weaponName, roomName);
    }

    /**
     * Sends an accusation containing the player's proposed solution to the murder.
     *
     * @param actorName name of the accused actor
     * @param weaponName name of the alleged murder weapon
     * @param roomName name of the alleged murder location
     * @throws IllegalStateException if the client is not connected
     * @throws IllegalArgumentException if any argument is null / blank
     */
    public void makeAccusation(String actorName, String weaponName, String roomName) {
        sendGameAction(GameActionType.MAKE_ACCUSATION, actorName, weaponName, roomName);
    }

    /**
     * Sends the player's selected card in response to a refutation request.<br>
     * The request identifier associates the selected card with the corresponding investigation.<br>
     *
     * @param requestID identifier of the pending refutation request
     * @param cardType category of the selected card
     * @param cardName name of the selected card
     * @throws IllegalStateException if the client is not connected
     * @throws IllegalArgumentException if the request identifier is not positive or the card information is null or blank
     */
    public void selectRefutationCard(int requestID, String cardType, String cardName) {
        requireConnection();
        // Validate the request identifier and selected card information.
        if (requestID <= 0 || cardType == null || cardType.isBlank() || cardName == null || cardName.isBlank()) {
            throw new IllegalArgumentException("A valid refutation choice is required.");
        }
        client.sendPacket(new GameActionPacket(GameActionType.SELECT_REFUTATION_CARD, client.getPlayerID(), requestID, 0, null, null, null, cardType, cardName));
    }

    /**
     * Ensures that the underlying network client is connected before executing an operation that requires an active connection.
     * @throws IllegalStateException if the client is not connected
     */
    private void requireConnection() {
        if (!client.isConnected()) { throw new IllegalStateException("Client is not connected."); }
    }

    /**
     * Sends a request to reveal a card to a specific player.<br>
     * The recipient is identified by their network player identifier.<br>
     *<br>
     * @param card serializable representation of the card to reveal
     * @param targetPlayerID network identifier of the intended recipient
     */
    public void showCard(Serializable card, int targetPlayerID) {
        client.sendPacket(new CardShowPacket(card, null, null, targetPlayerID));
    }

    /** Return from the completed match without closing the connection.<br>
     * Requests a return to the lobby while preserving existing network connection.<br>
     * Provided match identifier must correspond to the current match, preventing requests belonging to outdated game sessions. <br>
     *
     * @param matchId unique identifier of the completed match
     * @throws IllegalStateException if the client is not connected or
     * the match is no longer active on this connection
     * @throws NullPointerException if the match identifier is null
     */
    public void requestLobbyReturn(UUID matchId) {
        requireConnection();
        Objects.requireNonNull(matchId, "matchId");
        // Prevent lobby return requests from outdated matches.
        if (!matchId.equals(client.getCurrentMatchId())) {
            throw new IllegalStateException("This match is no longer active on this connection.");
        }
        client.sendPacket(LobbyReturnPacket.request(matchId));
    }

    /**
     * Sends a game-over packet containing the winner's name, witch implicitly means that its confirmation flag set to true. <br>
     * @param winner name of the winning player
     */
    public void endGame(String winner) { client.sendPacket(new GameOverPacket(true, winner)); }

    /**
     * Sends detailed game-over information associated with the current match, including the winning player and the solution to the murder.
     *
     * @param winnerID network identifier of the winning player
     * @param winnerName name of the winning player
     * @param murderer name of the actual murderer
     * @param weapon name of the actual murder weapon
     * @param room name of the actual murder location
     * @throws IllegalStateException if there is no current match
     */
    public void endGame(int winnerID, String winnerName, String murderer, String weapon, String room) {
        UUID matchId = client.getCurrentMatchId();
        // A detailed match result must belong to an existing match.
        if (matchId == null) { throw new IllegalStateException("There is no current match."); }
        client.sendPacket(new GameOverPacket(matchId, winnerID, winnerName, murderer, weapon, room));
    }

    //-----


    //GENERAL


    /**
     * Sends a message through the GENERAL chat channel. <br>
     * Messages must contain between 1 and 500 characters after removing surrounding whitespace.<br>
     *
     * @param message content of the message to send
     * @throws IllegalArgumentException if the message is null / blank or exceeds 500 characters after stripping whitespace
     */
    public void sendChatMessage(String message) {
        // Validate the message before transmitting it.
        if (message == null || message.isBlank() || message.strip().length() > 500) {
            throw new IllegalArgumentException("Message must contain 1 to 500 characters");
        }
        client.sendPacket(new ChatMessagePacket(-1, null, message.strip()));
    }

    //PRIVATE

    /**
     * Sends a private chat message addressed to a specific player using the PRIVATE chat channel.
     *
     * @param recipient name of the intended recipient
     * @param message content of the private message
     * @throws IllegalArgumentException if the recipient is null or blank,
     * or if the message is null, blank or exceeds 500 characters
     * after stripping whitespace
     */
    public void sendPrivateMessage(String recipient, String message) {
        // Ensure that the private message has a recipient.
        if (recipient == null || recipient.isBlank()) { throw new IllegalArgumentException("Recipient cannot be empty"); }
        // Apply the same message restrictions as the general chat.
        if (message == null || message.isBlank() || message.strip().length() > 500) {
            throw new IllegalArgumentException("Message must contain 1 to 500 characters");
        }
        client.sendPacket(new ChatMessagePacket(-1, null, message.strip(), ChatChannel.PRIVATE, recipient.trim()));
    }

    //-----

    /**
     * Registers a Listener that receives complete chat packets,<br>
     * including GENERAL and PRIVATE messages delivered to this client.<br>
     *
     * @param listener consumer responsible for processing chat packets
     * @throws NullPointerException if the listener is null
     */
    public void addChatPacketListener(Consumer<ChatMessagePacket> listener) {
        chatPacketListeners.add(Objects.requireNonNull(listener));
    }

    /**
     * Removes a previously registered chat packet listener.<br>
     *
     * @param listener chat packet listener to remove
     */
    public void removeChatPacketListener(Consumer<ChatMessagePacket> listener) { chatPacketListeners.remove(listener); }

    /**
     * Registers a listener interested in general chat messages.
     * The listener receives the sender's name and message content
     * as its first and second arguments, respectively.
     *
     * @param listener consumer responsible for handling general chat messages
     * @throws NullPointerException if the listener is null
     */
    public void addChatListener(BiConsumer<String, String> listener) { chatListeners.add(Objects.requireNonNull(listener)); }

    /**
     * Removes a previously registered general chat listener.
     *
     * @param listener general chat listener to remove
     */
    public void removeChatListener(BiConsumer<String, String> listener) { chatListeners.remove(listener); }

    /**
     * Disconnects the client from the server by delegating the disconnection process to the underlying GameClient object.
     */
    public void disconnect() { client.disconnect(); }

    /**
     * Checks whether the underlying network client currently
     * reports an active connection.
     *
     * @return true if the client is connected, false otherwise
     */
    public boolean isConnected() {
        return client.isConnected();
    }

    /**
     * Checks whether network latency measurement is supported by the current connection.
     * @return true if ping measurement is supported, false otherwise
     */
    public boolean supportsPing() { return client.supportsPing(); }

    /**
     * Retrieves the network latency reported by the underlying client.
     * @return reported round-trip latency in milliseconds
     */
    public long getPingMillis() { return client.getPingMillis(); }

    /**
     * Retrieves the network identifier assigned to the local player.
     * @return network identifier of the local player
     */
    public int getPlayerID() { return client.getPlayerID(); }

    /**
     * Retrieves the match unique identifier currently associated with the client's connection.
     *
     * @return current match identifier, or null if there is no current match
     */
    public UUID getCurrentMatchId() { return client.getCurrentMatchId(); }

    /**
     * Retrieves persistent profile identifier associated with underlying network client.<br>
     * <br>
     * Note : Unlike the network player identifier, this identifier represents the<br>
     *        player's profile rather than their position within a session.<br>
     *
     * @return profile identifier reported by the underlying client
     */
    public UUID getProfileId() { return client.getProfileId(); }

    /**
     * Processes incoming network packets and forwards their information to the corresponding event Listener-s.<br>
     * <br>
     * Acts as the central packet dispatcher of the client.<br>
     * Concrete type of each packet determines which callback must be invoked.<br>
     * <br>
     * Chat packets are processed independently of the general network Listener.<br>
     * Complete chat packets are delivered to packet listeners,<br>
     * while general messages are additionally delivered to general<br>
     * chat listeners.<br>
     *<br>
     * Game-start notifications require confirmation.<br>
     * Game-over notifications additionally require the packet's match identifier<br>
     * to correspond to the current match.<br>
     *<br>
     * Packets without corresponding handling branch are ignored.<br>
     * Callback-s are invoked directly on the thread executing this method.<br>
     *
     * @param packet incoming packet received from the server
     * @see Listener
     * @see Packet
     */
    private void dispatch(Packet packet) {
        // process chat packets independently of the general network listener.
        if (packet instanceof ChatMessagePacket chatPacket) {
            // notify listeners interested in complete chat packets.
            for (Consumer<ChatMessagePacket> chatListener : chatPacketListeners) { chatListener.accept(chatPacket); }

            // only general messages are forwarded to general chat listeners.
            if (chatPacket.getChannel() == ChatChannel.GENERAL) {
                if (listener != null) listener.onChatMessage(chatPacket.getSenderID(), chatPacket.getSenderName(), chatPacket.getMessage());
                for (BiConsumer<String, String> chatListener : chatListeners) chatListener.accept(chatPacket.getSenderName(), chatPacket.getMessage());
            }
            return;
        }

        // all remaining packet types require a registered network listener.
        if (listener == null) { return; }
        // connection accepted by the server.
        if (packet instanceof JoinAcceptedPacket acceptedPacket) {
            listener.onConnected(acceptedPacket.getPlayerID(), acceptedPacket.supportsLobbyState());

            // updated lobby state received from the server.
        } else if (packet instanceof LobbyStatePacket snapshot) {
            listener.onLobbyState(snapshot);

            // process lobby return notifications, excluding requests.
        } else if (packet instanceof LobbyReturnPacket returnPacket) {
            if (!returnPacket.isRequest()) { listener.onLobbyReturn(returnPacket); }

            // a player has joined the network session.
        } else if (packet instanceof PlayerJoinedPacket joinedPacket) {
            listener.onPlayerJoined(joinedPacket.getPlayerID(), joinedPacket.getPlayerName(), joinedPacket.getComputerName(), joinedPacket.getProfileId());

            // a player movement packet has been received.
        } else if (packet instanceof PlayerMovePacket movePacket) {
            listener.onPlayerMoved(movePacket.getPlayerID(), movePacket.getPlayerPosX(), movePacket.getPlayerPosY(), movePacket.getMoveDistance());

            // a game action has been received from the server.
        } else if (packet instanceof GameActionPacket actionPacket) {
            listener.onGameAction(actionPacket);

            // a card has been revealed to a player.
        } else if (packet instanceof CardShowPacket cardShowPacket) {
            listener.onCardShown(cardShowPacket.getShowCard(), cardShowPacket.getUser(), cardShowPacket.getTargetUser(), cardShowPacket.getTargetUserID());

            // only confirmed game-start packets trigger the corresponding callback.
        } else if (packet instanceof GameStartPacket startPacket && startPacket.isConfirmed()) {
            listener.onGameStarted(startPacket);

            // only confirmed game-over packets associated with the current
            // match can trigger the match completion callbacks.
        } else if (packet instanceof GameOverPacket gameOverPacket && gameOverPacket.isConfirmed()
                && Objects.equals(client.getCurrentMatchId(), gameOverPacket.getMatchId())) {
            listener.onGameOver(gameOverPacket.getWinner());
            listener.onGameOverPacket(gameOverPacket);
            listener.onMatchCompleted(gameOverPacket.getMatchResult());
        }
    }
}