package game.ai.model;

import java.util.*;
import game.ai.pathfinding.PathPlanner.Routes;

public record BotSnapshot(UUID matchId, int playerId, long revision, boolean activeTurn,
                          String currentRoom, int remainingMoves, boolean canRoll,
                          boolean canSuggest, boolean mustAccuse, boolean canEnd,
                          String passageDestination, List<MoveOption> moves, Routes routes, Optional<List<Integer>> refutationOrder) {
    public BotSnapshot(UUID matchId, int playerId, long revision, boolean activeTurn,
                       String currentRoom, int remainingMoves, boolean canRoll, boolean canSuggest,
                       boolean mustAccuse, boolean canEnd, String passageDestination, List<MoveOption> moves, Routes routes) {
        this(matchId, playerId, revision, activeTurn, currentRoom, remainingMoves, canRoll, canSuggest,
                mustAccuse, canEnd, passageDestination, moves, routes, Optional.empty());
    }
    public BotSnapshot(UUID matchId, int playerId, long revision, boolean activeTurn,
                       String currentRoom, int remainingMoves, boolean canRoll, boolean canSuggest,
                       boolean mustAccuse, boolean canEnd, String passageDestination, List<MoveOption> moves) {
        this(matchId, playerId, revision, activeTurn, currentRoom, remainingMoves, canRoll, canSuggest,
                mustAccuse, canEnd, passageDestination, moves, Routes.EMPTY);
    }
    public BotSnapshot {
        Objects.requireNonNull(matchId);
        if (revision < 0 || remainingMoves < 0) throw new IllegalArgumentException("Invalid state");
        moves = List.copyOf(moves);
        Objects.requireNonNull(routes);
        refutationOrder = Objects.requireNonNull(refutationOrder).map(List::copyOf);
        if (refutationOrder.isPresent()) {
            var order = refutationOrder.get();
            if (order.contains(playerId) || new HashSet<>(order).size() != order.size())
                throw new IllegalArgumentException("Invalid eligible refutation order");
        }
        if (!moves.containsAll(routes.moves().keySet())) throw new IllegalArgumentException("Routes contain illegal moves");
        if (moves.stream().anyMatch(m -> m.distance() > remainingMoves))
            throw new IllegalArgumentException("Move exceeds remaining dice");
        if (canSuggest && (currentRoom == null || currentRoom.isBlank()))
            throw new IllegalArgumentException("Suggestion needs a room");
        if (mustAccuse && (currentRoom == null || currentRoom.isBlank() || canRoll || canSuggest || canEnd || passageDestination != null || !moves.isEmpty()))
            throw new IllegalArgumentException("Accusation must be exclusive");
        if (canRoll && (canSuggest || canEnd || !moves.isEmpty()))
            throw new IllegalArgumentException("Cannot roll after movement");
        if (!activeTurn && (canRoll || canSuggest || mustAccuse || canEnd || passageDestination != null || !moves.isEmpty()))
            throw new IllegalArgumentException("Inactive bot cannot act");
    }
    /** The authoritative match supplies only eligible opponents, in response order. An empty list means no eligible opponents. */
    public BotSnapshot withRefutationOrder(List<Integer> order) {
        return new BotSnapshot(matchId, playerId, revision, activeTurn, currentRoom, remainingMoves, canRoll,
                canSuggest, mustAccuse, canEnd, passageDestination, moves, routes, Optional.of(List.copyOf(order)));
    }
    public boolean allows(BotAction action, CardCatalogue catalogue) {
        if (!activeTurn || action == null) return false;
        return switch (action.type()) {
            case ROLL_DICE -> canRoll;
            case MOVE -> moves.contains(action.move());
            case USE_SECRET_PASSAGE -> passageDestination != null;
            case SUGGEST -> canSuggest && catalogue.contains(action.theory()) &&
                    action.theory().room().name().equalsIgnoreCase(currentRoom);
            case ACCUSE -> mustAccuse && catalogue.contains(action.theory());
            case END_TURN -> canEnd;
        };
    }
}
