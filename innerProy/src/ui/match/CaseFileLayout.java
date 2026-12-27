package ui.match;

import ui.noir.NoirScrollBarUI;
import ui.noir.NoirTheme;

import javax.swing.*;
import java.awt.*;

/**
 * Layout pieces shared by the case-file cards: {@link AccusationCard} and
 * {@link DetectiveCard}. Each card supplies its own badge, section status and rows.
 */
final class CaseFileLayout {

    private CaseFileLayout() {
    }

    /**
     * Creates the vertical paper that holds the investigator panel and the sections.
     *
     * @return the paper panel
     */
    static JPanel createPaper() {

        JPanel paper = new JPanel();

        paper.setLayout(
                new BoxLayout(paper, BoxLayout.Y_AXIS)
        );

        paper.setBackground(NoirTheme.BACKGROUND);

        paper.setBorder(
                BorderFactory.createEmptyBorder(4, 4, 4, 4)
        );

        return paper;
    }

    /**
     * Wraps the paper in the vertical-only noir scroll pane.
     *
     * @param paper paper (<code>JPanel</code>)
     * @return the scroll pane
     */
    static JScrollPane createPaperScroll(JPanel paper) {

        JScrollPane scrollPane = new JScrollPane(
                paper,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );

        scrollPane.setBorder(
                BorderFactory.createEmptyBorder()
        );

        scrollPane.setViewportBorder(null);

        scrollPane.setBackground(NoirTheme.BACKGROUND);

        scrollPane.getViewport().setBackground(
                NoirTheme.BACKGROUND
        );

        JScrollBar scrollBar = scrollPane.getVerticalScrollBar();

        scrollBar.setUI(new NoirScrollBarUI());

        scrollBar.setPreferredSize(new Dimension(9, 9));
        scrollBar.setUnitIncrement(16);

        return scrollPane;
    }

    /**
     * Creates the investigator panel: icon, editable name and a badge on the right.
     *
     * @param playerName name field owned by the card (<code>JTextField</code>)
     * @param badge badge text (<code>String</code>)
     * @param badgeColor badge color (<code>Color</code>)
     * @return the investigator panel
     */
    static JPanel createPlayerPanel(JTextField playerName, String badge, Color badgeColor) {

        JPanel panel = new JPanel(
                new BorderLayout(12, 0)
        );

        panel.setBackground(NoirTheme.SURFACE);

        panel.setAlignmentX(Component.LEFT_ALIGNMENT);

        panel.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 62)
        );

        panel.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                NoirTheme.INNER_BORDER
                        ),
                        BorderFactory.createEmptyBorder(
                                10, 12, 10, 12
                        )
                )
        );

        // INVESTIGATOR ICON

        JLabel icon = new JLabel(
                "\u25C9",
                SwingConstants.CENTER
        );

        icon.setFont(
                new Font("Serif", Font.PLAIN, 28)
        );

        icon.setForeground(NoirTheme.GOLD);

        icon.setPreferredSize(new Dimension(35, 40));

        panel.add(icon, BorderLayout.WEST);

        // PLAYER INFORMATION

        JPanel information = new JPanel();

        information.setLayout(
                new BoxLayout(information, BoxLayout.Y_AXIS)
        );

        information.setOpaque(false);

        JLabel label = new JLabel("INVESTIGATOR");

        label.setFont(NoirTheme.SUBTITLE_FONT);
        label.setForeground(NoirTheme.GOLD);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);

        playerName.setFont(
                new Font("Georgia", Font.BOLD, 14)
        );

        playerName.setForeground(NoirTheme.TEXT);
        playerName.setBackground(NoirTheme.SURFACE);
        playerName.setCaretColor(NoirTheme.GOLD);

        playerName.setSelectionColor(
                NoirTheme.DARK_CRIMSON
        );

        playerName.setBorder(
                BorderFactory.createEmptyBorder(4, 0, 0, 0)
        );

        playerName.setAlignmentX(Component.LEFT_ALIGNMENT);

        playerName.setToolTipText("Enter investigator name");

        information.add(label);
        information.add(playerName);

        panel.add(information, BorderLayout.CENTER);

        // BADGE

        JLabel badgeLabel = new JLabel(badge);

        badgeLabel.setFont(NoirTheme.SUBTITLE_FONT);
        badgeLabel.setForeground(badgeColor);

        panel.add(badgeLabel, BorderLayout.EAST);

        return panel;
    }

    /**
     * Creates the two-column grid that holds a section's options.
     *
     * @return the options grid
     */
    static JPanel createOptionGrid() {

        JPanel rows = new JPanel(
                new GridLayout(0, 2, 6, 6)
        );

        rows.setOpaque(false);

        return rows;
    }

    /**
     * Adds a titled section to the paper: crimson header with a status label on the
     * right, the options grid with its last row completed, and the gap below.
     *
     * @param parent paper (<code>JPanel</code>)
     * @param title section title (<code>String</code>)
     * @param status status label, already colored by the card (<code>JLabel</code>)
     * @param rows options grid (<code>JPanel</code>)
     * @param entryCount number of options in the grid (<code>int</code>)
     * @param gap vertical gap after the section (<code>int</code>)
     */
    static void addSection(
            JPanel parent,
            String title,
            JLabel status,
            JPanel rows,
            int entryCount,
            int gap
    ) {

        JPanel section = new JPanel(
                new BorderLayout(0, 6)
        );

        section.setOpaque(false);

        section.setAlignmentX(Component.LEFT_ALIGNMENT);

        // SECTION HEADER

        JPanel header = new JPanel(
                new BorderLayout()
        );

        header.setBackground(NoirTheme.DARK_CRIMSON);

        header.setPreferredSize(new Dimension(0, 32));

        header.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                NoirTheme.INNER_BORDER
                        ),
                        BorderFactory.createEmptyBorder(
                                6, 10, 6, 10
                        )
                )
        );

        JLabel titleLabel = new JLabel(title);

        titleLabel.setFont(
                new Font("Arial", Font.BOLD, 12)
        );

        titleLabel.setForeground(NoirTheme.TEXT);

        status.setFont(NoirTheme.SUBTITLE_FONT);

        header.add(titleLabel, BorderLayout.WEST);
        header.add(status, BorderLayout.EAST);

        section.add(header, BorderLayout.NORTH);

        // COMPLETE THE LAST ROW

        if (entryCount % 2 != 0) {

            JPanel empty = new JPanel();

            empty.setOpaque(false);

            rows.add(empty);
        }

        section.add(rows, BorderLayout.CENTER);

        section.setMaximumSize(
                new Dimension(
                        Integer.MAX_VALUE,
                        section.getPreferredSize().height
                )
        );

        parent.add(section);
        parent.add(Box.createVerticalStrut(gap));
    }
}
