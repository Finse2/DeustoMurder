package game.ai.model;

import java.util.Objects;

public record CardRef(CardKind kind, String name) {
    public CardRef(CardKind kind, String name) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.name = Objects.requireNonNull(name, "name").strip();
        if (this.name.isEmpty()) {
            throw new IllegalArgumentException("Empty card name");
        }
    }
}
