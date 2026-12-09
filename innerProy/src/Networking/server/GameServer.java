package Networking.server;
import Networking.common.Packet;
import Networking.common.PacketType;
import Networking.common.ChatChannel;
import Networking.common.GameActionType;
import Networking.packets.*;
import Networking.match.NetworkMatchManager;
import Networking.match.NetworkMatchResult;
import Networking.match.NetworkAchievementTracker;
import Networking.match.NetworkAchievementResult;
import achievements.MatchAchievementTracker;
import game.core.Game;
import game.core.GameSetup;
import game.core.GameStartResult;
import game.turns.ServerMovementValidator;
import game.turns.TurnRules;
import model.Actor;
import model.Player;
import model.Card;
import model.Room;
import model.Weapon;
import app.ApplicationContext;
import utils.JDBC.DAO.PlayerDAO;
import java.awt.Point;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
//Clase hecha con ayuda de ChatGPT
public final class GameServer {
    private UUID completedLobbyMatchId;
    private final Set<Integer> returnedLobbyPlayers = new HashSet<>();
    private final NetworkMatchManager matchManager = new NetworkMatchManager();
    private NetworkAchievementTracker achievementTracker;
    private Map<UUID, NetworkAchievementResult> completedAchievementResults = Map.of();
    private Game activeGame;
    private final TurnRules turnRules = new TurnRules();
    private final ServerMovementValidator movementValidator = new ServerMovementValidator();
    private int remainingMoves;
    private static final int REFUTATION_TIMEOUT_SECONDS = 20;
    private PendingRefutation pendingRefutation;
    private int refutationSequence;
    private int turnDurationSeconds = 150;
    private Integer adminNextDice;
    private boolean adminPaused;
    private long adminRemainingNanos;
    private static final int MAX_CONSECUTIVE_AFK_TURNS = 3;
    private final AfkTracker afkTracker = new AfkTracker(MAX_CONSECUTIVE_AFK_TURNS);
    // The local host client was kicked, but the server must finish serving the guests.
    private boolean hostDetachedByAfk;
    private final ScheduledExecutorService turnTimerExecutor = Executors.newSingleThreadScheduledExecutor(task -> {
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
    private final Map<Integer, ServersClientHandler> clients = new ConcurrentHashMap<>();
    private final AtomicInteger nextPlayerID = new AtomicInteger(1);
    private final ExecutorService clientExecutor = Executors.newCachedThreadPool();
    private volatile boolean running;
    private volatile ServerSocket serverSocket;
    public GameServer(int port) {
        this(port, ApplicationContext.getInstance().isInitialized() ? ApplicationContext.getInstance().getLocalPlayerId() : null);
    }
    public GameServer(int port, UUID hostProfileId) {
        this(port, hostProfileId, RandomGenerator.getDefault());
    }
    public GameServer(int port, UUID hostProfileId, RandomGenerator castingRandom) {
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 0 and 65535");
        }
        this.port = port;
        this.hostProfileId = hostProfileId;
        this.castingRandom = Objects.requireNonNull(castingRandom);
    }
    public int getPort() {
        ServerSocket socket = serverSocket;
        if (socket == null || socket.isClosed()) {
            throw new IllegalStateException("Server is not running.");
        }
        return socket.getLocalPort();
    }
    public void start() {
        if (running) {
            throw new IllegalStateException("Server is already running.");
        }
        try (ServerSocket listeningSocket = new ServerSocket(port)) {
            serverSocket = listeningSocket;
            running = true;
            LocalServerRegistry.register(this);
            System.out.println("Server started:");
            System.out.println("Listening address: " + listeningSocket.getInetAddress().getHostAddress());
            System.out.println("Port: " + listeningSocket.getLocalPort());
            while (running) {
                Socket clientSocket = listeningSocket.accept();
                int playerID = nextPlayerID.getAndIncrement();
                ServersClientHandler handler = new ServersClientHandler(clientSocket, this, playerID);
                clients.put(playerID, handler);
                clientExecutor.execute(handler);
            }
        } catch (IOException e) {
            if (running) {
                System.err.println("Server error: " + e.getMessage());
            }
        } finally {
            running = false;
            LocalServerRegistry.unregister(this);
            serverSocket = null;
            disconnectClients();
        }
    }
    public void stop() {
        running = false;
        LocalServerRegistry.unregister(this);
        ServerSocket socket = serverSocket;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException e) {
                System.err.println("Error closing server: " + e.getMessage());
            }
        }
        disconnectClients();
    }
    void handlePacket(Packet packet, ServersClientHandler handler) {
        if (packet == null || handler == null) {
            return;
        }
        PacketType type = packet.getPacketType();
        if (type == null) {
            return;
        }
        if (type != PacketType.JOIN && !handler.hasJoined()) {
            return;
        }
        switch (type) {
            case JOIN -> handleJoin(packet, handler);
            case CARD_SHOW -> handleCardShow(packet, handler);
            case PLAYER_MOVE -> handlePlayerMove(packet, handler);
            case GAME_ACTION -> handleGameAction(packet, handler);
            case GAME_START -> handleGameStart(packet, handler);
            case GAME_OVER -> handleGameOver(packet, handler);
            case CHAT_MESSAGE -> handleChatMessage(packet, handler);
            case LOBBY_PORTRAIT -> updatePortrait(packet, handler);
            case LOBBY_RETURN -> handleLobbyReturn(packet, handler);

            case PING -> {
                if (packet instanceof Networking.packets.PingPacket) handler.sendPacket(packet);
            }
            case JOIN_ACCEPTED, PLAYER_JOINED, LOBBY_STATE -> System.err.println("Ignoring server-only packet from player " + handler.getPlayerID());
        }
    }
    private synchronized void handleJoin(Packet packet, ServersClientHandler handler) {
        if (!(packet instanceof JoinPacket joinPacket) || handler.hasJoined()) {
            return;
        }
        if (hostDetachedByAfk || matchManager.isInProgress() || isWaitingForLobbyReturns()) {
            sendSystemMessage(handler, "An investigation is in progress or awaiting lobby returns.");
            handler.disconnect();
            return;
        }
        UUID profileId = joinPacket.getProfileId();
        if (profileId == null) {
            handler.disconnect();
            return;
        }
        String userName = cleanName(joinPacket.getUserName(), "Player " + handler.getPlayerID());
        String computerName = cleanName(joinPacket.getComputerName(), "Unknown computer");
        if (userName.length() > 64) {
            handler.disconnect();
            return;
        }
        for (ServersClientHandler existing : clients.values()) {
            if (existing == handler) {
                continue;
            }
            if (profileId.equals(existing.getProfileId()) || userName.equalsIgnoreCase(existing.getUserName())) {
                sendSystemMessage(handler, "Duplicate player identity.");
                handler.disconnect();
                return;
            }
        }
        int slot = availableSlot();
        if (slot < 0) {
            sendSystemMessage(handler, "The courtyard is full.");
            handler.disconnect();
            return;
        }
        ApplicationContext context = ApplicationContext.getInstance();
        if (context.isInitialized()) {
            try {
                PlayerDAO playerDAO = new PlayerDAO(context.getDatabase());
                playerDAO.getOrCreatePlayer(profileId, userName);
                if (!profileId.equals(context.getLocalPlayerId())) {
                    playerDAO.updateName(profileId, userName);
                }
                playerDAO.updateLastSeen(profileId);
            } catch (Exception e) {
                System.err.println("Could not register player profile: " + e.getMessage());
                handler.disconnect();
                return;
            }
        }
        handler.assignLobbySlot(slot, drawCharacter(), joinPacket.supportsLobbyState(), joinPacket.portrait());
        handler.setProfileId(profileId);
        handler.setComputerName(computerName);
        handler.setUserName(userName);
        handler.sendPacket(new JoinAcceptedPacket(handler.getPlayerID(), handler.receivesLobbyState()));
        for (ServersClientHandler existing : clients.values()) {
            if (existing == handler || !existing.hasJoined()) {
                continue;
            }
            handler.sendPacket(new PlayerJoinedPacket(existing.getPlayerID(), existing.getUserName(), existing.getComputerName(), existing.getProfileId()));
        }
        broadcastExcept(new PlayerJoinedPacket(handler.getPlayerID(), userName, computerName, profileId), handler);
        broadcastSystemMessage(userName + " has joined the investigation.");
        broadcastLobbyState();
        System.out.println("Player connected: " + userName + " | Session ID: " + handler.getPlayerID() + " | Profile ID: " + profileId);
    }
    private void handleChatMessage(Packet packet, ServersClientHandler sender) {
        if (!(packet instanceof ChatMessagePacket chatPacket) || !sender.hasJoined()) {
            return;
        }
        String message = chatPacket.getMessage();
        if (message == null || message.isBlank() || message.strip().length() > 500) {
            return;
        }
        ChatChannel channel = chatPacket.getChannel();
        if (channel == null || channel == ChatChannel.SYSTEM) {
            return;
        }
        switch (channel) {
            case GENERAL -> broadcastExcept(new ChatMessagePacket(sender.getPlayerID(), sender.getUserName(), message.strip(), ChatChannel.GENERAL, null), sender);
            case PRIVATE -> handlePrivateMessage(sender, chatPacket.getRecipient(), message.strip());
            case SYSTEM -> {
            }
        }
    }
    private void handlePrivateMessage(ServersClientHandler sender, String recipient, String message) {
        if (recipient == null || recipient.isBlank()) {
            sendSystemMessage(sender, "Invalid recipient.");
            return;
        }
        ServersClientHandler target = null;
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined() && recipient.equals(client.getUserName())) {
                if (target != null) {
                    sendSystemMessage(sender, "Recipient name is ambiguous.");
                    return;
                }
                target = client;
            }
        }
        if (target == null) {
            sendSystemMessage(sender, "The recipient is not connected.");
            return;
        }
        if (target == sender) {
            sendSystemMessage(sender, "You cannot send a private message to yourself.");
            return;
        }
        ChatMessagePacket authoritative = new ChatMessagePacket(sender.getPlayerID(), sender.getUserName(), message, ChatChannel.PRIVATE, target.getUserName());
        target.sendPacket(authoritative);
        sender.sendPacket(authoritative);
    }
    private void sendSystemMessage(ServersClientHandler target, String message) {
        target.sendPacket(new ChatMessagePacket(-1, "System", message, ChatChannel.SYSTEM, null));
    }
    private void handleCardShow(Packet packet, ServersClientHandler handler) {
        sendSystemMessage(handler, "Cards can only be revealed through a verified suggestion.");
    }
    private void handlePlayerMove(Packet packet, ServersClientHandler handler) {
        sendSystemMessage(handler, "Legacy movement packets are not supported.");
    }
    // GAME ACTIONS
    private synchronized void handleGameAction(Packet packet, ServersClientHandler handler) {
        if (!(packet instanceof GameActionPacket action) || !handler.hasJoined() || clients.get(handler.getPlayerID()) != handler || activeGame == null || activeGame.isGameOver() || !matchManager.isInProgress() || !matchManager.containsPlayer(handler.getPlayerID()) || action.getActionType() == null) {
            return;
        }
        if (action.getPlayerID() != handler.getPlayerID()) {
            sendSystemMessage(handler, "Invalid player identity.");
            return;
        }
        if (adminPaused) {
            handler.sendPacket(new GameActionPacket(GameActionType.ADMIN_ACTION_REJECTED,
                    handler.getPlayerID(), 0, 0));
            sendSystemMessage(handler, "The match is paused by an administrator.");
            return;
        }
        if (turnDeadlineNanos != 0L && System.nanoTime() - turnDeadlineNanos >= 0L) {
            advanceTurn(true);
            return;
        }
        if (pendingRefutation != null && System.nanoTime() - pendingRefutation.deadlineNanos() >= 0L) {
            resolvePendingRefutationAutomatically();
        }
        if (action.getActionType() == GameActionType.SELECT_REFUTATION_CARD) {
            handleRefutationChoice(action, handler);
            return;
        }
        if (pendingRefutation != null) {
            if (action.getActionType() == GameActionType.END_TURN) {
                rejectAction(handler, GameActionType.END_TURN_REJECTED, "Wait until the suggestion has been resolved.");
            } else {
                sendSystemMessage(handler, "Wait until the suggestion has been resolved.");
            }
            return;
        }
        switch (action.getActionType()) {
            case ROLL_DICE -> handleDiceRoll(handler);
            case MOVE_PLAYER -> handleMoveRequest(action, handler);
            case END_TURN -> handleEndTurn(handler);
            case USE_SECRET_PASSAGE -> handleSecretPassage(handler);
            case MAKE_SUGGESTION -> handleSuggestion(action, handler);
            case MAKE_ACCUSATION -> handleAccusation(action, handler);
            default -> sendSystemMessage(handler, "Clients cannot send server-only actions.");
        }
    }
    private Player actingPlayer(ServersClientHandler handler) {
        if (activeGame == null || activeGame.isGameOver()) {
            return null;
        }
        Player current = activeGame.getCurrentPlayer();
        if (current == null || current.isEliminated() || current.getPlayerID() != handler.getPlayerID()) {
            return null;
        }
        return current;
    }
    private void rejectAction(ServersClientHandler handler, GameActionType type, String reason) {
        handler.sendPacket(new GameActionPacket(type, handler.getPlayerID(), 0, 0));
        sendSystemMessage(handler, reason);
    }
    private void trackAchievement(Consumer<NetworkAchievementTracker> action) {
        if (achievementTracker == null) {
            return;
        }
        try {
            action.accept(achievementTracker);
        } catch (RuntimeException e) {
            System.err.println("[ACHIEVEMENTS] Tracking invalidated: " + e.getMessage());
            // Prevent awarding a partially tracked match.
            achievementTracker = null;
        }
    }
    private void handleDiceRoll(ServersClientHandler handler) {
        Player current = actingPlayer(handler);
        if (current == null) {
            sendSystemMessage(handler, "It is not your turn.");
            return;
        }
        if (!turnRules.canRollDice()) {
            sendSystemMessage(handler, "You cannot roll the dice at this stage of the turn.");
            return;
        }
        int total = activeGame.rollDice(adminNextDice);
        adminNextDice = null;
        int first = activeGame.getDice().getFirstDie();
        int second = activeGame.getDice().getSecondDie();
        if (!turnRules.registerDiceRoll()) {
            return;
        }
        afkTracker.recordActivity(current.getPlayerID());
        remainingMoves = total;
        trackAchievement(tracker -> tracker.recordDiceRoll(current.getPlayerID(), first, second));
        matchManager.recordDiceRoll(current.getPlayerID());
        broadcast(new GameActionPacket(GameActionType.DICE_RESULT, current.getPlayerID(), first, second));
        System.out.println("[MATCH] " + current.getName() + " rolled " + first + " + " + second + " = " + total);
    }
    private void handleMoveRequest(GameActionPacket packet, ServersClientHandler handler) {
        Player current = actingPlayer(handler);
        if (current == null || !turnRules.canMove() || remainingMoves <= 0) {
            rejectMovement(packet, handler);
            return;
        }
        int x = packet.getX();
        int y = packet.getY();
        int distance = movementValidator.shortestDistance(current, activeGame.getPlayers(), x, y, remainingMoves);
        if (distance <= 0) {
            rejectMovement(packet, handler);
            return;
        }
        String previousRoom = movementValidator.getRoomName(current);
        var destination = movementValidator.getRoomAt(new Point(x, y));
        String destinationRoom = destination == null ? null : destination.name();
        boolean leftInitialRoom = previousRoom != null;
        if (!turnRules.registerMovement(destinationRoom, leftInitialRoom)) {
            rejectMovement(packet, handler);
            return;
        }
        afkTracker.recordActivity(current.getPlayerID());
        current.getPiece().setPosition(x, y);
        remainingMoves = 0;
        trackAchievement(tracker -> tracker.recordMovement(current.getPlayerID(), distance, previousRoom, destinationRoom));
        matchManager.recordMovement(current.getPlayerID(), distance);
        broadcast(new GameActionPacket(GameActionType.MOVE_ACCEPTED, current.getPlayerID(), x, y));
        if (GameSetup.isAccusationRoom(destinationRoom)) {
            broadcastSystemMessage(current.getName() + " has entered the accusation room.");
            sendSystemMessage(handler, "You must make your final accusation before time expires.");
        }
        System.out.println("[MATCH] " + current.getName() + " moved to (" + x + ", " + y + ")" + " | Distance: " + distance);
    }
    // SECRET PASSAGES
    private void handleSecretPassage(ServersClientHandler handler) {
        Player current = actingPlayer(handler);
        if (current == null || !turnRules.canUseSecretPassage()) {
            rejectAction(handler, GameActionType.SECRET_PASSAGE_REJECTED, "The secret passage is not available.");
            return;
        }
        String previousRoom = movementValidator.getRoomName(current);
        String destinationRoom = turnRules.getSecretPassageDestination();
        Point destination = movementValidator.getSecretPassageDestination(current, activeGame.getPlayers());
        if (destination == null || !turnRules.registerSecretPassage(destinationRoom)) {
            rejectAction(handler, GameActionType.SECRET_PASSAGE_REJECTED, "There is no available position in the destination room.");
            return;
        }
        afkTracker.recordActivity(current.getPlayerID());
        current.getPiece().setPosition(destination.x, destination.y);
        remainingMoves = 0;
        trackAchievement(tracker -> tracker.recordMovement(current.getPlayerID(), 0, previousRoom, destinationRoom));
        broadcast(new GameActionPacket(GameActionType.SECRET_PASSAGE_ACCEPTED, current.getPlayerID(), destination.x, destination.y, null, null, destinationRoom, null, null));
        broadcastSystemMessage(current.getName() + " used the secret passage from " + previousRoom + " to " + destinationRoom + ".");
        sendSystemMessage(handler, "You may make a suggestion or end your turn.");
    }
    // SUGGESTIONS AND ACCUSATIONS
    private record Theory(Actor actor, Weapon weapon, Room room) {
    }
    private Theory readTheory(GameActionPacket action) {
        if (activeGame == null || action.getActorName() == null || action.getWeaponName() == null || action.getRoomName() == null) {
            return null;
        }
        if (GameSetup.isAccusationRoom(action.getRoomName())) {
            return null;
        }
        List<Card> cards = new ArrayList<>();
        cards.addAll(activeGame.getSolutionCards());
        cards.addAll(activeGame.getClues());
        for (Player player : activeGame.getPlayers()) {
            cards.addAll(player.getCards());
        }
        Actor actor = null;
        Weapon weapon = null;
        Room room = null;
        for (Card card : cards) {
            if (card instanceof Actor candidate && candidate.getName().equalsIgnoreCase(action.getActorName())) {
                actor = candidate;
            }
            if (card instanceof Weapon candidate && candidate.getName().equalsIgnoreCase(action.getWeaponName())) {
                weapon = candidate;
            }
            if (card instanceof Room candidate && candidate.getName().equalsIgnoreCase(action.getRoomName())) {
                room = candidate;
            }
        }
        if (actor == null || weapon == null || room == null) {
            return null;
        }
        return new Theory(actor, weapon, room);
    }
    private boolean matchesTheory(Card card, Theory theory) {
        return card instanceof Actor actor && actor.getName().equalsIgnoreCase(theory.actor().getName())
                || card instanceof Weapon weapon && weapon.getName().equalsIgnoreCase(theory.weapon().getName())
                || card instanceof Room room && room.getName().equalsIgnoreCase(theory.room().getName());
    }
    private void handleSuggestion(GameActionPacket action, ServersClientHandler handler) {
        Player current = actingPlayer(handler);
        if (current == null) {
            rejectAction(handler, GameActionType.SUGGESTION_REJECTED, "It is not your turn.");
            return;
        }
        Theory theory = readTheory(action);
        if (theory == null || !turnRules.registerSuggestion(theory.room().getName())) {
            rejectAction(handler, GameActionType.SUGGESTION_REJECTED, "You must enter the selected room this turn. " + "Only one suggestion is allowed per turn.");
            return;
        }
        int playerID = current.getPlayerID();
        String actorName = theory.actor().getName();
        String weaponName = theory.weapon().getName();
        String roomName = theory.room().getName();
        afkTracker.recordActivity(playerID);
        matchManager.recordSuggestion(playerID);
        trackAchievement(tracker -> tracker.recordSuggestion(playerID, actorName, weaponName, roomName));
        broadcast(new GameActionPacket(GameActionType.SUGGESTION_ACCEPTED, playerID, actorName, weaponName, roomName));
        broadcastSystemMessage(current.getName() + " suspects " + actorName + " with " + weaponName + " in " + roomName + ".");
        resolveSuggestion(current, theory, handler);
    }
    private record PendingRefutation(int requestID, Player investigator, Player refuter,
                                     Theory theory, List<Card> candidates, long deadlineNanos) {
        private PendingRefutation {
            candidates = List.copyOf(candidates);
        }
    }

    private void resolveSuggestion(Player investigator, Theory theory, ServersClientHandler investigatorHandler) {
        if (activeGame == null || activeGame.isGameOver() || investigator.isEliminated()
                || activeGame.getCurrentPlayer() != investigator
                || clients.get(investigator.getPlayerID()) != investigatorHandler) {
            return;
        }
        List<Player> order = activeGame.getRoundManager().getPlayers();
        int investigatorIndex = order.indexOf(investigator);
        for (int offset = 1; offset < order.size(); offset++) {
            Player opponent = order.get((investigatorIndex + offset) % order.size());
            if (opponent.isEliminated()) continue;
            ServersClientHandler opponentHandler = clients.get(opponent.getPlayerID());
            if (opponentHandler == null || !opponentHandler.hasJoined()) continue;
            List<Card> matches = opponent.getCards().stream()
                    .filter(card -> matchesTheory(card, theory)).toList();
            if (matches.isEmpty()) continue;

            long now = System.nanoTime();
            long available = turnDeadlineNanos == 0L ? 0L
                    : Math.min(TimeUnit.SECONDS.toNanos(REFUTATION_TIMEOUT_SECONDS),
                    Math.max(0L, turnDeadlineNanos - now));
            if (available == 0L) {
                publishRefutation(investigator, opponent, matches.getFirst(), investigatorHandler);
                return;
            }
            int requestID = Math.incrementExact(refutationSequence);
            refutationSequence = requestID;
            pendingRefutation = new PendingRefutation(requestID, investigator, opponent,
                    theory, matches, now + available);
            int seconds = (int) ((available + 999_999_999L) / 1_000_000_000L);
            opponentHandler.sendPacket(new GameActionPacket(GameActionType.REFUTATION_CHOICE_REQUEST,
                    opponent.getPlayerID(), requestID, seconds,
                    theory.actor().getName(), theory.weapon().getName(), theory.room().getName(),
                    null, null));
            sendSystemMessage(investigatorHandler, "Waiting for a detective to choose evidence.");
            return;
        }
        broadcast(new GameActionPacket(GameActionType.SUGGESTION_NOT_REFUTED, investigator.getPlayerID(), 0, 0));
        broadcastSystemMessage("No detective was able to refute the suggestion.");
    }

    private void handleRefutationChoice(GameActionPacket action, ServersClientHandler handler) {
        PendingRefutation pending = pendingRefutation;
        if (pending == null || pending.requestID() != action.getX()
                || pending.refuter().getPlayerID() != handler.getPlayerID()
                || pending.refuter().isEliminated()) {
            sendSystemMessage(handler, "No matching refutation request is pending.");
            return;
        }
        if (System.nanoTime() - pending.deadlineNanos() >= 0L) {
            resolvePendingRefutationAutomatically();
            return;
        }
        for (Card candidate : pending.candidates()) {
            GameStartPacket.CardData data = encodeCard(candidate);
            if (data.type().equalsIgnoreCase(action.getCardType())
                    && data.name().equalsIgnoreCase(action.getCardName())
                    && pending.refuter().getCards().contains(candidate)) {
                finishPendingRefutation(pending, candidate);
                return;
            }
        }
        handler.sendPacket(new GameActionPacket(GameActionType.REFUTATION_CHOICE_REJECTED,
                handler.getPlayerID(), pending.requestID(), 0));
        sendSystemMessage(handler, "Select a card from the eligible evidence.");
    }

    private void resolvePendingRefutationAutomatically() {
        PendingRefutation pending = pendingRefutation;
        if (pending != null) finishPendingRefutation(pending, pending.candidates().getFirst());
    }

    private void finishPendingRefutation(PendingRefutation pending, Card card) {
        if (pendingRefutation != pending) return;
        clearPendingRefutation();
        if (activeGame == null || activeGame.isGameOver()
                || activeGame.getCurrentPlayer() != pending.investigator()
                || pending.investigator().isEliminated()) return;
        ServersClientHandler investigatorHandler = clients.get(pending.investigator().getPlayerID());
        if (investigatorHandler == null || !investigatorHandler.hasJoined()) return;
        ServersClientHandler refuterHandler = clients.get(pending.refuter().getPlayerID());
        if (pending.refuter().isEliminated() || refuterHandler == null || !refuterHandler.hasJoined()
                || !pending.candidates().contains(card) || !pending.refuter().getCards().contains(card)) {
            resolveSuggestion(pending.investigator(), pending.theory(), investigatorHandler);
            return;
        }
        publishRefutation(pending.investigator(), pending.refuter(), card, investigatorHandler);
    }

    private void clearPendingRefutation() {
        PendingRefutation pending = pendingRefutation;
        pendingRefutation = null;
        if (pending == null) return;
        ServersClientHandler target = clients.get(pending.refuter().getPlayerID());
        if (target != null && target.hasJoined()) {
            target.sendPacket(new GameActionPacket(GameActionType.REFUTATION_CHOICE_CLOSED,
                    pending.refuter().getPlayerID(), pending.requestID(), 0));
        }
    }

    private void publishRefutation(Player investigator, Player opponent, Card matchingCard,
                                   ServersClientHandler investigatorHandler) {
        GameStartPacket.CardData data = encodeCard(matchingCard);
        trackAchievement(tracker -> tracker.recordCardRevealed(opponent.getPlayerID(), investigator.getPlayerID(), matchingCard));
        investigatorHandler.sendPacket(new GameActionPacket(GameActionType.SUGGESTION_REFUTED,
                investigator.getPlayerID(), opponent.getPlayerID(), 0, null, null, null, data.type(), data.name()));
        broadcastExcept(new GameActionPacket(GameActionType.SUGGESTION_REFUTED,
                investigator.getPlayerID(), opponent.getPlayerID(), 0), investigatorHandler);
        broadcastSystemMessage(opponent.getName() + " has refuted " + investigator.getName() + "'s suggestion.");
    }
    private void handleAccusation(GameActionPacket action, ServersClientHandler handler) {
        Player current = actingPlayer(handler);
        if (current == null || !turnRules.canMakeAccusation()) {
            rejectAction(handler, GameActionType.ACCUSATION_REJECTED, "Final accusations are only allowed in the accusation room.");
            return;
        }
        Theory theory = readTheory(action);
        if (theory == null) {
            rejectAction(handler, GameActionType.ACCUSATION_REJECTED, "Invalid accusation.");
            return;
        }
        int playerID = current.getPlayerID();
        trackAchievement(tracker -> tracker.recordAccusation(playerID, theory.actor().getName(), theory.weapon().getName(), theory.room().getName()));
        boolean correct = activeGame.checkAccusation(theory.room(), theory.actor(), theory.weapon());
        afkTracker.recordActivity(playerID);
        matchManager.recordAccusation(playerID, correct);
        if (correct) {
            broadcast(new GameActionPacket(GameActionType.ACCUSATION_CORRECT, playerID, 0, 0));
            completeAuthoritativeMatch();
            return;
        }
        broadcast(new GameActionPacket(GameActionType.ACCUSATION_INCORRECT, playerID, 0, 0));
        broadcastElimination(current);
        broadcastSystemMessage(current.getName() + " made an incorrect accusation and has been eliminated.");
        if (activeGame.isGameOver()) {
            completeAuthoritativeMatch();
        } else {
            advanceTurn(false);
        }
    }
    private void broadcastElimination(Player player) {
        broadcast(new GameActionPacket(GameActionType.PLAYER_ELIMINATED, player.getPlayerID(), 0, 0));
    }
    // TURN MANAGEMENT
    private void handleEndTurn(ServersClientHandler handler) {
        Player current = actingPlayer(handler);
        if (current == null || !turnRules.canEndTurn()) {
            rejectAction(handler, GameActionType.END_TURN_REJECTED, "You cannot end your turn at this stage.");
            return;
        }
        afkTracker.recordActivity(current.getPlayerID());
        advanceTurn(false);
    }
    private synchronized void advanceTurn(boolean timeExpired) {
        if (activeGame == null) {
            stopTurnTimer();
            return;
        }
        if (activeGame.isGameOver()) {
            completeAuthoritativeMatch();
            return;
        }
        Player current = activeGame.getCurrentPlayer();
        if (current == null) {
            stopTurnTimer();
            return;
        }
        if (pendingRefutation != null) {
            if (current.isEliminated()) {
                clearPendingRefutation();
            } else if (timeExpired) {
                resolvePendingRefutationAutomatically();
            } else {
                return;
            }
        }
        stopTurnTimer();
        int previousPlayerID = current.getPlayerID();
        // The disconnect path owns elimination and advancing the turn. Return
        // immediately after a kick to avoid advancing twice.
        if (timeExpired && !current.isEliminated()) {
            int missedTurns = afkTracker.finishTimedOutTurn(previousPlayerID);
            if (missedTurns >= MAX_CONSECUTIVE_AFK_TURNS) {
                ServersClientHandler inactive = clients.get(previousPlayerID);
                if (inactive != null) {
                    kickForAfk(inactive, missedTurns);
                    return;
                }
            } else if (missedTurns > 0) {
                ServersClientHandler inactive = clients.get(previousPlayerID);
                if (inactive != null) {
                    sendSystemMessage(inactive, "AFK warning: " + missedTurns + "/" + MAX_CONSECUTIVE_AFK_TURNS + " consecutive inactive turns. Take an action on your next turn.");
                }
            }
        }
        if (timeExpired && turnRules.shouldEliminateOnTimeout() && !current.isEliminated()) {
            activeGame.eliminatePlayer(current);
            broadcastElimination(current);
            broadcastSystemMessage(current.getName() + " failed to accuse before time expired " + "and has been eliminated.");
            if (activeGame.isGameOver()) {
                completeAuthoritativeMatch();
                return;
            }
        }
        activeGame.nextTurn(false);
        if (activeGame.isGameOver()) {
            completeAuthoritativeMatch();
            return;
        }
        Player next = activeGame.getCurrentPlayer();
        if (next == null) {
            return;
        }
        remainingMoves = 0;
        afkTracker.beginTurn(next.getPlayerID());
        turnRules.beginTurn(movementValidator.getRoomName(next));
        trackAchievement(tracker -> tracker.recordTurn(next.getPlayerID()));
        matchManager.recordTurn(next.getPlayerID());
        broadcast(new GameActionPacket(GameActionType.TURN_CHANGED, next.getPlayerID(), previousPlayerID, timeExpired ? 1 : 0));
        System.out.println("[MATCH] Turn changed: " + current.getName() + " -> " + next.getName());
        startTurnTimer();
    }
    private synchronized void startTurnTimer() {
        stopTurnTimer();
        if (activeGame == null || activeGame.isGameOver() || activeGame.getCurrentPlayer() == null) {
            return;
        }
        long duration = TimeUnit.SECONDS.toNanos(turnDurationSeconds);
        if (adminPaused) {
            adminRemainingNanos = duration;
            broadcastTurnTimer(turnDurationSeconds);
            return;
        }
        scheduleAdministrativeTimer(duration);
    }
    private synchronized void tickTurnTimer(long sequence) {
        if (sequence != turnSequence || activeGame == null || activeGame.isGameOver() || !matchManager.isInProgress()) {
            return;
        }
        if (pendingRefutation != null && System.nanoTime() - pendingRefutation.deadlineNanos() >= 0L) {
            resolvePendingRefutationAutomatically();
        }
        long remainingNanos = Math.max(0L, turnDeadlineNanos - System.nanoTime());
        int remainingSeconds = (int) Math.ceil(remainingNanos / 1_000_000_000.0);
        broadcastTurnTimer(remainingSeconds);
        if (remainingNanos == 0L) {
            advanceTurn(true);
        }
    }
    private void broadcastTurnTimer(int remainingSeconds) {
        if (activeGame == null || activeGame.getCurrentPlayer() == null || remainingSeconds == lastBroadcastSeconds) {
            return;
        }
        lastBroadcastSeconds = remainingSeconds;
        broadcast(new GameActionPacket(GameActionType.TURN_TIMER_UPDATE, activeGame.getCurrentPlayer().getPlayerID(), remainingSeconds, turnDurationSeconds));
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
    private void scheduleAdministrativeTimer(long nanos) {
        stopTurnTimer();
        long sequence = turnSequence;
        turnDeadlineNanos = System.nanoTime() + nanos;
        broadcastTurnTimer((int) Math.ceil(nanos / 1_000_000_000.0));
        turnTimerTask = turnTimerExecutor.scheduleAtFixedRate(
                () -> tickTurnTimer(sequence), 0, 200, TimeUnit.MILLISECONDS);
    }

    private static void adminArguments(String[] args, int count, String usage) {
        if (args.length != count) throw new IllegalArgumentException("USAGE: " + usage);
    }

    private static void adminConfirm(String[] args, String command) {
        adminArguments(args, 1, command + " CONFIRM");
        if (!args[0].equalsIgnoreCase("CONFIRM")) {
            throw new IllegalArgumentException("USAGE: " + command + " CONFIRM");
        }
    }

    private int adminNumber(String value, int min, int max) {
        try {
            int number = Integer.parseInt(value);
            if (number >= min && number <= max) return number;
        } catch (NumberFormatException ignored) {}
        throw new IllegalArgumentException("Expected a number from " + min + " to " + max);
    }

    private Player adminPlayer(String selector) {
        List<Player> matches = activeGame.getPlayers().stream()
                .filter(p -> selector.equals(Integer.toString(p.getPlayerID()))
                        || selector.equalsIgnoreCase(p.getName())).toList();
        if (matches.size() != 1) throw new IllegalArgumentException("Unknown or ambiguous player. Use the ID from PLAYERS.");
        return matches.getFirst();
    }

    private static String adminCardName(Card card) {
        if (card instanceof Actor actor) return "SUSPECT: " + actor.getName();
        if (card instanceof Weapon weapon) return "WEAPON: " + weapon.getName();
        if (card instanceof Room room) return "ROOM: " + room.getName();
        return String.valueOf(card);
    }

    private static String adminCards(List<Card> cards) {
        return cards.stream().map(GameServer::adminCardName)
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    synchronized String executeAdminCommand(administration.commands.AdminCommand command, String[] args) {
        if (!running || activeGame == null || activeGame.isGameOver() || !matchManager.isInProgress()) {
            throw new IllegalStateException("NO ACTIVE LOCAL MATCH.");
        }
        return switch (command) {
            case PAUSE -> {
                adminArguments(args, 0, "PAUSE");
                if (adminPaused) yield "Match already paused.";
                if (pendingRefutation != null) throw new IllegalStateException("Wait until the refutation is resolved.");
                long remaining = turnDeadlineNanos - System.nanoTime();
                if (remaining <= 0) throw new IllegalStateException("Turn is expiring; retry on the next turn.");
                adminRemainingNanos = remaining;
                adminPaused = true;
                stopTurnTimer();
                broadcast(new GameActionPacket(GameActionType.ADMIN_PAUSE_STATE, -1, 1, 0));
                broadcastSystemMessage("Match paused by administrator.");
                yield "MATCH PAUSED.";
            }
            case RESUME -> {
                adminArguments(args, 0, "RESUME");
                if (!adminPaused) yield "Match is not paused.";
                adminPaused = false;
                scheduleAdministrativeTimer(Math.max(1L, adminRemainingNanos));
                adminRemainingNanos = 0;
                broadcast(new GameActionPacket(GameActionType.ADMIN_PAUSE_STATE, -1, 0, 0));
                broadcastSystemMessage("Match resumed by administrator.");
                yield "MATCH RESUMED.";
            }
            case INSPECT_HAND -> {
                if (args.length == 0) throw new IllegalArgumentException("USAGE: INSPECT_HAND <PLAYER>");
                Player p = adminPlayer(String.join(" ", args));
                yield p.getName() + "\n" + adminCards(p.getCards());
            }
            case REVEAL_SOLUTION -> {
                adminArguments(args, 0, "REVEAL_SOLUTION");
                yield adminCards(activeGame.getSolutionCards());
            }
            case SET_DICE -> {
                adminArguments(args, 1, "SET_DICE <2-12>");
                adminNextDice = adminNumber(args[0], 2, 12);
                yield "Next legal dice roll: " + adminNextDice;
            }
            case SET_TURN_TIME -> {
                adminArguments(args, 1, "SET_TURN_TIME <SECONDS>");
                if (pendingRefutation != null) throw new IllegalStateException("Wait until the refutation is resolved.");
                turnDurationSeconds = adminNumber(args[0], 5, 3600);
                long nanos = TimeUnit.SECONDS.toNanos(turnDurationSeconds);
                if (adminPaused) {
                    adminRemainingNanos = nanos;
                    lastBroadcastSeconds = -1;
                    broadcastTurnTimer(turnDurationSeconds);
                } else scheduleAdministrativeTimer(nanos);
                yield "Turn timer reset to " + turnDurationSeconds + " seconds.";
            }
            case TELEPORT -> {
                if (args.length < 2) throw new IllegalArgumentException("USAGE: TELEPORT <PLAYER_ID> <ROOM>");
                if (pendingRefutation != null || turnRules.hasRolledDice() || turnRules.hasCompletedMovement()) {
                    throw new IllegalStateException("Teleport only before the current turn's first roll or movement.");
                }
                Player p = adminPlayer(args[0]);
                if (p.isEliminated()) throw new IllegalArgumentException("Player is eliminated.");
                String room = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                Point destination = null;
                for (var raw : model.board.BoardFactory.createRawRooms()) {
                    if (!raw.name().equalsIgnoreCase(room)) continue;
                    for (Point position : raw.playerPositions()) {
                        boolean occupied = activeGame.getPlayers().stream().anyMatch(other -> other != p
                                && !other.isEliminated() && other.getPiece().getX() == position.x
                                && other.getPiece().getY() == position.y);
                        if (!occupied) { destination = position; break; }
                    }
                }
                if (destination == null) throw new IllegalArgumentException("Unknown room or no free position.");
                p.getPiece().setPosition(destination.x, destination.y);
                if (p == activeGame.getCurrentPlayer()) {
                    turnRules.registerAdministrativeTeleport(movementValidator.getRoomName(p));
                    remainingMoves = 0;
                }
                broadcast(new GameActionPacket(GameActionType.ADMIN_TELEPORT, p.getPlayerID(), destination.x, destination.y));
                yield p.getName() + " teleported to " + room;
            }
            case FORCE_WIN -> {
                if (args.length == 0) throw new IllegalArgumentException("USAGE: FORCE_WIN <PLAYER>");
                Player p = adminPlayer(String.join(" ", args));
                if (p.isEliminated()) throw new IllegalArgumentException("Player is eliminated.");
                clearPendingRefutation();
                activeGame.finishAdministratively(p);
                completeAuthoritativeMatch();
                yield "Forced winner: " + p.getName();
            }
            case KICK -> {
                if (args.length == 0) throw new IllegalArgumentException("USAGE: KICK <PLAYER>");
                Player p = adminPlayer(String.join(" ", args));
                ServersClientHandler target = clients.get(p.getPlayerID());
                if (target == null) throw new IllegalArgumentException("Player is not connected.");
                if (isHost(target)) throw new IllegalArgumentException("Cannot kick the host; use COLLAPSE.");
                broadcastSystemMessage(p.getName() + " was removed by an administrator.");
                target.disconnect();
                yield "Disconnected " + p.getName();
            }
            case COLLAPSE -> {
                adminConfirm(args, "COLLAPSE");
                clearPendingRefutation();
                activeGame.finishAdministratively(null);
                completeAuthoritativeMatch();
                yield "MATCH ENDED WITHOUT WINNER.";
            }
            default -> throw new IllegalArgumentException("Not a server administrative command.");
        };
    }

    private void rejectMovement(GameActionPacket packet, ServersClientHandler handler) {
        handler.sendPacket(new GameActionPacket(GameActionType.MOVE_REJECTED, handler.getPlayerID(), packet.getX(), packet.getY()));
    }
    // NETWORK UTILITIES
    private void broadcast(Packet packet) {
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined()) {
                client.sendPacket(packet);
            }
        }
    }
    private void broadcastExcept(Packet packet, ServersClientHandler excludedClient) {
        for (ServersClientHandler client : clients.values()) {
            if (client != excludedClient && client.hasJoined()) {
                client.sendPacket(packet);
            }
        }
    }
    private void broadcastSystemMessage(String message) {
        broadcast(new ChatMessagePacket(-1, "System", message, ChatChannel.SYSTEM, null));
    }
    private String cleanName(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }
    private synchronized void closeActiveGame() {
        adminPaused = false;
        adminRemainingNanos = 0;
        adminNextDice = null;
        turnDurationSeconds = 150;
        clearPendingRefutation();
        stopTurnTimer();
        remainingMoves = 0;
        if (achievementTracker != null) {
            trackAchievement(tracker -> tracker.cancelMatch("Active game closed"));
            achievementTracker = null;
        }
        if (activeGame != null) {
            activeGame.closeGame();
            activeGame = null;
        }
        if (matchManager.isInProgress()) {
            matchManager.cancelMatch(matchManager.getMatchId());
        }
    }
    private void disconnectClients() {
        closeActiveGame();
        for (ServersClientHandler client : clients.values()) {
            client.disconnect();
        }
        clientExecutor.shutdownNow();
        turnTimerExecutor.shutdownNow();
    }
    private synchronized void prepareLobbyReturn(UUID matchId) {
        completedLobbyMatchId = matchId;
        returnedLobbyPlayers.clear();
    }
    private int expectedLobbyPlayers() {
        return (int) clients.values().stream().filter(ServersClientHandler::hasJoined).filter(client -> matchManager.containsPlayer(client.getPlayerID())).count();
    }
    private int countReturnedLobbyPlayers() {
        return (int) clients.values().stream().filter(ServersClientHandler::hasJoined).filter(client -> matchManager.containsPlayer(client.getPlayerID())).filter(client -> returnedLobbyPlayers.contains(client.getPlayerID())).count();
    }
    private synchronized boolean isWaitingForLobbyReturns() {
        return completedLobbyMatchId != null && countReturnedLobbyPlayers() < expectedLobbyPlayers();
    }
    private synchronized void handleLobbyReturn(Packet packet, ServersClientHandler handler) {
        if (!(packet instanceof LobbyReturnPacket request) || !request.isRequest()) {
            return;
        }
        UUID requestedMatchId = request.getMatchId();
        if (clients.get(handler.getPlayerID()) != handler || !handler.hasJoined()) {
            return;
        }
        if (completedLobbyMatchId == null || !completedLobbyMatchId.equals(requestedMatchId) || matchManager.getState() != NetworkMatchManager.State.COMPLETED || !matchManager.containsPlayer(handler.getPlayerID())) {
            handler.sendPacket(LobbyReturnPacket.rejected(requestedMatchId, "There is no completed match to return from."));
            return;
        }
        returnedLobbyPlayers.add(handler.getPlayerID());
        int returned = countReturnedLobbyPlayers();
        int expected = expectedLobbyPlayers();
        handler.sendPacket(LobbyReturnPacket.confirmed(completedLobbyMatchId, returned, expected));
        broadcastLobbyState();
        broadcastLobbyReturnStatus();
    }
    private synchronized void broadcastLobbyReturnStatus() {
        if (completedLobbyMatchId == null) {
            return;
        }
        LobbyReturnPacket status = LobbyReturnPacket.status(completedLobbyMatchId, countReturnedLobbyPlayers(), expectedLobbyPlayers());
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined()) {
                client.sendPacket(status);
            }
        }
    }
    private synchronized void resetLobbyReturnState() {
        completedLobbyMatchId = null;
        returnedLobbyPlayers.clear();
    }
    private synchronized void kickForAfk(ServersClientHandler handler, int missedTurns) {
        if (clients.get(handler.getPlayerID()) != handler) {
            return;
        }
        if (isHost(handler)) {
            hostDetachedByAfk = true;
        }
        broadcastSystemMessage(handler.getUserName() + " has been kicked for AFK (" + missedTurns + " consecutive inactive turns).");
        handler.sendPacket(new GameActionPacket(GameActionType.PLAYER_KICKED_AFK, handler.getPlayerID(), missedTurns, MAX_CONSECUTIVE_AFK_TURNS));
        handler.disconnect();
    }
    synchronized void removeClient(ServersClientHandler handler) {
        boolean removed = clients.remove(handler.getPlayerID(), handler);
        if (!removed) {
            return;
        }
        returnedLobbyPlayers.remove(handler.getPlayerID());
        afkTracker.removePlayer(handler.getPlayerID());
        if (pendingRefutation != null
                && pendingRefutation.investigator().getPlayerID() == handler.getPlayerID()) {
            clearPendingRefutation();
        }
        if (!running || !handler.hasJoined()) {
            return;
        }
        if (isHost(handler) && !hostDetachedByAfk) {
            stop();
            return;
        }
        if (activeGame != null && matchManager.isInProgress()) {
            Player departing = activeGame.getPlayers().stream().filter(player -> player.getPlayerID() == handler.getPlayerID()).findFirst().orElse(null);
            if (departing != null && !departing.isEliminated()) {
                boolean wasCurrent = departing == activeGame.getCurrentPlayer();
                activeGame.eliminatePlayer(departing);
                broadcastElimination(departing);
                if (activeGame.isGameOver()) {
                    completeAuthoritativeMatch();
                } else if (wasCurrent) {
                    advanceTurn(false);
                }
            }
        }
        if (activeGame != null && !activeGame.isGameOver() && pendingRefutation != null
                && pendingRefutation.refuter().getPlayerID() == handler.getPlayerID()) {
            resolvePendingRefutationAutomatically();
        }
        broadcastLobbyState();
        broadcastLobbyReturnStatus();
        broadcastSystemMessage(handler.getUserName() + " has left the investigation.");
        // Once the last guest leaves, there is no local host to own this lobby.
        if (hostDetachedByAfk && getRegisteredPlayerCount() == 0) {
            stop();
        }
    }
    private int availableSlot() {
        boolean[] occupied = new boolean[LobbyStatePacket.CAPACITY];
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined()) {
                occupied[client.lobbySlot()] = true;
            }
        }
        for (int i = 0; i < occupied.length; i++) {
            if (!occupied[i]) {
                return i;
            }
        }
        return -1;
    }
    private int drawCharacter() {
        List<Integer> available = new ArrayList<>(LobbyStatePacket.CHARACTER_COUNT);
        for (int role = 0; role < LobbyStatePacket.CHARACTER_COUNT; role++) {
            available.add(role);
        }
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined()) {
                available.remove(Integer.valueOf(client.lobbyCharacter()));
            }
        }
        return available.get(castingRandom.nextInt(available.size()));
    }
    private synchronized void updatePortrait(Packet packet, ServersClientHandler handler) {
        if (packet instanceof LobbyPortraitPacket picture && handler.receivesLobbyState() && clients.get(handler.getPlayerID()) == handler) {
            handler.setPortrait(picture.pixels());
            broadcastLobbyState();
        }
    }
    private void broadcastLobbyState() {
        List<LobbyStatePacket.Member> members = clients.values().stream().filter(ServersClientHandler::hasJoined).sorted(Comparator.comparingInt(ServersClientHandler::lobbySlot)).map(client -> client.lobbyMember(isHost(client))).toList();
        LobbyStatePacket snapshot = new LobbyStatePacket(++lobbyRevision, members);
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined() && client.receivesLobbyState()) {
                client.sendPacket(snapshot);
            }
        }
    }
    public Optional<UUID> getProfileId(int playerID) {
        ServersClientHandler handler = clients.get(playerID);
        if (handler == null || !handler.hasJoined()) {
            return Optional.empty();
        }
        return Optional.of(handler.getProfileId());
    }
    public Map<Integer, UUID> getConnectedProfiles() {
        Map<Integer, UUID> result = new HashMap<>();
        for (ServersClientHandler handler : clients.values()) {
            if (handler.hasJoined()) {
                result.put(handler.getPlayerID(), handler.getProfileId());
            }
        }
        return Map.copyOf(result);
    }
    public int getClientCount() {
        return clients.size();
    }
    public int getRegisteredPlayerCount() {
        return getConnectedProfiles().size();
    }
    public boolean isRunning() {
        return running;
    }
    private boolean isHost(ServersClientHandler handler) {
        return handler != null && handler.hasJoined() && hostProfileId != null && hostProfileId.equals(handler.getProfileId());
    }
    // MATCH INITIALIZATION
    private Game createServerGame() {
        Game game = new Game();
        List<Actor> actors = GameSetup.createActors();
        List<ServersClientHandler> connectedPlayers = clients.values().stream().filter(ServersClientHandler::hasJoined).sorted(Comparator.comparingInt(ServersClientHandler::lobbySlot)).toList();
        for (ServersClientHandler client : connectedPlayers) {
            int slot = client.lobbySlot();
            int character = client.lobbyCharacter();
            if (slot < 0 || slot >= START_POSITIONS.length) {
                throw new IllegalStateException("Invalid player slot.");
            }
            if (character < 0 || character >= actors.size()) {
                throw new IllegalStateException("Invalid character assignment.");
            }
            Player player = new Player(actors.get(character), new ArrayList<>(), client.getPlayerID(), client.getUserName());
            player.setPlayerID(client.getPlayerID());
            int[] position = START_POSITIONS[slot];
            player.getPiece().setPosition(position[0], position[1]);
            game.addPlayer(player);
        }
        GameStartResult result = game.startGame(false);
        if (!result.isSuccessful()) {
            game.closeGame();
            throw new IllegalStateException(result.getMessage());
        }
        return game;
    }
    private GameStartPacket.CardData encodeCard(Card card) {
        if (card instanceof Actor actor) {
            return new GameStartPacket.CardData("Actor", actor.getName());
        }
        if (card instanceof Weapon weapon) {
            return new GameStartPacket.CardData("Weapon", weapon.getName());
        }
        if (card instanceof Room room) {
            return new GameStartPacket.CardData("Room", room.getName());
        }
        throw new IllegalArgumentException("Unsupported card type.");
    }
    private void sendInitialGameState(UUID matchId) {
        if (activeGame == null || activeGame.getCurrentPlayer() == null) {
            return;
        }
        int currentPlayerID = activeGame.getCurrentPlayer().getPlayerID();
        List<GameStartPacket.CardData> clues = activeGame.getClues().stream().map(this::encodeCard).toList();
        for (Player player : activeGame.getPlayers()) {
            ServersClientHandler target = clients.get(player.getPlayerID());
            if (target == null || !target.hasJoined()) {
                continue;
            }
            List<GameStartPacket.CardData> cards = player.getCards().stream().map(this::encodeCard).toList();
            target.sendPacket(new GameStartPacket(matchId, hostProfileId, matchManager.getStartedAt(), currentPlayerID, cards, clues));
            System.out.println("[MATCH] Sent " + cards.size() + " private cards and " + clues.size() + " public clues to player " + player.getPlayerID());
        }
    }
    private void printGameState() {
        if (activeGame == null) {
            return;
        }
        System.out.println("\n--- GAME INITIALIZED ---");
        for (Player player : activeGame.getPlayers()) {
            System.out.println(player.getName() + " | ID: " + player.getPlayerID() + " | Cards: " + player.getCards().size());
        }
        Player current = activeGame.getCurrentPlayer();
        if (current != null) {
            System.out.println("Current turn: " + current.getName());
        }
    }
    private synchronized void handleGameStart(Packet packet, ServersClientHandler handler) {
        if (!(packet instanceof GameStartPacket request) || !request.getGameStart() || request.getMatchId() != null) {
            return;
        }
        if (!isHost(handler)) {
            sendSystemMessage(handler, "Only the host can start the game.");
            return;
        }
        if (isWaitingForLobbyReturns()) {
            sendSystemMessage(handler, "Wait until all detectives have returned to the lobby.");
            return;
        }
        if (matchManager.isInProgress()) {
            sendSystemMessage(handler, "A match is already in progress.");
            return;
        }
        List<NetworkMatchManager.Participant> participants = new ArrayList<>();
        List<Actor> actors = GameSetup.createActors();
        List<ServersClientHandler> orderedClients = clients.values().stream().filter(ServersClientHandler::hasJoined).sorted(Comparator.comparingInt(ServersClientHandler::lobbySlot)).toList();
        for (ServersClientHandler client : orderedClients) {
            int character = client.lobbyCharacter();
            if (character < 0 || character >= actors.size()) {
                sendSystemMessage(handler, "Invalid character assignment.");
                return;
            }
            participants.add(new NetworkMatchManager.Participant(client.getPlayerID(), client.getProfileId(), client.getUserName(), actors.get(character).getName()));
        }
        if (participants.size() < 2 || participants.size() > START_POSITIONS.length) {
            sendSystemMessage(handler, "Between two and four players are required.");
            return;
        }
        Game newGame;
        try {
            newGame = createServerGame();
        } catch (IllegalArgumentException | IllegalStateException e) {
            sendSystemMessage(handler, e.getMessage());
            return;
        }
        UUID matchId;
        try {
            matchId = matchManager.startMatch(hostProfileId, participants);
        } catch (IllegalArgumentException | IllegalStateException e) {
            newGame.closeGame();
            sendSystemMessage(handler, e.getMessage());
            return;
        }
        resetLobbyReturnState();
        if (activeGame != null) {
            activeGame.closeGame();
        }
        activeGame = newGame;
        afkTracker.reset();
        achievementTracker = null;
        completedAchievementResults = Map.of();
        try {
            achievementTracker = NetworkAchievementTracker.start(matchManager, activeGame, START_POSITIONS.length);
        } catch (RuntimeException e) {
            System.err.println("Achievement tracking could not start: " + e.getMessage());
        }
        Player firstPlayer = activeGame.getCurrentPlayer();
        remainingMoves = 0;
        afkTracker.beginTurn(firstPlayer.getPlayerID());
        turnRules.beginTurn(movementValidator.getRoomName(firstPlayer));
        trackAchievement(tracker -> tracker.recordTurn(firstPlayer.getPlayerID()));
        matchManager.recordTurn(firstPlayer.getPlayerID());
        sendInitialGameState(matchId);
        startTurnTimer();
        broadcastSystemMessage("The investigation has started.");
        printGameState();
    }
    // AUTHORITATIVE MATCH COMPLETION
    private synchronized void completeAuthoritativeMatch() {
        if (activeGame == null || !activeGame.isGameOver() || !matchManager.isInProgress()) {
            return;
        }
        stopTurnTimer();
        Player winner = activeGame.getWinner();
        int winnerID = winner == null ? -1 : winner.getPlayerID();
        String murderer = null;
        String weapon = null;
        String room = null;
        for (Card card : activeGame.getSolution()) {
            if (card instanceof Actor actor) {
                murderer = actor.getName();
            } else if (card instanceof Weapon selectedWeapon) {
                weapon = selectedWeapon.getName();
            } else if (card instanceof Room selectedRoom) {
                room = selectedRoom.getName();
            }
        }
        MatchAchievementTracker.MatchSnapshot achievementSnapshot = null;
        if (achievementTracker != null) {
            try {
                achievementSnapshot = achievementTracker.completeMatch(winner == null ? null : winnerID);
            } catch (RuntimeException e) {
                System.err.println("[ACHIEVEMENTS] Completion failed: " + e.getMessage());
            }
        }
        NetworkMatchResult result;
        if (winner == null) {
            result = matchManager.completeWithoutWinner(matchManager.getMatchId(), murderer, weapon, room);
            broadcast(new GameActionPacket(GameActionType.MATCH_WITHOUT_WINNER, -1, 0, 0));
        } else {
            result = matchManager.completeMatch(matchManager.getMatchId(), winnerID, murderer, weapon, room);
        }
        prepareLobbyReturn(result.matchId());
        // GENERATE PLAYER-SPECIFIC ACHIEVEMENT RESULTS
        if (achievementSnapshot != null) {
            try {
                Map<UUID, NetworkAchievementResult> evidence = new HashMap<>();
                for (var participant : result.players()) {
                    NetworkAchievementResult award = NetworkAchievementResult.from(achievementSnapshot, participant.profileId());
                    award.validateAgainst(result);
                    evidence.put(participant.profileId(), award);
                }
                completedAchievementResults = Map.copyOf(evidence);
            } catch (RuntimeException e) {
                completedAchievementResults = Map.of();
                System.err.println("[ACHIEVEMENTS] Evidence rejected: " + e.getMessage());
            }
        }
        // SEND THE RESULT INDIVIDUALLY
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined()) {
                client.sendPacket(completedPacketFor(result, client.getPlayerID()));
            }
        }
        closeActiveGame();
        broadcastLobbyReturnStatus();
        if (winner == null) {
            broadcastSystemMessage("The investigation has ended without a winner.");
        } else {
            broadcastSystemMessage(winner.getName() + " has solved the case.");
        }
        System.out.println("Match completed: " + result.matchId());
        System.out.println("Winner: " + result.getWinnerName());
        System.out.println("Duration: " + result.durationMillis() + " ms");
    }
    private synchronized void handleGameOver(Packet packet, ServersClientHandler handler) {
        if (!(packet instanceof GameOverPacket request) || !request.getGameOver()) {
            return;
        }
        Optional<NetworkMatchResult> completed = matchManager.getCompletedResult();
        if (completed.isPresent() && completed.get().matchId().equals(request.getMatchId()) && matchManager.containsPlayer(handler.getPlayerID())) {
            handler.sendPacket(completedPacketFor(completed.get(), handler.getPlayerID()));
            return;
        }
        sendSystemMessage(handler, "Only a verified server-side accusation " + "or elimination can end the match.");
    }
    public Optional<NetworkMatchResult> getCompletedMatch() {
        return matchManager.getCompletedResult();
    }
    synchronized Optional<LocalServerRegistry.ServerSnapshot> getAdministrativeSnapshot() {
        ServerSocket socket = serverSocket;
        if (!running || socket == null || socket.isClosed()) {
            return Optional.empty();
        }
        List<LocalServerRegistry.PlayerSnapshot> players = clients.values().stream().filter(ServersClientHandler::hasJoined).sorted(Comparator.comparingInt(ServersClientHandler::getPlayerID)).map(client -> new LocalServerRegistry.PlayerSnapshot(client.getPlayerID(), sanitizeAdministrativeName(client.getUserName()), isHost(client))).toList();
        return Optional.of(new LocalServerRegistry.ServerSnapshot(socket.getLocalPort(), clients.size(), players, matchManager.getState().name(), matchManager.getMatchId(), matchManager.getPlayerCount()));
    }
    private GameOverPacket completedPacketFor(NetworkMatchResult result, int sessionId) {
        NetworkAchievementResult evidence = result.getPlayer(sessionId).map(player -> completedAchievementResults.get(player.profileId())).filter(award -> award.matchId().equals(result.matchId())).orElse(null);
        return new GameOverPacket(result, evidence);
    }
    private static String sanitizeAdministrativeName(String name) {
        if (name == null || name.isBlank()) {
            return "Unknown player";
        }
        return name.replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]", "?");
    }
}
