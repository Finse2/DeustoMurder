package ui.match.inGameScreen;

import ui.noir.NoirTheme;
import ui.noir.NoirScrollBarUI;
import game.core.Game;
import game.history.GameEvent;
import game.history.GameHistory;
import model.Actor;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicBoolean;
import ui.noir.NoirPopupMenu;
import ui.noir.NoirFileChooser;
import ui.noir.NoirComboBox;
import ui.history.CaseSummaryDialog;
import ui.noir.NoirMessageDialog;
import ui.noir.NoirImportDialog;
import java.util.concurrent.ExecutionException;

/** Vista del historial real: búsqueda, filtros, contador, CSV y turno actual. */
public final class GameHistoryPanel extends JPanel {

    /** Background stored as <code>Color</code>. */
    private static final Color BACKGROUND = NoirTheme.BACKGROUND;
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = NoirTheme.GOLD;
    /** Text stored as <code>Color</code>. */
    private static final Color TEXT = NoirTheme.TEXT;
    /** Blue stored as <code>Color</code>. */
    private static final Color BLUE = NoirTheme.GOLD;

    /** Secondary text stored as <code>Color</code>. */
    private static final Color SECONDARY_TEXT = NoirTheme.SECONDARY_TEXT;
    /** Button background stored as <code>Color</code>. */
    private static final Color BUTTON_BACKGROUND = NoirTheme.SURFACE;
    /** Hover background stored as <code>Color</code>. */
    private static final Color HOVER_BACKGROUND = NoirTheme.HOVER;
    /** Border color stored as <code>Color</code>. */
    private static final Color BORDER_COLOR = NoirTheme.BORDER;

    /** Hour stored as <code>DateTimeFormatter</code>. */
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    /** History stored as <code>GameHistory</code>. */
    private final GameHistory history;
    /** Player colors stored as <code>Map&lt;String, Color&gt;</code>. */
    private final Map<String, Color> playerColors = new HashMap<>();
    /** Entries stored as <code>JPanel</code>. */
    private final JPanel entries = new JPanel();
    /** Turn label stored as <code>JLabel</code>. */
    private final JLabel turnLabel = new JLabel("");
    /** Timer label stored as <code>JLabel</code>. */
    private final JLabel timerLabel = new JLabel("");
    /** Result count stored as <code>JLabel</code>. */
    private final JLabel resultCount = new JLabel("0 eventos");
    /** Turn box stored as <code>JPanel</code>. */
    private final JPanel turnBox = new JPanel(new BorderLayout(8, 0));
    /** Scroll pane stored as <code>JScrollPane</code>. */
    private final JScrollPane scrollPane;
    /** Search field stored as <code>JTextField</code>. */
    private final JTextField searchField = createSearchField();
    /** Type filter stored as <code>NoirComboBox&lt;Object&gt;</code>. */
    private final NoirComboBox<Object> typeFilter = new NoirComboBox<>();
    /** Player filter stored as <code>NoirComboBox&lt;String&gt;</code>. */
    private final NoirComboBox<String> playerFilter = new NoirComboBox<>();
    /** Date filter stored as <code>NoirComboBox&lt;String&gt;</code>. */
    private final NoirComboBox<String> dateFilter = new NoirComboBox<>(new String[]{"Todo", "1 h", "24 h", "7 d"});
    /** Limit filter stored as <code>NoirComboBox&lt;String&gt;</code>. */
    private final NoirComboBox<String> limitFilter = new NoirComboBox<>(new String[]{"Últ. 200", "Todos"});
    /** Refresh pending stored as <code>AtomicBoolean</code>. */
    private final AtomicBoolean refreshPending = new AtomicBoolean();
    /** History changed stored as <code>Runnable</code>. */
    private final Runnable historyChanged = this::refreshFromHistory;
    /** Timer changed stored as <code>Consumer&lt;Integer&gt;</code>. */
    private final Consumer<Integer> timerChanged = this::updateRemainingTime;

    /** Bound game stored as <code>Game</code>. */
    private Game boundGame;

    /** Turn hud stored as <code>TurnHUD</code>. */
    private TurnHUD turnHUD;
    /** Total turn seconds stored as <code>int</code>. */
    private int totalTurnSeconds;

    /** Updating players stored as <code>boolean</code>. */
    private boolean updatingPlayers;

    /**
     * Creates a new <code>GameHistoryPanel</code>.
     */
    public GameHistoryPanel() {
        this(new GameHistory(), List.of());
    }

    /**
     * Creates a new <code>GameHistoryPanel</code>.
     *
     * @param history history (<code>GameHistory</code>)
     * @param actors actors (<code>List&lt;Actor&gt;</code>)
     */
    public GameHistoryPanel(GameHistory history, List<Actor> actors) {
        super(new BorderLayout(0, 4));
        this.history = Objects.requireNonNull(history);
        for (Actor actor : actors) playerColors.put(actor.getName(), actor.getColor());

        setOpaque(true);
        setBackground(BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(5, 7, 5, 7));

        JPanel titleRow = createTitleRow();
        configureFilters();
        add(createHeading(titleRow), BorderLayout.NORTH);
        scrollPane = createEntriesPane();
        add(scrollPane, BorderLayout.CENTER);
        configureTurnBox();

        history.addChangeListener(historyChanged);
        refreshFromHistory();
    }

    /**
     * Builds the journal title row: icon, title, subtitle and the options menu button.
     *
     * @return the title row
     */
    private JPanel createTitleRow() {
        // JOURNAL TITLE
        JLabel title = new JLabel("CASE JOURNAL");

        title.setFont(NoirTheme.TITLE_FONT);
        title.setForeground(NoirTheme.TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        // JOURNAL SUBTITLE
        JLabel subtitle = new JLabel("Confidential investigation records");

        subtitle.setFont(new Font("Georgia", Font.PLAIN, 11));
        subtitle.setForeground(SECONDARY_TEXT);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        NoirPopupMenu actions =
                new NoirPopupMenu("Journal options");

        actions.addAction(
                "Import Records",
                NoirPopupMenu.MenuIcon.IMPORT,
                this::importHistory
        );

        actions.addAction(
                "Export Records",
                NoirPopupMenu.MenuIcon.EXPORT,
                this::exportHistory
        );

        actions.addDivider();

        actions.addAction(
                "Case Summary",
                NoirPopupMenu.MenuIcon.SUMMARY,
                this::showSummary
        );
        JButton optionsButton = miniButton("...");

        optionsButton.setToolTipText("Journal options");

        optionsButton.putClientProperty(
                "doNotCancelPopup",
                actions.getClientProperty("doNotCancelPopup")
        );

        optionsButton.addActionListener(event -> {

            if (actions.isVisible()) {

                actions.setVisible(false);

            } else {

                actions.show(
                        optionsButton,
                        optionsButton.getWidth()
                                - actions.getPreferredSize().width,
                        optionsButton.getHeight() + 5
                );
            }
        });

        // TITLE AND SUBTITLE
        JPanel titleContent = new JPanel();

        titleContent.setLayout(
                new BoxLayout(titleContent, BoxLayout.Y_AXIS)
        );

        titleContent.setOpaque(false);

        titleContent.add(Box.createVerticalGlue());
        titleContent.add(title);
        titleContent.add(Box.createVerticalStrut(3));
        titleContent.add(subtitle);
        titleContent.add(Box.createVerticalGlue());

        // JOURNAL ICON
        JLabel journalIcon = new JLabel(new RegistryIcon());

        journalIcon.setPreferredSize(new Dimension(30, 36));
        journalIcon.setHorizontalAlignment(SwingConstants.CENTER);

        // TITLE ROW
        JPanel titleRow = new JPanel(new BorderLayout(8, 0));

        titleRow.setOpaque(false);

        titleRow.setBorder(
                BorderFactory.createEmptyBorder(5, 3, 5, 3)
        );

        titleRow.add(journalIcon, BorderLayout.WEST);
        titleRow.add(titleContent, BorderLayout.CENTER);
        titleRow.add(optionsButton, BorderLayout.EAST);
        titleRow.setAlignmentX(LEFT_ALIGNMENT);
        return titleRow;
    }

    /**
     * Configures the search field, the filter combo boxes and the result counter.
     * The filters are kept off screen in the compact sidebar journal but still drive the listing.
     */
    private void configureFilters() {
        searchField.setToolTipText("Buscar por jugador, tipo o descripción");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent event) { refreshFromHistory(); }
            public void removeUpdate(DocumentEvent event) { refreshFromHistory(); }
            public void changedUpdate(DocumentEvent event) { refreshFromHistory(); }
        });

        typeFilter.addItem("Tipo: todos");
        for (GameEvent.Type type : GameEvent.Type.values()) typeFilter.addItem(type);
        playerFilter.addItem("Jugador: todos");
        typeFilter.addActionListener(event -> refreshFromHistory());
        playerFilter.addActionListener(event -> { if (!updatingPlayers) refreshFromHistory(); });
        dateFilter.addActionListener(event -> refreshFromHistory());
        limitFilter.addActionListener(event -> refreshFromHistory());

        typeFilter.setToolTipText("Filtrar por tipo de evento");
        playerFilter.setToolTipText("Filtrar por jugador");
        dateFilter.setToolTipText("Filtrar por antigüedad del evento");
        limitFilter.setToolTipText("Número máximo de eventos visibles");
        for (NoirComboBox<?> combo : List.of(
                typeFilter, playerFilter, dateFilter, limitFilter)) {
            combo.setPreferredSize(new Dimension(140, 34));
            combo.setMaximumRowCount(8);
        }

        JPanel filters = new JPanel(new GridLayout(2, 2, 6, 5));

        filters.setOpaque(false);
        filters.add(typeFilter);
        filters.add(playerFilter);
        filters.add(dateFilter);
        filters.add(limitFilter);

        resultCount.setForeground(NoirTheme.SECONDARY_TEXT);
        resultCount.setFont(NoirTheme.SUBTITLE_FONT);
        searchField.setAlignmentX(LEFT_ALIGNMENT);
        filters.setPreferredSize(new Dimension(280, 73));
        filters.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 73)
        );

        filters.setAlignmentX(LEFT_ALIGNMENT);
        resultCount.setAlignmentX(LEFT_ALIGNMENT);
    }

    /**
     * Builds the journal heading with its separators and event count.
     *
     * @param titleRow title row (<code>JPanel</code>)
     * @return the heading
     */
    private JPanel createHeading(JPanel titleRow) {
        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        // HEADER
        heading.add(titleRow);
        heading.add(Box.createVerticalStrut(5));

        // GOLD SEPARATOR
        JPanel goldSeparator = new JPanel();

        goldSeparator.setBackground(GOLD);
        goldSeparator.setAlignmentX(Component.LEFT_ALIGNMENT);
        goldSeparator.setPreferredSize(new Dimension(1, 1));
        goldSeparator.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 1)
        );

        heading.add(goldSeparator);
        heading.add(Box.createVerticalStrut(8));

        // Compact journal: no search or filter controls in the match sidebar.

        // EVENT COUNT
        heading.add(resultCount);
        heading.add(Box.createVerticalStrut(4));

        // BOTTOM SEPARATOR
        JSeparator bottomSeparator = new JSeparator();

        bottomSeparator.setForeground(BORDER_COLOR);
        bottomSeparator.setBackground(BORDER_COLOR);
        bottomSeparator.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 2)
        );

        bottomSeparator.setAlignmentX(Component.LEFT_ALIGNMENT);

        heading.add(bottomSeparator);
        return heading;
    }

    /**
     * Builds the scrollable list of journal entries.
     *
     * @return the scroll pane
     */
    private JScrollPane createEntriesPane() {
        entries.setLayout(new BoxLayout(entries, BoxLayout.Y_AXIS));
        entries.setBackground(BACKGROUND);
        entries.setBorder(
                BorderFactory.createEmptyBorder(5, 3, 5, 3)
        );
        JScrollPane scrollPane = new JScrollPane(
                entries,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );

        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setViewportBorder(null);
        scrollPane.setBackground(BACKGROUND);
        scrollPane.getViewport().setBackground(BACKGROUND);

        // CUSTOM SCROLLBAR
        styleScrollBar(scrollPane.getVerticalScrollBar());
        return scrollPane;
    }

    /** Styles the current turn box shown with the journal. */
    private void configureTurnBox() {
        JLabel turnIcon = new JLabel("◉");
        turnIcon.setForeground(BLUE);
        turnIcon.setFont(new Font("SansSerif", Font.BOLD, 22));
        turnLabel.setFont(new Font("Serif", Font.PLAIN, 13));
        turnLabel.setForeground(new Color(105, 182, 227));
        timerLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        timerLabel.setForeground(GOLD);

        turnBox.setBackground(new Color(8, 28, 41));
        turnBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(74, 104, 119), 1, true),
                BorderFactory.createEmptyBorder(4, 6, 4, 6)));
        turnBox.add(turnIcon, BorderLayout.WEST);
        turnBox.add(turnLabel, BorderLayout.CENTER);
        turnBox.add(timerLabel, BorderLayout.EAST);
    }

    /**
     * Returns the result of the mini button operation.
     *
     * @param label label (<code>String</code>)
     * @return the resulting <code>JButton</code> value
     */
    private static JButton miniButton(String label) {

        JButton button = new JButton(label) {

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                // BACKGROUND
                if (getModel().isPressed()) {
                    g2.setColor(BACKGROUND);
                } else if (getModel().isRollover()) {
                    g2.setColor(HOVER_BACKGROUND);
                } else {
                    g2.setColor(BUTTON_BACKGROUND);
                }

                g2.fillRoundRect(
                        1, 1,
                        getWidth() - 3,
                        getHeight() - 3,
                        10, 10
                );

                // BORDER
                g2.setColor(
                        getModel().isRollover()
                                ? GOLD
                                : BORDER_COLOR
                );

                g2.setStroke(new BasicStroke(1f));

                g2.drawRoundRect(
                        1, 1,
                        getWidth() - 3,
                        getHeight() - 3,
                        10, 10
                );

                // THREE DOTS ICON
                g2.setColor(GOLD);

                int centerX = getWidth() / 2;
                int centerY = getHeight() / 2;

                for (int i = -1; i <= 1; i++) {

                    g2.fillOval(
                            centerX + i * 7 - 2,
                            centerY - 2,
                            4, 4
                    );
                }

                g2.dispose();
            }
        };

        button.setPreferredSize(new Dimension(36, 34));
        button.setOpaque(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);

        button.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        return button;
    }

    /**
     * Creates the search field.
     *
     * @return the resulting <code>JTextField</code> value
     */
    private JTextField createSearchField() {
        JTextField field = new JTextField() {
            private double progress = 0;
            private final Timer morphTimer = new Timer(16, e -> animate());

            {
                getDocument().addDocumentListener(new DocumentListener() {
                    public void insertUpdate(DocumentEvent e) { startMorph(); }
                    public void removeUpdate(DocumentEvent e) { startMorph(); }
                    public void changedUpdate(DocumentEvent e) { startMorph(); }
                });

                addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseClicked(java.awt.event.MouseEvent e) {
                        if (SwingUtilities.isLeftMouseButton(e)
                                && e.getX() < 32 && !getText().isEmpty()
                                && isEnabled() && isEditable()) {
                            setText("");
                            requestFocusInWindow();
                        }
                    }
                });
            }

            private void startMorph() {
                if (isShowing()) morphTimer.start();
                else {
                    progress = getText().isEmpty() ? 0 : 1;
                    repaint();
                }
            }

            private void animate() {
                double target = getText().isEmpty() ? 0 : 1;
                progress += (target - progress) * 0.22;

                if (!isShowing() || Math.abs(target - progress) < 0.01) {
                    progress = target;
                    morphTimer.stop();
                }

                repaint();
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);

                g2.setColor(BACKGROUND);
                g2.fillRoundRect(1, 1, getWidth() - 3,
                        getHeight() - 3, 12, 12);

                g2.setColor(hasFocus() ? GOLD : BORDER_COLOR);
                g2.setStroke(new BasicStroke(hasFocus() ? 1.5f : 1f));
                g2.drawRoundRect(1, 1, getWidth() - 3,
                        getHeight() - 3, 12, 12);

                g2.translate(19, getHeight() / 2.0);
                g2.setStroke(new BasicStroke(1.7f,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

                Graphics2D search = (Graphics2D) g2.create();
                search.setComposite(AlphaComposite.SrcOver.derive(
                        (float) (1 - progress)));
                search.setColor(hasFocus() ? GOLD : SECONDARY_TEXT);
                search.rotate(progress * Math.PI / 3);
                search.drawOval(-7, -7, 11, 11);
                search.drawLine(2, 2, 8, 8);
                search.dispose();

                Graphics2D clear = (Graphics2D) g2.create();
                clear.setComposite(AlphaComposite.SrcOver.derive(
                        (float) progress));
                clear.setColor(GOLD);
                clear.rotate((1 - progress) * -Math.PI / 2);
                clear.drawLine(-5, -5, 5, 5);
                clear.drawLine(-5, 5, 5, -5);
                clear.dispose();

                g2.dispose();
                super.paintComponent(g);

                if (getText().isEmpty()) {
                    Graphics2D placeholder = (Graphics2D) g.create();
                    placeholder.setColor(SECONDARY_TEXT);
                    placeholder.setFont(getFont());

                    FontMetrics fm = placeholder.getFontMetrics();
                    int y = (getHeight() - fm.getHeight()) / 2
                            + fm.getAscent();

                    placeholder.drawString("Search evidence...",
                            getInsets().left, y);
                    placeholder.dispose();
                }
            }

            @Override
            public void removeNotify() {
                morphTimer.stop();
                progress = getText().isEmpty() ? 0 : 1;
                super.removeNotify();
            }
        };

        field.setFont(new Font("Arial", Font.PLAIN, 12));
        field.setForeground(TEXT);
        field.setCaretColor(GOLD);
        field.setSelectionColor(HOVER_BACKGROUND);
        field.setSelectedTextColor(TEXT);
        field.setOpaque(false);
        field.setBorder(BorderFactory.createEmptyBorder(5, 36, 5, 10));
        field.setPreferredSize(new Dimension(280, 34));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);

        field.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusGained(java.awt.event.FocusEvent e) {
                field.repaint();
            }

            public void focusLost(java.awt.event.FocusEvent e) {
                field.repaint();
            }
        });

        return field;
    }

    /**
     * Performs the style scroll bar operation.
     *
     * @param scrollBar scroll bar (<code>JScrollBar</code>)
     */
    private void styleScrollBar(JScrollBar scrollBar) {

        scrollBar.setPreferredSize(new Dimension(9, 9));
        scrollBar.setOpaque(false);
        scrollBar.setUnitIncrement(16);

        scrollBar.setUI(new NoirScrollBarUI());
    }

    /**
     * Performs the bind turn hud operation.
     *
     * @param turnHUD turn hud (<code>TurnHUD</code>)
     * @param totalSeconds total seconds (<code>int</code>)
     */
    public void bindTurnHUD(TurnHUD turnHUD, int totalSeconds) {
        this.turnHUD = Objects.requireNonNull(turnHUD);
        this.totalTurnSeconds = Math.max(1, totalSeconds);
    }

    /** Vincular solo si este panel visualiza game.getGameHistory(). */
    public void bindTimer(Game game) {
        if (game != null && game.getGameHistory() != history) {
            throw new IllegalArgumentException("The panel and game must share the same history");
        }
        if (boundGame != null) boundGame.removeTurnTimeListener(timerChanged);
        boundGame = game;
        timerLabel.setText("");
        if (game != null) game.addTurnTimeListener(timerChanged);
    }

    /**
     * Updates the remaining time.
     *
     * @param seconds seconds (<code>int</code>)
     */
    private void updateRemainingTime(int seconds) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> updateRemainingTime(seconds)
            );

            return;
        }

        if (turnHUD != null) {
            turnHUD.updateTimer(seconds, totalTurnSeconds);
        }
    }

    /**
     * Refreshes the from history.
     */
    private void refreshFromHistory() {
        if (!SwingUtilities.isEventDispatchThread()) {
            if (refreshPending.compareAndSet(false, true)) {
                SwingUtilities.invokeLater(() -> {
                    refreshPending.set(false);
                    refreshFromHistory();
                });
            }
            return;
        }

        List<GameEvent> all = history.getAllEvents();
        updatePlayerFilter(all);

        GameEvent activeTurn = null;
        for (GameEvent event : all) {
            if (event.getType() == GameEvent.Type.TURN_STARTED) activeTurn = event;
            if (event.getType() == GameEvent.Type.TURN_ENDED ||
                    event.getType() == GameEvent.Type.GAME_FINISHED) activeTurn = null;
        }
        turnBox.setVisible(activeTurn != null);
        if (activeTurn != null) turnLabel.setText("Turno: " + activeTurn.getPlayerName());

        GameEvent.Type type = typeFilter.getSelectedItem() instanceof GameEvent.Type selected ? selected : null;
        String player = playerFilter.getSelectedIndex() <= 0 ? null : (String) playerFilter.getSelectedItem();
        Instant from = switch (dateFilter.getSelectedIndex()) {
            case 1 -> Instant.now().minus(Duration.ofHours(1));
            case 2 -> Instant.now().minus(Duration.ofDays(1));
            case 3 -> Instant.now().minus(Duration.ofDays(7));
            default -> null;
        };
        List<GameEvent> filtered = history.filterEvents(searchField.getText(), type, null, player, from, null);
        int matching = filtered.size();
        if (limitFilter.getSelectedIndex() == 0 && matching > 200) {
            filtered = filtered.subList(matching - 200, matching);
        }

        JScrollBar bar = scrollPane.getVerticalScrollBar();
        boolean atBottom = bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - 20;
        int previousScroll = bar.getValue();

        entries.removeAll();
        for (GameEvent event : filtered) {

            JPanel card = createEntry(event);

            JPanel wrapper = new JPanel(new BorderLayout());

            wrapper.setOpaque(false);

            wrapper.setAlignmentX(Component.LEFT_ALIGNMENT);

            wrapper.setBorder(
                    BorderFactory.createEmptyBorder(0, 0, 6, 0)
            );

            wrapper.add(card, BorderLayout.CENTER);

            wrapper.setMaximumSize(
                    new Dimension(
                            Integer.MAX_VALUE,
                            card.getMaximumSize().height + 6
                    )
            );

            entries.add(wrapper);
        }
        resultCount.setText(filtered.size() + " visibles / " + matching + " filtrados / " + all.size() + " eventos");
        entries.revalidate();
        entries.repaint();
        SwingUtilities.invokeLater(() -> {
            if (atBottom) bar.setValue(bar.getMaximum());
            else bar.setValue(previousScroll);
        });
    }

    /**
     * Updates the player filter.
     *
     * @param all all (<code>List&lt;GameEvent&gt;</code>)
     */
    private void updatePlayerFilter(List<GameEvent> all) {
        String selected = (String) playerFilter.getSelectedItem();
        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (GameEvent event : all) if (!event.getPlayerName().isBlank()) names.add(event.getPlayerName());
        if (playerFilter.getItemCount() == names.size() + 1) {
            boolean identical = true;
            int index = 1;
            for (String name : names) {
                if (!name.equals(playerFilter.getItemAt(index++))) { identical = false; break; }
            }
            if (identical) return;
        }
        updatingPlayers = true;
        try {
            playerFilter.removeAllItems();
            playerFilter.addItem("Jugador: todos");
            for (String name : names) playerFilter.addItem(name);
            if (selected != null) playerFilter.setSelectedItem(selected);
            if (playerFilter.getSelectedIndex() < 0) playerFilter.setSelectedIndex(0);
        } finally {
            updatingPlayers = false;
        }
    }

    /**
     * Creates the entry.
     *
     * @param event event (<code>GameEvent</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createEntry(GameEvent event) {

        Color eventColor = getEventColor(event.getType());

        JPanel row = new JPanel(new BorderLayout(8, 0)) {

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                // CARD BACKGROUND
                g2.setColor(BUTTON_BACKGROUND);

                g2.fillRoundRect(
                        1, 1,
                        getWidth() - 3,
                        getHeight() - 3,
                        12, 12
                );

                // CARD BORDER
                g2.setColor(NoirTheme.INNER_BORDER);
                g2.setStroke(new BasicStroke(1f));

                g2.drawRoundRect(
                        1, 1,
                        getWidth() - 3,
                        getHeight() - 3,
                        12, 12
                );

                // EVENT COLOR INDICATOR
                g2.setColor(eventColor);

                g2.fillRoundRect(
                        5, 8,
                        3, getHeight() - 16,
                        3, 3
                );

                g2.dispose();
            }
        };

        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);

        row.setBorder(
                BorderFactory.createEmptyBorder(9, 14, 9, 9)
        );

        // EVENT ICON
        JComponent eventIcon = createEventIcon(
                event.getType()
        );

        // EVENT INFORMATION
        JPanel information = new JPanel(
                new BorderLayout(0, 5)
        );

        information.setOpaque(false);

        // EVENT HEADER
        JPanel eventHeader = new JPanel(
                new BorderLayout(5, 0)
        );

        eventHeader.setOpaque(false);

        JLabel typeLabel = new JLabel(
                event.getType().name().replace('_', ' ')
        );

        typeLabel.setFont(new Font("Arial", Font.BOLD, 10));
        typeLabel.setForeground(eventColor);

        JLabel timeLabel = new JLabel(
                HOUR.format(event.getTimestamp())
        );

        timeLabel.setFont(new Font("Arial", Font.PLAIN, 10));
        timeLabel.setForeground(SECONDARY_TEXT);

        eventHeader.add(typeLabel, BorderLayout.CENTER);
        eventHeader.add(timeLabel, BorderLayout.EAST);

        // EVENT DESCRIPTION
        String who = event.getPlayerName();
        String narrative = eventNarrative(event);

        Color playerColor = playerColors.getOrDefault(
                who, BLUE
        );

        String message = who.isBlank()
                ? escape(narrative)
                : "<span style='color:" + hex(playerColor)
                + "'><b>" + escape(who) + "</b></span> "
                + escape(narrative);

        JLabel description = new JLabel(
                "<html><div style='width:155px;"
                        + "color:" + hex(TEXT) + ";"
                        + "font-family:Arial;"
                        + "font-size:10px;'>"
                        + message
                        + "</div></html>"
        );

        information.add(eventHeader, BorderLayout.NORTH);
        information.add(description, BorderLayout.CENTER);

        // ADD COMPONENTS
        row.add(eventIcon, BorderLayout.WEST);
        row.add(information, BorderLayout.CENTER);

        row.setMaximumSize(
                new Dimension(
                        Integer.MAX_VALUE,
                        Math.max(58, row.getPreferredSize().height)
                )
        );

        // EVENT DETAILS
        row.setToolTipText(
                "<html>"
                        + escape(event.getType().name())
                        + "<br>"
                        + escape(event.getTimestamp().toString())
                        + "<br>"
                        + escape(event.getDescription())
                        + "</html>"
        );

        return row;
    }

    /**
     * Returns the event color.
     *
     * @param type type (<code>GameEvent.Type</code>)
     * @return the event color
     */
    private Color getEventColor(GameEvent.Type type) {

        return switch (type) {

            case GAME_STARTED, GAME_FINISHED ->
                    GOLD;

            case PLAYER_JOINED, SUGGESTION_REFUTED,
                 ACCUSATION_CORRECT ->
                    new Color(101, 187, 135);

            case PLAYER_LEFT, PLAYER_DISCONNECTED,
                 ACCUSATION_INCORRECT ->
                    new Color(215, 123, 112);

            case PLAYER_MOVED ->
                    new Color(181, 138, 209);

            case TURN_STARTED, TURN_ENDED ->
                    NoirTheme.GOLD;

            case SUGGESTION_MADE ->
                    new Color(217, 162, 92);

            case ACCUSATION_MADE ->
                    new Color(224, 108, 101);

            case CUSTOM ->
                    SECONDARY_TEXT;
        };
    }

    /**
     * Creates the event icon.
     *
     * @param type type (<code>GameEvent.Type</code>)
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createEventIcon(GameEvent.Type type) {

        JComponent icon = new JComponent() {

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                int x = (getWidth() - 32) / 2;
                int y = (getHeight() - 32) / 2;

                g2.translate(x, y);

                // ICON BACKGROUND
                g2.setColor(NoirTheme.DARK_CRIMSON);
                g2.fillRoundRect(0, 0, 32, 32, 6, 6);

                // ICON BORDER
                g2.setColor(NoirTheme.INNER_BORDER);
                g2.drawRoundRect(0, 0, 31, 31, 6, 6);

                // ICON COLOR
                g2.setColor(getEventColor(type));

                g2.setStroke(new BasicStroke(
                        1.8f,
                        BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND
                ));

                switch (type) {

                    case GAME_STARTED, GAME_FINISHED -> {

                        // Flag
                        g2.drawLine(9, 7, 9, 25);
                        g2.drawRect(9, 7, 14, 10);
                    }

                    case PLAYER_JOINED -> {

                        // Plus
                        g2.drawLine(16, 8, 16, 24);
                        g2.drawLine(8, 16, 24, 16);
                    }

                    case PLAYER_LEFT, PLAYER_DISCONNECTED,
                         ACCUSATION_INCORRECT -> {

                        // Cross
                        g2.drawOval(6, 6, 20, 20);
                        g2.drawLine(12, 12, 20, 20);
                        g2.drawLine(20, 12, 12, 20);
                    }

                    case PLAYER_MOVED -> {

                        // Direction arrow
                        g2.drawLine(7, 16, 24, 16);
                        g2.drawLine(18, 10, 24, 16);
                        g2.drawLine(18, 22, 24, 16);
                    }

                    case TURN_STARTED, TURN_ENDED -> {

                        // Turn clock
                        g2.drawOval(6, 6, 20, 20);
                        g2.drawLine(16, 10, 16, 16);
                        g2.drawLine(16, 16, 21, 19);
                    }

                    case SUGGESTION_MADE -> {

                        // Magnifying glass
                        g2.drawOval(7, 7, 13, 13);
                        g2.drawLine(18, 18, 25, 25);
                    }

                    case SUGGESTION_REFUTED,
                         ACCUSATION_CORRECT -> {

                        // Check
                        g2.drawOval(6, 6, 20, 20);
                        g2.drawLine(10, 16, 14, 20);
                        g2.drawLine(14, 20, 23, 11);
                    }

                    case ACCUSATION_MADE -> {

                        // Warning triangle
                        Polygon triangle = new Polygon();

                        triangle.addPoint(16, 5);
                        triangle.addPoint(28, 26);
                        triangle.addPoint(4, 26);

                        g2.drawPolygon(triangle);

                        g2.drawLine(16, 12, 16, 18);
                        g2.fillOval(15, 21, 2, 2);
                    }

                    case CUSTOM -> {

                        // Information
                        g2.drawOval(6, 6, 20, 20);
                        g2.fillOval(15, 10, 2, 2);
                        g2.drawLine(16, 14, 16, 22);
                    }
                }

                g2.dispose();
            }
        };

        icon.setPreferredSize(new Dimension(32, 32));

        return icon;
    }

    /**
     * Performs the export history operation.
     */
    private void exportHistory() {

        NoirFileChooser chooser =
                new NoirFileChooser();

        chooser.setDialogTitle(
                "EXPORT INVESTIGATION RECORDS"
        );

        chooser.setApproveButtonText(
                "Export Records"
        );

        chooser.setSelectedFile(
                new java.io.File("game-history.csv")
        );

        if (chooser.showSaveDialog(this)
                != JFileChooser.APPROVE_OPTION) {

            return;
        }

        Path destination =
                chooser.getSelectedFile().toPath();

        runFileTask(

                () -> history.exportCSV(destination),

                "Investigation records exported successfully."
        );
    }

    /**
     * Performs the import history operation.
     */
    private void importHistory() {

        NoirFileChooser chooser =
                new NoirFileChooser();

        chooser.setDialogTitle(
                "IMPORT INVESTIGATION RECORDS"
        );

        chooser.setApproveButtonText(
                "Import Records"
        );

        if (chooser.showOpenDialog(this)
                != JFileChooser.APPROVE_OPTION) {

            return;
        }

        NoirImportDialog.ImportResult result =
                NoirImportDialog.showImportDialog(this);

        if (result == NoirImportDialog.ImportResult.CANCEL) {

            return;
        }

        boolean append =
                result == NoirImportDialog.ImportResult.APPEND;

        Path source =
                chooser.getSelectedFile().toPath();

        runFileTask(

                () -> history.importCSV(source, append),

                "Investigation records imported successfully."
        );
    }

    /**
     * Defines the contract for file task.
     */
    private interface FileTask { /**
     * Runs the task implemented by this object.
     *
     * @throws IOException if an input or output operation fails
     */
    void run() throws IOException; }

    /**
     * Performs the run file task operation.
     *
     * @param task task (<code>FileTask</code>)
     * @param success success (<code>String</code>)
     */
    private void runFileTask(
            FileTask task,
            String success
    ) {

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground()
                    throws Exception {

                task.run();

                return null;
            }

            @Override
            protected void done() {

                try {

                    get();

                    NoirMessageDialog.showMessage(

                            GameHistoryPanel.this,

                            "OPERATION SUCCESSFUL",

                            success,

                            NoirMessageDialog.Type.SUCCESS
                    );

                } catch (InterruptedException exception) {

                    Thread.currentThread().interrupt();

                    NoirMessageDialog.showMessage(

                            GameHistoryPanel.this,

                            "OPERATION INTERRUPTED",

                            "The operation was interrupted.",

                            NoirMessageDialog.Type.WARNING
                    );

                } catch (ExecutionException exception) {

                    Throwable cause = exception.getCause();

                    String message = cause == null
                            ? "An unexpected error occurred."
                            : cause.getMessage();

                    if (message == null || message.isBlank()) {

                        message = "Unable to complete the operation.";
                    }

                    NoirMessageDialog.showMessage(

                            GameHistoryPanel.this,

                            "OPERATION FAILED",

                            message,

                            NoirMessageDialog.Type.ERROR
                    );
                }
            }

        }.execute();
    }

    /**
     * Shows the summary.
     */
    private void showSummary() {

        Window owner =
                SwingUtilities.getWindowAncestor(this);

        CaseSummaryDialog dialog =
                new CaseSummaryDialog(
                        owner,
                        history
                );

        dialog.setVisible(true);
    }

    /**
     * Returns the result of the event narrative operation.
     *
     * @param event event (<code>GameEvent</code>)
     * @return the resulting <code>String</code> value
     */
    private static String eventNarrative(GameEvent event) {
        String description = event.getDescription().trim();
        return switch (event.getType()) {
            case GAME_STARTED -> "La partida ha comenzado.";
            case GAME_FINISHED -> "La partida ha terminado.";
            case PLAYER_JOINED -> "se ha unido a la partida.";
            case PLAYER_LEFT -> "ha abandonado la partida.";
            case PLAYER_DISCONNECTED -> "ha perdido la conexión.";
            case PLAYER_MOVED -> description.startsWith("Player moved to ")
                    ? "se ha movido a " + description.substring("Player moved to ".length()) + "."
                    : (description.isEmpty() ? "se ha movido." : description);
            case TURN_ENDED -> "ha terminado su turno.";
            case TURN_STARTED -> "ha comenzado su turno.";
            case SUGGESTION_MADE -> "ha formulado una sospecha.";
            case SUGGESTION_REFUTED -> "ha refutado una sospecha.";
            case ACCUSATION_MADE -> "ha realizado una acusación.";
            case ACCUSATION_CORRECT -> "ha acertado la acusación.";
            case ACCUSATION_INCORRECT -> "ha fallado la acusación.";
            case CUSTOM -> description;
        };
    }

    /**
     * Returns the result of the hex operation.
     * Delegates to <code>String.format</code>.
     *
     * @param color color (<code>Color</code>)
     * @return the resulting <code>String</code> value
     */
    private static String hex(Color color) {
        return String.format("#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
    }

    /**
     * Returns the result of the escape operation.
     *
     * @param value value (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    /**
     * Represents the registry icon.
     * Implements <code>Icon</code>.
     */
    private static final class RegistryIcon implements Icon {

        /**
         * Returns the icon width.
         *
         * @return the icon width
         */
        @Override
        public int getIconWidth() {
            return 24;
        }

        /**
         * Returns the icon height.
         *
         * @return the icon height
         */
        @Override
        public int getIconHeight() {
            return 26;
        }

        /**
         * Paints the icon.
         *
         * @param component component (<code>Component</code>)
         * @param graphics graphics (<code>Graphics</code>)
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         */
        @Override
        public void paintIcon(
                Component component,
                Graphics graphics,
                int x,
                int y
        ) {

            Graphics2D g2 = (Graphics2D) graphics.create();

            g2.translate(x, y);

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setColor(GOLD);

            g2.setStroke(new BasicStroke(
                    1.6f,
                    BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND
            ));

            // NOTEBOOK
            g2.drawRoundRect(4, 2, 17, 22, 4, 4);

            // BINDING
            g2.drawLine(8, 3, 8, 23);

            // TEXT LINES
            g2.drawLine(12, 8, 17, 8);
            g2.drawLine(12, 12, 17, 12);
            g2.drawLine(12, 16, 17, 16);

            g2.dispose();
        }
    }

    /**
     * Returns the history.
     * Reads <code>history</code>.
     *
     * @return the history
     */
    public GameHistory getHistory() { return history; }
    /**
     * Returns the visible event count.
     * Delegates to <code>entries.getComponentCount</code>.
     *
     * @return the visible event count
     */
    public int getVisibleEventCount() { return entries.getComponentCount(); }
}
