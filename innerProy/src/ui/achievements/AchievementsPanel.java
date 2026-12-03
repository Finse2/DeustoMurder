package ui.achievements;

import ui.noir.*;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.Locale;

/** Search and filtering use the loaded immutable snapshot, never the database. */
public final class AchievementsPanel extends JPanel {
    private final NoirTextField search = new NoirTextField("");
    private final NoirComboBox<String> category = new NoirComboBox<>();
    private final NoirComboBox<AchievementFilter.Status> status = new NoirComboBox<>(AchievementFilter.Status.values());
    private final NoirComboBox<AchievementFilter.Sort> sort = new NoirComboBox<>(AchievementFilter.Sort.values());
    private final JLabel summary = label("Loading archive…", NoirTheme.TITLE_FONT, NoirTheme.TEXT);
    private final JLabel details = label("", NoirTheme.BODY_FONT, NoirTheme.SECONDARY_TEXT);
    private final JLabel count = label("", NoirTheme.SUBTITLE_FONT, NoirTheme.GOLD);
    private final AchievementProgressBar mastery = new AchievementProgressBar(0, NoirTheme.GOLD, "Overall milestone completion");
    private final Cards cards = new Cards();
    private final JScrollPane scroll = new JScrollPane(cards);
    private final Timer searchDelay = new Timer(120, e -> render());
    private AchievementViewModel.Snapshot snapshot;
    private boolean changingModel;

    public AchievementsPanel() {
        super(new BorderLayout(0, 12));
        setBackground(NoirTheme.PANEL);
        setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        JPanel top = new JPanel(); top.setOpaque(false); top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JPanel header = new JPanel(new BorderLayout(0, 7)); header.setOpaque(false);
        header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(NoirTheme.BORDER),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)));
        header.add(summary, BorderLayout.NORTH); header.add(details, BorderLayout.CENTER); header.add(mastery, BorderLayout.SOUTH);
        header.setAlignmentX(Component.LEFT_ALIGNMENT); top.add(header); top.add(Box.createVerticalStrut(10));
        JPanel searchRow = new JPanel(new BorderLayout(10, 0)); searchRow.setOpaque(false);
        JLabel searchLabel = label("SEARCH", NoirTheme.SUBTITLE_FONT, NoirTheme.GOLD);
        searchLabel.setLabelFor(search); search.getAccessibleContext().setAccessibleName("Search achievements");
        searchRow.add(searchLabel, BorderLayout.WEST); searchRow.add(search, BorderLayout.CENTER);
        searchRow.setAlignmentX(Component.LEFT_ALIGNMENT); top.add(searchRow); top.add(Box.createVerticalStrut(6));
        JPanel filters = new JPanel(new GridLayout(1, 3, 8, 0)); filters.setOpaque(false);
        filters.add(category); filters.add(status); filters.add(sort);
        category.getAccessibleContext().setAccessibleName("Category filter");
        status.getAccessibleContext().setAccessibleName("Status filter");
        sort.getAccessibleContext().setAccessibleName("Sort achievements");
        filters.setAlignmentX(Component.LEFT_ALIGNMENT); top.add(filters); top.add(Box.createVerticalStrut(8));
        count.setAlignmentX(Component.LEFT_ALIGNMENT); top.add(count);
        add(top, BorderLayout.NORTH);
        scroll.setBorder(null); scroll.setOpaque(false); scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUI(new NoirScrollBarUI());
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(10, 10));
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        add(scroll, BorderLayout.CENTER);
        searchDelay.setRepeats(false);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { searchDelay.restart(); }
            @Override public void removeUpdate(DocumentEvent e) { searchDelay.restart(); }
            @Override public void changedUpdate(DocumentEvent e) { searchDelay.restart(); }
        });
        category.addActionListener(e -> render()); status.addActionListener(e -> render()); sort.addActionListener(e -> render());
        setControlsEnabled(false);
    }

    public void setSnapshot(AchievementViewModel.Snapshot snapshot) {
        this.snapshot = snapshot;
        changingModel = true;
        try {
            Object old = category.getSelectedItem();
            category.setModel(new DefaultComboBoxModel<>(AchievementFilter.categories(snapshot.entries())));
            if (old != null) {
                for (int i = 0; i < category.getItemCount(); i++) {
                    if (old.equals(category.getItemAt(i))) { category.setSelectedIndex(i); break; }
                }
            }
        } finally { changingModel = false; }
        summary.setText(String.format(Locale.ROOT, "%d / %d milestones   ·   %.1f%%",
                snapshot.unlockedMilestones(), snapshot.totalMilestones(), 100 * snapshot.completionFraction()));
        details.setText(snapshot.unlockedFamilies() + " / " + snapshot.entries().size() + " families discovered   ·   "
                + snapshot.completedFamilies() + " mastered   ·   Collector " + snapshot.collectibleUnlocked() + " / " + snapshot.collectibleTotal());
        mastery.setValue((int) Math.round(snapshot.completionFraction() * 1000));
        setControlsEnabled(true); render();
    }

    public void showLoading() {
        setControlsEnabled(false);
        count.setText("READING PERSISTENT ACHIEVEMENT DATA…");
        if (snapshot == null) message("Opening investigator archive…");
    }

    public void showError() {
        count.setText("ARCHIVE UNAVAILABLE — USE REFRESH TO RETRY");
        if (snapshot == null) message("Could not load achievements from the database.");
        else setControlsEnabled(true);
    }

    private void setControlsEnabled(boolean enabled) {
        search.setEnabled(enabled); category.setEnabled(enabled); status.setEnabled(enabled); sort.setEnabled(enabled);
    }

    private void render() {
        if (changingModel || snapshot == null || !search.isEnabled()) return;
        String selected = (String) category.getSelectedItem();
        if (selected == null) selected = AchievementFilter.ALL_CATEGORIES;
        var filtered = AchievementFilter.apply(snapshot.entries(), search.getText(), selected,
                (AchievementFilter.Status) status.getSelectedItem(), (AchievementFilter.Sort) sort.getSelectedItem());
        cards.removeAll();
        count.setText("SHOWING " + filtered.size() + " OF " + snapshot.entries().size() + " FAMILIES");
        if (filtered.isEmpty()) message("No achievements match your search.");
        else {
            for (var entry : filtered) { cards.add(new AchievementCard(entry)); cards.add(Box.createVerticalStrut(8)); }
            cards.revalidate(); cards.repaint();
        }
        scroll.getVerticalScrollBar().setValue(0);
    }

    private void message(String text) {
        cards.removeAll(); cards.add(label(text, NoirTheme.BODY_FONT, NoirTheme.SECONDARY_TEXT));
        cards.revalidate(); cards.repaint();
    }

    private static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text); label.setFont(font); label.setForeground(color); return label;
    }
    @Override public void removeNotify() { searchDelay.stop(); super.removeNotify(); }

    private static final class Cards extends JPanel implements Scrollable {
        Cards() { setOpaque(false); setLayout(new BoxLayout(this, BoxLayout.Y_AXIS)); setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 5)); }
        @Override public Dimension getPreferredScrollableViewportSize() { return new Dimension(720, 440); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return Math.max(24, r.height - 24); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
