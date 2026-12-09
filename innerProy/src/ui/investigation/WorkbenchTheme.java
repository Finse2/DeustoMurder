// En esta clase ha colaborado ChatGPT.
package ui.investigation;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.text.*;
import java.awt.*;
import java.util.Objects;

/** Presentation helpers shared by the independent investigation tabs. */
final class WorkbenchTheme {
    static final Color INK = new Color(23, 18, 22);
    static final Color PANEL = new Color(34, 26, 30);
    static final Color SURFACE = new Color(48, 36, 40);
    static final Color EDGE = new Color(111, 83, 63);
    static final Color GOLD = new Color(211, 176, 115);
    static final Color TEXT = new Color(240, 224, 199);
    static final Color MUTED = new Color(176, 159, 146);
    static final Color WARNING = new Color(232, 161, 143);
    static final Color GREEN = new Color(127, 177, 152);
    static final Font BODY = new Font("SansSerif", Font.PLAIN, 13);
    static final Font TITLE = new Font("Georgia", Font.BOLD, 18);
    private WorkbenchTheme() {}

    static JPanel panel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(PANEL);
        return panel;
    }

    static JPanel flow() {
        return panel(new FlowLayout(FlowLayout.LEFT, 8, 5));
    }

    static JLabel label(String content) {
        JLabel label = new JLabel(content);
        label.putClientProperty("html.disable", Boolean.TRUE);
        label.setForeground(TEXT);
        label.setFont(BODY);
        return label;
    }

    static JLabel heading(String content) {
        JLabel label = label(content);
        label.setForeground(GOLD);
        label.setFont(TITLE);
        return label;
    }

    static JLabel muted(String content) {
        JLabel label = label(content);
        label.setForeground(MUTED);
        return label;
    }

    static JButton button(String name, Runnable callback) {
        JButton button = new JButton(name);
        button.setFont(BODY.deriveFont(Font.BOLD));
        button.setForeground(TEXT);
        button.setBackground(SURFACE);
        button.setFocusPainted(true);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(EDGE),
                new EmptyBorder(7, 11, 7, 11)));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(event -> callback.run());
        return button;
    }

    static JTextField field(int columns) {
        JTextField text = new JTextField(columns);
        text.setFont(BODY);
        text.setForeground(TEXT);
        text.setCaretColor(GOLD);
        text.setBackground(INK);
        text.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(EDGE),
                new EmptyBorder(5, 6, 5, 6)));
        return text;
    }

    static JTextArea area(int rows, boolean editable) {
        JTextArea text = new JTextArea(rows, 20);
        text.setEditable(editable);
        text.setFont(BODY);
        text.setForeground(TEXT);
        text.setCaretColor(GOLD);
        text.setBackground(INK);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setBorder(new EmptyBorder(7, 7, 7, 7));
        return text;
    }

    static <T> JComboBox<T> combo(T[] values) {
        JComboBox<T> result = new JComboBox<>(values);
        result.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list,
                                                                    Object value, int index, boolean selected, boolean focus) {
                JLabel cell = (JLabel) super.getListCellRendererComponent(
                        list, value, index, selected, focus);
                cell.putClientProperty("html.disable", Boolean.TRUE);
                cell.setText(Objects.toString(value, ""));
                return cell;
            }
        });
        result.setFont(BODY);
        result.setBackground(SURFACE);
        result.setForeground(TEXT);
        return result;
    }

    static JScrollPane scroll(Component component) {
        JScrollPane pane = new JScrollPane(component);
        pane.getViewport().setBackground(INK);
        pane.setBorder(BorderFactory.createLineBorder(EDGE));
        return pane;
    }

    static void table(JTable table) {
        table.setBackground(INK);
        table.setForeground(TEXT);
        table.setFont(BODY);
        table.setSelectionBackground(new Color(91, 48, 59));
        table.setSelectionForeground(TEXT);
        table.setGridColor(EDGE.darker());
        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setBackground(SURFACE);
        table.getTableHeader().setForeground(GOLD);
        table.getTableHeader().setFont(BODY.deriveFont(Font.BOLD));
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override protected void setValue(Object value) {
                putClientProperty("html.disable", Boolean.TRUE);
                super.setValue(value);
            }
        };
        renderer.setBorder(new EmptyBorder(0, 5, 0, 5));
        table.setDefaultRenderer(Object.class, renderer);
    }

    static void onText(JTextComponent component, Runnable operation) {
        Objects.requireNonNull(operation);
        component.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { operation.run(); }
            @Override public void removeUpdate(DocumentEvent e) { operation.run(); }
            @Override public void changedUpdate(DocumentEvent e) { operation.run(); }
        });
    }

    static void limit(JTextComponent component, int maxLength) {
        ((AbstractDocument) component.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override public void insertString(FilterBypass bypass, int offset,
                                               String string, AttributeSet attributes)
                    throws BadLocationException {
                replace(bypass, offset, 0, string, attributes);
            }

            @Override public void replace(FilterBypass bypass, int offset, int length,
                                          String text, AttributeSet attributes)
                    throws BadLocationException {
                String value = Objects.requireNonNullElse(text, "");
                int free = maxLength - (bypass.getDocument().getLength() - length);
                if (free < 0) return;
                if (value.length() > free) value = value.substring(0, free);
                bypass.replace(offset, length, value, attributes);
            }
        });
    }

    static String duration(java.time.Duration time) {
        long seconds = Math.max(0, time.toSeconds());
        return String.format(java.util.Locale.ROOT, "%02d:%02d:%02d",
                seconds / 3600, seconds / 60 % 60, seconds % 60);
    }

    static void requireEdt() {
        if (!SwingUtilities.isEventDispatchThread())
            throw new IllegalStateException("Swing workbench requires the EDT");
    }
}
