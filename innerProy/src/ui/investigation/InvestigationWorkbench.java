// En esta clase ha colaborado ChatGPT.
package ui.investigation;

import game.history.GameHistory;
import game.investigation.*;
import model.Card;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import static ui.investigation.WorkbenchTheme.*;

/**
 * A modeless, session-scoped investigation desk for both local and online games.
 * No game rules, network packets, opponents' hands or hidden solutions are changed.
 * User annotations persist until the owning match is closed or explicitly reset.
 */
public final class InvestigationWorkbench implements AutoCloseable {
    private final JFrame owner;
    private final GameHistory history;
    private final CaseNotebook notebook;
    private final AtomicBoolean historyDirty = new AtomicBoolean(true);
    private final Runnable historyListener = () -> historyDirty.set(true);
    private final Timer refreshClock = new Timer(300, event -> refreshHistory());
    private JDialog dialog;
    private NotebookPanel notebookPanel;
    private TimelinePanel timelinePanel;
    private AnalyticsPanel analyticsPanel;
    private JLabel fileStatus;
    private SwingWorker<?, ?> fileWorker;
    private boolean listening;
    private boolean disposed;
    private Path lastDirectory;

    public InvestigationWorkbench(JFrame owner, GameHistory history) {
        requireEdt();
        this.owner = Objects.requireNonNull(owner);
        this.history = Objects.requireNonNull(history);
        notebook = new CaseNotebook(InvestigationCatalogue.cards());
        refreshClock.setCoalesce(true);
    }

    /** The caller supplies only the already public, leftover cards. */
    public void setPublicCards(List<Card> cards) {
        requireEdt();
        if (disposed) return;
        notebook.setPublicCards(cards.stream().map(InvestigationCatalogue::key).toList());
        if (notebookPanel != null) notebookPanel.refresh();
    }

    public void open() {
        requireEdt();
        if (disposed) return;
        if (dialog == null) createWindow();
        if (dialog.isVisible()) {
            dialog.toFront();
            dialog.requestFocus();
            return;
        }
        notebookPanel.refresh();
        if (!listening) {
            history.addChangeListener(historyListener);
            listening = true;
        }
        historyDirty.set(true);
        refreshHistory();
        refreshClock.start();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private void createWindow() {
        dialog = new JDialog(owner, "DeustoMurder — Investigation Desk", false);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        dialog.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { hide(); }
            @Override public void windowClosed(WindowEvent e) {
                if (!disposed) close();
            }
        });

        JPanel root = panel(new BorderLayout(8, 8));
        root.setBorder(BorderFactory.createEmptyBorder(11, 12, 12, 12));
        JPanel titleBar = panel(new BorderLayout(5, 5));
        titleBar.add(heading("CONFIDENTIAL INVESTIGATION DESK"), BorderLayout.NORTH);
        titleBar.add(muted("Local detective tools · online and offline · F8 opens the desk"),
                BorderLayout.CENTER);
        titleBar.add(button("Return to case", this::hide), BorderLayout.EAST);
        root.add(titleBar, BorderLayout.NORTH);

        notebookPanel = new NotebookPanel(notebook, this::saveNotebook, this::loadNotebook);
        timelinePanel = new TimelinePanel(this::exportTimeline);
        analyticsPanel = new AnalyticsPanel(this::exportAnalytics);
        JTabbedPane tabs = new JTabbedPane();
        tabs.setBackground(SURFACE);
        tabs.setForeground(TEXT);
        tabs.setFont(BODY.deriveFont(Font.BOLD));
        tabs.addTab("Notebook", notebookPanel);
        tabs.addTab("Event replay", timelinePanel);
        tabs.addTab("Match analytics", analyticsPanel);
        tabs.addTab("Field guide", fieldGuide());
        tabs.addChangeListener(event -> {
            if (tabs.getSelectedComponent() != timelinePanel)
                timelinePanel.stopPlayback();
        });
        root.add(tabs, BorderLayout.CENTER);

        fileStatus = muted("Private notes are kept in memory until explicitly exported.");
        root.add(fileStatus, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke("ESCAPE"), "hideDesk");
        dialog.getRootPane().getActionMap().put("hideDesk", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) { hide(); }
        });

        Rectangle bounds = owner.getGraphicsConfiguration() == null
                ? new Rectangle(Toolkit.getDefaultToolkit().getScreenSize())
                : owner.getGraphicsConfiguration().getBounds();
        Insets insets = owner.getGraphicsConfiguration() == null ? new Insets(0, 0, 0, 0)
                : Toolkit.getDefaultToolkit().getScreenInsets(owner.getGraphicsConfiguration());
        int usableWidth = Math.max(300, bounds.width - insets.left - insets.right);
        int usableHeight = Math.max(250, bounds.height - insets.top - insets.bottom);
        dialog.setMinimumSize(new Dimension(Math.min(850, usableWidth),
                Math.min(570, usableHeight)));
        dialog.setSize(Math.min(1160, usableWidth), Math.min(780, usableHeight));
    }

    private JPanel fieldGuide() {
        JPanel panel = panel(new BorderLayout(8, 8));
        JTextArea text = area(12, false);
        text.setText("""
                THE DETECTIVE'S FIELD GUIDE

                NOTEBOOK
                Public cards are automatically excluded. Record the cards in your
                own hand or privately shown to you using Exclude. Suspected is a
                visual annotation, not a confirmed fact.

                REFUTATIONS
                An observed refutation rules out the exact suspect/weapon/room
                combination. It does not prove which of those cards was held.
                A suggestion without a refutation is not proof of the solution.

                CANDIDATES
                Each remaining combination contains one card of each category.
                The percentage shown is a share of the remaining combinations,
                assuming equal weight; it is not a calibrated probability.

                EVENT REPLAY
                Filter the existing record by player, event type or search text.
                Play, pause or step through recorded events. This does not replay
                the board or restore a past game state.

                ANALYTICS
                Explore observed activity and verdicts from the current history.
                Offline and online histories can record different types of events,
                so compare counts with that limitation in mind.

                PRIVACY
                No hidden solution is used by this desk. Notebook annotations and
                exported local history may contain your private evidence. Keep
                exported files private during a live match.

                PERSISTENCE
                Export the notebook if you want to restore annotations later.
                Imported annotations are not linked to a match identity; use the
                notebook from the correct investigation.

                CONTROLS
                F8 opens this desk from the board. Escape closes the desk.
                Game turns and their timers keep running while the desk is open.
                """);
        text.setCaretPosition(0);
        panel.add(scroll(text), BorderLayout.CENTER);
        return panel;
    }

    private void refreshHistory() {
        if (disposed || !historyDirty.getAndSet(false)) return;
        MatchTimeline timeline = new MatchTimeline(history.getAllEvents());
        timelinePanel.setTimeline(timeline);
        analyticsPanel.setTimeline(timeline);
    }

    /** Hiding the desk pauses its replay but does not stop the match clock. */
    public void hide() {
        requireEdt();
        if (disposed || dialog == null) return;
        notebookPanel.commitNotes();
        stopListening();
        timelinePanel.stopPlayback();
        dialog.setVisible(false);
    }

    private void stopListening() {
        refreshClock.stop();
        if (listening) {
            history.removeChangeListener(historyListener);
            listening = false;
        }
    }

    private void saveNotebook() {
        Path path = choose(true, "dmnotes", "DeustoMurder notebook", "investigation.dmnotes");
        if (path == null) return;
        CaseNotebook.Snapshot snapshot = notebook.view().annotations();
        perform("Exporting notebook…", () -> {
            NotebookArchive.save(path, snapshot);
            return path.getFileName().toString();
        }, name -> fileStatus.setText("Notebook exported: " + name));
    }

    private void loadNotebook() {
        if (fileWorker != null) return;
        int confirmed = JOptionPane.showConfirmDialog(dialog,
                "Import only notes from the correct investigation. This replaces "
                        + "manual annotations but keeps current public clues.",
                "Import private notebook", JOptionPane.YES_NO_OPTION);
        if (confirmed != JOptionPane.YES_OPTION) return;
        notebookPanel.commitNotes();
        Path path = choose(false, "dmnotes", "DeustoMurder notebook", "investigation.dmnotes");
        if (path == null) return;
        long originalRevision = notebook.view().revision();
        perform("Reading notebook…", () -> NotebookArchive.load(path), snapshot -> {
            if (notebook.view().revision() != originalRevision) {
                fileStatus.setText("Notebook changed during import; nothing replaced.");
                return;
            }
            notebookPanel.commitNotes();
            if (notebook.view().revision() != originalRevision) {
                fileStatus.setText("Unrecorded notes changed during import; nothing replaced.");
                return;
            }
            notebookPanel.imported(snapshot);
            fileStatus.setText("Notebook imported.");
        });
    }

    private void exportTimeline(List<TimelineEvent> events) {
        int confirmed = JOptionPane.showConfirmDialog(dialog,
                "The local history may include privately revealed evidence. "
                        + "Keep this export private during the match.",
                "Export local history", JOptionPane.OK_CANCEL_OPTION);
        if (confirmed != JOptionPane.OK_OPTION) return;
        Path path = choose(true, "csv", "CSV document", "investigation-history.csv");
        if (path == null) return;
        perform("Exporting events…", () -> {
            InvestigationExport.timeline(path, events);
            return path.getFileName().toString();
        }, name -> fileStatus.setText("Events exported: " + name));
    }

    private void exportAnalytics(MatchAnalytics.Report report) {
        Path path = choose(true, "csv", "CSV document", "investigation-analytics.csv");
        if (path == null) return;
        perform("Exporting statistics…", () -> {
            InvestigationExport.analytics(path, report);
            return path.getFileName().toString();
        }, name -> fileStatus.setText("Statistics exported: " + name));
    }

    private Path choose(boolean save, String extension, String description, String filename) {
        if (disposed || fileWorker != null) return null;
        JFileChooser chooser = lastDirectory == null
                ? new JFileChooser() : new JFileChooser(lastDirectory.toFile());
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter(description, extension));
        if (save) chooser.setSelectedFile(new java.io.File(filename));
        int choice = save ? chooser.showSaveDialog(dialog) : chooser.showOpenDialog(dialog);
        if (choice != JFileChooser.APPROVE_OPTION) return null;
        Path selected = chooser.getSelectedFile().toPath().toAbsolutePath().normalize();
        if (save && !selected.getFileName().toString().toLowerCase(java.util.Locale.ROOT)
                .endsWith("." + extension))
            selected = selected.resolveSibling(selected.getFileName() + "." + extension);
        if (Files.isDirectory(selected)) {
            fileStatus.setText("Select a file, not a directory.");
            return null;
        }
        if (!save && !Files.isRegularFile(selected)) {
            fileStatus.setText("File not found.");
            return null;
        }
        if (save && Files.exists(selected) && JOptionPane.showConfirmDialog(dialog,
                "Replace " + selected.getFileName() + "?", "Confirm overwrite",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return null;
        lastDirectory = selected.getParent();
        return selected;
    }

    private <T> void perform(String message, Callable<T> operation, Consumer<T> success) {
        if (disposed || fileWorker != null) return;
        fileStatus.setForeground(MUTED);
        fileStatus.setText(message);
        SwingWorker<T, Void> worker = new SwingWorker<>() {
            @Override protected T doInBackground() throws Exception { return operation.call(); }
            @Override protected void done() {
                if (fileWorker == this) fileWorker = null;
                if (disposed || isCancelled()) return;
                try {
                    success.accept(get());
                    fileStatus.setForeground(GREEN);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    fileStatus.setForeground(WARNING);
                    fileStatus.setText("Operation interrupted.");
                } catch (ExecutionException | RuntimeException error) {
                    Throwable cause = error.getCause() == null ? error : error.getCause();
                    fileStatus.setForeground(WARNING);
                    fileStatus.setText("File operation failed: "
                            + Objects.toString(cause.getMessage(), cause.getClass().getSimpleName()));
                }
            }
        };
        fileWorker = worker;
        worker.execute();
    }

    @Override public void close() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::close);
            return;
        }
        if (disposed) return;
        disposed = true;
        stopListening();
        if (timelinePanel != null) timelinePanel.stopPlayback();
        if (fileWorker != null) {
            fileWorker.cancel(true);
            fileWorker = null;
        }
        if (dialog != null) {
            dialog.dispose();
            dialog = null;
        }
    }
}
