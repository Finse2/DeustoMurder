
package ui.match.cardDisplayer;

import model.Card;

import java.awt.Point;
import java.util.List;
import java.awt.Color;

public class PlayersHandsRendererCategory
        extends CardGroupRenderer {

    private static final int MAX_AUTO_ROTATION = 8;

    private final PlayersHandsRendererHeader header;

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

    @Override
    public int getNaturalWidth() {

        return super.getNaturalWidth();
    }

    // CARD SPACING

    @Override
    public void setMinStep(int minStep) {

        List<Card> currentCards =
                List.copyOf(getCards());

        super.setMinStep(minStep);

        setCards(currentCards);
    }

    @Override
    protected String getCategoryTitle() {

        return header.getDisplayName();
    }

    @Override
    protected Color getCategoryAccent() {

        return header.getAccentColor();
    }

    public PlayersHandsRendererHeader getHeader() {

        return header;
    }
}
