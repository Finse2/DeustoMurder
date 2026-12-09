// En esta clase ha colaborado ChatGPT.
package game.investigation;

import game.history.GameEvent;
import java.time.Instant;
import java.util.Objects;

/**
 * An immutable copy of an event already available in the local history.
 * Sequence is based on recording order rather than unreliable wall-clock order.
 */
public record TimelineEvent(int sequence, Instant timestamp, GameEvent.Type type,
                            Integer playerId, String player, String description) {
    public TimelineEvent {
        if (sequence < 1) throw new IllegalArgumentException("Invalid sequence");
        Objects.requireNonNull(timestamp);
        Objects.requireNonNull(type);
        player = Objects.requireNonNullElse(player, "");
        description = Objects.requireNonNullElse(description, "");
    }

    public String displayPlayer() {
        return player.isBlank() ? "System" : player;
    }

    public static TimelineEvent from(int sequence, GameEvent event) {
        return new TimelineEvent(sequence, event.getTimestamp(), event.getType(),
                event.getPlayerId(), event.getPlayerName(), event.getDescription());
    }
}
