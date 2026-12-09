package Networking.match;

import achievements.AchievementEvaluator;
import achievements.MatchAchievementTracker;

import java.io.Serializable;
import java.util.*;

/**
 * Represents the data record for network achievement result.
 * Implements <code>Serializable</code>.
 * @param matchId match ID (<code>UUID</code>)
 * @param playerId player ID (<code>UUID</code>)
 * @param winnerId winner ID (<code>UUID</code>)
 * @param opponents opponents (<code>Set&lt;UUID&gt;</code>)
 * @param firstTurnBlindVictory first turn blind victory (<code>boolean</code>)
 * @param incrementalProgress incremental progress (<code>Map&lt;String, Long&gt;</code>)
 */
public record NetworkAchievementResult(

        UUID matchId,
        UUID playerId,
        UUID winnerId,

        Set<UUID> opponents,

        boolean firstTurnBlindVictory,

        Map<String, Long> incrementalProgress

) implements Serializable {

    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID = 1L;

    /**
     * Creates a new <code>NetworkAchievementResult</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param winnerId winner ID (<code>UUID</code>)
     * @param opponents opponents (<code>Set&lt;UUID&gt;</code>)
     * @param firstTurnBlindVictory first turn blind victory (<code>boolean</code>)
     * @param incrementalProgress incremental progress (<code>Map&lt;String, Long&gt;</code>)
     */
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

    /**
     * Returns the result of the from operation.
     *
     * @param snapshot snapshot (<code>MatchAchievementTracker.MatchSnapshot</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>NetworkAchievementResult</code> value
     */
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

    /**
     * Returns the result of the career match operation.
     *
     * @return the resulting <code>AchievementEvaluator.CareerMatch</code> value
     */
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

    /**
     * Validates the against.
     *
     * @param result result (<code>NetworkMatchResult</code>)
     */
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