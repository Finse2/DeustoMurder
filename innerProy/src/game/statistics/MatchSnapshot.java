
package game.statistics;

import java.time.Duration;
import java.time.Instant;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents the data record for match snapshot.
 * @param matchId match ID (<code>UUID</code>)
 * @param hostId host ID (<code>UUID</code>)
 * @param winnerId winner ID (<code>UUID</code>)
 * @param startedAt started at (<code>long</code>)
 * @param finishedAt finished at (<code>Long</code>)
 * @param durationMillis duration millis (<code>long</code>)
 * @param status status (<code>Status</code>)
 * @param solutionActor solution actor (<code>String</code>)
 * @param solutionWeapon solution weapon (<code>String</code>)
 * @param solutionRoom solution room (<code>String</code>)
 */
public record MatchSnapshot(

        UUID matchId,

        UUID hostId,

        UUID winnerId,

        long startedAt,

        Long finishedAt,

        long durationMillis,

        Status status,

        String solutionActor,

        String solutionWeapon,

        String solutionRoom

) {

    /**
     * Enumerates the supported status.
     */
    public enum Status {

        /** Enumeration value for in progress. */
        IN_PROGRESS,

        /** Enumeration value for completed. */
        COMPLETED,

        /** Enumeration value for cancelled. */
        CANCELLED
    }

    /**
     * Creates a new <code>MatchSnapshot</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param hostId host ID (<code>UUID</code>)
     * @param winnerId winner ID (<code>UUID</code>)
     * @param startedAt started at (<code>long</code>)
     * @param finishedAt finished at (<code>Long</code>)
     * @param durationMillis duration millis (<code>long</code>)
     * @param status status (<code>Status</code>)
     * @param solutionActor solution actor (<code>String</code>)
     * @param solutionWeapon solution weapon (<code>String</code>)
     * @param solutionRoom solution room (<code>String</code>)
     */
    public MatchSnapshot {

        Objects.requireNonNull(matchId);

        Objects.requireNonNull(status);
    }

    /**
     * Reports whether in progress applies.
     *
     * @return whether in progress applies
     */
    public boolean isInProgress() {

        return status == Status.IN_PROGRESS;
    }

    /**
     * Reports whether completed applies.
     *
     * @return whether completed applies
     */
    public boolean isCompleted() {

        return status == Status.COMPLETED;
    }

    /**
     * Reports whether cancelled applies.
     *
     * @return whether cancelled applies
     */
    public boolean isCancelled() {

        return status == Status.CANCELLED;
    }

    /**
     * Returns the start time.
     * Delegates to <code>Instant.ofEpochMilli</code>.
     *
     * @return the start time
     */
    public Instant getStartTime() {

        return Instant.ofEpochMilli(startedAt);
    }

    /**
     * Returns the finish time.
     *
     * @return the finish time
     */
    public Instant getFinishTime() {

        return finishedAt == null

                ? null

                : Instant.ofEpochMilli(finishedAt);
    }

    /**
     * Returns the duration.
     * Delegates to <code>Duration.ofMillis</code>.
     *
     * @return the duration
     */
    public Duration getDuration() {

        return Duration.ofMillis(durationMillis);
    }

    /**
     * Reports whether winner applies.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return whether winner applies
     */
    public boolean isWinner(UUID playerId) {

        return winnerId != null

                && winnerId.equals(playerId);
    }

    /**
     * Returns the formatted duration.
     *
     * @return the formatted duration
     */
    public String getFormattedDuration() {

        Duration duration = getDuration();

        return String.format(

                "%02d:%02d:%02d",

                duration.toHours(),

                duration.toMinutesPart(),

                duration.toSecondsPart()
        );
    }
}
