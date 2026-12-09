
package ui.match.cardDisplayer;

import model.Card;
import ui.noir.NoirTheme;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents the card group renderer.
 * Extends <code>JPanel</code>.
 */
abstract class CardGroupRenderer extends JPanel {

    /** Side padding stored as <code>int</code>. */
    private static final int SIDE_PADDING = 12;

    /** Top padding stored as <code>int</code>. */
    private static final int TOP_PADDING = 32;

    /** Bottom padding stored as <code>int</code>. */
    private static final int BOTTOM_PADDING = 8;

    /** Header font stored as <code>Font</code>. */
    private static final Font HEADER_FONT =
            new Font("Georgia", Font.BOLD, 11);

    /** Card height stored as <code>int</code>. */
    private final int cardHeight;

    /** Card width stored as <code>int</code>. */
    private final int cardWidth;

    /** Min step stored as <code>int</code>. */
    private int minStep;

    /** Cards stored as <code>List&lt;Card&gt;</code>. */
    private final List<Card> cards =
            new ArrayList<>();

    /** Renderers stored as <code>List&lt;CardRenderer&gt;</code>. */
    private final List<CardRenderer> renderers =
            new ArrayList<>();

    /** Selected card stored as <code>CardRenderer</code>. */
    private CardRenderer selectedCard = null;

    /**
     * Creates a new <code>CardGroupRenderer</code>.
     *
     * @param cardHeight card height (<code>int</code>)
     * @param cardWidth card width (<code>int</code>)
     * @param minStep min step (<code>int</code>)
     */
    protected CardGroupRenderer(
            int cardHeight,
            int cardWidth,
            int minStep
    ) {

        this.cardHeight = cardHeight;

        this.cardWidth = cardWidth;

        this.minStep = Math.max(
                1,
                Math.min(minStep, cardWidth)
        );

        setLayout(null);

        setOpaque(false);
    }

    // ROTATION

    /**
     * Returns the result of the rotation operation.
     *
     * @param index index (<code>int</code>)
     * @param total total (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    protected abstract int rotation(
            int index,
            int total
    );

    /**
     * Returns the result of the vertical offset operation.
     *
     * @param index index (<code>int</code>)
     * @param total total (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    protected int verticalOffset(
            int index,
            int total
    ) {

        return 0;
    }

    /**
     * Returns the result of the card position operation.
     *
     * @param index index (<code>int</code>)
     * @param total total (<code>int</code>)
     * @param step step (<code>int</code>)
     * @return the resulting <code>Point</code> value
     */
    protected Point cardPosition(
            int index,
            int total,
            int step
    ) {

        return new Point(
                index * step,
                verticalOffset(index, total)
        );
    }

    /**
     * Returns the card width.
     * Reads <code>cardWidth</code>.
     *
     * @return the card width
     */
    protected int getCardWidth() {
        return cardWidth;
    }

    /**
     * Returns the card height.
     * Reads <code>cardHeight</code>.
     *
     * @return the card height
     */
    protected int getCardHeight() {
        return cardHeight;
    }

    // CATEGORY HEADER

    /**
     * Returns the category title.
     *
     * @return the category title
     */
    protected String getCategoryTitle() {
        return "EVIDENCE";
    }

    /**
     * Returns the category accent.
     * Reads <code>NoirTheme.GOLD</code>.
     *
     * @return the category accent
     */
    protected Color getCategoryAccent() {
        return NoirTheme.GOLD;
    }

    // PAINT CATEGORY

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override
    protected void paintComponent(Graphics graphics) {

        super.paintComponent(graphics);

        if (cards.isEmpty()) return;

        Graphics2D g2 =
                (Graphics2D) graphics.create();

        try {

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON
            );

            String title = getCategoryTitle()
                    + " \u00B7 " + cards.size();

            g2.setFont(HEADER_FONT);

            FontMetrics fm = g2.getFontMetrics();

            int textX = (getWidth()
                    - fm.stringWidth(title)) / 2;

            int textY = 15;

            Color accent = getCategoryAccent();

            // CATEGORY TITLE

            g2.setColor(accent);

            g2.drawString(
                    title,
                    textX,
                    textY
            );

            // DECORATIVE DIVIDER

            int lineY = 23;

            int left = SIDE_PADDING;

            int right = getWidth() - SIDE_PADDING;

            if (right <= left) return;

            int center = getWidth() / 2;

            g2.setPaint(new GradientPaint(

                    left,
                    lineY,

                    new Color(
                            accent.getRed(),
                            accent.getGreen(),
                            accent.getBlue(),
                            20
                    ),

                    center,
                    lineY,

                    accent
            ));

            g2.drawLine(
                    left,
                    lineY,
                    center,
                    lineY
            );

            g2.setPaint(new GradientPaint(

                    center,
                    lineY,

                    accent,

                    right,
                    lineY,

                    new Color(
                            accent.getRed(),
                            accent.getGreen(),
                            accent.getBlue(),
                            20
                    )
            ));

            g2.drawLine(
                    center,
                    lineY,
                    right,
                    lineY
            );

        } finally {

            g2.dispose();
        }
    }

    // SET CARDS

    /**
     * Sets the cards.
     *
     * @param cards cards (<code>List&lt;Card&gt;</code>)
     */
    public void setCards(List<Card> cards) {

        List<Card> newCards = new ArrayList<>(
                cards == null
                        ? List.of()
                        : cards
        );

        Card previouslySelected =
                getSelectedCard();

        selectedCard = null;

        this.cards.clear();

        this.cards.addAll(newCards);

        removeAll();

        renderers.clear();

        for (int i = 0; i < newCards.size(); i++) {

            int degrees = rotation(
                    i,
                    newCards.size()
            );

            Card card = newCards.get(i);

            try {

                CardRenderer renderer =
                        createCardRenderer(
                                card,
                                degrees
                        );

                renderer.setGroup(this);

                renderers.add(renderer);

                add(renderer);

            } catch (IOException exception) {

                throw new IllegalStateException(

                        "Cannot render card "
                                + card.getNameToRender(),

                        exception
                );
            }
        }

        // RESTORE PREVIOUS SELECTION

        for (CardRenderer renderer : renderers) {

            if (renderer.getCard()
                    == previouslySelected) {

                renderer.setSelected(true);

                break;
            }
        }

        // CARD OVERLAPPING ORDER

        for (int i = 0; i < renderers.size(); i++) {

            setComponentZOrder(
                    renderers.get(i),
                    0
            );
        }

        revalidate();

        repaint();
    }

    // CREATE CARD RENDERER

    /**
     * Creates the card renderer.
     *
     * @param card card (<code>Card</code>)
     * @param degrees degrees (<code>int</code>)
     * @return the resulting <code>CardRenderer</code> value
     * @throws IOException if an input or output operation fails
     */
    private CardRenderer createCardRenderer(
            Card card,
            int degrees
    ) throws IOException {

        return new CardRenderer(
                card,
                cardHeight,
                cardWidth,
                degrees
        );
    }

    // CARD SPACING

    /**
     * Sets the min step.
     *
     * @param minStep min step (<code>int</code>)
     */
    public void setMinStep(int minStep) {

        this.minStep = Math.max(
                1,
                Math.min(minStep, cardWidth)
        );

        revalidate();

        repaint();
    }

    /**
     * Returns the min step.
     * Reads <code>minStep</code>.
     *
     * @return the min step
     */
    public int getMinStep() {
        return minStep;
    }

    /**
     * Returns the cards.
     *
     * @return the cards
     */
    public List<Card> getCards() {

        return new ArrayList<>(cards);
    }

    // CARD SELECTION

    /**
     * Returns the selected card.
     *
     * @return the selected card
     */
    public Card getSelectedCard() {

        return selectedCard == null
                ? null
                : selectedCard.getCard();
    }

    /**
     * Selects the card.
     * Delegates to <code>setCardSelected</code>.
     *
     * @param clicked clicked (<code>CardRenderer</code>)
     */
    public void selectCard(CardRenderer clicked) {

        setCardSelected(
                clicked,
                selectedCard != clicked
        );
    }

    /**
     * Sets the card selected.
     *
     * @param renderer renderer (<code>CardRenderer</code>)
     * @param selected selected (<code>boolean</code>)
     */
    void setCardSelected(
            CardRenderer renderer,
            boolean selected
    ) {

        if (!renderers.contains(renderer)) {
            return;
        }

        if (selected) {

            if (selectedCard != null
                    && selectedCard != renderer) {

                selectedCard.applySelected(false);
            }

            selectedCard = renderer;

            renderer.applySelected(true);

        } else if (selectedCard == renderer) {

            selectedCard = null;

            renderer.applySelected(false);
        }

        repaint();
    }

    // NATURAL WIDTH

    /**
     * Returns the natural width.
     *
     * @return the natural width
     */
    public int getNaturalWidth() {

        if (cards.isEmpty()) {
            return 0;
        }

        return cards.size() * cardWidth
                + SIDE_PADDING * 2;
    }

    // MINIMUM WIDTH

    /**
     * Returns the minimum width.
     *
     * @return the minimum width
     */
    public int getMinimumWidth() {

        if (cards.isEmpty()) {
            return 0;
        }

        return cardWidth
                + (cards.size() - 1) * minStep
                + SIDE_PADDING * 2;
    }

    /**
     * Returns the preferred size.
     *
     * @return the preferred size
     */
    @Override
    public Dimension getPreferredSize() {

        return new Dimension(

                getNaturalWidth(),

                cardHeight
                        + TOP_PADDING
                        + BOTTOM_PADDING
        );
    }

    /**
     * Reports whether optimized drawing enabled applies.
     *
     * @return whether optimized drawing enabled applies
     */
    @Override
    public boolean isOptimizedDrawingEnabled() {

        return false;
    }

    // CARD LAYOUT

    /**
     * Performs the do layout operation.
     */
    @Override
    public void doLayout() {

        int total = renderers.size();

        if (total == 0) return;

        int availableWidth = Math.max(

                0,

                getWidth() - SIDE_PADDING * 2
        );

        int step;

        if (total == 1) {

            step = 0;

        } else {

            step = Math.max(

                    1,

                    Math.min(

                            cardWidth,

                            (availableWidth - cardWidth)
                                    / (total - 1)
                    )
            );
        }

        int visibleWidth = cardWidth
                + (total - 1) * step;

        int startX = (getWidth()
                - visibleWidth) / 2;

        for (int i = 0; i < total; i++) {

            Point position = cardPosition(
                    i,
                    total,
                    step
            );

            int x = startX + position.x;

            int y = TOP_PADDING + position.y;

            renderers.get(i).setBounds(

                    x - 100,

                    y - 150,

                    cardWidth + 200,

                    cardHeight + 300
            );
        }
    }
}
