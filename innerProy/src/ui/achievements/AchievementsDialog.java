package ui.achievements;

import app.ApplicationContext;
import ui.noir.*;
import javax.swing.*;
import java.awt.*;
import java.util.concurrent.CancellationException;

/** The archive refreshes from the currently logged-in profile, off the EDT. */
public final class AchievementsDialog extends NoirDialog {
    /** Archive stored as <code>AchievementsPanel</code>. */
    private final AchievementsPanel archive = new AchievementsPanel();
    /** Refresh stored as <code>NoirActionButton</code>. */
    private final NoirActionButton refresh = new NoirActionButton("Refresh archive", "Read saved progression", NoirActionButton.Style.SECONDARY);
    /** Worker stored as <code>SwingWorker&lt;AchievementViewModel.Snapshot, Void&gt;</code>. */
    private SwingWorker<AchievementViewModel.Snapshot, Void> worker;

    /**
     * Creates a new <code>AchievementsDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     */
    public AchievementsDialog(Window owner) {
        super(owner, "ACHIEVEMENT ARCHIVE", "Confidential investigator records", Dialog.ModalityType.APPLICATION_MODAL);
        JPanel body = new JPanel(new BorderLayout(0, 8)); body.setOpaque(false);
        body.add(archive, BorderLayout.CENTER);
        JPanel actions = new JPanel(new GridLayout(1, 2, 8, 0)); actions.setOpaque(false);
        actions.setBorder(BorderFactory.createEmptyBorder(0, 14, 8, 14));
        NoirActionButton close = new NoirActionButton("Close archive", "Return to profile", NoirActionButton.Style.PRIMARY);
        refresh.addActionListener(e -> reload()); close.addActionListener(e -> closeDialog());
        actions.add(refresh); actions.add(close); body.add(actions, BorderLayout.SOUTH);
        setBody(body); setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        Rectangle available = owner == null ? GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds()
                : owner.getGraphicsConfiguration().getBounds();
        setSize(Math.min(900, Math.max(540, available.width - 80)), Math.min(780, Math.max(420, available.height - 100)));
        setLocationRelativeTo(owner);
        reload();
    }

    /**
     * Performs the reload operation.
     */
    private void reload() {
        if (worker != null) return;
        archive.showLoading(); refresh.setEnabled(false);
        worker = new SwingWorker<>() {
            @Override protected AchievementViewModel.Snapshot doInBackground() throws Exception {
                ApplicationContext context = ApplicationContext.getInstance();
                return AchievementViewModel.load(context.getAchievementManager(), context.getLocalPlayerId());
            }
            @Override protected void done() {
                if (worker != this) return;
                worker = null; refresh.setEnabled(true);
                try { archive.setSnapshot(get()); }
                catch (CancellationException ignored) { }
                catch (Exception e) { utils.AppLog.error(AchievementsDialog.class, "Could not load the achievement archive.", e); archive.showError(); }
            }
        };
        worker.execute();
    }

    /**
     * Performs the dispose operation.
     */
    @Override public void dispose() {
        if (worker != null) { worker.cancel(true); worker = null; }
        super.dispose();
    }
}
