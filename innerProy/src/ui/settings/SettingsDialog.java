package ui.settings;
import ui.noir.NoirDialog;
import ui.noir.NoirTheme;
import ui.noir.NoirSlider;
import ui.noir.NoirToggleSwitch;
import ui.noir.NoirTextField;
import ui.noir.NoirScrollBarUI;
import ui.noir.NoirComboBox;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
/**
 * Represents the settings dialog.
 * Extends <code>NoirDialog</code>.
 */
public final class SettingsDialog extends NoirDialog {
    /** Label font stored as <code>Font</code>. */
    private static final Font LABEL_FONT =
            new Font("Georgia", Font.BOLD, 14);
    /** Description font stored as <code>Font</code>. */
    private static final Font DESCRIPTION_FONT =
            new Font("Georgia", Font.PLAIN, 12);
    /** Settings stored as <code>GameSettings</code>. */
    private final GameSettings settings;
    /** Card layout stored as <code>CardLayout</code>. */
    private final CardLayout cardLayout =
            new CardLayout();
    /** Selected category stored as <code>String</code>. */
    private String selectedCategory;
    /** Previous page stored as <code>BufferedImage</code>. */
    private BufferedImage previousPage;
    /** Slide started at stored as <code>long</code>. */
    private long slideStartedAt;
    /** Slide direction stored as <code>int</code>. */
    private int slideDirection = 1;
    /** Slide ms stored as <code>int</code>. */
    private static final int SLIDE_MS = 240;
    /** Navigation timer stored as <code>Timer</code>. */
    private final Timer navigationTimer = AnimationFrameRate.timer(e -> updateNavigationSlide());
    /** Content panel stored as <code>JPanel</code>. */
    private final JPanel contentPanel = new JPanel(cardLayout) {
        @Override protected void paintChildren(Graphics graphics) {
            super.paintChildren(graphics);
            if (previousPage == null) return;
            double p = slideProgress();
            double eased = 1 - Math.pow(1 - p, 3);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setComposite(AlphaComposite.SrcOver.derive((float) (1 - eased)));
                g.drawImage(previousPage, (int) Math.round(-slideDirection * 24 * eased),
                        0, getWidth(), getHeight(), null);
            } finally { g.dispose(); }
        }
        @Override public void removeNotify() {
            finishNavigationSlide();
            super.removeNotify();
        }
    };
    /** Navigation buttons stored as <code>Map&lt;String, JButton&gt;</code>. */
    private final Map<String, JButton> navigationButtons =
            new LinkedHashMap<>();
    /** Music slider stored as <code>NoirSlider</code>. */
    private final NoirSlider musicSlider;
    /** Sound slider stored as <code>NoirSlider</code>. */
    private final NoirSlider soundSlider;
    /** Brightness slider stored as <code>NoirSlider</code>. */
    private final NoirSlider brightnessSlider;
    private final NoirComboBox<Integer> fpsSelector;
    /** Mute switch stored as <code>NoirToggleSwitch</code>. */
    private final NoirToggleSwitch muteSwitch;
    /** Fullscreen switch stored as <code>NoirToggleSwitch</code>. */
    private final NoirToggleSwitch fullscreenSwitch;
    /** Highlight switch stored as <code>NoirToggleSwitch</code>. */
    private final NoirToggleSwitch highlightSwitch;
    /** Animations switch stored as <code>NoirToggleSwitch</code>. */
    private final NoirToggleSwitch animationsSwitch;
    /** Player name field stored as <code>NoirTextField</code>. */
    private final NoirTextField playerNameField;
    /** Server address field stored as <code>NoirTextField</code>. */
    private final NoirTextField serverAddressField;
    /** Server port field stored as <code>NoirTextField</code>. */
    private final NoirTextField serverPortField;
    /** Status label stored as <code>JLabel</code>. */
    private final JLabel statusLabel = new JLabel(" ");
    /** On applied stored as <code>Runnable</code>. */
    private final Runnable onApplied;
    /**
     * Creates a new <code>SettingsDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     */
    public SettingsDialog(Window owner) {
        this(owner, SettingsManager.getInstance().getSettings(), null);
    }
    /**
     * Creates a new <code>SettingsDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     * @param settings settings (<code>GameSettings</code>)
     * @param onApplied on applied (<code>Runnable</code>)
     */
    public SettingsDialog(
            Window owner,
            GameSettings settings,
            Runnable onApplied
    ) {
        super(
                owner,
                "INVESTIGATION SETTINGS",
                "Customize your investigation experience",
                Dialog.ModalityType.APPLICATION_MODAL
        );
        this.settings = Objects.requireNonNull(settings, "settings");
        GameSettings initial = SettingsManager.getInstance().getSettings();
        this.onApplied = onApplied;
        // AUDIO
        musicSlider = new NoirSlider(
                0, 100, initial.getMusicVolume()
        );
        soundSlider = new NoirSlider(
                0, 100, initial.getSoundVolume()
        );
        muteSwitch = new NoirToggleSwitch(
                initial.isMuted()
        );
        // DISPLAY
        fpsSelector = new NoirComboBox<>(AnimationFrameRate.options());
        fpsSelector.setSelectedItem(initial.getRenderFps());
        fpsSelector.getAccessibleContext().setAccessibleName("Animation FPS");
        fpsSelector.setToolTipText("Target visual refresh rate; actual FPS depends on your computer.");
        brightnessSlider = new NoirSlider(
                20, 100, initial.getBrightness()
        );
        fullscreenSwitch = new NoirToggleSwitch(
                initial.isFullscreen()
        );
        // GAMEPLAY
        highlightSwitch = new NoirToggleSwitch(
                initial.isHighlightMoves()
        );
        animationsSwitch = new NoirToggleSwitch(
                initial.isMovementAnimations()
        );
        // NETWORK
        playerNameField = new NoirTextField(
                initial.getPlayerName()
        );
        serverAddressField = new NoirTextField(
                initial.getServerAddress()
        );
        serverPortField = new NoirTextField(
                String.valueOf(initial.getServerPort())
        );
        setBody(createBody());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(740, 540);
        setMinimumSize(new Dimension(620, 480));
        setLocationRelativeTo(owner);
        selectCategory("Audio");
    }
    /**
     * Creates the scrollable section.
     *
     * @param panel panel (<code>JPanel</code>)
     * @return the resulting <code>JScrollPane</code> value
     */
    private JScrollPane createScrollableSection(JPanel panel) {
        JScrollPane scroll = new JScrollPane(panel);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.setViewportBorder(null);
        scroll.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
        );
        scroll.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED
        );
        scroll.getVerticalScrollBar().setUI(
                new NoirScrollBarUI()
        );
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getVerticalScrollBar().setPreferredSize(
                new Dimension(8, 8)
        );
        return scroll;
    }
    // MAIN LAYOUT
    /**
     * Creates the body.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createBody() {
        JPanel body = new JPanel(
                new BorderLayout(18, 18)
        );
        body.setBackground(NoirTheme.PANEL);
        body.setBorder(
                BorderFactory.createEmptyBorder(
                        16, 16, 16, 16
                )
        );
        contentPanel.setOpaque(false);
        contentPanel.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0
                    && !contentPanel.isShowing()) finishNavigationSlide();
        });
        contentPanel.add(
                createScrollableSection(createAudioPanel()),
                "Audio"
        );
        contentPanel.add(
                createScrollableSection(createDisplayPanel()),
                "Display"
        );
        contentPanel.add(
                createScrollableSection(createGameplayPanel()),
                "Gameplay"
        );
        contentPanel.add(
                createScrollableSection(createNetworkPanel()),
                "Network"
        );
        body.add(createNavigation(), BorderLayout.WEST);
        body.add(contentPanel, BorderLayout.CENTER);
        body.add(createFooter(), BorderLayout.SOUTH);
        return body;
    }
    // NAVIGATION
    /**
     * Creates the navigation.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createNavigation() {
        JPanel navigation = new JPanel();
        navigation.setLayout(
                new BoxLayout(navigation, BoxLayout.Y_AXIS)
        );
        navigation.setOpaque(false);
        navigation.setPreferredSize(
                new Dimension(155, 0)
        );
        navigation.setBorder(
                BorderFactory.createMatteBorder(
                        0, 0, 0, 1,
                        NoirTheme.INNER_BORDER
                )
        );
        navigation.add(createNavigationButton("Audio"));
        navigation.add(Box.createVerticalStrut(8));
        navigation.add(createNavigationButton("Display"));
        navigation.add(Box.createVerticalStrut(8));
        navigation.add(createNavigationButton("Gameplay"));
        navigation.add(Box.createVerticalStrut(8));
        navigation.add(createNavigationButton("Network"));
        navigation.add(Box.createVerticalGlue());
        return navigation;
    }
    /**
     * Creates the navigation button.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>JButton</code> value
     */
    private JButton createNavigationButton(String name) {
        JButton button = createButton(name, false);
        button.setHorizontalAlignment(
                SwingConstants.LEFT
        );
        button.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 42)
        );
        button.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );
        button.addActionListener(
                event -> selectCategory(name)
        );
        navigationButtons.put(name, button);
        return button;
    }
    /**
     * Returns the result of <code>Math.max</code>.
     *
     * @return the resulting <code>double</code> value
     */
    private double slideProgress() {
        return Math.max(0, Math.min(1, (System.nanoTime() - slideStartedAt) / (SLIDE_MS * 1_000_000.0)));
    }
    /**
     * Updates the navigation slide.
     */
    private void updateNavigationSlide() {
        if (!contentPanel.isShowing() || slideProgress() >= 1) finishNavigationSlide();
        else contentPanel.repaint();
    }
    /**
     * Finishes the navigation slide.
     */
    private void finishNavigationSlide() {
        navigationTimer.stop();
        previousPage = null;
        contentPanel.repaint();
    }
    /**
     * Selects the category.
     *
     * @param category category (<code>String</code>)
     */
    private void selectCategory(String category) {
        if (!navigationButtons.containsKey(category)) return;
        if (!Objects.equals(selectedCategory, category)) {
            finishNavigationSlide();
            int w = contentPanel.getWidth(), h = contentPanel.getHeight();
            if (selectedCategory != null && contentPanel.isShowing() && w > 0 && h > 0) {
                java.util.List<String> order = new java.util.ArrayList<>(navigationButtons.keySet());
                slideDirection = order.indexOf(category) > order.indexOf(selectedCategory) ? 1 : -1;
                BufferedImage snapshot = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = snapshot.createGraphics();
                try {
                    g.setColor(NoirTheme.PANEL);
                    g.fillRect(0, 0, w, h);
                    contentPanel.printAll(g);
                } finally { g.dispose(); }
                previousPage = snapshot;
            }
            selectedCategory = category;
        }
        cardLayout.show(contentPanel, category);
        if (previousPage != null && !navigationTimer.isRunning()) {
            slideStartedAt = System.nanoTime();
            navigationTimer.start();
        }
        contentPanel.repaint();
        for (Map.Entry<String, JButton> entry
                : navigationButtons.entrySet()) {
            boolean selected =
                    entry.getKey().equals(category);
            entry.getValue().putClientProperty(
                    "selectedCategory",
                    selected
            );
            entry.getValue().repaint();
        }
    }
    // AUDIO SETTINGS
    /**
     * Creates the audio panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createAudioPanel() {
        JPanel panel = createSection(
                "AUDIO",
                "Manage the sound of your investigation."
        );
        panel.add(createSliderRow(
                "Music Volume",
                "Adjust the background music.",
                musicSlider
        ));
        panel.add(Box.createVerticalStrut(14));
        panel.add(createSliderRow(
                "Sound Effects",
                "Adjust dice, movement and interface sounds.",
                soundSlider
        ));
        panel.add(Box.createVerticalStrut(14));
        panel.add(createToggleRow(
                "Mute all sounds",
                "Disable music and sound effects.",
                muteSwitch
        ));
        panel.add(Box.createVerticalGlue());
        return panel;
    }
    // DISPLAY SETTINGS
    /**
     * Creates the display panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createDisplayPanel() {
        JPanel panel = createSection(
                "DISPLAY",
                "Customize the appearance of the game."
        );
        panel.add(createSliderRow(
                "Brightness",
                "Adjust the visual brightness.",
                brightnessSlider
        ));
        panel.add(Box.createVerticalStrut(14));
        panel.add(createToggleRow(
                "Fullscreen Mode",
                "Expand the investigation window.",
                fullscreenSwitch
        ));
        panel.add(Box.createVerticalStrut(14));
        JPanel fpsRow = new JPanel();
        fpsRow.setLayout(new BoxLayout(fpsRow, BoxLayout.Y_AXIS));
        fpsRow.setOpaque(false);
        JLabel fpsLabel = createLabel("Animation FPS");
        fpsLabel.setLabelFor(fpsSelector);
        fpsRow.add(fpsLabel);
        fpsRow.add(Box.createVerticalStrut(4));
        fpsSelector.setAlignmentX(Component.LEFT_ALIGNMENT);
        fpsSelector.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        fpsRow.add(fpsSelector);
        fpsRow.add(Box.createVerticalStrut(4));
        fpsRow.add(createDescription("Higher FPS is smoother but uses more CPU."));
        fpsRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        fpsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
        panel.add(fpsRow);
        panel.add(Box.createVerticalGlue());
        return panel;
    }
    // GAMEPLAY SETTINGS
    /**
     * Creates the gameplay panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createGameplayPanel() {
        JPanel panel = createSection(
                "GAMEPLAY",
                "Customize your investigation experience."
        );
        panel.add(createToggleRow(
                "Highlight Possible Moves",
                "Display reachable tiles on the board.",
                highlightSwitch
        ));
        panel.add(Box.createVerticalStrut(14));
        panel.add(createToggleRow(
                "Movement Animations",
                "Enable smooth investigator movement.",
                animationsSwitch
        ));
        panel.add(Box.createVerticalGlue());
        return panel;
    }
    // NETWORK SETTINGS
    /**
     * Creates the network panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createNetworkPanel() {
        JPanel panel = createSection(
                "NETWORK",
                "Manage your connection preferences."
        );
        panel.add(createTextRow(
                "Player Name",
                "Display name used in your next connection.",
                playerNameField
        ));
        panel.add(Box.createVerticalStrut(10));
        panel.add(createTextRow(
                "Server Address",
                "Default address for future connections.",
                serverAddressField
        ));
        panel.add(Box.createVerticalStrut(10));
        panel.add(createTextRow(
                "Server Port",
                "Default port for future connections.",
                serverPortField
        ));
        panel.add(Box.createVerticalGlue());
        return panel;
    }
    // SECTION CONTAINER
    /**
     * Creates the section.
     *
     * @param title title (<code>String</code>)
     * @param description description (<code>String</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createSection(
            String title,
            String description
    ) {
        JPanel panel = new JPanel();
        panel.setLayout(
                new BoxLayout(panel, BoxLayout.Y_AXIS)
        );
        panel.setOpaque(false);
        JLabel heading = new JLabel(title);
        heading.setFont(
                new Font("Georgia", Font.BOLD, 20)
        );
        heading.setForeground(NoirTheme.GOLD);
        heading.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );
        JLabel subtitle = createDescription(description);
        panel.add(heading);
        panel.add(Box.createVerticalStrut(5));
        panel.add(subtitle);
        panel.add(Box.createVerticalStrut(18));
        JSeparator separator = new JSeparator();
        separator.setForeground(NoirTheme.BORDER);
        separator.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 1)
        );
        panel.add(separator);
        panel.add(Box.createVerticalStrut(18));
        return panel;
    }
    // SLIDER ROW
    /**
     * Creates the slider row.
     *
     * @param title title (<code>String</code>)
     * @param description description (<code>String</code>)
     * @param slider slider (<code>NoirSlider</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createSliderRow(
            String title,
            String description,
            NoirSlider slider
    ) {
        JPanel row = new JPanel(
                new BorderLayout(0, 4)
        );
        row.setOpaque(false);
        JPanel header = new JPanel(
                new BorderLayout()
        );
        header.setOpaque(false);
        JLabel label = createLabel(title);
        JLabel value = new JLabel(
                slider.getValue() + "%"
        );
        value.setFont(LABEL_FONT);
        value.setForeground(NoirTheme.GOLD);
        slider.addChangeListener(event ->
                value.setText(slider.getValue() + "%")
        );
        slider.getAccessibleContext()
                .setAccessibleName(title);
        if (slider == musicSlider || slider == soundSlider) {
            JPanel titleRow = new JPanel(new BorderLayout(6, 0));
            titleRow.setOpaque(false);
            titleRow.add(new SoundWaveIcon(slider, muteSwitch), BorderLayout.WEST);
            titleRow.add(label, BorderLayout.CENTER);
            header.add(titleRow, BorderLayout.WEST);
        } else {
            header.add(label, BorderLayout.WEST);
        }
        header.add(value, BorderLayout.EAST);
        row.add(header, BorderLayout.NORTH);
        row.add(slider, BorderLayout.CENTER);
        row.add(
                createDescription(description),
                BorderLayout.SOUTH
        );
        row.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 78)
        );
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        return row;
    }
    /**
     * Represents the sound wave icon.
     * Extends <code>JComponent</code>.
     */
    private static final class SoundWaveIcon extends JComponent {
        /** Wave ns stored as <code>long</code>. */
        private static final long WAVE_NS = 750_000_000L;
        /** Slider stored as <code>JSlider</code>. */
        private final JSlider slider;
        /** Mute stored as <code>AbstractButton</code>. */
        private final AbstractButton mute;
        /** Timer stored as <code>Timer</code>. */
        private final Timer timer = AnimationFrameRate.timer(e -> tick());
        /** Started at stored as <code>long</code>. */
        private long startedAt, lastChange;
        /** Last value stored as <code>int</code>. */
        private int lastValue;

        /**
         * Creates a new <code>SoundWaveIcon</code>.
         *
         * @param slider slider (<code>JSlider</code>)
         * @param mute mute (<code>AbstractButton</code>)
         */
        SoundWaveIcon(JSlider slider, AbstractButton mute) {
            this.slider = slider;
            this.mute = mute;
            lastValue = slider.getValue();
            setPreferredSize(new Dimension(33, 22));
            setOpaque(false);
            slider.addChangeListener(e -> {
                int value = slider.getValue();
                if (value == lastValue) return;
                lastValue = value;
                if (isShowing() && !silent()) {
                    lastChange = System.nanoTime();
                    if (!timer.isRunning()) {
                        startedAt = lastChange;
                        timer.start();
                    }
                } else stop();
                repaint();
            });
            mute.addItemListener(e -> {
                if (silent()) stop();
                repaint();
            });
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0
                        && !isShowing()) stop();
            });
        }

        /**
         * Returns the result of the silent operation.
         *
         * @return the result of the check
         */
        private boolean silent() {
            return mute.isSelected() || slider.getValue() <= slider.getMinimum();
        }

        /**
         * Performs the tick operation.
         */
        private void tick() {
            if (!isShowing() || silent() || System.nanoTime() - lastChange >= WAVE_NS) stop();
            repaint();
        }

        /**
         * Stops the value or state handled by this method.
         */
        private void stop() { timer.stop(); startedAt = lastChange = 0; repaint(); }

        /**
         * Removes the notify.
         */
        @Override public void removeNotify() {
            stop();
            super.removeNotify();
        }

        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.translate((getWidth() - 33) / 2.0, (getHeight() - 22) / 2.0);
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                boolean muted = silent();
                Color gold = NoirTheme.GOLD;
                g.setColor(muted ? NoirTheme.SECONDARY_TEXT : gold);
                g.drawPolygon(new int[]{2, 6, 11, 11, 6, 2}, new int[]{8, 8, 3, 19, 14, 14}, 6);
                if (muted) {
                    g.drawLine(16, 8, 23, 15);
                    g.drawLine(23, 8, 16, 15);
                    return;
                }
                double level = (slider.getValue() - slider.getMinimum())
                        / (double) Math.max(1, slider.getMaximum() - slider.getMinimum());
                int count = Math.max(1, (int) Math.ceil(level * 3));
                long now = System.nanoTime();
                double phase = timer.isRunning() ? (now - startedAt) / 1_000_000_000.0 : 0;
                double fade = timer.isRunning() ? Math.max(0, 1 - (now - lastChange) / (double) WAVE_NS) : 0;
                for (int i = 0; i < count; i++) {
                    double pulse = fade * (.5 + .5 * Math.sin(phase * 2 * Math.PI * 2.4 - i * 1.2));
                    double radius = 4 + 3.8 * i + 1.4 * pulse;
                    g.setColor(blendTabSound(gold, new Color(255, 227, 178), pulse));
                    g.draw(new java.awt.geom.Arc2D.Double(10 - radius, 11 - radius,
                            radius * 2, radius * 2, -58, 116, java.awt.geom.Arc2D.OPEN));
                }
            } finally { g.dispose(); }
        }

        /**
         * Returns the result of the blend tab sound operation.
         *
         * @param a a (<code>Color</code>)
         * @param b b (<code>Color</code>)
         * @param p p (<code>double</code>)
         * @return the resulting <code>Color</code> value
         */
        private static Color blendTabSound(Color a, Color b, double p) {
            return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * p),
                    (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * p),
                    (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * p));
        }
    }
    // TOGGLE ROW
    /**
     * Creates the toggle row.
     *
     * @param title title (<code>String</code>)
     * @param description description (<code>String</code>)
     * @param toggle toggle (<code>NoirToggleSwitch</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createToggleRow(
            String title,
            String description,
            NoirToggleSwitch toggle
    ) {
        JPanel row = new JPanel(
                new BorderLayout(12, 0)
        );
        row.setOpaque(true);
        row.setBackground(NoirTheme.SURFACE);
        row.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                NoirTheme.INNER_BORDER
                        ),
                        BorderFactory.createEmptyBorder(
                                10, 12, 10, 12
                        )
                )
        );
        JPanel information = new JPanel();
        information.setLayout(
                new BoxLayout(
                        information,
                        BoxLayout.Y_AXIS
                )
        );
        information.setOpaque(false);
        information.add(createLabel(title));
        information.add(Box.createVerticalStrut(5));
        information.add(
                createDescription(description)
        );
        toggle.getAccessibleContext()
                .setAccessibleName(title);
        JPanel control = new JPanel(
                new GridBagLayout()
        );
        control.setOpaque(false);
        control.add(toggle);
        row.add(information, BorderLayout.CENTER);
        row.add(control, BorderLayout.EAST);
        row.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 76)
        );
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        return row;
    }
    // TEXT FIELD ROW
    /**
     * Creates the text row.
     *
     * @param title title (<code>String</code>)
     * @param description description (<code>String</code>)
     * @param field field (<code>NoirTextField</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createTextRow(
            String title,
            String description,
            NoirTextField field
    ) {
        JPanel row = new JPanel();
        row.setLayout(
                new BoxLayout(row, BoxLayout.Y_AXIS)
        );
        row.setOpaque(false);
        JLabel label = createLabel(title);
        label.setLabelFor(field);
        row.add(label);
        row.add(Box.createVerticalStrut(4));
        row.add(field);
        row.add(Box.createVerticalStrut(4));
        row.add(createDescription(description));
        field.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 38)
        );
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 85)
        );
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        return row;
    }
    // FOOTER
    /**
     * Creates the footer.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createFooter() {
        JPanel footer = new JPanel(
                new BorderLayout(0, 8)
        );
        footer.setOpaque(false);
        footer.setBorder(
                BorderFactory.createMatteBorder(
                        1, 0, 0, 0,
                        NoirTheme.BORDER
                )
        );
        JPanel buttons = new JPanel(
                new BorderLayout()
        );
        buttons.setOpaque(false);
        JButton restore = createButton(
                "Restore Defaults", false
        );
        restore.addActionListener(
                event -> restoreDefaults()
        );
        JPanel right = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 8, 0)
        );
        right.setOpaque(false);
        JButton cancel = createButton(
                "Cancel", false
        );
        JButton apply = createButton(
                "Apply Settings", true
        );
        cancel.addActionListener(
                event -> dispose()
        );
        apply.addActionListener(
                event -> applySettings()
        );
        getRootPane().setDefaultButton(apply);
        right.add(cancel);
        right.add(apply);
        buttons.add(restore, BorderLayout.WEST);
        buttons.add(right, BorderLayout.EAST);
        statusLabel.setFont(DESCRIPTION_FONT);
        statusLabel.setForeground(NoirTheme.DANGER);
        footer.add(statusLabel, BorderLayout.NORTH);
        footer.add(buttons, BorderLayout.SOUTH);
        return footer;
    }
    // RESTORE DEFAULT VALUES
    /**
     * Restores the defaults.
     */
    private void restoreDefaults() {
        GameSettings defaults = SettingsManager.getInstance().getSettings();
        defaults.resetDefaults();
        musicSlider.setValue(defaults.getMusicVolume());
        soundSlider.setValue(defaults.getSoundVolume());
        brightnessSlider.setValue(defaults.getBrightness());
        fpsSelector.setSelectedItem(defaults.getRenderFps());
        muteSwitch.setSelected(defaults.isMuted());
        fullscreenSwitch.setSelected(defaults.isFullscreen());
        highlightSwitch.setSelected(defaults.isHighlightMoves());
        animationsSwitch.setSelected(
                defaults.isMovementAnimations()
        );
        playerNameField.setText(defaults.getPlayerName());
        serverAddressField.setText(defaults.getServerAddress());
        serverPortField.setText(
                String.valueOf(defaults.getServerPort())
        );
        statusLabel.setForeground(NoirTheme.GOLD);
        statusLabel.setText(
                "Defaults restored. Apply to save changes."
        );
    }
    // VALIDATE AND SAVE
    /**
     * Applies the settings.
     */
    private void applySettings() {
        String address = serverAddressField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(
                    serverPortField.getText().trim()
            );
        } catch (NumberFormatException exception) {
            showError("Enter a valid server port.");
            return;
        }
        if (port < 1 || port > 65535) {
            showError(
                    "Server port must be between 1 and 65535."
            );
            return;
        }
        if (address.isBlank()) {
            showError("Server address cannot be empty.");
            return;
        }
        // TEMPORARY SETTINGS
        GameSettings updatedSettings =
                SettingsManager.getInstance().getSettings();
        // AUDIO
        updatedSettings.setMusicVolume(
                musicSlider.getValue()
        );
        updatedSettings.setSoundVolume(
                soundSlider.getValue()
        );
        updatedSettings.setMuted(
                muteSwitch.isSelected()
        );
        // DISPLAY
        updatedSettings.setBrightness(
                brightnessSlider.getValue()
        );
        Integer selectedFps = (Integer) fpsSelector.getSelectedItem();
        updatedSettings.setRenderFps(selectedFps == null ? AnimationFrameRate.DEFAULT_FPS : selectedFps);
        updatedSettings.setFullscreen(
                fullscreenSwitch.isSelected()
        );
        // GAMEPLAY
        updatedSettings.setHighlightMoves(
                highlightSwitch.isSelected()
        );
        updatedSettings.setMovementAnimations(
                animationsSwitch.isSelected()
        );
        // NETWORK
        updatedSettings.setPlayerName(
                playerNameField.getText()
        );
        updatedSettings.setServerAddress(address);
        updatedSettings.setServerPort(port);
        // UPDATE ACTIVE SETTINGS
        // Keep the legacy caller snapshot in sync before notifying listeners.
        settings.copyFrom(updatedSettings);
        // Close before applying fullscreen or other window changes.
        dispose();
        SettingsManager.getInstance().applySettings(updatedSettings);
        // APPLY TO GAME
        if (onApplied != null) {
            onApplied.run();
        }
    }
    /**
     * Shows the error.
     *
     * @param message message (<code>String</code>)
     */
    private void showError(String message) {
        statusLabel.setForeground(NoirTheme.DANGER);
        statusLabel.setText(message);
        selectCategory("Network");
    }
    // REUSABLE LABELS
    /**
     * Creates the label.
     *
     * @param text text (<code>String</code>)
     * @return the resulting <code>JLabel</code> value
     */
    private JLabel createLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(LABEL_FONT);
        label.setForeground(NoirTheme.TEXT);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }
    /**
     * Creates the description.
     *
     * @param text text (<code>String</code>)
     * @return the resulting <code>JLabel</code> value
     */
    private JLabel createDescription(String text) {
        JLabel label = new JLabel(text);
        label.setFont(DESCRIPTION_FONT);
        label.setForeground(NoirTheme.SECONDARY_TEXT);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }
    // CUSTOM NOIR BUTTONS
    /**
     * Creates the button.
     *
     * @param text text (<code>String</code>)
     * @param primary primary (<code>boolean</code>)
     * @return the resulting <code>JButton</code> value
     */
    private JButton createButton(
            String text,
            boolean primary
    ) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 =
                        (Graphics2D) graphics.create();
                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );
                boolean selected = Boolean.TRUE.equals(
                        getClientProperty("selectedCategory")
                );
                boolean hovered = getModel().isRollover();
                boolean pressed = getModel().isPressed();
                Color background;
                if (pressed) {
                    background = NoirTheme.CRIMSON;
                } else if (hovered || selected || primary) {
                    background = NoirTheme.DARK_CRIMSON;
                } else {
                    background = NoirTheme.SURFACE;
                }
                g2.setColor(background);
                g2.fillRoundRect(
                        1, 1,
                        getWidth() - 3,
                        getHeight() - 3,
                        10, 10
                );
                g2.setColor(
                        selected || hovered || primary
                                || isFocusOwner()
                                ? NoirTheme.GOLD
                                : NoirTheme.BORDER
                );
                g2.drawRoundRect(
                        1, 1,
                        getWidth() - 3,
                        getHeight() - 3,
                        10, 10
                );
                g2.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setFont(LABEL_FONT);
        button.setForeground(NoirTheme.TEXT);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        button.setBorder(
                BorderFactory.createEmptyBorder(
                        9, 14, 9, 14
                )
        );
        button.setPreferredSize(
                new Dimension(
                        Math.max(100,
                                button.getPreferredSize().width),
                        40
                )
        );
        button.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );
        return button;
    }
}
