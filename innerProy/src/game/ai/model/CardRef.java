package game.ai.model;

import java.util.Objects;

/**
 * Represents the data record for card ref.
 * @param kind kind (<code>CardKind</code>)
 * @param name name (<code>String</code>)
 */
public record CardRef(CardKind kind, String name) {
    /**
     * Creates a new <code>CardRef</code>.
     *
     * @param kind kind (<code>CardKind</code>)
     * @param name name (<code>String</code>)
     */
    public CardRef(CardKind kind, String name) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.name = Objects.requireNonNull(name, "name").strip();
        if (this.name.isEmpty()) {
            throw new IllegalArgumentException("Empty card name");
        }
    }
}
