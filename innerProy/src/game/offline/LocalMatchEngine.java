// En esta clase ha colaborado ChatGPT.
package game.offline;

import game.accusations.AccusationValidator;
import game.ai.core.*;
import game.ai.integration.DeustoBotAdapter;
import game.ai.knowledge.BotKnowledge.RefutationObservation;
import game.ai.model.*;
import game.cards.DeckManager;
import game.core.GameConfig;
import game.core.GameSetup;
import game.dice.Dice;
import game.dice.GameRandomizer;
import game.turns.RoundManager;
import game.turns.ServerMovementValidator;
import game.turns.TurnRules;
import model.*;
import java.awt.Point;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Local authority. Invoke from a worker, not the Swing event dispatch thread. */
// El motor concentra el estado de una partida local con participantes
// humanos y artificiales.
// Utiliza las mismas categorías de cartas y reglas de turno que el
// juego.
// Los resultados públicos se exponen mediante records para separar los
// datos de presentación de las referencias internas.
// Motor autónomo para partidas locales entre una persona y detectives artificiales.
// Centraliza el estado de la partida y valida las acciones antes de aplicarlas.
// La interfaz consume vistas públicas en lugar de acceder directamente a la solución.
public final class LocalMatchEngine implements AutoCloseable {
    /**
     * Enumerates the supported status.
     */
    public enum Status { /** Enumeration value for playing. */ PLAYING, /** Enumeration value for won. */ WON, /** Enumeration value for no winner. */ NO_WINNER, /** Enumeration value for closed. */ CLOSED }
    /**
     * Enumerates the supported event type.
     */
    public enum EventType { /** Enumeration value for started. */ STARTED, /** Enumeration value for dice. */ DICE, /** Enumeration value for moved. */ MOVED, /** Enumeration value for passage. */ PASSAGE, /** Enumeration value for suggested. */ SUGGESTED, /** Enumeration value for accused. */ ACCUSED, /** Enumeration value for turn ended. */ TURN_ENDED, /** Enumeration value for timeout. */ TIMEOUT, /** Enumeration value for closed. */ CLOSED }
    /**
     * Represents the data record for participant.
     * @param name name (<code>String</code>)
     * @param actor actor (<code>String</code>)
     * @param difficulty difficulty (<code>BotDifficulty</code>)
     */
    public record Participant(String name, String actor, BotDifficulty difficulty) {
        /**
         * Creates a new <code>Participant</code>.
         *
         * @param name name (<code>String</code>)
         * @param actor actor (<code>String</code>)
         * @param difficulty difficulty (<code>BotDifficulty</code>)
         */
        public Participant {
            name = Objects.requireNonNull(name).strip();
            actor = Objects.requireNonNull(actor).strip();
            if (name.isEmpty() || actor.isEmpty()) throw new IllegalArgumentException("Empty participant");
        }
        /**
         * Returns the result of the human operation.
         *
         * @return the result of the check
         */
        public boolean human() { return difficulty == null; }
    }
    /**
     * Represents the data record for public player.
     * @param id ID (<code>int</code>)
     * @param name name (<code>String</code>)
     * @param actor actor (<code>String</code>)
     * @param difficulty difficulty (<code>BotDifficulty</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param room room (<code>String</code>)
     * @param eliminated eliminated (<code>boolean</code>)
     * @param handSize hand size (<code>int</code>)
     */
    public record PublicPlayer(int id, String name, String actor, BotDifficulty difficulty,
                               int x, int y, String room, boolean eliminated, int handSize) {}
    /** Only the local human's private reveal can appear here. */
    public record Event(long revision, EventType type, int playerId, Integer firstDie, Integer secondDie,
                        Theory theory, List<Integer> passedPlayers, Integer refuterId,
                        CardRef privateReveal, Boolean correctAccusation) {
        /**
         * Creates a new <code>Event</code>.
         * Updates <code>passedPlayers</code>.
         *
         * @param revision revision (<code>long</code>)
         * @param type type (<code>EventType</code>)
         * @param playerId player ID (<code>int</code>)
         * @param firstDie first die (<code>Integer</code>)
         * @param secondDie second die (<code>Integer</code>)
         * @param theory theory (<code>Theory</code>)
         * @param passedPlayers passed players (<code>List&lt;Integer&gt;</code>)
         * @param refuterId refuter ID (<code>Integer</code>)
         * @param privateReveal private reveal (<code>CardRef</code>)
         * @param correctAccusation correct accusation (<code>Boolean</code>)
         */
        public Event { passedPlayers = List.copyOf(passedPlayers); }
    }
    /**
     * Represents the data record for public event.
     * @param event event (<code>Event</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param room room (<code>String</code>)
     * @param eliminated eliminated (<code>boolean</code>)
     */
    public record PublicEvent(Event event, int x, int y, String room, boolean eliminated) {}
    /**
     * Represents the data record for saved presentation.
     * @param secondsRemaining seconds remaining (<code>int</code>)
     * @param notes free text from the archive dialog
     * @param marks checked notebook entries keyed by card kind and name
     * @param investigator name entered in the notebook
     */
    public record SavedPresentation(int secondsRemaining, String notes, Set<CardRef> marks, String investigator) {
        public SavedPresentation(int secondsRemaining, String notes) {
            this(secondsRemaining, notes, Set.of(), "");
        }

        /**
         * Creates a new <code>SavedPresentation</code>.
         *
         * @param secondsRemaining seconds remaining (<code>int</code>)
         * @param notes notes (<code>String</code>)
         */
        public SavedPresentation {
            marks = Set.copyOf(marks);
            if (investigator == null || investigator.length() > 1024)
                throw new IllegalArgumentException("Investigator name must not exceed 1,024 characters.");
            if (secondsRemaining < 0 || secondsRemaining > 150)
                throw new IllegalArgumentException("Invalid remaining turn time.");
            if (notes == null || notes.length() > 16000)
                throw new IllegalArgumentException("Notes must not exceed 16,000 characters.");
        }
    }
    /** A private request to the human refuter, outside their normal turn. */
    public record RefutationChoice(long revision, int investigatorId, Theory theory, List<CardRef> eligibleCards) {
        /**
         * Creates a new <code>RefutationChoice</code>.
         * Updates <code>eligibleCards</code>.
         *
         * @param revision revision (<code>long</code>)
         * @param investigatorId investigator ID (<code>int</code>)
         * @param theory theory (<code>Theory</code>)
         * @param eligibleCards eligible cards (<code>List&lt;CardRef&gt;</code>)
         */
        public RefutationChoice { eligibleCards = List.copyOf(eligibleCards); }
    }
    /**
     * Represents the data record for pending refutation.
     * @param choice choice (<code>RefutationChoice</code>)
     * @param passedPlayers passed players (<code>List&lt;Integer&gt;</code>)
     */
    private record PendingRefutation(RefutationChoice choice, List<Integer> passedPlayers) {
        /**
         * Creates a new <code>PendingRefutation</code>.
         * Updates <code>passedPlayers</code>.
         *
         * @param choice choice (<code>RefutationChoice</code>)
         * @param passedPlayers passed players (<code>List&lt;Integer&gt;</code>)
         */
        private PendingRefutation { passedPlayers = List.copyOf(passedPlayers); }
    }
    /**
     * Represents the data record for view.
     * @param matchId match ID (<code>UUID</code>)
     * @param revision revision (<code>long</code>)
     * @param turn turn (<code>long</code>)
     * @param status status (<code>Status</code>)
     * @param currentPlayerId current player ID (<code>Integer</code>)
     * @param humanId human ID (<code>int</code>)
     * @param players players (<code>List&lt;PublicPlayer&gt;</code>)
     * @param ownCards own cards (<code>List&lt;CardRef&gt;</code>)
     * @param publicClues public clues (<code>List&lt;CardRef&gt;</code>)
     * @param humanActions human actions (<code>Optional&lt;BotSnapshot&gt;</code>)
     * @param winnerId winner ID (<code>OptionalInt</code>)
     * @param finalSolution final solution (<code>Optional&lt;Theory&gt;</code>)
     * @param lastEvent last event (<code>Event</code>)
     * @param history history (<code>List&lt;PublicEvent&gt;</code>)
     * @param refutationChoice refutation choice (<code>Optional&lt;RefutationChoice&gt;</code>)
     */
    public record View(UUID matchId, long revision, long turn, Status status, Integer currentPlayerId,
                       int humanId, List<PublicPlayer> players, List<CardRef> ownCards, List<CardRef> publicClues,
                       Optional<BotSnapshot> humanActions, OptionalInt winnerId, Optional<Theory> finalSolution,
                       Event lastEvent, List<PublicEvent> history, Optional<RefutationChoice> refutationChoice) {
        /**
         * Creates a new <code>View</code>.
         *
         * @param matchId match ID (<code>UUID</code>)
         * @param revision revision (<code>long</code>)
         * @param turn turn (<code>long</code>)
         * @param status status (<code>Status</code>)
         * @param currentPlayerId current player ID (<code>Integer</code>)
         * @param humanId human ID (<code>int</code>)
         * @param players players (<code>List&lt;PublicPlayer&gt;</code>)
         * @param ownCards own cards (<code>List&lt;CardRef&gt;</code>)
         * @param publicClues public clues (<code>List&lt;CardRef&gt;</code>)
         * @param humanActions human actions (<code>Optional&lt;BotSnapshot&gt;</code>)
         * @param winnerId winner ID (<code>OptionalInt</code>)
         * @param finalSolution final solution (<code>Optional&lt;Theory&gt;</code>)
         * @param lastEvent last event (<code>Event</code>)
         * @param history history (<code>List&lt;PublicEvent&gt;</code>)
         */
        public View(UUID matchId, long revision, long turn, Status status, Integer currentPlayerId,
                    int humanId, List<PublicPlayer> players, List<CardRef> ownCards, List<CardRef> publicClues,
                    Optional<BotSnapshot> humanActions, OptionalInt winnerId, Optional<Theory> finalSolution,
                    Event lastEvent, List<PublicEvent> history) {
            this(matchId, revision, turn, status, currentPlayerId, humanId, players, ownCards, publicClues,
                    humanActions, winnerId, finalSolution, lastEvent, history, Optional.empty());
        }
        /**
         * Creates a new <code>View</code>.
         *
         * @param matchId match ID (<code>UUID</code>)
         * @param revision revision (<code>long</code>)
         * @param turn turn (<code>long</code>)
         * @param status status (<code>Status</code>)
         * @param currentPlayerId current player ID (<code>Integer</code>)
         * @param humanId human ID (<code>int</code>)
         * @param players players (<code>List&lt;PublicPlayer&gt;</code>)
         * @param ownCards own cards (<code>List&lt;CardRef&gt;</code>)
         * @param publicClues public clues (<code>List&lt;CardRef&gt;</code>)
         * @param humanActions human actions (<code>Optional&lt;BotSnapshot&gt;</code>)
         * @param winnerId winner ID (<code>OptionalInt</code>)
         * @param finalSolution final solution (<code>Optional&lt;Theory&gt;</code>)
         * @param lastEvent last event (<code>Event</code>)
         * @param history history (<code>List&lt;PublicEvent&gt;</code>)
         * @param refutationChoice refutation choice (<code>Optional&lt;RefutationChoice&gt;</code>)
         */
        public View {
            players = List.copyOf(players); ownCards = List.copyOf(ownCards); publicClues = List.copyOf(publicClues); history = List.copyOf(history);
        }
        /**
         * Returns the result of the human turn operation.
         *
         * @return the result of the check
         */
        public boolean humanTurn() { return status == Status.PLAYING && Objects.equals(currentPlayerId, humanId); }
    }
    /**
     * Represents the data record for result.
     * @param accepted accepted (<code>boolean</code>)
     * @param message message (<code>String</code>)
     * @param view view (<code>View</code>)
     */
    public record Result(boolean accepted, String message, View view) {}

    /** Start positions stored as <code>int[][]</code>. */
    private static final int[][] START_POSITIONS = {{0,5},{22,5},{22,15},{0,16}};
    /**
     * Represents the data record for command.
     * @param player player (<code>int</code>)
     * @param action action (<code>BotAction</code>)
     * @param selectedRefutation selected refutation (<code>CardRef</code>)
     */
    private record Command(int player, BotAction action, CardRef selectedRefutation) {
        /**
         * Creates a new <code>Command</code>.
         *
         * @param player player (<code>int</code>)
         * @param action action (<code>BotAction</code>)
         */
        private Command(int player, BotAction action) { this(player, action, null); }
    } // null action is a timeout
    /** Save magic stored as <code>int</code>. */
    private static final int SAVE_MAGIC = 0x444D4F46, SAVE_VERSION = 3, MAX_COMMANDS = 10000;
    /** Seed stored as <code>long</code>. */
    private final long seed;
    // Cada comando del diario contiene el jugador y la acción aplicada; un
    // valor nulo representa una expiración.
    // El historial público se conserva por separado de la secuencia usada
    // para reproducir comandos.
    // El diario de comandos conserva las acciones aceptadas para poder reconstruir la partida.
    // El historial público tiene una finalidad distinta: exponer los acontecimientos a la interfaz.
    /** Journal stored as <code>List&lt;Command&gt;</code>. */
    private final List<Command> journal = new ArrayList<>();
    /** Public history stored as <code>List&lt;PublicEvent&gt;</code>. */
    private final List<PublicEvent> publicHistory = new ArrayList<>();
    /** Restored presentation stored as <code>SavedPresentation</code>. */
    private SavedPresentation restoredPresentation = new SavedPresentation(150, "");
    /** Match ID stored as <code>UUID</code>. */
    private final UUID matchId = UUID.randomUUID();
    /** Participants stored as <code>List&lt;Participant&gt;</code>. */
    private final List<Participant> participants;
    /** Players stored as <code>List&lt;Player&gt;</code>. */
    private final List<Player> players;
    /** Bots stored as <code>Map&lt;Integer, ArtificialDetective&gt;</code>. */
    private final Map<Integer, ArtificialDetective> bots = new HashMap<>();
    /** Controller stored as <code>BotController</code>. */
    private final BotController controller = new BotController(matchId);
    /** Movement stored as <code>ServerMovementValidator</code>. */
    private final ServerMovementValidator movement = new ServerMovementValidator();
    /** Rules stored as <code>TurnRules</code>. */
    private final TurnRules rules = new TurnRules();
    /** Accusation stored as <code>AccusationValidator</code>. */
    private final AccusationValidator accusation = new AccusationValidator();
    /** Rounds stored as <code>RoundManager</code>. */
    private final RoundManager rounds;
    /** Dice stored as <code>Dice</code>. */
    private final Dice dice;
    /** Catalogue stored as <code>CardCatalogue</code>. */
    private final CardCatalogue catalogue;
    /** Cards stored as <code>Map&lt;CardRef, Card&gt;</code>. */
    private final Map<CardRef, Card> cards = new LinkedHashMap<>();
    /** Solution stored as <code>List&lt;Card&gt;</code>. */
    private final List<Card> solution;
    /** Solution theory stored as <code>Theory</code>. */
    private final Theory solutionTheory;
    /** Clues stored as <code>List&lt;CardRef&gt;</code>. */
    private final List<CardRef> clues;
    /** Human cards stored as <code>List&lt;CardRef&gt;</code>. */
    private final List<CardRef> humanCards;
    /** Human ID stored as <code>int</code>. */
    private final int humanId;
    /** Status stored as <code>Status</code>. */
    private Status status = Status.PLAYING;
    /** Winner stored as <code>Integer</code>. */
    private Integer winner;
    /** Revision stored as <code>long</code>. */
    private long revision;
    /** Turn stored as <code>long</code>. */
    private long turn = 1;
    /** Remaining moves stored as <code>int</code>. */
    private int remainingMoves;
    /** Last event stored as <code>Event</code>. */
    private Event lastEvent;
    /** Cached snapshot stored as <code>BotSnapshot</code>. */
    private BotSnapshot cachedSnapshot;
    /** Pending refutation stored as <code>PendingRefutation</code>. */
    private PendingRefutation pendingRefutation;

    /** Stable across reloading a saved case; not used by the game protocol. */
    // El identificador estadístico se deriva de la semilla y de los
    // participantes, no del identificador aleatorio de la sesión.
    // Esto permite reconocer una partida local reproducida a partir de la
    // misma configuración.
    // La identidad estadística se deriva de la semilla y los participantes de la partida.
    // No depende del identificador aleatorio de la instancia del motor.
    public UUID statisticsId() {
        return UUID.nameUUIDFromBytes(("deusto-offline-v1:" + seed + ":" + participants)
                .getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Creates a new <code>LocalMatchEngine</code>.
     *
     * @param participants participants (<code>List&lt;Participant&gt;</code>)
     */
    public LocalMatchEngine(List<Participant> participants) { this(participants, new Random().nextLong()); }
    // La inicialización comprueba el número de jugadores y que las fichas
    // no se repitan.
    // El catálogo relaciona las referencias del modelo artificial con las
    // cartas del juego.
    // El reparto utiliza un orden aleatorio reproducible con la semilla.
    // La variante con semilla explícita permite reproducir las condiciones iniciales de la partida.
    // Es especialmente útil cuando se recupera una sesión o se comparan pruebas del motor.
    /**
     * Creates a new <code>LocalMatchEngine</code>.
     *
     * @param participants participants (<code>List&lt;Participant&gt;</code>)
     * @param seed seed (<code>long</code>)
     */
    public LocalMatchEngine(List<Participant> participants, long seed) {
        this.seed = seed;
        this.participants = List.copyOf(participants);
        int count = this.participants.size();
        if (count < GameConfig.MIN_PLAYERS || count > START_POSITIONS.length ||
                this.participants.stream().filter(Participant::human).count() != 1)
            throw new IllegalArgumentException("Require one human and one to three bots");
        List<Actor> actors = GameSetup.createActors();
        List<Weapon> weapons = GameSetup.createWeapons();
        List<Room> rooms = GameSetup.createRoomCards();
        List<Card> all = new ArrayList<>();
        all.addAll(actors); all.addAll(weapons); all.addAll(rooms);
        for (Card card : all) cards.put(DeustoBotAdapter.card(card), card);
        catalogue = new CardCatalogue(all.stream().map(DeustoBotAdapter::card).toList());
        if (count * GameConfig.CARDS_PER_PLAYER > all.size() - 3) throw new IllegalArgumentException("Insufficient cards");
        List<Player> roster = new ArrayList<>();
        Set<String> selected = new HashSet<>();
        int human = -1;
        for (int i = 0; i < count; i++) {
            Participant spec = this.participants.get(i);
            Actor actor = actors.stream().filter(a -> a.getName().equals(spec.actor())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Unknown actor: " + spec.actor()));
            if (!selected.add(actor.getName())) throw new IllegalArgumentException("Repeated actor");
            Player player = new Player(actor, new ArrayList<>(), i, spec.name());
            player.setPlayerID(i); // Player constructor currently ignores the supplied ID.
            player.getPiece().setPosition(START_POSITIONS[i][0], START_POSITIONS[i][1]);
            roster.add(player);
            if (spec.human()) human = i;
        }
        players = List.copyOf(roster);
        humanId = human;
        GameRandomizer randomizer = new GameRandomizer(seed);
        solution = List.of(randomizer.selectRandom(rooms), randomizer.selectRandom(actors), randomizer.selectRandom(weapons));
        solutionTheory = new Theory(DeustoBotAdapter.card(solution.get(1)), DeustoBotAdapter.card(solution.get(2)), DeustoBotAdapter.card(solution.get(0)));
        if (!accusation.isValidSolution(solution)) throw new IllegalStateException("Invalid solution");
        all.removeAll(solution);
        // DeckManager owns dealing; use a seeded shuffle before handing it the deck for repeatable tests.
        Collections.shuffle(all, new Random(seed ^ 0x9E3779B97F4A7C15L));
        DeckManager deck = new DeckManager(all);
        deck.dealCards(players);
        List<Card> publicCards = deck.getRemainingCards();
        clues = refs(publicCards);
        humanCards = refs(players.get(humanId).getCards());
        Map<Integer, Integer> sizes = new LinkedHashMap<>();
        players.forEach(p -> sizes.put(p.getPlayerID(), p.getCards().size()));
        Random botSeeds = new Random(seed ^ 0xD1B54A32D192ED03L);
        for (Player p : players) if (p.getPlayerID() != humanId) {
            ArtificialDetective bot = new ArtificialDetective(matchId, p.getPlayerID(),
                    this.participants.get(p.getPlayerID()).difficulty(), catalogue, refs(p.getCards()), clues,
                    botSeeds.nextLong(), sizes);
            bots.put(p.getPlayerID(), bot); controller.register(bot);
        }
        dice = new Dice(randomizer);
        rounds = new RoundManager(players);
        rounds.startTurns();
        rules.beginTurn(movement.getRoomName(rounds.getCurrentPlayer()));
        lastEvent = event(EventType.STARTED, -1, null, null, null, List.of(), null, null, null);
        recordPublicEvent();
    }
    /**
     * Returns the result of the refs operation.
     *
     * @param cards cards (<code>Collection&lt;Card&gt;</code>)
     * @return the resulting <code>List&lt;CardRef&gt;</code> value
     */
    private static List<CardRef> refs(Collection<Card> cards) { return cards.stream().map(DeustoBotAdapter::card).toList(); }
    /**
     * Returns the result of the view operation.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>View</code> value
     */
    public synchronized View view() {
        Player current = status == Status.PLAYING ? rounds.getCurrentPlayer() : null;
        List<PublicPlayer> publicPlayers = players.stream().map(p -> {
            int id = p.getPlayerID(); Participant spec = participants.get(id);
            return new PublicPlayer(id, p.getName(), spec.actor(), spec.difficulty(), p.getPiece().getX(),
                    p.getPiece().getY(), movement.getRoomName(p), p.isEliminated(), p.getCards().size());
        }).toList();
        return new View(matchId, revision, turn, status, current == null ? null : current.getPlayerID(), humanId,
                publicPlayers, humanCards, clues, pendingRefutation == null && current != null && current.getPlayerID() == humanId
                ? Optional.of(snapshot()) : Optional.empty(), winner == null ? OptionalInt.empty() : OptionalInt.of(winner),
                status == Status.WON || status == Status.NO_WINNER ? Optional.of(solutionTheory) : Optional.empty(), lastEvent, publicHistory,
                pendingRefutation == null ? Optional.empty() : Optional.of(pendingRefutation.choice()));
    }
    // La instantánea reúne las acciones permitidas del jugador actual y se
    // reutiliza mientras no sea invalidada.
    // El motor conserva las manos y la solución en sus estructuras
    // internas.
    // La instantánea describe las acciones legales que puede ejecutar el participante activo.
    // Se reutiliza la versión almacenada mientras exista una instantánea válida.
    /**
     * Returns the result of the snapshot operation.
     *
     * @return the resulting <code>BotSnapshot</code> value
     */
    private BotSnapshot snapshot() {
        if (cachedSnapshot == null) {
            Player p = rounds.getCurrentPlayer();
            cachedSnapshot = DeustoBotAdapter.snapshot(matchId, revision, p, p, players, rules, movement, remainingMoves)
                    .withRefutationOrder(eligible(p).stream().map(Player::getPlayerID).toList());
        }
        return cachedSnapshot;
    }
    /**
     * Returns the result of the eligible operation.
     *
     * @param investigator investigator (<code>Player</code>)
     * @return the resulting <code>List&lt;Player&gt;</code> value
     */
    private List<Player> eligible(Player investigator) {
        List<Player> eligible = new ArrayList<>();
        int index = players.indexOf(investigator);
        // Se excluye al investigador del recorrido de posibles refutadores.
        // La búsqueda visita a los demás en orden circular a partir de la
        // posición del jugador actual.
        // La refutación comienza por el participante siguiente al investigador.
        // El recorrido circular conserva el orden de respuesta y omite a los jugadores eliminados.
        for (int offset = 1; offset < players.size(); offset++) {
            Player p = players.get((index + offset) % players.size());
            if (!p.isEliminated()) eligible.add(p);
        }
        return eligible;
    }
    // El estado de partida debe seguir siendo PLAYING.
    // La coincidencia del identificador humano se comprueba antes de
    // llamar a apply, de modo que no pueda actuar por otro participante.
    // La interfaz debe indicar la revisión desde la que se originó la acción.
    // Si el estado ha cambiado o es el turno de un bot, se rechaza la petición sin ejecutarla.
    /**
     * Returns the result of the submit human operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param expectedRevision expected revision (<code>long</code>)
     * @param action action (<code>BotAction</code>)
     * @return the resulting <code>Result</code> value
     */
    public synchronized Result submitHuman(long expectedRevision, BotAction action) {
        if (pendingRefutation != null) return reject("Resolve the pending refutation first");
        if (status != Status.PLAYING || revision != expectedRevision) return reject("Match ended or stale revision");
        if (rounds.getCurrentPlayer().getPlayerID() != humanId) return reject("Not the human turn");
        return apply(action);
    }
    /** Performs exactly one AI action. Schedule another step only if a bot is still active. */
    // La operación comprueba que el jugador actual tenga un detective
    // registrado.
    // Una interrupción permite abandonar el cálculo antes o después de
    // obtener la decisión.
    // La decisión de un bot se obtiene y valida dentro de la operación sincronizada.
    // Se comprueban tanto la revisión de la partida como los permisos del turno actual.
    public synchronized Result stepBot(long expectedRevision) {
        if (pendingRefutation != null) return reject("Resolve the pending refutation first");
        if (status != Status.PLAYING || revision != expectedRevision) return reject("Match ended or stale revision");
        Player p = rounds.getCurrentPlayer();
        if (!bots.containsKey(p.getPlayerID())) return reject("Waiting for human");
        if (Thread.currentThread().isInterrupted()) return reject("Bot step interrupted");
        BotSnapshot current = snapshot();
        var decision = bots.get(p.getPlayerID()).decideDeterministic(current);
        if (Thread.currentThread().isInterrupted()) return reject("Bot step interrupted");
        if (decision.isEmpty() || !decision.get().matches(current, catalogue)) return reject("No legal bot decision");
        return apply(decision.get().action());
    }
    /** External timer calls this with its turn token. No AFK tracking or wall-clock timer here. */
    // El número de turno permanece asociado a su temporizador aunque se
    // ejecuten varias acciones dentro de él.
    // Si las reglas exigen una acusación, la expiración elimina al
    // participante.
    // La expiración se vincula al número del turno y no a una revisión de acción.
    // Un temporizador antiguo no debe provocar la finalización del turno siguiente.
    public synchronized Result expireTurn(long expectedTurn) {
        if (status != Status.PLAYING || turn != expectedTurn) return reject("Stale or ended turn");
        // Resolve evidence first; the presentation can then expire this same turn.
        if (pendingRefutation != null) return resolveRefutationAutomatically(pendingRefutation.choice().revision());
        Player p = rounds.getCurrentPlayer();
        if (rules.shouldEliminateOnTimeout()) p.eliminate();
        advanceTurn();
        Result result = accept(EventType.TIMEOUT, p.getPlayerID(), null, null, null, List.of(), null, null, null);
        journal.add(new Command(p.getPlayerID(), null));
        return result;
    }
    /**
     * Applies the value or state handled by this method.
     * Delegates to <code>apply</code>.
     *
     * @param action action (<code>BotAction</code>)
     * @return the resulting <code>Result</code> value
     */
    private Result apply(BotAction action) { return apply(action, null, false); }

    /**
     * Applies the value or state handled by this method.
     *
     * @param action action (<code>BotAction</code>)
     * @param replayChoice replay choice (<code>CardRef</code>)
     * @param replaying replaying (<code>boolean</code>)
     * @return the resulting <code>Result</code> value
     */
    private Result apply(BotAction action, CardRef replayChoice, boolean replaying) {
        if (pendingRefutation != null) return reject("Resolve the pending refutation first");
        int id = rounds.getCurrentPlayer().getPlayerID();
        Result result = applyInternal(action, replayChoice, replaying);
        // La aceptación se decide mediante el resultado de applyInternal.
        // El identificador del jugador se recoge antes de ejecutar la acción,
        // pues esta podría cambiar el turno.
        // El diario solo conserva acciones que han superado la validación del motor.
        // Las peticiones rechazadas no deben cambiar la secuencia de reproducción.
        // An unresolved suggestion is journaled only when its private answer is accepted.
        if (result.accepted() && pendingRefutation == null) journal.add(new Command(id, action, replayChoice));
        return result;
    }
    /**
     * Applies the internal.
     *
     * @param action action (<code>BotAction</code>)
     * @param replayChoice replay choice (<code>CardRef</code>)
     * @param replaying replaying (<code>boolean</code>)
     * @return the resulting <code>Result</code> value
     */
    private Result applyInternal(BotAction action, CardRef replayChoice, boolean replaying) {
        // La tirada, los movimientos y los pasadizos pasan después por sus
        // propias comprobaciones de TurnRules.
        // Una acción admitida genera el evento correspondiente del motor.
        // Todas las acciones pasan por una comprobación común antes de entrar en su lógica específica.
        // Esto evita que la interfaz humana y la estrategia artificial dispongan de reglas diferentes.
        if (!snapshot().allows(action, catalogue)) return reject("Illegal action for current turn");
        Player p = rounds.getCurrentPlayer();
        int id = p.getPlayerID();
        switch (action.type()) {
            case ROLL_DICE -> {
                if (!rules.registerDiceRoll()) return reject("Dice already rolled");
                remainingMoves = dice.roll();
                return accept(EventType.DICE, id, dice.getFirstDie(), dice.getSecondDie(), null, List.of(), null, null, null);
            }
            case MOVE -> {
                MoveOption move = action.move();
                int distance = movement.shortestDistance(p, players, move.x(), move.y(), remainingMoves);
                if (distance <= 0) return reject("Invalid destination");
                String previous = movement.getRoomName(p);
                var raw = movement.getRoomAt(new Point(move.x(), move.y()));
                String room = raw == null ? null : raw.name();
                if (!rules.registerMovement(room, previous != null)) return reject("Movement unavailable");
                p.getPiece().setPosition(move.x(), move.y()); remainingMoves = 0;
                observeEntry(id, room);
                return accept(EventType.MOVED, id, null, null, null, List.of(), null, null, null);
            }
            case USE_SECRET_PASSAGE -> {
                Point destination = movement.getSecretPassageDestination(p, players);
                String room = rules.getSecretPassageDestination();
                if (destination == null || !rules.registerSecretPassage(room)) return reject("Passage unavailable");
                p.getPiece().setPosition(destination.x, destination.y); remainingMoves = 0;
                observeEntry(id, room);
                return accept(EventType.PASSAGE, id, null, null, null, List.of(), null, null, null);
            }
            case SUGGEST -> {
                Theory theory = action.theory();
                List<Integer> passed = new ArrayList<>();
                Integer refuter = null;
                List<CardRef> matching = List.of();
                for (Player opponent : eligible(p)) {
                    matching = refs(opponent.getCards()).stream().filter(theory.cards()::contains).toList();
                    if (!matching.isEmpty()) { refuter = opponent.getPlayerID(); break; }
                    passed.add(opponent.getPlayerID());
                }
                boolean humanChoice = Objects.equals(refuter, humanId) && !matching.isEmpty() && !bots.containsKey(humanId);
                if (replayChoice != null && (!replaying || !humanChoice || !matching.contains(replayChoice)))
                    return reject("Invalid saved refutation");
                if (!rules.registerSuggestion(theory.room().name())) return reject("Suggestion unavailable");
                if (humanChoice && matching.size() > 1 && !replaying) {
                    pendingRefutation = new PendingRefutation(new RefutationChoice(revision, id, theory, matching), passed);
                    cachedSnapshot = null;
                    // No evidence is published and no new history event exists until one card is chosen.
                    return new Result(true, "Waiting for private refutation", view());
                }
                CardRef revealed = replayChoice != null ? replayChoice : matching.isEmpty() ? null : matching.getFirst();
                return publishSuggestion(id, theory, passed, refuter, revealed);
            }
            case ACCUSE -> {
                Theory theory = action.theory();
                boolean correct = accusation.isCorrectAccusation(cards.get(theory.room()), cards.get(theory.actor()), cards.get(theory.weapon()), solution);
                if (correct) { winner = id; finish(Status.WON); }
                else { p.eliminate(); advanceTurn(); }
                return accept(EventType.ACCUSED, id, null, null, theory, List.of(), null, null, correct);
            }
            case END_TURN -> {
                advanceTurn();
                return accept(EventType.TURN_ENDED, id, null, null, null, List.of(), null, null, null);
            }
        }
        throw new IllegalStateException("Unknown action");
    }
    /** Accept exactly one card from the current human's private eligible list. */
    public synchronized Result selectRefutationCard(long expectedRevision, CardRef card) {
        if (status != Status.PLAYING || pendingRefutation == null || revision != expectedRevision
                || pendingRefutation.choice().revision() != expectedRevision)
            return reject("No current refutation request");
        RefutationChoice choice = pendingRefutation.choice();
        Player current = rounds.getCurrentPlayer();
        Player human = players.get(humanId);
        if (current == null || current.getPlayerID() != choice.investigatorId() || human.isEliminated()
                || card == null || !choice.eligibleCards().contains(card) || !refs(human.getCards()).contains(card))
            return reject("Choose a matching card from your hand");
        PendingRefutation pending = pendingRefutation;
        pendingRefutation = null;
        Result result = publishSuggestion(choice.investigatorId(), choice.theory(), pending.passedPlayers(), humanId, card);
        journal.add(new Command(choice.investigatorId(), BotAction.suggest(choice.theory()), card));
        return result;
    }

    /**
     * Resolves the refutation automatically.
     * Execution is synchronized on the method's monitor.
     *
     * @param expectedRevision expected revision (<code>long</code>)
     * @return the resulting <code>Result</code> value
     */
    public synchronized Result resolveRefutationAutomatically(long expectedRevision) {
        if (pendingRefutation == null || pendingRefutation.choice().revision() != expectedRevision)
            return reject("No current refutation request");
        return selectRefutationCard(expectedRevision, pendingRefutation.choice().eligibleCards().getFirst());
    }

    /**
     * Returns the result of the publish suggestion operation.
     *
     * @param investigator investigator (<code>int</code>)
     * @param theory theory (<code>Theory</code>)
     * @param passed passed (<code>List&lt;Integer&gt;</code>)
     * @param refuter refuter (<code>Integer</code>)
     * @param revealed revealed (<code>CardRef</code>)
     * @return the resulting <code>Result</code> value
     */
    private Result publishSuggestion(int investigator, Theory theory, List<Integer> passed, Integer refuter, CardRef revealed) {
        // Each bot receives only the evidence it is entitled to know; the human view stays private as before.
        controller.publishEvidence(matchId, new RefutationObservation(revision + 1, investigator, theory, passed, refuter, revealed));
        return accept(EventType.SUGGESTED, investigator, null, null, theory, passed, refuter,
                investigator == humanId ? revealed : null, null);
    }

    /**
     * Performs the observe entry operation.
     *
     * @param id ID (<code>int</code>)
     * @param room room (<code>String</code>)
     */
    private void observeEntry(int id, String room) {
        ArtificialDetective bot = bots.get(id);
        if (bot != null && rules.hasEnteredRoom() && room != null) bot.observeRoomEntry(room);
    }
    /**
     * Performs the advance turn operation.
     */
    private void advanceTurn() {
        remainingMoves = 0;
        rounds.nextTurn();
        if (rounds.getCurrentPlayer() == null) { finish(Status.NO_WINNER); return; }
        turn++;
        rules.beginTurn(movement.getRoomName(rounds.getCurrentPlayer()));
    }
    /**
     * Finishes the value or state handled by this method.
     *
     * @param terminal terminal (<code>Status</code>)
     */
    private void finish(Status terminal) { pendingRefutation = null; status = terminal; rounds.stopTurns(); controller.close(); bots.clear(); }
    /**
     * Returns the result of the event operation.
     *
     * @param type type (<code>EventType</code>)
     * @param id ID (<code>int</code>)
     * @param first first (<code>Integer</code>)
     * @param second second (<code>Integer</code>)
     * @param theory theory (<code>Theory</code>)
     * @param passed passed (<code>List&lt;Integer&gt;</code>)
     * @param refuter refuter (<code>Integer</code>)
     * @param reveal reveal (<code>CardRef</code>)
     * @param correct correct (<code>Boolean</code>)
     * @return the resulting <code>Event</code> value
     */
    private Event event(EventType type, int id, Integer first, Integer second, Theory theory, List<Integer> passed,
                        Integer refuter, CardRef reveal, Boolean correct) {
        return new Event(revision, type, id, first, second, theory, passed, refuter, reveal, correct);
    }
    /**
     * Returns the result of the accept operation.
     *
     * @param type type (<code>EventType</code>)
     * @param id ID (<code>int</code>)
     * @param first first (<code>Integer</code>)
     * @param second second (<code>Integer</code>)
     * @param theory theory (<code>Theory</code>)
     * @param passed passed (<code>List&lt;Integer&gt;</code>)
     * @param refuter refuter (<code>Integer</code>)
     * @param reveal reveal (<code>CardRef</code>)
     * @param correct correct (<code>Boolean</code>)
     * @return the resulting <code>Result</code> value
     */
    private Result accept(EventType type, int id, Integer first, Integer second, Theory theory, List<Integer> passed,
                          Integer refuter, CardRef reveal, Boolean correct) {
        revision++; cachedSnapshot = null;
        lastEvent = event(type, id, first, second, theory, passed, refuter, reveal, correct);
        recordPublicEvent();
        return new Result(true, "OK", view());
    }
    /**
     * Records the public event.
     */
    private void recordPublicEvent() {
        Player p = lastEvent.playerId() < 0 ? null : players.get(lastEvent.playerId());
        publicHistory.add(new PublicEvent(lastEvent, p == null ? -1 : p.getPiece().getX(), p == null ? -1 : p.getPiece().getY(),
                p == null ? null : movement.getRoomName(p), p != null && p.isEliminated()));
    }
    /**
     * Returns the result of the restored presentation operation.
     * Reads <code>restoredPresentation</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>SavedPresentation</code> value
     */
    public synchronized SavedPresentation restoredPresentation() { return restoredPresentation; }
    /**
     * Returns the result of the reject operation.
     *
     * @param message message (<code>String</code>)
     * @return the resulting <code>Result</code> value
     */
    private Result reject(String message) { return new Result(false, message, view()); }
    /** Versioned local save; no Java object deserialization. The seed contains the hidden deal. */
    public synchronized void save(Path target) throws IOException { save(target, new SavedPresentation(150, "")); }
    /**
     * Saves the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @param target target (<code>Path</code>)
     * @param presentation presentation (<code>SavedPresentation</code>)
     * @throws IOException if an input or output operation fails
     */
    public synchronized void save(Path target, SavedPresentation presentation) throws IOException {
        Objects.requireNonNull(presentation);
        if (status != Status.PLAYING) throw new IOException("Only ongoing matches can be saved");
        if (pendingRefutation != null) throw new IOException("Resolve the pending refutation before saving");
        if (!cards.keySet().containsAll(presentation.marks())) throw new IOException("Unknown notebook card");
        if (journal.size() > MAX_COMMANDS) throw new IOException("Save exceeds journal limit");
        target = target.toAbsolutePath();
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), "dm-save-", ".tmp");
        try {
            try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
                out.writeInt(SAVE_MAGIC); out.writeInt(SAVE_VERSION); out.writeLong(seed);
                out.writeInt(participants.size());
                for (Participant p : participants) {
                    out.writeUTF(p.name()); out.writeUTF(p.actor()); out.writeUTF(p.human() ? "HUMAN" : p.difficulty().name());
                }
                out.writeInt(journal.size());
                for (Command command : journal) writeCommand(out, command);
                out.writeUTF(fingerprint(SAVE_VERSION));
                out.writeInt(presentation.secondsRemaining()); out.writeUTF(presentation.notes());
                out.writeUTF(presentation.investigator());
                out.writeInt(presentation.marks().size());
                for (CardRef card : cards.keySet()) {
                    if (presentation.marks().contains(card)) {
                        out.writeUTF(card.kind().name());
                        out.writeUTF(card.name());
                    }
                }
            }
            try { Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }
    /**
     * Loads the value or state handled by this method.
     *
     * @param path path (<code>Path</code>)
     * @return the resulting <code>LocalMatchEngine</code> value
     * @throws IOException if an input or output operation fails
     */
    public static LocalMatchEngine load(Path path) throws IOException {
        if (Files.size(path) > 4_000_000) throw new IOException("Save exceeds size limit");
        LocalMatchEngine match = null;
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
            if (in.readInt() != SAVE_MAGIC) throw new IOException("Unsupported save format");
            int version = in.readInt();
            if (version < 1 || version > SAVE_VERSION) throw new IOException("Unsupported save format");
            long seed = in.readLong(); int count = in.readInt();
            if (count < 2 || count > 4) throw new IOException("Invalid roster size");
            List<Participant> roster = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                String name = in.readUTF(), actor = in.readUTF(), difficulty = in.readUTF();
                roster.add(new Participant(name, actor, "HUMAN".equals(difficulty) ? null : BotDifficulty.valueOf(difficulty)));
            }
            int steps = in.readInt();
            if (steps < 0 || steps > MAX_COMMANDS) throw new IOException("Invalid journal length");
            match = new LocalMatchEngine(roster, seed);
            for (int i = 0; i < steps; i++) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Load interrupted");
                Command command = readCommand(in, version);
                if (match.status != Status.PLAYING || match.rounds.getCurrentPlayer().getPlayerID() != command.player())
                    throw new IOException("Invalid replay turn at action " + i);
                Result result = command.action() == null ? match.expireTurn(match.turn) : match.apply(command.action(), command.selectedRefutation(), true);
                if (!result.accepted()) throw new IOException("Invalid replay action " + i + ": " + result.message());
            }
            if (match.status != Status.PLAYING || !match.fingerprint(version).equals(in.readUTF()))
                throw new IOException("Save is corrupt or incompatible with current rules");
            int remaining = in.readInt();
            String notes = in.readUTF();
            String investigator = version >= 3 ? in.readUTF() : "";
            int markCount = version >= 3 ? in.readInt() : 0;
            if (markCount < 0 || markCount > match.cards.size()) throw new IOException("Invalid notebook size");
            Set<CardRef> marks = new HashSet<>();
            for (int i = 0; i < markCount; i++) {
                CardRef card = new CardRef(CardKind.valueOf(in.readUTF()), in.readUTF());
                if (!match.cards.containsKey(card) || !marks.add(card)) throw new IOException("Invalid notebook entry");
            }
            match.restoredPresentation = new SavedPresentation(remaining, notes, marks, investigator);
            if (in.read() != -1) throw new IOException("Unexpected trailing save data");
            return match;
        } catch (IOException | RuntimeException ex) {
            if (match != null) match.close();
            if (ex instanceof IOException io) throw io;
            throw new IOException("Invalid offline save", ex);
        }
    }
    /**
     * Writes the command.
     *
     * @param out out (<code>DataOutputStream</code>)
     * @param command command (<code>Command</code>)
     * @throws IOException if an input or output operation fails
     */
    private static void writeCommand(DataOutputStream out, Command command) throws IOException {
        out.writeInt(command.player()); BotAction action = command.action();
        out.writeUTF(action == null ? "TIMEOUT" : action.type().name());
        if (action == null) return;
        if (action.move() != null) {
            MoveOption m = action.move(); out.writeInt(m.x()); out.writeInt(m.y()); out.writeInt(m.distance());
            out.writeBoolean(m.roomName() != null); if (m.roomName() != null) out.writeUTF(m.roomName()); out.writeBoolean(m.accusationRoom());
        }
        if (action.theory() != null) for (CardRef c : action.theory().cards()) out.writeUTF(c.name());
        if (action.type() == BotAction.Type.SUGGEST) {
            CardRef selected = command.selectedRefutation();
            out.writeBoolean(selected != null);
            if (selected != null) { out.writeUTF(selected.kind().name()); out.writeUTF(selected.name()); }
        }
    }
    /**
     * Reads the command.
     *
     * @param in in (<code>DataInputStream</code>)
     * @param version version (<code>int</code>)
     * @return the resulting <code>Command</code> value
     * @throws IOException if an input or output operation fails
     */
    private static Command readCommand(DataInputStream in, int version) throws IOException {
        int player = in.readInt(); String type = in.readUTF();
        if ("TIMEOUT".equals(type)) return new Command(player, null);
        BotAction action = switch (BotAction.Type.valueOf(type)) {
            case ROLL_DICE -> BotAction.roll(); case END_TURN -> BotAction.end(); case USE_SECRET_PASSAGE -> BotAction.passage();
            case MOVE -> BotAction.move(new MoveOption(in.readInt(), in.readInt(), in.readInt(), in.readBoolean() ? in.readUTF() : null, in.readBoolean()));
            case SUGGEST, ACCUSE -> {
                Theory t = new Theory(new CardRef(CardKind.ACTOR, in.readUTF()), new CardRef(CardKind.WEAPON, in.readUTF()), new CardRef(CardKind.ROOM, in.readUTF()));
                yield type.equals("SUGGEST") ? BotAction.suggest(t) : BotAction.accuse(t);
            }
        };
        CardRef selected = null;
        if (version >= 2 && action.type() == BotAction.Type.SUGGEST && in.readBoolean())
            selected = new CardRef(CardKind.valueOf(in.readUTF()), in.readUTF());
        return new Command(player, action, selected);
    }
    /**
     * Returns the result of the fingerprint operation.
     *
     * @param version version (<code>int</code>)
     * @return the resulting <code>String</code> value
     */
    private String fingerprint(int version) {
        View v = view();
        String data = v.revision()+"|"+v.turn()+"|"+v.status()+"|"+v.currentPlayerId()+"|"+v.players()+"|"+v.ownCards()+"|"+v.publicClues()+"|"+v.lastEvent()+"|"+remainingMoves+"|"+rules.hasRolledDice()+"|"+rules.hasCompletedMovement()+"|"+rules.hasMadeSuggestion()+"|"+rules.hasUsedSecretPassage()+"|"+publicHistory;
        if (version >= 2) data += "|" + journal;
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
    /**
     * Represents the data record for simulation.
     * @param status status (<code>Status</code>)
     * @param winnerId winner ID (<code>Integer</code>)
     * @param turns turns (<code>long</code>)
     * @param actions actions (<code>int</code>)
     * @param suggestions suggestions (<code>int</code>)
     * @param accusations accusations (<code>int</code>)
     * @param refutations refutations (<code>int</code>)
     */
    public record Simulation(Status status, Integer winnerId, long turns, int actions, int suggestions, int accusations, int refutations) {}
    /** Laboratory-only session: the human seat is controlled by a bot with exactly its own private evidence. */
    public static Simulation simulate(List<Participant> roster, BotDifficulty humanDifficulty, long seed, int actionLimit) {
        if (actionLimit < 1 || actionLimit > 10000) throw new IllegalArgumentException("Invalid action limit");
        try (LocalMatchEngine match = new LocalMatchEngine(roster, seed)) {
            Map<Integer,Integer> sizes = new LinkedHashMap<>();
            match.players.forEach(p -> sizes.put(p.getPlayerID(), p.getCards().size()));
            var surrogate = new ArtificialDetective(match.matchId, match.humanId, Objects.requireNonNull(humanDifficulty), match.catalogue,
                    match.humanCards, match.clues, seed ^ 0xCA5E1234L, sizes);
            match.bots.put(match.humanId, surrogate); match.controller.register(surrogate);
            int actions = 0, suggestions = 0, accusations = 0, refutations = 0;
            while (match.status == Status.PLAYING && actions < actionLimit && !Thread.currentThread().isInterrupted()) {
                Result result = match.stepBot(match.revision);
                if (!result.accepted()) {
                    if (Thread.currentThread().isInterrupted()) break;
                    throw new IllegalStateException("Lab bot rejected: " + result.message());
                }
                actions++; Event event = result.view().lastEvent();
                if (event.type() == EventType.SUGGESTED) { suggestions++; if (event.refuterId() != null) refutations++; }
                if (event.type() == EventType.ACCUSED) accusations++;
            }
            return new Simulation(match.status, match.winner, match.turn, actions, suggestions, accusations, refutations);
        }
    }
    /**
     * Closes the resources managed by this object.
     * Execution is synchronized on the method's monitor.
     */
    @Override public synchronized void close() {
        if (status == Status.CLOSED) return;
        finish(Status.CLOSED); winner = null; remainingMoves = 0;
        revision++; cachedSnapshot = null;
        lastEvent = event(EventType.CLOSED, -1, null, null, null, List.of(), null, null, null);
        recordPublicEvent();
    }
}
