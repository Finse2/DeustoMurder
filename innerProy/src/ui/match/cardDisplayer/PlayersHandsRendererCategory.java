
package ui.match.cardDisplayer;

import model.Card;

import java.awt.Point;
import java.util.List;
import java.awt.Color;

/**
 * Represents the players hands renderer category.
 * Extends <code>CardGroupRenderer</code>.
 */
public class PlayersHandsRendererCategory
        extends CardGroupRenderer {

    /** Max auto rotation stored as <code>int</code>. */
    private static final int MAX_AUTO_ROTATION = 8;

    /** Header stored as <code>PlayersHandsRendererHeader</code>. */
    private final PlayersHandsRendererHeader header;

    /**
     * Creates a new <code>PlayersHandsRendererCategory</code>.
     *
     * @param header header (<code>PlayersHandsRendererHeader</code>)
     * @param cards cards (<code>List&lt;Card&gt;</code>)
     * @param cardHeight card height (<code>int</code>)
     * @param cardWidth card width (<code>int</code>)
     * @param minStep min step (<code>int</code>)
     */
    public PlayersHandsRendererCategory(
            PlayersHandsRendererHeader header,
            List<Card> cards,
            int cardHeight,
            int cardWidth,
            int minStep
    ) {

        super(cardHeight, cardWidth, minStep);

        this.header = header;

        setCards(cards);
    }

    // ROTATION CALCULATION

    /**
     * Returns the max rotation.
     *
     * @param total total (<code>int</code>)
     * @return the max rotation
     */
    private int getMaxRotation(int total) {

        if (total <= 1) {
            return 0;
        }

        if (!header.autoRotate()) {
            return header.maxRotationDegrees();
        }

        double overlap = Math.max(
                0,
                getCardWidth() - getMinStep()
        );

        double stepAngle = Math.toDegrees(
                Math.atan2(
                        overlap,
                        getCardHeight() * 2.5
                )
        );

        return (int) Math.round(
                Math.min(
                        MAX_AUTO_ROTATION,
                        stepAngle * (total - 1) / 2.0
                )
        );
    }

    /**
     * Returns the result of the rotation operation.
     *
     * @param index index (<code>int</code>)
     * @param total total (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    @Override
    protected int rotation(int index, int total) {

        if (total <= 1) {
            return 0;
        }

        double center = (total - 1) / 2.0;

        return (int) Math.round(
                (index - center)
                        / center
                        * getMaxRotation(total)
        );
    }

    // CARD POSITION

    /**
     * Returns the result of the card position operation.
     *
     * @param index index (<code>int</code>)
     * @param total total (<code>int</code>)
     * @param step step (<code>int</code>)
     * @return the resulting <code>Point</code> value
     */
    @Override
    protected Point cardPosition(
            int index,
            int total,
            int step
    ) {

        int maxRotation = getMaxRotation(total);

        if (total <= 1 || maxRotation == 0) {

            return super.cardPosition(
                    index, total, step
            );
        }

        double maxAngle = Math.toRadians(
                maxRotation
        );

        double angle = maxAngle
                * (2.0 * index / (total - 1) - 1.0);

        double radius =
                (total - 1) * step
                        / (2.0 * Math.sin(maxAngle));

        int x = (int) Math.round(
                radius * (
                        Math.sin(angle)
                                + Math.sin(maxAngle)
                )
        );

        int y = (int) Math.round(
                radius * (1.0 - Math.cos(angle))
        );

        // PREVENT EXCESSIVE VERTICAL DISPLACEMENT

        y = Math.min(y, 12);

        return new Point(x, y);
    }

    // NATURAL WIDTH

    /**
     * Returns the natural width.
     * Delegates to <code>super.getNaturalWidth</code>.
     *
     * @return the natural width
     */
    @Override
    public int getNaturalWidth() {

        return super.getNaturalWidth();
    }

    // CARD SPACING

    /**
     * Sets the min step.
     *
     * @param minStep min step (<code>int</code>)
     */
    @Override
    public void setMinStep(int minStep) {

        List<Card> currentCards =
                List.copyOf(getCards());

        super.setMinStep(minStep);

        setCards(currentCards);
    }

    /**
     * Returns the category title.
     * Delegates to <code>header.getDisplayName</code>.
     *
     * @return the category title
     */
    @Override
    protected String getCategoryTitle() {

        return header.getDisplayName();
    }

    /**
     * Returns the category accent.
     * Delegates to <code>header.getAccentColor</code>.
     *
     * @return the category accent
     */
    @Override
    protected Color getCategoryAccent() {

        return header.getAccentColor();
    }

    /**
     * Returns the header.
     * Reads <code>header</code>.
     *
     * @return the header
     */
    public PlayersHandsRendererHeader getHeader() {

        return header;
    }
}
