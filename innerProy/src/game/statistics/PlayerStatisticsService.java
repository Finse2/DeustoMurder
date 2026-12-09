
package game.statistics;

import achievements.AchievementManager;

import utils.JDBC.DatabaseService;
import utils.JDBC.DAO.StatisticsDAO;
import utils.JDBC.DAO.MatchDAO;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents the player statistics service.
 */
public final class PlayerStatisticsService {

    /** Statistics DAO stored as <code>StatisticsDAO</code>. */
    private final StatisticsDAO statisticsDAO;
    /** Achievement manager stored as <code>AchievementManager</code>. */
    private final AchievementManager achievementManager;
    /** Match DAO stored as <code>MatchDAO</code>. */
    private final MatchDAO matchDAO;

    // CONSTRUCTORS

    /**
     * Creates a new <code>PlayerStatisticsService</code>.
     */
    public PlayerStatisticsService() {

        this(DatabaseService.getInstance());
    }

    /**
     * Creates a new <code>PlayerStatisticsService</code>.
     *
     * @param database database (<code>DatabaseService</code>)
     */
    public PlayerStatisticsService(
            DatabaseService database
    ) {

        Objects.requireNonNull(database, "database");

        this.statisticsDAO =
                new StatisticsDAO(database);

        this.achievementManager =
                new AchievementManager(database);

        this.matchDAO =
                new MatchDAO(database);
    }

    // INITIALIZATION

    /**
     * Initializes the value or state handled by this method.
     * Delegates to <code>achievementManager.initializeAchievements</code>.
     *
     * @throws Exception if the operation reports this exception
     */
    public void initialize()
            throws Exception {

        achievementManager.initializeAchievements();
    }

    // COMPLETE MATCH AND EVALUATE ACHIEVEMENTS

    /**
     * Completes the match.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param winnerId winner ID (<code>UUID</code>)
     * @return the resulting <code>List&lt;AchievementManager.AchievementUnlock&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementManager.AchievementUnlock>
    completeMatch(
            UUID matchId,
            UUID winnerId
    ) throws Exception {

        Objects.requireNonNull(matchId);
        Objects.requireNonNull(winnerId);

        // Database triggers automatically apply
        // statistics when the match is completed.

        matchDAO.completeMatch(
                matchId,
                winnerId
        );

        List<AchievementManager.AchievementUnlock>
                unlocks = new ArrayList<>();

        // Evaluate achievements for every participant.
        // This also recovers missed achievement unlocks
        // if match completion is retried.

        for (MatchPlayerSnapshot player :
                matchDAO.getMatchPlayers(matchId)) {

            unlocks.addAll(
                    achievementManager.synchronizeStatistics(
                            player.playerId()
                    )
            );
        }

        return List.copyOf(unlocks);
    }

    // RECORD WIN

    /**
     * Records the win.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param durationMillis duration millis (<code>long</code>)
     * @param points points (<code>long</code>)
     * @return the resulting <code>List&lt;AchievementManager.AchievementUnlock&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementManager.AchievementUnlock>
    recordWin(
            UUID playerId,
            long durationMillis,
            long points
    ) throws Exception {

        statisticsDAO.recordWin(
                playerId,
                durationMillis,
                points
        );

        return achievementManager.synchronizeStatistics(
                playerId
        );
    }

    // RECORD LOSS

    /**
     * Records the loss.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param durationMillis duration millis (<code>long</code>)
     * @param points points (<code>long</code>)
     * @return the resulting <code>List&lt;AchievementManager.AchievementUnlock&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementManager.AchievementUnlock>
    recordLoss(
            UUID playerId,
            long durationMillis,
            long points
    ) throws Exception {

        statisticsDAO.recordLoss(
                playerId,
                durationMillis,
                points
        );

        return achievementManager.synchronizeStatistics(
                playerId
        );
    }

    // RECORD DRAW

    /**
     * Records the draw.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param durationMillis duration millis (<code>long</code>)
     * @param points points (<code>long</code>)
     * @return the resulting <code>List&lt;AchievementManager.AchievementUnlock&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementManager.AchievementUnlock>
    recordDraw(
            UUID playerId,
            long durationMillis,
            long points
    ) throws Exception {

        statisticsDAO.recordDraw(
                playerId,
                durationMillis,
                points
        );

        return achievementManager.synchronizeStatistics(
                playerId
        );
    }

    // RECORD ACCUSATION

    /**
     * Records the accusation.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param correct correct (<code>boolean</code>)
     * @return the resulting <code>List&lt;AchievementManager.AchievementUnlock&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementManager.AchievementUnlock>
    recordAccusation(
            UUID playerId,
            boolean correct
    ) throws Exception {

        statisticsDAO.recordAccusation(
                playerId,
                correct
        );

        return achievementManager.synchronizeStatistics(
                playerId
        );
    }

    // GET STATISTICS

    /**
     * Returns the statistics.
     * Delegates to <code>statisticsDAO.getOrCreateStatistics</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the statistics
     * @throws Exception if the operation reports this exception
     */
    public StatisticsSnapshot getStatistics(
            UUID playerId
    ) throws Exception {

        return statisticsDAO.getOrCreateStatistics(
                playerId
        );
    }

    // RECOVER MISSED ACHIEVEMENTS

    /**
     * Returns the result of the synchronize achievements operation.
     * Delegates to <code>achievementManager.synchronizeStatistics</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>List&lt;AchievementManager.AchievementUnlock&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
    public List<AchievementManager.AchievementUnlock>
    synchronizeAchievements(
            UUID playerId
    ) throws Exception {

        return achievementManager.synchronizeStatistics(
                playerId
        );
    }

    // GETTERS

    /**
     * Returns the achievement manager.
     * Reads <code>achievementManager</code>.
     *
     * @return the achievement manager
     */
    public AchievementManager getAchievementManager() {

        return achievementManager;
    }

    /**
     * Returns the match DAO.
     * Reads <code>matchDAO</code>.
     *
     * @return the match DAO
     */
    public MatchDAO getMatchDAO() {

        return matchDAO;
    }
}
