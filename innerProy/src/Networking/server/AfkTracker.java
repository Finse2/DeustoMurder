package Networking.server;

import java.util.HashMap;
import java.util.Map;

/** Server-side AFK counter. All calls are made under GameServer's match lock. */
public final class AfkTracker {
    private final int limit;
    private final Map<Integer, Integer> consecutiveMissedTurns = new HashMap<>();
    private int currentPlayer = -1;
    private boolean active;

    public AfkTracker(int limit) {
        if (limit < 1) throw new IllegalArgumentException("AFK limit must be positive");
        this.limit = limit;
    }

    public void beginTurn(int playerId) {
        currentPlayer = playerId;
        active = false;
    }

    public void recordActivity(int playerId) {
        if (playerId != currentPlayer) return;
        active = true;
        consecutiveMissedTurns.remove(playerId);
    }

    public int finishTimedOutTurn(int playerId) {
        if (playerId != currentPlayer) return 0;
        currentPlayer = -1; // count at most once per turn
        if (active) return 0;
        int missed = Math.min(limit, consecutiveMissedTurns.getOrDefault(playerId, 0) + 1);
        consecutiveMissedTurns.put(playerId, missed);
        return missed;
    }

    void removePlayer(int playerId) {
        consecutiveMissedTurns.remove(playerId);
        if (currentPlayer == playerId) currentPlayer = -1;
    }

    public void reset() {
        consecutiveMissedTurns.clear();
        currentPlayer = -1;
        active = false;
    }
}
