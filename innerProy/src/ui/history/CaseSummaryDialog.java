
package ui.history;

import game.history.GameEvent;
import game.history.GameHistory;
import ui.noir.NoirDialog;
import ui.noir.NoirTheme;
import ui.noir.NoirScrollBarUI;

import javax.swing.*;
import java.awt.*;
import java.util.Map;
import java.util.Locale;
import java.util.EnumMap;

/**
 * Represents the case summary dialog.
 * Extends <code>NoirDialog</code>.
 */
public final class CaseSummaryDialog extends NoirDialog {

    /** Title font stored as <code>Font</code>. */
    private static final Font TITLE_FONT =
            new Font("Georgia", Font.BOLD, 16);

    /** Value font stored as <code>Font</code>. */
    private static final Font VALUE_FONT =
            new Font("Georgia", Font.BOLD, 30);

    /** Body font stored as <code>Font</code>. */
    private static final Font BODY_FONT =
            new Font("Georgia", Font.PLAIN, 13);

    /** Metadata font stored as <code>Font</code>. */
    private static final Font METADATA_FONT =
            new Font("Monospaced", Font.PLAIN, 10);

    /** Counts stored as <code>Map&lt;GameEvent.Type, Long&gt;</code>. */
    private final Map<GameEvent.Type, Long> counts;

    /** Total events stored as <code>long</code>. */
    private final long totalEvents;

    /**
     * Creates a new <code>CaseSummaryDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     * @param history history (<code>GameHistory</code>)
     */
    public CaseSummaryDialog(
            Window owner,
            GameHistory history
    ) {

        super(
                owner,
                "CASE SUMMARY",
                "Confidential investigation report",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        counts = new EnumMap<>(GameEvent.Type.class);

        counts.putAll(history.countByType());

        totalEvents = counts.values()
                .stream()
                .mapToLong(Long::longValue)
                .sum();

        setBody(createBody());

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        setSize(600, 650);

        setLocationRelativeTo(owner);
    }

    // MAIN BODY

    /**
     * Creates the body.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createBody() {

        JPanel body = new JPanel(
                new BorderLayout(0, 15)
        );

        body.setBackground(NoirTheme.PANEL);

        body.setBorder(
                BorderFactory.createEmptyBorder(
                        16, 16, 16, 16
                )
        );

        JPanel content = new JPanel();

        content.setLayout(
                new BoxLayout(content, BoxLayout.Y_AXIS)
        );

        content.setOpaque(false);

        content.add(createStatisticsPanel());

        content.add(Box.createVerticalStrut(18));

        content.add(createDivider());

        content.add(Box.createVerticalStrut(18));

        content.add(createSectionTitle(
                "INVESTIGATION ACTIVITY"
        ));

        content.add(Box.createVerticalStrut(12));

        content.add(createActivityPanel());

        content.add(Box.createVerticalStrut(18));

        content.add(createDivider());

        content.add(Box.createVerticalStrut(18));

        content.add(createSectionTitle(
                "DETAILED EVENT BREAKDOWN"
        ));

        content.add(Box.createVerticalStrut(12));

        content.add(createDetailedPanel());

        JScrollPane scrollPane =
                new JScrollPane(content);

        scrollPane.setBorder(null);

        scrollPane.setOpaque(false);

        scrollPane.getViewport().setOpaque(false);

        scrollPane.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
        );

        scrollPane.getVerticalScrollBar().setUI(
                new NoirScrollBarUI()
        );

        scrollPane.getVerticalScrollBar()
                .setUnitIncrement(16);

        scrollPane.getVerticalScrollBar()
                .setPreferredSize(new Dimension(9, 9));

        body.add(scrollPane, BorderLayout.CENTER);

        body.add(createFooter(), BorderLayout.SOUTH);

        return body;
    }

    // STATISTICS CARDS

    /**
     * Creates the statistics panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createStatisticsPanel() {

        JPanel panel = new JPanel(
                new GridLayout(2, 2, 10, 10)
        );

        panel.setOpaque(false);

        panel.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        panel.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 180)
        );

        panel.add(createStatisticCard(
                "Total Events",
                totalEvents,
                NoirTheme.GOLD
        ));

        panel.add(createStatisticCard(
                "Player Movements",
                count(GameEvent.Type.PLAYER_MOVED),
                new Color(181, 138, 209)
        ));

        panel.add(createStatisticCard(
                "Suggestions",
                count(GameEvent.Type.SUGGESTION_MADE),
                new Color(217, 162, 92)
        ));

        panel.add(createStatisticCard(
                "Accusations",
                count(GameEvent.Type.ACCUSATION_MADE),
                NoirTheme.DANGER
        ));

        return panel;
    }

    /**
     * Creates the statistic card.
     *
     * @param title title (<code>String</code>)
     * @param value value (<code>long</code>)
     * @param accent accent (<code>Color</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createStatisticCard(
            String title,
            long value,
            Color accent
    ) {

        JPanel card = new JPanel(
                new BorderLayout(0, 5)
        );

        card.setBackground(NoirTheme.SURFACE);

        card.setBorder(
                BorderFactory.createCompoundBorder(

                        BorderFactory.createMatteBorder(
                                1, 3, 1, 1,
                                accent
                        ),

                        BorderFactory.createEmptyBorder(
                                10, 14, 10, 14
                        )
                )
        );

        JLabel titleLabel = new JLabel(title);

        titleLabel.setFont(BODY_FONT);

        titleLabel.setForeground(
                NoirTheme.SECONDARY_TEXT
        );

        JLabel valueLabel = new JLabel(
                String.valueOf(value)
        );

        valueLabel.setFont(VALUE_FONT);

        valueLabel.setForeground(accent);

        card.add(titleLabel, BorderLayout.NORTH);

        card.add(valueLabel, BorderLayout.CENTER);

        return card;
    }

    // ACTIVITY DISTRIBUTION

    /**
     * Creates the activity panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createActivityPanel() {

        JPanel panel = new JPanel();

        panel.setLayout(
                new BoxLayout(panel, BoxLayout.Y_AXIS)
        );

        panel.setOpaque(false);

        panel.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        long movements =
                count(GameEvent.Type.PLAYER_MOVED);

        long turns =

                count(GameEvent.Type.TURN_STARTED)

                        + count(GameEvent.Type.TURN_ENDED);

        long suggestions =

                count(GameEvent.Type.SUGGESTION_MADE)

                        + count(GameEvent.Type.SUGGESTION_REFUTED);

        long accusations =

                count(GameEvent.Type.ACCUSATION_MADE)

                        + count(GameEvent.Type.ACCUSATION_CORRECT)

                        + count(GameEvent.Type.ACCUSATION_INCORRECT);

        long other = Math.max(
                0,
                totalEvents
                        - movements
                        - turns
                        - suggestions
                        - accusations
        );

        panel.add(createActivityRow(
                "Player Movements",
                movements,
                new Color(181, 138, 209)
        ));

        panel.add(Box.createVerticalStrut(10));

        panel.add(createActivityRow(
                "Turn Events",
                turns,
                NoirTheme.GOLD
        ));

        panel.add(Box.createVerticalStrut(10));

        panel.add(createActivityRow(
                "Suggestion Events",
                suggestions,
                new Color(217, 162, 92)
        ));

        panel.add(Box.createVerticalStrut(10));

        panel.add(createActivityRow(
                "Accusation Events",
                accusations,
                NoirTheme.DANGER
        ));

        panel.add(Box.createVerticalStrut(10));

        panel.add(createActivityRow(
                "Other Events",
                other,
                NoirTheme.SECONDARY_TEXT
        ));

        return panel;
    }

    // INDIVIDUAL ACTIVITY ROW

    /**
     * Creates the activity row.
     *
     * @param title title (<code>String</code>)
     * @param value value (<code>long</code>)
     * @param color color (<code>Color</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createActivityRow(
            String title,
            long value,
            Color color
    ) {

        JPanel row = new JPanel(
                new BorderLayout(0, 6)
        );

        row.setOpaque(false);

        row.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        JPanel header = new JPanel(
                new BorderLayout()
        );

        header.setOpaque(false);

        JLabel label = new JLabel(title);

        label.setFont(BODY_FONT);

        label.setForeground(NoirTheme.TEXT);

        double percentage = totalEvents == 0
                ? 0
                : 100.0 * value / totalEvents;

        JLabel information = new JLabel(
                String.format(
                        Locale.ROOT,
                        "%d  |  %.1f%%",
                        value,
                        percentage
                )
        );

        information.setFont(METADATA_FONT);

        information.setForeground(color);

        header.add(label, BorderLayout.WEST);

        header.add(information, BorderLayout.EAST);

        JComponent bar =
                createProgressBar(
                        percentage / 100.0,
                        color
                );

        row.add(header, BorderLayout.NORTH);

        row.add(bar, BorderLayout.CENTER);

        row.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 36)
        );

        return row;
    }

    // CUSTOM PROGRESS BAR

    /**
     * Creates the progress bar.
     *
     * @param progress progress (<code>double</code>)
     * @param color color (<code>Color</code>)
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createProgressBar(
            double progress,
            Color color
    ) {

        JComponent bar = new JComponent() {

            @Override
            protected void paintComponent(Graphics graphics) {

                Graphics2D g2 =
                        (Graphics2D) graphics.create();

                try {

                    g2.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON
                    );

                    int width = getWidth();

                    int height = getHeight();

                    g2.setColor(NoirTheme.INNER_BORDER);

                    g2.fillRoundRect(
                            0, 0,
                            width, height,
                            height, height
                    );

                    int filledWidth = (int) Math.round(
                            width * Math.max(
                                    0, Math.min(1, progress)
                            )
                    );

                    if (filledWidth == 0) return;

                    g2.setPaint(new GradientPaint(

                            0, 0,

                            color.darker(),

                            filledWidth, 0,

                            color
                    ));

                    g2.fillRoundRect(
                            0, 0,
                            filledWidth, height,
                            height, height
                    );

                } finally {

                    g2.dispose();
                }
            }
        };

        bar.setPreferredSize(
                new Dimension(200, 8)
        );

        bar.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 8)
        );

        return bar;
    }

    // DETAILED EVENT BREAKDOWN

    /**
     * Creates the detailed panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createDetailedPanel() {

        JPanel panel = new JPanel();

        panel.setLayout(
                new BoxLayout(panel, BoxLayout.Y_AXIS)
        );

        panel.setOpaque(false);

        panel.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        for (GameEvent.Type type
                : GameEvent.Type.values()) {

            long amount = count(type);

            panel.add(createDetailRow(
                    formatEventName(type),
                    amount
            ));

            panel.add(Box.createVerticalStrut(4));
        }

        return panel;
    }

    /**
     * Creates the detail row.
     *
     * @param title title (<code>String</code>)
     * @param amount amount (<code>long</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createDetailRow(
            String title,
            long amount
    ) {

        JPanel row = new JPanel(
                new BorderLayout(10, 0)
        );

        row.setBackground(NoirTheme.SURFACE);

        row.setBorder(
                BorderFactory.createCompoundBorder(

                        BorderFactory.createLineBorder(
                                NoirTheme.INNER_BORDER
                        ),

                        BorderFactory.createEmptyBorder(
                                7, 10, 7, 10
                        )
                )
        );

        JLabel label = new JLabel(title);

        label.setFont(BODY_FONT);

        label.setForeground(NoirTheme.TEXT);

        JLabel value = new JLabel(
                String.valueOf(amount)
        );

        value.setFont(
                new Font("Georgia", Font.BOLD, 13)
        );

        value.setForeground(
                amount > 0
                        ? NoirTheme.GOLD
                        : NoirTheme.SECONDARY_TEXT
        );

        row.add(label, BorderLayout.CENTER);

        row.add(value, BorderLayout.EAST);

        row.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 34)
        );

        row.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        return row;
    }

    // FORMAT EVENT NAME

    /**
     * Formats the event name.
     *
     * @param type type (<code>GameEvent.Type</code>)
     * @return the resulting <code>String</code> value
     */
    private String formatEventName(
            GameEvent.Type type
    ) {

        String[] words = type.name()
                .toLowerCase(Locale.ROOT)
                .split("_");

        StringBuilder result =
                new StringBuilder();

        for (String word : words) {

            if (word.isEmpty()) continue;

            if (!result.isEmpty()) {
                result.append(" ");
            }

            result.append(
                    Character.toUpperCase(
                            word.charAt(0)
                    )
            );

            result.append(word.substring(1));
        }

        return result.toString();
    }

    /**
     * Returns the result of the count operation.
     * Delegates to <code>counts.getOrDefault</code>.
     *
     * @param type type (<code>GameEvent.Type</code>)
     * @return the resulting <code>long</code> value
     */
    private long count(GameEvent.Type type) {

        return counts.getOrDefault(type, 0L);
    }

    // SECTION TITLE

    /**
     * Creates the section title.
     *
     * @param title title (<code>String</code>)
     * @return the resulting <code>JLabel</code> value
     */
    private JLabel createSectionTitle(String title) {

        JLabel label = new JLabel(title);

        label.setFont(TITLE_FONT);

        label.setForeground(NoirTheme.GOLD);

        label.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        return label;
    }

    // DECORATIVE DIVIDER

    /**
     * Creates the divider.
     *
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createDivider() {

        JComponent divider = new JComponent() {

            @Override
            protected void paintComponent(Graphics g) {

                g.setColor(NoirTheme.BORDER);

                g.drawLine(
                        0, 0,
                        getWidth(), 0
                );
            }
        };

        divider.setPreferredSize(
                new Dimension(1, 1)
        );

        divider.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 1)
        );

        divider.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        return divider;
    }

    // FOOTER

    /**
     * Creates the footer.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createFooter() {

        JPanel footer = new JPanel(
                new BorderLayout(10, 0)
        );

        footer.setOpaque(false);

        JLabel footerLabel = new JLabel(
                "DEUSTOMURDER / CLASSIFIED REPORT"
        );

        footerLabel.setFont(METADATA_FONT);

        footerLabel.setForeground(
                NoirTheme.SECONDARY_TEXT
        );

        JButton close =
                new JButton("Close Report");

        close.setFont(
                new Font("Georgia", Font.BOLD, 13)
        );

        close.setForeground(NoirTheme.TEXT);

        close.setBackground(NoirTheme.DARK_CRIMSON);

        close.setFocusPainted(false);

        close.setBorder(
                BorderFactory.createCompoundBorder(

                        BorderFactory.createLineBorder(
                                NoirTheme.GOLD
                        ),

                        BorderFactory.createEmptyBorder(
                                9, 15, 9, 15
                        )
                )
        );

        close.setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );

        close.addActionListener(
                event -> dispose()
        );

        footer.add(footerLabel, BorderLayout.CENTER);

        footer.add(close, BorderLayout.EAST);

        return footer;
    }
}
