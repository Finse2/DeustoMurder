package ui.match;

import model.Card;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Represents the players cards renderer.
 * Extends <code>JPanel</code>.
 */
public class PlayersCardsRenderer extends JPanel {

    /** Cards stored as <code>List&lt;Card&gt;</code>. */
    private List<Card> cards;
    /** Renderers stored as <code>List&lt;CardRenderer&gt;</code>. */
    private final List<CardRenderer> renderers = new ArrayList<>();

    /** Card height stored as <code>int</code>. */
    private final int cardHeight;
    /** Card width stored as <code>int</code>. */
    private final int cardWidth;
    /** Max rotation degrees stored as <code>int</code>. */
    private final int maxRotationDegrees;

    /** Min step stored as <code>int</code>. */
    private int minStep;
    /** Max hand width stored as <code>int</code>. */
    private int maxHandWidth;

    // INITIAL DEAL ANIMATION

    /** Deal duration stored as <code>int</code>. */
    private static final int DEAL_DURATION = 600;
    /** Deal interval stored as <code>int</code>. */
    private static final int DEAL_INTERVAL = 150;

    /** Dealing cards stored as <code>boolean</code>. */
    private boolean dealingCards = false;
    /** Deal started at stored as <code>long</code>. */
    private long dealStartedAt;
    /** Deal elapsed stored as <code>double</code>. */
    private double dealElapsed;

    /** Deal timer stored as <code>Timer</code>. */
    private final Timer dealTimer = new Timer(
            16, e -> updateDealAnimation()
    );

    /** Arc depth stored as <code>int</code>. */
    private static final int ARC_DEPTH = 65;

    /**
     * Creates a new <code>PlayersCardsRenderer</code>.
     *
     * @param cards cards (<code>List&lt;Card&gt;</code>)
     * @param cardHeight card height (<code>int</code>)
     * @param cardWidth card width (<code>int</code>)
     * @param maxRotationDegrees max rotation degrees (<code>int</code>)
     * @param minStep min step (<code>int</code>)
     * @param maxHandWidth max hand width (<code>int</code>)
     */
    public PlayersCardsRenderer(List<Card> cards,
                                int cardHeight,
                                int cardWidth,
                                int maxRotationDegrees,
                                int minStep,
                                int maxHandWidth) {

        this.cards = new ArrayList<>(cards);
        this.cardHeight = cardHeight;
        this.cardWidth = cardWidth;
        this.maxRotationDegrees = maxRotationDegrees;

        this.minStep = Math.max(1, Math.min(minStep, cardWidth));
        this.maxHandWidth = Math.max(rendererWidth(), maxHandWidth);

        setLayout(null);
        setOpaque(false);

        refreshCards();
    }

    /**
     * Creates a new <code>PlayersCardsRenderer</code>.
     *
     * @param cards cards (<code>List&lt;Card&gt;</code>)
     */
    public PlayersCardsRenderer(List<Card> cards) {
        this(cards, 300, 200, 22, 40, 1100);
    }

    /**
     * Creates a new <code>PlayersCardsRenderer</code>.
     */
    public PlayersCardsRenderer() {
        this(new ArrayList<>());
    }

    /**
     * Returns the result of the renderer width operation.
     *
     * @return the resulting <code>int</code> value
     */
    private int rendererWidth() {
        return cardWidth + 220;
    }

    /**
     * Returns the result of the renderer height operation.
     *
     * @return the resulting <code>int</code> value
     */
    private int rendererHeight() {
        return cardHeight + 260;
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

    /**
     * Returns the preferred size.
     *
     * @return the preferred size
     */
    @Override
    public Dimension getPreferredSize() {

        int n = cards.size();

        int width = rendererWidth();

        if (n > 1) {
            int naturalWidth = rendererWidth() + (n - 1) * cardWidth;
            int minimumWidth = rendererWidth() + (n - 1) * minStep;

            width = Math.max(
                    minimumWidth,
                    Math.min(naturalWidth, maxHandWidth)
            );
        }

        return new Dimension(
                width,
                rendererHeight() + ARC_DEPTH
        );
    }



    /**
     * Sets the cards.
     *
     * @param input input (<code>Object[]</code>)
     */
    public void setCards(Object[] input) {
        stopInitialDeal();
        cards.clear();
    }

    /**
     * Adds the card.
     *
     * @param card card (<code>Card</code>)
     */
    public void addCard(Card card) {
        cards.add(card);
        refreshCards();
    }

    /**
     * Adds the value or state handled by this method.
     * Delegates to <code>addCard</code>.
     *
     * @param card card (<code>Card</code>)
     */
    public void add(Card card) {
        addCard(card);
    }

    /**
     * Returns the cards.
     *
     * @return the cards
     */
    public List<Card> getCards() {
        return new ArrayList<>(cards);
    }

    /**
     * Sets the min step.
     *
     * @param minStep min step (<code>int</code>)
     */
    public void setMinStep(int minStep) {
        this.minStep = Math.max(1, Math.min(minStep, cardWidth));
        revalidate();
        doLayout();
        repaint();
    }

    /**
     * Sets the max hand width.
     *
     * @param maxHandWidth max hand width (<code>int</code>)
     */
    public void setMaxHandWidth(int maxHandWidth) {
        this.maxHandWidth = Math.max(rendererWidth(), maxHandWidth);
        revalidate();
        doLayout();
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
     * Returns the max hand width.
     * Reads <code>maxHandWidth</code>.
     *
     * @return the max hand width
     */
    public int getMaxHandWidth() {
        return maxHandWidth;
    }

    /**
     * Computes the rotation.
     *
     * @param index index (<code>int</code>)
     * @param totalCards total cards (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    private int computeRotation(int index, int totalCards) {

        if (totalCards <= 1) {
            return 0;
        }

        double center = (totalCards - 1) / 2.0;
        double normalized = (index - center) / center;

        return (int) Math.round(
                normalized * maxRotationDegrees
        );
    }

    /**
     * Computes the vertical offset.
     *
     * @param index index (<code>int</code>)
     * @param totalCards total cards (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    private int computeVerticalOffset(int index, int totalCards) {

        if (totalCards <= 1) {
            return 0;
        }

        double center = (totalCards - 1) / 2.0;
        double normalized = (index - center) / center;

        return (int) Math.round(
                ARC_DEPTH * normalized * normalized
        );
    }

    /**
     * Refreshes the cards.
     */
    private void refreshCards() {

        removeAll();
        renderers.clear();

        int n = cards.size();

        for (int i = 0; i < n; i++) {

            Card card = cards.get(i);
            int rotation = computeRotation(i, n);

            try {
                CardRenderer renderer = new CardRenderer(
                        card,
                        cardHeight,
                        cardWidth,
                        rotation
                ) {
                    @Override
                    public boolean contains(int x, int y) {

                        double angle = Math.toRadians(rotation);

                        double cx = 100 + cardWidth / 2.0;
                        double cy = 150 + cardHeight / 2.0;

                        double dx = x - cx;
                        double dy = y - cy;

                        double originalX = cx
                                + dx * Math.cos(angle)
                                + dy * Math.sin(angle);

                        double originalY = cy
                                - dx * Math.sin(angle)
                                + dy * Math.cos(angle);

                        Shape shape = new RoundRectangle2D.Float(
                                100, 150,
                                cardWidth, cardHeight,
                                25, 25
                        );

                        return shape.contains(originalX, originalY);
                    }
                };

                renderer.setOpaque(false);

                renderers.add(renderer);
                add(renderer);

            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        updateStackingOrder();

        revalidate();
        doLayout();
        repaint();
    }

    /**
     * Updates the stacking order.
     */
    private void updateStackingOrder() {

        int n = renderers.size();

        double center = (n - 1) / 2.0;

        List<Integer> order = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            order.add(i);
        }

        order.sort(
                Comparator.comparingDouble(
                        i -> Math.abs(i - center)
                )
        );

        // Center cards appear in front of outer cards.
        for (int i = order.size() - 1; i >= 0; i--) {
            setComponentZOrder(renderers.get(order.get(i)), 0);
        }
    }

    /**
     * Performs the do layout operation.
     */
    @Override
    public void doLayout() {

        int n = renderers.size();

        if (n == 0) {
            return;
        }

        int step = 0;

        if (n > 1) {

            int naturalWidth = rendererWidth()
                    + (n - 1) * cardWidth;

            int availableWidth = Math.min(
                    Math.min(getWidth(), maxHandWidth),
                    naturalWidth
            );

            step = (availableWidth - rendererWidth()) / (n - 1);

            step = Math.max(minStep, step);
            step = Math.min(cardWidth, step);
        }

        int handWidth = rendererWidth() + (n - 1) * step;

        int startX = (getWidth() - handWidth) / 2;

        for (int i = 0; i < n; i++) {

            int x = startX + i * step;
            int y = computeVerticalOffset(i, n);

            renderers.get(i).setBounds(
                    x,
                    y,
                    rendererWidth(),
                    rendererHeight()
            );
        }
    }


    /**
     * Performs the prepare initial deal operation.
     */
    public void prepareInitialDeal() {

        dealTimer.stop();

        dealingCards = !cards.isEmpty();
        dealElapsed = 0;

        repaint();
    }

    /**
     * Performs the play initial deal operation.
     */
    public void playInitialDeal() {

        if (!dealingCards || dealTimer.isRunning()) {
            return;
        }

        dealStartedAt = System.nanoTime();

        dealTimer.start();
    }

    /**
     * Updates the deal animation.
     */
    private void updateDealAnimation() {

        dealElapsed =
                (System.nanoTime() - dealStartedAt)
                        / 1_000_000.0;

        int totalDuration =
                Math.max(0, cards.size() - 1)
                        * DEAL_INTERVAL
                        + DEAL_DURATION;

        if (dealElapsed >= totalDuration) {

            stopInitialDeal();

        } else {

            repaint();
        }
    }

    /**
     * Returns the deal progress.
     *
     * @param card card (<code>Card</code>)
     * @return the deal progress
     */
    public double getDealProgress(Card card) {

        if (!dealingCards) {
            return 1.0;
        }

        int index = cards.indexOf(card);

        if (index < 0) {
            return 1.0;
        }

        double delay = index * DEAL_INTERVAL;

        double progress =
                (dealElapsed - delay) / DEAL_DURATION;

        return Math.clamp(progress,
                0.0, 1.0);
    }

    /**
     * Stops the initial deal.
     */
    public void stopInitialDeal() {

        dealTimer.stop();

        dealingCards = false;

        repaint();
    }


}