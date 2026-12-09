// En esta clase ha colaborado ChatGPT.
package game.investigation;

import java.util.*;
import static game.investigation.EvidenceKey.Kind;

/**
 * Session-local detective notebook. Authoritative public clues are stored
 * separately from user annotations, and never removed by undo or import.
 * The notebook does not have access to opponents' cards or the solution.
 */
public final class CaseNotebook {
    public enum Mark { UNKNOWN, SUSPECTED, EXCLUDED }
    public static final int MAX_NOTE_LENGTH = 16_000;
    private static final int MAX_UNDO = 100;
    private static final int MAX_CARDS = 150;
    private static final int MAX_REFUTATIONS = 20_000;

    public record Snapshot(Map<EvidenceKey, Mark> marks,
                           Set<CaseTheory> refuted,
                           String notes) {
        public Snapshot {
            marks = Map.copyOf(marks);
            refuted = Set.copyOf(refuted);
            notes = Objects.requireNonNull(notes);
            if (notes.length() > MAX_NOTE_LENGTH)
                throw new IllegalArgumentException("Notes are too long");
            if (refuted.size() > MAX_REFUTATIONS)
                throw new IllegalArgumentException("Too many theories");
        }
    }

    public record View(List<EvidenceKey> catalogue,
                       Set<EvidenceKey> publicCards,
                       Snapshot annotations,
                       long revision) {
        public View {
            catalogue = List.copyOf(catalogue);
            publicCards = Set.copyOf(publicCards);
            Objects.requireNonNull(annotations);
        }
        public Mark mark(EvidenceKey card) {
            return publicCards.contains(card) ? Mark.EXCLUDED
                    : annotations.marks().getOrDefault(card, Mark.UNKNOWN);
        }
        public boolean excluded(EvidenceKey card) {
            return mark(card) == Mark.EXCLUDED;
        }
    }

    private final List<EvidenceKey> catalogue;
    private final Set<EvidenceKey> known;
    private Set<EvidenceKey> publicCards = Set.of();
    private Snapshot current = new Snapshot(Map.of(), Set.of(), "");
    private final Deque<Snapshot> undo = new ArrayDeque<>();
    private final Deque<Snapshot> redo = new ArrayDeque<>();
    private long revision;

    public CaseNotebook(Collection<EvidenceKey> cards) {
        Objects.requireNonNull(cards);
        TreeSet<EvidenceKey> sorted = new TreeSet<>(cards);
        if (sorted.isEmpty() || sorted.size() > MAX_CARDS
                || sorted.size() != cards.size())
            throw new IllegalArgumentException("Invalid catalogue");
        for (Kind kind : Kind.values()) {
            if (sorted.stream().noneMatch(c -> c.kind() == kind))
                throw new IllegalArgumentException("Missing category " + kind);
        }
        catalogue = List.copyOf(sorted);
        known = Set.copyOf(sorted);
    }

    public synchronized View view() {
        return new View(catalogue, publicCards, current, revision);
    }

    public synchronized void setPublicCards(Collection<EvidenceKey> cards) {
        Set<EvidenceKey> next = Set.copyOf(cards);
        for (EvidenceKey card : next) requireCard(card);
        if (!next.equals(publicCards)) {
            publicCards = next;
            revision++;
        }
    }

    public synchronized void mark(EvidenceKey card, Mark mark) {
        requireCard(card);
        Objects.requireNonNull(mark);
        if (publicCards.contains(card))
            throw new IllegalArgumentException("Public evidence is already excluded");
        Map<EvidenceKey, Mark> marks = new LinkedHashMap<>(current.marks());
        if (mark == Mark.UNKNOWN) marks.remove(card);
        else marks.put(card, mark);
        replace(new Snapshot(marks, current.refuted(), current.notes()));
    }

    /** An observed refutation rules out the exact triple, not every card in it. */
    public synchronized void refute(CaseTheory theory) {
        requireTheory(theory);
        Set<CaseTheory> next = new LinkedHashSet<>(current.refuted());
        next.add(theory);
        replace(new Snapshot(current.marks(), next, current.notes()));
    }

    public synchronized void removeRefutation(CaseTheory theory) {
        requireTheory(theory);
        Set<CaseTheory> next = new LinkedHashSet<>(current.refuted());
        next.remove(theory);
        replace(new Snapshot(current.marks(), next, current.notes()));
    }

    public synchronized void setNotes(String notes) {
        replace(new Snapshot(current.marks(), current.refuted(), notes));
    }

    public synchronized void reset() {
        replace(new Snapshot(Map.of(), Set.of(), ""));
    }

    /** Imported annotations must refer to the current catalogue. */
    public synchronized void importAnnotations(Snapshot snapshot) {
        Objects.requireNonNull(snapshot);
        snapshot.marks().keySet().forEach(this::requireCard);
        snapshot.refuted().forEach(this::requireTheory);
        Map<EvidenceKey, Mark> clean = new LinkedHashMap<>(snapshot.marks());
        clean.values().removeIf(mark -> mark == Mark.UNKNOWN);
        replace(new Snapshot(clean, snapshot.refuted(), snapshot.notes()));
    }

    public synchronized boolean canUndo() { return !undo.isEmpty(); }
    public synchronized boolean canRedo() { return !redo.isEmpty(); }

    public synchronized boolean undo() {
        if (undo.isEmpty()) return false;
        redo.push(current);
        current = undo.pop();
        revision++;
        return true;
    }

    public synchronized boolean redo() {
        if (redo.isEmpty()) return false;
        pushUndo(current);
        current = redo.pop();
        revision++;
        return true;
    }

    private void replace(Snapshot next) {
        if (next.equals(current)) return;
        pushUndo(current);
        current = next;
        redo.clear();
        revision++;
    }

    private void pushUndo(Snapshot state) {
        undo.push(state);
        while (undo.size() > MAX_UNDO) undo.removeLast();
    }

    private void requireTheory(CaseTheory theory) {
        Objects.requireNonNull(theory).cards().forEach(this::requireCard);
    }

    private void requireCard(EvidenceKey card) {
        if (!known.contains(Objects.requireNonNull(card)))
            throw new IllegalArgumentException("Unknown card: " + card);
    }
}
