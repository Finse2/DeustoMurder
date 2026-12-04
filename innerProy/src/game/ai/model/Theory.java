package game.ai.model;

import java.util.List;
import java.util.Objects;

public record Theory(CardRef actor, CardRef weapon, CardRef room) {
    public Theory {
        requireKind(actor, CardKind.ACTOR);
        requireKind(weapon, CardKind.WEAPON);
        requireKind(room, CardKind.ROOM);
    }
    private static void requireKind(CardRef card, CardKind kind) {
        if (Objects.requireNonNull(card).kind() != kind)
            throw new IllegalArgumentException("Expected " + kind);
    }
    public List<CardRef> cards() { return List.of(actor, weapon, room); }
}
