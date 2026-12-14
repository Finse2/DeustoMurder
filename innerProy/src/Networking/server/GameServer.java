package Networking.server;

import game.ai.knowledge.BotKnowledge.RefutationObservation;

import game.ai.model.BotSnapshot;

import game.ai.integration.DeustoBotAdapter;

import game.ai.core.BotController;

import game.ai.core.BotDecision;

import game.ai.core.BotDifficulty;

import game.ai.core.ArtificialDetective;

import Networking.packets.SpectatorSnapshotPacket;

import Networking.packets.SpectatorRequestPacket;

import game.replay.PublicReplay;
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
/**
 * Represents the game server.
 */
public final class GameServer {
    private static final int MAX_SPECTATORS = 4;
    private static final int MAX_CONNECTIONS = 32;
    private static final int PREPARATION_SECONDS = 30;
    private static final long SPECTATOR_MIN_INTERVAL = 200_000_000L;
    private record Watcher(ServersClientHandler handler, UUID matchId, long lastRequest) {}
    private final Map<Integer, Watcher> spectators = new ConcurrentHashMap<>();
    private boolean spectatorsAllowed;
    private final Map<Integer, ArtificialDetective> bots = new HashMap<>();
    private BotController botController;
    private final ExecutorService botExecutor = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Server-AI"); thread.setDaemon(true); return thread;
    });
    private Future<?> botWork;
    private long botRevision, botEvidenceId, nextBotNanos;
    private UUID completedPracticeMatch;

    /** Virtual identities only exist while preparing or playing this practice match. */
    private void removeVirtualBots() {
        if (botWork != null) { if (!Thread.currentThread().getName().equals("Server-AI")) botWork.cancel(true); botWork = null; }
        bots.clear(); botController = null;
        clients.entrySet().removeIf(entry -> entry.getValue().isBot());
    }

    private void initializeBots(UUID matchId, BotDifficulty difficulty) {
        if (clients.values().stream().noneMatch(ServersClientHandler::isBot)) return;
        botController = new BotController(matchId); botRevision = 0; botEvidenceId = 0;
        nextBotNanos = System.nanoTime() + 1_000_000_000L;
        Map<Integer, Integer> handSizes = new LinkedHashMap<>();
        for (Player p : activeGame.getPlayers()) handSizes.put(p.getPlayerID(), p.getCards().size());
        for (Player p : activeGame.getPlayers()) {
            ServersClientHandler handler = clients.get(p.getPlayerID());
            if (handler == null || !handler.isBot()) continue;
            ArtificialDetective bot = DeustoBotAdapter.create(matchId, p, activeGame.getClues(), difficulty,
                    castingRandom.nextLong(), handSizes);
            bots.put(p.getPlayerID(), bot); botController.register(bot);
        }
    }

    /** Snapshot on the authoritative thread; expensive deduction runs outside its monitor. */
    private void scheduleBotIfNeeded(long sequence) {
        if (adminPaused || pendingRefutation != null || activeGame == null || activeGame.isGameOver()
                || (botWork != null && !botWork.isDone()) || System.nanoTime() < nextBotNanos) return;
        Player current = activeGame.getCurrentPlayer();
        if (current == null || current.isEliminated()) return;
        ArtificialDetective bot = bots.get(current.getPlayerID());
        ServersClientHandler endpoint = clients.get(current.getPlayerID());
        if (bot == null || endpoint == null || !endpoint.isBot()) return;
        UUID matchId = matchManager.getMatchId();
        BotSnapshot snapshot;
        try {
            List<Player> order = activeGame.getRoundManager().getPlayers();
            List<Integer> opponents = new ArrayList<>();
            int index = order.indexOf(current);
            for (int i=1;i<order.size();i++) {
                Player p=order.get((index+i)%order.size());
                if (!p.isEliminated() && clients.containsKey(p.getPlayerID())) opponents.add(p.getPlayerID());
            }
            snapshot = DeustoBotAdapter.snapshot(matchId, ++botRevision, current, current,
                    activeGame.getPlayers(), turnRules, movementValidator, remainingMoves).withRefutationOrder(opponents);
        } catch (RuntimeException ex) {
            nextBotNanos = System.nanoTime()+1_000_000_000L;
            System.err.println("[AI] Unable to create legal action snapshot: "+ex.getMessage()); return;
        }
        botWork = botExecutor.submit(() -> {
            Optional<BotDecision> decision;
            try { decision = bot.decideDeterministic(snapshot); }
            catch (RuntimeException ex) { System.err.println("[AI] Decision failed: "+ex.getMessage()); decision=Optional.empty(); }
            if (Thread.currentThread().isInterrupted()) return;
            synchronized (GameServer.this) {
                if (activeGame == null || activeGame.isGameOver() || adminPaused || pendingRefutation != null
                        || turnSequence != sequence || !matchId.equals(matchManager.getMatchId())
                        || activeGame.getCurrentPlayer() != current || clients.get(current.getPlayerID()) != endpoint) return;
                nextBotNanos = System.nanoTime() + 750_000_000L;
                if (decision.isPresent() && decision.get().matches(snapshot, DeustoBotAdapter.catalogue())) {
                    // The same server handlers authenticate and revalidate every move, roll and accusation.
                    handleGameAction(DeustoBotAdapter.toPacket(decision.get()), endpoint);
                } else if (turnRules.canEndTurn()) {
                    handleGameAction(new GameActionPacket(GameActionType.END_TURN, current.getPlayerID(), 0, 0), endpoint);
                }
            }
        });
    }

    private void observeBotRoom(Player player, String room) {
        ArtificialDetective bot=bots.get(player.getPlayerID());
        if (bot != null && room != null && turnRules.hasEnteredRoom())
            botExecutor.execute(() -> bot.observeRoomEntry(room));
    }

    private void observeBotEvidence(Player investigator, Theory theory, List<Integer> passed,
                                    Player opponent, Card matchingCard) {
        BotController controller=botController;
        if (controller == null) return;
        UUID matchId=matchManager.getMatchId();
        try {
            var modelTheory=new game.ai.model.Theory(DeustoBotAdapter.card(theory.actor()),
                    DeustoBotAdapter.card(theory.weapon()), DeustoBotAdapter.card(theory.room()));
            var observation=new RefutationObservation(++botEvidenceId, investigator.getPlayerID(), modelTheory,
                    passed, opponent==null?null:opponent.getPlayerID(), matchingCard==null?null:DeustoBotAdapter.card(matchingCard));
            // Existing BotController redacts the matching card for every bot except the investigator.
            botExecutor.execute(() -> {
                try { controller.publishEvidence(matchId, observation); }
                catch (RuntimeException ex) { System.err.println("[AI] Evidence update failed: "+ex.getMessage()); }
            });
        } catch (RuntimeException ex) { System.err.println("[AI] Unable to record observation: "+ex.getMessage()); }
    }


    /** Requests are served on the watcher's connection thread, never the game timer. */
    private void handleSpectator(Packet packet, ServersClientHandler handler) {
        SpectatorSnapshotPacket snapshot;
        synchronized (this) {
            snapshot = spectatorSnapshot(packet, handler);
        }
        handler.sendPacket(snapshot);
        if (snapshot.status() != SpectatorSnapshotPacket.LIVE) handler.finish();
    }

    private SpectatorSnapshotPacket spectatorSnapshot(Packet packet, ServersClientHandler handler) {
        int id = handler.getPlayerID();
        Watcher watcher = spectators.get(id);
        int denied = SpectatorSnapshotPacket.DENIED, finished = SpectatorSnapshotPacket.FINISHED;
        if (!(packet instanceof SpectatorRequestPacket) || handler.hasJoined())
            return new SpectatorSnapshotPacket(denied, null, -1, 0, List.of());
        UUID matchId = matchManager.getMatchId();
        if (!spectatorsAllowed || activeGame == null || !matchManager.isInProgress()
                || (watcher != null && !watcher.matchId().equals(matchId)))
            return new SpectatorSnapshotPacket(watcher == null ? denied : finished, null, -1, 0, List.of());
        long now = System.nanoTime();
        if (watcher == null) {
            if (spectators.size() >= MAX_SPECTATORS || !clients.remove(id, handler))
                return new SpectatorSnapshotPacket(denied, null, -1, 0, List.of());
        } else if (watcher.handler() != handler || now - watcher.lastRequest() < SPECTATOR_MIN_INTERVAL) {
            return new SpectatorSnapshotPacket(denied, null, -1, 0, List.of());
        }
        spectators.put(id, new Watcher(handler, matchId, now));
        try {
            Player current = activeGame.getCurrentPlayer();
            List<PublicReplay.Piece> publicPieces = activeGame.getPlayers().stream()
                    .map(p -> new PublicReplay.Piece(p.getPlayerID(), p.getName(), p.getPiece().getX(),
                            p.getPiece().getY(), p.isEliminated())).toList();
            long nanos = adminPaused ? adminRemainingNanos : Math.max(0, turnDeadlineNanos - now);
            int seconds = (int)Math.min(Integer.MAX_VALUE, (nanos + 999_999_999L) / 1_000_000_000L);
            return new SpectatorSnapshotPacket(SpectatorSnapshotPacket.LIVE, matchId.toString(),
                    current == null ? -1 : current.getPlayerID(), seconds, publicPieces);
        } catch (RuntimeException ex) {
            return new SpectatorSnapshotPacket(denied, null, -1, 0, List.of());
        }
    }

    /** Completed lobby match ID stored as <code>UUID</code>. */
    private UUID completedLobbyMatchId;
    /** Returned lobby players stored as <code>Set&lt;Integer&gt;</code>. */
    private final Set<Integer> returnedLobbyPlayers = new HashSet<>();
    /** Match manager stored as <code>NetworkMatchManager</code>. */
    private final NetworkMatchManager matchManager = new NetworkMatchManager();
    /** Achievement tracker stored as <code>NetworkAchievementTracker</code>. */
    private NetworkAchievementTracker achievementTracker;
    /** Completed achievement results stored as <code>Map&lt;UUID, NetworkAchievementResult&gt;</code>. */
    private Map<UUID, NetworkAchievementResult> completedAchievementResults = Map.of();
    /** Active game stored as <code>Game</code>. */
    private Game activeGame;
    /** Turn rules stored as <code>TurnRules</code>. */
    private final TurnRules turnRules = new TurnRules();
    /** Movement validator stored as <code>ServerMovementValidator</code>. */
    private final ServerMovementValidator movementValidator = new ServerMovementValidator();
    /** Remaining moves stored as <code>int</code>. */
    private int remainingMoves;
    /** Refutation timeout seconds stored as <code>int</code>. */
    private static final int REFUTATION_TIMEOUT_SECONDS = 20;
    /** Pending refutation stored as <code>PendingRefutation</code>. */
    private PendingRefutation pendingRefutation;
    /** Refutation sequence stored as <code>int</code>. */
    private int refutationSequence;
    /** Turn duration seconds stored as <code>int</code>. */
    private int turnDurationSeconds = 150;
    /** Admin next dice stored as <code>Integer</code>. */
    private Integer adminNextDice;
    /** Admin paused stored as <code>boolean</code>. */
    private boolean adminPaused;
    /** Admin remaining nanos stored as <code>long</code>. */
    private long adminRemainingNanos;
    /** Max consecutive AFK turns stored as <code>int</code>. */
    private static final int MAX_CONSECUTIVE_AFK_TURNS = 3;
    /** AFK tracker stored as <code>AfkTracker</code>. */
    private final AfkTracker afkTracker = new AfkTracker(MAX_CONSECUTIVE_AFK_TURNS);
    // The local host client was kicked, but the server must finish serving the guests.
    /** Host detached by AFK stored as <code>boolean</code>. */
    private boolean hostDetachedByAfk;
    /** Turn timer executor stored as <code>ScheduledExecutorService</code>. */
    private final ScheduledExecutorService turnTimerExecutor = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "Server-TurnTimer");
        thread.setDaemon(true);
        return thread;
    });
    /** Turn timer task stored as <code>ScheduledFuture&lt;?&gt;</code>. */
    private ScheduledFuture<?> turnTimerTask;
    /** Turn deadline nanos stored as <code>long</code>. */
    private long turnDeadlineNanos;
    /** Turn sequence stored as <code>long</code>. */
    private long turnSequence;
    /** Last broadcast seconds stored as <code>int</code>. */
    private int lastBroadcastSeconds = -1;
    /** Start positions stored as <code>int[][]</code>. */
    private static final int[][] START_POSITIONS = {
            {0, 5},
            {22, 5},
            {22, 15},
            {0, 16}
    };
    /** Host profile ID stored as <code>UUID</code>. */
    private final UUID hostProfileId;
    private final UUID hostTicket = UUID.randomUUID();
    private volatile ServersClientHandler hostConnection;
    private final Set<Integer> awaitingReady = new HashSet<>();
    private ScheduledFuture<?> preparationTimeout;
    private long actionTurn;

    /** Only the local lobby creator receives this capability, never roster members. */
    public UUID hostTicket() { return hostTicket; }
    /** Lobby revision stored as <code>long</code>. */
    private long lobbyRevision;
    /** Casting random stored as <code>RandomGenerator</code>. */
    private final RandomGenerator castingRandom;
    /** Port stored as <code>int</code>. */
    private final int port;
    /** Clients stored as <code>Map&lt;Integer, ServersClientHandler&gt;</code>. */
    private final Map<Integer, ServersClientHandler> clients = new ConcurrentHashMap<>();
    /** Next player ID stored as <code>AtomicInteger</code>. */
    private final AtomicInteger nextPlayerID = new AtomicInteger(1);
    /** Client executor stored as <code>ExecutorService</code>. */
    private final ExecutorService clientExecutor = Executors.newVirtualThreadPerTaskExecutor();
    /** Running stored as <code>boolean</code>. */
    private volatile boolean running;
    /** Server socket stored as <code>ServerSocket</code>. */
    private volatile ServerSocket serverSocket;
    private final boolean loopbackOnly;
    /**
     * Creates a new <code>GameServer</code>.
     *
     * @param port port (<code>int</code>)
     */
    public GameServer(int port) {
        this(port, ApplicationContext.getInstance().isInitialized() ? ApplicationContext.getInstance().getLocalPlayerId() : null);
    }
    /**
     * Creates a new <code>GameServer</code>.
     *
     * @param port port (<code>int</code>)
     * @param hostProfileId host profile ID (<code>UUID</code>)
     */
    public GameServer(int port, UUID hostProfileId) {
        this(port, hostProfileId, RandomGenerator.getDefault());
    }
    /**
     * Creates a new <code>GameServer</code>.
     *
     * @param port port (<code>int</code>)
     * @param hostProfileId host profile ID (<code>UUID</code>)
     * @param castingRandom casting random (<code>RandomGenerator</code>)
     */
    public GameServer(int port, UUID hostProfileId, RandomGenerator castingRandom) {
        this(port, hostProfileId, castingRandom, false);
    }

    public GameServer(int port, boolean loopbackOnly) {
        this(port, ApplicationContext.getInstance().isInitialized() ? ApplicationContext.getInstance().getLocalPlayerId() : null,
                RandomGenerator.getDefault(), loopbackOnly);
    }

    public GameServer(int port, UUID hostProfileId, RandomGenerator castingRandom, boolean loopbackOnly) {
        this.loopbackOnly = loopbackOnly;
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 0 and 65535");
        }
        this.port = port;
        this.hostProfileId = hostProfileId;
        this.castingRandom = Objects.requireNonNull(castingRandom);
    }
    /**
     * Returns the port.
     *
     * @return the port
     */
    public int getPort() {
        ServerSocket socket = serverSocket;
        if (socket == null || socket.isClosed()) {
            throw new IllegalStateException("Server is not running.");
        }
        return socket.getLocalPort();
    }
    /**
     * Starts the value or state handled by this method.
     */
    public void start() {
        if (running) {
            throw new IllegalStateException("Server is already running.");
        }
        try (ServerSocket listeningSocket = loopbackOnly
                ? new ServerSocket(port, 50, java.net.InetAddress.getByName("127.0.0.1"))
                : new ServerSocket(port)) {
            serverSocket = listeningSocket;
            running = true;
            LocalServerRegistry.register(this);
            System.out.println("Server started:");
            System.out.println("Listening address: " + listeningSocket.getInetAddress().getHostAddress());
            System.out.println("Port: " + listeningSocket.getLocalPort());
            while (running) {
                Socket clientSocket = listeningSocket.accept();
                if (clients.size() >= MAX_CONNECTIONS) {
                    clientSocket.close();
                    continue;
                }
                int playerID = nextPlayerID.getAndIncrement();
                ServersClientHandler handler = new ServersClientHandler(clientSocket, this, playerID);
                clients.put(playerID, handler);
                try {
                    clientExecutor.execute(handler);
                } catch (RejectedExecutionException e) {
                    // stop() can shut down the executor just after accept() returns.
                    handler.disconnect();
                    if (running) throw e;
                    break;
                }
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
    /**
     * Stops the value or state handled by this method.
     */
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
    /**
     * Handles the packet.
     *
     * @param packet packet (<code>Packet</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
    void handlePacket(Packet packet, ServersClientHandler handler) {
        if (packet == null || handler == null) {
            return;
        }
        PacketType type = packet.getPacketType();
        if (type == null) {
            return;
        }
        // Watchers are never entered into the detective roster and can never JOIN or act.
        if (spectators.containsKey(handler.getPlayerID()) || type == PacketType.SPECTATOR_REQUEST) {
            if (handler.hasJoined()) return;
            handleSpectator(packet, handler);
            return;
        }
        if (type != PacketType.JOIN && !handler.hasJoined()) {
            return;
        }
        switch (type) {
            case JOIN -> handleJoin(packet, handler);
            case READY -> {
                if (packet instanceof ReadyPacket ready) handleReady(ready, handler);
            }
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
            case JOIN_ACCEPTED, PLAYER_JOINED, LOBBY_STATE, SPECTATOR_REQUEST, SPECTATOR_SNAPSHOT -> System.err.println("Ignoring server-only packet from player " + handler.getPlayerID());
        }
    }
    /**
     * Handles the join.
     * Execution is synchronized on the method's monitor.
     *
     * @param packet packet (<code>Packet</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
    private synchronized void handleJoin(Packet packet, ServersClientHandler handler) {
        if (!(packet instanceof JoinPacket joinPacket) || handler.hasJoined()
                || clients.get(handler.getPlayerID()) != handler || !running) {
            return;
        }
        if (hostDetachedByAfk || matchManager.isInProgress() || isWaitingForLobbyReturns()) {
            sendSystemMessage(handler, "An investigation is in progress or awaiting lobby returns.");
            handler.finish();
            return;
        }
        UUID profileId = joinPacket.getProfileId();
        boolean localHost = hostProfileId != null && hostProfileId.equals(profileId);
        if (profileId == null || (localHost && !canBindHost(handler.isLocalConnection(), joinPacket.hostTicket()))) {
            handler.disconnect();
            return;
        }
        String userName = cleanName(joinPacket.getUserName(), "Player " + handler.getPlayerID());
        String computerName = cleanName(joinPacket.getComputerName(), "Unknown computer");
        if (userName.length() > 64 || computerName.length() > 255) {
            handler.disconnect();
            return;
        }
        for (ServersClientHandler existing : clients.values()) {
            if (existing == handler) {
                continue;
            }
            if (profileId.equals(existing.getProfileId()) || userName.equalsIgnoreCase(existing.getUserName())) {
                sendSystemMessage(handler, "Duplicate player identity.");
                handler.finish();
                return;
            }
        }
        int slot = availableSlot();
        if (slot < 0) {
            sendSystemMessage(handler, "The courtyard is full.");
            handler.finish();
            return;
        }
        // Remote UUIDs are roster identifiers, never authority to mutate a saved profile.
        // Each installation persists only its own results in AchievementService.
        handler.assignLobbySlot(slot, drawCharacter(), joinPacket.supportsLobbyState(), joinPacket.portrait());
        handler.setProfileId(profileId);
        handler.setSupportsPracticeMatches(joinPacket.supportsPracticeMatches());
        handler.setComputerName(computerName);
        handler.setUserName(userName);
        if (localHost) hostConnection = handler;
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
    /**
     * Handles the chat message.
     *
     * @param packet packet (<code>Packet</code>)
     * @param sender sender (<code>ServersClientHandler</code>)
     */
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
    /**
     * Handles the private message.
     *
     * @param sender sender (<code>ServersClientHandler</code>)
     * @param recipient recipient (<code>String</code>)
     * @param message message (<code>String</code>)
     */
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
    /**
     * Sends the system message.
     * Delegates to <code>target.sendPacket</code>.
     *
     * @param target target (<code>ServersClientHandler</code>)
     * @param message message (<code>String</code>)
     */
    private void sendSystemMessage(ServersClientHandler target, String message) {
        target.sendPacket(new ChatMessagePacket(-1, "System", message, ChatChannel.SYSTEM, null));
    }
    /**
     * Handles the card show.
     * Delegates to <code>sendSystemMessage</code>.
     *
     * @param packet packet (<code>Packet</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
    private void handleCardShow(Packet packet, ServersClientHandler handler) {
        sendSystemMessage(handler, "Cards can only be revealed through a verified suggestion.");
    }
    /**
     * Handles the player move.
     * Delegates to <code>sendSystemMessage</code>.
     *
     * @param packet packet (<code>Packet</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
    private void handlePlayerMove(Packet packet, ServersClientHandler handler) {
        sendSystemMessage(handler, "Legacy movement packets are not supported.");
    }
    // GAME ACTIONS
    /**
     * Handles the game action.
     * Execution is synchronized on the method's monitor.
     *
     * @param packet packet (<code>Packet</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
    private synchronized void handleGameAction(Packet packet, ServersClientHandler handler) {
        if (!(packet instanceof GameActionPacket action) || !handler.hasJoined() || clients.get(handler.getPlayerID()) != handler || activeGame == null || activeGame.isGameOver() || !matchManager.isInProgress() || !matchManager.containsPlayer(handler.getPlayerID()) || action.getActionType() == null) {
            return;
        }
        if (preparationTimeout != null) return;
        if (!handler.isBot() && !action.belongsTo(matchManager.getMatchId(), actionTurn)) return;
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
    /**
     * Returns the result of the acting player operation.
     *
     * @param handler handler (<code>ServersClientHandler</code>)
     * @return the resulting <code>Player</code> value
     */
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
    /**
     * Performs the reject action operation.
     *
     * @param handler handler (<code>ServersClientHandler</code>)
     * @param type type (<code>GameActionType</code>)
     * @param reason reason (<code>String</code>)
     */
    private void rejectAction(ServersClientHandler handler, GameActionType type, String reason) {
        handler.sendPacket(new GameActionPacket(type, handler.getPlayerID(), 0, 0));
        sendSystemMessage(handler, reason);
    }
    /**
     * Performs the track achievement operation.
     *
     * @param action action (<code>Consumer&lt;NetworkAchievementTracker&gt;</code>)
     */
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
    /**
     * Handles the dice roll.
     *
     * @param handler handler (<code>ServersClientHandler</code>)
     */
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
    /**
     * Handles the move request.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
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
        observeBotRoom(current, destinationRoom);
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
    /**
     * Handles the secret passage.
     *
     * @param handler handler (<code>ServersClientHandler</code>)
     */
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
        observeBotRoom(current, destinationRoom);
        trackAchievement(tracker -> tracker.recordMovement(current.getPlayerID(), 0, previousRoom, destinationRoom));
        broadcast(new GameActionPacket(GameActionType.SECRET_PASSAGE_ACCEPTED, current.getPlayerID(), destination.x, destination.y, null, null, destinationRoom, null, null));
        broadcastSystemMessage(current.getName() + " used the secret passage from " + previousRoom + " to " + destinationRoom + ".");
        sendSystemMessage(handler, "You may make a suggestion or end your turn.");
    }
    // SUGGESTIONS AND ACCUSATIONS
    /**
     * Represents the data record for theory.
     * @param actor actor (<code>Actor</code>)
     * @param weapon weapon (<code>Weapon</code>)
     * @param room room (<code>Room</code>)
     */
    private record Theory(Actor actor, Weapon weapon, Room room) {
    }
    /**
     * Reads the theory.
     *
     * @param action action (<code>GameActionPacket</code>)
     * @return the resulting <code>Theory</code> value
     */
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
    /**
     * Returns the result of the matches theory operation.
     *
     * @param card card (<code>Card</code>)
     * @param theory theory (<code>Theory</code>)
     * @return the result of the check
     */
    private boolean matchesTheory(Card card, Theory theory) {
        return card instanceof Actor actor && actor.getName().equalsIgnoreCase(theory.actor().getName())
                || card instanceof Weapon weapon && weapon.getName().equalsIgnoreCase(theory.weapon().getName())
                || card instanceof Room room && room.getName().equalsIgnoreCase(theory.room().getName());
    }
    /**
     * Handles the suggestion.
     *
     * @param action action (<code>GameActionPacket</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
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
    /**
     * Represents the data record for pending refutation.
     * @param requestID request ID (<code>int</code>)
     * @param investigator investigator (<code>Player</code>)
     * @param refuter refuter (<code>Player</code>)
     * @param theory theory (<code>Theory</code>)
     * @param candidates candidates (<code>List&lt;Card&gt;</code>)
     * @param deadlineNanos deadline nanos (<code>long</code>)
     */
    private record PendingRefutation(int requestID, Player investigator, Player refuter,
                                     Theory theory, List<Card> candidates, List<Integer> passed, long deadlineNanos) {
        /**
         * Creates a new <code>PendingRefutation</code>.
         * Updates <code>candidates</code>.
         *
         * @param requestID request ID (<code>int</code>)
         * @param investigator investigator (<code>Player</code>)
         * @param refuter refuter (<code>Player</code>)
         * @param theory theory (<code>Theory</code>)
         * @param candidates candidates (<code>List&lt;Card&gt;</code>)
         * @param deadlineNanos deadline nanos (<code>long</code>)
         */
        private PendingRefutation {
            candidates = List.copyOf(candidates);
            passed = List.copyOf(passed);
        }
    }

    /**
     * Resolves the suggestion.
     *
     * @param investigator investigator (<code>Player</code>)
     * @param theory theory (<code>Theory</code>)
     * @param investigatorHandler investigator handler (<code>ServersClientHandler</code>)
     */
    private void resolveSuggestion(Player investigator, Theory theory, ServersClientHandler investigatorHandler) {
        if (activeGame == null || activeGame.isGameOver() || investigator.isEliminated()
                || activeGame.getCurrentPlayer() != investigator
                || clients.get(investigator.getPlayerID()) != investigatorHandler) {
            return;
        }
        List<Player> order = activeGame.getRoundManager().getPlayers();
        int investigatorIndex = order.indexOf(investigator);
        List<Integer> passed = new ArrayList<>();
        for (int offset = 1; offset < order.size(); offset++) {
            Player opponent = order.get((investigatorIndex + offset) % order.size());
            if (opponent.isEliminated()) continue;
            ServersClientHandler opponentHandler = clients.get(opponent.getPlayerID());
            if (opponentHandler == null || !opponentHandler.hasJoined()) continue;
            List<Card> matches = opponent.getCards().stream()
                    .filter(card -> matchesTheory(card, theory)).toList();
            if (matches.isEmpty()) { passed.add(opponent.getPlayerID()); continue; }
            if (matches.size() == 1 || opponentHandler.isBot()) {
                // A sole legal reply never needs a choice timer.
                publishRefutation(investigator, opponent, matches.getFirst(), investigatorHandler, theory, passed);
                return;
            }

            long now = System.nanoTime();
            long available = turnDeadlineNanos == 0L ? 0L
                    : Math.min(TimeUnit.SECONDS.toNanos(REFUTATION_TIMEOUT_SECONDS),
                    Math.max(0L, turnDeadlineNanos - now));
            if (available == 0L) {
                publishRefutation(investigator, opponent, matches.getFirst(), investigatorHandler, theory, passed);
                return;
            }
            int requestID = Math.incrementExact(refutationSequence);
            refutationSequence = requestID;
            pendingRefutation = new PendingRefutation(requestID, investigator, opponent,
                    theory, matches, passed, now + available);
            int seconds = (int) ((available + 999_999_999L) / 1_000_000_000L);
            opponentHandler.sendPacket(new GameActionPacket(GameActionType.REFUTATION_CHOICE_REQUEST,
                    opponent.getPlayerID(), requestID, seconds,
                    theory.actor().getName(), theory.weapon().getName(), theory.room().getName(),
                    null, null));
            sendSystemMessage(investigatorHandler, "Waiting for a detective to choose evidence.");
            return;
        }
        observeBotEvidence(investigator, theory, passed, null, null);
        broadcast(new GameActionPacket(GameActionType.SUGGESTION_NOT_REFUTED, investigator.getPlayerID(), 0, 0));
        broadcastSystemMessage("No detective was able to refute the suggestion.");
    }

    /**
     * Handles the refutation choice.
     *
     * @param action action (<code>GameActionPacket</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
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

    /**
     * Resolves the pending refutation automatically.
     */
    private void resolvePendingRefutationAutomatically() {
        PendingRefutation pending = pendingRefutation;
        if (pending != null) finishPendingRefutation(pending, pending.candidates().getFirst());
    }

    /**
     * Finishes the pending refutation.
     *
     * @param pending pending (<code>PendingRefutation</code>)
     * @param card card (<code>Card</code>)
     */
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
        publishRefutation(pending.investigator(), pending.refuter(), card, investigatorHandler, pending.theory(), pending.passed());
    }

    /**
     * Clears the pending refutation.
     */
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

    /**
     * Performs the publish refutation operation.
     *
     * @param investigator investigator (<code>Player</code>)
     * @param opponent opponent (<code>Player</code>)
     * @param matchingCard matching card (<code>Card</code>)
     * @param investigatorHandler investigator handler (<code>ServersClientHandler</code>)
     */
    private void publishRefutation(Player investigator, Player opponent, Card matchingCard,
                                   ServersClientHandler investigatorHandler, Theory theory, List<Integer> passed) {
        observeBotEvidence(investigator, theory, passed, opponent, matchingCard);
        GameStartPacket.CardData data = encodeCard(matchingCard);
        trackAchievement(tracker -> tracker.recordCardRevealed(opponent.getPlayerID(), investigator.getPlayerID(), matchingCard));
        investigatorHandler.sendPacket(new GameActionPacket(GameActionType.SUGGESTION_REFUTED,
                investigator.getPlayerID(), opponent.getPlayerID(), 0, null, null, null, data.type(), data.name()));
        broadcastExcept(new GameActionPacket(GameActionType.SUGGESTION_REFUTED,
                investigator.getPlayerID(), opponent.getPlayerID(), 0), investigatorHandler);
        broadcastSystemMessage(opponent.getName() + " has refuted " + investigator.getName() + "'s suggestion.");
    }
    /**
     * Handles the accusation.
     *
     * @param action action (<code>GameActionPacket</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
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
    /**
     * Broadcasts the elimination.
     * Delegates to <code>broadcast</code>.
     *
     * @param player player (<code>Player</code>)
     */
    private void broadcastElimination(Player player) {
        broadcast(new GameActionPacket(GameActionType.PLAYER_ELIMINATED, player.getPlayerID(), 0, 0));
    }
    // TURN MANAGEMENT
    /**
     * Handles the end turn.
     *
     * @param handler handler (<code>ServersClientHandler</code>)
     */
    private void handleEndTurn(ServersClientHandler handler) {
        Player current = actingPlayer(handler);
        if (current == null || !turnRules.canEndTurn()) {
            rejectAction(handler, GameActionType.END_TURN_REJECTED, "You cannot end your turn at this stage.");
            return;
        }
        afkTracker.recordActivity(current.getPlayerID());
        advanceTurn(false);
    }
    /**
     * Performs the advance turn operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param timeExpired time expired (<code>boolean</code>)
     */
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
        actionTurn++;
        broadcast(new GameActionPacket(GameActionType.TURN_CHANGED, next.getPlayerID(),
                previousPlayerID, timeExpired ? 1 : 0).forTurn(matchManager.getMatchId(), actionTurn));
        System.out.println("[MATCH] Turn changed: " + current.getName() + " -> " + next.getName());
        startTurnTimer();
    }
    /**
     * Starts the turn timer.
     * Execution is synchronized on the method's monitor.
     */
    private synchronized void startTurnTimer() {
        stopTurnTimer();
        if (activeGame == null || activeGame.isGameOver() || activeGame.getCurrentPlayer() == null) {
            return;
        }
        if (preparationTimeout != null) return;
        long duration = TimeUnit.SECONDS.toNanos(turnDurationSeconds);
        if (adminPaused) {
            adminRemainingNanos = duration;
            broadcastTurnTimer(turnDurationSeconds);
            return;
        }
        scheduleAdministrativeTimer(duration);
    }
    /**
     * Performs the tick turn timer operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param sequence sequence (<code>long</code>)
     */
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
        } else {
            scheduleBotIfNeeded(sequence);
        }
    }
    /**
     * Broadcasts the turn timer.
     *
     * @param remainingSeconds remaining seconds (<code>int</code>)
     */
    private void broadcastTurnTimer(int remainingSeconds) {
        if (activeGame == null || activeGame.getCurrentPlayer() == null || remainingSeconds == lastBroadcastSeconds) {
            return;
        }
        lastBroadcastSeconds = remainingSeconds;
        broadcast(new GameActionPacket(GameActionType.TURN_TIMER_UPDATE, activeGame.getCurrentPlayer().getPlayerID(), remainingSeconds, turnDurationSeconds));
    }
    /**
     * Stops the turn timer.
     * Execution is synchronized on the method's monitor.
     */
    private synchronized void stopTurnTimer() {
        turnSequence++;
        if (turnTimerTask != null) {
            turnTimerTask.cancel(false);
            turnTimerTask = null;
        }
        turnDeadlineNanos = 0L;
        lastBroadcastSeconds = -1;
    }
    /**
     * Performs the schedule administrative timer operation.
     *
     * @param nanos nanos (<code>long</code>)
     */
    private void scheduleAdministrativeTimer(long nanos) {
        stopTurnTimer();
        long sequence = turnSequence;
        turnDeadlineNanos = System.nanoTime() + nanos;
        broadcastTurnTimer((int) Math.ceil(nanos / 1_000_000_000.0));
        turnTimerTask = turnTimerExecutor.scheduleAtFixedRate(
                () -> tickTurnTimer(sequence), 0, 200, TimeUnit.MILLISECONDS);
    }

    /**
     * Performs the admin arguments operation.
     *
     * @param args command-line arguments
     * @param count count (<code>int</code>)
     * @param usage usage (<code>String</code>)
     */
    private static void adminArguments(String[] args, int count, String usage) {
        if (args.length != count) throw new IllegalArgumentException("USAGE: " + usage);
    }

    /**
     * Performs the admin confirm operation.
     *
     * @param args command-line arguments
     * @param command command (<code>String</code>)
     */
    private static void adminConfirm(String[] args, String command) {
        adminArguments(args, 1, command + " CONFIRM");
        if (!args[0].equalsIgnoreCase("CONFIRM")) {
            throw new IllegalArgumentException("USAGE: " + command + " CONFIRM");
        }
    }

    /**
     * Returns the result of the admin number operation.
     *
     * @param value value (<code>String</code>)
     * @param min min (<code>int</code>)
     * @param max max (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    private int adminNumber(String value, int min, int max) {
        try {
            int number = Integer.parseInt(value);
            if (number >= min && number <= max) return number;
        } catch (NumberFormatException ignored) {}
        throw new IllegalArgumentException("Expected a number from " + min + " to " + max);
    }

    /**
     * Returns the result of the admin player operation.
     *
     * @param selector selector (<code>String</code>)
     * @return the resulting <code>Player</code> value
     */
    private Player adminPlayer(String selector) {
        List<Player> matches = activeGame.getPlayers().stream()
                .filter(p -> selector.equals(Integer.toString(p.getPlayerID()))
                        || selector.equalsIgnoreCase(p.getName())).toList();
        if (matches.size() != 1) throw new IllegalArgumentException("Unknown or ambiguous player. Use the ID from PLAYERS.");
        return matches.getFirst();
    }

    /**
     * Returns the result of the admin card name operation.
     *
     * @param card card (<code>Card</code>)
     * @return the resulting <code>String</code> value
     */
    private static String adminCardName(Card card) {
        if (card instanceof Actor actor) return "SUSPECT: " + actor.getName();
        if (card instanceof Weapon weapon) return "WEAPON: " + weapon.getName();
        if (card instanceof Room room) return "ROOM: " + room.getName();
        return String.valueOf(card);
    }

    /**
     * Returns the result of the admin cards operation.
     *
     * @param cards cards (<code>List&lt;Card&gt;</code>)
     * @return the resulting <code>String</code> value
     */
    private static String adminCards(List<Card> cards) {
        return cards.stream().map(GameServer::adminCardName)
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    /**
     * Executes the admin command.
     * Execution is synchronized on the method's monitor.
     *
     * @param command command (<code>administration.commands.AdminCommand</code>)
     * @param args command-line arguments
     * @return the resulting <code>String</code> value
     */
    synchronized String executeAdminCommand(administration.commands.AdminCommand command, String[] args) {
        if (!running || activeGame == null || activeGame.isGameOver() || !matchManager.isInProgress()) {
            throw new IllegalStateException("NO ACTIVE LOCAL MATCH.");
        }
        if (preparationTimeout != null) throw new IllegalStateException("Wait for the opening deal.");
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
                completedPracticeMatch = matchManager.getMatchId();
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
                completedPracticeMatch = matchManager.getMatchId();
                completeAuthoritativeMatch();
                yield "MATCH ENDED WITHOUT WINNER.";
            }
            default -> throw new IllegalArgumentException("Not a server administrative command.");
        };
    }

    /**
     * Performs the reject movement operation.
     * Delegates to <code>handler.sendPacket</code>.
     *
     * @param packet packet (<code>GameActionPacket</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
    private void rejectMovement(GameActionPacket packet, ServersClientHandler handler) {
        handler.sendPacket(new GameActionPacket(GameActionType.MOVE_REJECTED, handler.getPlayerID(), packet.getX(), packet.getY()));
    }
    // NETWORK UTILITIES
    /**
     * Broadcasts the value or state handled by this method.
     *
     * @param packet packet (<code>Packet</code>)
     */
    private void broadcast(Packet packet) {
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined()) {
                client.sendPacket(packet);
            }
        }
    }
    /**
     * Broadcasts the except.
     *
     * @param packet packet (<code>Packet</code>)
     * @param excludedClient excluded client (<code>ServersClientHandler</code>)
     */
    private void broadcastExcept(Packet packet, ServersClientHandler excludedClient) {
        for (ServersClientHandler client : clients.values()) {
            if (client != excludedClient && client.hasJoined()) {
                client.sendPacket(packet);
            }
        }
    }
    /**
     * Broadcasts the system message.
     * Delegates to <code>broadcast</code>.
     *
     * @param message message (<code>String</code>)
     */
    private void broadcastSystemMessage(String message) {
        broadcast(new ChatMessagePacket(-1, "System", message, ChatChannel.SYSTEM, null));
    }
    /**
     * Returns the result of the clean name operation.
     *
     * @param value value (<code>String</code>)
     * @param fallback fallback (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private String cleanName(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }
    /**
     * Closes the active game.
     * Execution is synchronized on the method's monitor.
     */
    private synchronized void closeActiveGame() {
        cancelPreparation();
        spectatorsAllowed = false;
        removeVirtualBots();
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
    /**
     * Disconnects the clients.
     */
    private void disconnectClients() {
        closeActiveGame();
        for (ServersClientHandler client : clients.values()) {
            client.disconnect();
        }
        for (Watcher watcher : spectators.values()) watcher.handler().disconnect();
        spectators.clear();
        clientExecutor.shutdownNow();
        turnTimerExecutor.shutdownNow();
        botExecutor.shutdownNow();
    }
    /**
     * Performs the prepare lobby return operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param matchId match ID (<code>UUID</code>)
     */
    private synchronized void prepareLobbyReturn(UUID matchId) {
        completedLobbyMatchId = matchId;
        returnedLobbyPlayers.clear();
    }
    /**
     * Returns the result of the expected lobby players operation.
     *
     * @return the resulting <code>int</code> value
     */
    private int expectedLobbyPlayers() {
        return (int) clients.values().stream().filter(ServersClientHandler::hasJoined).filter(client -> matchManager.containsPlayer(client.getPlayerID())).count();
    }
    /**
     * Returns the result of the count returned lobby players operation.
     *
     * @return the resulting <code>int</code> value
     */
    private int countReturnedLobbyPlayers() {
        return (int) clients.values().stream().filter(ServersClientHandler::hasJoined).filter(client -> matchManager.containsPlayer(client.getPlayerID())).filter(client -> returnedLobbyPlayers.contains(client.getPlayerID())).count();
    }
    /**
     * Reports whether waiting for lobby returns applies.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether waiting for lobby returns applies
     */
    private synchronized boolean isWaitingForLobbyReturns() {
        return completedLobbyMatchId != null && countReturnedLobbyPlayers() < expectedLobbyPlayers();
    }
    /**
     * Handles the lobby return.
     * Execution is synchronized on the method's monitor.
     *
     * @param packet packet (<code>Packet</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
    private synchronized void handleLobbyReturn(Packet packet, ServersClientHandler handler) {
        if (!(packet instanceof LobbyReturnPacket request) || !request.isRequest()) {
            return;
        }
        UUID requestedMatchId = request.getMatchId();
        if (hostDetachedByAfk) {
            handler.sendPacket(LobbyReturnPacket.rejected(requestedMatchId, "Session ended. Return to the main menu."));
            return;
        }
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
    /**
     * Broadcasts the lobby return status.
     * Execution is synchronized on the method's monitor.
     */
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
    /**
     * Resets the lobby return state.
     * Execution is synchronized on the method's monitor.
     */
    private synchronized void resetLobbyReturnState() {
        completedLobbyMatchId = null;
        returnedLobbyPlayers.clear();
    }
    /**
     * Performs the kick for AFK operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param handler handler (<code>ServersClientHandler</code>)
     * @param missedTurns missed turns (<code>int</code>)
     */
    private synchronized void kickForAfk(ServersClientHandler handler, int missedTurns) {
        if (clients.get(handler.getPlayerID()) != handler) {
            return;
        }
        if (isHost(handler)) {
            hostDetachedByAfk = true;
        }
        broadcastSystemMessage(handler.getUserName() + " has been kicked for AFK (" + missedTurns + " consecutive inactive turns).");
        handler.sendPacket(new GameActionPacket(GameActionType.PLAYER_KICKED_AFK, handler.getPlayerID(), missedTurns, MAX_CONSECUTIVE_AFK_TURNS));
        handler.finish();
    }
    /**
     * Removes the client.
     * Execution is synchronized on the method's monitor.
     *
     * @param handler handler (<code>ServersClientHandler</code>)
     */
    synchronized void removeClient(ServersClientHandler handler) {
        Watcher watcher = spectators.get(handler.getPlayerID());
        if (watcher != null && watcher.handler() == handler) {
            spectators.remove(handler.getPlayerID(), watcher);
            return;
        }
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
        if (awaitingReady.remove(handler.getPlayerID()) && awaitingReady.isEmpty())
            beginPreparedMatch(matchManager.getMatchId());
        broadcastLobbyState();
        broadcastLobbyReturnStatus();
        broadcastSystemMessage(handler.getUserName() + " has left the investigation.");
        // Once the last guest leaves, there is no local host to own this lobby.
        if (hostDetachedByAfk && clients.values().stream().noneMatch(c -> c.hasJoined() && !c.isBot())) {
            stop();
        }
    }
    /**
     * Returns the result of the available slot operation.
     *
     * @return the resulting <code>int</code> value
     */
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
    /**
     * Draws the character.
     *
     * @return the resulting <code>int</code> value
     */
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
    /**
     * Updates the portrait.
     * Execution is synchronized on the method's monitor.
     *
     * @param packet packet (<code>Packet</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
    private synchronized void updatePortrait(Packet packet, ServersClientHandler handler) {
        if (packet instanceof LobbyPortraitPacket picture && handler.receivesLobbyState() && clients.get(handler.getPlayerID()) == handler) {
            handler.setPortrait(picture.pixels());
            broadcastLobbyState();
        }
    }
    /**
     * Broadcasts the lobby state.
     */
    private void broadcastLobbyState() {
        List<LobbyStatePacket.Member> members = clients.values().stream().filter(ServersClientHandler::hasJoined).sorted(Comparator.comparingInt(ServersClientHandler::lobbySlot)).map(client -> client.lobbyMember(isHost(client))).toList();
        LobbyStatePacket snapshot = new LobbyStatePacket(++lobbyRevision, members);
        for (ServersClientHandler client : clients.values()) {
            if (client.hasJoined() && client.receivesLobbyState()) {
                client.sendPacket(snapshot);
            }
        }
    }
    /**
     * Returns the profile ID.
     *
     * @param playerID player ID (<code>int</code>)
     * @return the profile ID
     */
    public Optional<UUID> getProfileId(int playerID) {
        ServersClientHandler handler = clients.get(playerID);
        if (handler == null || !handler.hasJoined() || handler.isBot()) {
            return Optional.empty();
        }
        return Optional.of(handler.getProfileId());
    }
    /**
     * Returns the connected profiles.
     *
     * @return the connected profiles
     */
    public Map<Integer, UUID> getConnectedProfiles() {
        Map<Integer, UUID> result = new HashMap<>();
        for (ServersClientHandler handler : clients.values()) {
            if (handler.hasJoined() && !handler.isBot()) {
                result.put(handler.getPlayerID(), handler.getProfileId());
            }
        }
        return Map.copyOf(result);
    }
    /**
     * Returns the client count.
     * Delegates to <code>clients.size</code>.
     *
     * @return the client count
     */
    public int getClientCount() {
        return clients.size();
    }
    /**
     * Returns the registered player count.
     *
     * @return the registered player count
     */
    public int getRegisteredPlayerCount() {
        return getConnectedProfiles().size();
    }
    /**
     * Reports whether running applies.
     * Reads <code>running</code>.
     *
     * @return whether running applies
     */
    public boolean isRunning() {
        return running;
    }
    /**
     * Reports whether host applies.
     *
     * @param handler handler (<code>ServersClientHandler</code>)
     * @return whether host applies
     */
    private boolean isHost(ServersClientHandler handler) {
        return handler != null && handler == hostConnection && handler.hasJoined();
    }
    boolean canBindHost(boolean loopback, UUID ticket) {
        return hostProfileId != null && hostConnection == null && loopback && hostTicket.equals(ticket);
    }

    // MATCH INITIALIZATION
    /**
     * Creates the server game.
     *
     * @return the resulting <code>Game</code> value
     */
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
    /**
     * Returns the result of the encode card operation.
     *
     * @param card card (<code>Card</code>)
     * @return the resulting <code>GameStartPacket.CardData</code> value
     */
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
    /**
     * Sends the initial game state.
     *
     * @param matchId match ID (<code>UUID</code>)
     */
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
    /**
     * Performs the print game state operation.
     */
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
    /**
     * Handles the game start.
     * Execution is synchronized on the method's monitor.
     *
     * @param packet packet (<code>Packet</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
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
        int requestedBots = request.requestedBots();
        int humans = (int) clients.values().stream().filter(c -> c.hasJoined() && !c.isBot()).count();
        BotDifficulty difficulty;
        try { difficulty = BotDifficulty.valueOf(request.botDifficulty()); }
        catch (IllegalArgumentException ex) { sendSystemMessage(handler, "Invalid AI difficulty."); return; }
        if (requestedBots < 0 || requestedBots > 3 || humans + requestedBots < 2 || humans + requestedBots > START_POSITIONS.length) {
            sendSystemMessage(handler, "Choose between two and four detectives including AI."); return;
        }
        if (requestedBots > 0 && clients.values().stream().anyMatch(c -> c.hasJoined() && (!c.receivesLobbyState() || !c.supportsPracticeMatches()))) {
            sendSystemMessage(handler, "Every client must update to the AI practice-match protocol before using bots."); return;
        }
        try {
            for (int i=0;i<requestedBots;i++) {
                int id = nextPlayerID.getAndIncrement();
                int slot = availableSlot();
                if (slot < 0) throw new IllegalStateException("No AI slot available");
                String name = "[AI] " + difficulty.name() + " #" + id;
                final String candidateName = name;
                if (clients.values().stream().anyMatch(c -> candidateName.equalsIgnoreCase(c.getUserName())))
                    name = name + " " + UUID.randomUUID().toString().substring(0,8);
                ServersClientHandler bot = ServersClientHandler.virtualBot(this, id, slot, drawCharacter(), name);
                clients.put(id, bot);
            }
        } catch (RuntimeException ex) { removeVirtualBots(); sendSystemMessage(handler, "Unable to create AI detectives."); return; }
        List<NetworkMatchManager.Participant> participants = new ArrayList<>();
        List<Actor> actors = GameSetup.createActors();
        List<ServersClientHandler> orderedClients = clients.values().stream().filter(ServersClientHandler::hasJoined).sorted(Comparator.comparingInt(ServersClientHandler::lobbySlot)).toList();
        for (ServersClientHandler client : orderedClients) {
            int character = client.lobbyCharacter();
            if (character < 0 || character >= actors.size()) {
                removeVirtualBots();
                sendSystemMessage(handler, "Invalid character assignment.");
                return;
            }
            participants.add(new NetworkMatchManager.Participant(client.getPlayerID(), client.getProfileId(), client.getUserName(), actors.get(character).getName()));
        }
        if (participants.size() < 2 || participants.size() > START_POSITIONS.length) {
            removeVirtualBots();
            sendSystemMessage(handler, "Between two and four players are required.");
            return;
        }
        Game newGame;
        try {
            newGame = createServerGame();
        } catch (RuntimeException e) {
            removeVirtualBots();
            sendSystemMessage(handler, e.getMessage());
            return;
        }
        UUID matchId;
        try {
            matchId = matchManager.startMatch(hostProfileId, participants);
        } catch (RuntimeException e) {
            removeVirtualBots();
            newGame.closeGame();
            sendSystemMessage(handler, e.getMessage());
            return;
        }
        resetLobbyReturnState();
        if (activeGame != null) {
            activeGame.closeGame();
        }
        activeGame = newGame;
        spectatorsAllowed = request.allowsSpectators();
        completedPracticeMatch = requestedBots > 0 ? matchId : null;
        try { initializeBots(matchId, difficulty); }
        catch (RuntimeException ex) {
            closeActiveGame(); sendSystemMessage(handler, "Unable to initialize AI detectives."); return;
        }
        afkTracker.reset();
        achievementTracker = null;
        completedAchievementResults = Map.of();
        try {
            if (requestedBots == 0) achievementTracker = NetworkAchievementTracker.start(matchManager, activeGame, START_POSITIONS.length);
        } catch (RuntimeException e) {
            System.err.println("Achievement tracking could not start: " + e.getMessage());
        }
        Player firstPlayer = activeGame.getCurrentPlayer();
        remainingMoves = 0;
        afkTracker.beginTurn(firstPlayer.getPlayerID());
        turnRules.beginTurn(movementValidator.getRoomName(firstPlayer));
        trackAchievement(tracker -> tracker.recordTurn(firstPlayer.getPlayerID()));
        matchManager.recordTurn(firstPlayer.getPlayerID());
        // All real clients receive the full virtual roster before their private starting hand.
        if (requestedBots > 0) broadcastLobbyState();
        actionTurn = 1;
        awaitingReady.clear();
        for (ServersClientHandler member : orderedClients) {
            if (!member.isBot()) awaitingReady.add(member.getPlayerID());
        }
        preparationTimeout = turnTimerExecutor.schedule(() -> beginPreparedMatch(matchId), PREPARATION_SECONDS, TimeUnit.SECONDS);
        sendInitialGameState(matchId);
        printGameState();
    }

    private synchronized void handleReady(ReadyPacket packet, ServersClientHandler handler) {
        if (preparationTimeout == null || clients.get(handler.getPlayerID()) != handler
                || !matchManager.getMatchId().equals(packet.matchId())) return;
        if (awaitingReady.remove(handler.getPlayerID()) && awaitingReady.isEmpty())
            beginPreparedMatch(packet.matchId());
    }

    private void cancelPreparation() {
        if (preparationTimeout != null) preparationTimeout.cancel(false);
        preparationTimeout = null;
        awaitingReady.clear();
    }

    private synchronized void beginPreparedMatch(UUID matchId) {
        if (preparationTimeout == null || !matchManager.isInProgress()
                || !matchId.equals(matchManager.getMatchId())) return;
        cancelPreparation();
        startTurnTimer();
        broadcastSystemMessage("The investigation has started.");
    }
    // AUTHORITATIVE MATCH COMPLETION
    /**
     * Completes the authoritative match.
     * Execution is synchronized on the method's monitor.
     */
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
        if (achievementTracker != null && !matchManager.getMatchId().equals(completedPracticeMatch)) {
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
    /**
     * Handles the game over.
     * Execution is synchronized on the method's monitor.
     *
     * @param packet packet (<code>Packet</code>)
     * @param handler handler (<code>ServersClientHandler</code>)
     */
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
    /**
     * Returns the completed match.
     * Delegates to <code>matchManager.getCompletedResult</code>.
     *
     * @return the completed match
     */
    public Optional<NetworkMatchResult> getCompletedMatch() {
        return matchManager.getCompletedResult();
    }
    /**
     * Returns the administrative snapshot.
     * Execution is synchronized on the method's monitor.
     *
     * @return the administrative snapshot
     */
    synchronized Optional<LocalServerRegistry.ServerSnapshot> getAdministrativeSnapshot() {
        ServerSocket socket = serverSocket;
        if (!running || socket == null || socket.isClosed()) {
            return Optional.empty();
        }
        List<LocalServerRegistry.PlayerSnapshot> players = clients.values().stream().filter(ServersClientHandler::hasJoined).sorted(Comparator.comparingInt(ServersClientHandler::getPlayerID)).map(client -> new LocalServerRegistry.PlayerSnapshot(client.getPlayerID(), sanitizeAdministrativeName(client.getUserName()), isHost(client))).toList();
        return Optional.of(new LocalServerRegistry.ServerSnapshot(socket.getLocalPort(), clients.size(), players, matchManager.getState().name(), matchManager.getMatchId(), matchManager.getPlayerCount()));
    }
    /**
     * Returns the result of the completed packet for operation.
     *
     * @param result result (<code>NetworkMatchResult</code>)
     * @param sessionId session ID (<code>int</code>)
     * @return the resulting <code>GameOverPacket</code> value
     */
    private GameOverPacket completedPacketFor(NetworkMatchResult result, int sessionId) {
        NetworkAchievementResult evidence = result.getPlayer(sessionId).map(player -> completedAchievementResults.get(player.profileId())).filter(award -> award.matchId().equals(result.matchId())).orElse(null);
        return new GameOverPacket(result, evidence, result.matchId().equals(completedPracticeMatch), hostDetachedByAfk);
    }
    /**
     * Returns the result of the sanitize administrative name operation.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private static String sanitizeAdministrativeName(String name) {
        if (name == null || name.isBlank()) {
            return "Unknown player";
        }
        return name.replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]", "?");
    }
}
