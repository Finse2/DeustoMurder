package mockClasses.JDBC.DAO;

import achievements.*;

import utils.JDBC.DatabaseService;
import utils.JDBC.DAO.AchievementDAO;
import utils.JDBC.DAO.AchievementMatchDAO;
import utils.JDBC.DAO.PlayerDAO;

import java.util.*;

import static achievements.AchievementEvent.*;
import static achievements.AchievementType.*;

/**
 * Represents the achievement match DAO mock.
 */
public final class AchievementMatchDAOMock {

    /** Player stored as <code>UUID</code>. */
    private static final UUID PLAYER =
            UUID.randomUUID();

    /** Opponent stored as <code>UUID</code>. */
    private static final UUID OPPONENT =
            UUID.randomUUID();

    /** Solution stored as <code>Combination</code>. */
    private static final Combination SOLUTION =
            new Combination(

                    "Luka",

                    "Teclado",

                    "Library"
            );

    /**
     * Entry point for <code>AchievementMatchDAOMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args)
            throws Exception {

        System.out.println(
                "=== ACHIEVEMENT MATCH DAO TEST ==="
        );

        DatabaseService database =
                DatabaseService.getInstance();

        try {

            database.initialize();

            AchievementManager manager =
                    new AchievementManager(database);

            AchievementMatchDAO matchDAO =
                    new AchievementMatchDAO(database);

            AchievementDAO achievementDAO =
                    new AchievementDAO(database);

            PlayerDAO playerDAO =
                    new PlayerDAO(database);

            manager.initializeAchievements();

            check(

                    database.getSchemaVersion() >= 7,

                    "Achievement match schema available"
            );

            playerDAO.createPlayer(
                    PLAYER,
                    "Achievement Match Test Player"
            );

            playerDAO.createPlayer(
                    OPPONENT,
                    "Achievement Match Test Opponent"
            );

            check(

                    matchDAO.getCareerHistory(PLAYER).isEmpty(),

                    "Initial career history empty"
            );

            // ==============================
            // FIRST COMPLETED MATCH
            // ==============================

            UUID firstMatchId = UUID.randomUUID();

            long finishedAt =
                    System.currentTimeMillis();

            var firstMatch = createMatch(

                    firstMatchId,

                    12
            );

            var firstAward =
                    matchDAO.applyCompletedMatch(

                            firstMatch,

                            PLAYER,

                            finishedAt
                    );

            check(firstAward.applied(),
                    "First match processed");

            check(

                    matchDAO.hasProcessedMatch(
                            firstMatchId,
                            PLAYER
                    ),

                    "Persistent processing marker"
            );

            check(

                    progress(
                            achievementDAO,
                            ROLL_DOUBLE_SIXES
                    ) == 1,

                    "Dice achievement persisted"
            );

            check(

                    progress(
                            achievementDAO,
                            TOTAL_TILES_MOVES
                    ) == 12,

                    "Movement achievement persisted"
            );

            check(

                    progress(
                            achievementDAO,
                            FIRST_ROUND_WIN
                    ) == 1,

                    "Blind victory persisted"
            );

            check(

                    achievementDAO.getProgress(

                            PLAYER,

                            ROLL_DOUBLE_SIXES.getCode()

                    ).orElseThrow().level().equals("BRONZE"),

                    "Automatic Bronze unlock"
            );

            check(

                    firstAward.unlocks().stream()

                            .anyMatch(unlock ->

                                    unlock.achievementCode()
                                            .equals(
                                                    ROLL_DOUBLE_SIXES
                                                            .getCode()
                                            )

                                            && unlock.newLevel()
                                            .equals("BRONZE")
                            ),

                    "Unlock event detected"
            );

            // ==============================
            // DUPLICATE SUBMISSION
            // ==============================

            var duplicate =
                    matchDAO.applyCompletedMatch(

                            firstMatch,

                            PLAYER,

                            finishedAt
                    );

            check(duplicate.isDuplicate(),
                    "Duplicate match detected");

            check(duplicate.unlocks().isEmpty(),
                    "Duplicate unlocks prevented");

            check(

                    progress(
                            achievementDAO,
                            TOTAL_TILES_MOVES
                    ) == 12,

                    "Duplicate progress prevented"
            );

            check(

                    matchDAO.getProcessedMatchCount(
                            PLAYER
                    ) == 1,

                    "Single persistent award record"
            );

            // ==============================
            // CONFLICTING DUPLICATE
            // ==============================

            try {

                matchDAO.applyCompletedMatch(

                        createMatch(firstMatchId, 20),

                        PLAYER,

                        finishedAt
                );

                throw new AssertionError(
                        "Conflicting duplicate accepted"
                );

            } catch (IllegalStateException expected) {

                pass("Conflicting duplicate rejected");
            }

            // ==============================
            // OTHER MATCH PARTICIPANT
            // ==============================

            var opponentAward =
                    matchDAO.applyCompletedMatch(

                            firstMatch,

                            OPPONENT,

                            finishedAt
                    );

            check(opponentAward.applied(),
                    "Second participant processed");

            check(

                    matchDAO.getProcessedMatchCount(
                            OPPONENT
                    ) == 1,

                    "Independent participant history"
            );

            // ==============================
            // FIVE BLIND VICTORIES
            // ==============================

            for (int i = 1; i <= 4; i++) {

                matchDAO.applyCompletedMatch(

                        createMatch(
                                UUID.randomUUID(),
                                12
                        ),

                        PLAYER,

                        finishedAt + i
                );
            }

            check(

                    matchDAO.getProcessedMatchCount(
                            PLAYER
                    ) == 5,

                    "Five completed matches persisted"
            );

            check(

                    progress(
                            achievementDAO,
                            TOTAL_TILES_MOVES
                    ) == 60,

                    "Cumulative progression"
            );

            check(

                    progress(
                            achievementDAO,
                            ROLL_DOUBLE_SIXES
                    ) == 5,

                    "Cumulative dice progression"
            );

            check(

                    progress(
                            achievementDAO,
                            DEFEAT_THE_SAME_OPPONENT
                    ) == 5,

                    "Persistent rival progression"
            );

            var luck = achievementDAO.getProgress(

                    PLAYER,

                    AchievementCatalogue.LUCK_OF_THE_GODS

            ).orElseThrow();

            check(luck.progress() == 5,
                    "Persistent blind victory streak");

            check(luck.level().equals("CHAMP"),
                    "Luck of the Gods unlocked");

            // ==============================
            // RETRIEVE CAREER HISTORY
            // ==============================

            var history =
                    matchDAO.getCareerHistory(PLAYER);

            check(history.size() == 5,
                    "Career history retrieved");

            check(

                    history.getFirst()
                            .matchId()
                            .equals(firstMatchId),

                    "Career history chronological"
            );

            check(

                    history.stream().allMatch(

                            AchievementEvaluator.CareerMatch
                                    ::firstTurnBlindVictory
                    ),

                    "Blind victory metadata preserved"
            );

            // ==============================
            // NEW DAO INSTANCE
            // ==============================

            AchievementMatchDAO reopened =
                    new AchievementMatchDAO(database);

            check(

                    reopened.getProcessedMatchCount(
                            PLAYER
                    ) == 5,

                    "History survives DAO recreation"
            );

            var oldDuplicate =
                    reopened.applyCompletedMatch(

                            firstMatch,

                            PLAYER,

                            finishedAt
                    );

            check(oldDuplicate.isDuplicate(),
                    "Historical duplicate detected");

            check(

                    progress(
                            achievementDAO,
                            TOTAL_TILES_MOVES
                    ) == 60,

                    "Historical duplicate does not add progress"
            );

            // ==============================
            // STATISTICS SEPARATION
            // ==============================

            check(

                    progress(
                            achievementDAO,
                            WIN_GAMES
                    ) == 0,

                    "Statistics achievements not double-counted"
            );

            check(

                    progress(
                            achievementDAO,
                            TOTAL_COMPLETED_MATCHES
                    ) == 0,

                    "Match statistics remain independent"
            );

            // ==============================
            // ACHIEVEMENT COLLECTOR
            // ==============================

            long collector =
                    manager.calculateCollectorProgress(
                            PLAYER
                    );

            check(

                    progress(
                            achievementDAO,
                            TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED
                    ) == collector,

                    "Achievement Collector synchronized"
            );

            // ==============================
            // REJECT OUT-OF-ORDER MATCHES
            // ==============================

            try {

                matchDAO.applyCompletedMatch(

                        createMatch(
                                UUID.randomUUID(),
                                12
                        ),

                        PLAYER,

                        finishedAt - 1
                );

                throw new AssertionError(
                        "Out-of-order match accepted"
                );

            } catch (IllegalStateException expected) {

                pass("Out-of-order match rejected");
            }

            System.out.println(
                    "\nALL ACHIEVEMENT MATCH DAO TESTS PASSED"
            );

        } finally {

            database.shutdown();
        }
    }

    // ==============================
    // MATCH FIXTURE
    // ==============================

    /**
     * Creates the match.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param tilesMoved tiles moved (<code>long</code>)
     * @return the resulting <code>MatchAchievementTracker.MatchSnapshot</code> value
     */
    private static MatchAchievementTracker.MatchSnapshot
    createMatch(

            UUID matchId,

            long tilesMoved

    ) {

        MatchAchievementTracker tracker =
                new MatchAchievementTracker();

        List<Payload> events = List.of(

                new MatchStarted(

                        PLAYER,

                        List.of(

                                new PlayerStart(
                                        PLAYER,
                                        "Luka",
                                        Set.of()
                                ),

                                new PlayerStart(
                                        OPPONENT,
                                        "David",
                                        Set.of()
                                )
                        ),

                        SOLUTION,

                        Set.of("Library", "Office"),

                        2
                ),

                new TurnStarted(PLAYER, 1),

                new DiceRolled(PLAYER, 6, 6),

                new PlayerMoved(PLAYER, tilesMoved),

                new RoomEntered(PLAYER, "Library"),

                new AccusationMade(PLAYER, SOLUTION),

                new MatchCompleted(PLAYER, 1)
        );

        long sequence = 0;

        for (Payload payload : events) {

            tracker.accept(

                    new AchievementEvent(

                            matchId,

                            ++sequence,

                            payload
                    )
            );
        }

        return tracker.requireCompletedSnapshot();
    }

    // ==============================
    // HELPERS
    // ==============================

    /**
     * Returns the result of the progress operation.
     *
     * @param dao DAO (<code>AchievementDAO</code>)
     * @param type type (<code>AchievementType</code>)
     * @return the resulting <code>long</code> value
     * @throws Exception if the operation reports this exception
     */
    private static long progress(

            AchievementDAO dao,

            AchievementType type

    ) throws Exception {

        return dao.getProgress(

                PLAYER,

                type.getCode()

        ).orElseThrow().progress();
    }

    /**
     * Checks the value or state handled by this method.
     *
     * @param condition condition (<code>boolean</code>)
     * @param message message (<code>String</code>)
     */
    private static void check(
            boolean condition,
            String message
    ) {

        if (!condition) {

            throw new AssertionError(
                    "[FAIL] " + message
            );
        }

        pass(message);
    }

    /**
     * Performs the pass operation.
     * Delegates to <code>System.out.println</code>.
     *
     * @param message message (<code>String</code>)
     */
    private static void pass(String message) {

        System.out.println(
                "[PASS] " + message
        );
    }
}