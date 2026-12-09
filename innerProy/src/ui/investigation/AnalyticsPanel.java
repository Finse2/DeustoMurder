// En esta clase ha colaborado ChatGPT.
package ui.investigation;

import game.history.GameEvent;
import game.investigation.*;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import static ui.investigation.WorkbenchTheme.*;

/** Local analytics calculated from the same history as the event replay. */
final class AnalyticsPanel extends JPanel {
    private final JLabel events = heading("0");
    private final JLabel duration = heading("00:00:00");
    private final JLabel suggestions = heading("0");
    private final JLabel verdicts = heading("0");
    private final ActivityChart chart = new ActivityChart();
    private final PlayerTable model = new PlayerTable();
    private MatchAnalytics.Report report = MatchAnalytics.analyze(new MatchTimeline(List.of()), 20);

    AnalyticsPanel(Consumer<MatchAnalytics.Report> export) {
        super(new BorderLayout(8, 8));
        setBackground(PANEL);
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel metrics = panel(new GridLayout(1, 4, 8, 0));
        metrics.add(metric("Recorded events", events));
        metrics.add(metric("Observed time", duration));
        metrics.add(metric("Suggestions", suggestions));
        metrics.add(metric("Resolved accusations", verdicts));
        add(metrics, BorderLayout.NORTH);

        JTable table = new JTable(model);
        table(table);
        table.setAutoCreateRowSorter(true);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, chart, scroll(table));
        split.setResizeWeight(.55);
        split.setBackground(EDGE);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);

        JPanel footer = flow();
        footer.add(button("Export player statistics", () -> export.accept(report)));
        footer.add(muted("Counts reflect recorded events, not career statistics."));
        add(footer, BorderLayout.SOUTH);
    }

    private static JPanel metric(String caption, JLabel value) {
        JPanel panel = panel(new BorderLayout(3, 3));
        panel.setBackground(SURFACE);
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(EDGE),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        panel.add(muted(caption), BorderLayout.NORTH);
        panel.add(value, BorderLayout.CENTER);
        return panel;
    }

    void setTimeline(MatchTimeline timeline) {
        report = MatchAnalytics.analyze(timeline, 20);
        events.setText(Integer.toString(report.events()));
        duration.setText(WorkbenchTheme.duration(report.observedDuration()));
        suggestions.setText(Long.toString(report.count(GameEvent.Type.SUGGESTION_MADE)));
        verdicts.setText(Long.toString(report.count(GameEvent.Type.ACCUSATION_CORRECT)
                + report.count(GameEvent.Type.ACCUSATION_INCORRECT)));
        chart.setBins(report.activity());
        model.rows = report.players();
        model.fireTableDataChanged();
    }

    private static final class PlayerTable extends AbstractTableModel {
        private List<MatchAnalytics.PlayerReport> rows = List.of();
        private final String[] headers = {"Player", "Events", "Turns", "Moves",
                "Suggestions", "Refutations", "Correct", "Incorrect", "Accuracy"};
        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return headers.length; }
        @Override public String getColumnName(int column) { return headers[column]; }
        @Override public Class<?> getColumnClass(int column) {
            return column >= 1 && column <= 7 ? Integer.class : String.class;
        }
        @Override public Object getValueAt(int row, int column) {
            MatchAnalytics.PlayerReport player = rows.get(row);
            return switch (column) {
                case 0 -> player.player();
                case 1 -> player.events();
                case 2 -> player.turns();
                case 3 -> player.moves();
                case 4 -> player.suggestions();
                case 5 -> player.refutations();
                case 6 -> player.correct();
                case 7 -> player.incorrect();
                case 8 -> player.accusationAccuracy().isPresent()
                        ? String.format(Locale.ROOT, "%.0f%%", player.accusationAccuracy().getAsDouble() * 100)
                        : "—";
                default -> throw new IndexOutOfBoundsException(column);
            };
        }
    }
}
