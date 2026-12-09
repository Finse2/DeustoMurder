
package ui.noir;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Objects;

/**
 * Represents the noir window resizer.
 */
public final class NoirWindowResizer {

    /** Border size stored as <code>int</code>. */
    private static final int BORDER_SIZE = 6;
    /** Corner size stored as <code>int</code>. */
    private static final int CORNER_SIZE = 12;

    /** Window stored as <code>JFrame</code>. */
    private final JFrame window;

    /** Container stored as <code>JPanel</code>. */
    private final JPanel container;

    /** Top panel stored as <code>JPanel</code>. */
    private final JPanel topPanel;
    /** Bottom panel stored as <code>JPanel</code>. */
    private final JPanel bottomPanel;

    /** Left border stored as <code>JComponent</code>. */
    private final JComponent leftBorder;
    /** Right border stored as <code>JComponent</code>. */
    private final JComponent rightBorder;

    /** Drag start stored as <code>Point</code>. */
    private Point dragStart;

    /** Initial bounds stored as <code>Rectangle</code>. */
    private Rectangle initialBounds;

    /** Active direction stored as <code>Direction</code>. */
    private Direction activeDirection;

    // RESIZE DIRECTIONS

    /**
     * Enumerates the supported direction.
     */
    private enum Direction {

        /** Enumeration value for north. */
        NORTH(Cursor.N_RESIZE_CURSOR),
        /** Enumeration value for south. */
        SOUTH(Cursor.S_RESIZE_CURSOR),
        /** Enumeration value for west. */
        WEST(Cursor.W_RESIZE_CURSOR),
        /** Enumeration value for east. */
        EAST(Cursor.E_RESIZE_CURSOR),

        /** Enumeration value for north west. */
        NORTH_WEST(Cursor.NW_RESIZE_CURSOR),
        /** Enumeration value for north east. */
        NORTH_EAST(Cursor.NE_RESIZE_CURSOR),
        /** Enumeration value for south west. */
        SOUTH_WEST(Cursor.SW_RESIZE_CURSOR),
        /** Enumeration value for south east. */
        SOUTH_EAST(Cursor.SE_RESIZE_CURSOR);

        /** Cursor stored as <code>int</code>. */
        private final int cursor;

        /**
         * Creates a new <code>Direction</code>.
         * Updates <code>this.cursor</code>.
         *
         * @param cursor cursor (<code>int</code>)
         */
        Direction(int cursor) {
            this.cursor = cursor;
        }
    }

    // CONSTRUCTOR

    /**
     * Creates a new <code>NoirWindowResizer</code>.
     *
     * @param window window (<code>JFrame</code>)
     */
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

    /**
     * Creates the horizontal border.
     *
     * @param left left (<code>Direction</code>)
     * @param center center (<code>Direction</code>)
     * @param right right (<code>Direction</code>)
     * @return the resulting <code>JPanel</code> value
     */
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

    /**
     * Creates the handle.
     *
     * @param direction direction (<code>Direction</code>)
     * @param width width (<code>int</code>)
     * @param height height (<code>int</code>)
     * @return the resulting <code>JComponent</code> value
     */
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

    /**
     * Performs the resize operation.
     *
     * @param mouse mouse (<code>Point</code>)
     */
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

    /**
     * Returns the result of the moves north operation.
     *
     * @param direction direction (<code>Direction</code>)
     * @return the result of the check
     */
    private boolean movesNorth(Direction direction) {

        return direction == Direction.NORTH
                || direction == Direction.NORTH_WEST
                || direction == Direction.NORTH_EAST;
    }

    /**
     * Returns the result of the moves south operation.
     *
     * @param direction direction (<code>Direction</code>)
     * @return the result of the check
     */
    private boolean movesSouth(Direction direction) {

        return direction == Direction.SOUTH
                || direction == Direction.SOUTH_WEST
                || direction == Direction.SOUTH_EAST;
    }

    /**
     * Returns the result of the moves west operation.
     *
     * @param direction direction (<code>Direction</code>)
     * @return the result of the check
     */
    private boolean movesWest(Direction direction) {

        return direction == Direction.WEST
                || direction == Direction.NORTH_WEST
                || direction == Direction.SOUTH_WEST;
    }

    /**
     * Returns the result of the moves east operation.
     *
     * @param direction direction (<code>Direction</code>)
     * @return the result of the check
     */
    private boolean movesEast(Direction direction) {

        return direction == Direction.EAST
                || direction == Direction.NORTH_EAST
                || direction == Direction.SOUTH_EAST;
    }

    // WINDOW STATE

    /**
     * Reports whether maximized applies.
     *
     * @return whether maximized applies
     */
    private boolean isMaximized() {

        return (window.getExtendedState()
                & JFrame.MAXIMIZED_BOTH) != 0;
    }

    /**
     * Reports whether fullscreen applies.
     *
     * @return whether fullscreen applies
     */
    private boolean isFullscreen() {

        GraphicsConfiguration configuration =
                window.getGraphicsConfiguration();

        if (configuration == null) {
            return false;
        }

        GraphicsDevice device = configuration.getDevice();

        return device.getFullScreenWindow() == window;
    }

    /**
     * Checks whether this object can resize.
     *
     * @return whether the requested resize operation is possible
     */
    private boolean canResize() {

        return window.isResizable()
                && !isMaximized()
                && !isFullscreen();
    }

    // REFRESH RESIZE BORDERS

    /**
     * Refreshes the value or state handled by this method.
     */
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

    /**
     * Clears the drag.
     */
    private void clearDrag() {

        dragStart = null;

        initialBounds = null;

        activeDirection = null;
    }
}
