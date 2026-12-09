package game.statistics;

import Networking.packets.GameOverPacket;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * Represents the profile match tracker.
 */
public final class ProfileMatchTracker {

    /** Store stored as <code>LocalProfileStatistics</code>. */
    private final LocalProfileStatistics store;

    /** Local player ID stored as <code>int</code>. */
    private int localPlayerId = -1;
    /** Local player name stored as <code>String</code>. */
    private String localPlayerName = "Local Player";

    /** Match started stored as <code>boolean</code>. */
    private boolean matchStarted = false;
    /** Start nanos stored as <code>long</code>. */
    private long startNanos;

    /**
     * Creates a new <code>ProfileMatchTracker</code>.
     */
    public ProfileMatchTracker() {
        this(LocalProfileStatistics.getInstance());
    }

    /**
     * Creates a new <code>ProfileMatchTracker</code>.
     * Updates <code>this.store</code>.
     *
     * @param store store (<code>LocalProfileStatistics</code>)
     */
    public ProfileMatchTracker(LocalProfileStatistics store) {
        this.store = Objects.requireNonNull(store);
    }

    /**
     * Handles the connected event.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>int</code>)
     * @param playerName player name (<code>String</code>)
     */
    public synchronized void onConnected(
            int playerId,
            String playerName
    ) {
        localPlayerId = playerId;

        localPlayerName = playerName == null ||
                playerName.isBlank()
                ? "Local Player"
                : playerName.trim();

        matchStarted = false;
    }

    /**
     * Handles the game started event.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void onGameStarted() {

        if (localPlayerId < 0 || matchStarted) {
            return;
        }

        matchStarted = true;
        startNanos = System.nanoTime();
    }

    /**
     * Handles the game over event.
     *
     * @param result result (<code>GameOverPacket</code>)
     */
    public void onGameOver(GameOverPacket result) {

        if (result == null || !result.getGameOver()) {
            return;
        }

        String playerName;
        boolean won;
        long durationMillis;

        synchronized (this) {

            if (!matchStarted || localPlayerId < 0) {
                return;
            }

            // Use the authoritative result when available, including no-winner matches.
            if (result.hasMatchResult()) {
                var local = result.getMatchResult().getPlayer(localPlayerId);
                if (local.isEmpty()) return;
                won = local.get().hasWon();
            } else if (result.getWinnerID() >= 0) {

                won = result.getWinnerID() == localPlayerId;

            } else {

                String winnerName = result.getWinnerName();
                if (winnerName == null || winnerName.isBlank()) return;
                won = localPlayerName.equalsIgnoreCase(winnerName.trim());
            }

            durationMillis = result.hasMatchResult()
                    ? result.getMatchResult().durationMillis()
                    : Math.max(0, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos));

            playerName = localPlayerName;

            // Prevent duplicate GAME_OVER packets.
            matchStarted = false;
        }

        store.recordFinishedMatch(
                playerName,
                won,
                durationMillis
        );
    }
}
