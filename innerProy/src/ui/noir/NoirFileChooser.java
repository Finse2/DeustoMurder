package ui.noir;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.util.Locale;

public final class NoirFileChooser extends JFileChooser {

    private static final Font BODY_FONT =
            new Font("Georgia", Font.PLAIN, 13);

    private static final Font BUTTON_FONT =
            new Font("Georgia", Font.BOLD, 13);

    public NoirFileChooser() {

        super();

        initialize();
    }

    public NoirFileChooser(String directory) {

        super(directory);

        initialize();
    }

    private void initialize() {

        setBackground(NoirTheme.PANEL);

        setForeground(NoirTheme.TEXT);

        setFont(BODY_FONT);

        setPreferredSize(new Dimension(780, 500));

        setFileSelectionMode(JFileChooser.FILES_ONLY);

        setMultiSelectionEnabled(false);

        setAcceptAllFileFilterUsed(false);

        setFileFilter(new FileNameExtensionFilter(
                "CSV Investigation Records (*.csv)",
                "csv"
        ));

        styleComponent(this);
    }

    // STYLE WINDOW

    @Override
    protected JDialog createDialog(Component parent)
            throws HeadlessException {

        JDialog dialog = super.createDialog(parent);

        dialog.getContentPane().setBackground(
                NoirTheme.BACKGROUND
        );

        dialog.getRootPane().setBorder(
                BorderFactory.createLineBorder(
                        NoirTheme.GOLD,
                        1
                )
        );

        styleComponent(dialog.getContentPane());

        dialog.setMinimumSize(
                new Dimension(650, 420)
        );

        return dialog;
    }

    // STYLE COMPONENTS RECURSIVELY

    private void styleComponent(Component component) {

        component.setFont(BODY_FONT);

        component.setForeground(NoirTheme.TEXT);

        component.setBackground(NoirTheme.PANEL);

        if (component instanceof JButton button) {

            styleButton(button);

        } else if (component instanceof JTextField field) {

            styleTextField(field);

        } else if (component instanceof JList<?> list) {

            styleList(list);

        } else if (component instanceof JTable table) {

            styleTable(table);

        } else if (component instanceof JComboBox<?> combo) {

            styleComboBox(combo);

        } else if (component instanceof JScrollPane scroll) {

            styleScrollPane(scroll);

        } else if (component instanceof JToggleButton toggle) {

            toggle.setBackground(NoirTheme.SURFACE);

            toggle.setForeground(NoirTheme.GOLD);

            toggle.setFocusPainted(false);

        } else if (component instanceof JLabel label) {

            label.setForeground(NoirTheme.TEXT);
        }

        if (component instanceof Container container) {

            for (Component child : container.getComponents()) {

                styleComponent(child);
            }
        }
    }

    // BUTTONS

    private void styleButton(JButton button) {

        button.setFont(BUTTON_FONT);

        button.setForeground(NoirTheme.TEXT);

        button.setBackground(NoirTheme.SURFACE);

        button.setFocusPainted(false);

        button.setBorder(
                BorderFactory.createCompoundBorder(

                        BorderFactory.createLineBorder(
                                NoirTheme.BORDER
                        ),

                        BorderFactory.createEmptyBorder(
                                7, 12, 7, 12
                        )
                )
        );

        button.setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );

        button.setRolloverEnabled(true);
    }

    // TEXT FIELDS

    private void styleTextField(JTextField field) {

        field.setBackground(NoirTheme.BACKGROUND);

        field.setForeground(NoirTheme.TEXT);

        field.setCaretColor(NoirTheme.GOLD);

        field.setSelectionColor(
                NoirTheme.DARK_CRIMSON
        );

        field.setSelectedTextColor(
                NoirTheme.TEXT
        );

        field.setBorder(
                BorderFactory.createCompoundBorder(

                        BorderFactory.createLineBorder(
                                NoirTheme.BORDER
                        ),

                        BorderFactory.createEmptyBorder(
                                7, 10, 7, 10
                        )
                )
        );
    }

    // FILE LIST

    private void styleList(JList<?> list) {

        list.setBackground(NoirTheme.BACKGROUND);

        list.setForeground(NoirTheme.TEXT);

        list.setSelectionBackground(
                NoirTheme.DARK_CRIMSON
        );

        list.setSelectionForeground(
                NoirTheme.TEXT
        );

        list.setFixedCellHeight(30);
    }

    // DETAILS TABLE

    private void styleTable(JTable table) {

        table.setBackground(NoirTheme.BACKGROUND);

        table.setForeground(NoirTheme.TEXT);

        table.setSelectionBackground(
                NoirTheme.DARK_CRIMSON
        );

        table.setSelectionForeground(
                NoirTheme.TEXT
        );

        table.setGridColor(
                NoirTheme.INNER_BORDER
        );

        table.setRowHeight(30);

        table.setShowGrid(false);

        if (table.getTableHeader() != null) {

            table.getTableHeader().setBackground(
                    NoirTheme.SURFACE
            );

            table.getTableHeader().setForeground(
                    NoirTheme.GOLD
            );

            table.getTableHeader().setFont(
                    BUTTON_FONT
            );
        }
    }

    // COMBO BOXES

    private void styleComboBox(JComboBox<?> combo) {

        combo.setBackground(NoirTheme.BACKGROUND);

        combo.setForeground(NoirTheme.TEXT);

        combo.setFont(BODY_FONT);

        combo.setBorder(
                BorderFactory.createLineBorder(
                        NoirTheme.BORDER
                )
        );
    }

    // SCROLL PANES

    private void styleScrollPane(JScrollPane scroll) {

        scroll.setBorder(
                BorderFactory.createLineBorder(
                        NoirTheme.INNER_BORDER
                )
        );

        scroll.getViewport().setBackground(
                NoirTheme.BACKGROUND
        );

        scroll.getVerticalScrollBar().setUI(
                new NoirScrollBarUI()
        );

        scroll.getHorizontalScrollBar().setUI(
                new NoirScrollBarUI()
        );

        scroll.getVerticalScrollBar().setPreferredSize(
                new Dimension(10, 10)
        );

        scroll.getHorizontalScrollBar().setPreferredSize(
                new Dimension(10, 10)
        );
    }

    // VALIDATE SELECTED FILE

    @Override
    public void approveSelection() {

        File file = getSelectedFile();

        if (file == null) {
            return;
        }

        if (getDialogType() == SAVE_DIALOG) {

            if (!file.getName()
                    .toLowerCase(Locale.ROOT)
                    .endsWith(".csv")) {

                file = new File(
                        file.getParentFile(),
                        file.getName() + ".csv"
                );

                setSelectedFile(file);
            }

            // PREVENT ACCIDENTAL OVERWRITING

            if (file.exists()) {

                boolean overwrite =
                        NoirConfirmDialog.showConfirm(

                                this,

                                "REPLACE FILE",

                                "This file already exists. "
                                        + "Do you want to replace it?",

                                "Replace",

                                "Cancel"
                        );

                if (!overwrite) {
                    return;
                }
            }

        } else if (getDialogType() == OPEN_DIALOG) {

            if (!file.isFile()
                    || !file.getName()
                    .toLowerCase(Locale.ROOT)
                    .endsWith(".csv")) {

                Toolkit.getDefaultToolkit().beep();

                return;
            }
        }

        super.approveSelection();
    }
}