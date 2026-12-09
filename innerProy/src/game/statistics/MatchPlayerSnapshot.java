
package game.statistics;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents the data record for match player snapshot.
 * @param matchId match ID (<code>UUID</code>)
 * @param playerId player ID (<code>UUID</code>)
 * @param characterName character name (<code>String</code>)
 * @param result result (<code>Result</code>)
 * @param turnsPlayed turns played (<code>long</code>)
 * @param diceRolls dice rolls (<code>long</code>)
 * @param movesMade moves made (<code>long</code>)
 * @param suggestionsMade suggestions made (<code>long</code>)
 * @param correctAccusations correct accusations (<code>long</code>)
 * @param incorrectAccusations incorrect accusations (<code>long</code>)
 * @param pointsEarned points earned (<code>long</code>)
 */
public record MatchPlayerSnapshot(

        UUID matchId,

        UUID playerId,

        String characterName,

        Result result,

        long turnsPlayed,

        long diceRolls,

        long movesMade,

        long suggestionsMade,

        long correctAccusations,

        long incorrectAccusations,

        long pointsEarned

) {

    /**
     * Enumerates the supported result.
     */
    public enum Result {

        /** Enumeration value for pending. */
        PENDING,

        /** Enumeration value for win. */
        WIN,

        /** Enumeration value for loss. */
        LOSS,

        /** Enumeration value for draw. */
        DRAW,

        /** Enumeration value for disconnected. */
        DISCONNECTED
    }

    /**
     * Creates a new <code>MatchPlayerSnapshot</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param characterName character name (<code>String</code>)
     * @param result result (<code>Result</code>)
     * @param turnsPlayed turns played (<code>long</code>)
     * @param diceRolls dice rolls (<code>long</code>)
     * @param movesMade moves made (<code>long</code>)
     * @param suggestionsMade suggestions made (<code>long</code>)
     * @param correctAccusations correct accusations (<code>long</code>)
     * @param incorrectAccusations incorrect accusations (<code>long</code>)
     * @param pointsEarned points earned (<code>long</code>)
     */
    public MatchPlayerSnapshot {

        Objects.requireNonNull(matchId);

        Objects.requireNonNull(playerId);

        Objects.requireNonNull(result);
    }

    /**
     * Returns the total accusations.
     *
     * @return the total accusations
     */
    public long getTotalAccusations() {

        return correctAccusations
                + incorrectAccusations;
    }

    /**
     * Reports whether the won is present.
     *
     * @return whether the won is present
     */
    public boolean hasWon() {

        return result == Result.WIN;
    }

    /**
     * Reports whether the lost is present.
     *
     * @return whether the lost is present
     */
    public boolean hasLost() {

        return result == Result.LOSS;
    }

    /**
     * Returns the accusation accuracy.
     *
     * @return the accusation accuracy
     */
    public double getAccusationAccuracy() {

        long total = getTotalAccusations();

        if (total == 0) {

            return 0.0;
        }

        return 100.0 * correctAccusations
                / total;
    }
}
