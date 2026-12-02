
package Networking.server;


import Networking.common.Packet;
import Networking.common.PacketType;
import Networking.common.ChatChannel;
import Networking.common.GameActionType;

import Networking.packets.GameActionPacket;
import Networking.packets.CardShowPacket;
import Networking.packets.ChatMessagePacket;
import Networking.packets.JoinAcceptedPacket;
import Networking.packets.JoinPacket;
import Networking.packets.LobbyStatePacket;
import Networking.packets.LobbyPortraitPacket;
import Networking.packets.PlayerJoinedPacket;
import Networking.packets.PlayerMovePacket;
import game.core.Game;
import game.turns.ServerMovementValidator;
import game.core.GameSetup;
import game.core.GameStartResult;

import model.Actor;
import model.Player;
import model.Card;
import model.Room;
import model.Weapon;
import model.Piece;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.Comparator;
import app.ApplicationContext;
import utils.JDBC.DAO.PlayerDAO;

import java.io.IOException;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import java.util.Map;
import java.util.HashMap;
import java.util.Optional;
import java.util.UUID;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.random.RandomGenerator;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import Networking.match.NetworkMatchManager;
import Networking.match.NetworkMatchResult;

import Networking.packets.GameStartPacket;
import Networking.packets.GameOverPacket;

import java.util.ArrayList;
import java.util.List;
import Networking.match.NetworkAchievementTracker;

public final class GameServer {

    // SERVER FIELDS

    private final NetworkMatchManager matchManager = new NetworkMatchManager();
    private NetworkAchievementTracker achievementTracker;
    private Game activeGame;

    private boolean diceRolledThisTurn;

    private final ServerMovementValidator movementValidator = new ServerMovementValidator();

    private int remainingMoves;
    private boolean movedThisTurn;
    private static final int TURN_DURATION_SECONDS = 60;

    private final ScheduledExecutorService turnTimerExecutor =
            Executors.newSingleThreadScheduledExecutor(task -> {
                Thread thread = new Thread(task, "Server-TurnTimer");
                thread.setDaemon(true);
                return thread;
            });

    private ScheduledFuture<?> turnTimerTask;
    private long turnDeadlineNanos;
    private long turnSequence;
    private int lastBroadcastSeconds = -1;

    private static final int[][] START_POSITIONS = {
            {0, 5},
            {22, 5},
            {22, 15},
            {0, 16}
    };

    private volatile UUID hostProfileId;
    private long lobbyRevision;
    private final RandomGenerator castingRandom;

    private final int port;

    private final Map<Integer, ServersClientHandler> clients =
            new ConcurrentHashMap<>();

    private final AtomicInteger nextPlayerID =
            new AtomicInteger(1);

    private final ExecutorService clientExecutor =
            Executors.newCachedThreadPool();

    private volatile boolean running;

    private volatile ServerSocket serverSocket;

    // CONSTRUCTOR

    public GameServer(int port) {

        this(
                port,
                ApplicationContext.getInstance()
                        .isInitialized()

                        ? ApplicationContext.getInstance()
                        .getLocalPlayerId()

                        : null
        );
    }

    public GameServer(
            int port,
            UUID hostProfileId
    ) {
        this(port, hostProfileId, RandomGenerator.getDefault());
    }

    public GameServer(int port, UUID hostProfileId, RandomGenerator castingRandom) {
        this.castingRandom = java.util.Objects.requireNonNull(castingRandom);
        if (port < 0 || port > 65535) {

            throw new IllegalArgumentException(
                    "Port must be between 0 and 65535"
            );
        }

        this.port = port;

        this.hostProfileId = hostProfileId;
    }
    public int getPort() {

        ServerSocket socket = serverSocket;

        if (socket == null || socket.isClosed()) {
            throw new IllegalStateException(
                    "Server is not running."
            );
        }

        return socket.getLocalPort();
    }



    // START SERVER

    public void start() {

        if (running) {

            throw new IllegalStateException(
                    "Server is already running"
            );
        }

        try (ServerSocket listeningSocket =
                     new ServerSocket(port)) {

            serverSocket = listeningSocket;
            running = true;
            LocalServerRegistry.register(this);

            System.out.println("Server started:");

            System.out.println(
                    "  Listening address: "
                            + listeningSocket
                            .getInetAddress()
                            .getHostAddress()
            );

            System.out.println(
                    "  Port: "
                            + listeningSocket.getLocalPort()
            );


            while (running) {

                Socket clientSocket =
                        listeningSocket.accept();

                int playerID =
                        nextPlayerID.getAndIncrement();

                ServersClientHandler handler =
                        new ServersClientHandler(
                                clientSocket,
                                this,
                                playerID
                        );

                clients.put(playerID, handler);

                clientExecutor.execute(handler);
            }

        } catch (IOException e) {

            if (running) {

                System.err.println(
                        "Server stopped because it "
                                + "could not accept clients: "
                                + e.getMessage()
                );
            }

        } finally {

            running = false;

            LocalServerRegistry.unregister(this);

            serverSocket = null;

            disconnectClients();
        }
    }

    // STOP SERVER

    public void stop() {

        running = false;

        LocalServerRegistry.unregister(this);

        ServerSocket socket =
                serverSocket;

        if (socket != null) {

            try {

                socket.close();

            } catch (IOException e) {

                System.err.println(
                        "Error closing server socket: "
                                + e.getMessage()
                );
            }
        }

        disconnectClients();
    }

    // PACKET HANDLING

    void handlePacket(
            Packet packet,
            ServersClientHandler handler
    ) {

        if (packet == null || handler == null) {

            return;
        }

        PacketType type =
                packet.getPacketType();

        if (type == null) {

            return;
        }

        // Clients must complete JOIN before
        // sending any other packets.

        if (type != PacketType.JOIN
                && !handler.hasJoined()) {

            System.err.println(
                    "Ignoring packet from "
                            + "unregistered client."
            );

            return;
        }

        switch (type) {

            case JOIN ->
                    handleJoin(packet, handler);

            case CARD_SHOW ->
                    handleCardShow(packet, handler);


            case PLAYER_MOVE ->
                    handlePlayerMove(packet, handler);

            case GAME_ACTION ->
                    handleGameAction(packet, handler);

            case GAME_START ->
                    handleGameStart(packet, handler);

            case GAME_OVER ->
                    handleGameOver(packet, handler);

            case CHAT_MESSAGE ->
                    handleChatMessage(packet, handler);

            case LOBBY_PORTRAIT -> updatePortrait(packet, handler);


            case JOIN_ACCEPTED, PLAYER_JOINED, LOBBY_STATE ->

                    System.err.println(
                            "Ignoring server-only packet "
                                    + "from player "
                                    + handler.getPlayerID()
                    );
        }
    }

    // HANDLE PLAYER JOIN

    private synchronized void handleJoin(
            Packet packet,
            ServersClientHandler handler
    ) {

        if (!(packet instanceof JoinPacket joinPacket)) {

            return;
        }

        if (handler.hasJoined()) {
            return;
        }

        if (matchManager.isInProgress()) {

            sendSystemMessage(
                    handler,
                    "An investigation is already in progress."
            );

            handler.disconnect();

            return;
        }
        UUID profileId =
                joinPacket.getProfileId();

        // REJECT MISSING PROFILE UUID

        if (profileId == null) {

            System.err.println(
                    "Rejected player with missing profile ID."
            );

            handler.disconnect();

            return;
        }

        String userName = cleanName(

                joinPacket.getUserName(),

                "Player " + handler.getPlayerID()
        );

        String computerName = cleanName(

                joinPacket.getComputerName(),

                "Unknown computer"
        );

        if (userName.length() > 64) {

            System.err.println(
                    "Player name is too long."
            );

            handler.disconnect();

            return;
        }

        // CHECK FOR DUPLICATE IDENTITIES

        for (ServersClientHandler existing :
                clients.values()) {

            if (existing == handler) {

                continue;
            }

            if (profileId.equals(
                    existing.getProfileId()
            )) {

                System.err.println(
                        "Duplicate player profile: "
                                + profileId
                );

                handler.disconnect();

                return;
            }

            if (userName.equals(
                    existing.getUserName()
            )) {

                System.err.println(
                        "Duplicate player name: "
                                + userName
                );

                handler.disconnect();

                return;
            }
        }

        // REGISTER PROFILE IN HOST DATABASE

        int slot = availableSlot();
        if (slot < 0) {
            sendSystemMessage(handler, "The courtyard is full.");
            handler.disconnect();
            return;
        }

        ApplicationContext context =
                ApplicationContext.getInstance();

        if (context.isInitialized()) {

            try {

                PlayerDAO playerDAO =
                        new PlayerDAO(
                                context.getDatabase()
                        );

                playerDAO.getOrCreatePlayer(
                        profileId,
                        userName
                );

                // Preserve the host's local profile name.

                if (!profileId.equals(
                        context.getLocalPlayerId()
                )) {

                    playerDAO.updateName(
                            profileId,
                            userName
                    );
                }

                playerDAO.updateLastSeen(
                        profileId
                );

            } catch (Exception e) {

                System.err.println(
                        "Could not register player profile: "
                                + e.getMessage()
                );

                handler.disconnect();

                return;
            }
        }

        // STORE PLAYER INFORMATION

        handler.assignLobbySlot(slot, drawCharacter(), joinPacket.supportsLobbyState(), joinPacket.portrait());
        handler.setProfileId(profileId);

        handler.setComputerName(computerName);

        handler.setUserName(userName);

        // CONFIRM PLAYER CONNECTION

        handler.sendPacket(
                new JoinAcceptedPacket(
                        handler.getPlayerID(), handler.receivesLobbyState()
                )
        );

        // SEND EXISTING PLAYERS TO THE NEW CLIENT

        for (ServersClientHandler existing :
                clients.values()) {

            if (existing == handler
                    || !existing.hasJoined()) {

                continue;
            }

            handler.sendPacket(
                    new PlayerJoinedPacket(

                            existing.getPlayerID(),

                            existing.getUserName(),

                            existing.getComputerName(),

                            existing.getProfileId()
                    )
            );
        }

        // ANNOUNCE NEW PLAYER TO EXISTING CLIENTS

        broadcastExcept(

                new PlayerJoinedPacket(

                        handler.getPlayerID(),

                        userName,

                        computerName,

                        profileId
                ),

                handler
        );

        broadcastSystemMessage(

                userName
                        + " has joined the investigation."
        );
        broadcastLobbyState();

        System.out.println(

                "Player connected: "

                        + userName

                        + " | Session ID: "

                        + handler.getPlayerID()

                        + " | Profile ID: "

                        + profileId
        );
    }

    // HANDLE CHAT MESSAGES

    private void handleChatMessage(
            Packet packet,
            ServersClientHandler sender
    ) {

        if (!(packet instanceof ChatMessagePacket chatPacket)
                || !sender.hasJoined()) {

            return;
        }

        String message =
                chatPacket.getMessage();

        if (message == null
                || message.isBlank()
                || message.strip().length() > 500) {

            return;
        }

        ChatChannel channel =
                chatPacket.getChannel();

        if (channel == null
                || channel == ChatChannel.SYSTEM) {

            return;
        }

        switch (channel) {

            case GENERAL -> {

                ChatMessagePacket authoritative =
                        new ChatMessagePacket(

                                sender.getPlayerID(),

                                sender.getUserName(),

                                message.strip(),

                                ChatChannel.GENERAL,

                                null
                        );

                broadcastExcept(
                        authoritative,
                        sender
                );
            }

            case PRIVATE ->

                    handlePrivateMessage(

                            sender,

                            chatPacket.getRecipient(),

                            message.strip()
                    );

            case SYSTEM -> {

                // Only the server can generate
                // system messages.
            }
        }
    }

    // HANDLE PRIVATE MESSAGES

    private void handlePrivateMessage(
            ServersClientHandler sender,
            String recipient,
            String message
    ) {

        if (recipient == null
                || recipient.isBlank()) {

            sendSystemMessage(
                    sender,
                    "Invalid recipient."
            );

            return;
        }

        ServersClientHandler target = null;

        // FIND RECIPIENT

        for (ServersClientHandler client :
                clients.values()) {

            if (client.hasJoined()
                    && recipient.equals(
                    client.getUserName()
            )) {

                if (target != null) {

                    sendSystemMessage(
                            sender,
                            "Recipient name is ambiguous."
                    );

                    return;
                }

                target = client;
            }
        }

        if (target == null) {

            sendSystemMessage(
                    sender,
                    "The recipient is not connected."
            );

            return;
        }

        if (target == sender) {

            sendSystemMessage(
                    sender,
                    "You cannot send a private message "
                            + "to yourself."
            );

            return;
        }

        // CREATE AUTHORITATIVE MESSAGE

        ChatMessagePacket authoritative =
                new ChatMessagePacket(

                        sender.getPlayerID(),

                        sender.getUserName(),

                        message,

                        ChatChannel.PRIVATE,

                        target.getUserName()
                );

        // SEND TO RECIPIENT

        target.sendPacket(authoritative);

        // RETURN MESSAGE TO SENDER

        sender.sendPacket(authoritative);
    }

    // SEND INDIVIDUAL SYSTEM MESSAGE

    private void sendSystemMessage(
            ServersClientHandler target,
            String message
    ) {

        target.sendPacket(

                new ChatMessagePacket(

                        -1,

                        "System",

                        message,

                        ChatChannel.SYSTEM,

                        null
                )
        );
    }

    // HANDLE CARD REVELATION

    private void handleCardShow(
            Packet packet,
            ServersClientHandler handler
    ) {

        if (!(packet instanceof CardShowPacket cardShowPacket)) {

            return;
        }

        ServersClientHandler target =
                clients.get(
                        cardShowPacket.getTargetUserID()
                );

        if (target == null
                || !target.hasJoined()) {

            System.err.println(

                    "Target player not found: "

                            + cardShowPacket.getTargetUserID()
            );

            return;
        }

        target.sendPacket(

                new CardShowPacket(

                        cardShowPacket.getShowCard(),

                        handler.getUserName(),

                        target.getUserName(),

                        target.getPlayerID()
                )
        );
    }

    // HANDLE PLAYER MOVEMENT

    private void handlePlayerMove(
            Packet packet,
            ServersClientHandler handler
    ) {
        sendSystemMessage(
                handler,
                "Legacy movement packets are not supported."
        );
    }

    // HANDLE GAME ACTIONS


    private synchronized void handleGameAction(
            Packet packet,
            ServersClientHandler handler
    ) {
        if (!(packet instanceof GameActionPacket actionPacket)) {
            return;
        }

        if (!handler.hasJoined()) {
            return;
        }

        if (!matchManager.isInProgress() || activeGame == null) {
            return;
        }

        if (!matchManager.containsPlayer(handler.getPlayerID())) {
            return;
        }

        GameActionType actionType = actionPacket.getActionType();

        if (actionType == null) {
            return;
        }

        if (turnDeadlineNanos != 0L && System.nanoTime() - turnDeadlineNanos >= 0L) {
            advanceTurn(true);
            return;
        }

        switch (actionType) {
            case ROLL_DICE -> handleDiceRoll(handler);

            case MOVE_PLAYER -> handleMoveRequest(
                    actionPacket, handler
            );

            case END_TURN -> handleEndTurn(handler);

            case DICE_RESULT, MOVE_ACCEPTED, MOVE_REJECTED,
                 TURN_CHANGED, END_TURN_REJECTED, TURN_TIMER_UPDATE -> {
                System.err.println(
                        "[MATCH] Client attempted to send a server-only action."
                );
            }

            case MAKE_ACCUSATION -> {
                sendSystemMessage(
                        handler,
                        "This action is not available yet."
                );
            }
        }
    }



    private void handleDiceRoll(ServersClientHandler handler) {
        if (activeGame == null || activeGame.isGameOver()) {
            return;
        }

        Player current = activeGame.getCurrentPlayer();

        if (current == null) {
            return;
        }

        if (current.getPlayerID() != handler.getPlayerID()) {
            sendSystemMessage(handler, "It's not your turn.");
            return;
        }

        if (diceRolledThisTurn) {
            sendSystemMessage(handler, "You have already rolled the dice.");
            return;
        }

        int total = activeGame.rollDice();

        int first = activeGame.getDice().getFirstDie();
        int second = activeGame.getDice().getSecondDie();

        diceRolledThisTurn = true;
        remainingMoves = total;

        if (achievementTracker != null) {

            achievementTracker.recordDiceRoll(

                    handler.getPlayerID(),

                    first,

                    second
            );
        }

        matchManager.recordDiceRoll(
                handler.getPlayerID()
        );

        broadcast(new GameActionPacket(
                GameActionType.DICE_RESULT,
                handler.getPlayerID(),
                first,
                second
        ));

        System.out.println("[MATCH] " + current.getName() + " rolled " + first + " + " + second + " = " + total);
    }




    private void handleMoveRequest(
            GameActionPacket packet,
            ServersClientHandler handler
    ) {
        if (activeGame == null || activeGame.isGameOver()) {
            rejectMovement(packet, handler);
            return;
        }

        Player current = activeGame.getCurrentPlayer();

        if (current == null
                || current.getPlayerID() != handler.getPlayerID()
                || !diceRolledThisTurn
                || movedThisTurn
                || remainingMoves <= 0) {
            rejectMovement(packet, handler);
            return;
        }

        int x = packet.getX();
        int y = packet.getY();

        int distance = movementValidator.shortestDistance(
                current,
                activeGame.getPlayers(),
                x,
                y,
                remainingMoves
        );

        if (distance <= 0) {
            rejectMovement(packet, handler);
            return;
        }

        String previousRoom =
                movementValidator.getRoomName(current);

        current.getPiece().setPosition(x, y);

        String destinationRoom =
                movementValidator.getRoomName(current);

        if (achievementTracker != null) {

            achievementTracker.recordMovement(

                    current.getPlayerID(),

                    distance,

                    previousRoom,

                    destinationRoom
            );
        }

        matchManager.recordMovement(

                current.getPlayerID(),

                distance
        );


        remainingMoves = 0;
        movedThisTurn = true;

        broadcast(new GameActionPacket(
                GameActionType.MOVE_ACCEPTED,
                current.getPlayerID(),
                x,
                y
        ));

        System.out.println("[MATCH] " + current.getName()
                + " moved to (" + x + ", " + y + ")"
                + " | Distance: " + distance);
    }


    private void handleEndTurn(ServersClientHandler handler) {
        Player current = activeGame == null ? null : activeGame.getCurrentPlayer();

        if (activeGame == null
                || activeGame.isGameOver()
                || current == null
                || current.getPlayerID() != handler.getPlayerID()
                || !diceRolledThisTurn) {

            handler.sendPacket(new GameActionPacket(
                    GameActionType.END_TURN_REJECTED,
                    handler.getPlayerID(),
                    0,
                    0
            ));
            return;
        }
        advanceTurn(false);
    }


    private synchronized void advanceTurn(boolean timeExpired) {
        if (activeGame == null || activeGame.isGameOver()) {
            stopTurnTimer();
            return;
        }

        Player current = activeGame.getCurrentPlayer();

        if (current == null) {
            stopTurnTimer();
            return;
        }
        stopTurnTimer();
        int previousPlayerID = current.getPlayerID();
        activeGame.nextTurn(false);
        Player next = activeGame.getCurrentPlayer();
        if (next == null || activeGame.isGameOver()) {
            return;
        }

        diceRolledThisTurn = false;
        remainingMoves = 0;
        movedThisTurn = false;
        if (achievementTracker != null) {

            achievementTracker.recordTurn(
                    next.getPlayerID()
            );
        }

        matchManager.recordTurn(
                next.getPlayerID()
        );

        broadcast(new GameActionPacket(
                GameActionType.TURN_CHANGED,
                next.getPlayerID(),
                previousPlayerID,
                timeExpired ? 1 : 0
        ));

        System.out.println("[MATCH] Turn changed: "
                + current.getName() + " -> " + next.getName()
                + (timeExpired ? " (TIME EXPIRED)" : ""));

        startTurnTimer();
    }

    private synchronized void startTurnTimer() {
        stopTurnTimer();

        if (activeGame == null
                || activeGame.isGameOver()
                || activeGame.getCurrentPlayer() == null) {
            return;
        }

        long sequence = turnSequence;

        turnDeadlineNanos = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(TURN_DURATION_SECONDS);

        lastBroadcastSeconds = -1;

        broadcastTurnTimer(TURN_DURATION_SECONDS);

        turnTimerTask = turnTimerExecutor.scheduleAtFixedRate(() -> tickTurnTimer(sequence),
                0,
                200,
                TimeUnit.MILLISECONDS
        );
    }

    private synchronized void tickTurnTimer(long sequence) {
        if (sequence != turnSequence
                || activeGame == null
                || activeGame.isGameOver()
                || !matchManager.isInProgress()) {
            return;
        }

        long remainingNanos = Math.max(
                0L,
                turnDeadlineNanos - System.nanoTime()
        );

        int remainingSeconds = (int) Math.ceil(
                remainingNanos / 1_000_000_000.0
        );

        broadcastTurnTimer(remainingSeconds);

        if (remainingNanos == 0L) {
            advanceTurn(true);
        }
    }

    private void broadcastTurnTimer(int remainingSeconds) {
        if (activeGame == null
                || activeGame.getCurrentPlayer() == null
                || remainingSeconds == lastBroadcastSeconds) {
            return;
        }

        lastBroadcastSeconds = remainingSeconds;

        broadcast(new GameActionPacket(
                GameActionType.TURN_TIMER_UPDATE,
                activeGame.getCurrentPlayer().getPlayerID(),
                remainingSeconds,
                TURN_DURATION_SECONDS
        ));
    }

    private synchronized void stopTurnTimer() {
        turnSequence++;
        if (turnTimerTask != null) {
            turnTimerTask.cancel(false);
            turnTimerTask = null;
        }
        turnDeadlineNanos = 0L;
        lastBroadcastSeconds = -1;
    }


    private void rejectMovement(
            GameActionPacket packet,
            ServersClientHandler handler
    ) {
        handler.sendPacket(new GameActionPacket(
                GameActionType.MOVE_REJECTED,
                handler.getPlayerID(),
                packet.getX(),
                packet.getY()
        ));
    }



    // BROADCAST TO ALL REGISTERED PLAYERS

    private void broadcast(Packet packet) {

        for (ServersClientHandler client :
                clients.values()) {

            if (client.hasJoined()) {

                client.sendPacket(packet);
            }
        }
    }

    // BROADCAST EXCEPT ONE PLAYER

    private void broadcastExcept(
            Packet packet,
            ServersClientHandler excludedClient
    ) {
        for (ServersClientHandler client :
                clients.values()) {
            if (client != excludedClient
                    && client.hasJoined()) {
                client.sendPacket(packet);
            }
        }
    }

    private synchronized void closeActiveGame() {

        stopTurnTimer();

        if (achievementTracker != null) {

            achievementTracker.cancelMatch(
                    "Active game closed"
            );

            achievementTracker = null;
        }

        if (activeGame != null) {

            activeGame.closeGame();

            activeGame = null;
        }
    }

    // DISCONNECT ALL CLIENTS

    private void disconnectClients() {

        closeActiveGame();

        for (ServersClientHandler client :
                clients.values()) {

            client.disconnect();
        }

        clientExecutor.shutdownNow();
        turnTimerExecutor.shutdownNow();
    }

    // BROADCAST SYSTEM MESSAGE

    private void broadcastSystemMessage(
            String message
    ) {

        ChatMessagePacket packet =
                new ChatMessagePacket(

                        -1,

                        "System",

                        message,

                        ChatChannel.SYSTEM,

                        null
                );

        broadcast(packet);
    }

    // CLEAN PLAYER NAMES

    private String cleanName(
            String value,
            String fallback
    ) {

        if (value == null || value.isBlank()) {

            return fallback;
        }

        return value.trim();
    }

    // REMOVE DISCONNECTED CLIENT

    synchronized void removeClient(
            ServersClientHandler handler
    ) {

        boolean removed =
                clients.remove(

                        handler.getPlayerID(),

                        handler
                );

        if (removed
                && running
                && handler.hasJoined()) {

            if (isHost(handler)) {
                stop();
                return;
            }
            broadcastLobbyState();
            broadcastSystemMessage(

                    handler.getUserName()

                            + " has left the investigation."
            );
        }
    }

    // Called under the same monitor as admission, removal and portrait updates.
    private int availableSlot() {
        boolean[] occupied = new boolean[LobbyStatePacket.CAPACITY];
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined()) {
                occupied[client.lobbySlot()] = true;
            }
        }
        for (int i = 0; i < occupied.length; i++) {
            if (!occupied[i]) return i;
        }
        return -1;
    }

    private int drawCharacter() {
        List<Integer> available = new ArrayList<>(LobbyStatePacket.CHARACTER_COUNT);
        for (int role = 0; role < LobbyStatePacket.CHARACTER_COUNT; role++) available.add(role);
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined()) available.remove(Integer.valueOf(client.lobbyCharacter()));
        }
        return available.get(castingRandom.nextInt(available.size()));
    }

    private synchronized void updatePortrait(Packet packet, ServersClientHandler handler) {
        if (packet instanceof LobbyPortraitPacket picture && handler.receivesLobbyState()
                && clients.get(handler.getPlayerID()) == handler) {
            handler.setPortrait(picture.pixels());
            broadcastLobbyState();
        }
    }

    private void broadcastLobbyState() {
        List<LobbyStatePacket.Member> members = clients.values().stream()
                .filter(ServersClientHandler::hasJoined)
                .sorted(java.util.Comparator.comparingInt(ServersClientHandler::lobbySlot))
                .map(client -> client.lobbyMember(isHost(client)))
                .toList();
        LobbyStatePacket snapshot = new LobbyStatePacket(++lobbyRevision, members);
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined() && client.receivesLobbyState()) {
                client.sendPacket(snapshot);
            }
        }
    }

    // GET PERMANENT PROFILE UUID BY SESSION ID

    public Optional<UUID> getProfileId(
            int playerID
    ) {

        ServersClientHandler handler =
                clients.get(playerID);

        if (handler == null
                || !handler.hasJoined()) {

            return Optional.empty();
        }

        return Optional.of(
                handler.getProfileId()
        );
    }

    // GET ALL CONNECTED PLAYER PROFILES

    public Map<Integer, UUID> getConnectedProfiles() {

        Map<Integer, UUID> result =
                new HashMap<>();

        for (ServersClientHandler handler :
                clients.values()) {

            if (handler.hasJoined()) {

                result.put(

                        handler.getPlayerID(),

                        handler.getProfileId()
                );
            }
        }

        return Map.copyOf(result);
    }

    // GET CLIENT COUNT

    public int getClientCount() {

        return clients.size();
    }

    // GET REGISTERED PLAYER COUNT

    public int getRegisteredPlayerCount() {

        return getConnectedProfiles().size();
    }

    // SERVER STATE

    public boolean isRunning() {

        return running;
    }

    private boolean isHost(
            ServersClientHandler handler
    ) {

        return handler != null

                && handler.hasJoined()

                && hostProfileId != null

                && hostProfileId.equals(
                handler.getProfileId()
        );
    }


    private Game createServerGame() {

        Game game = new Game();

        List<Actor> actors = GameSetup.createActors();

        List<ServersClientHandler> connectedPlayers =
                new ArrayList<>();

        for (ServersClientHandler client : clients.values()) {

            if (client.hasJoined()) {
                connectedPlayers.add(client);
            }
        }

        connectedPlayers.sort(
                Comparator.comparingInt(
                        ServersClientHandler::lobbySlot
                )
        );

        for (ServersClientHandler client : connectedPlayers) {

            int slot = client.lobbySlot();

            int character = client.lobbyCharacter();

            if (slot < 0 || slot >= START_POSITIONS.length) {
                throw new IllegalStateException(
                        "Invalid player slot."
                );
            }

            if (character < 0 || character >= actors.size()) {
                throw new IllegalStateException(
                        "Invalid character assignment."
                );
            }

            Actor actor = actors.get(character);

            Player player = new Player(
                    actor,
                    new ArrayList<>(),
                    client.getPlayerID(),
                    client.getUserName()
            );

            // Preserve the network player ID.

            player.setPlayerID(client.getPlayerID());

            // Initialize the player's position.

            int[] position = START_POSITIONS[slot];

            player.getPiece().setPosition(
                    position[0],
                    position[1]
            );

            game.addPlayer(player);
        }

        GameStartResult result = game.startGame(false);

        if (!result.isSuccessful()) {

            game.closeGame();

            throw new IllegalStateException(
                    result.getMessage()
            );
        }

        return game;
    }

    private GameStartPacket.CardData encodeCard(Card card) {

        if (card instanceof Actor actor) {

            return new GameStartPacket.CardData(
                    "Actor",
                    actor.getName()
            );
        }

        if (card instanceof Weapon weapon) {

            return new GameStartPacket.CardData(
                    "Weapon",
                    weapon.getName()
            );
        }

        if (card instanceof Room room) {

            return new GameStartPacket.CardData(
                    "Room",
                    room.getName()
            );
        }

        throw new IllegalArgumentException("Unsupported card type.");
    }


    private void sendInitialGameState(UUID matchId) {

        if (activeGame == null || activeGame.getCurrentPlayer() == null) {
            return;
        }

        int currentPlayerID = activeGame.getCurrentPlayer().getPlayerID();

        // PUBLIC CLUES

        List<GameStartPacket.CardData> clues = new ArrayList<>();

        for (Card card : activeGame.getClues()) {
            clues.add(encodeCard(card));
        }

        // PRIVATE PLAYER CARDS

        for (Player player : activeGame.getPlayers()) {
            ServersClientHandler target = clients.get(player.getPlayerID());

            if (target == null || !target.hasJoined()) {
                continue;
            }
            List<GameStartPacket.CardData> cards = new ArrayList<>();

            for (Card card : player.getCards()) {
                cards.add(encodeCard(card));
            }

            GameStartPacket packet = new GameStartPacket(
                    matchId,
                    hostProfileId,
                    matchManager.getStartedAt(),
                    currentPlayerID,
                    cards,
                    clues
                    );

            target.sendPacket(packet);

            System.out.println(
                    "[MATCH] Sent "
                            + cards.size()
                            + " private cards and "
                            + clues.size()
                            + " public clues to player "
                            + player.getPlayerID()
            );
        }
    }




    private void printGameState() {

        if (activeGame == null) {
            return;
        }
        System.out.println("\n--- GAME INITIALIZED ---");
        for (Player player : activeGame.getPlayers()) {
            System.out.println(
                    player.getName()
                            + " | ID: " + player.getPlayerID()
                            + " | Cards: " + player.getCards().size()
            );
        }

        Player current = activeGame.getCurrentPlayer();

        if (current != null) {
            System.out.println(
                    "Current turn: " + current.getName()
            );
        }
    }

    private synchronized void handleGameStart(
            Packet packet,
            ServersClientHandler handler
    ) {

        if (!(packet instanceof GameStartPacket request)) {
            return;
        }

        if (!request.getGameStart()
                || request.getMatchId() != null) {
            return;
        }

        // Only the host can start the match.

        if (!isHost(handler)) {

            sendSystemMessage(
                    handler,
                    "Only the host can start the game."
            );

            return;
        }

        // Prevent duplicate match starts.

        if (matchManager.isInProgress()) {

            sendSystemMessage(
                    handler,
                    "A match is already in progress."
            );

            return;
        }

        // Collect registered participants.

        List<NetworkMatchManager.Participant> participants =
                new ArrayList<>();

        List<Actor> actors = GameSetup.createActors();

        List<ServersClientHandler> orderedClients =
                new ArrayList<>(clients.values());

        orderedClients.sort(
                Comparator.comparingInt(
                        ServersClientHandler::lobbySlot
                )
        );

        for (ServersClientHandler client : orderedClients) {

            if (!client.hasJoined()) {
                continue;
            }

            int character = client.lobbyCharacter();

            if (character < 0 || character >= actors.size()) {

                sendSystemMessage(
                        handler,
                        "Invalid character assignment."
                );

                return;
            }

            participants.add(
                    new NetworkMatchManager.Participant(
                            client.getPlayerID(),
                            client.getProfileId(),
                            client.getUserName(),
                            actors.get(character).getName()
                    )
            );
        }

        if (participants.size() < 2
                || participants.size() > START_POSITIONS.length) {

            sendSystemMessage(
                    handler,
                    "Between two and four players are required."
            );

            return;
        }

        // Initialize the authoritative game.

        Game newGame;

        try {

            newGame = createServerGame();

        } catch (IllegalArgumentException
                 | IllegalStateException e) {

            sendSystemMessage(
                    handler,
                    e.getMessage()
            );

            return;
        }

        // Register the network match.

        UUID matchId;

        try {

            matchId = matchManager.startMatch(
                    hostProfileId,
                    participants
            );

        } catch (IllegalArgumentException
                 | IllegalStateException e) {

            newGame.closeGame();

            sendSystemMessage(
                    handler,
                    e.getMessage()
            );

            return;
        }

        // Store the initialized game.

        if (activeGame != null) {
            activeGame.closeGame();
        }

        activeGame = newGame;
        achievementTracker = NetworkAchievementTracker.start(

                matchManager,

                activeGame,

                START_POSITIONS.length
        );

        int firstPlayerId =
                activeGame.getCurrentPlayer().getPlayerID();

        achievementTracker.recordTurn(firstPlayerId);

        matchManager.recordTurn(firstPlayerId);

        diceRolledThisTurn = false;

        remainingMoves = 0;
        movedThisTurn = false;

        // Broadcast the confirmed match start.

        sendInitialGameState(matchId);
        startTurnTimer();

        broadcastSystemMessage(
                "The investigation has started."
        );

        printGameState();
    }



    private synchronized void handleGameOver(
            Packet packet,
            ServersClientHandler handler
    ) {

        if (!(packet instanceof GameOverPacket request)) {
            return;
        }

        if (!request.getGameOver()) {
            return;
        }

        // Clients cannot supply completed match results.

        if (request.hasMatchResult()) {

            sendSystemMessage(
                    handler,
                    "Clients cannot submit final match results."
            );

            return;
        }

        // Only the host can finalize a match.

        if (!isHost(handler)) {

            sendSystemMessage(
                    handler,
                    "Only the host can finalize the match."
            );

            return;
        }

        // Validate the match UUID.

        UUID matchId = request.getMatchId();

        if (matchId == null
                || !matchId.equals(matchManager.getMatchId())) {

            sendSystemMessage(
                    handler,
                    "Invalid or outdated match UUID."
            );

            return;
        }

        // Validate the winner.

        int winnerSessionId = request.getWinnerID();

        if (!matchManager.containsPlayer(winnerSessionId)) {

            sendSystemMessage(
                    handler,
                    "Invalid match winner."
            );

            return;
        }

        boolean alreadyCompleted =
                matchManager.getState()
                        == NetworkMatchManager.State.COMPLETED;

        NetworkMatchResult result;

        try {

            result = matchManager.completeMatch(
                    matchId,
                    winnerSessionId,
                    request.getMurderer(),
                    request.getWeapon(),
                    request.getRoom()
            );

        } catch (IllegalArgumentException
                 | IllegalStateException e) {

            sendSystemMessage(
                    handler,
                    e.getMessage()
            );

            return;
        }

        // Return the existing result for duplicate requests.

        if (alreadyCompleted) {

            handler.sendPacket(
                    new GameOverPacket(result)
            );

            return;
        }

        closeActiveGame();

        // Broadcast identical results to all participants.

        broadcast(new GameOverPacket(result));

        broadcastSystemMessage(
                "The investigation has ended."
        );

        System.out.println(
                "Match completed: " + result.matchId()
        );

        System.out.println(
                "Winner: " + result.getWinnerName()
        );

        System.out.println(
                "Duration: " + result.durationMillis() + " ms"
        );
    }
    public Optional<NetworkMatchResult> getCompletedMatch() {

        return matchManager.getCompletedResult();
    }


    synchronized Optional<LocalServerRegistry.ServerSnapshot>
    getAdministrativeSnapshot() {

        ServerSocket socket = serverSocket;

        if (!running
                || socket == null
                || socket.isClosed()) {

            return Optional.empty();
        }

        List<LocalServerRegistry.PlayerSnapshot> players =
                clients.values()

                        .stream()

                        .filter(ServersClientHandler::hasJoined)

                        .sorted(
                                Comparator.comparingInt(
                                        ServersClientHandler::getPlayerID
                                )
                        )

                        .map(client ->

                                new LocalServerRegistry.PlayerSnapshot(

                                        client.getPlayerID(),

                                        sanitizeAdministrativeName(
                                                client.getUserName()
                                        ),

                                        isHost(client)
                                )
                        )

                        .toList();

        return Optional.of(

                new LocalServerRegistry.ServerSnapshot(

                        socket.getLocalPort(),

                        clients.size(),

                        players,

                        matchManager.getState().name(),

                        matchManager.getMatchId(),

                        matchManager.getPlayerCount()
                )
        );
    }

    private static String sanitizeAdministrativeName(
            String name
    ) {

        if (name == null || name.isBlank()) {

            return "Unknown player";
        }

        return name.replaceAll(
                "[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]", "?"
        );
    }



}
