// En esta clase ha colaborado ChatGPT.
package game.investigation;

import game.history.GameEvent;
import java.time.Duration;
import java.util.*;

/**
 * Counts observed history events, not lifetime statistics.
 * Accusations may have both a submitted event and a result event; only the
 * result events are used for success rates, avoiding double counting.
 */
public final class MatchAnalytics {
    private MatchAnalytics() {}

    public record PlayerReport(String player, int events, int turns,
                               int moves, int suggestions, int refutations,
                               int correct, int incorrect) {
        public int resolvedAccusations() { return correct + incorrect; }
        public OptionalDouble accusationAccuracy() {
            return resolvedAccusations() == 0 ? OptionalDouble.empty()
                    : OptionalDouble.of(correct / (double) resolvedAccusations());
        }
    }

    public record ActivityBin(int first, int last, int moves,
                              int suggestions, int results, int other) {
        public int total() { return moves + suggestions + results + other; }
    }

    public record Report(int events, Duration observedDuration,
                         List<PlayerReport> players, List<ActivityBin> activity,
                         Map<GameEvent.Type, Long> eventCounts) {
        public Report {
            players = List.copyOf(players);
            activity = List.copyOf(activity);
            eventCounts = Map.copyOf(eventCounts);
        }
        public long count(GameEvent.Type type) {
            return eventCounts.getOrDefault(type, 0L);
        }
    }

    private static final class Counter {
        int events, turns, moves, suggestions, refutations, correct, incorrect;
        void add(GameEvent.Type type) {
            events++;
            switch (type) {
                case TURN_STARTED -> turns++;
                case PLAYER_MOVED -> moves++;
                case SUGGESTION_MADE -> suggestions++;
                case SUGGESTION_REFUTED -> refutations++;
                case ACCUSATION_CORRECT -> correct++;
                case ACCUSATION_INCORRECT -> incorrect++;
                default -> { }
            }
        }
        PlayerReport report(String name) {
            return new PlayerReport(name, events, turns, moves, suggestions,
                    refutations, correct, incorrect);
        }
    }

    public static Report analyze(MatchTimeline timeline, int targetBins) {
        if (targetBins < 1 || targetBins > 60)
            throw new IllegalArgumentException("Invalid bin count");
        List<TimelineEvent> events = timeline.events();
        Map<String, Counter> players = new LinkedHashMap<>();
        for (TimelineEvent event : events) {
            // Null IDs sometimes identify named players in legacy histories;
            // System/empty labels are excluded from the player table.
            if (event.playerId() == null && (event.player().isBlank()
                    || event.player().equalsIgnoreCase("System"))) continue;
            players.computeIfAbsent(event.displayPlayer(), unused -> new Counter())
                    .add(event.type());
        }

        List<PlayerReport> reports = players.entrySet().stream()
                .map(entry -> entry.getValue().report(entry.getKey()))
                .sorted(Comparator.comparing(PlayerReport::player,
                        String.CASE_INSENSITIVE_ORDER)).toList();

        List<ActivityBin> bins = new ArrayList<>();
        int width = Math.max(1, (int) Math.ceil(events.size() / (double) targetBins));
        for (int start = 0; start < events.size(); start += width) {
            int end = Math.min(events.size(), start + width);
            int moves = 0, suggestions = 0, results = 0, other = 0;
            for (int index = start; index < end; index++) {
                switch (events.get(index).type()) {
                    case PLAYER_MOVED -> moves++;
                    case SUGGESTION_MADE -> suggestions++;
                    case ACCUSATION_CORRECT, ACCUSATION_INCORRECT -> results++;
                    default -> other++;
                }
            }
            bins.add(new ActivityBin(start + 1, end, moves, suggestions, results, other));
        }
        return new Report(events.size(), timeline.observedDuration(), reports,
                bins, timeline.counts());
    }
}
