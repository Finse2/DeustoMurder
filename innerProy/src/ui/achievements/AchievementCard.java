package ui.achievements;

import ui.noir.NoirTheme;
import javax.swing.*;
import java.awt.*;
import java.util.Locale;

/** A single family, with its current level and every available tier. */
public final class AchievementCard extends JPanel {
    /**
     * Creates a new <code>AchievementCard</code>.
     *
     * @param model model (<code>AchievementViewModel</code>)
     */
    public AchievementCard(AchievementViewModel model) {
        super(new BorderLayout(14, 8));
        setBackground(NoirTheme.SURFACE);
        setAlignmentX(Component.LEFT_ALIGNMENT);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 3, 1, 1, AchievementTierBadge.color(model.level())),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)));
        JPanel emblem = new JPanel(new BorderLayout());
        emblem.setOpaque(false);
        emblem.add(new AchievementTierBadge(model), BorderLayout.NORTH);
        add(emblem, BorderLayout.WEST);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        JPanel heading = new JPanel(new BorderLayout(8, 0));
        heading.setOpaque(false);
        JLabel title = label(model.name(), NoirTheme.TITLE_FONT, NoirTheme.TEXT);
        heading.add(title, BorderLayout.CENTER);
        JLabel level = label(model.masked() ? "CLASSIFIED" : model.level().getDisplayName().toUpperCase(Locale.ROOT),
                NoirTheme.SUBTITLE_FONT.deriveFont(Font.BOLD, 12f), AchievementTierBadge.color(model.level()));
        heading.add(level, BorderLayout.EAST);
        body.add(heading);
        body.add(Box.createVerticalStrut(4));
        String metadata = model.masked() ? "REDACTED FILE" : model.category().toUpperCase(Locale.ROOT)
                + (model.secret() ? "  /  SECRET" : "")
                + model.currentTier().map(t -> "  /  " + t.name()).orElse("");
        body.add(label(metadata, NoirTheme.SUBTITLE_FONT, NoirTheme.GOLD));
        body.add(Box.createVerticalStrut(5));
        body.add(description(model.description(), 2));
        if (!model.masked()) {
            body.add(Box.createVerticalStrut(5));
            String progressText = model.completed() ? "ALL MILESTONES UNLOCKED" : model.nextTier()
                    .map(t -> "NEXT: " + t.level().getDisplayName() + " — " + t.name() + "   |   "
                            + model.progress() + " / " + t.requirement()).orElse("Progress: " + model.progress());
            JLabel progress = label(progressText, NoirTheme.BODY_FONT.deriveFont(Font.BOLD), NoirTheme.TEXT);
            progress.setToolTipText(progressText);
            body.add(progress);
            body.add(Box.createVerticalStrut(5));
            AchievementProgressBar bar = new AchievementProgressBar(model.progressFraction(),
                    AchievementTierBadge.color(model.nextTier().map(AchievementViewModel.Tier::level).orElse(model.level())),
                    progressText);
            bar.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(bar);
            body.add(Box.createVerticalStrut(8));
            JPanel tiers = new JPanel(new GridLayout(1, model.tiers().size(), 5, 0));
            tiers.setOpaque(false);
            tiers.setAlignmentX(Component.LEFT_ALIGNMENT);
            for (var tier : model.tiers()) {
                boolean earned = model.level().isAtLeast(tier.level());
                Color color = earned ? AchievementTierBadge.color(tier.level()) : NoirTheme.SECONDARY_TEXT;
                JPanel chip = new JPanel(new BorderLayout());
                chip.setBackground(NoirTheme.PANEL);
                chip.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(earned ? color : NoirTheme.INNER_BORDER),
                        BorderFactory.createEmptyBorder(4, 5, 4, 5)));
                JLabel text = label((earned ? "✓ " : "") + tier.level().getDisplayName() + " · " + tier.requirement(),
                        NoirTheme.BODY_FONT.deriveFont(11f), color);
                chip.add(text, BorderLayout.CENTER);
                String tooltip = tier.name() + " — " + tier.description();
                chip.setToolTipText(tooltip);
                text.setToolTipText(tooltip);
                tiers.add(chip);
            }
            body.add(tiers);
            model.nextTier().ifPresent(t -> {
                body.add(Box.createVerticalStrut(5));
                body.add(description(t.description(), 2));
            });
        } else {
            body.add(Box.createVerticalStrut(8));
            body.add(label("Criteria and progress are confidential until discovery.",
                    NoirTheme.BODY_FONT, NoirTheme.SECONDARY_TEXT));
        }
        add(body, BorderLayout.CENTER);
    }

    /**
     * Returns the result of the label operation.
     *
     * @param text text (<code>String</code>)
     * @param font font (<code>Font</code>)
     * @param color color (<code>Color</code>)
     * @return the resulting <code>JLabel</code> value
     */
    private static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font); label.setForeground(color); label.setAlignmentX(Component.LEFT_ALIGNMENT);
        label.setToolTipText(text);
        return label;
    }


    /**
     * Returns the result of the description operation.
     *
     * @param text text (<code>String</code>)
     * @param rows rows (<code>int</code>)
     * @return the resulting <code>JTextArea</code> value
     */
    private static JTextArea description(String text, int rows) {
        JTextArea area = new JTextArea(text, rows, 0);
        area.setFont(NoirTheme.BODY_FONT);
        area.setForeground(NoirTheme.SECONDARY_TEXT);
        area.setOpaque(false); area.setEditable(false); area.setFocusable(false);
        area.setLineWrap(true); area.setWrapStyleWord(true); area.setBorder(null);
        area.setAlignmentX(Component.LEFT_ALIGNMENT); area.setToolTipText(text);
        // Bound each row height; long text remains available in the tooltip.
        area.setMaximumSize(new Dimension(Integer.MAX_VALUE, area.getFontMetrics(area.getFont()).getHeight() * rows));
        return area;
    }

    /**
     * Returns the maximum size.
     *
     * @return the maximum size
     */
    @Override public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }
}
