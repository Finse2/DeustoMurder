package ui.match;

import model.Actor;
import model.Card;
import model.Room;
import model.Weapon;
import ui.noir.NoirActionButton;
import ui.noir.NoirDialog;
import ui.noir.NoirTheme;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

//Clase hecha por ChatGPT

/**
 * Represents the refutation dialog.
 * Extends <code>NoirDialog</code>.
 */
public final class RefutationDialog extends NoirDialog {
    /** Options stored as <code>List&lt;JToggleButton&gt;</code>. */
    private final List<JToggleButton> options = new ArrayList<>();
    /** Status stored as <code>JLabel</code>. */
    private final JLabel status = new JLabel("", SwingConstants.CENTER);
    /** Reveal stored as <code>NoirActionButton</code>. */
    private final NoirActionButton reveal = new NoirActionButton(
            "Reveal selected card", "Only the investigator will see it", NoirActionButton.Style.PRIMARY);
    /** Deadline nanos stored as <code>long</code>. */
    private final long deadlineNanos;
    /** Countdown stored as <code>Timer</code>. */
    private final Timer countdown;
    /** Selected stored as <code>Card</code>. */
    private Card selected;
    /** Submitting stored as <code>boolean</code>. */
    private boolean submitting;

    /**
     * Creates a new <code>RefutationDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     * @param investigator investigator (<code>String</code>)
     * @param theory theory (<code>String</code>)
     * @param eligibleCards eligible cards (<code>List&lt;Card&gt;</code>)
     * @param seconds seconds (<code>int</code>)
     * @param onChoice on choice (<code>Consumer&lt;Card&gt;</code>)
     */
    public RefutationDialog(Window owner, String investigator, String theory, List<Card> eligibleCards,
                            int seconds, Consumer<Card> onChoice) {
        this(owner, investigator, theory, eligibleCards, deadlineAfter(seconds), onChoice);
    }

    /**
     * Returns the result of the deadline after operation.
     *
     * @param seconds seconds (<code>int</code>)
     * @return the resulting <code>long</code> value
     */
    private static long deadlineAfter(int seconds) {
        if (seconds <= 0) throw new IllegalArgumentException("A positive deadline is required");
        return System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
    }

    /** Local matches use the same monotonic deadline for the dialog and engine presentation. */
    public RefutationDialog(Window owner, String investigator, String theory, List<Card> eligibleCards,
                            long absoluteDeadlineNanos, Consumer<Card> onChoice) {
        super(owner, "REFUTE THE SUGGESTION", investigator + " is investigating. Choose one card.",
                Dialog.ModalityType.MODELESS);
        Objects.requireNonNull(onChoice);
        if (eligibleCards == null || eligibleCards.isEmpty()) {
            throw new IllegalArgumentException("A refutation requires eligible cards");
        }
        deadlineNanos = absoluteDeadlineNanos;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        JLabel suggestion = new JLabel("SUGGESTION  ·  " + theory, SwingConstants.CENTER);
        suggestion.setForeground(NoirTheme.TEXT);
        suggestion.setFont(NoirTheme.BODY_FONT);
        body.add(suggestion, BorderLayout.NORTH);
        JPanel cards = new JPanel(new GridLayout(1, eligibleCards.size(), 12, 0));
        cards.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (Card card : eligibleCards) {
            JToggleButton option = createOption(card);
            group.add(option);
            options.add(option);
            cards.add(option);
            option.addActionListener(event -> {
                selected = card;
                refreshSelection();
                refresh();
            });
        }
        // A single eligible card still requires explicit confirmation.
        if (eligibleCards.size() == 1) {
            selected = eligibleCards.getFirst();
            options.getFirst().setSelected(true);
        }
        body.add(cards, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout(0, 10));
        footer.setOpaque(false);
        status.setFont(NoirTheme.BODY_FONT);
        status.setForeground(NoirTheme.GOLD);
        footer.add(status, BorderLayout.NORTH);
        footer.add(reveal, BorderLayout.CENTER);
        JLabel privacy = new JLabel("CONFIDENTIAL — Your hand will not change.", SwingConstants.CENTER);
        privacy.setFont(NoirTheme.SUBTITLE_FONT);
        privacy.setForeground(NoirTheme.SECONDARY_TEXT);
        footer.add(privacy, BorderLayout.SOUTH);
        body.add(footer, BorderLayout.SOUTH);
        reveal.addActionListener(event -> {
            if (selected == null || submitting || remainingSeconds() == 0) return;
            submitting = true;
            refresh();
            try {
                onChoice.accept(selected);
            } catch (RuntimeException exception) {
                submitting = false;
                refresh();
                status.setText("Unable to send your choice. Try again.");
            }
        });
        setBody(body);
        getRootPane().setDefaultButton(reveal);
        countdown = new Timer(150, event -> refresh());
        countdown.setCoalesce(true);
        refreshSelection();
        refresh();
        pack();
        setLocationRelativeTo(owner);
        countdown.start();
    }

    /**
     * Creates the option.
     *
     * @param card card (<code>Card</code>)
     * @return the resulting <code>JToggleButton</code> value
     */
    private JToggleButton createOption(Card card) {
        JToggleButton button = new JToggleButton(nameOf(card), createIcon(card));
        button.setPreferredSize(new Dimension(174, 215));
        button.setHorizontalTextPosition(SwingConstants.CENTER);
        button.setVerticalTextPosition(SwingConstants.BOTTOM);
        button.setIconTextGap(12);
        button.setFont(NoirTheme.CARD_TITLE_FONT);
        button.setForeground(NoirTheme.TEXT);
        button.setBackground(NoirTheme.PANEL);
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setToolTipText(card.getCardType() + " — " + nameOf(card));
        return button;
    }

    /**
     * Creates the icon.
     *
     * @param card card (<code>Card</code>)
     * @return the resulting <code>Icon</code> value
     */
    private Icon createIcon(Card card) {
        BufferedImage source = card.getMainBackgroundImage();
        if (source == null) source = card.getFrontCircleImage();
        int width = 148, height = 153;
        BufferedImage preview = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = preview.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setColor(card.getCardBackGroundColor() == null ? NoirTheme.SURFACE : card.getCardBackGroundColor());
            g.fillRoundRect(0, 0, width, height, 12, 12);
            if (source != null) {
                double scale = Math.min((width - 10.0) / source.getWidth(), (height - 10.0) / source.getHeight());
                int w = Math.max(1, (int) Math.round(source.getWidth() * scale));
                int h = Math.max(1, (int) Math.round(source.getHeight() * scale));
                g.drawImage(source, (width - w) / 2, (height - h) / 2, w, h, null);
            } else {
                g.setColor(NoirTheme.GOLD);
                g.setFont(NoirTheme.TITLE_FONT);
                String category = card.getCardType().toUpperCase(java.util.Locale.ROOT);
                g.drawString(category, (width - g.getFontMetrics().stringWidth(category)) / 2, height / 2);
            }
        } finally {
            g.dispose();
        }
        return new ImageIcon(preview);
    }

    /**
     * Returns the result of the name of operation.
     *
     * @param card card (<code>Card</code>)
     * @return the resulting <code>String</code> value
     */
    public static String nameOf(Card card) {
        if (card instanceof Actor actor) return actor.getName();
        if (card instanceof Weapon weapon) return weapon.getName();
        if (card instanceof Room room) return room.getName();
        throw new IllegalArgumentException("Unsupported card type");
    }

    /**
     * Returns the result of the remaining seconds operation.
     *
     * @return the resulting <code>int</code> value
     */
    private int remainingSeconds() {
        long remaining = Math.max(0L, deadlineNanos - System.nanoTime());
        return (int) ((remaining + 999_999_999L) / 1_000_000_000L);
    }

    /**
     * Refreshes the selection.
     */
    private void refreshSelection() {
        for (JToggleButton option : options) {
            option.setBackground(option.isSelected() ? NoirTheme.HOVER : NoirTheme.PANEL);
            option.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(option.isSelected() ? NoirTheme.GOLD : NoirTheme.BORDER, 2),
                    BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        }
    }

    /**
     * Refreshes the value or state handled by this method.
     */
    private void refresh() {
        int seconds = remainingSeconds();
        boolean enabled = seconds > 0 && !submitting;
        for (JToggleButton option : options) {
            if (option.isEnabled() != enabled) option.setEnabled(enabled);
        }
        boolean confirmEnabled = enabled && selected != null;
        if (reveal.isEnabled() != confirmEnabled) reveal.setEnabled(confirmEnabled);
        String message = seconds == 0 ? "Time expired — waiting for confirmation."
                : submitting ? "Waiting for confirmation…" : "SELECT ONE CARD  ·  " + seconds + "s";
        if (!message.equals(status.getText())) status.setText(message);
    }

    /**
     * Performs the allow retry operation.
     */
    public void allowRetry() {
        submitting = false;
        refresh();
    }

    /**
     * Performs the dispose operation.
     */
    @Override public void dispose() {
        if (countdown != null) countdown.stop();
        super.dispose();
    }
}
