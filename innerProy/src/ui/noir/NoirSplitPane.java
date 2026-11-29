
package ui.noir;

import javax.swing.*;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import java.awt.*;

public final class NoirSplitPane extends JSplitPane {

    private static final int DIVIDER_SIZE = 10;

    public NoirSplitPane(
            int orientation,
            Component first,
            Component second
    ) {

        super(orientation, first, second);

        setBackground(NoirTheme.BACKGROUND);

        setBorder(BorderFactory.createEmptyBorder());

        setOpaque(false);

        setContinuousLayout(true);

        setOneTouchExpandable(false);

        setResizeWeight(0.45);

        setDividerSize(DIVIDER_SIZE);

        setUI(new NoirSplitPaneUI());

        getAccessibleContext().setAccessibleName(
                "Adjust panel distribution"
        );
    }

    // CUSTOM SPLIT PANE UI

    private static final class NoirSplitPaneUI
            extends BasicSplitPaneUI {

        @Override
        public BasicSplitPaneDivider createDefaultDivider() {

            return new NoirDivider(this);
        }
    }

    // CUSTOM DIVIDER

    private static final class NoirDivider
            extends BasicSplitPaneDivider {

        private boolean hovered;

        private boolean dragging;

        private NoirDivider(BasicSplitPaneUI ui) {

            super(ui);

            setBorder(null);

            setBackground(NoirTheme.BACKGROUND);

            installMouseEffects();

            updateCursor();
        }

        // CURSOR

        private void updateCursor() {

            int cursor = splitPane.getOrientation()
                    == JSplitPane.VERTICAL_SPLIT

                    ? Cursor.N_RESIZE_CURSOR

                    : Cursor.E_RESIZE_CURSOR;

            setCursor(
                    Cursor.getPredefinedCursor(cursor)
            );
        }

        // MOUSE INTERACTION

        private void installMouseEffects() {

            addMouseListener(
                    new java.awt.event.MouseAdapter() {

                        @Override
                        public void mouseEntered(
                                java.awt.event.MouseEvent e
                        ) {

                            hovered = true;

                            updateCursor();

                            repaint();
                        }

                        @Override
                        public void mouseExited(
                                java.awt.event.MouseEvent e
                        ) {

                            hovered = false;

                            repaint();
                        }

                        @Override
                        public void mousePressed(
                                java.awt.event.MouseEvent e
                        ) {

                            if (SwingUtilities.isLeftMouseButton(e)) {

                                dragging = true;

                                repaint();
                            }
                        }

                        @Override
                        public void mouseReleased(
                                java.awt.event.MouseEvent e
                        ) {

                            dragging = false;

                            repaint();
                        }
                    }
            );
        }

        // DIVIDER RENDERING

        @Override
        public void paint(Graphics graphics) {

            Graphics2D g2 =
                    (Graphics2D) graphics.create();

            try {

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                boolean vertical =
                        splitPane.getOrientation()
                                == JSplitPane.VERTICAL_SPLIT;

                // BACKGROUND

                Color background = dragging
                        ? NoirTheme.DARK_CRIMSON

                        : hovered
                        ? NoirTheme.HOVER
                        : NoirTheme.BACKGROUND;

                g2.setColor(background);

                g2.fillRect(
                        0, 0,
                        getWidth(),
                        getHeight()
                );

                // DIVIDER LINE

                g2.setColor(
                        hovered || dragging
                                ? NoirTheme.GOLD
                                : NoirTheme.INNER_BORDER
                );

                int centerX = getWidth() / 2;

                int centerY = getHeight() / 2;

                if (vertical) {

                    g2.drawLine(
                            0,
                            centerY,
                            getWidth(),
                            centerY
                    );

                } else {

                    g2.drawLine(
                            centerX,
                            0,
                            centerX,
                            getHeight()
                    );
                }

                paintGrip(
                        g2,
                        centerX,
                        centerY,
                        vertical,
                        background
                );

            } finally {

                g2.dispose();
            }
        }

        // GRIP INDICATOR

        private void paintGrip(
                Graphics2D g2,
                int x,
                int y,
                boolean vertical,
                Color background
        ) {

            int gripLength = 42;

            int gripThickness = 8;

            g2.setColor(background);

            if (vertical) {

                g2.fillRoundRect(
                        x - gripLength / 2,
                        y - gripThickness / 2,
                        gripLength,
                        gripThickness,
                        5, 5
                );

            } else {

                g2.fillRoundRect(
                        x - gripThickness / 2,
                        y - gripLength / 2,
                        gripThickness,
                        gripLength,
                        5, 5
                );
            }

            g2.setColor(NoirTheme.GOLD);

            for (int i = -3; i <= 3; i++) {

                int dotX = vertical ? x + i * 5 : x;

                int dotY = vertical ? y : y + i * 5;

                g2.fillOval(
                        dotX - 1,
                        dotY - 1,
                        3, 3
                );
            }
        }
    }
}
