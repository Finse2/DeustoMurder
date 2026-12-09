package game.ai.model;

import java.util.List;
import java.util.Objects;

/**
 * Represents the data record for theory.
 * @param actor actor (<code>CardRef</code>)
 * @param weapon weapon (<code>CardRef</code>)
 * @param room room (<code>CardRef</code>)
 */
public record Theory(CardRef actor, CardRef weapon, CardRef room) {
    /**
     * Creates a new <code>Theory</code>.
     *
     * @param actor actor (<code>CardRef</code>)
     * @param weapon weapon (<code>CardRef</code>)
     * @param room room (<code>CardRef</code>)
     */
    public Theory {
        requireKind(actor, CardKind.ACTOR);
        requireKind(weapon, CardKind.WEAPON);
        requireKind(room, CardKind.ROOM);
    }
    /**
     * Performs the require kind operation.
     *
     * @param card card (<code>CardRef</code>)
     * @param kind kind (<code>CardKind</code>)
     */
    private static void requireKind(CardRef card, CardKind kind) {
        if (Objects.requireNonNull(card).kind() != kind)
            throw new IllegalArgumentException("Expected " + kind);
    }
    /**
     * Returns the result of <code>List.of</code>.
     *
     * @return the resulting <code>List&lt;CardRef&gt;</code> value
     */
    public List<CardRef> cards() { return List.of(actor, weapon, room); }
}
