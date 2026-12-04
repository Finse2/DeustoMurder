package game.ai.core;

import game.ai.model.*;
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
    public synchronized void remove(int playerId) { bots.remove(playerId); consumedRevisions.remove(playerId); latestObserved.remove(playerId); }
    public synchronized boolean contains(int playerId) { return bots.containsKey(playerId); }
    public synchronized void close() { closed = true; bots.clear(); consumedRevisions.clear(); latestObserved.clear(); }
    private void requireOpen() { if (closed) throw new IllegalStateException("Bot controller closed"); }
}
