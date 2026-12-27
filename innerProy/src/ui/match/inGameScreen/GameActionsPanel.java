package ui.match.inGameScreen;

import game.core.GameSetup;
import game.dice.Dice;

import model.Actor;
import model.Room;
import model.Weapon;

import ui.match.DetectiveCard;
import ui.match.AccusationCard;
import ui.noir.NoirTheme;
import ui.noir.NoirDialog;
import ui.noir.NoirComboBox;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Represents the game actions panel.
 * Extends <code>JPanel</code>.
 */
public final class GameActionsPanel extends JPanel {

    /** Background stored as <code>Color</code>. */
    private static final Color BACKGROUND = InvestigationSkin.PANEL;
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = InvestigationSkin.GOLD;
    /** Text stored as <code>Color</code>. */
    private static final Color TEXT = InvestigationSkin.IVORY;
    /** Secondary text stored as <code>Color</code>. */
    private static final Color SECONDARY_TEXT = InvestigationSkin.MUTED;
    /** Button background stored as <code>Color</code>. */
    private static final Color BUTTON_BACKGROUND = NoirTheme.SURFACE;
    /** Border color stored as <code>Color</code>. */
    private static final Color BORDER_COLOR = InvestigationSkin.EDGE;

    /** Detective dialog stored as <code>NoirDialog</code>. */
    private NoirDialog detectiveDialog;
    private DetectiveCard notebook;

    /** One notebook per board, independent of the modeless dialog lifetime. */
    public DetectiveCard notebook() {
        if (notebook == null) {
            notebook = new DetectiveCard(GameSetup.createActors(), GameSetup.createWeapons(), GameSetup.createRoomCards());
        }
        return notebook;
    }

    /** Accusation dialog stored as <code>NoirDialog</code>. */
    private NoirDialog accusationDialog;
    /** Suggestion dialog stored as <code>NoirDialog</code>. */
    private NoirDialog suggestionDialog;

    /** Dice roll panel stored as <code>DiceRollPanel</code>. */
    private final DiceRollPanel diceRollPanel;
    /** Dice model stored as <code>Dice</code>. */
    private final Dice diceModel;

    /** On dice requested stored as <code>Runnable</code>. */
    private Runnable onDiceRequested;
    /** On secret passage requested stored as <code>Runnable</code>. */
    private Runnable onSecretPassageRequested;

    /** On dice rolled stored as <code>BiConsumer&lt;Integer, Integer&gt;</code>. */
    private BiConsumer<Integer, Integer> onDiceRolled;

    /** On accusation confirmed stored as <code>Consumer&lt;AccusationCard.AccusationSelection&gt;</code>. */
    private Consumer<AccusationCard.AccusationSelection>
            onAccusationConfirmed;

    /** On suggestion confirmed stored as <code>Consumer&lt;AccusationCard.AccusationSelection&gt;</code>. */
    private Consumer<AccusationCard.AccusationSelection>
            onSuggestionConfirmed;

    /** Suggestion room stored as <code>String</code>. */
    private String suggestionRoom;

    /** Detective button stored as <code>JButton</code>. */
    private final JButton detectiveButton =
            InvestigationSkin.action(
                    "Detective Notebook",
                    "Review your evidence",
                    "notebook",
                    false,
                    false
            );

    /** Accusation button stored as <code>JButton</code>. */
    private final JButton accusationButton =
            InvestigationSkin.action(
                    "Make an Accusation",
                    "Reveal your final theory",
                    "accusation",
                    false,
                    true
            );

    /** Dice button stored as <code>JButton</code>. */
    private final JButton diceButton =
            InvestigationSkin.action(
                    "Roll Dice",
                    "Make your next move",
                    "dice",
                    true,
                    false
            );

    /** Suggestion button stored as <code>JButton</code>. */
    private final JButton suggestionButton =
            InvestigationSkin.action(
                    "Suggest",
                    "Test a theory",
                    "notebook",
                    false,
                    false
            );

    /** Secret passage button stored as <code>JButton</code>. */
    private final JButton secretPassageButton =
            InvestigationSkin.action(
                    "Passage",
                    "Travel secretly",
                    "end",
                    false,
                    false
            );

    /** End turn button stored as <code>JButton</code>. */
    private final JButton endTurnButton =
            InvestigationSkin.action(
                    "End Turn",
                    "Finish your investigation turn",
                    "end",
                    false,
                    false
            );

    /** Buttons panel stored as <code>JPanel</code>. */
    private final JPanel buttonsPanel = new JPanel();

    /** Dice pulse timer stored as <code>Timer</code>. */
    private final Timer dicePulseTimer =
            new Timer(33, event -> repaint());

    /** Dice pulse started at stored as <code>long</code>. */
    private long dicePulseStartedAt;

    /** Dice result panel stored as <code>JPanel</code>. */
    private final JPanel diceResultPanel =
            new JPanel(new BorderLayout());

    /** Dice result label stored as <code>JLabel</code>. */
    private final JLabel diceResultLabel =
            new JLabel("", SwingConstants.CENTER);

    /** Dice result hint stored as <code>JLabel</code>. */
    private final JLabel diceResultHint =
            new JLabel("", SwingConstants.CENTER);

    /** Dice result visible stored as <code>boolean</code>. */
    private boolean diceResultVisible;

    /**
     * Creates a new <code>GameActionsPanel</code>.
     */
    public GameActionsPanel() {
        this(new Dice());
    }

    /**
     * Creates a new <code>GameActionsPanel</code>.
     *
     * @param dice dice (<code>Dice</code>)
     */
    public GameActionsPanel(Dice dice) {
        super(new BorderLayout(0, 6));

        diceModel = Objects.requireNonNull(
                dice,
                "Dice model cannot be null"
        );

        diceRollPanel = new DiceRollPanel(
                diceModel,
                new Random()
        );

        diceRollPanel.setVisible(false);

        diceRollPanel.setOnRollComplete((first, second) -> {
            showDiceResult(first, second);

            if (onDiceRolled != null) {
                onDiceRolled.accept(first, second);
            }
        });

        setBackground(BACKGROUND);
        setBorder(InvestigationSkin.frame(7));

        add(createActionsHeader(), BorderLayout.NORTH);

        detectiveButton.addActionListener(
                event -> toggleDetectiveCard()
        );

        accusationButton.addActionListener(
                event -> showAccusationCard()
        );

        suggestionButton.addActionListener(
                event -> showSuggestionCard()
        );

        secretPassageButton.addActionListener(event -> {
            if (secretPassageButton.isEnabled()
                    && onSecretPassageRequested != null) {

                onSecretPassageRequested.run();
            }
        });

        diceButton.addActionListener(
                event -> showDiceOnTable()
        );

        suggestionButton.setEnabled(false);
        secretPassageButton.setEnabled(false);

        configureEndTurnButton();
        configureDiceResultPanel();

        buttonsPanel.setLayout(
                new BoxLayout(
                        buttonsPanel,
                        BoxLayout.Y_AXIS
                )
        );

        buttonsPanel.setOpaque(false);

        rebuildActionsLayout();

        add(buttonsPanel, BorderLayout.CENTER);

        diceButton.addPropertyChangeListener(
                "enabled",
                event -> updateDicePulse()
        );

        diceButton.addHierarchyListener(
                event -> updateDicePulse()
        );

        updateDicePulse();
    }

    /**
     * Reports whether network investigation applies.
     *
     * @return whether network investigation applies
     */
    private boolean isNetworkInvestigation() {
        return onSuggestionConfirmed != null
                || onSecretPassageRequested != null;
    }

    /**
     * Performs the rebuild actions layout operation.
     */
    private void rebuildActionsLayout() {
        buttonsPanel.removeAll();

        buttonsPanel.add(diceButton);
        buttonsPanel.add(Box.createVerticalStrut(4));

        buttonsPanel.add(detectiveButton);
        buttonsPanel.add(Box.createVerticalStrut(4));

        if (isNetworkInvestigation()) {
            accusationButton.setText("Accuse");

            suggestionButton.setVisible(true);
            secretPassageButton.setVisible(true);

            buttonsPanel.add(
                    createActionRow(
                            suggestionButton,
                            secretPassageButton
                    )
            );

            buttonsPanel.add(Box.createVerticalStrut(4));

            if (endTurnButton.isVisible()) {
                buttonsPanel.add(
                        createActionRow(
                                accusationButton,
                                endTurnButton
                        )
                );
            } else {
                buttonsPanel.add(accusationButton);
            }

        } else {
            accusationButton.setText("Make an Accusation");

            suggestionButton.setVisible(false);
            secretPassageButton.setVisible(false);

            buttonsPanel.add(accusationButton);

            if (endTurnButton.isVisible()) {
                buttonsPanel.add(Box.createVerticalStrut(4));
                buttonsPanel.add(endTurnButton);
            }
        }

        buttonsPanel.revalidate();
        buttonsPanel.repaint();

        revalidate();
        repaint();
    }

    /**
     * Creates the action row.
     *
     * @param first first (<code>JButton</code>)
     * @param second second (<code>JButton</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createActionRow(
            JButton first,
            JButton second
    ) {
        JPanel row = new JPanel(
                new GridLayout(1, 2, 4, 0)
        );

        row.setOpaque(false);

        row.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );

        row.setPreferredSize(
                new Dimension(280, 44)
        );

        row.setMinimumSize(
                new Dimension(260, 44)
        );

        row.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 44)
        );

        row.add(first);
        row.add(second);

        return row;
    }

    /**
     * Updates the dice pulse.
     */
    private void updateDicePulse() {
        if (diceButton.isEnabled()
                && diceButton.isShowing()) {

            if (!dicePulseTimer.isRunning()) {
                dicePulseStartedAt = System.nanoTime();
                dicePulseTimer.start();
            }

        } else {
            dicePulseTimer.stop();
        }

        repaint();
    }

    /**
     * Paints the children.
     *
     * @param g graphics context used for rendering
     */
    @Override
    protected void paintChildren(Graphics g) {
        super.paintChildren(g);

        if (!dicePulseTimer.isRunning()
                || diceButton.getParent() == null) {
            return;
        }

        Rectangle bounds = SwingUtilities.convertRectangle(
                diceButton.getParent(),
                diceButton.getBounds(),
                this
        );

        if (bounds.width < 10 || bounds.height < 10) {
            return;
        }

        double elapsed =
                (System.nanoTime() - dicePulseStartedAt)
                        / 1_000_000_000.0;

        double pulse =
                (Math.cos(elapsed * Math.PI * 2 / 1.6) + 1)
                        / 2;

        Graphics2D g2 = (Graphics2D) g.create();

        try {
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setColor(
                    new Color(
                            241,
                            210,
                            157,
                            (int) (25 + pulse * 140)
                    )
            );

            g2.setStroke(
                    new BasicStroke(2f)
            );

            g2.draw(
                    InvestigationSkin.plate(
                            bounds.x + 3,
                            bounds.y + 3,
                            bounds.width - 7,
                            bounds.height - 7,
                            7
                    )
            );

        } finally {
            g2.dispose();
        }
    }

    /**
     * Creates the actions header.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createActionsHeader() {
        JPanel header = new JPanel(
                new BorderLayout(0, 5)
        );

        header.setOpaque(false);

        JLabel title = new JLabel("DETECTIVE ACTIONS");

        title.setFont(InvestigationSkin.HEADING);
        title.setForeground(TEXT);

        JLabel subtitle = new JLabel(
                "Your investigation tools"
        );

        subtitle.setFont(NoirTheme.SUBTITLE_FONT);
        subtitle.setForeground(SECONDARY_TEXT);

        JPanel titlePanel = new JPanel();

        titlePanel.setLayout(
                new BoxLayout(
                        titlePanel,
                        BoxLayout.Y_AXIS
                )
        );

        titlePanel.setOpaque(false);

        titlePanel.add(title);
        titlePanel.add(Box.createVerticalStrut(2));
        titlePanel.add(subtitle);

        JPanel titleRow = new JPanel(
                new BorderLayout(8, 0)
        );

        titleRow.setOpaque(false);

        titleRow.add(
                createActionsIcon(),
                BorderLayout.WEST
        );

        titleRow.add(
                titlePanel,
                BorderLayout.CENTER
        );

        JPanel separator = new JPanel();

        separator.setBackground(BORDER_COLOR);
        separator.setPreferredSize(
                new Dimension(1, 1)
        );

        header.add(
                titleRow,
                BorderLayout.CENTER
        );

        header.add(
                separator,
                BorderLayout.SOUTH
        );

        return header;
    }

    /**
     * Creates the actions icon.
     *
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createActionsIcon() {
        JComponent icon = new JComponent() {

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();

                try {
                    g2.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON
                    );

                    g2.setColor(GOLD);

                    g2.setStroke(
                            new BasicStroke(
                                    1.6f,
                                    BasicStroke.CAP_ROUND,
                                    BasicStroke.JOIN_ROUND
                            )
                    );

                    int x = (getWidth() - 26) / 2;
                    int y = (getHeight() - 26) / 2;

                    g2.translate(x, y);

                    g2.drawOval(2, 2, 16, 16);
                    g2.drawLine(15, 15, 23, 23);
                    g2.drawArc(5, 5, 10, 10, 40, 100);

                } finally {
                    g2.dispose();
                }
            }
        };

        icon.setPreferredSize(
                new Dimension(30, 30)
        );

        return icon;
    }

    // DETECTIVE NOTEBOOK

    /**
     * Performs the toggle detective card operation.
     */
    public void toggleDetectiveCard() {
        if (detectiveDialog == null
                || !detectiveDialog.isDisplayable()) {

            createDetectiveDialog();
        }

        if (detectiveDialog.isVisible()) {

            detectiveDialog.setVisible(false);
            detectiveButton.setSelected(false);

        } else {

            detectiveDialog.setVisible(true);
            detectiveDialog.toFront();

            detectiveButton.setSelected(true);
        }
    }

    /**
     * Shows the detective card.
     */
    public void showDetectiveCard() {
        if (detectiveDialog == null
                || !detectiveDialog.isDisplayable()) {

            createDetectiveDialog();
        }

        detectiveDialog.setVisible(true);
        detectiveDialog.toFront();

        detectiveButton.setSelected(true);
    }

    /**
     * Creates the detective dialog.
     */
    private void createDetectiveDialog() {
        Window owner =
                SwingUtilities.getWindowAncestor(this);

        detectiveDialog = new NoirDialog(
                owner,
                "DETECTIVE NOTEBOOK",
                "Every clue brings you closer to the truth.",
                Dialog.ModalityType.MODELESS
        );

        detectiveDialog.setDefaultCloseOperation(
                WindowConstants.HIDE_ON_CLOSE
        );

        detectiveDialog.setBody(notebook());
        detectiveDialog.setSize(560, 720);

        detectiveDialog.setLocationRelativeTo(owner);

        NoirDialog currentDialog = detectiveDialog;

        detectiveDialog.addWindowListener(
                new WindowAdapter() {

                    @Override
                    public void windowClosing(WindowEvent event) {
                        detectiveButton.setSelected(false);
                    }

                    @Override
                    public void windowClosed(WindowEvent event) {
                        detectiveButton.setSelected(false);

                        if (detectiveDialog == currentDialog) {
                            detectiveDialog = null;
                        }
                    }
                }
        );
    }

    // FINAL ACCUSATIONS

    /**
     * Sets the on accusation confirmed.
     *
     * @param listener listener to use for notifications
     */
    public void setOnAccusationConfirmed(
            Consumer<AccusationCard.AccusationSelection> listener
    ) {
        onAccusationConfirmed = listener;

        if (listener == null) {
            closeAccusationDialog();
        }
    }

    /**
     * Shows the accusation card.
     */
    public void showAccusationCard() {
        if (!accusationButton.isEnabled()) {
            return;
        }

        if (accusationDialog == null
                || !accusationDialog.isDisplayable()) {

            createAccusationDialog();
        }

        accusationDialog.setVisible(true);
        accusationDialog.toFront();
    }

    /**
     * Creates the accusation dialog.
     */
    private void createAccusationDialog() {
        Window owner =
                SwingUtilities.getWindowAncestor(this);

        NoirDialog dialog = new NoirDialog(
                owner,
                "FINAL ACCUSATION",
                "Present your theory. Reveal the truth.",
                Dialog.ModalityType.MODELESS
        );

        accusationDialog = dialog;

        dialog.setDefaultCloseOperation(
                WindowConstants.DISPOSE_ON_CLOSE
        );

        AccusationCard card = new AccusationCard(
                GameSetup.createActors(),
                GameSetup.createWeapons(),
                GameSetup.createRoomCards(),
                selection -> {

                    if (accusationDialog != dialog
                            || !dialog.isDisplayable()
                            || !accusationButton.isEnabled()
                            || onAccusationConfirmed == null
                            || selection == null) {
                        return;
                    }

                    if (selection.actor() == null
                            || selection.weapon() == null
                            || selection.room() == null
                            || GameSetup.isAccusationRoom(
                            selection.room().getName()
                    )) {
                        return;
                    }

                    onAccusationConfirmed.accept(selection);
                }
        );

        dialog.setBody(card);

        dialog.setSize(560, 800);

        dialog.setLocationRelativeTo(owner);

        dialog.addWindowListener(
                new WindowAdapter() {

                    @Override
                    public void windowClosed(WindowEvent event) {
                        if (accusationDialog == dialog) {
                            accusationDialog = null;
                        }
                    }
                }
        );
    }

    /**
     * Closes the accusation dialog.
     */
    private void closeAccusationDialog() {
        NoirDialog dialog = accusationDialog;

        accusationDialog = null;

        if (dialog != null) {
            dialog.dispose();
        }
    }

    // SUGGESTIONS

    /**
     * Sets the on suggestion confirmed.
     *
     * @param listener listener to use for notifications
     */
    public void setOnSuggestionConfirmed(
            Consumer<AccusationCard.AccusationSelection> listener
    ) {
        onSuggestionConfirmed = listener;

        if (listener == null) {
            suggestionButton.setEnabled(false);
            suggestionRoom = null;

            closeSuggestionDialog();
        }

        rebuildActionsLayout();
    }

    /**
     * Sets the suggestion room.
     *
     * @param roomName room name (<code>String</code>)
     */
    public void setSuggestionRoom(String roomName) {
        String validRoom = null;

        if (roomName != null
                && !roomName.isBlank()
                && !GameSetup.isAccusationRoom(roomName)) {

            for (Room room : GameSetup.createRoomCards()) {

                if (room.getName().equalsIgnoreCase(roomName)) {
                    validRoom = room.getName();
                    break;
                }
            }
        }

        if (!Objects.equals(suggestionRoom, validRoom)) {

            closeSuggestionDialog();

            suggestionRoom = validRoom;
        }

        if (suggestionRoom == null) {

            suggestionButton.setEnabled(false);

            suggestionButton.setToolTipText(
                    "Enter a room to make a suggestion."
            );

        } else {

            suggestionButton.setToolTipText(
                    "Make a suggestion in " + suggestionRoom
            );
        }
    }

    /**
     * Shows the suggestion card.
     */
    public void showSuggestionCard() {
        if (!suggestionButton.isEnabled()
                || onSuggestionConfirmed == null
                || suggestionRoom == null
                || GameSetup.isAccusationRoom(suggestionRoom)) {
            return;
        }

        if (suggestionDialog != null
                && suggestionDialog.isDisplayable()) {

            suggestionDialog.setVisible(true);
            suggestionDialog.toFront();

            return;
        }

        createSuggestionDialog();

        if (suggestionDialog != null) {
            suggestionDialog.setVisible(true);
            suggestionDialog.toFront();
        }
    }

    /**
     * Creates the suggestion dialog.
     */
    private void createSuggestionDialog() {
        String currentRoom = suggestionRoom;

        Room selectedRoom = GameSetup.createRoomCards()
                .stream()
                .filter(room ->
                        room.getName().equalsIgnoreCase(currentRoom)
                )
                .findFirst()
                .orElse(null);

        if (selectedRoom == null) {
            return;
        }

        Window owner =
                SwingUtilities.getWindowAncestor(this);

        NoirDialog dialog = new NoirDialog(
                owner,
                "MAKE A SUGGESTION",
                "Every theory brings you closer to the truth.",
                Dialog.ModalityType.MODELESS
        );

        suggestionDialog = dialog;

        dialog.setDefaultCloseOperation(
                WindowConstants.DISPOSE_ON_CLOSE
        );

        List<Actor> actors = GameSetup.createActors();
        List<Weapon> weapons = GameSetup.createWeapons();

        String[] actorNames = actors.stream()
                .map(Actor::getName)
                .toArray(String[]::new);

        String[] weaponNames = weapons.stream()
                .map(Weapon::getName)
                .toArray(String[]::new);

        NoirComboBox<String> actorSelector =
                new NoirComboBox<>(actorNames);

        NoirComboBox<String> weaponSelector =
                new NoirComboBox<>(weaponNames);

        actorSelector.setSelectedIndex(-1);
        weaponSelector.setSelectedIndex(-1);

        actorSelector.setMaximumRowCount(8);
        weaponSelector.setMaximumRowCount(8);

        JPanel content = new JPanel(
                new BorderLayout(0, 14)
        );

        content.setBackground(BACKGROUND);

        content.setBorder(
                BorderFactory.createEmptyBorder(
                        10,
                        14,
                        12,
                        14
                )
        );

        JPanel fields = createSuggestionFields(
                actorSelector, weaponSelector, currentRoom
        );

        JPanel footer = createSuggestionFooter(
                dialog, actorSelector, weaponSelector,
                actors, weapons, selectedRoom, currentRoom
        );

        content.add(fields, BorderLayout.CENTER);
        content.add(footer, BorderLayout.SOUTH);

        dialog.setBody(content);

        dialog.setSize(480, 405);

        dialog.setLocationRelativeTo(owner);

        dialog.addWindowListener(
                new WindowAdapter() {

                    @Override
                    public void windowClosed(WindowEvent event) {

                        if (suggestionDialog == dialog) {
                            suggestionDialog = null;
                        }
                    }
                }
        );
    }

    /**
     * Builds the cancel and submit buttons. Submit is enabled only for a full
     * selection while the suggestion is still allowed from the same room.
     *
     * @param dialog suggestion dialog (<code>NoirDialog</code>)
     * @param actorSelector suspect selector (<code>NoirComboBox&lt;String&gt;</code>)
     * @param weaponSelector weapon selector (<code>NoirComboBox&lt;String&gt;</code>)
     * @param actors suspects in selector order (<code>List&lt;Actor&gt;</code>)
     * @param weapons weapons in selector order (<code>List&lt;Weapon&gt;</code>)
     * @param selectedRoom room card of the suggestion (<code>Room</code>)
     * @param currentRoom room name the dialog was opened for (<code>String</code>)
     * @return the footer panel
     */
    private JPanel createSuggestionFooter(
            NoirDialog dialog,
            NoirComboBox<String> actorSelector,
            NoirComboBox<String> weaponSelector,
            List<Actor> actors,
            List<Weapon> weapons,
            Room selectedRoom,
            String currentRoom
    ) {
        JButton cancelButton =
                InvestigationSkin.action(
                        "Cancel",
                        "Review your notes",
                        "end",
                        false,
                        false
                );

        JButton confirmButton =
                InvestigationSkin.action(
                        "Submit Suggestion",
                        "Test your investigation theory",
                        "notebook",
                        true,
                        false
                );

        confirmButton.setEnabled(false);

        Runnable updateConfirmation = () -> {

            boolean validSelection =
                    actorSelector.getSelectedIndex() >= 0
                            && weaponSelector.getSelectedIndex() >= 0;

            boolean validRoom =
                    Objects.equals(
                            suggestionRoom,
                            currentRoom
                    );

            confirmButton.setEnabled(
                    validSelection
                            && validRoom
                            && suggestionButton.isEnabled()
                            && onSuggestionConfirmed != null
            );
        };

        actorSelector.addActionListener(
                event -> updateConfirmation.run()
        );

        weaponSelector.addActionListener(
                event -> updateConfirmation.run()
        );

        cancelButton.addActionListener(
                event -> closeSuggestionDialog()
        );

        confirmButton.addActionListener(event -> {

            if (suggestionDialog != dialog
                    || !dialog.isDisplayable()
                    || !suggestionButton.isEnabled()
                    || onSuggestionConfirmed == null
                    || !Objects.equals(
                    suggestionRoom,
                    currentRoom
            )) {
                return;
            }

            int actorIndex =
                    actorSelector.getSelectedIndex();

            int weaponIndex =
                    weaponSelector.getSelectedIndex();

            if (actorIndex < 0
                    || actorIndex >= actors.size()
                    || weaponIndex < 0
                    || weaponIndex >= weapons.size()) {
                return;
            }

            Actor actor = actors.get(actorIndex);
            Weapon weapon = weapons.get(weaponIndex);

            AccusationCard.AccusationSelection selection =
                    new AccusationCard.AccusationSelection(
                            actor,
                            weapon,
                            selectedRoom
                    );

            Consumer<AccusationCard.AccusationSelection>
                    callback = onSuggestionConfirmed;

            confirmButton.setEnabled(false);

            closeSuggestionDialog();

            callback.accept(selection);
        });

        JPanel footer = new JPanel(
                new GridLayout(1, 2, 8, 0)
        );

        footer.setOpaque(false);

        footer.add(cancelButton);
        footer.add(confirmButton);

        return footer;
    }

    /**
     * Builds the suggestion form fields: suspect, weapon, the locked current room
     * and the explanation below them.
     *
     * @param actorSelector suspect selector (<code>NoirComboBox&lt;String&gt;</code>)
     * @param weaponSelector weapon selector (<code>NoirComboBox&lt;String&gt;</code>)
     * @param currentRoom current room name (<code>String</code>)
     * @return the fields panel
     */
    private JPanel createSuggestionFields(
            NoirComboBox<String> actorSelector,
            NoirComboBox<String> weaponSelector,
            String currentRoom
    ) {
        JPanel fields = new JPanel();

        fields.setLayout(
                new BoxLayout(
                        fields,
                        BoxLayout.Y_AXIS
                )
        );

        fields.setOpaque(false);

        fields.add(
                createSuggestionField(
                        "01 / SELECT SUSPECT",
                        actorSelector
                )
        );

        fields.add(Box.createVerticalStrut(12));

        fields.add(
                createSuggestionField(
                        "02 / SELECT WEAPON",
                        weaponSelector
                )
        );

        fields.add(Box.createVerticalStrut(12));

        fields.add(
                createSuggestionField(
                        "03 / CURRENT LOCATION",
                        createLockedRoomField(currentRoom)
                )
        );

        JLabel explanation = new JLabel(
                "<html>Your suggestion must refer to the room "
                        + "you entered this turn. Other detectives "
                        + "may reveal evidence privately.</html>"
        );

        explanation.setFont(
                new Font(
                        "SansSerif",
                        Font.PLAIN,
                        11
                )
        );

        explanation.setForeground(SECONDARY_TEXT);

        explanation.setBorder(
                BorderFactory.createEmptyBorder(
                        8,
                        2,
                        0,
                        2
                )
        );

        explanation.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        fields.add(Box.createVerticalStrut(6));
        fields.add(explanation);

        return fields;
    }

    /**
     * Creates the suggestion field.
     *
     * @param title title (<code>String</code>)
     * @param input input (<code>JComponent</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createSuggestionField(
            String title,
            JComponent input
    ) {
        JPanel field = new JPanel(
                new BorderLayout(0, 6)
        );

        field.setOpaque(false);

        field.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        JLabel label = new JLabel(title);

        label.setFont(
                new Font(
                        "Georgia",
                        Font.BOLD,
                        12
                )
        );

        label.setForeground(GOLD);

        input.setPreferredSize(
                new Dimension(300, 36)
        );

        field.add(
                label,
                BorderLayout.NORTH
        );

        field.add(
                input,
                BorderLayout.CENTER
        );

        field.setMaximumSize(
                new Dimension(
                        Integer.MAX_VALUE,
                        field.getPreferredSize().height
                )
        );

        return field;
    }

    /**
     * Creates the locked room field.
     *
     * @param roomName room name (<code>String</code>)
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createLockedRoomField(String roomName) {
        JPanel roomPanel = new JPanel(
                new BorderLayout(8, 0)
        );

        roomPanel.setBackground(
                InvestigationSkin.SURFACE
        );

        roomPanel.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(BORDER_COLOR),
                        BorderFactory.createEmptyBorder(
                                6,
                                10,
                                6,
                                10
                        )
                )
        );

        JLabel roomLabel = new JLabel(roomName);

        roomLabel.setFont(
                new Font(
                        "Georgia",
                        Font.BOLD,
                        13
                )
        );

        roomLabel.setForeground(TEXT);

        JLabel lockedLabel = new JLabel("LOCKED");

        lockedLabel.setFont(
                new Font(
                        "SansSerif",
                        Font.BOLD,
                        10
                )
        );

        lockedLabel.setForeground(GOLD);

        roomPanel.add(
                roomLabel,
                BorderLayout.CENTER
        );

        roomPanel.add(
                lockedLabel,
                BorderLayout.EAST
        );

        return roomPanel;
    }

    /**
     * Closes the suggestion dialog.
     */
    private void closeSuggestionDialog() {
        NoirDialog dialog = suggestionDialog;

        suggestionDialog = null;

        if (dialog != null) {
            dialog.dispose();
        }
    }

    /**
     * Closes the investigation dialogs.
     */
    public void closeInvestigationDialogs() {
        closeSuggestionDialog();
        closeAccusationDialog();
    }

    // SECRET PASSAGES

    /**
     * Sets the on secret passage requested.
     *
     * @param listener listener to use for notifications
     */
    public void setOnSecretPassageRequested(Runnable listener) {
        onSecretPassageRequested = listener;

        if (listener == null) {
            secretPassageButton.setEnabled(false);
        }

        rebuildActionsLayout();
    }

    // DICE

    /**
     * Sets the on dice requested.
     * Updates <code>onDiceRequested</code>.
     *
     * @param listener listener to use for notifications
     */
    public void setOnDiceRequested(Runnable listener) {
        onDiceRequested = listener;
    }

    /**
     * Shows the dice on table.
     */
    public void showDiceOnTable() {
        if (onDiceRequested == null
                || !diceButton.isEnabled()) {
            return;
        }

        if (diceRollPanel.isVisible()
                || diceRollPanel.isHolding()
                || diceRollPanel.isRolling()) {
            return;
        }

        clearDiceResult();

        onDiceRequested.run();
    }

    /**
     * Shows the dice dialog.
     * Delegates to <code>showDiceOnTable</code>.
     */
    public void showDiceDialog() {
        showDiceOnTable();
    }

    /**
     * Sets the on dice rolled.
     * Updates <code>onDiceRolled</code>.
     *
     * @param listener listener to use for notifications
     */
    public void setOnDiceRolled(
            BiConsumer<Integer, Integer> listener
    ) {
        onDiceRolled = listener;
    }

    /**
     * Performs the configure dice result panel operation.
     */
    private void configureDiceResultPanel() {
        diceResultPanel.setOpaque(true);

        diceResultPanel.setBackground(
                BUTTON_BACKGROUND
        );

        diceResultPanel.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );

        diceResultPanel.setPreferredSize(
                new Dimension(280, 38)
        );

        diceResultPanel.setMinimumSize(
                new Dimension(160, 38)
        );

        diceResultPanel.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 38)
        );

        diceResultPanel.setBorder(
                BorderFactory.createLineBorder(
                        BORDER_COLOR
                )
        );

        diceResultLabel.setFont(
                new Font(
                        "Georgia",
                        Font.BOLD,
                        17
                )
        );

        diceResultLabel.setForeground(GOLD);

        diceResultHint.setFont(
                new Font(
                        "Arial",
                        Font.PLAIN,
                        10
                )
        );

        diceResultHint.setForeground(
                SECONDARY_TEXT
        );

        diceResultPanel.add(
                diceResultLabel,
                BorderLayout.CENTER
        );

        diceResultPanel.add(
                diceResultHint,
                BorderLayout.SOUTH
        );

        clearDiceResult();
    }

    /**
     * Shows the dice result.
     *
     * @param first first (<code>int</code>)
     * @param second second (<code>int</code>)
     */
    private void showDiceResult(int first, int second) {
        int total = first + second;

        diceResultLabel.setText(
                first + " + " + second + " = " + total
        );

        diceResultHint.setText("Dice roll result");

        diceResultPanel.setBackground(
                BUTTON_BACKGROUND
        );

        diceResultPanel.setBorder(
                BorderFactory.createLineBorder(GOLD)
        );

        diceResultVisible = true;

        diceResultPanel.setVisible(true);

        revalidate();
        repaint();
    }

    /**
     * Clears the dice result.
     */
    public void clearDiceResult() {
        diceResultLabel.setText("");
        diceResultHint.setText("");

        diceResultVisible = false;

        diceResultPanel.setVisible(false);

        revalidate();
        repaint();
    }

    /**
     * Reports whether dice result visible applies.
     * Reads <code>diceResultVisible</code>.
     *
     * @return whether dice result visible applies
     */
    public boolean isDiceResultVisible() {
        return diceResultVisible;
    }

    /**
     * Returns the dice result text.
     * Delegates to <code>diceResultLabel.getText</code>.
     *
     * @return the dice result text
     */
    public String getDiceResultText() {
        return diceResultLabel.getText();
    }

    // END TURN

    /**
     * Performs the configure end turn button operation.
     */
    private void configureEndTurnButton() {
        endTurnButton.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );

        endTurnButton.setVisible(false);
        endTurnButton.setEnabled(false);
    }

    /**
     * Shows the mock end turn button.
     * Delegates to <code>setOnEndTurnRequested</code>.
     *
     * @param onEndTurn on end turn (<code>Runnable</code>)
     */
    public void showMockEndTurnButton(Runnable onEndTurn) {
        setOnEndTurnRequested(onEndTurn);
    }

    /**
     * Sets the on end turn requested.
     *
     * @param listener listener to use for notifications
     */
    public void setOnEndTurnRequested(Runnable listener) {
        endTurnButton.setVisible(listener != null);

        for (var actionListener :
                endTurnButton.getActionListeners()) {

            endTurnButton.removeActionListener(
                    actionListener
            );
        }

        if (listener != null) {

            endTurnButton.addActionListener(event -> {

                if (endTurnButton.isEnabled()) {
                    listener.run();
                }
            });

        } else {

            endTurnButton.setEnabled(false);
        }

        rebuildActionsLayout();
    }

    // GETTERS

    /**
     * Returns the end turn button.
     * Reads <code>endTurnButton</code>.
     *
     * @return the end turn button
     */
    public JButton getEndTurnButton() {
        return endTurnButton;
    }

    /**
     * Returns the dice button.
     * Reads <code>diceButton</code>.
     *
     * @return the dice button
     */
    public JButton getDiceButton() {
        return diceButton;
    }

    /**
     * Returns the detective button.
     * Reads <code>detectiveButton</code>.
     *
     * @return the detective button
     */
    public JButton getDetectiveButton() {
        return detectiveButton;
    }

    /**
     * Returns the accusation button.
     * Reads <code>accusationButton</code>.
     *
     * @return the accusation button
     */
    public JButton getAccusationButton() {
        return accusationButton;
    }

    /**
     * Returns the suggestion button.
     * Reads <code>suggestionButton</code>.
     *
     * @return the suggestion button
     */
    public JButton getSuggestionButton() {
        return suggestionButton;
    }

    /**
     * Returns the secret passage button.
     * Reads <code>secretPassageButton</code>.
     *
     * @return the secret passage button
     */
    public JButton getSecretPassageButton() {
        return secretPassageButton;
    }

    /**
     * Returns the dice roll panel.
     * Reads <code>diceRollPanel</code>.
     *
     * @return the dice roll panel
     */
    public DiceRollPanel getDiceRollPanel() {
        return diceRollPanel;
    }

    /**
     * Removes the notify.
     */
    @Override
    public void removeNotify() {
        dicePulseTimer.stop();

        closeInvestigationDialogs();

        if (detectiveDialog != null) {
            NoirDialog dialog = detectiveDialog;

            detectiveDialog = null;

            dialog.dispose();
        }

        super.removeNotify();
    }
}