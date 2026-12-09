// En esta clase ha colaborado ChatGPT.
package ui.investigation;

import game.history.GameEvent;
import game.investigation.*;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import static ui.investigation.WorkbenchTheme.*;

/**
 * An event-level replay, intentionally separate from live game controls.
 * Playing, seeking and filtering never change the authoritative history.
 */
final class TimelinePanel extends JPanel {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter
            .ofPattern("HH:mm:ss", Locale.ROOT).withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter FULL_CLOCK = DateTimeFormatter
            .ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT).withZone(ZoneId.systemDefault());
    private final ReplayCursor cursor = new ReplayCursor();
    private final JTextField search = field(16);
    private final JComboBox<String> players = combo(new String[]{"All players"});
    private final JComboBox<String> types;
    private final EventTable model = new EventTable();
    private final JTable table = new JTable(model);
    private final JTextArea detail = area(5, false);
    private final JLabel count = muted("0 events");
    private final JLabel position = label("—");
    private final JSlider slider = new JSlider(0, 0, 0);
    private final JButton play;
    private final JButton back;
    private final JButton next;
    private final Timer timer = new Timer(800, event -> advance());
    private final Consumer<List<TimelineEvent>> export;
    private MatchTimeline timeline;
    private boolean changing;

    TimelinePanel(Consumer<List<TimelineEvent>> export) {
        super(new BorderLayout(8, 8));
        this.export = Objects.requireNonNull(export);
        timeline = new MatchTimeline(List.of());
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        setBackground(PANEL);
        List<String> options = new ArrayList<>();
        options.add("All events");
        for (GameEvent.Type type : GameEvent.Type.values()) options.add(eventLabel(type));
        types = combo(options.toArray(String[]::new));
        JPanel toolbar = flow();
        toolbar.add(label("Search")); toolbar.add(search);
        toolbar.add(players); toolbar.add(types);
        toolbar.add(button("Export visible CSV", () -> this.export.accept(List.copyOf(model.events))));
        toolbar.add(count);
        add(toolbar, BorderLayout.NORTH);

        table(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(45);
        table.getColumnModel().getColumn(1).setPreferredWidth(80);
        table.getColumnModel().getColumn(2).setPreferredWidth(155);
        table.getColumnModel().getColumn(3).setPreferredWidth(110);
        table.getColumnModel().getColumn(4).setPreferredWidth(330);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (event.getValueIsAdjusting() || changing) return;
            int row = table.getSelectedRow();
            if (row >= 0 && cursor.seek(row)) showPosition(false);
        });

        JPanel reading = panel(new BorderLayout(4, 4));
        reading.add(heading("Selected event"), BorderLayout.NORTH);
        reading.add(scroll(detail), BorderLayout.CENTER);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, scroll(table), reading);
        split.setResizeWeight(.72);
        split.setBorder(null);
        split.setBackground(EDGE);
        add(split, BorderLayout.CENTER);

        play = button("Play", this::togglePlayback);
        back = button("Previous", () -> step(false));
        next = button("Next", () -> step(true));
        JComboBox<String> speed = combo(new String[]{"0.5x", "1x", "2x", "4x"});
        speed.setSelectedIndex(1);
        speed.addActionListener(event -> {
            int delay = switch (speed.getSelectedIndex()) {
                case 0 -> 1600;
                case 2 -> 400;
                case 3 -> 200;
                default -> 800;
            };
            timer.setDelay(delay);
            timer.setInitialDelay(delay);
        });
        timer.setCoalesce(true);
        slider.setBackground(PANEL);
        slider.setForeground(GOLD);
        slider.addChangeListener(event -> {
            if (!changing && cursor.seek(slider.getValue())) showPosition(true);
        });
        JPanel controls = panel(new BorderLayout(4, 4));
        JPanel row = flow();
        row.add(back); row.add(play); row.add(next);
        row.add(label("Speed")); row.add(speed);
        row.add(position);
        controls.add(row, BorderLayout.NORTH);
        controls.add(slider, BorderLayout.CENTER);
        controls.add(muted("Replay of recorded events only. Live gameplay continues independently."),
                BorderLayout.SOUTH);
        add(controls, BorderLayout.SOUTH);

        onText(search, this::filter);
        players.addActionListener(event -> filter());
        types.addActionListener(event -> filter());
        filter();
    }

    private static String eventLabel(GameEvent.Type type) {
        String value = type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    void setTimeline(MatchTimeline timeline) {
        this.timeline = Objects.requireNonNull(timeline);
        String previous = players.getSelectedIndex() > 0
                ? (String) players.getSelectedItem() : null;
        List<String> names = new ArrayList<>();
        names.add("All players");
        names.addAll(timeline.players());
        changing = true;
        try {
            players.setModel(new DefaultComboBoxModel<>(names.toArray(String[]::new)));
            if (previous != null && names.subList(1, names.size()).contains(previous))
                players.setSelectedItem(previous);
        } finally {
            changing = false;
        }
        filter();
    }

    private void filter() {
        if (changing) return;
        int typeIndex = types.getSelectedIndex();
        GameEvent.Type type = typeIndex <= 0 ? null : GameEvent.Type.values()[typeIndex - 1];
        String player = players.getSelectedIndex() <= 0 ? null : (String) players.getSelectedItem();
        MatchTimeline.Filter filter = new MatchTimeline.Filter(search.getText(),
                type, player, 1, Integer.MAX_VALUE);
        List<TimelineEvent> events = timeline.filter(filter);
        cursor.replace(events);
        changing = true;
        try {
            model.events = events;
            model.fireTableDataChanged();
            slider.setMaximum(Math.max(0, cursor.size() - 1));
            slider.setEnabled(cursor.size() > 1);
            count.setText(events.size() + " / " + timeline.events().size() + " events");
        } finally {
            changing = false;
        }
        showPosition(true);
        if (cursor.atEnd()) stopPlayback();
    }

    private void showPosition(boolean selectRow) {
        changing = true;
        try {
            if (cursor.current().isEmpty()) {
                detail.setText("No matching events.");
                position.setText("—");
                slider.setValue(0);
                table.clearSelection();
            } else {
                TimelineEvent event = cursor.current().orElseThrow();
                position.setText((cursor.index() + 1) + " / " + cursor.size());
                slider.setValue(cursor.index());
                detail.setText("EVENT #" + event.sequence() + "  ·  "
                        + FULL_CLOCK.format(event.timestamp()) + "\n"
                        + eventLabel(event.type()).toUpperCase(Locale.ROOT)
                        + "  ·  " + event.displayPlayer() + "\n\n"
                        + event.description());
                detail.setCaretPosition(0);
                if (selectRow) {
                    table.setRowSelectionInterval(cursor.index(), cursor.index());
                    table.scrollRectToVisible(table.getCellRect(cursor.index(), 0, true));
                }
            }
        } finally {
            changing = false;
        }
        back.setEnabled(cursor.index() > 0);
        next.setEnabled(!cursor.atEnd());
        play.setEnabled(cursor.size() > 1);
    }

    private void step(boolean forward) {
        stopPlayback();
        if (forward ? cursor.next() : cursor.previous()) showPosition(true);
    }

    private void togglePlayback() {
        if (timer.isRunning()) {
            stopPlayback();
            return;
        }
        if (cursor.size() < 2) return;
        if (cursor.atEnd()) {
            cursor.seek(0);
            showPosition(true);
        }
        play.setText("Pause");
        timer.start();
    }

    private void advance() {
        if (!isShowing() || !cursor.next()) {
            stopPlayback();
            return;
        }
        showPosition(true);
        if (cursor.atEnd()) stopPlayback();
    }

    void stopPlayback() {
        timer.stop();
        play.setText("Play");
    }

    @Override public void removeNotify() {
        stopPlayback();
        super.removeNotify();
    }

    private static final class EventTable extends AbstractTableModel {
        private List<TimelineEvent> events = List.of();
        private final String[] headers = {"#", "Time", "Event", "Player", "Description"};
        @Override public int getRowCount() { return events.size(); }
        @Override public int getColumnCount() { return headers.length; }
        @Override public String getColumnName(int column) { return headers[column]; }
        @Override public Object getValueAt(int row, int column) {
            TimelineEvent event = events.get(row);
            return switch (column) {
                case 0 -> event.sequence();
                case 1 -> CLOCK.format(event.timestamp());
                case 2 -> eventLabel(event.type());
                case 3 -> event.displayPlayer();
                case 4 -> event.description();
                default -> throw new IndexOutOfBoundsException(column);
            };
        }
    }
}
