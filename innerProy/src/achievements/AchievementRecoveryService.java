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
    private static final Logger LOG = Logger.getLogger(AchievementRecoveryService.class.getName());
    private final PendingAchievementStore store;
    private final AwardWriter writer;
    private ScheduledExecutorService scheduler;

    @FunctionalInterface
    public interface AwardWriter {
        List<AchievementManager.AchievementUnlock> apply(
                GameOverPacket packet, UUID playerId, int sessionId) throws Exception;
    }

    public record RecoveryReport(List<AchievementManager.AchievementUnlock> unlocks,
                                 int remaining, Exception failure) {
        public RecoveryReport { unlocks = List.copyOf(unlocks); }
        public boolean complete() { return failure == null && remaining == 0; }
    }

    public AchievementRecoveryService(PendingAchievementStore store, AchievementService service) {
        this(store, Objects.requireNonNull(service)::completeMatch);
    }

    /** Test seam: simulate failure before or after a database write. */
    public AchievementRecoveryService(PendingAchievementStore store, AwardWriter writer) {
        this.store = Objects.requireNonNull(store);
        this.writer = Objects.requireNonNull(writer);
    }

    public synchronized RecoveryReport submit(GameOverPacket packet, UUID playerId, int sessionId)
            throws IOException {
        enqueue(packet, playerId, sessionId);
        return recover(playerId);
    }

    public synchronized void enqueue(GameOverPacket packet, UUID playerId, int sessionId)
            throws IOException {
        var pending = PendingAchievementResult.from(packet, playerId, sessionId);
        // Do not touch JDBC unless the pending result has been stored successfully.
        store.enqueue(pending);
    }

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

    private synchronized void retry(ScheduledExecutorService executor, UUID playerId) {
        if (scheduler != executor) return;
        logReport(recover(playerId));
    }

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

    @Override public synchronized void close() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }
}
