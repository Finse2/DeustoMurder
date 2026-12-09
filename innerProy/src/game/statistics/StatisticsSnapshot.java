
package game.statistics;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents the data record for statistics snapshot.
 * @param playerId player ID (<code>UUID</code>)
 * @param gamesPlayed games played (<code>long</code>)
 * @param wins wins (<code>long</code>)
 * @param losses losses (<code>long</code>)
 * @param accusationsMade accusations made (<code>long</code>)
 * @param correctAccusations correct accusations (<code>long</code>)
 * @param incorrectAccusations incorrect accusations (<code>long</code>)
 * @param currentWinStreak current win streak (<code>long</code>)
 * @param bestWinStreak best win streak (<code>long</code>)
 * @param totalGameDurationMillis total game duration millis (<code>long</code>)
 * @param totalPoints total points (<code>long</code>)
 */
public record StatisticsSnapshot(

        UUID playerId,

        long gamesPlayed,
        long wins,
        long losses,

        long accusationsMade,
        long correctAccusations,
        long incorrectAccusations,

        long currentWinStreak,
        long bestWinStreak,

        long totalGameDurationMillis,
        long totalPoints

) {

    /**
     * Creates a new <code>StatisticsSnapshot</code>.
     * Delegates to <code>Objects.requireNonNull</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param gamesPlayed games played (<code>long</code>)
     * @param wins wins (<code>long</code>)
     * @param losses losses (<code>long</code>)
     * @param accusationsMade accusations made (<code>long</code>)
     * @param correctAccusations correct accusations (<code>long</code>)
     * @param incorrectAccusations incorrect accusations (<code>long</code>)
     * @param currentWinStreak current win streak (<code>long</code>)
     * @param bestWinStreak best win streak (<code>long</code>)
     * @param totalGameDurationMillis total game duration millis (<code>long</code>)
     * @param totalPoints total points (<code>long</code>)
     */
    public StatisticsSnapshot {

        Objects.requireNonNull(
                playerId, "playerId"
        );
    }

    // WIN RATE

    /**
     * Returns the win rate.
     *
     * @return the win rate
     */
    public double getWinRate() {

        if (gamesPlayed == 0) {
            return 0.0;
        }

        return 100.0 * wins / gamesPlayed;
    }

    // LOSS RATE

    /**
     * Returns the loss rate.
     *
     * @return the loss rate
     */
    public double getLossRate() {

        if (gamesPlayed == 0) {
            return 0.0;
        }

        return 100.0 * losses / gamesPlayed;
    }

    // ACCUSATION ACCURACY

    /**
     * Returns the accusation accuracy.
     *
     * @return the accusation accuracy
     */
    public double getAccusationAccuracy() {

        if (accusationsMade == 0) {
            return 0.0;
        }

        return 100.0 * correctAccusations
                / accusationsMade;
    }

    // AVERAGE GAME DURATION

    /**
     * Returns the average game duration millis.
     *
     * @return the average game duration millis
     */
    public long getAverageGameDurationMillis() {

        if (gamesPlayed == 0) {
            return 0;
        }

        return totalGameDurationMillis / gamesPlayed;
    }

    /**
     * Returns the average game duration.
     * Delegates to <code>Duration.ofMillis</code>.
     *
     * @return the average game duration
     */
    public Duration getAverageGameDuration() {

        return Duration.ofMillis(
                getAverageGameDurationMillis()
        );
    }

    /**
     * Returns the total game duration.
     * Delegates to <code>Duration.ofMillis</code>.
     *
     * @return the total game duration
     */
    public Duration getTotalGameDuration() {

        return Duration.ofMillis(
                totalGameDurationMillis
        );
    }

    // AVERAGE POINTS

    /**
     * Returns the average points.
     *
     * @return the average points
     */
    public double getAveragePoints() {

        if (gamesPlayed == 0) {
            return 0.0;
        }

        return (double) totalPoints / gamesPlayed;
    }

    // FORMATTING

    /**
     * Returns the formatted total game duration.
     * Delegates to <code>formatDuration</code>.
     *
     * @return the formatted total game duration
     */
    public String getFormattedTotalGameDuration() {

        return formatDuration(
                getTotalGameDuration()
        );
    }

    /**
     * Returns the formatted average game duration.
     * Delegates to <code>formatDuration</code>.
     *
     * @return the formatted average game duration
     */
    public String getFormattedAverageGameDuration() {

        return formatDuration(
                getAverageGameDuration()
        );
    }

    /**
     * Formats the duration.
     * Delegates to <code>String.format</code>.
     *
     * @param duration duration (<code>Duration</code>)
     * @return the resulting <code>String</code> value
     */
    private static String formatDuration(
            Duration duration
    ) {

        return String.format(
                "%02d:%02d:%02d",

                duration.toHours(),

                duration.toMinutesPart(),

                duration.toSecondsPart()
        );
    }
}
