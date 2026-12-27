package ui.match;

import model.Actor;
import model.Room;
import model.Weapon;

import ui.noir.NoirTheme;
import ui.noir.NoirDialog;
import ui.noir.NoirCheckBox;
import ui.noir.NoirConfirmDialog;
import game.core.GameSetup;
import game.ai.model.CardKind;
import game.ai.model.CardRef;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents the detective card.
 * Extends <code>JPanel</code>.
 */
public class DetectiveCard extends JPanel {

    private final Map<CardRef, NoirCheckBox> checkBoxes = new LinkedHashMap<>();

    public Set<CardRef> markedCards() {
        return checkBoxes.entrySet().stream().filter(entry -> entry.getValue().isSelected())
                .map(Map.Entry::getKey).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public void restoreMarks(Set<CardRef> marks) {
        checkBoxes.forEach((card, box) -> box.setSelected(marks.contains(card)));
    }

    /** Total counter stored as <code>JLabel</code>. */
    private final JLabel totalCounter = new JLabel("0 marked clues");

    /** Player name stored as <code>JTextField</code>. */
    private final JTextField playerName = new JTextField();

    /**
     * Creates a new <code>DetectiveCard</code>.
     *
     * @param actors actors (<code>List&lt;Actor&gt;</code>)
     * @param weapons weapons (<code>List&lt;Weapon&gt;</code>)
     * @param rooms rooms (<code>List&lt;Room&gt;</code>)
     */
    public DetectiveCard(
            List<Actor> actors,
            List<Weapon> weapons,
            List<Room> rooms
    ) {

        setLayout(new BorderLayout(0, 12));
        setBackground(NoirTheme.BACKGROUND);

        // MAIN CONTENT

        JPanel paper = CaseFileLayout.createPaper();

        // INVESTIGATOR

        paper.add(CaseFileLayout.createPlayerPanel(
                playerName,
                "PRIVATE",
                NoirTheme.SECONDARY_TEXT
        ));
        paper.add(Box.createVerticalStrut(16));

        // SUSPECTS

        String[] actorNames = new String[actors.size()];

        for (int i = 0; i < actors.size(); i++) {

            actorNames[i] = actors.get(i).getName();
        }

        addSection(paper, "01 / SUSPECTS", CardKind.ACTOR, actorNames);

        // WEAPONS

        String[] weaponNames = new String[weapons.size()];

        for (int i = 0; i < weapons.size(); i++) {

            weaponNames[i] = weapons.get(i).getName();
        }

        addSection(paper, "02 / WEAPONS", CardKind.WEAPON, weaponNames);

        // LOCATIONS

        String[] roomNames = rooms.stream()
                .filter(room -> !GameSetup.isAccusationRoom(room.getName()))
                .map(Room::getName)
                .toArray(String[]::new);

        addSection(paper, "03 / LOCATIONS", CardKind.ROOM, roomNames);

        // SCROLL

        JScrollPane scrollPane = CaseFileLayout.createPaperScroll(paper);

        add(scrollPane, BorderLayout.CENTER);

        // FOOTER

        add(createFooter(), BorderLayout.SOUTH);

        updateTotalCounter();
    }


    // SECTION

    /**
     * Adds the section.
     *
     * @param parent parent (<code>JPanel</code>)
     * @param title title (<code>String</code>)
     * @param kind category used for stable notebook identifiers
     * @param entries entries (<code>String[]</code>)
     */
    private void addSection(
            JPanel parent,
            String title,
            CardKind kind,
            String[] entries
    ) {

        JLabel counter = new JLabel(
                "0 / " + entries.length
        );

        counter.setForeground(NoirTheme.GOLD);

        // TWO-COLUMN GRID

        JPanel rows = CaseFileLayout.createOptionGrid();

        List<NoirCheckBox> sectionBoxes = new ArrayList<>();

        for (String entry : entries) {

            NoirCheckBox checkBox = new NoirCheckBox(entry);

            sectionBoxes.add(checkBox);
            checkBoxes.put(new CardRef(kind, entry), checkBox);

            checkBox.addItemListener(event -> {

                updateSectionCounter(
                        sectionBoxes,
                        counter
                );

                updateTotalCounter();
            });

            rows.add(checkBox);
        }

        CaseFileLayout.addSection(
                parent, title, counter, rows, entries.length, 14
        );
    }

    // SECTION COUNTER

    /**
     * Updates the section counter.
     *
     * @param boxes boxes (<code>List&lt;NoirCheckBox&gt;</code>)
     * @param counter counter (<code>JLabel</code>)
     */
    private void updateSectionCounter(
            List<NoirCheckBox> boxes,
            JLabel counter
    ) {

        int marked = 0;

        for (NoirCheckBox box : boxes) {

            if (box.isSelected()) {
                marked++;
            }
        }

        counter.setText(
                marked + " / " + boxes.size()
        );
    }

    // TOTAL COUNTER

    /**
     * Updates the total counter.
     */
    private void updateTotalCounter() {

        int marked = 0;

        for (NoirCheckBox box : checkBoxes.values()) {

            if (box.isSelected()) {
                marked++;
            }
        }

        totalCounter.setText(
                marked + " / " + checkBoxes.size()
                        + " marked clues"
        );
    }

    // FOOTER

    /**
     * Creates the footer.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createFooter() {

        JPanel footer = new JPanel(
                new BorderLayout(0, 12)
        );

        footer.setOpaque(false);

        footer.setBorder(
                BorderFactory.createMatteBorder(
                        1, 0, 0, 0,
                        NoirTheme.BORDER
                )
        );

        JPanel controls = new JPanel(
                new BorderLayout(12, 0)
        );

        controls.setOpaque(false);

        controls.setBorder(
                BorderFactory.createEmptyBorder(
                        10, 0, 0, 0
                )
        );

        totalCounter.setFont(NoirTheme.SUBTITLE_FONT);
        totalCounter.setForeground(NoirTheme.GOLD);

        JButton resetButton = createResetButton();

        controls.add(totalCounter, BorderLayout.WEST);
        controls.add(resetButton, BorderLayout.EAST);

        footer.add(controls, BorderLayout.NORTH);

        JLabel quote = new JLabel(
                "The truth is hidden in the details.",
                SwingConstants.CENTER
        );

        quote.setFont(
                new Font("Georgia", Font.ITALIC, 11)
        );

        quote.setForeground(NoirTheme.GOLD);

        footer.add(quote, BorderLayout.SOUTH);

        return footer;
    }

    // RESET BUTTON

    /**
     * Creates the reset button.
     *
     * @return the resulting <code>JButton</code> value
     */
    private JButton createResetButton() {

        JButton button = new JButton("Reset notes");

        button.setFont(NoirTheme.BODY_FONT);
        button.setForeground(NoirTheme.TEXT);
        button.setBackground(NoirTheme.SURFACE);

        button.setFocusPainted(false);

        button.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                NoirTheme.BORDER
                        ),
                        BorderFactory.createEmptyBorder(
                                7, 12, 7, 12
                        )
                )
        );

        button.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        button.addMouseListener(
                new java.awt.event.MouseAdapter() {

                    @Override
                    public void mouseEntered(
                            java.awt.event.MouseEvent e
                    ) {

                        button.setBackground(NoirTheme.HOVER);
                    }

                    @Override
                    public void mouseExited(
                            java.awt.event.MouseEvent e
                    ) {

                        button.setBackground(NoirTheme.SURFACE);
                    }
                }
        );

        button.addActionListener(event -> resetNotes());

        return button;
    }

    // RESET NOTES

    /**
     * Resets the notes.
     */
    private void resetNotes() {

        boolean confirmed = NoirConfirmDialog.showConfirm(
                this,
                "RESET INVESTIGATION NOTES?",
                "All marked clues will be cleared.",
                "Keep notes",
                "Reset notes"
        );

        if (!confirmed) {
            return;
        }

        for (NoirCheckBox box : checkBoxes.values()) {

            box.setSelected(false);
        }

        updateTotalCounter();
    }

    // PLAYER NAME

    /**
     * Sets the player name.
     * Delegates to <code>playerName.setText</code>.
     *
     * @param name name (<code>String</code>)
     */
    public void setPlayerName(String name) {

        playerName.setText(name);
    }

    /**
     * Returns the player name.
     * Delegates to <code>playerName.getText</code>.
     *
     * @return the player name
     */
    public String getPlayerName() {

        return playerName.getText();
    }

    // STANDALONE DIALOG

    /**
     * Shows the card.
     *
     * @param actors actors (<code>List&lt;Actor&gt;</code>)
     * @param weapons weapons (<code>List&lt;Weapon&gt;</code>)
     * @param rooms rooms (<code>List&lt;Room&gt;</code>)
     */
    public static void showCard(
            List<Actor> actors,
            List<Weapon> weapons,
            List<Room> rooms
    ) {

        NoirDialog dialog = new NoirDialog(
                null,
                "DETECTIVE NOTEBOOK",
                "Every clue brings you closer to the truth.",
                Dialog.ModalityType.MODELESS
        );

        dialog.setDefaultCloseOperation(
                WindowConstants.DISPOSE_ON_CLOSE
        );

        DetectiveCard card = new DetectiveCard(
                actors,
                weapons,
                rooms
        );

        dialog.setBody(card);

        dialog.setSize(560, 720);

        dialog.open();
    }
}
