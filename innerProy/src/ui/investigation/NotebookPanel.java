// En esta clase ha colaborado ChatGPT.
package ui.investigation;

import game.investigation.*;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.util.*;
import java.util.List;
import static game.investigation.EvidenceKey.Kind;
import static ui.investigation.WorkbenchTheme.*;

/**
 * Interactive notebook, with explicit distinction between authoritative public
 * evidence and the detective's own assumptions. All mutations stay local.
 */
final class NotebookPanel extends JPanel {
    private final CaseNotebook notebook;
    private final JLabel summary = heading("");
    private final JLabel status = muted("Select a card to annotate it.");
    private final JTextField search = field(13);
    private final JComboBox<String> categories = combo(
            new String[]{"All categories", "Suspects", "Weapons", "Rooms"});
    private final JComboBox<String> marks = combo(
            new String[]{"All marks", "Unknown", "Suspected", "Excluded"});
    private final EvidenceTable model = new EvidenceTable();
    private final JTable table = new JTable(model);
    private final JTextArea notes = area(4, true);
    private final JTextArea possible = area(7, false);
    private final DefaultListModel<CaseTheory> rejected = new DefaultListModel<>();
    private final JList<CaseTheory> refutations = new JList<>(rejected);
    private final JComboBox<EvidenceKey> suspect;
    private final JComboBox<EvidenceKey> weapon;
    private final JComboBox<EvidenceKey> room;
    private final JButton undoButton;
    private final JButton redoButton;
    private final JButton unknownButton;
    private final JButton suspectButton;
    private final JButton excludeButton;
    private final JButton noteButton;
    private CandidateAnalysis.Result analysis;
    private CaseNotebook.View view;
    private boolean refreshing;
    private boolean notesDirty;

    NotebookPanel(CaseNotebook notebook, Runnable save, Runnable load) {
        super(new BorderLayout(8, 8));
        this.notebook = Objects.requireNonNull(notebook);
        setBackground(PANEL);
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        view = notebook.view();
        suspect = choice(Kind.SUSPECT);
        weapon = choice(Kind.WEAPON);
        room = choice(Kind.ROOM);
        undoButton = button("Undo", () -> change(() -> notebook.undo()));
        redoButton = button("Redo", () -> change(() -> notebook.redo()));
        unknownButton = button("Unknown", () -> mark(CaseNotebook.Mark.UNKNOWN));
        suspectButton = button("Suspected", () -> mark(CaseNotebook.Mark.SUSPECTED));
        excludeButton = button("Exclude", () -> mark(CaseNotebook.Mark.EXCLUDED));
        noteButton = button("Record notes", this::commitNotes);

        JPanel north = panel(new BorderLayout());
        north.add(summary, BorderLayout.NORTH);
        north.add(muted("Shares describe remaining combinations, not true probabilities."), BorderLayout.CENTER);
        JPanel filters = flow();
        filters.add(label("Search"));
        filters.add(search);
        filters.add(categories);
        filters.add(marks);
        north.add(filters, BorderLayout.SOUTH);
        add(north, BorderLayout.NORTH);

        table(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(85);
        table.getColumnModel().getColumn(1).setPreferredWidth(155);
        table.getColumnModel().getColumn(2).setPreferredWidth(100);
        table.getColumnModel().getColumn(3).setPreferredWidth(115);
        table.getColumnModel().getColumn(4).setPreferredWidth(75);
        table.getSelectionModel().addListSelectionListener(event -> refreshButtons());
        JPanel ledger = panel(new BorderLayout(4, 4));
        ledger.add(scroll(table), BorderLayout.CENTER);
        JPanel edit = flow();
        edit.add(unknownButton);
        edit.add(suspectButton);
        edit.add(excludeButton);
        edit.add(undoButton);
        edit.add(redoButton);
        ledger.add(edit, BorderLayout.SOUTH);

        JTabbedPane side = new JTabbedPane();
        side.setForeground(TEXT);
        side.setBackground(SURFACE);
        side.addTab("Refutations", refutationPanel());
        side.addTab("Candidates", candidatePanel());
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, ledger, side);
        split.setResizeWeight(.56);
        split.setBorder(null);
        split.setBackground(EDGE);
        add(split, BorderLayout.CENTER);

        JPanel notesPanel = panel(new BorderLayout(3, 3));
        notesPanel.add(label("Private notebook — never sent to other players"), BorderLayout.NORTH);
        limit(notes, CaseNotebook.MAX_NOTE_LENGTH);
        notesPanel.add(scroll(notes), BorderLayout.CENTER);
        JPanel footer = flow();
        footer.add(noteButton);
        footer.add(button("Export notebook", () -> {
            commitNotes();
            save.run();
        }));
        footer.add(button("Import notebook", load));
        footer.add(button("Reset notes", this::reset));
        footer.add(status);
        notesPanel.add(footer, BorderLayout.SOUTH);
        add(notesPanel, BorderLayout.SOUTH);
        onText(search, this::filter);
        onText(notes, () -> {
            if (!refreshing) {
                notesDirty = true;
                noteButton.setEnabled(true);
            }
        });
        categories.addActionListener(event -> filter());
        marks.addActionListener(event -> filter());
        refresh();
    }

    private JComboBox<EvidenceKey> choice(Kind kind) {
        return combo(view.catalogue().stream().filter(card -> card.kind() == kind)
                .toArray(EvidenceKey[]::new));
    }

    private JPanel refutationPanel() {
        JPanel panel = panel(new BorderLayout(5, 5));
        JPanel fields = panel(new GridLayout(0, 2, 4, 4));
        fields.add(label("Suspect")); fields.add(suspect);
        fields.add(label("Weapon")); fields.add(weapon);
        fields.add(label("Room")); fields.add(room);
        JPanel top = WorkbenchTheme.panel(new BorderLayout(4, 4));
        JTextArea explanation = area(3, false);
        explanation.setText("Record only an observed refutation. It rules out "
                + "the exact combination, not all three individual cards.");
        top.add(explanation, BorderLayout.NORTH);
        top.add(fields, BorderLayout.CENTER);
        top.add(button("Record refuted theory", () -> change(() -> notebook.refute(
                new CaseTheory((EvidenceKey) suspect.getSelectedItem(),
                        (EvidenceKey) weapon.getSelectedItem(),
                        (EvidenceKey) room.getSelectedItem())))), BorderLayout.SOUTH);
        panel.add(top, BorderLayout.NORTH);
        refutations.setBackground(INK);
        refutations.setForeground(TEXT);
        refutations.setFont(BODY);
        refutations.setSelectionBackground(SURFACE.brighter());
        refutations.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list,
                                                                    Object value, int index, boolean selected, boolean focus) {
                JLabel cell = (JLabel) super.getListCellRendererComponent(
                        list, value, index, selected, focus);
                if (value instanceof CaseTheory theory) cell.setText(theory.label());
                return cell;
            }
        });
        panel.add(scroll(refutations), BorderLayout.CENTER);
        panel.add(button("Remove selected refutation", () -> {
            CaseTheory theory = refutations.getSelectedValue();
            if (theory != null) change(() -> notebook.removeRefutation(theory));
        }), BorderLayout.SOUTH);
        return panel;
    }

    private JPanel candidatePanel() {
        JPanel panel = panel(new BorderLayout(5, 5));
        panel.add(muted("First 40 logically consistent triples"), BorderLayout.NORTH);
        panel.add(scroll(possible), BorderLayout.CENTER);
        panel.add(muted("Manual mistakes can eliminate the actual solution."), BorderLayout.SOUTH);
        return panel;
    }

    private void reset() {
        int result = JOptionPane.showConfirmDialog(this,
                "Clear your manual annotations? Public evidence remains excluded.",
                "Reset notebook", JOptionPane.YES_NO_OPTION);
        if (result != JOptionPane.YES_OPTION) return;
        notesDirty = false;
        change(notebook::reset);
    }

    private void mark(CaseNotebook.Mark mark) {
        EvidenceKey selected = selectedCard();
        if (selected == null) return;
        change(() -> notebook.mark(selected, mark));
    }

    private void change(Runnable mutation) {
        commitNotes();
        try {
            mutation.run();
            status.setForeground(MUTED);
            status.setText("Notebook updated.");
            refresh();
        } catch (IllegalArgumentException ex) {
            status.setForeground(WARNING);
            status.setText(ex.getMessage());
        }
    }

    void commitNotes() {
        if (!notesDirty) return;
        notebook.setNotes(notes.getText());
        notesDirty = false;
        noteButton.setEnabled(false);
        refreshButtons();
    }

    void imported(CaseNotebook.Snapshot snapshot) {
        notebook.importAnnotations(snapshot);
        notesDirty = false;
        refresh();
    }

    void refresh() {
        view = notebook.view();
        analysis = CandidateAnalysis.analyze(view, 40);
        refreshing = true;
        try {
            if (!notesDirty && !notes.getText().equals(view.annotations().notes()))
                notes.setText(view.annotations().notes());
            summary.setText(analysis.count() + " possible combinations · "
                    + view.publicCards().size() + " public cards");
            summary.setForeground(analysis.contradictory() ? WARNING : GOLD);
            rejected.clear();
            view.annotations().refuted().stream()
                    .sorted(Comparator.comparing(CaseTheory::label))
                    .forEach(rejected::addElement);
            StringBuilder output = new StringBuilder();
            if (analysis.contradictory()) {
                output.append("No consistent combinations.\n")
                        .append("Review the exclusions and refutation records.");
            } else {
                for (Kind kind : Kind.values()) {
                    analysis.forced(kind).ifPresent(card -> output.append(kind)
                            .append(": ").append(card.name())
                            .append(" is forced by your current annotations.\n"));
                }
                output.append("\n");
                analysis.examples().forEach(theory -> output.append(theory.label()).append('\n'));
                if (analysis.count() > analysis.examples().size())
                    output.append("… ").append(analysis.count() - analysis.examples().size())
                            .append(" additional combinations");
            }
            possible.setText(output.toString());
            possible.setCaretPosition(0);
            filter();
        } finally {
            refreshing = false;
        }
        noteButton.setEnabled(notesDirty);
        refreshButtons();
    }

    private EvidenceKey selectedCard() {
        int row = table.getSelectedRow();
        return row < 0 || row >= model.cards.size() ? null : model.cards.get(row);
    }

    private void filter() {
        EvidenceKey previous = selectedCard();
        String query = EvidenceKey.normalize(search.getText());
        int category = categories.getSelectedIndex();
        int mark = marks.getSelectedIndex();
        model.cards = view.catalogue().stream()
                .filter(key -> category == 0 || key.kind().ordinal() == category - 1)
                .filter(key -> mark == 0 || view.mark(key).ordinal() == mark - 1)
                .filter(key -> EvidenceKey.normalize(key.name()).contains(query))
                .toList();
        model.fireTableDataChanged();
        int row = previous == null ? -1 : model.cards.indexOf(previous);
        if (row >= 0) table.setRowSelectionInterval(row, row);
        else if (!model.cards.isEmpty()) table.setRowSelectionInterval(0, 0);
        refreshButtons();
    }

    private void refreshButtons() {
        EvidenceKey selected = selectedCard();
        boolean editable = selected != null && !view.publicCards().contains(selected);
        unknownButton.setEnabled(editable);
        suspectButton.setEnabled(editable);
        excludeButton.setEnabled(editable);
        undoButton.setEnabled(notebook.canUndo() || notesDirty);
        redoButton.setEnabled(notebook.canRedo() && !notesDirty);
    }

    private final class EvidenceTable extends AbstractTableModel {
        private List<EvidenceKey> cards = List.of();
        private final String[] headers = {"Type", "Card", "Mark", "Source", "Share"};
        @Override public int getRowCount() { return cards.size(); }
        @Override public int getColumnCount() { return headers.length; }
        @Override public String getColumnName(int column) { return headers[column]; }
        @Override public Object getValueAt(int row, int column) {
            EvidenceKey key = cards.get(row);
            return switch (column) {
                case 0 -> key.kind();
                case 1 -> key.name();
                case 2 -> view.mark(key);
                case 3 -> view.publicCards().contains(key) ? "Public"
                        : view.annotations().marks().containsKey(key) ? "Manual" : "Unrecorded";
                case 4 -> analysis.contradictory() ? "—"
                        : String.format(Locale.ROOT, "%.1f%%", analysis.share(key) * 100);
                default -> throw new IndexOutOfBoundsException(column);
            };
        }
    }
}
