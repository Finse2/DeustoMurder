
package ui.noir;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Objects;

/**
 * Represents the noir title bar.
 * Extends <code>JPanel</code>.
 */
public final class NoirTitleBar extends JPanel {

    /** Bar height stored as <code>int</code>. */
    private static final int BAR_HEIGHT = 36;

    /** Window stored as <code>JFrame</code>. */
    private final JFrame window;

    /** On close stored as <code>Runnable</code>. */
    private final Runnable onClose;

    /** Title label stored as <code>JLabel</code>. */
    private final JLabel titleLabel;

    /** Maximize button stored as <code>JButton</code>. */
    private final JButton maximizeButton;

    /** Drag offset stored as <code>Point</code>. */
    private Point dragOffset;

    /**
     * Enumerates the supported control.
     */
    private enum Control {

        /** Enumeration value for minimize. */
        MINIMIZE,
        /** Enumeration value for maximize. */
        MAXIMIZE,
        /** Enumeration value for close. */
        CLOSE
    }

    /**
     * Creates a new <code>NoirTitleBar</code>.
     *
     * @param window window (<code>JFrame</code>)
     * @param title title (<code>String</code>)
     * @param onClose on close (<code>Runnable</code>)
     */
    public NoirTitleBar(
            JFrame window,
            String title,
            Runnable onClose
    ) {

        super(new BorderLayout());

        this.window = Objects.requireNonNull(window);

        this.onClose = Objects.requireNonNull(onClose);

        setBackground(NoirTheme.BACKGROUND);

        setPreferredSize(
                new Dimension(0, BAR_HEIGHT)
        );

        setBorder(
                BorderFactory.createMatteBorder(
                        0, 0, 1, 0,
                        NoirTheme.BORDER
                )
        );

        // WINDOW TITLE

        titleLabel = new JLabel(title);

        titleLabel.setFont(
                new Font("Georgia", Font.BOLD, 13)
        );

        titleLabel.setForeground(NoirTheme.TEXT);

        JPanel branding = createBranding();

        // WINDOW CONTROLS

        JPanel controls = new JPanel(
                new GridLayout(1, 3)
        );

        controls.setOpaque(false);

        JButton minimizeButton =
                createControlButton(Control.MINIMIZE);

        maximizeButton =
                createControlButton(Control.MAXIMIZE);

        JButton closeButton =
                createControlButton(Control.CLOSE);

        minimizeButton.addActionListener(event -> minimize());

        maximizeButton.addActionListener(event -> toggleMaximize());

        closeButton.addActionListener(event -> onClose.run());

        controls.add(minimizeButton);
        controls.add(maximizeButton);
        controls.add(closeButton);

        add(branding, BorderLayout.CENTER);

        add(controls, BorderLayout.EAST);

        installDragging(this);

        installDragging(branding);

        installDragging(titleLabel);

        window.addWindowStateListener(event -> {

            maximizeButton.setToolTipText(
                    isMaximized()
                            ? "Restore window"
                            : "Maximize window"
            );

            maximizeButton.repaint();
        });
    }

    // BRANDING

    /**
     * Creates the branding.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createBranding() {

        JPanel panel = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 10, 0)
        );

        panel.setOpaque(false);

        JLabel icon = new JLabel(
                new DetectiveIcon()
        );

        icon.setPreferredSize(
                new Dimension(26, BAR_HEIGHT - 1)
        );

        JLabel separator = new JLabel("|");

        separator.setForeground(NoirTheme.BORDER);

        JLabel subtitle = new JLabel(
                "CONFIDENTIAL INVESTIGATION"
        );

        subtitle.setFont(
                new Font("Monospaced", Font.PLAIN, 9)
        );

        subtitle.setForeground(
                NoirTheme.SECONDARY_TEXT
        );

        panel.add(icon);
        panel.add(titleLabel);
        panel.add(separator);
        panel.add(subtitle);

        installDragging(icon);
        installDragging(separator);
        installDragging(subtitle);

        return panel;
    }

    // WINDOW BUTTONS

    /**
     * Creates the control button.
     *
     * @param control control (<code>Control</code>)
     * @return the resulting <code>JButton</code> value
     */
    private JButton createControlButton(
            Control control
    ) {

        JButton button = new JButton() {

            @Override
            protected void paintComponent(Graphics graphics) {

                Graphics2D g2 =
                        (Graphics2D) graphics.create();

                try {

                    g2.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON
                    );

                    Color background =
                            NoirTheme.BACKGROUND;

                    if (getModel().isPressed()) {

                        background = control == Control.CLOSE
                                ? NoirTheme.DANGER.darker()
                                : NoirTheme.DARK_CRIMSON;

                    } else if (getModel().isRollover()) {

                        background = control == Control.CLOSE
                                ? NoirTheme.DANGER
                                : NoirTheme.HOVER;
                    }

                    g2.setColor(background);

                    g2.fillRect(
                            0, 0,
                            getWidth(),
                            getHeight()
                    );

                    g2.setColor(
                            control == Control.CLOSE
                                    && getModel().isRollover()
                                    ? Color.WHITE
                                    : NoirTheme.GOLD
                    );

                    g2.setStroke(
                            new BasicStroke(
                                    1.4f,
                                    BasicStroke.CAP_ROUND,
                                    BasicStroke.JOIN_ROUND
                            )
                    );

                    int x = getWidth() / 2;

                    int y = getHeight() / 2;

                    switch (control) {

                        case MINIMIZE -> {

                            g2.drawLine(
                                    x - 6, y + 3,
                                    x + 6, y + 3
                            );
                        }

                        case MAXIMIZE -> {

                            if (isMaximized()) {

                                g2.drawRect(
                                        x - 3,
                                        y - 6,
                                        9, 9
                                );

                                g2.setColor(background);

                                g2.fillRect(
                                        x - 6,
                                        y - 3,
                                        10, 10
                                );

                                g2.setColor(NoirTheme.GOLD);

                                g2.drawRect(
                                        x - 6,
                                        y - 3,
                                        9, 9
                                );

                            } else {

                                g2.drawRect(
                                        x - 5,
                                        y - 5,
                                        10, 10
                                );
                            }
                        }

                        case CLOSE -> {

                            g2.drawLine(
                                    x - 5, y - 5,
                                    x + 5, y + 5
                            );

                            g2.drawLine(
                                    x + 5, y - 5,
                                    x - 5, y + 5
                            );
                        }
                    }

                } finally {

                    g2.dispose();
                }
            }
        };

        String description = switch (control) {

            case MINIMIZE -> "Minimize window";

            case MAXIMIZE -> "Maximize window";

            case CLOSE -> "Close window";
        };

        button.setToolTipText(description);

        button.getAccessibleContext()
                .setAccessibleName(description);

        button.setPreferredSize(
                new Dimension(46, BAR_HEIGHT)
        );

        button.setOpaque(false);

        button.setContentAreaFilled(false);

        button.setBorderPainted(false);

        button.setFocusPainted(false);

        button.setRolloverEnabled(true);

        button.setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );

        return button;
    }

    // MINIMIZE

    /**
     * Performs the minimize operation.
     * Delegates to <code>window.setExtendedState</code>.
     */
    private void minimize() {

        window.setExtendedState(
                window.getExtendedState()
                        | JFrame.ICONIFIED
        );
    }

    // MAXIMIZE / RESTORE

    /**
     * Reports whether maximized applies.
     *
     * @return whether maximized applies
     */
    private boolean isMaximized() {

        return (window.getExtendedState()
                & JFrame.MAXIMIZED_BOTH)
                == JFrame.MAXIMIZED_BOTH;
    }

    /**
     * Performs the toggle maximize operation.
     */
    private void toggleMaximize() {

        if (!window.isResizable()) {
            return;
        }

        if (isMaximized()) {

            window.setExtendedState(JFrame.NORMAL);

        } else {

            Rectangle bounds =
                    GraphicsEnvironment
                            .getLocalGraphicsEnvironment()
                            .getMaximumWindowBounds();

            GraphicsConfiguration configuration =
                    window.getGraphicsConfiguration();

            if (configuration != null) {

                bounds = new Rectangle(
                        configuration.getBounds()
                );

                Insets insets = Toolkit
                        .getDefaultToolkit()
                        .getScreenInsets(configuration);

                bounds.x += insets.left;

                bounds.y += insets.top;

                bounds.width -=
                        insets.left + insets.right;

                bounds.height -=
                        insets.top + insets.bottom;
            }

            window.setMaximizedBounds(bounds);

            window.setExtendedState(
                    JFrame.MAXIMIZED_BOTH
            );
        }

        maximizeButton.repaint();
    }

    // WINDOW DRAGGING

    /**
     * Performs the install dragging operation.
     *
     * @param component component (<code>Component</code>)
     */
    private void installDragging(Component component) {

        MouseAdapter adapter = new MouseAdapter() {

            @Override
            public void mousePressed(MouseEvent event) {

                if (!SwingUtilities.isLeftMouseButton(event)) {

                    dragOffset = null;

                    return;
                }

                Point mouse = event.getLocationOnScreen();

                Point location = window.getLocation();

                dragOffset = new Point(
                        mouse.x - location.x,
                        mouse.y - location.y
                );
            }

            @Override
            public void mouseDragged(MouseEvent event) {

                if (dragOffset == null || isMaximized()) {
                    return;
                }

                Point mouse = event.getLocationOnScreen();

                window.setLocation(
                        mouse.x - dragOffset.x,
                        mouse.y - dragOffset.y
                );
            }

            @Override
            public void mouseReleased(MouseEvent event) {

                dragOffset = null;
            }

            @Override
            public void mouseClicked(MouseEvent event) {

                if (SwingUtilities.isLeftMouseButton(event)
                        && event.getClickCount() == 2) {

                    toggleMaximize();
                }
            }
        };

        component.addMouseListener(adapter);

        component.addMouseMotionListener(adapter);
    }

    /**
     * Sets the window title.
     * Delegates to <code>titleLabel.setText</code>.
     *
     * @param title title (<code>String</code>)
     */
    public void setWindowTitle(String title) {

        titleLabel.setText(title);
    }

    // DETECTIVE BRAND ICON

    /**
     * Represents the detective icon.
     * Implements <code>Icon</code>.
     */
    private static final class DetectiveIcon implements Icon {

        /**
         * Returns the icon width.
         *
         * @return the icon width
         */
        @Override
        public int getIconWidth() {
            return 22;
        }

        /**
         * Returns the icon height.
         *
         * @return the icon height
         */
        @Override
        public int getIconHeight() {
            return 22;
        }

        /**
         * Paints the icon.
         *
         * @param component component (<code>Component</code>)
         * @param graphics graphics (<code>Graphics</code>)
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         */
        @Override
        public void paintIcon(
                Component component,
                Graphics graphics,
                int x,
                int y
        ) {

            Graphics2D g2 =
                    (Graphics2D) graphics.create();

            try {

                g2.translate(x, y);

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                g2.setColor(NoirTheme.GOLD);

                g2.setStroke(
                        new BasicStroke(
                                1.6f,
                                BasicStroke.CAP_ROUND,
                                BasicStroke.JOIN_ROUND
                        )
                );

                // MAGNIFYING GLASS

                g2.drawOval(2, 2, 12, 12);

                g2.drawLine(
                        13, 13,
                        20, 20
                );

                // INNER DETAIL

                g2.drawArc(
                        5, 5,
                        6, 6,
                        20, 110
                );

            } finally {

                g2.dispose();
            }
        }
    }
}
