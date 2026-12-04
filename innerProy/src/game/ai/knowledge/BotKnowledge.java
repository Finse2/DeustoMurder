package game.ai.knowledge;

import game.ai.model.*;
import java.util.*;

public final class BotKnowledge {
    private final CardCatalogue catalogue;
    private final Set<CardRef> excluded = new LinkedHashSet<>();
    private final Set<Theory> attempted = new LinkedHashSet<>();
    private final Map<String, Integer> visits = new HashMap<>();

    public BotKnowledge(CardCatalogue catalogue, Collection<CardRef> ownCards, Collection<CardRef> publicClues) {
        this.catalogue = Objects.requireNonNull(catalogue);
        Objects.requireNonNull(ownCards).forEach(this::observeCard);
        Objects.requireNonNull(publicClues).forEach(this::observeCard);
    }
    public synchronized void observeCard(CardRef card) {
        if (!catalogue.contains(card)) throw new IllegalArgumentException("Unknown card: " + card);
        excluded.add(card);
    }
    public synchronized void observeAcceptedSuggestion(Theory theory) {
        if (!catalogue.contains(theory)) throw new IllegalArgumentException("Unknown theory");
        attempted.add(theory);
    }
    public synchronized void observeRoomEntry(String room) {
        if (room != null) visits.merge(room.toLowerCase(Locale.ROOT), 1, Integer::sum);
    }
    public synchronized View view() { return new View(catalogue, excluded, attempted, visits); }

    public record View(CardCatalogue catalogue, Set<CardRef> excluded, Set<Theory> attempted,
                       Map<String, Integer> visits) {
        public View {
            Objects.requireNonNull(catalogue);
            excluded = Set.copyOf(excluded);
            attempted = Set.copyOf(attempted);
            visits = Map.copyOf(visits);
        }
        public List<CardRef> candidates(CardKind kind) {
            return catalogue.cards(kind).stream().filter(c -> !excluded.contains(c)).toList();
        }
        public Optional<Theory> certainTheory() {
            var a = candidates(CardKind.ACTOR); var w = candidates(CardKind.WEAPON); var r = candidates(CardKind.ROOM);
            if (a.size() == 1 && w.size() == 1 && r.size() == 1) return Optional.of(new Theory(a.getFirst(), w.getFirst(), r.getFirst()));
            return Optional.empty();
        }
        public long candidateCount() {
            return (long)candidates(CardKind.ACTOR).size() * candidates(CardKind.WEAPON).size() * candidates(CardKind.ROOM).size();
        }
        public int visits(String room) { return room == null ? 0 : visits.getOrDefault(room.toLowerCase(Locale.ROOT), 0); }
    }
}
