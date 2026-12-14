package mockClasses;

import achievements.*;
import Networking.match.*;
import Networking.packets.GameOverPacket;
import utils.JDBC.DatabaseService;
import utils.JDBC.DAO.AchievementDAO;
import utils.JDBC.DAO.AchievementMatchDAO;
import utils.JDBC.DAO.PlayerDAO;
import utils.JDBC.DAO.StatisticsDAO;

import java.io.IOException;
import java.nio.file.*;
import java.sql.SQLException;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static achievements.AchievementEvent.*;
import static achievements.AchievementType.*;

/** Run with an isolated rqlite database, just like NetworkAchievementPersistenceMock. */
public final class AchievementRecoveryMock {
    /** Player stored as <code>UUID</code>. */
    private static final UUID PLAYER = UUID.randomUUID();
    /** Opponent stored as <code>UUID</code>. */
    private static final UUID OPPONENT = UUID.randomUUID();
    /** Session stored as <code>int</code>. */
    private static final int SESSION = 10;
    /** Opponent session stored as <code>int</code>. */
    private static final int OPPONENT_SESSION = 20;

    /**
     * Entry point for <code>AchievementRecoveryMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args) throws Exception {
        System.out.println("=== ACHIEVEMENT RECOVERY TEST ===");
        Path directory = Files.createTempDirectory("deustomurder-achievement-recovery-");
        DatabaseService database = DatabaseService.getInstance();
        try {
            database.initialize();
            check(database.getSchemaVersion() >= 9, "Schema V9 available");
            new AchievementManager(database).initializeAchievements();
            PlayerDAO players = new PlayerDAO(database);
            players.createPlayer(PLAYER, "Recovery Test Player");
            players.createPlayer(OPPONENT, "Recovery Test Opponent");
            StatisticsDAO stats = new StatisticsDAO(database);
            AchievementDAO achievements = new AchievementDAO(database);
            AchievementMatchDAO matches = new AchievementMatchDAO(database);
            AchievementService actual = new AchievementService(database);
            PendingAchievementStore store = new PendingAchievementStore(directory);
            long now = System.currentTimeMillis();
            GameOverPacket first = createMatch(now - 3000);
            GameOverPacket second = createMatch(now - 4000);
            GameOverPacket third = createMatch(now - 1000);

            AtomicBoolean offline = new AtomicBoolean(true);
            List<UUID> attempts = new ArrayList<>();
            try (var recovery = new AchievementRecoveryService(store, (packet, id, session) -> {
                attempts.add(packet.getMatchId());
                if (offline.get()) throw new SQLException("Simulated database unavailable");
                return actual.completeMatch(packet, id, session);
            })) {
                var failed = recovery.submit(first, PLAYER, SESSION);
                check(!failed.complete() && failed.remaining() == 1, "Database failure retained pending result");
                check(stats.getOrCreateStatistics(PLAYER).gamesPlayed() == 0, "No statistics before database write");
                check(store.list(PLAYER).getFirst().equals(PendingAchievementResult.from(first, PLAYER, SESSION)),
                        "Complete pending evidence survives disk round trip");
                var waiting = recovery.submit(second, PLAYER, SESSION);
                check(!waiting.complete() && waiting.remaining() == 2, "New match retained behind failed match");
                check(attempts.equals(List.of(first.getMatchId(), first.getMatchId())), "Newer match never bypassed failed head");
                recovery.enqueue(first, PLAYER, SESSION);
                check(store.list(PLAYER).size() == 2, "Identical pending submission is idempotent");
                expectFailure(IOException.class, () -> recovery.enqueue(conflicting(first), PLAYER, SESSION),
                        "Conflicting pending submission rejected");
                expectFailure(IllegalArgumentException.class, () -> recovery.enqueue(first, OPPONENT, OPPONENT_SESSION),
                        "Wrong achievement recipient rejected before journaling");
                check(store.list(OPPONENT).isEmpty(), "Rejected packet did not create opponent receipt");
            }

            // Simulate process recreation: new store and new service reading the same files.
            offline.set(false);
            List<UUID> replayOrder = new ArrayList<>();
            store = new PendingAchievementStore(directory);
            check(store.list(PLAYER).size() == 2, "Queue survives store recreation");
            try (var recovery = new AchievementRecoveryService(store, (packet, id, session) -> {
                replayOrder.add(packet.getMatchId());
                return actual.completeMatch(packet, id, session);
            })) {
                var recovered = recovery.recover(PLAYER);
                check(recovered.complete(), "Pending matches recovered");
                check(replayOrder.equals(List.of(first.getMatchId(), second.getMatchId())), "Replay preserves receipt order across host clock changes");
                check(store.list(PLAYER).isEmpty(), "Successful receipts removed");
                check(stats.getOrCreateStatistics(PLAYER).wins() == 2, "Both wins persisted");
                check(stats.getOrCreateStatistics(PLAYER).currentWinStreak() == 2, "Winning streak persisted in order");
                check(progress(achievements, ROLL_DOUBLE_SIXES) == 2, "Both dice awards persisted");
                check(matches.getProcessedMatchCount(PLAYER) == 2, "Both career records persisted");
            }

            // Simulate losing the response after JDBC committed, before the receipt could be deleted.
            try (var recovery = new AchievementRecoveryService(store, (packet, id, session) -> {
                actual.completeMatch(packet, id, session);
                throw new IOException("Simulated interruption after commit");
            })) {
                var failed = recovery.submit(third, PLAYER, SESSION);
                check(!failed.complete() && failed.remaining() == 1, "After-commit failure retained receipt");
                check(stats.getOrCreateStatistics(PLAYER).wins() == 3, "Third win already committed");
                check(matches.hasProcessedMatch(third.getMatchId(), PLAYER), "Third award already committed");
            }

            database.shutdown();
            database.initialize();
            store = new PendingAchievementStore(directory);
            try (var recovery = new AchievementRecoveryService(store, new AchievementService(database))) {
                check(store.list(PLAYER).size() == 1, "Unacknowledged receipt survived database restart");
                var report = recovery.recover(PLAYER);
                check(report.complete() && report.unlocks().isEmpty(), "Already-applied receipt replayed without duplicate unlocks");
                check(stats.getOrCreateStatistics(PLAYER).gamesPlayed() == 3, "No duplicate statistics after restart");
                check(progress(achievements, ROLL_DOUBLE_SIXES) == 3, "No duplicate achievement progress after restart");
                check(progress(achievements, TOTAL_TILES_MOVES) == 36, "Movement total unchanged after replay");
                check(matches.getProcessedMatchCount(PLAYER) == 3, "No duplicate career history after restart");
                check(store.list(PLAYER).isEmpty(), "Recovered receipt removed");

            }

            // Failure between the statistics write and achievement progression.
            GameOverPacket fourth = createMatch(now);
            try (var recovery = new AchievementRecoveryService(store, (packet, id, session) -> {
                stats.recordNetworkMatch(packet.getMatchResult(), id);
                throw new SQLException("Simulated interruption between statistics and achievements");
            })) {
                check(!recovery.submit(fourth, PLAYER, SESSION).complete(), "Partial write retained receipt");
                check(stats.getOrCreateStatistics(PLAYER).gamesPlayed() == 4, "Partial statistics already committed");
                check(!matches.hasProcessedMatch(fourth.getMatchId(), PLAYER), "Partial achievement not yet committed");
            }
            try (var recovery = new AchievementRecoveryService(store, new AchievementService(database))) {
                check(recovery.recover(PLAYER).complete(), "Partial write recovered");
                check(stats.getOrCreateStatistics(PLAYER).gamesPlayed() == 4, "Partial replay did not duplicate statistics");
                check(matches.hasProcessedMatch(fourth.getMatchId(), PLAYER), "Missing achievement award restored");
                check(progress(achievements, ROLL_DOUBLE_SIXES) == 4, "Partial replay restored dice progression once");

                GameOverPacket fifth = createMatch(now + 1000);
                var statisticsOnly = new GameOverPacket(fifth.getMatchResult());
                check(recovery.submit(statisticsOnly, PLAYER, SESSION).complete(), "Statistics-only fallback recovered");
                check(stats.getOrCreateStatistics(PLAYER).gamesPlayed() == 5, "Fallback statistics recorded");
                check(matches.getProcessedMatchCount(PLAYER) == 4, "Fallback did not invent match achievements");
            }

            // Verify that the scheduler replays a queued receipt without manual recovery.
            GameOverPacket sixth = createMatch(now + 2000);
            AtomicBoolean available = new AtomicBoolean(false);
            CountDownLatch retried = new CountDownLatch(1);
            AchievementService restarted = new AchievementService(database);
            try (var recovery = new AchievementRecoveryService(store, (packet, id, session) -> {
                if (!available.get()) throw new SQLException("Simulated temporary outage");
                var unlocks = restarted.completeMatch(packet, id, session);
                retried.countDown();
                return unlocks;
            })) {
                check(!recovery.submit(sixth, PLAYER, SESSION).complete(), "Temporary failure queued for scheduled retry");
                available.set(true);
                recovery.start(PLAYER, Duration.ofMillis(100));
                check(retried.await(60, TimeUnit.SECONDS), "Scheduled retry automatically restored progression");
                // close() waits for the synchronized replay to finish, including receipt deletion.
            }
            check(store.list(PLAYER).isEmpty(), "Scheduled retry removed the receipt");
            check(stats.getOrCreateStatistics(PLAYER).gamesPlayed() == 6, "Scheduled retry applied statistics once");
            check(matches.getProcessedMatchCount(PLAYER) == 5, "Scheduled retry applied achievement history once");

            // A damaged queue file must remain intact for diagnosis and block later writes.
            GameOverPacket seventh = createMatch(now + 3000);
            store.enqueue(PendingAchievementResult.from(seventh, PLAYER, SESSION));
            Path corrupt = directory.resolve(PLAYER.toString()).resolve(seventh.getMatchId() + ".pending");
            Files.write(corrupt, new byte[]{1, 2, 3}, StandardOpenOption.TRUNCATE_EXISTING);
            var afterDamage = createMatch(now + 4000);
            store = new PendingAchievementStore(directory);
            store.enqueue(PendingAchievementResult.from(afterDamage, PLAYER, SESSION));
            check(Files.exists(corrupt.resolveSibling(afterDamage.getMatchId() + ".pending")),
                    "A later receipt remains durable behind a corrupt queue head");
            AtomicInteger writes = new AtomicInteger();
            try (var recovery = new AchievementRecoveryService(store, (packet, id, session) -> {
                writes.incrementAndGet();
                return List.of();
            })) {
                check(!recovery.recover(PLAYER).complete(), "Corrupt receipt detected");
                check(writes.get() == 0 && Files.exists(corrupt), "Corrupt receipt retained without applying awards");
            }
            check(stats.getOrCreateStatistics(OPPONENT).gamesPlayed() == 0, "Opponent statistics remain untouched");
            System.out.println("\nALL ACHIEVEMENT RECOVERY TESTS PASSED");
        } finally {
            database.shutdown();
            try (var files = Files.walk(directory)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    /**
     * Creates the match.
     *
     * @param finishedAt finished at (<code>long</code>)
     * @return the resulting <code>GameOverPacket</code> value
     */
    private static GameOverPacket createMatch(long finishedAt) {
        UUID match = UUID.randomUUID();
        var tracker = new NetworkAchievementTracker(match,
                new MatchStarted(PLAYER, List.of(
                        new PlayerStart(PLAYER, "Luka", Set.of()),
                        new PlayerStart(OPPONENT, "David", Set.of())),
                        new Combination("Luka", "Teclado", "Library"),
                        Set.of("Library", "Office"), 2),
                Map.of(SESSION, PLAYER, OPPONENT_SESSION, OPPONENT),
                List.of(SESSION, OPPONENT_SESSION));
        tracker.recordTurn(SESSION);
        tracker.recordDiceRoll(SESSION, 6, 6);
        tracker.recordMovement(SESSION, 12, null, "Library");
        tracker.recordAccusation(SESSION, "Luka", "Teclado", "Library");
        var snapshot = tracker.completeMatch(SESSION);
        var result = new NetworkMatchResult(match, PLAYER, PLAYER, finishedAt - 1000,
                finishedAt, 1000, "Luka", "Teclado", "Library", List.of(
                new NetworkPlayerResult(SESSION, PLAYER, "Recovery Test Player", "Luka",
                        NetworkPlayerResult.Result.WIN, 1, 1, 12, 0, 1, 0, 10),
                new NetworkPlayerResult(OPPONENT_SESSION, OPPONENT, "Recovery Test Opponent", "David",
                        NetworkPlayerResult.Result.LOSS, 0, 0, 0, 0, 0, 0, 0)));
        return new GameOverPacket(result, NetworkAchievementResult.from(snapshot, PLAYER));
    }

    /**
     * Returns the result of the conflicting operation.
     *
     * @param packet packet (<code>GameOverPacket</code>)
     * @return the resulting <code>GameOverPacket</code> value
     */
    private static GameOverPacket conflicting(GameOverPacket packet) {
        var r = packet.getMatchResult();
        return new GameOverPacket(new NetworkMatchResult(r.matchId(), r.hostId(), r.winnerId(),
                r.startedAt(), r.finishedAt(), r.durationMillis() + 1, r.murderer(),
                r.weapon(), r.room(), r.players()), packet.getAchievementResult());
    }

    /**
     * Returns the result of the progress operation.
     *
     * @param dao DAO (<code>AchievementDAO</code>)
     * @param type type (<code>AchievementType</code>)
     * @return the resulting <code>long</code> value
     * @throws Exception if the operation reports this exception
     */
    private static long progress(AchievementDAO dao, AchievementType type) throws Exception {
        return dao.getProgress(PLAYER, type.getCode()).orElseThrow().progress();
    }

    /**
     * Defines the contract for checked action.
     */
    @FunctionalInterface private interface CheckedAction { /**
     * Runs the task implemented by this object.
     *
     * @throws Exception if the operation reports this exception
     */
    void run() throws Exception; }
    /**
     * Performs the expect failure operation.
     *
     * @param type type (<code>Class&lt;? extends Exception&gt;</code>)
     * @param action action (<code>CheckedAction</code>)
     * @param message message (<code>String</code>)
     * @throws Exception if the operation reports this exception
     */
    private static void expectFailure(Class<? extends Exception> type, CheckedAction action,
                                      String message) throws Exception {
        try { action.run(); }
        catch (Exception error) {
            if (!type.isInstance(error)) throw error;
            check(true, message);
            return;
        }
        throw new AssertionError("[FAIL] " + message);
    }
    /**
     * Checks the value or state handled by this method.
     *
     * @param condition condition (<code>boolean</code>)
     * @param name name (<code>String</code>)
     */
    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError("[FAIL] " + name);
        System.out.println("[PASS] " + name);
    }
}
