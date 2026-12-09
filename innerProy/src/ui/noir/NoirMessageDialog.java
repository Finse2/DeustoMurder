
package ui.noir;

import javax.swing.*;
import java.awt.*;

/**
 * Represents the noir message dialog.
 * Extends <code>NoirDialog</code>.
 */
public final class NoirMessageDialog extends NoirDialog {

    /**
     * Enumerates the supported type.
     */
    public enum Type {

        /** Enumeration value for success. */
        SUCCESS,
        /** Enumeration value for error. */
        ERROR,
        /** Enumeration value for warning. */
        WARNING,
        /** Enumeration value for info. */
        INFO
    }

    /** Type stored as <code>Type</code>. */
    private final Type type;

    /** Message stored as <code>String</code>. */
    private final String message;

    /**
     * Creates a new <code>NoirMessageDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     * @param title title (<code>String</code>)
     * @param message message (<code>String</code>)
     * @param type type (<code>Type</code>)
     */
    public NoirMessageDialog(

            Window owner,

            String title,

            String message,

            Type type

    ) {

        super(
                owner,
                title,
                "DeustoMurder notification",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        this.message = message == null ? "" : message;

        this.type = type;

        setBody(createBody());

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        setSize(460, 270);

        setLocationRelativeTo(owner);
    }

    /**
     * Returns the accent.
     *
     * @return the accent
     */
    private Color getAccent() {

        return switch (type) {

            case SUCCESS -> NoirTheme.SUCCESS;

            case ERROR -> NoirTheme.DANGER;

            case WARNING -> new Color(217, 162, 92);

            case INFO -> NoirTheme.GOLD;
        };
    }

    /**
     * Creates the body.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createBody() {

        JPanel body = new JPanel(
                new BorderLayout(15, 15)
        );

        body.setBackground(NoirTheme.PANEL);

        body.setBorder(
                BorderFactory.createEmptyBorder(
                        20, 20, 20, 20
                )
        );

        // STATUS ICON

        JPanel iconContainer = new JPanel(
                new FlowLayout(FlowLayout.CENTER, 0, 8)
        );

        iconContainer.setOpaque(false);

        iconContainer.add(createIcon());

        body.add(iconContainer, BorderLayout.WEST);

        // MESSAGE

        JTextArea text = new JTextArea(message);

        text.setEditable(false);

        text.setLineWrap(true);

        text.setWrapStyleWord(true);

        text.setOpaque(false);

        text.setFont(
                new Font("Georgia", Font.PLAIN, 14)
        );

        text.setForeground(NoirTheme.TEXT);

        text.setBorder(null);

        JScrollPane scroll = new JScrollPane(text);

        scroll.setBorder(null);

        scroll.setOpaque(false);

        scroll.getViewport().setOpaque(false);

        scroll.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
        );

        scroll.getVerticalScrollBar().setUI(
                new NoirScrollBarUI()
        );

        body.add(scroll, BorderLayout.CENTER);

        // FOOTER

        JPanel footer = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 0, 0)
        );

        footer.setOpaque(false);

        JButton close = new JButton("OK");

        close.setFont(
                new Font("Georgia", Font.BOLD, 13)
        );

        close.setForeground(NoirTheme.TEXT);

        close.setBackground(NoirTheme.SURFACE);

        close.setFocusPainted(false);

        close.setBorder(
                BorderFactory.createCompoundBorder(

                        BorderFactory.createLineBorder(
                                getAccent()
                        ),

                        BorderFactory.createEmptyBorder(
                                8, 25, 8, 25
                        )
                )
        );

        close.setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );

        close.addActionListener(
                event -> dispose()
        );

        footer.add(close);

        body.add(footer, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(close);

        return body;
    }

    /**
     * Creates the icon.
     *
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createIcon() {

        JComponent icon = new JComponent() {

            @Override
            protected void paintComponent(Graphics graphics) {

                Graphics2D g2 =
                        (Graphics2D) graphics.create();

                try {

                    g2.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON
                    );

                    Color accent = getAccent();

                    g2.setColor(new Color(
                            accent.getRed(),
                            accent.getGreen(),
                            accent.getBlue(),
                            25
                    ));

                    g2.fillOval(3, 3, 50, 50);

                    g2.setColor(accent);

                    g2.setStroke(
                            new BasicStroke(
                                    2.2f,
                                    BasicStroke.CAP_ROUND,
                                    BasicStroke.JOIN_ROUND
                            )
                    );

                    g2.drawOval(3, 3, 50, 50);

                    switch (type) {

                        case SUCCESS -> {

                            g2.drawLine(16, 28, 24, 36);

                            g2.drawLine(24, 36, 40, 20);
                        }

                        case ERROR -> {

                            g2.drawLine(18, 18, 38, 38);

                            g2.drawLine(38, 18, 18, 38);
                        }

                        case WARNING -> {

                            g2.drawLine(28, 15, 28, 32);

                            g2.fillOval(26, 38, 4, 4);
                        }

                        case INFO -> {

                            g2.fillOval(26, 14, 4, 4);

                            g2.drawLine(28, 24, 28, 40);
                        }
                    }

                } finally {

                    g2.dispose();
                }
            }
        };

        icon.setPreferredSize(
                new Dimension(56, 56)
        );

        return icon;
    }

    /**
     * Shows the message.
     *
     * @param parent parent (<code>Component</code>)
     * @param title title (<code>String</code>)
     * @param message message (<code>String</code>)
     * @param type type (<code>Type</code>)
     */
    public static void showMessage(

            Component parent,

            String title,

            String message,

            Type type

    ) {

        Window owner = parent instanceof Window window
                ? window
                : parent == null
                ? null
                : SwingUtilities.getWindowAncestor(parent);

        NoirMessageDialog dialog =
                new NoirMessageDialog(
                        owner,
                        title,
                        message,
                        type
                );

        dialog.setVisible(true);
    }
}
