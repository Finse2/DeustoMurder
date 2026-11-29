
package ui.match.cardDisplayer;

import model.Card;
import ui.noir.NoirTheme;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

abstract class CardGroupRenderer extends JPanel {

    private static final int SIDE_PADDING = 12;

    private static final int TOP_PADDING = 32;

    private static final int BOTTOM_PADDING = 8;

    private static final Font HEADER_FONT =
            new Font("Georgia", Font.BOLD, 11);

    private final int cardHeight;

    private final int cardWidth;

    private int minStep;

    private final List<Card> cards =
            new ArrayList<>();

    private final List<CardRenderer> renderers =
            new ArrayList<>();

    private CardRenderer selectedCard = null;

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

    protected abstract int rotation(
            int index,
            int total
    );

    protected int verticalOffset(
            int index,
            int total
    ) {

        return 0;
    }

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

    protected int getCardWidth() {
        return cardWidth;
    }

    protected int getCardHeight() {
        return cardHeight;
    }

    // CATEGORY HEADER

    protected String getCategoryTitle() {
        return "EVIDENCE";
    }

    protected Color getCategoryAccent() {
        return NoirTheme.GOLD;
    }

    // PAINT CATEGORY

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

    public void setMinStep(int minStep) {

        this.minStep = Math.max(
                1,
                Math.min(minStep, cardWidth)
        );

        revalidate();

        repaint();
    }

    public int getMinStep() {
        return minStep;
    }

    public List<Card> getCards() {

        return new ArrayList<>(cards);
    }

    // CARD SELECTION

    public Card getSelectedCard() {

        return selectedCard == null
                ? null
                : selectedCard.getCard();
    }

    public void selectCard(CardRenderer clicked) {

        setCardSelected(
                clicked,
                selectedCard != clicked
        );
    }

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

    public int getNaturalWidth() {

        if (cards.isEmpty()) {
            return 0;
        }

        return cards.size() * cardWidth
                + SIDE_PADDING * 2;
    }

    // MINIMUM WIDTH

    public int getMinimumWidth() {

        if (cards.isEmpty()) {
            return 0;
        }

        return cardWidth
                + (cards.size() - 1) * minStep
                + SIDE_PADDING * 2;
    }

    @Override
    public Dimension getPreferredSize() {

        return new Dimension(

                getNaturalWidth(),

                cardHeight
                        + TOP_PADDING
                        + BOTTOM_PADDING
        );
    }

    @Override
    public boolean isOptimizedDrawingEnabled() {

        return false;
    }

    // CARD LAYOUT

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
