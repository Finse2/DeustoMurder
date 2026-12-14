package achievements;

import Networking.packets.GameOverPacket;
import java.io.IOException;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Durable, ordered delivery to the existing duplicate-safe AchievementService. */
public final class AchievementRecoveryService implements AutoCloseable {
    /** Log stored as <code>Logger</code>. */
    private static final Logger LOG = Logger.getLogger(AchievementRecoveryService.class.getName());
    /** Store stored as <code>PendingAchievementStore</code>. */
    private final PendingAchievementStore store;
    /** Writer stored as <code>AwardWriter</code>. */
    private final AwardWriter writer;
    /** Scheduler stored as <code>ScheduledExecutorService</code>. */
    private volatile ScheduledExecutorService scheduler;

    /**
     * Defines the contract for award writer.
     */
    @FunctionalInterface
    public interface AwardWriter {
        /**
         * Applies the value or state handled by this method.
         *
         * @param packet packet (<code>GameOverPacket</code>)
         * @param playerId player ID (<code>UUID</code>)
         * @param sessionId session ID (<code>int</code>)
         * @return the resulting <code>List&lt;AchievementManager.AchievementUnlock&gt;</code> value
         * @throws Exception if the operation reports this exception
         */
        List<AchievementManager.AchievementUnlock> apply(
                GameOverPacket packet, UUID playerId, int sessionId) throws Exception;
    }
    /**
     * Represents the data record for recovery report.
     * @param unlocks unlocks (<code>List&lt;AchievementManager.AchievementUnlock&gt;</code>)
     * @param remaining remaining (<code>int</code>)
     * @param failure failure (<code>Exception</code>)
     */
    public record RecoveryReport(List<AchievementManager.AchievementUnlock> unlocks,
                                 int remaining, Exception failure) {
        /**
         * Creates a new <code>RecoveryReport</code>.
         * Updates <code>unlocks</code>.
         *
         * @param unlocks unlocks (<code>List&lt;AchievementManager.AchievementUnlock&gt;</code>)
         * @param remaining remaining (<code>int</code>)
         * @param failure failure (<code>Exception</code>)
         */
        public RecoveryReport { unlocks = List.copyOf(unlocks); }
        /**
         * Completes the value or state handled by this method.
         *
         * @return the result of the check
         */
        public boolean complete() { return failure == null && remaining == 0; }
    }

    /**
     * Creates a new <code>AchievementRecoveryService</code>.
     *
     * @param store store (<code>PendingAchievementStore</code>)
     * @param service service (<code>AchievementService</code>)
     */
    public AchievementRecoveryService(PendingAchievementStore store, AchievementService service) {
        this(store, Objects.requireNonNull(service)::completeMatch);
    }

    /** Test seam: simulate failure before or after a database write. */
    public AchievementRecoveryService(PendingAchievementStore store, AwardWriter writer) {
        this.store = Objects.requireNonNull(store);
        this.writer = Objects.requireNonNull(writer);
    }

    /**
     * Returns the result of the submit operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param packet packet (<code>GameOverPacket</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param sessionId session ID (<code>int</code>)
     * @return the resulting <code>RecoveryReport</code> value
     * @throws IOException if an input or output operation fails
     */
    public synchronized RecoveryReport submit(GameOverPacket packet, UUID playerId, int sessionId)
            throws IOException {
        enqueue(packet, playerId, sessionId);
        return recover(playerId);
    }

    /**
     * Journal under the store lock so JDBC recovery cannot block new receipts.
     *
     * @param packet packet (<code>GameOverPacket</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param sessionId session ID (<code>int</code>)
     * @throws IOException if an input or output operation fails
     */
    public void enqueue(GameOverPacket packet, UUID playerId, int sessionId)
            throws IOException {
        var pending = PendingAchievementResult.from(packet, playerId, sessionId);
        // Do not touch JDBC unless the pending result has been stored successfully.
        store.enqueue(pending);
    }

    /**
     * Returns the result of the recover operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>RecoveryReport</code> value
     */
    public synchronized RecoveryReport recover(UUID playerId) {
        List<AchievementManager.AchievementUnlock> unlocks = new ArrayList<>();
        List<PendingAchievementResult> pending;
        try {
            pending = store.list(playerId);
        } catch (Exception error) {
            return new RecoveryReport(unlocks, -1, error); // unreadable queue: fail closed
        }
        for (int i = 0; i < pending.size(); i++) {
            var item = pending.get(i);
            try {
                unlocks.addAll(writer.apply(item.toPacket(), item.playerId(), item.sessionId()));
                // If this deletion fails, replay is safe because both DAOs are idempotent.
                store.remove(item);
            } catch (Exception error) {
                // Never process a newer match ahead of a failed earlier one.
                return new RecoveryReport(unlocks, pending.size() - i, error);
            }
        }
        return new RecoveryReport(unlocks, 0, null);
    }

    /** The receipt is already durable. Shutdown may defer this retry until next startup. */
    public void recoverAsync(UUID playerId, java.util.function.Consumer<RecoveryReport> completion) {
        ScheduledExecutorService executor = scheduler;
        if (executor == null) return;
        try {
            executor.execute(() -> {
                RecoveryReport report;
                synchronized (this) {
                    if (scheduler != executor) return;
                    report = recover(playerId);
                }
                completion.accept(report);
            });
        } catch (RejectedExecutionException stopped) {
            if (!executor.isShutdown()) throw stopped;
        }
    }

    /** Startup should call recover once before starting this periodic retry. */
    public synchronized void start(UUID playerId) {
        start(playerId, Duration.ofSeconds(15));
    }

    /** Configurable interval for integration tests. Production uses 15 seconds. */
    public synchronized void start(UUID playerId, Duration interval) {
        Objects.requireNonNull(playerId);
        long delay = Objects.requireNonNull(interval).toMillis();
        if (delay <= 0) throw new IllegalArgumentException("Retry interval must be positive.");
        if (scheduler != null) throw new IllegalStateException("Recovery already running.");
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "achievement-recovery");
            thread.setDaemon(true);
            return thread;
        });
        scheduler = executor;
        executor.scheduleWithFixedDelay(() -> retry(executor, playerId), delay, delay, TimeUnit.MILLISECONDS);
    }

    /**
     * Performs the retry operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param executor executor (<code>ScheduledExecutorService</code>)
     * @param playerId player ID (<code>UUID</code>)
     */
    private synchronized void retry(ScheduledExecutorService executor, UUID playerId) {
        if (scheduler != executor) return;
        logReport(recover(playerId));
    }

    /**
     * Performs the log report operation.
     *
     * @param report report (<code>RecoveryReport</code>)
     */
    public static void logReport(RecoveryReport report) {
        for (var unlock : report.unlocks()) {
            LOG.info(() -> "[ACHIEVEMENT UNLOCKED] " + unlock.achievementName()
                    + " | " + unlock.previousLevel() + " -> " + unlock.newLevel());
        }
        if (!report.complete()) {
            LOG.log(Level.WARNING, "Achievement recovery incomplete; pending=" + report.remaining(),
                    report.failure());
        }
    }
    /**
     * Closes the resources managed by this object.
     * Execution is synchronized on the method's monitor.
     */
    @Override public synchronized void close() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }
}
