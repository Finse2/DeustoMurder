package ui.achievements;

import app.ApplicationContext;
import ui.noir.*;
import javax.swing.*;
import java.awt.*;
import java.util.Locale;

/** Replaces the old four hardcoded profile achievement cards. */
public final class ProfileAchievementPanel extends JPanel {
    private final JLabel summary = new JLabel("Loading achievement summary…");
    private final JLabel detail = new JLabel(" ");
    private final AchievementProgressBar progress = new AchievementProgressBar(0, NoirTheme.GOLD, "Achievement milestone completion");
    private SwingWorker<AchievementViewModel.Snapshot, Void> worker;

    public ProfileAchievementPanel() {
        super(new BorderLayout(0, 10));
        setBackground(NoirTheme.SURFACE);
        setAlignmentX(Component.LEFT_ALIGNMENT);
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(NoirTheme.BORDER),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)));
        summary.setForeground(NoirTheme.TEXT); summary.setFont(NoirTheme.TITLE_FONT);
        detail.setForeground(NoirTheme.SECONDARY_TEXT); detail.setFont(NoirTheme.BODY_FONT);
        JPanel heading = new JPanel(new GridLayout(2, 1, 0, 4)); heading.setOpaque(false);
        heading.add(summary); heading.add(detail); add(heading, BorderLayout.NORTH); add(progress, BorderLayout.CENTER);
        NoirActionButton open = new NoirActionButton("Open achievement archive", "View all investigator milestones", NoirActionButton.Style.PRIMARY);
        open.addActionListener(e -> {
            new AchievementsDialog(SwingUtilities.getWindowAncestor(this)).open();
            if (isDisplayable()) reload();
        });
        add(open, BorderLayout.SOUTH);
    }

    @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
    @Override public void addNotify() { super.addNotify(); reload(); }
    @Override public void removeNotify() { if (worker != null) { worker.cancel(true); worker = null; } super.removeNotify(); }

    private void reload() {
        if (worker != null) return;
        worker = new SwingWorker<>() {
            @Override protected AchievementViewModel.Snapshot doInBackground() throws Exception {
                var context = ApplicationContext.getInstance();
                return AchievementViewModel.load(context.getAchievementManager(), context.getLocalPlayerId());
            }
            @Override protected void done() {
                if (worker != this) return;
                worker = null;
                try {
                    var data = get();
                    summary.setText(String.format(Locale.ROOT, "%d / %d milestones   ·   %.1f%%",
                            data.unlockedMilestones(), data.totalMilestones(), 100 * data.completionFraction()));
                    detail.setText(data.unlockedFamilies() + " / " + data.entries().size() + " families discovered");
                    progress.setValue((int) Math.round(data.completionFraction() * 1000));
                } catch (Exception e) {
                    e.printStackTrace(); summary.setText("Achievement summary unavailable");
                    detail.setText("Open the archive to retry.");
                }
            }
        };
        worker.execute();
    }
}
