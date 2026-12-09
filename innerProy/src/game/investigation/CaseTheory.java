// En esta clase ha colaborado ChatGPT.
package game.investigation;

import java.util.List;
import java.util.Objects;

/** A possible solution, not an accusation or access to the hidden solution. */
public record CaseTheory(EvidenceKey suspect, EvidenceKey weapon, EvidenceKey room) {
    public CaseTheory {
        check(suspect, EvidenceKey.Kind.SUSPECT);
        check(weapon, EvidenceKey.Kind.WEAPON);
        check(room, EvidenceKey.Kind.ROOM);
    }

    private static void check(EvidenceKey card, EvidenceKey.Kind expected) {
        if (Objects.requireNonNull(card).kind() != expected)
            throw new IllegalArgumentException("Expected " + expected);
    }

    public List<EvidenceKey> cards() { return List.of(suspect, weapon, room); }

    public String label() {
        return suspect.name() + " / " + weapon.name() + " / " + room.name();
    }
}
