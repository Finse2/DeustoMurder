
package Networking.match;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents the data record for network player result.
 * Implements <code>Serializable</code>.
 * @param sessionId session ID (<code>int</code>)
 * @param profileId profile ID (<code>UUID</code>)
 * @param displayName display name (<code>String</code>)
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
public record NetworkPlayerResult(

        int sessionId,

        UUID profileId,

        String displayName,

        String characterName,

        Result result,

        long turnsPlayed,

        long diceRolls,

        long movesMade,

        long suggestionsMade,

        long correctAccusations,

        long incorrectAccusations,

        long pointsEarned

) implements Serializable {

    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID = 1L;

    /**
     * Enumerates the supported result.
     */
    public enum Result {

        /** Enumeration value for win. */
        WIN,

        /** Enumeration value for loss. */
        LOSS
    }

    /**
     * Creates a new <code>NetworkPlayerResult</code>.
     *
     * @param sessionId session ID (<code>int</code>)
     * @param profileId profile ID (<code>UUID</code>)
     * @param displayName display name (<code>String</code>)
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
    public NetworkPlayerResult {

        Objects.requireNonNull(profileId);
        Objects.requireNonNull(result);

        if (sessionId < 0) {

            throw new IllegalArgumentException(
                    "Invalid session ID."
            );
        }

        if (displayName == null
                || displayName.isBlank()) {

            throw new IllegalArgumentException(
                    "Player name cannot be blank."
            );
        }

        displayName = displayName.trim();

        if (turnsPlayed < 0
                || diceRolls < 0
                || movesMade < 0
                || suggestionsMade < 0
                || correctAccusations < 0
                || incorrectAccusations < 0
                || pointsEarned < 0) {

            throw new IllegalArgumentException(
                    "Player statistics cannot be negative."
            );
        }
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
     * Returns the total accusations.
     *
     * @return the total accusations
     */
    public long getTotalAccusations() {

        return correctAccusations
                + incorrectAccusations;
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

        return 100.0
                * correctAccusations
                / total;
    }
}
