package achievements;

import Networking.packets.GameOverPacket;

import utils.JDBC.DatabaseService;
import utils.JDBC.DAO.AchievementMatchDAO;
import utils.JDBC.DAO.StatisticsDAO;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class AchievementService {

    private final StatisticsDAO statisticsDAO;

    private final AchievementManager manager;

    private final AchievementMatchDAO matchDAO;

    // CONSTRUCTORS

    public AchievementService() {

        this(DatabaseService.getInstance());
    }

    public AchievementService(DatabaseService database) {

        Objects.requireNonNull(database);

        this.statisticsDAO =
                new StatisticsDAO(database);

        this.manager =
                new AchievementManager(database);

        this.matchDAO =
                new AchievementMatchDAO(database);
    }

    // COMPLETE AUTHORITATIVE MATCH

    public synchronized
    List<AchievementManager.AchievementUnlock> completeMatch(

            GameOverPacket packet,

            UUID localProfileId,

            int localSessionId

    ) throws Exception {

        Objects.requireNonNull(packet);
        Objects.requireNonNull(localProfileId);

        if (!packet.isConfirmed()) {

            throw new IllegalArgumentException(
                    "Unconfirmed match result."
            );
        }

        var result = packet.getMatchResult();

        // VALIDATE LOCAL PLAYER

        var local = result.getPlayer(localSessionId)

                .orElseThrow(() ->

                        new IllegalArgumentException(
                                "Local session did not participate."
                        )
                );

        if (!local.profileId().equals(localProfileId)) {

            throw new IllegalArgumentException(
                    "Local profile identity mismatch."
            );
        }

        // VALIDATE ACHIEVEMENT EVIDENCE

        var evidence = packet.getAchievementResult();

        if (evidence != null) {

            evidence.validateAgainst(result);

            if (!localProfileId.equals(evidence.playerId())) {

                throw new IllegalArgumentException(
                        "Achievement evidence addressed "
                                + "to another player."
                );
            }
        }

        // 1. APPLY AUTHORITATIVE STATISTICS

        statisticsDAO.recordNetworkMatch(

                result,

                localProfileId
        );

        // 2. SYNCHRONIZE STATISTICS-BASED ACHIEVEMENTS

        List<AchievementManager.AchievementUnlock> unlocks =

                new ArrayList<>(

                        manager.synchronizeStatistics(
                                localProfileId
                        )
                );

        // 3. APPLY MATCH AND CAREER ACHIEVEMENTS

        if (evidence != null) {

            var award = matchDAO.applyCompletedMatch(

                    evidence,

                    result.finishedAt()
            );

            unlocks.addAll(award.unlocks());

        } else {

            // Statistics-only fallback if the server
            // could not produce valid achievement evidence.

            synchronizeCollector(
                    localProfileId,
                    unlocks
            );
        }

        return List.copyOf(unlocks);
    }

    // COLLECTOR PROGRESSION

    private void synchronizeCollector(

            UUID playerId,

            List<AchievementManager.AchievementUnlock> unlocks

    ) throws Exception {

        long progress =
                manager.calculateCollectorProgress(playerId);

        manager.updateAchievement(

                playerId,

                "TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED",

                progress

        ).ifPresent(unlocks::add);
    }

    // GETTERS

    public AchievementManager getManager() {

        return manager;
    }
}