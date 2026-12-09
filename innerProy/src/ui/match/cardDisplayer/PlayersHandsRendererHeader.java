
package ui.match.cardDisplayer;

import model.Actor;
import model.Card;
import model.Room;
import model.Weapon;
import ui.noir.NoirTheme;

import java.awt.Color;
import java.util.Objects;

/**
 * Represents the data record for players hands renderer header.
 * @param header header (<code>Class&lt;? extends Card&gt;</code>)
 * @param maxRotationDegrees max rotation degrees (<code>Integer</code>)
 */
public record PlayersHandsRendererHeader(
        Class<? extends Card> header,
        Integer maxRotationDegrees
) {

    /**
     * Creates a new <code>PlayersHandsRendererHeader</code>.
     *
     * @param header header (<code>Class&lt;? extends Card&gt;</code>)
     * @param maxRotationDegrees max rotation degrees (<code>Integer</code>)
     */
    public PlayersHandsRendererHeader {

        Objects.requireNonNull(header);

        if (maxRotationDegrees != null) {

            maxRotationDegrees = Math.max(
                    0, Math.min(20, maxRotationDegrees)
            );
        }
    }

    // MANUAL ROTATION

    /**
     * Creates a new <code>PlayersHandsRendererHeader</code>.
     *
     * @param header header (<code>Class&lt;? extends Card&gt;</code>)
     * @param maxRotationDegrees max rotation degrees (<code>int</code>)
     */
    public PlayersHandsRendererHeader(
            Class<? extends Card> header,
            int maxRotationDegrees
    ) {

        this(header, Integer.valueOf(maxRotationDegrees));
    }

    // STRAIGHT DISTRIBUTION

    /**
     * Creates a new <code>PlayersHandsRendererHeader</code>.
     *
     * @param header header (<code>Class&lt;? extends Card&gt;</code>)
     */
    public PlayersHandsRendererHeader(
            Class<? extends Card> header
    ) {

        this(header, 0);
    }

    /**
     * Creates a new <code>PlayersHandsRendererHeader</code>.
     */
    public PlayersHandsRendererHeader() {
        this(Card.class);
    }

    // AUTOMATIC ROTATION

    /**
     * Returns the result of the auto rotate operation.
     *
     * @return the result of the check
     */
    public boolean autoRotate() {
        return maxRotationDegrees == null;
    }

    /**
     * Returns the display name.
     *
     * @return the display name
     */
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

    /**
     * Returns the accent color.
     *
     * @return the accent color
     */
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

    /**
     * Returns the background color.
     *
     * @return the background color
     */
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
