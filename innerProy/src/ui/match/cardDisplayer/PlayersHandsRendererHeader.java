
package ui.match.cardDisplayer;

import model.Actor;
import model.Card;
import model.Room;
import model.Weapon;
import ui.noir.NoirTheme;

import java.awt.Color;
import java.util.Objects;

public record PlayersHandsRendererHeader(
        Class<? extends Card> header,
        Integer maxRotationDegrees
) {

    public PlayersHandsRendererHeader {

        Objects.requireNonNull(header);

        if (maxRotationDegrees != null) {

            maxRotationDegrees = Math.max(
                    0, Math.min(20, maxRotationDegrees)
            );
        }
    }

    // MANUAL ROTATION

    public PlayersHandsRendererHeader(
            Class<? extends Card> header,
            int maxRotationDegrees
    ) {

        this(header, Integer.valueOf(maxRotationDegrees));
    }

    // STRAIGHT DISTRIBUTION

    public PlayersHandsRendererHeader(
            Class<? extends Card> header
    ) {

        this(header, 0);
    }

    public PlayersHandsRendererHeader() {
        this(Card.class);
    }

    // AUTOMATIC ROTATION

    public boolean autoRotate() {
        return maxRotationDegrees == null;
    }

    public String getDisplayName() {

        if (Actor.class.isAssignableFrom(header)) {
            return "SUSPECTS";
        }

        if (Weapon.class.isAssignableFrom(header)) {
            return "WEAPONS";
        }

        if (Room.class.isAssignableFrom(header)) {
            return "LOCATIONS";
        }

        return "EVIDENCE";
    }

    public Color getAccentColor() {

        if (Actor.class.isAssignableFrom(header)) {
            return NoirTheme.SUSPECT_ACCENT;
        }

        if (Weapon.class.isAssignableFrom(header)) {
            return NoirTheme.WEAPON_ACCENT;
        }

        if (Room.class.isAssignableFrom(header)) {
            return NoirTheme.LOCATION_ACCENT;
        }

        return NoirTheme.GOLD;
    }

    public Color getBackgroundColor() {

        if (Actor.class.isAssignableFrom(header)) {
            return NoirTheme.SUSPECT_CARD;
        }

        if (Weapon.class.isAssignableFrom(header)) {
            return NoirTheme.WEAPON_CARD;
        }

        if (Room.class.isAssignableFrom(header)) {
            return NoirTheme.LOCATION_CARD;
        }

        return NoirTheme.SURFACE;
    }
}
