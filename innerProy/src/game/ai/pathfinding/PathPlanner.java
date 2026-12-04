package game.ai.pathfinding;

import game.ai.knowledge.BotKnowledge;
import game.ai.model.*;
import java.util.*;
import java.util.random.RandomGenerator;

/** Static board geometry for planning future turns. Immediate moves remain authoritative. */
public final class PathPlanner {
    public record Cell(int x, int y) {}
    public record RoomGeometry(String name, Set<Cell> walls, Set<Cell> entrances, Set<Cell> positions, boolean accusation) {
        public RoomGeometry {
            name = Objects.requireNonNull(name);
            if (name.isBlank()) throw new IllegalArgumentException("Empty room name");
            walls = Set.copyOf(walls);
            entrances = Set.copyOf(entrances);
            positions = Set.copyOf(positions);
        }
    }
    public record Routes(Map<String, Integer> current, Map<MoveOption, Map<String, Integer>> moves,
                         Map<String, Integer> passage, String accusationRoom) {
        public static final Routes EMPTY = new Routes(Map.of(), Map.of(), Map.of(), null);
        public Routes {
            current = Map.copyOf(current);
            passage = Map.copyOf(passage);
            Map<MoveOption, Map<String, Integer>> copy = new LinkedHashMap<>();
            moves.forEach((move, distances) -> copy.put(move, Map.copyOf(distances)));
            moves = Collections.unmodifiableMap(copy);
        }
        public boolean available() { return accusationRoom != null && !current.isEmpty(); }
    }
    public record Plan(MoveOption move, String target, int remainingDistance, double score) {}
    private static final int UNREACHABLE = Integer.MAX_VALUE;
    private static final int[][] DIRECTIONS = {{0,-1},{1,0},{0,1},{-1,0}};
    private final int width, height;
    private final Set<Cell> blocked;
    private final Map<Cell, RoomGeometry> roomPositions;
    private final Map<String, RoomGeometry> rooms;
    private final Map<String, int[]> distances;
    private final String accusationRoom;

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
    private static String key(String name) { return name.toLowerCase(Locale.ROOT); }
    private boolean inside(Cell c) { return c.x() >= 0 && c.x() < width && c.y() >= 0 && c.y() < height; }
    private void requireInside(Cell c) { if (!inside(c)) throw new IllegalArgumentException("Outside board: " + c); }
    private int index(Cell c) { return c.y() * width + c.x(); }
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
    private Map<String, Integer> from(Cell start) {
        if (start == null) return Map.of();
        Map<String, Integer> result = new LinkedHashMap<>();
        for (RoomGeometry target : rooms.values()) distance(start, target.name()).ifPresent(d -> result.put(key(target.name()), d));
        return result;
    }
    public Routes routes(Cell current, List<MoveOption> legalMoves, Cell passageDestination) {
        Map<MoveOption, Map<String, Integer>> options = new LinkedHashMap<>();
        for (MoveOption m : legalMoves) options.put(m, from(new Cell(m.x(), m.y())));
        return new Routes(from(current), options, from(passageDestination), accusationRoom);
    }
    private static int cost(Map<String, Integer> distances, String room) {
        return room == null ? UNREACHABLE : distances.getOrDefault(key(room), UNREACHABLE);
    }
    private static double utility(CardRef room, BotKnowledge.View knowledge) {
        return 12.0 / (1 + knowledge.visits(room.name())) + (knowledge.excluded().contains(room) ? 0 : 3);
    }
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
