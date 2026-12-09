// En esta clase ha colaborado ChatGPT.
package game.investigation;

import game.history.GameEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** Read-only snapshot of the recording order; importing a file cannot alter a match. */
public final class MatchTimeline {
    private final List<TimelineEvent> events;

    public MatchTimeline(List<GameEvent> history) {
        Objects.requireNonNull(history);
        List<TimelineEvent> copied = new ArrayList<>(history.size());
        for (int i = 0; i < history.size(); i++)
            copied.add(TimelineEvent.from(i + 1, history.get(i)));
        events = List.copyOf(copied);
    }

    public List<TimelineEvent> events() { return events; }

    public record Filter(String query, GameEvent.Type type, String player,
                         int firstSequence, int lastSequence) {
        public Filter {
            query = EvidenceKey.normalize(query);
            if (firstSequence < 1 || lastSequence < firstSequence)
                throw new IllegalArgumentException("Invalid event interval");
        }

        public static Filter all() {
            return new Filter("", null, null, 1, Integer.MAX_VALUE);
        }
    }

    /** The filter preserves sequence IDs so the UI can retain selection. */
    public List<TimelineEvent> filter(Filter filter) {
        Objects.requireNonNull(filter);
        String[] words = filter.query().isBlank() ? new String[0]
                : filter.query().split("\\s+");
        return events.stream()
                .filter(event -> event.sequence() >= filter.firstSequence()
                        && event.sequence() <= filter.lastSequence())
                .filter(event -> filter.type() == null || event.type() == filter.type())
                .filter(event -> filter.player() == null
                        || filter.player().equals(event.displayPlayer()))
                .filter(event -> {
                    String searchable = EvidenceKey.normalize(event.displayPlayer()
                            + " " + event.type().name().replace('_', ' ')
                            + " " + event.description());
                    return Arrays.stream(words).allMatch(searchable::contains);
                }).toList();
    }

    public List<String> players() {
        return events.stream().map(TimelineEvent::displayPlayer)
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    public Optional<TimelineEvent> event(int sequence) {
        return sequence < 1 || sequence > events.size()
                ? Optional.empty() : Optional.of(events.get(sequence - 1));
    }

    public Duration observedDuration() {
        Optional<Instant> earliest = events.stream()
                .map(TimelineEvent::timestamp).min(Instant::compareTo);
        Optional<Instant> latest = events.stream()
                .map(TimelineEvent::timestamp).max(Instant::compareTo);
        return earliest.isEmpty() ? Duration.ZERO
                : Duration.between(earliest.orElseThrow(), latest.orElseThrow());
    }

    public Map<GameEvent.Type, Long> counts() {
        return events.stream().collect(Collectors.groupingBy(TimelineEvent::type,
                () -> new EnumMap<>(GameEvent.Type.class), Collectors.counting()));
    }
}
