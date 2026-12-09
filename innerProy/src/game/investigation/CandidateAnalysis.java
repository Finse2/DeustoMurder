// En esta clase ha colaborado ChatGPT.
package game.investigation;

import java.util.*;
import static game.investigation.EvidenceKey.Kind;

/**
 * Enumerates logically possible triples from recorded exclusions.
 * The frequencies are uniform shares of the remaining triples, not calibrated
 * probabilities and not the result of reading any concealed game state.
 */
public final class CandidateAnalysis {
    private CandidateAnalysis() {}

    public record Result(long count, Map<EvidenceKey, Long> occurrences,
                         List<CaseTheory> examples, long unfilteredCount) {
        public Result {
            occurrences = Map.copyOf(occurrences);
            examples = List.copyOf(examples);
        }
        public double share(EvidenceKey card) {
            return count == 0 ? 0 : occurrences.getOrDefault(card, 0L) / (double) count;
        }
        public boolean contradictory() { return count == 0; }
        public Optional<EvidenceKey> forced(Kind kind) {
            if (count == 0) return Optional.empty();
            return occurrences.entrySet().stream()
                    .filter(e -> e.getKey().kind() == kind && e.getValue() == count)
                    .map(Map.Entry::getKey).findFirst();
        }
    }

    public static Result analyze(CaseNotebook.View view, int sampleLimit) {
        Objects.requireNonNull(view);
        if (sampleLimit < 0 || sampleLimit > 500)
            throw new IllegalArgumentException("Example limit out of range");

        EnumMap<Kind, List<EvidenceKey>> options = new EnumMap<>(Kind.class);
        for (Kind kind : Kind.values()) options.put(kind, new ArrayList<>());
        Map<EvidenceKey, Long> occurrences = new LinkedHashMap<>();
        for (EvidenceKey key : view.catalogue()) {
            occurrences.put(key, 0L);
            if (!view.excluded(key)) options.get(key.kind()).add(key);
        }

        long unfiltered = (long) options.get(Kind.SUSPECT).size()
                * options.get(Kind.WEAPON).size() * options.get(Kind.ROOM).size();
        long count = 0;
        List<CaseTheory> examples = new ArrayList<>();
        Set<CaseTheory> ruledOut = view.annotations().refuted();
        for (EvidenceKey suspect : options.get(Kind.SUSPECT)) {
            for (EvidenceKey weapon : options.get(Kind.WEAPON)) {
                for (EvidenceKey room : options.get(Kind.ROOM)) {
                    CaseTheory theory = new CaseTheory(suspect, weapon, room);
                    if (ruledOut.contains(theory)) continue;
                    count++;
                    occurrences.merge(suspect, 1L, Long::sum);
                    occurrences.merge(weapon, 1L, Long::sum);
                    occurrences.merge(room, 1L, Long::sum);
                    if (examples.size() < sampleLimit) examples.add(theory);
                }
            }
        }
        return new Result(count, occurrences, examples, unfiltered);
    }
}
