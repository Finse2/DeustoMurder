package game.statistics;

/**
 * Represents the data record for legacy statistics snapshot.
 * @param playerName player name (<code>String</code>)
 * @param gamesPlayed games played (<code>long</code>)
 * @param wins wins (<code>long</code>)
 * @param losses losses (<code>long</code>)
 * @param accusationsMade accusations made (<code>long</code>)
 * @param correctAccusations correct accusations (<code>long</code>)
 * @param incorrectAccusations incorrect accusations (<code>long</code>)
 * @param totalGameDurationMillis total game duration millis (<code>long</code>)
 */
public record LegacyStatisticsSnapshot(

        String playerName,

        long gamesPlayed,

        long wins,

        long losses,

        long accusationsMade,

        long correctAccusations,

        long incorrectAccusations,

        long totalGameDurationMillis

) {

    /**
     * Creates a new <code>LegacyStatisticsSnapshot</code>.
     *
     * @param playerName player name (<code>String</code>)
     * @param gamesPlayed games played (<code>long</code>)
     * @param wins wins (<code>long</code>)
     * @param losses losses (<code>long</code>)
     * @param accusationsMade accusations made (<code>long</code>)
     * @param correctAccusations correct accusations (<code>long</code>)
     * @param incorrectAccusations incorrect accusations (<code>long</code>)
     * @param totalGameDurationMillis total game duration millis (<code>long</code>)
     */
    public LegacyStatisticsSnapshot {

        if (gamesPlayed < 0
                || wins < 0
                || losses < 0
                || accusationsMade < 0
                || correctAccusations < 0
                || incorrectAccusations < 0
                || totalGameDurationMillis < 0) {

            throw new IllegalArgumentException(
                    "Legacy statistics cannot be negative."
            );
        }

        if (wins > gamesPlayed - losses) {

            throw new IllegalArgumentException(
                    "Wins and losses exceed games played."
            );
        }

        if (correctAccusations >
                accusationsMade - incorrectAccusations) {

            throw new IllegalArgumentException(
                    "Invalid accusation statistics."
            );
        }

        playerName = playerName == null
                || playerName.isBlank()
                ? "Player"
                : playerName.trim();
    }
}