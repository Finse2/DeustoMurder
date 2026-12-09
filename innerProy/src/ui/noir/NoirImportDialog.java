
package ui.noir;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;

/**
 * Represents the noir import dialog.
 * Extends <code>NoirDialog</code>.
 */
public final class NoirImportDialog extends NoirDialog {

    /**
     * Enumerates the supported import result.
     */
    public enum ImportResult {

        /** Enumeration value for append. */
        APPEND,
        /** Enumeration value for replace. */
        REPLACE,
        /** Enumeration value for cancel. */
        CANCEL
    }

    /** Result stored as <code>ImportResult</code>. */
    private ImportResult result = ImportResult.CANCEL;

    /**
     * Creates a new <code>NoirImportDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     */
    public NoirImportDialog(Window owner) {

        super(
                owner,
                "IMPORT RECORDS",
                "Confidential investigation archive",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        setBody(createBody());

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        setSize(510, 350);

        setMinimumSize(new Dimension(490, 330));

        setResizable(false);

        installKeyboardActions();

        setLocationRelativeTo(owner);
    }

    // MAIN BODY

    /**
     * Creates the body.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createBody() {

        JPanel body = new JPanel(
                new BorderLayout(0, 15)
        );

        body.setBackground(NoirTheme.PANEL);

        body.setBorder(
                BorderFactory.createEmptyBorder(
                        18, 18, 18, 18
                )
        );

        JLabel description = new JLabel(
                "<html>How would you like to import "
                        + "the investigation records?</html>"
        );

        description.setFont(
                new Font("Georgia", Font.PLAIN, 14)
        );

        description.setForeground(NoirTheme.TEXT);

        body.add(description, BorderLayout.NORTH);

        // OPTIONS

        JPanel options = new JPanel(
                new GridLayout(2, 1, 0, 10)
        );

        options.setOpaque(false);

        options.add(createOption(
                "Append Records",
                "Keep the current history and add new events.",
                NoirTheme.SURFACE,
                NoirTheme.GOLD,
                ImportResult.APPEND
        ));

        options.add(createOption(
                "Replace Records",
                "Remove the current history and load new records.",
                NoirTheme.DARK_CRIMSON,
                NoirTheme.DANGER,
                ImportResult.REPLACE
        ));

        body.add(options, BorderLayout.CENTER);

        body.add(createFooter(), BorderLayout.SOUTH);

        return body;
    }

    // IMPORT OPTIONS

    /**
     * Creates the option.
     *
     * @param title title (<code>String</code>)
     * @param description description (<code>String</code>)
     * @param background background (<code>Color</code>)
     * @param accent accent (<code>Color</code>)
     * @param option option (<code>ImportResult</code>)
     * @return the resulting <code>JButton</code> value
     */
    private JButton createOption(
            String title,
            String description,
            Color background,
            Color accent,
            ImportResult option
    ) {

        JButton button = new JButton(title) {

            @Override
            protected void paintComponent(Graphics graphics) {

                Graphics2D g2 =
                        (Graphics2D) graphics.create();

                try {

                    g2.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON
                    );

                    g2.setRenderingHint(
                            RenderingHints.KEY_TEXT_ANTIALIASING,
                            RenderingHints.VALUE_TEXT_ANTIALIAS_ON
                    );

                    int width = getWidth() - 3;
                    int height = getHeight() - 3;

                    // BACKGROUND

                    Color color;

                    if (getModel().isPressed()) {

                        color = background.darker();

                    } else if (getModel().isRollover()) {

                        color = background.brighter();

                    } else {

                        color = background;
                    }

                    g2.setColor(color);

                    g2.fillRoundRect(
                            1, 1,
                            width, height,
                            12, 12
                    );

                    // BORDER

                    g2.setColor(accent);

                    g2.setStroke(
                            new BasicStroke(
                                    isFocusOwner() ? 2f : 1f
                            )
                    );

                    g2.drawRoundRect(
                            1, 1,
                            width, height,
                            12, 12
                    );

                    // ACCENT STRIPE

                    g2.fillRoundRect(
                            7, 9,
                            3,
                            Math.max(0, getHeight() - 18),
                            3, 3
                    );

                    // TEXT POSITION

                    int centerY = getHeight() / 2;

                    // TITLE

                    g2.setFont(
                            new Font("Georgia", Font.BOLD, 15)
                    );

                    g2.setColor(NoirTheme.TEXT);

                    g2.drawString(
                            title,
                            23,
                            centerY - 5
                    );

                    // DESCRIPTION

                    g2.setFont(
                            new Font("Georgia", Font.PLAIN, 11)
                    );

                    g2.setColor(NoirTheme.SECONDARY_TEXT);

                    g2.drawString(
                            description,
                            23,
                            centerY + 13
                    );

                } finally {

                    g2.dispose();
                }
            }
        };

        button.setToolTipText(description);

        button.getAccessibleContext()
                .setAccessibleName(title);

        button.getAccessibleContext()
                .setAccessibleDescription(description);

        button.setOpaque(false);

        button.setContentAreaFilled(false);

        button.setBorderPainted(false);

        button.setFocusPainted(false);

        button.setFocusable(true);

        button.setRolloverEnabled(true);

        button.setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );

        button.setPreferredSize(
                new Dimension(400, 65)
        );

        button.addFocusListener(
                new java.awt.event.FocusAdapter() {

                    @Override
                    public void focusGained(
                            java.awt.event.FocusEvent event
                    ) {

                        button.repaint();
                    }

                    @Override
                    public void focusLost(
                            java.awt.event.FocusEvent event
                    ) {

                        button.repaint();
                    }
                }
        );

        button.addActionListener(
                event -> finish(option)
        );

        return button;
    }

    // FOOTER

    /**
     * Creates the footer.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createFooter() {

        JPanel footer = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 0, 0)
        );

        footer.setOpaque(false);

        JButton cancel = new JButton("Cancel");

        cancel.setFont(
                new Font("Georgia", Font.BOLD, 13)
        );

        cancel.setForeground(NoirTheme.TEXT);

        cancel.setBackground(NoirTheme.SURFACE);

        cancel.setFocusPainted(true);

        cancel.setRolloverEnabled(true);

        cancel.setBorder(
                BorderFactory.createCompoundBorder(

                        BorderFactory.createLineBorder(
                                NoirTheme.BORDER
                        ),

                        BorderFactory.createEmptyBorder(
                                8, 18, 8, 18
                        )
                )
        );

        cancel.setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );

        cancel.addActionListener(
                event -> finish(ImportResult.CANCEL)
        );

        footer.add(cancel);

        return footer;
    }

    // KEYBOARD ACTIONS

    /**
     * Performs the install keyboard actions operation.
     */
    private void installKeyboardActions() {

        JRootPane rootPane = getRootPane();

        rootPane.getInputMap(
                JComponent.WHEN_IN_FOCUSED_WINDOW
        ).put(
                KeyStroke.getKeyStroke(
                        KeyEvent.VK_ESCAPE, 0
                ),
                "cancelImport"
        );

        rootPane.getActionMap().put(
                "cancelImport",

                new AbstractAction() {

                    @Override
                    public void actionPerformed(
                            java.awt.event.ActionEvent event
                    ) {

                        finish(ImportResult.CANCEL);
                    }
                }
        );
    }

    // FINISH DIALOG

    /**
     * Finishes the value or state handled by this method.
     *
     * @param option option (<code>ImportResult</code>)
     */
    private void finish(ImportResult option) {

        result = option;

        dispose();
    }

    // RESULT

    /**
     * Returns the result.
     * Reads <code>result</code>.
     *
     * @return the result
     */
    public ImportResult getResult() {

        return result;
    }

    // PUBLIC DIALOG METHOD

    /**
     * Shows the import dialog.
     *
     * @param parent parent (<code>Component</code>)
     * @return the resulting <code>ImportResult</code> value
     */
    public static ImportResult showImportDialog(
            Component parent
    ) {

        Window owner;

        if (parent instanceof Window window) {

            owner = window;

        } else if (parent != null) {

            owner = SwingUtilities.getWindowAncestor(parent);

        } else {

            owner = null;
        }

        NoirImportDialog dialog =
                new NoirImportDialog(owner);

        dialog.setVisible(true);

        return dialog.getResult();
    }
}
