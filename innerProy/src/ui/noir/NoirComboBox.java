
package ui.noir;

import javax.swing.*;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.*;

public class NoirComboBox<T> extends JComboBox<T> {

    private static final Font COMBO_FONT =
            new Font("Georgia", Font.BOLD, 12);

    public NoirComboBox(T[] items) {

        super(items);

        initialize();
    }

    public NoirComboBox(ComboBoxModel<T> model) {

        super(model);

        initialize();
    }

    public NoirComboBox() {

        super();

        initialize();
    }

    private void initialize() {

        setFont(COMBO_FONT);

        setForeground(NoirTheme.TEXT);

        setBackground(NoirTheme.BACKGROUND);

        setOpaque(false);

        setPreferredSize(new Dimension(180, 34));

        setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );

        setUI(new NoirComboBoxUI());

        setRenderer(new NoirComboRenderer<>());

        setBorder(BorderFactory.createCompoundBorder(

                BorderFactory.createLineBorder(
                        NoirTheme.BORDER
                ),

                BorderFactory.createEmptyBorder(
                        2, 8, 2, 4
                )
        ));
    }

    // CUSTOM COMBO BOX UI

    private static final class NoirComboBoxUI
            extends BasicComboBoxUI {

        @Override
        protected JButton createArrowButton() {

            JButton arrow = new JButton() {

                @Override
                protected void paintComponent(Graphics graphics) {

                    Graphics2D g2 =
                            (Graphics2D) graphics.create();

                    try {

                        g2.setRenderingHint(
                                RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON
                        );

                        int x = getWidth() / 2;

                        int y = getHeight() / 2;

                        g2.setColor(
                                getModel().isRollover()
                                        ? NoirTheme.TEXT
                                        : NoirTheme.GOLD
                        );

                        g2.setStroke(new BasicStroke(
                                1.8f,
                                BasicStroke.CAP_ROUND,
                                BasicStroke.JOIN_ROUND
                        ));

                        if (comboBox.isPopupVisible()) {

                            g2.drawLine(
                                    x - 4, y + 2,
                                    x, y - 2
                            );

                            g2.drawLine(
                                    x, y - 2,
                                    x + 4, y + 2
                            );

                        } else {

                            g2.drawLine(
                                    x - 4, y - 2,
                                    x, y + 2
                            );

                            g2.drawLine(
                                    x, y + 2,
                                    x + 4, y - 2
                            );
                        }

                    } finally {

                        g2.dispose();
                    }
                }
            };

            arrow.setOpaque(false);

            arrow.setContentAreaFilled(false);

            arrow.setBorderPainted(false);

            arrow.setFocusPainted(false);

            arrow.setRolloverEnabled(true);

            arrow.setPreferredSize(
                    new Dimension(26, 30)
            );

            arrow.setCursor(
                    Cursor.getPredefinedCursor(
                            Cursor.HAND_CURSOR
                    )
            );

            return arrow;
        }

        // COMBO BOX BACKGROUND

        @Override
        public void paintCurrentValueBackground(
                Graphics graphics,
                Rectangle bounds,
                boolean hasFocus
        ) {

            graphics.setColor(
                    NoirTheme.BACKGROUND
            );

            graphics.fillRect(
                    bounds.x,
                    bounds.y,
                    bounds.width,
                    bounds.height
            );
        }

        // CUSTOM POPUP

        @Override
        protected ComboPopup createPopup() {

            BasicComboPopup popup =
                    new BasicComboPopup(comboBox) {

                        @Override
                        protected JScrollPane createScroller() {

                            JScrollPane scrollPane =
                                    super.createScroller();

                            scrollPane.setBorder(null);

                            scrollPane.setBackground(
                                    NoirTheme.PANEL
                            );

                            scrollPane.getViewport()
                                    .setBackground(NoirTheme.PANEL);

                            scrollPane.getVerticalScrollBar()
                                    .setUI(new NoirScrollBarUI());

                            scrollPane.getVerticalScrollBar()
                                    .setPreferredSize(
                                            new Dimension(8, 8)
                                    );

                            return scrollPane;
                        }
                    };

            popup.setBackground(NoirTheme.PANEL);

            popup.setBorder(
                    BorderFactory.createCompoundBorder(

                            BorderFactory.createLineBorder(
                                    NoirTheme.GOLD
                            ),

                            BorderFactory.createEmptyBorder(
                                    4, 4, 4, 4
                            )
                    )
            );

            popup.getList().setBackground(
                    NoirTheme.PANEL
            );

            popup.getList().setForeground(
                    NoirTheme.TEXT
            );

            popup.getList().setSelectionBackground(
                    NoirTheme.DARK_CRIMSON
            );

            popup.getList().setSelectionForeground(
                    NoirTheme.TEXT
            );

            return popup;
        }
    }

    // CUSTOM OPTION RENDERER

    private static final class NoirComboRenderer<T>
            extends JPanel
            implements ListCellRenderer<T> {

        private final JLabel textLabel =
                new JLabel();

        private boolean selected;

        private boolean popupRow;

        private NoirComboRenderer() {

            setLayout(new BorderLayout());

            setOpaque(false);

            setBorder(
                    BorderFactory.createEmptyBorder(
                            7, 10, 7, 10
                    )
            );

            textLabel.setFont(COMBO_FONT);

            textLabel.setForeground(NoirTheme.TEXT);

            add(textLabel, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(
                JList<? extends T> list,
                T value,
                int index,
                boolean isSelected,
                boolean cellHasFocus
        ) {

            selected = isSelected;

            popupRow = index >= 0;

            textLabel.setText(
                    value == null
                            ? ""
                            : value.toString()
            );

            textLabel.setForeground(
                    list.isEnabled()
                            ? NoirTheme.TEXT
                            : NoirTheme.SECONDARY_TEXT
            );

            return this;
        }

        @Override
        protected void paintComponent(Graphics graphics) {

            Graphics2D g2 =
                    (Graphics2D) graphics.create();

            try {

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                if (popupRow && selected) {

                    g2.setColor(
                            NoirTheme.DARK_CRIMSON
                    );

                    g2.fillRoundRect(
                            1, 1,
                            getWidth() - 2,
                            getHeight() - 2,
                            8, 8
                    );

                    // GOLD SELECTION INDICATOR

                    g2.setColor(NoirTheme.GOLD);

                    g2.fillRoundRect(
                            1, 5,
                            3,
                            Math.max(0, getHeight() - 10),
                            3, 3
                    );

                } else {

                    g2.setColor(
                            popupRow
                                    ? NoirTheme.PANEL
                                    : NoirTheme.BACKGROUND
                    );

                    g2.fillRect(
                            0, 0,
                            getWidth(),
                            getHeight()
                    );
                }

            } finally {

                g2.dispose();
            }
        }
    }
}
