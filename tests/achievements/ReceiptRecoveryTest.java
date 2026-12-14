package achievements;

import Networking.match.NetworkMatchResult;
import Networking.match.NetworkPlayerResult;
import Networking.packets.GameOverPacket;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Real durable receipt files, simulated database commit interruption. */
public final class ReceiptRecoveryTest {
    private static final UUID PLAYER = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    private static GameOverPacket result(long time) {
        return new GameOverPacket(new NetworkMatchResult(UUID.randomUUID(), PLAYER, PLAYER,
                time - 1000, time, 1000, "Luka", "Teclado", "Library", List.of(
                new NetworkPlayerResult(1, PLAYER, "First", "Luka",
                        NetworkPlayerResult.Result.WIN, 1, 1, 12, 0, 1, 0, 10),
                new NetworkPlayerResult(2, OTHER, "Second", "David",
                        NetworkPlayerResult.Result.LOSS, 0, 0, 0, 0, 0, 0, 0))));
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("match-recovery-");
        try {
            var store = new PendingAchievementStore(directory);
            var first = result(5000); // First host is ahead of the second.
            var second = result(3000);
            var committed = new LinkedHashSet<UUID>();
            var writing = new CountDownLatch(1);
            var resume = new CountDownLatch(1);
            var done = new CompletableFuture<AchievementRecoveryService.RecoveryReport>();
            try (var service = new AchievementRecoveryService(store, (packet, player, session) -> {
                committed.add(packet.getMatchId());
                writing.countDown();
                if (!resume.await(4, TimeUnit.SECONDS)) throw new AssertionError("enqueue blocked by JDBC");
                throw new IOException("Simulated interruption after commit");
            })) {
                service.start(PLAYER);
                service.enqueue(first, PLAYER, 1);
                service.enqueue(first, PLAYER, 1);
                service.recoverAsync(PLAYER, done::complete);
                check(writing.await(2, TimeUnit.SECONDS), "writer started");
                service.enqueue(second, PLAYER, 1);
                resume.countDown();
                check(!done.get(2, TimeUnit.SECONDS).complete(), "interrupted receipt retained");
            }
            var restored = new PendingAchievementStore(directory);
            check(restored.list(PLAYER).size() == 2, "duplicate receipt coalesced");
            var replay = new ArrayList<UUID>();
            try (var service = new AchievementRecoveryService(restored, (packet, player, session) -> {
                replay.add(packet.getMatchId());
                committed.add(packet.getMatchId());
                return List.of();
            })) {
                check(service.recover(PLAYER).complete(), "retry");
                check(service.recover(PLAYER).complete(), "empty retry");
                check(replay.equals(List.of(first.getMatchId(), second.getMatchId())), "ordered recovery");
                check(committed.size() == 2 && restored.list(PLAYER).isEmpty(), "cleanup");
            }
            System.out.println("PASS interrupted commit, independent enqueue, restart, ordered receipt replay");
        } finally {
            try (var files = Files.walk(directory)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }
}
