package mockClasses;

import achievements.AchievementManager;
import achievements.AchievementService;
import achievements.AchievementType;
import Networking.match.NetworkAchievementResult;
import Networking.match.NetworkAchievementTracker;
import Networking.match.NetworkMatchResult;
import Networking.match.NetworkPlayerResult;
import Networking.packets.GameOverPacket;
import utils.JDBC.DatabaseService;
import utils.JDBC.DAO.AchievementDAO;
import utils.JDBC.DAO.AchievementMatchDAO;
import utils.JDBC.DAO.PlayerDAO;
import utils.JDBC.DAO.StatisticsDAO;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static achievements.AchievementEvent.*;
import static achievements.AchievementType.*;

/**
 * Represents the network achievement persistence mock.
 */
public final class NetworkAchievementPersistenceMock {

    /** Player stored as <code>UUID</code>. */
    private static final UUID PLAYER = UUID.randomUUID();
    /** Opponent stored as <code>UUID</code>. */
    private static final UUID OPPONENT = UUID.randomUUID();
    /** Match stored as <code>UUID</code>. */
    private static final UUID MATCH = UUID.randomUUID();
    /** Player session stored as <code>int</code>. */
    private static final int PLAYER_SESSION = 10;
    /** Opponent session stored as <code>int</code>. */
    private static final int OPPONENT_SESSION = 20;

    /**
     * Entry point for <code>NetworkAchievementPersistenceMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args) throws Exception {
        System.out.println("=== NETWORK ACHIEVEMENT PERSISTENCE TEST ===");

        DatabaseService database = DatabaseService.getInstance();

        try {
            database.initialize();
            check(database.getSchemaVersion() >= 8, "Schema V8 available");

            AchievementManager manager = new AchievementManager(database);
            manager.initializeAchievements();

            PlayerDAO players = new PlayerDAO(database);
            players.createPlayer(PLAYER, "Network Achievement Winner");
            players.createPlayer(OPPONENT, "Network Achievement Opponent");

            StatisticsDAO statistics = new StatisticsDAO(database);
            AchievementDAO achievements = new AchievementDAO(database);
            AchievementMatchDAO matches = new AchievementMatchDAO(database);
            AchievementService service = new AchievementService(database);

            // Simulate server-side events using the actual network tracker.
            NetworkAchievementTracker tracker = new NetworkAchievementTracker(
                    MATCH,
                    new MatchStarted(
                            PLAYER,
                            List.of(
                                    new PlayerStart(PLAYER, "Luka", Set.of()),
                                    new PlayerStart(OPPONENT, "David", Set.of())
                            ),
                            new Combination("Luka", "Teclado", "Library"),
                            Set.of("Library", "Office"),
                            2
                    ),
                    Map.of(PLAYER_SESSION, PLAYER, OPPONENT_SESSION, OPPONENT),
                    List.of(PLAYER_SESSION, OPPONENT_SESSION)
            );

            tracker.recordTurn(PLAYER_SESSION);
            tracker.recordDiceRoll(PLAYER_SESSION, 6, 6);
            tracker.recordMovement(PLAYER_SESSION, 12, null, "Library");
            tracker.recordAccusation(PLAYER_SESSION, "Luka", "Teclado", "Library");

            var snapshot = tracker.completeMatch(PLAYER_SESSION);
            check(snapshot.isWinner(PLAYER), "Authoritative match completed");

            long now = System.currentTimeMillis();
            NetworkMatchResult result = new NetworkMatchResult(
                    MATCH, PLAYER, PLAYER, now - 1000, now, 1000,
                    "Luka", "Teclado", "Library",
                    List.of(
                            new NetworkPlayerResult(
                                    PLAYER_SESSION, PLAYER, "Winner", "Luka",
                                    NetworkPlayerResult.Result.WIN,
                                    1, 1, 12, 0, 1, 0, 25
                            ),
                            new NetworkPlayerResult(
                                    OPPONENT_SESSION, OPPONENT, "Opponent", "David",
                                    NetworkPlayerResult.Result.LOSS,
                                    0, 0, 0, 0, 0, 0, 0
                            )
                    )
            );

            NetworkAchievementResult evidence = NetworkAchievementResult.from(snapshot, PLAYER);
            NetworkAchievementResult opponentEvidence = NetworkAchievementResult.from(snapshot, OPPONENT);
            GameOverPacket packet = roundTrip(new GameOverPacket(result, evidence));
            GameOverPacket opponentPacket = roundTrip(new GameOverPacket(result, opponentEvidence));

            check(packet.isConfirmed(), "Confirmed game-over packet survives serialization");
            check(result.equals(packet.getMatchResult()), "Match result preserved");
            check(evidence.equals(packet.getAchievementResult()), "Achievement evidence preserved");
            check(opponentEvidence.equals(opponentPacket.getAchievementResult()), "Opponent evidence preserved");

            // Reject invalid packets BEFORE any database award is applied.
            expectFailure(IllegalArgumentException.class,
                    () -> service.completeMatch(new GameOverPacket(true, "Winner"), PLAYER, PLAYER_SESSION),
                    "Unconfirmed result rejected");
            expectFailure(IllegalArgumentException.class,
                    () -> service.completeMatch(packet, PLAYER, OPPONENT_SESSION),
                    "Wrong session rejected");
            expectFailure(IllegalArgumentException.class,
                    () -> service.completeMatch(opponentPacket, PLAYER, PLAYER_SESSION),
                    "Wrong evidence recipient rejected");
            check(statistics.getOrCreateStatistics(PLAYER).gamesPlayed() == 0,
                    "Rejected packets did not change statistics");
            check(!matches.hasProcessedMatch(MATCH, PLAYER), "Rejected packets did not award achievements");

            // Process the winner's packet.
            var unlocks = service.completeMatch(packet, PLAYER, PLAYER_SESSION);
            check(unlocks.stream().anyMatch(unlock ->
                            unlock.achievementCode().equals(ROLL_DOUBLE_SIXES.getCode())
                                    && unlock.newLevel().equals("BRONZE")),
                    "Dice Bronze unlock returned");

            var winnerStats = statistics.getOrCreateStatistics(PLAYER);
            check(winnerStats.gamesPlayed() == 1 && winnerStats.wins() == 1
                            && winnerStats.losses() == 0,
                    "Winner statistics persisted");
            check(winnerStats.accusationsMade() == 1 && winnerStats.correctAccusations() == 1
                            && winnerStats.incorrectAccusations() == 0,
                    "Accusation statistics persisted");
            check(winnerStats.totalGameDurationMillis() == 1000 && winnerStats.totalPoints() == 25,
                    "Duration and points persisted");
            check(winnerStats.currentWinStreak() == 1 && winnerStats.bestWinStreak() == 1,
                    "Winning streak persisted");

            check(progress(achievements, PLAYER, ROLL_DOUBLE_SIXES) == 1, "Dice progression persisted");
            check(progress(achievements, PLAYER, TOTAL_TILES_MOVES) == 12, "Movement progression persisted");
            check(progress(achievements, PLAYER, WIN_GAMES) == 1, "Statistics-backed win achievement persisted");
            check(progress(achievements, PLAYER, TOTAL_COMPLETED_MATCHES) == 1,
                    "Statistics-backed match achievement persisted");
            check(progress(achievements, PLAYER, TOTAL_FINAL_ACCUSATIONS) == 1,
                    "Statistics-backed accusation achievement persisted");
            check(matches.hasProcessedMatch(MATCH, PLAYER), "Persistent award receipt exists");
            check(matches.getProcessedMatchCount(PLAYER) == 1, "One career-history record");
            check(statistics.getOrCreateStatistics(OPPONENT).gamesPlayed() == 0,
                    "Winner packet did not update opponent");

            // Process the loser's separate packet (simulated second local profile).
            service.completeMatch(opponentPacket, OPPONENT, OPPONENT_SESSION);
            var loserStats = statistics.getOrCreateStatistics(OPPONENT);
            check(loserStats.gamesPlayed() == 1 && loserStats.wins() == 0
                            && loserStats.losses() == 1,
                    "Opponent loss persisted");
            check(matches.hasProcessedMatch(MATCH, OPPONENT), "Opponent received independent award receipt");
            check(statistics.getOrCreateStatistics(PLAYER).equals(winnerStats),
                    "Opponent packet did not change winner statistics");

            // Duplicate packets must never increment counters twice.
            check(service.completeMatch(packet, PLAYER, PLAYER_SESSION).isEmpty(),
                    "Duplicate winner packet returns no unlocks");
            check(service.completeMatch(opponentPacket, OPPONENT, OPPONENT_SESSION).isEmpty(),
                    "Duplicate opponent packet returns no unlocks");
            check(statistics.getOrCreateStatistics(PLAYER).equals(winnerStats), "Duplicate winner statistics ignored");
            check(statistics.getOrCreateStatistics(OPPONENT).equals(loserStats), "Duplicate opponent statistics ignored");
            check(progress(achievements, PLAYER, TOTAL_TILES_MOVES) == 12
                            && progress(achievements, PLAYER, ROLL_DOUBLE_SIXES) == 1,
                    "Duplicate achievement progress ignored");

            // A conflicting result with the same match UUID must be rejected.
            NetworkMatchResult conflicting = new NetworkMatchResult(
                    MATCH, PLAYER, PLAYER, result.startedAt(), result.finishedAt(),
                    2000, result.murderer(), result.weapon(), result.room(), result.players());
            expectFailure(SQLException.class,
                    () -> service.completeMatch(new GameOverPacket(conflicting, evidence), PLAYER, PLAYER_SESSION),
                    "Conflicting statistics receipt rejected");
            check(statistics.getOrCreateStatistics(PLAYER).equals(winnerStats),
                    "Conflicting result did not change statistics");

            // Recreate the database service connection and achievement service.
            database.shutdown();
            database.initialize();
            AchievementService reopened = new AchievementService(database);
            check(new StatisticsDAO(database).getOrCreateStatistics(PLAYER).equals(winnerStats),
                    "Statistics survive database reinitialization");
            check(progress(new AchievementDAO(database), PLAYER, TOTAL_TILES_MOVES) == 12,
                    "Achievements survive database reinitialization");
            check(reopened.completeMatch(packet, PLAYER, PLAYER_SESSION).isEmpty(),
                    "Duplicate protection survives database reinitialization");
            check(new AchievementMatchDAO(database).getProcessedMatchCount(PLAYER) == 1,
                    "Career history remains duplicate-free");

            System.out.println("\nALL NETWORK ACHIEVEMENT PERSISTENCE TESTS PASSED");
        } finally {
            database.shutdown();
        }
    }

    /**
     * Returns the result of the round trip operation.
     *
     * @param packet packet (<code>GameOverPacket</code>)
     * @return the resulting <code>GameOverPacket</code> value
     * @throws Exception if the operation reports this exception
     */
    private static GameOverPacket roundTrip(GameOverPacket packet) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(packet);
        }
        try (ObjectInputStream input = new ObjectInputStream(
                new ByteArrayInputStream(bytes.toByteArray()))) {
            return (GameOverPacket) input.readObject();
        }
    }

    /**
     * Returns the result of the progress operation.
     *
     * @param dao DAO (<code>AchievementDAO</code>)
     * @param player player (<code>UUID</code>)
     * @param type type (<code>AchievementType</code>)
     * @return the resulting <code>long</code> value
     * @throws Exception if the operation reports this exception
     */
    private static long progress(AchievementDAO dao, UUID player, AchievementType type)
            throws Exception {
        return dao.getProgress(player, type.getCode()).orElseThrow().progress();
    }

    /**
     * Defines the contract for checked action.
     */
    @FunctionalInterface
    private interface CheckedAction {
        /**
         * Runs the task implemented by this object.
         *
         * @throws Exception if the operation reports this exception
         */
        void run() throws Exception;
    }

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
        try {
            action.run();
        } catch (Exception error) {
            if (!type.isInstance(error)) throw error;
            System.out.println("[PASS] " + message);
            return;
        }
        throw new AssertionError("[FAIL] " + message);
    }

    /**
     * Checks the value or state handled by this method.
     *
     * @param condition condition (<code>boolean</code>)
     * @param message message (<code>String</code>)
     */
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("[FAIL] " + message);
        System.out.println("[PASS] " + message);
    }
}
