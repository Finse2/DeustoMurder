package ui.match.cardDisplayer;

import model.Actor;
import model.Card;
import ui.noir.NoirTheme;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * JPanel que representa la mano completa de un jugador.<br>
 * Clasifica las cartas según sus categorías y crea grupos<br>
 * para cada grupo, gestionando su distribución y espacio disponible.<br>
 */
public class PlayersCardsRenderer extends JPanel {

    /** Gap stored as <code>int</code>. */
    private static final int GAP = NoirTheme.CARD_GAP;

    /** Groups stored as <code>List&lt;PlayersHandsRendererCategory&gt;</code>. */
    private final List<PlayersHandsRendererCategory> groups = new ArrayList<>();
    /** Cards stored as <code>List&lt;Card&gt;</code>. */
    private final List<Card> cards = new ArrayList<>();
    /** Headers stored as <code>PlayersHandsRendererHeader[]</code>. */
    private final PlayersHandsRendererHeader[] headers;

    /** Card height stored as <code>int</code>. */
    private final int cardHeight;
    /** Card width stored as <code>int</code>. */
    private final int cardWidth;
    /** Min step stored as <code>int</code>. */
    private int minStep;
    /** Max hand width stored as <code>int</code>. */
    private int maxHandWidth;

    /**
     * Creates a new <code>PlayersCardsRenderer</code>.
     *
     * @param headers headers (<code>PlayersHandsRendererHeader[]</code>)
     * @param cards cards (<code>Object[]</code>)
     */
    public PlayersCardsRenderer(
            PlayersHandsRendererHeader[] headers,
            Object[] cards
    ) {

        this(
                headers,
                cards,
                NoirTheme.CARD_HEIGHT,
                NoirTheme.CARD_WIDTH,
                NoirTheme.CARD_WIDTH - 18,
                1450
        );
    }

    /**
     * Creates a new <code>PlayersCardsRenderer</code>.
     *
     * @param headers headers (<code>PlayersHandsRendererHeader[]</code>)
     * @param cards cards (<code>Object[]</code>)
     * @param cardHeight card height (<code>int</code>)
     * @param cardWidth card width (<code>int</code>)
     * @param minStep min step (<code>int</code>)
     * @param maxHandWidth max hand width (<code>int</code>)
     */
    public PlayersCardsRenderer(PlayersHandsRendererHeader[] headers, Object[] cards,
                                int cardHeight, int cardWidth, int minStep, int maxHandWidth) {

        this.headers = headers.clone();
        this.cardHeight = cardHeight;
        this.cardWidth = cardWidth;
        this.minStep = minStep;
        this.maxHandWidth = maxHandWidth;

        setLayout(null);
        setOpaque(false);

        // Los subtipos deben aparecer antes que sus supertipos.
        for (int i = 0; i < this.headers.length; i++) {
            for (int j = i + 1; j < this.headers.length; j++) {
                Class<? extends Card> a = this.headers[i].header();
                Class<? extends Card> b = this.headers[j].header();

                if (a.isAssignableFrom(b)) {
                    System.err.println("Conflicto de tipos: " + a.getSimpleName() + " y " + b.getSimpleName());

                    PlayersHandsRendererHeader temp = this.headers[i];
                    this.headers[i] = this.headers[j];
                    this.headers[j] = temp;
                } else if (b.isAssignableFrom(a)) {
                    System.err.println("Conflicto de tipos: " + a.getSimpleName() + " y " + b.getSimpleName());
                }
            }
        }

        for (PlayersHandsRendererHeader header : this.headers) {
            PlayersHandsRendererCategory group = new PlayersHandsRendererCategory(
                    header, List.of(), cardHeight, cardWidth, stepFor(header)
            );

            groups.add(group);
            add(group);
        }

        setCards(cards);
    }

    /**
     * Sets the cards.
     *
     * @param input input (<code>Object[]</code>)
     */
    public void setCards(Object[] input) {
        cards.clear();

        List<List<Card>> classified = new ArrayList<>();
        for (int i = 0; i < headers.length; i++) {
            classified.add(new ArrayList<>());
        }

        for (Object object : input) {
            if (!(object instanceof Card card)) continue;

            for (int i = 0; i < headers.length; i++) {
                if (headers[i].header().isInstance(card)) {
                    classified.get(i).add(card);
                    cards.add(card);
                    break;
                }
            }
        }

        for (int i = 0; i < groups.size(); i++) {
            groups.get(i).setCards(classified.get(i));
        }

        revalidate();
        repaint();
    }

    /**
     * Adds the card.
     *
     * @param card card (<code>Card</code>)
     */
    public void addCard(Card card) {
        List<Card> updated = getCards();
        updated.add(card);
        setCards(updated.toArray());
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
        this.minStep = minStep;
        for (PlayersHandsRendererCategory group : groups) {
            group.setMinStep(stepFor(group.getHeader()));
        }
        revalidate();
        repaint();
    }

    /**
     * Los actores necesitan más separación para que sus caras y nombres se vean.
     * Las demás categorías mantienen el paso configurado por defecto.
     */
    private int stepFor(
            PlayersHandsRendererHeader header
    ) {

        return Math.max(
                minStep,
                cardWidth - 18
        );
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
     * Sets the max hand width.
     *
     * @param maxHandWidth max hand width (<code>int</code>)
     */
    public void setMaxHandWidth(int maxHandWidth) {
        this.maxHandWidth = maxHandWidth;
        revalidate();
        repaint();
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
     * Returns the preferred size.
     *
     * @return the preferred size
     */
    @Override
    public Dimension getPreferredSize() {
        int width = 0;
        int active = 0;

        for (PlayersHandsRendererCategory group : groups) {
            if (!group.getCards().isEmpty()) {
                width += group.getNaturalWidth();
                active++;
            }
        }

        width += Math.max(0, active - 1) * GAP;
        return new Dimension(Math.min(width, maxHandWidth), cardHeight + 40);
    }

    /**
     * Performs the do layout operation.
     */
    @Override
    public void doLayout() {
        int active = 0;
        int minTotal = 0;
        int naturalTotal = 0;

        for (PlayersHandsRendererCategory group : groups) {
            if (!group.getCards().isEmpty()) {
                active++;
                minTotal += group.getMinimumWidth();
                naturalTotal += group.getNaturalWidth();
            }
        }

        if (active == 0) {

            for (PlayersHandsRendererCategory group : groups) {

                group.setBounds(0, 0, 0, 0);
            }

            return;
        }

        int gapTotal = Math.max(0, active - 1) * GAP;
        int available = Math.max(0, Math.min(getWidth(), maxHandWidth) - gapTotal);
        int target = Math.min(available, naturalTotal);
        int extra = Math.max(0, target - minTotal);
        int flexible = Math.max(1, naturalTotal - minTotal);
        int x = (getWidth() - target - gapTotal) / 2;
        int remaining = target;

        int last = -1;
        for (int i = 0; i < groups.size(); i++) {
            if (!groups.get(i).getCards().isEmpty()) last = i;
        }

        for (int i = 0; i < groups.size(); i++) {
            PlayersHandsRendererCategory group = groups.get(i);

            if (group.getCards().isEmpty()) {
                group.setBounds(0, 0, 0, 0);
                continue;
            }

            int width = target >= minTotal ? group.getMinimumWidth() + extra * (group.getNaturalWidth() - group.getMinimumWidth()) / flexible : group.getMinimumWidth() * target / Math.max(1, minTotal);

            width = Math.min(remaining, width);
            if (i == last) width = remaining;

            group.setBounds(x, 0, width, getHeight());
            x += width + GAP;
            remaining -= width;
        }
    }
}
