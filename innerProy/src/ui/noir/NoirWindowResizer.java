
package ui.noir;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Objects;

public final class NoirWindowResizer {

    private static final int BORDER_SIZE = 6;
    private static final int CORNER_SIZE = 12;

    private final JFrame window;

    private final JPanel container;

    private final JPanel topPanel;
    private final JPanel bottomPanel;

    private final JComponent leftBorder;
    private final JComponent rightBorder;

    private Point dragStart;

    private Rectangle initialBounds;

    private Direction activeDirection;

    // RESIZE DIRECTIONS

    private enum Direction {

        NORTH(Cursor.N_RESIZE_CURSOR),
        SOUTH(Cursor.S_RESIZE_CURSOR),
        WEST(Cursor.W_RESIZE_CURSOR),
        EAST(Cursor.E_RESIZE_CURSOR),

        NORTH_WEST(Cursor.NW_RESIZE_CURSOR),
        NORTH_EAST(Cursor.NE_RESIZE_CURSOR),
        SOUTH_WEST(Cursor.SW_RESIZE_CURSOR),
        SOUTH_EAST(Cursor.SE_RESIZE_CURSOR);

        private final int cursor;

        Direction(int cursor) {
            this.cursor = cursor;
        }
    }

    // CONSTRUCTOR

    public NoirWindowResizer(JFrame window) {

        this.window = Objects.requireNonNull(window);

        Container originalContent = window.getContentPane();

        container = new JPanel(new BorderLayout());

        container.setBackground(NoirTheme.BACKGROUND);

        // TOP BORDER

        topPanel = createHorizontalBorder(
                Direction.NORTH_WEST,
                Direction.NORTH,
                Direction.NORTH_EAST
        );

        // BOTTOM BORDER

        bottomPanel = createHorizontalBorder(
                Direction.SOUTH_WEST,
                Direction.SOUTH,
                Direction.SOUTH_EAST
        );

        // SIDE BORDERS

        leftBorder = createHandle(
                Direction.WEST,
                BORDER_SIZE,
                0
        );

        rightBorder = createHandle(
                Direction.EAST,
                BORDER_SIZE,
                0
        );

        // INSTALL CONTAINER

        window.setContentPane(container);

        container.add(topPanel, BorderLayout.NORTH);

        container.add(bottomPanel, BorderLayout.SOUTH);

        container.add(leftBorder, BorderLayout.WEST);

        container.add(rightBorder, BorderLayout.EAST);

        container.add(originalContent, BorderLayout.CENTER);

        // WINDOW STATE

        window.addWindowStateListener(
                event -> refresh()
        );

        refresh();
    }

    // HORIZONTAL RESIZE BORDER

    private JPanel createHorizontalBorder(
            Direction left,
            Direction center,
            Direction right
    ) {

        JPanel panel = new JPanel(new BorderLayout());

        panel.setOpaque(false);

        panel.setPreferredSize(
                new Dimension(0, BORDER_SIZE)
        );

        panel.add(
                createHandle(left, CORNER_SIZE, BORDER_SIZE),
                BorderLayout.WEST
        );

        panel.add(
                createHandle(center, 0, BORDER_SIZE),
                BorderLayout.CENTER
        );

        panel.add(
                createHandle(right, CORNER_SIZE, BORDER_SIZE),
                BorderLayout.EAST
        );

        return panel;
    }

    // RESIZE HANDLE

    private JComponent createHandle(
            Direction direction,
            int width,
            int height
    ) {

        JPanel handle = new JPanel();

        handle.setBackground(NoirTheme.BACKGROUND);

        handle.setPreferredSize(
                new Dimension(width, height)
        );

        handle.setCursor(
                Cursor.getPredefinedCursor(direction.cursor)
        );

        MouseAdapter adapter = new MouseAdapter() {

            @Override
            public void mousePressed(MouseEvent event) {

                if (!SwingUtilities.isLeftMouseButton(event)
                        || !canResize()) {

                    return;
                }

                dragStart = event.getLocationOnScreen();

                initialBounds = window.getBounds();

                activeDirection = direction;
            }

            @Override
            public void mouseDragged(MouseEvent event) {

                if (dragStart == null
                        || initialBounds == null
                        || activeDirection == null
                        || !canResize()) {

                    return;
                }

                resize(event.getLocationOnScreen());
            }

            @Override
            public void mouseReleased(MouseEvent event) {

                clearDrag();
            }
        };

        handle.addMouseListener(adapter);

        handle.addMouseMotionListener(adapter);

        return handle;
    }

    // RESIZE CALCULATION

    private void resize(Point mouse) {

        int dx = mouse.x - dragStart.x;

        int dy = mouse.y - dragStart.y;

        Rectangle bounds = new Rectangle(initialBounds);

        Dimension minimum = window.getMinimumSize();

        // EAST

        if (movesEast(activeDirection)) {

            bounds.width = Math.max(
                    minimum.width,
                    initialBounds.width + dx
            );
        }

        // WEST

        if (movesWest(activeDirection)) {

            bounds.width = Math.max(
                    minimum.width,
                    initialBounds.width - dx
            );

            bounds.x = initialBounds.x
                    + initialBounds.width
                    - bounds.width;
        }

        // SOUTH

        if (movesSouth(activeDirection)) {

            bounds.height = Math.max(
                    minimum.height,
                    initialBounds.height + dy
            );
        }

        // NORTH

        if (movesNorth(activeDirection)) {

            bounds.height = Math.max(
                    minimum.height,
                    initialBounds.height - dy
            );

            bounds.y = initialBounds.y
                    + initialBounds.height
                    - bounds.height;
        }

        // APPLY NEW DIMENSIONS

        window.setBounds(bounds);

        window.validate();
    }

    // DIRECTION HELPERS

    private boolean movesNorth(Direction direction) {

        return direction == Direction.NORTH
                || direction == Direction.NORTH_WEST
                || direction == Direction.NORTH_EAST;
    }

    private boolean movesSouth(Direction direction) {

        return direction == Direction.SOUTH
                || direction == Direction.SOUTH_WEST
                || direction == Direction.SOUTH_EAST;
    }

    private boolean movesWest(Direction direction) {

        return direction == Direction.WEST
                || direction == Direction.NORTH_WEST
                || direction == Direction.SOUTH_WEST;
    }

    private boolean movesEast(Direction direction) {

        return direction == Direction.EAST
                || direction == Direction.NORTH_EAST
                || direction == Direction.SOUTH_EAST;
    }

    // WINDOW STATE

    private boolean isMaximized() {

        return (window.getExtendedState()
                & JFrame.MAXIMIZED_BOTH) != 0;
    }

    private boolean isFullscreen() {

        GraphicsConfiguration configuration =
                window.getGraphicsConfiguration();

        if (configuration == null) {
            return false;
        }

        GraphicsDevice device = configuration.getDevice();

        return device.getFullScreenWindow() == window;
    }

    private boolean canResize() {

        return window.isResizable()
                && !isMaximized()
                && !isFullscreen();
    }

    // REFRESH RESIZE BORDERS

    public void refresh() {

        boolean enabled = canResize();

        topPanel.setVisible(enabled);

        bottomPanel.setVisible(enabled);

        leftBorder.setVisible(enabled);

        rightBorder.setVisible(enabled);

        clearDrag();

        container.revalidate();

        container.repaint();
    }

    // RESET DRAGGING STATE

    private void clearDrag() {

        dragStart = null;

        initialBounds = null;

        activeDirection = null;
    }
}
