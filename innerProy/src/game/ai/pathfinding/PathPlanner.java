package game.ai.pathfinding;

import game.ai.knowledge.BotKnowledge;
import game.ai.model.*;
import java.util.*;
import java.util.random.RandomGenerator;

/** Static board geometry for planning future turns. Immediate moves remain authoritative. */
public final class PathPlanner {
    /**
     * Represents the data record for cell.
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    public record Cell(int x, int y) {}
    /**
     * Represents the data record for room geometry.
     * @param name name (<code>String</code>)
     * @param walls walls (<code>Set&lt;Cell&gt;</code>)
     * @param entrances entrances (<code>Set&lt;Cell&gt;</code>)
     * @param positions positions (<code>Set&lt;Cell&gt;</code>)
     * @param accusation accusation (<code>boolean</code>)
     */
    public record RoomGeometry(String name, Set<Cell> walls, Set<Cell> entrances, Set<Cell> positions, boolean accusation) {
        /**
         * Creates a new <code>RoomGeometry</code>.
         *
         * @param name name (<code>String</code>)
         * @param walls walls (<code>Set&lt;Cell&gt;</code>)
         * @param entrances entrances (<code>Set&lt;Cell&gt;</code>)
         * @param positions positions (<code>Set&lt;Cell&gt;</code>)
         * @param accusation accusation (<code>boolean</code>)
         */
        public RoomGeometry {
            name = Objects.requireNonNull(name);
            if (name.isBlank()) throw new IllegalArgumentException("Empty room name");
            walls = Set.copyOf(walls);
            entrances = Set.copyOf(entrances);
            positions = Set.copyOf(positions);
        }
    }
    /**
     * Represents the data record for routes.
     * @param current current (<code>Map&lt;String, Integer&gt;</code>)
     * @param moves moves (<code>Map&lt;MoveOption, Map&lt;String, Integer&gt;&gt;</code>)
     * @param passage passage (<code>Map&lt;String, Integer&gt;</code>)
     * @param accusationRoom accusation room (<code>String</code>)
     */
    public record Routes(Map<String, Integer> current, Map<MoveOption, Map<String, Integer>> moves,
                         Map<String, Integer> passage, String accusationRoom) {
        /** Empty stored as <code>Routes</code>. */
        public static final Routes EMPTY = new Routes(Map.of(), Map.of(), Map.of(), null);
        /**
         * Creates a new <code>Routes</code>.
         *
         * @param current current (<code>Map&lt;String, Integer&gt;</code>)
         * @param moves moves (<code>Map&lt;MoveOption, Map&lt;String, Integer&gt;&gt;</code>)
         * @param passage passage (<code>Map&lt;String, Integer&gt;</code>)
         * @param accusationRoom accusation room (<code>String</code>)
         */
        public Routes {
            current = Map.copyOf(current);
            passage = Map.copyOf(passage);
            Map<MoveOption, Map<String, Integer>> copy = new LinkedHashMap<>();
            moves.forEach((move, distances) -> copy.put(move, Map.copyOf(distances)));
            moves = Collections.unmodifiableMap(copy);
        }
        /**
         * Returns the result of the available operation.
         *
         * @return the result of the check
         */
        public boolean available() { return accusationRoom != null && !current.isEmpty(); }
    }
    /**
     * Represents the data record for plan.
     * @param move move (<code>MoveOption</code>)
     * @param target target (<code>String</code>)
     * @param remainingDistance remaining distance (<code>int</code>)
     * @param score score (<code>double</code>)
     */
    public record Plan(MoveOption move, String target, int remainingDistance, double score) {}
    /** Unreachable stored as <code>int</code>. */
    private static final int UNREACHABLE = Integer.MAX_VALUE;
    /** Directions stored as <code>int[][]</code>. */
    private static final int[][] DIRECTIONS = {{0,-1},{1,0},{0,1},{-1,0}};
    /** Width stored as <code>int</code>. */
    private final int width, height;
    /** Blocked stored as <code>Set&lt;Cell&gt;</code>. */
    private final Set<Cell> blocked;
    /** Room positions stored as <code>Map&lt;Cell, RoomGeometry&gt;</code>. */
    private final Map<Cell, RoomGeometry> roomPositions;
    /** Rooms stored as <code>Map&lt;String, RoomGeometry&gt;</code>. */
    private final Map<String, RoomGeometry> rooms;
    /** Distances stored as <code>Map&lt;String, int[]&gt;</code>. */
    private final Map<String, int[]> distances;
    /** Accusation room stored as <code>String</code>. */
    private final String accusationRoom;

    /**
     * Creates a new <code>PathPlanner</code>.
     *
     * @param width width (<code>int</code>)
     * @param height height (<code>int</code>)
     * @param geometry geometry (<code>Collection&lt;RoomGeometry&gt;</code>)
     */
    public PathPlanner(int width, int height, Collection<RoomGeometry> geometry) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Invalid board dimensions");
        this.width = width;
        this.height = height;
        Set<Cell> walls = new HashSet<>();
        Map<Cell, RoomGeometry> positions = new HashMap<>();
        Map<String, RoomGeometry> byName = new LinkedHashMap<>();
        String accusation = null;
        for (RoomGeometry room : geometry) {
            if (byName.putIfAbsent(key(room.name()), room) != null) throw new IllegalArgumentException("Duplicate room");
            if (room.accusation()) {
                if (accusation != null) throw new IllegalArgumentException("Multiple accusation rooms");
                accusation = room.name();
            }
            for (Cell c : room.walls()) { requireInside(c); walls.add(c); }
            for (Cell c : room.positions()) {
                requireInside(c);
                if (positions.putIfAbsent(c, room) != null) throw new IllegalArgumentException("Overlapping player positions");
                walls.add(c);
            }
        }
        blocked = Set.copyOf(walls);
        roomPositions = Map.copyOf(positions);
        rooms = Collections.unmodifiableMap(byName);
        accusationRoom = accusation;
        Map<String, int[]> fields = new LinkedHashMap<>();
        for (RoomGeometry room : rooms.values()) {
            for (Cell door : room.entrances()) {
                requireInside(door);
                if (blocked.contains(door)) throw new IllegalArgumentException("Blocked entrance: " + door);
            }
            fields.put(key(room.name()), buildField(room));
        }
        distances = Collections.unmodifiableMap(fields);
    }
    /**
     * Returns the result of the key operation.
     * Delegates to <code>name.toLowerCase</code>.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private static String key(String name) { return name.toLowerCase(Locale.ROOT); }
    /**
     * Returns the result of the inside operation.
     *
     * @param c c (<code>Cell</code>)
     * @return the result of the check
     */
    private boolean inside(Cell c) { return c.x() >= 0 && c.x() < width && c.y() >= 0 && c.y() < height; }
    /**
     * Performs the require inside operation.
     *
     * @param c c (<code>Cell</code>)
     */
    private void requireInside(Cell c) { if (!inside(c)) throw new IllegalArgumentException("Outside board: " + c); }
    /**
     * Returns the result of the index operation.
     *
     * @param c c (<code>Cell</code>)
     * @return the resulting <code>int</code> value
     */
    private int index(Cell c) { return c.y() * width + c.x(); }
    /**
     * Builds the field.
     *
     * @param target target (<code>RoomGeometry</code>)
     * @return the resulting <code>int[]</code> value
     */
    private int[] buildField(RoomGeometry target) {
        int[] field = new int[Math.multiplyExact(width, height)];
        Arrays.fill(field, UNREACHABLE);
        ArrayDeque<Cell> queue = new ArrayDeque<>();
        for (Cell door : target.entrances()) { field[index(door)] = 1; queue.add(door); }
        while (!queue.isEmpty()) {
            Cell c = queue.removeFirst();
            int nextDistance = field[index(c)] + 1;
            for (int[] dir : DIRECTIONS) {
                Cell next = new Cell(c.x() + dir[0], c.y() + dir[1]);
                if (!inside(next) || blocked.contains(next) || field[index(next)] != UNREACHABLE) continue;
                field[index(next)] = nextDistance;
                queue.addLast(next);
            }
        }
        return field;
    }
    /** Distance to enter a room, ignoring future moving opponents. Already inside costs zero. */
    public OptionalInt distance(Cell start, String targetRoom) {
        if (!inside(start) || targetRoom == null) return OptionalInt.empty();
        int[] field = distances.get(key(targetRoom));
        if (field == null) return OptionalInt.empty();
        RoomGeometry source = roomPositions.get(start);
        int value = UNREACHABLE;
        if (source != null) {
            if (source.name().equalsIgnoreCase(targetRoom)) return OptionalInt.of(0);
            for (Cell door : source.entrances()) {
                int d = field[index(door)];
                if (d != UNREACHABLE) value = Math.min(value, d + 1);
            }
        } else if (!blocked.contains(start)) value = field[index(start)];
        return value == UNREACHABLE ? OptionalInt.empty() : OptionalInt.of(value);
    }
    /**
     * Returns the result of the from operation.
     *
     * @param start start (<code>Cell</code>)
     * @return the resulting <code>Map&lt;String, Integer&gt;</code> value
     */
    private Map<String, Integer> from(Cell start) {
        if (start == null) return Map.of();
        Map<String, Integer> result = new LinkedHashMap<>();
        for (RoomGeometry target : rooms.values()) distance(start, target.name()).ifPresent(d -> result.put(key(target.name()), d));
        return result;
    }
    /**
     * Returns the result of the routes operation.
     *
     * @param current current (<code>Cell</code>)
     * @param legalMoves legal moves (<code>List&lt;MoveOption&gt;</code>)
     * @param passageDestination passage destination (<code>Cell</code>)
     * @return the resulting <code>Routes</code> value
     */
    public Routes routes(Cell current, List<MoveOption> legalMoves, Cell passageDestination) {
        Map<MoveOption, Map<String, Integer>> options = new LinkedHashMap<>();
        for (MoveOption m : legalMoves) options.put(m, from(new Cell(m.x(), m.y())));
        return new Routes(from(current), options, from(passageDestination), accusationRoom);
    }
    /**
     * Returns the result of the cost operation.
     *
     * @param distances distances (<code>Map&lt;String, Integer&gt;</code>)
     * @param room room (<code>String</code>)
     * @return the resulting <code>int</code> value
     */
    private static int cost(Map<String, Integer> distances, String room) {
        return room == null ? UNREACHABLE : distances.getOrDefault(key(room), UNREACHABLE);
    }
    /**
     * Returns the result of the utility operation.
     *
     * @param room room (<code>CardRef</code>)
     * @param knowledge knowledge (<code>BotKnowledge.View</code>)
     * @return the resulting <code>double</code> value
     */
    private static double utility(CardRef room, BotKnowledge.View knowledge) {
        return 12.0 / (1 + knowledge.visits(room.name())) + (knowledge.excluded().contains(room) ? 0 : 3);
    }
    /**
     * Returns the result of the choose operation.
     *
     * @param state state (<code>BotSnapshot</code>)
     * @param knowledge knowledge (<code>BotKnowledge.View</code>)
     * @param readyToAccuse ready to accuse (<code>boolean</code>)
     * @param random random (<code>RandomGenerator</code>)
     * @return the resulting <code>Optional&lt;Plan&gt;</code> value
     */
    public static Optional<Plan> choose(BotSnapshot state, BotKnowledge.View knowledge,
                                        boolean readyToAccuse, RandomGenerator random) {
        Routes routes = state.routes();
        if (!routes.available()) return Optional.empty();
        List<Plan> best = new ArrayList<>();
        double bestScore = Double.NEGATIVE_INFINITY;
        for (MoveOption move : state.moves()) {
            if (move.accusationRoom() && !readyToAccuse) continue;
            Map<String, Integer> future = routes.moves().getOrDefault(move, Map.of());
            Plan candidate = null;
            if (readyToAccuse) {
                int remaining = move.accusationRoom() ? 0 : cost(future, routes.accusationRoom());
                if (remaining != UNREACHABLE) candidate = new Plan(move, routes.accusationRoom(), remaining,
                        -remaining - .015 * move.distance() + (move.accusationRoom() ? 1000 : 0));
            } else {
                for (CardRef room : knowledge.catalogue().cards(CardKind.ROOM)) {
                    int remaining = cost(future, room.name());
                    if (remaining == UNREACHABLE) continue;
                    boolean entered = room.name().equalsIgnoreCase(move.roomName());
                    int before = cost(routes.current(), room.name());
                    // A non-entering move should make genuine progress, not simply oscillate in corridors.
                    if (!entered && before != UNREACHABLE && remaining >= before) continue;
                    double score = utility(room, knowledge) - .85 * remaining - .03 * move.distance()
                            + (entered ? 4 : move.roomName() != null ? -2 : 0);
                    Plan plan = new Plan(move, room.name(), remaining, score);
                    if (candidate == null || plan.score() > candidate.score()) candidate = plan;
                }
            }
            if (candidate == null) continue;
            if (candidate.score() > bestScore + 1e-9) { best.clear(); bestScore = candidate.score(); }
            if (Math.abs(candidate.score() - bestScore) <= 1e-9) best.add(candidate);
        }
        return best.isEmpty() ? Optional.empty() : Optional.of(best.get(random.nextInt(best.size())));
    }
    /**
     * Returns the result of the prefer passage operation.
     *
     * @param state state (<code>BotSnapshot</code>)
     * @param knowledge knowledge (<code>BotKnowledge.View</code>)
     * @param readyToAccuse ready to accuse (<code>boolean</code>)
     * @return the result of the check
     */
    public static boolean preferPassage(BotSnapshot state, BotKnowledge.View knowledge, boolean readyToAccuse) {
        if (state.passageDestination() == null) return false;
        if (!state.canRoll()) return true;
        Routes routes = state.routes();
        if (readyToAccuse) {
            int current = cost(routes.current(), routes.accusationRoom());
            int after = cost(routes.passage(), routes.accusationRoom());
            // Passage spends the turn: demand a material improvement over an ordinary roll.
            return routes.available() && after != UNREACHABLE && (current == UNREACHABLE || current - after >= 6);
        }
        if (!routes.available()) return knowledge.visits(state.passageDestination()) == 0;
        Optional<CardRef> destination = knowledge.catalogue().room(state.passageDestination());
        if (destination.isEmpty() || knowledge.visits(destination.get().name()) != 0) return false;
        double passageValue = utility(destination.get(), knowledge) + 4;
        double bestRoll = Double.NEGATIVE_INFINITY;
        for (CardRef room : knowledge.catalogue().cards(CardKind.ROOM)) {
            int d = cost(routes.current(), room.name());
            if (d == 0 || d == UNREACHABLE) continue;
            bestRoll = Math.max(bestRoll, utility(room, knowledge) + 4 - .85 * d);
        }
        return passageValue >= bestRoll;
    }
}
