package game.ai.core;

import game.ai.model.*;
import game.ai.knowledge.BotKnowledge.RefutationObservation;
import java.util.*;

public final class BotController {
    private final UUID matchId;
    private final Map<Integer, ArtificialDetective> bots = new HashMap<>();
    private final Map<Integer, Long> consumedRevisions = new HashMap<>();
    private final Map<Integer, Long> latestObserved = new HashMap<>();
    private boolean closed;

    public BotController(UUID matchId) { this.matchId = Objects.requireNonNull(matchId); }
    public synchronized void register(ArtificialDetective bot) {
        requireOpen();
        Objects.requireNonNull(bot);
        if (!matchId.equals(bot.matchId()) || bots.putIfAbsent(bot.playerId(), bot) != null)
            throw new IllegalArgumentException("Invalid or duplicate bot");
    }
    public synchronized Optional<BotDecision> decide(BotSnapshot state) {
        requireOpen();
        if (!matchId.equals(state.matchId())) throw new IllegalArgumentException("Wrong match");
        ArtificialDetective bot = bots.get(state.playerId());
        if (bot == null || state.revision() < latestObserved.getOrDefault(state.playerId(), -1L)) return Optional.empty();
        latestObserved.put(state.playerId(), state.revision());
        if (!state.activeTurn() || state.revision() <= consumedRevisions.getOrDefault(state.playerId(), -1L))
            return Optional.empty();
        var decision = bot.decide(state);
        decision.ifPresent(d -> consumedRevisions.put(state.playerId(), d.revision()));
        return decision;
    }
    /** Publish an authoritative suggestion result, redacting private cards for each recipient. */
    public synchronized Set<Integer> publishEvidence(UUID sourceMatch, RefutationObservation result) {
        requireOpen();
        if (!matchId.equals(sourceMatch)) throw new IllegalArgumentException("Wrong match");
        Objects.requireNonNull(result);
        Set<Integer> updated = new LinkedHashSet<>();
        // Legacy bots without a roster still use the Phase 01 API, not ownership evidence.
        for (ArtificialDetective bot : bots.values()) {
            if (bot.ownership().isPresent() && bot.observeRefutation(result.forObserver(bot.playerId()))) {
                updated.add(bot.playerId());
            }
        }
        return Set.copyOf(updated);
    }
    public synchronized void remove(int playerId) { bots.remove(playerId); consumedRevisions.remove(playerId); latestObserved.remove(playerId); }
    public synchronized boolean contains(int playerId) { return bots.containsKey(playerId); }
    public synchronized void close() { closed = true; bots.clear(); consumedRevisions.clear(); latestObserved.clear(); }
    private void requireOpen() { if (closed) throw new IllegalStateException("Bot controller closed"); }
}
