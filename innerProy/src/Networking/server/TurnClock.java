package Networking.server;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Turn timer state of a {@link GameServer}: deadline, tick sequence, duration,
 * administrative pause and the last second broadcast to clients.
 * <p>
 * Not thread-safe on purpose: every method is called while holding the
 * <code>GameServer</code> monitor, the same lock that guarded these fields
 * when they lived in the server. The scheduled tick re-enters the server
 * through a synchronized method, so it sees a consistent state.
 */
final class TurnClock {
    /** Default turn length in seconds. */
    static final int DEFAULT_DURATION_SECONDS = 150;

    private final ScheduledExecutorService executor;
    private ScheduledFuture<?> task;
    private long deadlineNanos;
    private long sequence;
    private int lastBroadcastSeconds = -1;
    private int durationSeconds = DEFAULT_DURATION_SECONDS;
    private boolean paused;
    private long pausedRemainingNanos;

    /**
     * Creates a stopped clock.
     *
     * @param executor executor that runs the ticks (<code>ScheduledExecutorService</code>)
     */
    TurnClock(ScheduledExecutorService executor) {
        this.executor = executor;
    }

    /**
     * Stops the clock: invalidates pending ticks and clears the deadline.
     */
    void stop() {
        sequence++;
        if (task != null) {
            task.cancel(false);
            task = null;
        }
        deadlineNanos = 0L;
        lastBroadcastSeconds = -1;
    }

    /**
     * Stops the clock and sets a new deadline.
     *
     * @param nanos time until the deadline (<code>long</code>)
     * @return the sequence that the ticks of this run must carry
     */
    long restart(long nanos) {
        stop();
        long current = sequence;
        deadlineNanos = System.nanoTime() + nanos;
        return current;
    }

    /**
     * Runs a tick now and every 200 ms until the clock stops.
     *
     * @param tick tick action (<code>Runnable</code>)
     */
    void schedule(Runnable tick) {
        task = executor.scheduleAtFixedRate(tick, 0, 200, TimeUnit.MILLISECONDS);
    }

    /**
     * Records that a second is about to be broadcast.
     *
     * @param seconds remaining seconds (<code>int</code>)
     * @return <code>false</code> when that second was already broadcast
     */
    boolean markBroadcast(int seconds) {
        if (seconds == lastBroadcastSeconds) return false;
        lastBroadcastSeconds = seconds;
        return true;
    }

    /** Forces the next broadcast even if the second did not change. */
    void forgetBroadcast() {
        lastBroadcastSeconds = -1;
    }

    /**
     * Pauses the match with the given time left.
     *
     * @param remainingNanos time left in the turn (<code>long</code>)
     */
    void pause(long remainingNanos) {
        pausedRemainingNanos = remainingNanos;
        paused = true;
    }

    /**
     * Ends the pause.
     *
     * @return the time that was left when the match was paused
     */
    long resume() {
        paused = false;
        long remaining = pausedRemainingNanos;
        pausedRemainingNanos = 0;
        return remaining;
    }

    /** Clears the pause and restores the default duration, for a new match. */
    void reset() {
        paused = false;
        pausedRemainingNanos = 0;
        durationSeconds = DEFAULT_DURATION_SECONDS;
    }

    /** @return whether an administrator paused the match */
    boolean isPaused() { return paused; }

    /** @return the time left when the match was paused */
    long pausedRemainingNanos() { return pausedRemainingNanos; }

    /** @param nanos time left to resume with while paused */
    void setPausedRemainingNanos(long nanos) { pausedRemainingNanos = nanos; }

    /** @return the turn deadline from <code>System.nanoTime</code>, or 0 when stopped */
    long deadlineNanos() { return deadlineNanos; }

    /** @return the current tick sequence */
    long sequence() { return sequence; }

    /** @return the turn length in seconds */
    int durationSeconds() { return durationSeconds; }

    /** @param seconds new turn length in seconds */
    void setDurationSeconds(int seconds) { durationSeconds = seconds; }
}
