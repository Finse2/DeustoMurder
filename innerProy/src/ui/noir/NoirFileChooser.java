package ui.noir;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.util.Locale;

/**
 * Represents the noir file chooser.
 * Extends <code>JFileChooser</code>.
 */
public final class NoirFileChooser extends JFileChooser {
    /** Body font stored as <code>Font</code>. */
    private static final Font BODY_FONT = new Font("Georgia", Font.PLAIN, 13);
    /** Button font stored as <code>Font</code>. */
    private static final Font BUTTON_FONT = new Font("Georgia", Font.BOLD, 13);
    /** Images stored as <code>boolean</code>. */
    private final boolean images;

    /**
     * Creates a new <code>NoirFileChooser</code>.
     */
    public NoirFileChooser() { this(false); }
    /**
     * Creates a new <code>NoirFileChooser</code>.
     *
     * @param directory directory (<code>String</code>)
     */
    public NoirFileChooser(String directory) { super(directory); images = false; initialize(); }
    /**
     * Creates a new <code>NoirFileChooser</code>.
     *
     * @param images images (<code>boolean</code>)
     */
    public NoirFileChooser(boolean images) { super(); this.images = images; initialize(); }

    /**
     * Initializes the value or state handled by this method.
     */
    private void initialize() {
        setPreferredSize(new Dimension(780, 500));
        setFileSelectionMode(FILES_ONLY);
        setMultiSelectionEnabled(false);
        setAcceptAllFileFilterUsed(false);
        setFileFilter(images ? new FileNameExtensionFilter("Images (*.png, *.jpg, *.jpeg)", "png", "jpg", "jpeg")
                : new FileNameExtensionFilter("CSV Investigation Records (*.csv)", "csv"));
        styleComponent(this);
    }

    /**
     * Creates the dialog.
     *
     * @param parent parent (<code>Component</code>)
     * @return the resulting <code>JDialog</code> value
     * @throws HeadlessException if the operation reports this exception
     */
    @Override protected JDialog createDialog(Component parent) throws HeadlessException {
        if (!images) {
            JDialog dialog = super.createDialog(parent);
            dialog.getContentPane().setBackground(NoirTheme.BACKGROUND);
            dialog.getRootPane().setBorder(BorderFactory.createLineBorder(NoirTheme.GOLD));
            styleComponent(dialog.getContentPane());
            dialog.setMinimumSize(new Dimension(650, 420));
            return dialog;
        }
        Window owner = parent instanceof Window w ? w : parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        String title = getDialogTitle();
        if (title == null || title.isBlank()) title = images ? "SELECT PROFILE PICTURE" : "INVESTIGATION RECORDS";
        NoirDialog dialog = new NoirDialog(owner, title, images ? "Choose your investigator portrait" : "Select an investigation file", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        dialog.setBody(this);
        styleComponent(this);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        return dialog;
    }

    /**
     * Performs the style component operation.
     *
     * @param component component (<code>Component</code>)
     */
    private void styleComponent(Component component) {
        component.setFont(BODY_FONT);
        component.setForeground(NoirTheme.TEXT);
        component.setBackground(NoirTheme.PANEL);
        if (component instanceof JButton b) {
            b.setFont(BUTTON_FONT);
            b.setBackground(NoirTheme.SURFACE);
            b.setFocusPainted(false);
            b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(NoirTheme.BORDER),
                    BorderFactory.createEmptyBorder(7, 12, 7, 12)));
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.setRolloverEnabled(true);
        } else if (component instanceof JTextField field) {
            field.setBackground(NoirTheme.BACKGROUND);
            field.setCaretColor(NoirTheme.GOLD);
            field.setSelectionColor(NoirTheme.DARK_CRIMSON);
            field.setSelectedTextColor(NoirTheme.TEXT);
            field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(NoirTheme.BORDER),
                    BorderFactory.createEmptyBorder(7, 10, 7, 10)));
        } else if (component instanceof JList<?> list) {
            list.setBackground(NoirTheme.BACKGROUND);
            list.setSelectionBackground(NoirTheme.DARK_CRIMSON);
            list.setSelectionForeground(NoirTheme.TEXT);
            list.setFixedCellHeight(30);
        } else if (component instanceof JTable table) {
            table.setBackground(NoirTheme.BACKGROUND);
            table.setSelectionBackground(NoirTheme.DARK_CRIMSON);
            table.setSelectionForeground(NoirTheme.TEXT);
            table.setGridColor(NoirTheme.INNER_BORDER);
            table.setRowHeight(30);
            table.setShowGrid(false);
            if (table.getTableHeader() != null) {
                table.getTableHeader().setBackground(NoirTheme.SURFACE);
                table.getTableHeader().setForeground(NoirTheme.GOLD);
                table.getTableHeader().setFont(BUTTON_FONT);
            }
        } else if (component instanceof JComboBox<?> combo) {
            combo.setBackground(NoirTheme.BACKGROUND);
            combo.setBorder(BorderFactory.createLineBorder(NoirTheme.BORDER));
        } else if (component instanceof JScrollPane scroll) {
            scroll.setBorder(BorderFactory.createLineBorder(NoirTheme.INNER_BORDER));
            scroll.getViewport().setBackground(NoirTheme.BACKGROUND);
            scroll.getVerticalScrollBar().setUI(new NoirScrollBarUI());
            scroll.getHorizontalScrollBar().setUI(new NoirScrollBarUI());
            scroll.getVerticalScrollBar().setPreferredSize(new Dimension(10, 10));
            scroll.getHorizontalScrollBar().setPreferredSize(new Dimension(10, 10));
        } else if (component instanceof JToggleButton toggle) {
            toggle.setBackground(NoirTheme.SURFACE);
            toggle.setForeground(NoirTheme.GOLD);
            toggle.setFocusPainted(false);
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) styleComponent(child);
        }
    }

    /**
     * Performs the approve selection operation.
     */
    @Override public void approveSelection() {
        File file = getSelectedFile();
        if (file == null) return;
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (images) {
            if (!file.isFile() || !(name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg"))) {
                Toolkit.getDefaultToolkit().beep();
                return;
            }
        } else if (getDialogType() == SAVE_DIALOG) {
            if (!name.endsWith(".csv")) {
                file = new File(file.getParentFile(), file.getName() + ".csv");
                setSelectedFile(file);
            }
            if (file.exists() && !NoirConfirmDialog.showConfirm(this, "REPLACE FILE",
                    "This file already exists. Do you want to replace it?", "Replace", "Cancel")) return;
        } else if (getDialogType() == OPEN_DIALOG && (!file.isFile() || !name.endsWith(".csv"))) {
            Toolkit.getDefaultToolkit().beep();
            return;
        }
        super.approveSelection();
    }
}
