package game.ai.model;

import java.util.*;

public final class CardCatalogue {
    private final Map<CardKind, List<CardRef>> groups;
    private final Set<CardRef> cards;

    public CardCatalogue(Collection<CardRef> source) {
        Objects.requireNonNull(source);
        EnumMap<CardKind, List<CardRef>> map = new EnumMap<>(CardKind.class);
        for (CardKind kind : CardKind.values()) map.put(kind, new ArrayList<>());
        LinkedHashSet<CardRef> unique = new LinkedHashSet<>();
        for (CardRef card : source) {
            Objects.requireNonNull(card);
            if (!unique.add(card)) throw new IllegalArgumentException("Duplicate card: " + card);
            map.get(card.kind()).add(card);
        }
        for (CardKind kind : CardKind.values()) {
            if (map.get(kind).isEmpty()) throw new IllegalArgumentException("Missing " + kind);
            map.put(kind, List.copyOf(map.get(kind)));
        }
        groups = Collections.unmodifiableMap(map);
        cards = Collections.unmodifiableSet(unique);
    }
    public List<CardRef> cards(CardKind kind) { return groups.get(Objects.requireNonNull(kind)); }
    public Set<CardRef> all() { return cards; }
    public boolean contains(CardRef card) { return cards.contains(card); }
    public Optional<CardRef> room(String name) {
        if (name == null) return Optional.empty();
        return cards(CardKind.ROOM).stream().filter(c -> c.name().equalsIgnoreCase(name)).findFirst();
    }
    public boolean contains(Theory theory) { return theory.cards().stream().allMatch(cards::contains); }
}
