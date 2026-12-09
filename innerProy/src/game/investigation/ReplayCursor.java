// En esta clase ha colaborado ChatGPT.
package game.investigation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A deterministic cursor over a filtered, immutable history.
 * It does not submit actions, change turns, or move game pieces.
 */
public final class ReplayCursor {
    private List<TimelineEvent> events = List.of();
    private int index = -1;

    public void replace(List<TimelineEvent> replacement) {
        int previous = current().map(TimelineEvent::sequence).orElse(-1);
        events = List.copyOf(Objects.requireNonNull(replacement));
        if (events.isEmpty()) {
            index = -1;
            return;
        }
        index = 0;
        for (int i = 0; i < events.size(); i++) {
            if (events.get(i).sequence() == previous) {
                index = i;
                return;
            }
        }
    }

    public Optional<TimelineEvent> current() {
        return index < 0 || index >= events.size()
                ? Optional.empty() : Optional.of(events.get(index));
    }

    public int index() { return index; }
    public int size() { return events.size(); }

    public boolean seek(int position) {
        if (position < 0 || position >= events.size()) return false;
        index = position;
        return true;
    }

    public boolean next() { return seek(index + 1); }
    public boolean previous() { return seek(index - 1); }
    public boolean atEnd() { return index < 0 || index == events.size() - 1; }
}
