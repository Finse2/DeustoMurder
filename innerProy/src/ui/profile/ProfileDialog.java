package ui.profile;

import ui.cosmetics.InventoryDialog;
import ui.noir.NoirDialog;
import ui.noir.NoirTheme;
import ui.noir.NoirScrollBarUI;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.util.Locale;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Function;

/**
 * Represents the profile dialog.
 * Extends <code>NoirDialog</code>.
 */
public final class ProfileDialog extends NoirDialog {
    /** Data stored as <code>ProfileData</code>. */
    private final ProfileData data;
    /** Portrait stored as <code>Image</code>. */
    private Image portrait;
    /** Picture changer stored as <code>Function&lt;Component, Image&gt;</code>. */
    private final Function<Component, Image> pictureChanger;
    /** Title font stored as <code>Font</code>. */
    private static final Font TITLE_FONT =
            new Font("Georgia", Font.BOLD, 24);
    /** Section font stored as <code>Font</code>. */
    private static final Font SECTION_FONT =
            new Font("Georgia", Font.BOLD, 16);
    /** Body font stored as <code>Font</code>. */
    private static final Font BODY_FONT =
            new Font("Georgia", Font.PLAIN, 13);
    /** Metadata font stored as <code>Font</code>. */
    private static final Font METADATA_FONT =
            new Font("Monospaced", Font.PLAIN, 10);
    /**
     * Creates a new <code>ProfileDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     * @param data data (<code>ProfileData</code>)
     * @param portrait portrait (<code>Image</code>)
     */
    public ProfileDialog(
            Window owner,
            ProfileData data,
            Image portrait
    ) {
        this(owner, data, portrait, null);
    }

    /**
     * Creates a new <code>ProfileDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     * @param data data (<code>ProfileData</code>)
     * @param portrait portrait (<code>Image</code>)
     * @param pictureChanger picture changer (<code>Function&lt;Component, Image&gt;</code>)
     */
    public ProfileDialog(
            Window owner,
            ProfileData data,
            Image portrait,
            Function<Component, Image> pictureChanger
    ) {
        super(
                owner,
                "INVESTIGATOR PROFILE",
                "Confidential personnel file",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        this.data = data;
        this.portrait = portrait;
        this.pictureChanger = pictureChanger;

        setBody(createBody());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        Rectangle available =
                GraphicsEnvironment
                        .getLocalGraphicsEnvironment()
                        .getMaximumWindowBounds();

        setResizable(true);

        setMinimumSize(new Dimension(
                Math.min(460, available.width),
                Math.min(480, available.height)
        ));

        setSize(
                Math.min(660, available.width - 40),
                Math.min(780, available.height - 40)
        );

        setLocationRelativeTo(owner);
    }

    /**
     * Creates the body.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createBody() {
        JPanel body = new JPanel(
                new BorderLayout(0, 14)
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
        content.add(createProfileHeader());
        content.add(Box.createVerticalStrut(18));
        content.add(createDivider());
        content.add(Box.createVerticalStrut(18));
        content.add(createSectionTitle(
                "CAREER STATISTICS"
        ));
        content.add(Box.createVerticalStrut(12));
        content.add(createStatisticsPanel());
        content.add(Box.createVerticalStrut(18));
        content.add(createDivider());
        content.add(Box.createVerticalStrut(18));
        content.add(createSectionTitle(
                "ACHIEVEMENTS"
        ));
        content.add(Box.createVerticalStrut(12));
        content.add(createAchievementsPanel());
        content.add(Box.createVerticalGlue());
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
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.getVerticalScrollBar().setPreferredSize(
                new Dimension(10, 10)
        );
        body.add(scrollPane, BorderLayout.CENTER);
        body.add(createFooter(), BorderLayout.SOUTH);
        return body;
    }

    /**
     * Creates the profile header.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createProfileHeader() {
        JPanel header = new JPanel(
                new BorderLayout(20, 0)
        );
        header.setOpaque(false);
        header.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );
        header.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 130)
        );
        header.add(
                createAvatar(),
                BorderLayout.WEST
        );
        JPanel information = new JPanel();
        information.setLayout(
                new BoxLayout(
                        information,
                        BoxLayout.Y_AXIS
                )
        );
        information.setOpaque(false);
        JLabel name = new JLabel(
                data.playerName()
        );
        name.setFont(TITLE_FONT);
        name.setForeground(NoirTheme.TEXT);
        JLabel rank = new JLabel(data.getRank());
        rank.setFont(SECTION_FONT);
        rank.setForeground(NoirTheme.GOLD);
        JLabel identifier = new JLabel(
                "PERSONNEL FILE / LEVEL "
                        + data.getLevel()
        );
        identifier.setFont(METADATA_FONT);
        identifier.setForeground(
                NoirTheme.SECONDARY_TEXT
        );
        information.add(Box.createVerticalGlue());
        information.add(name);
        information.add(Box.createVerticalStrut(5));
        information.add(rank);
        information.add(Box.createVerticalStrut(8));
        information.add(identifier);
        information.add(Box.createVerticalStrut(10));
        information.add(createExperienceBar());
        information.add(Box.createVerticalStrut(5));
        JLabel xp = new JLabel(
                data.getLevelProgress()
                        + " / 1000 XP"
        );
        xp.setFont(METADATA_FONT);
        xp.setForeground(NoirTheme.GOLD);
        information.add(xp);
        information.add(Box.createVerticalGlue());
        header.add(
                information,
                BorderLayout.CENTER
        );
        return header;
    }

    /**
     * Creates the avatar.
     *
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createAvatar() {
        JComponent avatar = new JComponent() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 =
                        (Graphics2D) graphics.create();
                try {
                    g2.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON
                    );
                    g2.setRenderingHint(
                            RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BICUBIC
                    );
                    int size = Math.min(
                            getWidth(),
                            getHeight()
                    ) - 10;
                    if (size <= 0) return;
                    int x = (getWidth() - size) / 2;
                    int y = (getHeight() - size) / 2;
                    g2.setColor(
                            new Color(0, 0, 0, 100)
                    );
                    g2.fillOval(
                            x, y + 3, size, size
                    );
                    g2.setPaint(new GradientPaint(
                            x, y,
                            new Color(236, 210, 165),
                            x + size, y + size,
                            NoirTheme.BORDER
                    ));
                    g2.fillOval(x, y, size, size);
                    int inset = 4;
                    int innerSize = size - inset * 2;
                    if (innerSize <= 0) return;
                    int innerX = x + inset;
                    int innerY = y + inset;
                    Shape previousClip = g2.getClip();
                    g2.clip(new Ellipse2D.Double(
                            innerX,
                            innerY,
                            innerSize,
                            innerSize
                    ));
                    g2.setColor(NoirTheme.BACKGROUND);
                    g2.fillRect(
                            innerX,
                            innerY,
                            innerSize,
                            innerSize
                    );
                    if (portrait != null
                            && portrait.getWidth(null) > 0
                            && portrait.getHeight(null) > 0) {
                        int imageWidth =
                                portrait.getWidth(null);
                        int imageHeight =
                                portrait.getHeight(null);
                        double scale = Math.max(
                                (double) innerSize / imageWidth,
                                (double) innerSize / imageHeight
                        );
                        int width = (int) Math.ceil(
                                imageWidth * scale
                        );
                        int height = (int) Math.ceil(
                                imageHeight * scale
                        );
                        g2.drawImage(
                                portrait,
                                innerX + (innerSize - width) / 2,
                                innerY + (innerSize - height) / 2,
                                width,
                                height,
                                null
                        );
                    } else {
                        String name = data.playerName();
                        String initial =
                                name == null || name.isBlank()
                                        ? "?"
                                        : name.substring(0, 1)
                                        .toUpperCase(Locale.ROOT);
                        g2.setColor(NoirTheme.GOLD);
                        g2.setFont(new Font(
                                "Georgia",
                                Font.BOLD,
                                36
                        ));
                        FontMetrics fm =
                                g2.getFontMetrics();
                        g2.drawString(
                                initial,
                                innerX + (innerSize
                                        - fm.stringWidth(initial)) / 2,
                                innerY + (innerSize
                                        + fm.getAscent()
                                        - fm.getDescent()) / 2
                        );
                    }
                    g2.setClip(previousClip);
                } finally {
                    g2.dispose();
                }
            }
        };
        avatar.setPreferredSize(new Dimension(125, 125));

        if (pictureChanger != null) {
            avatar.setCursor(
                    Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
            );

            avatar.setToolTipText("Click to change profile picture");

            avatar.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (!SwingUtilities.isLeftMouseButton(e)) {
                        return;
                    }

                    Image newPortrait =
                            pictureChanger.apply(ProfileDialog.this);

                    if (newPortrait != null) {
                        portrait = newPortrait;
                        avatar.repaint();
                    }
                }
            });
        }

        return avatar;
    }

    /**
     * Creates the experience bar.
     *
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createExperienceBar() {
        JComponent bar = new JComponent() {
            private final double target = Math.max(0, Math.min(1, data.getLevelProgress() / 1000.0));
            private double progress = 1;
            private long startedAt;
            private final Timer timer = new Timer(16, e -> tick());

            {
                addHierarchyListener(e -> {
                    if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) == 0) return;
                    if (isShowing()) {
                        progress = 0;
                        startedAt = System.nanoTime();
                        timer.restart();
                        repaint();
                    } else finish();
                });
            }

            private void tick() {
                if (!isShowing()) { finish(); return; }
                progress = Math.min(1, (System.nanoTime() - startedAt) / 950_000_000.0);
                if (progress >= 1) finish();
                else repaint();
            }

            private void finish() {
                timer.stop();
                progress = 1;
                repaint();
            }

            @Override public void removeNotify() {
                finish();
                super.removeNotify();
            }

            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int w = getWidth(), h = getHeight();
                    if (w <= 0 || h <= 0) return;
                    Shape track = new java.awt.geom.RoundRectangle2D.Double(0, 0, w, h, h, h);
                    g.setColor(NoirTheme.INNER_BORDER);
                    g.fill(track);
                    double eased = 1 - Math.pow(1 - progress, 3);
                    int filled = (int) Math.round(w * target * eased);
                    if (filled > 0) {
                        g.setColor(NoirTheme.GOLD);
                        g.fillRoundRect(0, 0, filled, h, h, h);
                    }
                    if (progress < 1) {
                        // At zero XP, animate only the empty track, not a fictional fill.
                        double extent = target == 0 ? w : filled;
                        if (extent > 0) {
                            g.clip(track);
                            g.clip(new Rectangle(0, 0, (int) extent, h));
                            float band = Math.max(8f, (float) extent * .3f);
                            float x = (float) (-band + (extent + 2 * band) * progress);
                            g.setPaint(new LinearGradientPaint(x, 0, x + band, 0,
                                    new float[]{0f, .5f, 1f}, new Color[]{
                                    new Color(255, 225, 175, 0),
                                    new Color(255, 225, 175, target == 0 ? 55 : 130),
                                    new Color(255, 225, 175, 0)}));
                            g.fillRect(0, 0, w, h);
                        }
                    }
                } finally { g.dispose(); }
            }
        };
        bar.setPreferredSize(new Dimension(200, 7));
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 7));
        bar.setAlignmentX(Component.LEFT_ALIGNMENT);
        return bar;
    }

    /**
     * Creates the statistics panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createStatisticsPanel() {
        String[] titles = {"Games Played", "Cases Solved", "Games Lost", "Win Rate"};
        double[] values = {data.gamesPlayed(), data.gamesWon(), data.gamesLost(), data.getWinRate()};
        Color[] colors = {NoirTheme.TEXT, NoirTheme.GOLD, NoirTheme.DANGER, NoirTheme.SUCCESS};
        JLabel[] labels = new JLabel[titles.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = new JLabel(formatStatistic(values[i], i == 3));
        }
        JPanel panel = new JPanel(new GridLayout(2, 2, 10, 10)) {
            private long startedAt;
            private final Timer counterTimer = new Timer(16, e -> tick());
            {
                addHierarchyListener(e -> {
                    if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) == 0) return;
                    if (isShowing()) {
                        startedAt = System.nanoTime();
                        updateValues(0);
                        counterTimer.restart();
                    } else finish();
                });
            }
            private void tick() {
                if (!isShowing()) { finish(); return; }
                double t = Math.min(1, (System.nanoTime() - startedAt) / 800_000_000.0);
                if (t >= 1) finish();
                else updateValues(t);
            }
            private void updateValues(double t) {
                double eased = 1 - Math.pow(1 - t, 3);
                double brightness = 0.35 + 0.65 * eased;
                for (int i = 0; i < labels.length; i++) {
                    labels[i].setText(formatStatistic(values[i] * eased, i == 3));
                    Color c = colors[i], bg = NoirTheme.SURFACE;
                    labels[i].setForeground(new Color(
                            (int) Math.round(bg.getRed() + (c.getRed() - bg.getRed()) * brightness),
                            (int) Math.round(bg.getGreen() + (c.getGreen() - bg.getGreen()) * brightness),
                            (int) Math.round(bg.getBlue() + (c.getBlue() - bg.getBlue()) * brightness)));
                }
            }
            private void finish() {
                counterTimer.stop();
                updateValues(1);
            }
            @Override public void removeNotify() {
                finish();
                super.removeNotify();
            }
        };
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
        for (int i = 0; i < titles.length; i++) {
            panel.add(createStatisticCard(titles[i], labels[i], colors[i]));
        }
        return panel;
    }

    /**
     * Formats the statistic.
     *
     * @param value value (<code>double</code>)
     * @param percent percent (<code>boolean</code>)
     * @return the resulting <code>String</code> value
     */
    private static String formatStatistic(double value, boolean percent) {
        return percent ? String.format(Locale.ROOT, "%.1f%%", value)
                : Long.toString(Math.round(value));
    }

    /**
     * Creates the statistic card.
     *
     * @param title title (<code>String</code>)
     * @param valueLabel value label (<code>JLabel</code>)
     * @param valueColor value color (<code>Color</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createStatisticCard(String title, JLabel valueLabel, Color valueColor) {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setBackground(NoirTheme.SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(NoirTheme.INNER_BORDER),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(BODY_FONT);
        titleLabel.setForeground(NoirTheme.SECONDARY_TEXT);
        valueLabel.setFont(new Font("Georgia", Font.BOLD, 28));
        valueLabel.setForeground(valueColor);
        valueLabel.setPreferredSize(valueLabel.getPreferredSize());
        card.add(titleLabel, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        return card;
    }

    /**
     * Creates the achievements panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createAchievementsPanel() {

        return new ui.achievements.ProfileAchievementPanel();
    }

    /**
     * Creates the achievement.
     *
     * @param title title (<code>String</code>)
     * @param requiredWins required wins (<code>int</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createAchievement(
            String title,
            int requiredWins
    ) {
        boolean unlocked =
                data.gamesWon() >= requiredWins;
        JPanel card = new JPanel();
        card.setLayout(
                new BoxLayout(card, BoxLayout.Y_AXIS)
        );
        card.setBackground(NoirTheme.SURFACE);
        card.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                unlocked
                                        ? NoirTheme.GOLD
                                        : NoirTheme.INNER_BORDER
                        ),
                        BorderFactory.createEmptyBorder(
                                10, 4, 10, 4
                        )
                )
        );
        JComponent medal = new JComponent() {
            private double progress = 1.0;
            private long startedAt;
            private final Timer revealTimer = new Timer(16, e -> animate());
            {
                addHierarchyListener(e -> {
                    if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) == 0) return;
                    if (unlocked && isShowing()) {
                        progress = 0;
                        startedAt = System.nanoTime();
                        revealTimer.restart();
                    } else {
                        revealTimer.stop();
                        progress = 1.0;
                    }
                    repaint();
                });
            }
            private void animate() {
                progress = Math.min(1.0, (System.nanoTime() - startedAt) / 650_000_000.0);
                if (progress >= 1.0 || !isShowing()) {
                    revealTimer.stop();
                    progress = 1.0;
                }
                repaint();
            }
            @Override
            public void removeNotify() {
                revealTimer.stop();
                progress = 1.0;
                super.removeNotify();
            }
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 =
                        (Graphics2D) graphics.create();
                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );
                int size = 28;
                int x = (getWidth() - size) / 2;
                int y = 2;
                if (unlocked && progress < 1.0) {
                    double scale = 1 - 0.7 * Math.exp(-5 * progress)
                            * Math.cos(progress * Math.PI * 3);
                    double rotation = Math.toRadians(-35 * (1 - progress));
                    double cx = x + size / 2.0;
                    double cy = y + size / 2.0;
                    g2.translate(cx, cy);
                    g2.rotate(rotation);
                    g2.scale(scale, scale);
                    g2.translate(-cx, -cy);
                    g2.setComposite(AlphaComposite.SrcOver.derive(
                            (float) Math.min(1.0, progress * 4)));
                }
                g2.setColor(
                        unlocked
                                ? NoirTheme.GOLD
                                : NoirTheme.INNER_BORDER
                );
                g2.setStroke(new BasicStroke(2f));
                g2.drawOval(x, y, size, size);
                Polygon star = new Polygon();
                for (int i = 0; i < 10; i++) {
                    double angle = -Math.PI / 2
                            + i * Math.PI / 5;
                    double radius =
                            i % 2 == 0 ? 10 : 4.5;
                    star.addPoint(
                            (int) Math.round(
                                    x + size / 2.0
                                            + Math.cos(angle) * radius
                            ),
                            (int) Math.round(
                                    y + size / 2.0
                                            + Math.sin(angle) * radius
                            )
                    );
                }
                g2.fillPolygon(star);
                if (unlocked && progress < 1.0) {
                    int alpha = (int) (120 * Math.sin(progress * Math.PI));
                    g2.setColor(new Color(255, 225, 160, alpha));
                    g2.setStroke(new BasicStroke(3f));
                    g2.drawOval(x, y, size, size);
                    g2.fillPolygon(star);
                }
                g2.dispose();
            }
        };
        medal.setPreferredSize(
                new Dimension(40, 35)
        );
        medal.setMaximumSize(
                new Dimension(40, 35)
        );
        medal.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );
        JLabel name = new JLabel(title);
        name.setFont(new Font(
                "Georgia", Font.BOLD, 11
        ));
        name.setForeground(
                unlocked
                        ? NoirTheme.TEXT
                        : NoirTheme.SECONDARY_TEXT
        );
        name.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );
        JLabel status = new JLabel(
                unlocked
                        ? "Unlocked"
                        : data.gamesWon()
                        + "/" + requiredWins
        );
        status.setFont(METADATA_FONT);
        status.setForeground(
                unlocked
                        ? NoirTheme.GOLD
                        : NoirTheme.SECONDARY_TEXT
        );
        status.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );
        card.add(medal);
        card.add(Box.createVerticalStrut(4));
        card.add(name);
        card.add(Box.createVerticalStrut(4));
        card.add(status);
        card.setToolTipText(
                "Requires " + requiredWins + " wins"
        );
        return card;
    }

    /**
     * Creates the section title.
     *
     * @param title title (<code>String</code>)
     * @return the resulting <code>JLabel</code> value
     */
    private JLabel createSectionTitle(String title) {
        JLabel label = new JLabel(title);
        label.setFont(SECTION_FONT);
        label.setForeground(NoirTheme.GOLD);
        label.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );
        return label;
    }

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

    /**
     * Creates the footer.
     *
     * @return the resulting <code>JPanel</code> value
     */
    /**
     * Creates the profile footer with consistent Noir controls.
     */
    private JPanel createFooter() {
        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setOpaque(false);

        JLabel points = new JLabel(
                "TOTAL POINTS: " + data.totalPoints()
        );

        points.setFont(METADATA_FONT);
        points.setForeground(NoirTheme.GOLD);

        JButton inventory = createFooterButton(
                "Inventory",
                () -> InventoryDialog.show(this)
        );

        JButton close = createFooterButton(
                "Close File",
                this::dispose
        );

        JPanel buttons = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 8, 0)
        );

        buttons.setOpaque(false);
        buttons.add(inventory);
        buttons.add(close);

        footer.add(points, BorderLayout.WEST);
        footer.add(buttons, BorderLayout.EAST);

        return footer;
    }

    /**
     * Creates a reusable Noir-styled profile button.
     *
     * @param text visible button label
     * @param action action executed when clicked
     * @return configured profile button
     */
    private JButton createFooterButton(
            String text,
            Runnable action
    ) {
        JButton button = new JButton(text) {

            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 =
                        (Graphics2D) graphics.create();

                try {
                    g2.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON
                    );

                    Color background = getModel().isPressed()
                            ? NoirTheme.CRIMSON
                            : getModel().isRollover()
                            ? NoirTheme.DARK_CRIMSON
                            : NoirTheme.SURFACE;

                    g2.setColor(background);

                    g2.fillRoundRect(
                            1, 1,
                            getWidth() - 3,
                            getHeight() - 3,
                            10, 10
                    );

                    g2.setColor(NoirTheme.GOLD);

                    g2.drawRoundRect(
                            1, 1,
                            getWidth() - 3,
                            getHeight() - 3,
                            10, 10
                    );

                } finally {
                    g2.dispose();
                }

                super.paintComponent(graphics);
            }
        };

        button.setFont(SECTION_FONT);
        button.setForeground(NoirTheme.TEXT);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setRolloverEnabled(true);

        button.setPreferredSize(new Dimension(130, 40));

        button.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        button.addActionListener(event -> action.run());

        return button;
    }
}
