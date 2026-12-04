package game.ai.model;

import java.util.Objects;

public record CardRef(CardKind kind, String name) {
    public CardRef {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
        name = name.strip();
        if (name.isEmpty()) throw new IllegalArgumentException("Empty card name");
    }
}
