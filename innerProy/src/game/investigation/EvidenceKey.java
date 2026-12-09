// En esta clase ha colaborado ChatGPT.
package game.investigation;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Objects;

/** A typed identity: cards from different categories never compare as equal. */
public record EvidenceKey(Kind kind, String name) implements Comparable<EvidenceKey> {
    public enum Kind { SUSPECT, WEAPON, ROOM }

    public EvidenceKey {
        Objects.requireNonNull(kind, "kind");
        name = Objects.requireNonNull(name, "name").strip();
        if (name.isBlank() || name.length() > 160 || name.indexOf('\n') >= 0
                || name.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Invalid evidence name");
        }
    }

    /** Accent-insensitive search, without altering the identity of a card. */
    public static String normalize(String value) {
        return Normalizer.normalize(Objects.requireNonNullElse(value, ""),
                        Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).strip();
    }

    @Override public int compareTo(EvidenceKey other) {
        int comparison = kind.compareTo(other.kind);
        if (comparison != 0) return comparison;
        comparison = normalize(name).compareTo(normalize(other.name));
        return comparison != 0 ? comparison : name.compareTo(other.name);
    }

    @Override public String toString() { return name; }
}
