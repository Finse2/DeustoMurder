package Networking.match;

import achievements.AchievementEvaluator;
import achievements.MatchAchievementTracker;

import java.io.Serializable;
import java.util.*;

public record NetworkAchievementResult(

        UUID matchId,
        UUID playerId,
        UUID winnerId,

        Set<UUID> opponents,

        boolean firstTurnBlindVictory,

        Map<String, Long> incrementalProgress

) implements Serializable {

    private static final long serialVersionUID = 1L;

    public NetworkAchievementResult {

        opponents = Set.copyOf(opponents);

        incrementalProgress =
                Map.copyOf(incrementalProgress);

        // Validate persistent identities and winner.
        new AchievementEvaluator.CareerMatch(
                matchId,
                playerId,
                winnerId,
                opponents,
                firstTurnBlindVictory
        );

        if (opponents.isEmpty()
                || incrementalProgress.size() > 44) {

            throw new IllegalArgumentException(
                    "Invalid achievement evidence."
            );
        }

        incrementalProgress.forEach((code, amount) -> {

            if (!code.matches("[A-Z0-9_]+")
                    || amount < 0) {

                throw new IllegalArgumentException(
                        "Invalid achievement progress."
                );
            }
        });
    }

    // CREATE FROM AUTHORITATIVE SNAPSHOT

    public static NetworkAchievementResult from(

            MatchAchievementTracker.MatchSnapshot snapshot,

            UUID playerId

    ) {

        var career =
                AchievementEvaluator.CareerMatch.from(
                        snapshot,
                        playerId
                );

        return new NetworkAchievementResult(

                career.matchId(),

                career.playerId(),

                career.winnerId(),

                career.opponents(),

                career.firstTurnBlindVictory(),

                new AchievementEvaluator()
                        .evaluateMatch(snapshot, playerId)
        );
    }

    // CAREER HISTORY

    public AchievementEvaluator.CareerMatch careerMatch() {

        return new AchievementEvaluator.CareerMatch(

                matchId,

                playerId,

                winnerId,

                opponents,

                firstTurnBlindVictory
        );
    }

    // VALIDATION

    public void validateAgainst(NetworkMatchResult result) {

        Objects.requireNonNull(result);

        Set<UUID> expectedOpponents = new HashSet<>();

        for (var player : result.players()) {

            if (!player.profileId().equals(playerId)) {

                expectedOpponents.add(
                        player.profileId()
                );
            }
        }

        if (!matchId.equals(result.matchId())

                || !result.containsPlayer(playerId)

                || !Objects.equals(
                winnerId,
                result.winnerId()
        )

                || !opponents.equals(expectedOpponents)) {

            throw new IllegalArgumentException(
                    "Achievement evidence does not match "
                            + "the game result."
            );
        }
    }
}