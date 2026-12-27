package ui.match;

import model.Piece;
import model.Room;
import model.board.BoardGrid;
import model.board.RawPiece;
import model.board.RawRoom;
import model.board.Tile;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Paint;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Represents the board layout.
 * Extends <code>JPanel</code>.
 */
public final class BoardLayout extends JPanel implements BoardGrid {

    /** Grid columns stored as <code>int</code>. */
    public static final int GRID_COLUMNS = BoardGrid.COLUMNS;
    /** Grid rows stored as <code>int</code>. */
    public static final int GRID_ROWS = BoardGrid.ROWS;
    /** Frame margin stored as <code>int</code>. */
    public static final int FRAME_MARGIN = 30;

    /** Rows stored as <code>int</code>. */
    private final int rows;
    /** Columns stored as <code>int</code>. */
    private final int columns;

    /** Fixed tile size stored as <code>int</code>. */
    private int fixedTileSize;

    /** Tiles stored as <code>Tile[][]</code>. */
    private final Tile[][] tiles;

    /** Rooms stored as <code>List&lt;Room&gt;</code>. */
    private final List<Room> rooms = new ArrayList<>();
    /** Entrance listeners stored as <code>List&lt;ActionListener&gt;</code>. */
    private final List<ActionListener> entranceListeners = new ArrayList<>();
    /** Pieces stored as <code>List&lt;Piece&gt;</code>. */
    private final List<Piece> pieces = new ArrayList<>();
    /** Visible tiles stored as <code>List&lt;PlacedTile&gt;</code>. */
    private final List<PlacedTile> visibleTiles = new ArrayList<>();
    /** Room position tiles stored as <code>List&lt;PlacedTile&gt;</code>. */
    private final List<PlacedTile> roomPositionTiles = new ArrayList<>();
    /** Room looks stored as <code>List&lt;RoomsLook&gt;</code>. */
    private final List<RoomsLook> roomLooks = new ArrayList<>();

    /** Hovered room stored as <code>Room</code>. */
    private Room hoveredRoom;
    /** Preview path stored as <code>List&lt;Point&gt;</code>. */
    private List<Point> previewPath = List.of();

    /** Movement animator stored as <code>PlayerMovementAnimator</code>. */
    private final PlayerMovementAnimator movementAnimator =
            new PlayerMovementAnimator();

    /** Animated piece stored as <code>Piece</code>. */
    private Piece animatedPiece;
    /** Animated position stored as <code>Point2D.Double</code>. */
    private Point2D.Double animatedPosition;
    /** Animated portrait stored as <code>Image</code>. */
    private Image animatedPortrait;
    /** Hidden tile stored as <code>TileAspect</code>. */
    private TileAspect hiddenTile;

    /** Active player name stored as <code>String</code>. */
    private String activePlayerName;

    /** Highlight moves enabled stored as <code>boolean</code>. */
    private boolean highlightMovesEnabled = true;
    /** Movement animations enabled stored as <code>boolean</code>. */
    private boolean movementAnimationsEnabled = true;

    /** Player focus name stored as <code>String</code>. */
    private String playerFocusName;
    /** Player focus pulse stored as <code>double</code>. */
    private double playerFocusPulse;
    /** Player focus visual started at stored as <code>long</code>. */
    private long playerFocusVisualStartedAt;

    /**
     * Represents the data record for placed tile.
     * @param look look (<code>TileAspect</code>)
     * @param container container (<code>JPanel</code>)
     * @param column column (<code>int</code>)
     * @param row row (<code>int</code>)
     */
    private record PlacedTile(
            TileAspect look,
            JPanel container,
            int column,
            int row
    ) {}

    /**
     * Creates a new <code>BoardLayout</code>.
     *
     * @param rows rows (<code>int</code>)
     * @param columns columns (<code>int</code>)
     * @param rawRooms raw rooms (<code>RawRoom[]</code>)
     * @param rawPieces raw pieces (<code>RawPiece[]</code>)
     */
    public BoardLayout(
            int rows,
            int columns,
            RawRoom[] rawRooms,
            RawPiece[] rawPieces
    ) {
        this(rows, columns);

        createRooms(
                rawRooms == null
                        ? new RawRoom[0]
                        : rawRooms
        );

        createBoard();

        placePieces(
                rawPieces == null
                        ? new RawPiece[0]
                        : rawPieces
        );
    }

    /**
     * Creates a new <code>BoardLayout</code>.
     *
     * @param rooms rooms (<code>List&lt;Room&gt;</code>)
     */
    public BoardLayout(List<Room> rooms) {
        this(GRID_ROWS, GRID_COLUMNS);

        this.rooms.addAll(rooms);

        createBoard();
    }

    /**
     * Creates a new <code>BoardLayout</code>.
     *
     * @param rows rows (<code>int</code>)
     * @param columns columns (<code>int</code>)
     */
    private BoardLayout(int rows, int columns) {
        if (rows <= 0 || columns <= 0) {
            throw new IllegalArgumentException(
                    "Board rows and columns must be positive."
            );
        }

        this.rows = rows;
        this.columns = columns;

        tiles = new Tile[rows][columns];

        setLayout(null);
        setBackground(new Color(25, 29, 32));
        setPreferredSize(new Dimension(900, 900));
    }

    /**
     * Sets the active player.
     *
     * @param playerName player name (<code>String</code>)
     */
    public void setActivePlayer(String playerName) {
        activePlayerName = playerName;

        for (PlacedTile placedTile : visibleTiles) {
            placedTile.look().setActivePlayer(playerName);
        }

        repaint();
    }

    /**
     * Sets the hovered tile.
     *
     * @param point point (<code>Point</code>)
     */
    public void setHoveredTile(Point point) {
        Room room = null;

        if (point != null
                && point.x >= 0
                && point.x < columns
                && point.y >= 0
                && point.y < rows) {

            Tile tile = getTileAt(point.x, point.y);

            room = tile.getRoom();

            if (room == null) {
                room = tile.getAccessibleRoom();
            }
        }

        if (hoveredRoom != room) {
            hoveredRoom = room;
            repaint();
        }
    }

    /**
     * Paints the room hover.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    private void paintRoomHover(Graphics graphics) {
        if (hoveredRoom == null
                || movementAnimator.isRunning()) {
            return;
        }

        int size = calculateTileSize();

        if (size <= 0) {
            return;
        }

        RoomHoverEffect.paint(
                graphics,
                hoveredRoom,
                (getWidth() - columns * size) / 2,
                (getHeight() - rows * size) / 2,
                size
        );
    }

    /**
     * Sets the preview path.
     *
     * @param path path (<code>List&lt;Point&gt;</code>)
     */
    public void setPreviewPath(List<Point> path) {
        if (!highlightMovesEnabled
                || movementAnimator.isRunning()) {

            clearPreviewPath();
            return;
        }

        previewPath = path == null
                ? List.of()
                : path.stream()
                .map(Point::new)
                .toList();

        if (isShowing()) {
            paintImmediately(getVisibleRect());
        } else {
            repaint();
        }
    }

    /**
     * Clears the preview path.
     */
    public void clearPreviewPath() {
        if (previewPath.isEmpty()) {
            return;
        }

        previewPath = List.of();

        repaint();
    }

    /**
     * Paints the path preview.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    private void paintPathPreview(Graphics graphics) {
        if (!highlightMovesEnabled
                || previewPath.size() < 2
                || movementAnimator.isRunning()) {
            return;
        }

        int tileSize = calculateTileSize();

        if (tileSize <= 0) {
            return;
        }

        int startX =
                (getWidth() - columns * tileSize) / 2;

        int startY =
                (getHeight() - rows * tileSize) / 2;

        PathPreviewRenderer.paint(
                graphics,
                previewPath,
                startX,
                startY,
                tileSize
        );
    }

    /**
     * Sets the highlight moves enabled.
     *
     * @param enabled enabled (<code>boolean</code>)
     */
    public void setHighlightMovesEnabled(boolean enabled) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(
                    () -> setHighlightMovesEnabled(enabled)
            );
            return;
        }

        highlightMovesEnabled = enabled;

        if (!enabled) {
            clearPreviewPath();
        }

        for (PlacedTile tile : visibleTiles) {
            tile.look().setHighlightEnabled(enabled);
        }

        repaint();
    }

    /**
     * Reports whether highlight moves enabled applies.
     * Reads <code>highlightMovesEnabled</code>.
     *
     * @return whether highlight moves enabled applies
     */
    public boolean isHighlightMovesEnabled() {
        return highlightMovesEnabled;
    }

    /**
     * Sets the movement animations enabled.
     *
     * @param enabled enabled (<code>boolean</code>)
     */
    public void setMovementAnimationsEnabled(boolean enabled) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(
                    () -> setMovementAnimationsEnabled(enabled)
            );
            return;
        }

        movementAnimationsEnabled = enabled;
    }

    /**
     * Reports whether movement animations enabled applies.
     * Reads <code>movementAnimationsEnabled</code>.
     *
     * @return whether movement animations enabled applies
     */
    public boolean isMovementAnimationsEnabled() {
        return movementAnimationsEnabled;
    }

    /**
     * Performs the animate piece movement operation.
     *
     * @param piece piece (<code>Piece</code>)
     * @param path path (<code>List&lt;Point&gt;</code>)
     * @param onFinished on finished (<code>Runnable</code>)
     */
    public void animatePieceMovement(
            Piece piece,
            List<Point> path,
            Runnable onFinished
    ) {
        if (piece == null
                || !pieces.contains(piece)
                || piece.getOwner() == null
                || piece.getOwner().isEliminated()
                || path == null
                || path.size() < 2
                || movementAnimator.isRunning()) {
            return;
        }

        Point origin = path.getFirst();

        if (piece.getX() != origin.x
                || piece.getY() != origin.y) {
            return;
        }

        clearPreviewPath();

        if (!movementAnimationsEnabled) {
            if (onFinished != null) {
                onFinished.run();
            }

            repaint();
            return;
        }

        animatedPiece = piece;

        animatedPortrait =
                TileAspect.getPlayerPortrait(piece);

        animatedPosition = new Point2D.Double(
                origin.x,
                origin.y
        );

        for (PlacedTile placedTile : visibleTiles) {
            if (placedTile.column() == origin.x
                    && placedTile.row() == origin.y) {

                hiddenTile = placedTile.look();

                hiddenTile.setTokenHidden(true);

                break;
            }
        }

        movementAnimator.animate(
                path,

                position -> {
                    animatedPosition = position;

                    if (isShowing()) {
                        paintImmediately(getVisibleRect());
                    } else {
                        repaint();
                    }
                },

                () -> {
                    clearMovementAnimation();

                    if (onFinished != null) {
                        onFinished.run();
                    }

                    repaint();
                }
        );
    }

    /**
     * Clears the movement animation.
     */
    private void clearMovementAnimation() {
        if (hiddenTile != null) {
            hiddenTile.setTokenHidden(false);
        }

        hiddenTile = null;
        animatedPiece = null;
        animatedPosition = null;
        animatedPortrait = null;

        repaint();
    }

    /**
     * Reports whether movement animating applies.
     * Delegates to <code>movementAnimator.isRunning</code>.
     *
     * @return whether movement animating applies
     */
    public boolean isMovementAnimating() {
        return movementAnimator.isRunning();
    }

    /**
     * Reports whether optimized drawing enabled applies.
     *
     * @return whether optimized drawing enabled applies
     */
    @Override
    public boolean isOptimizedDrawingEnabled() {
        return false;
    }

    /**
     * Cancels the movement animation.
     */
    public void cancelMovementAnimation() {
        movementAnimator.stop();

        clearMovementAnimation();
        clearPreviewPath();
    }

    /**
     * Paints the children.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override
    protected void paintChildren(Graphics graphics) {
        super.paintChildren(graphics);

        paintRoomHover(graphics);
        paintPathPreview(graphics);
        paintAnimatedPiece(graphics);
        paintPlayerFocus(graphics);
    }

    /**
     * Paints the animated piece.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    private void paintAnimatedPiece(Graphics graphics) {
        if (animatedPiece == null
                || animatedPosition == null
                || animatedPiece.getOwner() == null
                || animatedPiece.getOwner().isEliminated()) {
            return;
        }

        int tileSize = calculateTileSize();

        if (tileSize <= 0) {
            return;
        }

        int startX =
                (getWidth() - columns * tileSize) / 2;

        int startY =
                (getHeight() - rows * tileSize) / 2;

        int margin = Math.max(3, tileSize / 12);
        int tokenSize = tileSize - margin * 2;

        int pixelX =
                startX
                        + (int) Math.round(
                        animatedPosition.x * tileSize
                )
                        + margin;

        int pixelY =
                startY
                        + (int) Math.round(
                        animatedPosition.y * tileSize
                )
                        + margin;

        boolean active =
                activePlayerName != null
                        && Objects.equals(
                        animatedPiece.getOwner().getName(),
                        activePlayerName
                );

        PlayerTokenRenderer.paint(
                graphics,
                pixelX,
                pixelY,
                tokenSize,
                animatedPiece.getColor(),
                animatedPortrait,
                active
        );
    }

    /**
     * Reports whether painting origin applies.
     *
     * @return whether painting origin applies
     */
    @Override
    protected boolean isPaintingOrigin() {
        return true;
    }

    /**
     * Checks the tile entrance.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @return the resulting <code>Room</code> value
     */
    public Room checkTileEntrance(int x, int y) {
        return getTileAt(x, y).getAccessibleRoom();
    }

    /**
     * Checks the is tile disabled.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @return the result of the check
     */
    public boolean checkIsTileDisabled(int x, int y) {
        return getTileAt(x, y).isDisabled();
    }

    /**
     * Reports whether inside board applies.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @return whether inside board applies
     */
    private boolean isInsideBoard(int x, int y) {
        return x >= 0
                && x < columns
                && y >= 0
                && y < rows;
    }

    /**
     * Reports whether valid destination applies.
     *
     * @param tile tile (<code>Tile</code>)
     * @return whether valid destination applies
     */
    private boolean isValidDestination(Tile tile) {
        return tile != null
                && (!tile.isDisabled()
                || tile.isRoomPosition());
    }

    /**
     * Checks whether this object can move piece.
     *
     * @param piece piece (<code>Piece</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @return whether the requested move piece operation is possible
     */
    public boolean canMovePiece(
            Piece piece,
            int x,
            int y
    ) {
        if (piece == null
                || piece.getOwner() == null
                || piece.getOwner().isEliminated()
                || !pieces.contains(piece)
                || !isInsideBoard(x, y)) {
            return false;
        }

        int pieceX = piece.getX();
        int pieceY = piece.getY();

        if (!isInsideBoard(pieceX, pieceY)) {
            return false;
        }

        Tile origin = tiles[pieceY][pieceX];

        if (origin.getPieceOnThisTile() != piece) {
            return false;
        }

        Tile destination = tiles[y][x];

        if (!isValidDestination(destination)) {
            return false;
        }

        Piece occupyingPiece =
                destination.getPieceOnThisTile();

        return occupyingPiece == null
                || occupyingPiece == piece;
    }

    /**
     * Adds the entrance listener.
     * Delegates to <code>entranceListeners.add</code>.
     *
     * @param listener listener to use for notifications
     */
    public void addEntranceListener(ActionListener listener) {
        entranceListeners.add(
                Objects.requireNonNull(listener)
        );
    }

    /**
     * Removes the entrance listener.
     * Delegates to <code>entranceListeners.remove</code>.
     *
     * @param listener listener to use for notifications
     */
    public void removeEntranceListener(ActionListener listener) {
        entranceListeners.remove(listener);
    }

    /**
     * Notifies the entrance.
     *
     * @param destination destination (<code>Tile</code>)
     */
    private void notifyEntrance(Tile destination) {
        if (!destination.givesAccessToRoom()
                || destination.getPieceOnThisTile() == null) {
            return;
        }

        ActionEvent event = new ActionEvent(
                destination,
                ActionEvent.ACTION_PERFORMED,
                "ENTRANCE"
        );

        for (ActionListener listener :
                List.copyOf(entranceListeners)) {

            listener.actionPerformed(event);
        }
    }

    /**
     * Moves the piece.
     *
     * @param piece piece (<code>Piece</code>)
     * @param xorigin xorigin (<code>int</code>)
     * @param yorigin yorigin (<code>int</code>)
     * @param xdestination xdestination (<code>int</code>)
     * @param ydestination ydestination (<code>int</code>)
     */
    public void movePiece(
            Piece piece,
            int xorigin,
            int yorigin,
            int xdestination,
            int ydestination
    ) {
        if (piece == null) {
            throw new IllegalArgumentException(
                    "Piece cannot be null."
            );
        }

        if (piece.getOwner() == null
                || piece.getOwner().isEliminated()
                || !pieces.contains(piece)) {

            throw new IllegalStateException(
                    "An eliminated or removed piece cannot move."
            );
        }

        Tile origin = getTileAt(
                xorigin,
                yorigin
        );

        Tile destination = getTileAt(
                xdestination,
                ydestination
        );

        if (origin.getPieceOnThisTile() != piece
                || piece.getX() != xorigin
                || piece.getY() != yorigin) {

            throw new IllegalArgumentException(
                    "Piece is not at the supplied origin tile."
            );
        }

        if (!isValidDestination(destination)) {
            throw new IllegalArgumentException(
                    "Destination tile is disabled."
            );
        }

        if (destination.getPieceOnThisTile() != null
                && destination.getPieceOnThisTile() != piece) {

            throw new IllegalArgumentException(
                    "Destination tile is occupied."
            );
        }

        // A valid path may leave and reenter the same room.
        if (origin == destination) {
            repaint();
            return;
        }

        boolean leavingRoom =
                origin.isRoomPosition()
                        && origin.getRoom()
                        == destination.getAccessibleRoom();

        origin.setPieceOnThisTile(null);
        destination.setPieceOnThisTile(piece);

        piece.setPosition(
                xdestination,
                ydestination
        );

        repaint();

        if (!leavingRoom) {
            notifyEntrance(destination);
        }
    }

    /**
     * Performs the enter room operation.
     *
     * @param piece piece (<code>Piece</code>)
     * @param room room (<code>Room</code>)
     */
    public void enterRoom(
            Piece piece,
            Room room
    ) {
        if (piece == null || room == null) {
            throw new IllegalArgumentException(
                    "Piece and room cannot be null."
            );
        }

        if (piece.getOwner() == null
                || piece.getOwner().isEliminated()
                || !pieces.contains(piece)) {

            throw new IllegalStateException(
                    "An eliminated or removed piece cannot enter a room."
            );
        }

        Tile origin = getTileAt(
                piece.getX(),
                piece.getY()
        );

        if (origin.getPieceOnThisTile() != piece) {
            throw new IllegalArgumentException(
                    "Piece is not on its recorded tile."
            );
        }

        Room.Cell destinationCell =
                findEmptyRoomPosition(room);

        if (destinationCell == null) {
            throw new IllegalStateException(
                    "No empty blue tile is available in room '"
                            + room.getName()
                            + "'."
            );
        }

        Tile destination = getTileAt(
                destinationCell.column(),
                destinationCell.row()
        );

        origin.setPieceOnThisTile(null);
        destination.setPieceOnThisTile(piece);

        piece.setPosition(
                destinationCell.column(),
                destinationCell.row()
        );

        repaint();
    }

    /**
     * Removes the piece.
     *
     * @param piece piece (<code>Piece</code>)
     */
    public void removePiece(Piece piece) {
        if (piece == null) {
            return;
        }

        if (animatedPiece == piece) {
            cancelMovementAnimation();
        }

        // Clear only tiles occupied by this exact piece.
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {

                Tile tile = tiles[row][column];

                if (tile != null
                        && tile.getPieceOnThisTile() == piece) {

                    tile.setPieceOnThisTile(null);
                }
            }
        }

        pieces.remove(piece);

        if (piece.getOwner() != null) {
            String playerName =
                    piece.getOwner().getName();

            if (Objects.equals(
                    activePlayerName,
                    playerName
            )) {
                setActivePlayer(null);
            }

            if (Objects.equals(
                    playerFocusName,
                    playerName
            )) {
                clearPlayerFocusEffect();
            }
        }

        clearPreviewPath();

        repaint();
    }

    /**
     * Returns the tile at.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @return the tile at
     */
    @Override
    public Tile getTileAt(int x, int y) {
        validateCoordinates(x, y);

        return tiles[y][x];
    }

    /**
     * Returns the result of the pixel to tile operation.
     *
     * @param pixel pixel (<code>Point</code>)
     * @return the resulting <code>Point</code> value
     */
    public Point pixelToTile(Point pixel) {
        if (pixel == null) {
            return null;
        }

        int size = calculateTileSize();

        if (size <= 0) {
            return null;
        }

        int left =
                (getWidth() - columns * size) / 2;

        int top =
                (getHeight() - rows * size) / 2;

        int dx = pixel.x - left;
        int dy = pixel.y - top;

        if (dx < 0
                || dy < 0
                || dx >= columns * size
                || dy >= rows * size) {
            return null;
        }

        return new Point(
                dx / size,
                dy / size
        );
    }

    /**
     * Sets the reachable tiles.
     *
     * @param points points (<code>Set&lt;Point&gt;</code>)
     */
    public void setReachableTiles(Set<Point> points) {
        Set<Point> safe =
                points == null
                        ? Set.of()
                        : points;

        for (PlacedTile tile : visibleTiles) {

            tile.look().setReachable(
                    safe.contains(
                            new Point(
                                    tile.column(),
                                    tile.row()
                            )
                    )
            );
        }
    }

    /**
     * Returns the rooms.
     * Delegates to <code>List.copyOf</code>.
     *
     * @return the rooms
     */
    public List<Room> getRooms() {
        return List.copyOf(rooms);
    }

    /**
     * Returns the pieces array.
     *
     * @return the pieces array
     */
    public Piece[][] getPiecesArray() {
        Piece[][] boardPieces =
                new Piece[rows][columns];

        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {

                boardPieces[row][column] =
                        tiles[row][column]
                                .getPieceOnThisTile();
            }
        }

        return boardPieces;
    }

    /**
     * Returns the piece list.
     * Delegates to <code>List.copyOf</code>.
     *
     * @return the piece list
     */
    public List<Piece> getPieceList() {
        return List.copyOf(pieces);
    }

    /**
     * Creates the rooms.
     *
     * @param rawRooms raw rooms (<code>RawRoom[]</code>)
     */
    private void createRooms(RawRoom[] rawRooms) {
        for (RawRoom rawRoom : rawRooms) {

            if (rawRoom == null) {
                throw new IllegalArgumentException(
                        "Raw rooms cannot contain null."
                );
            }

            int[] area = rawRoom.area();

            if (area == null || area.length != 4) {
                throw new IllegalArgumentException(
                        "Room area must contain x, y, width and height."
                );
            }

            Room room = new Room(
                    rawRoom.name()
            ).occupyRectangle(
                    area[0],
                    area[1],
                    area[2],
                    area[3]
            );

            for (Point ignoredPoint :
                    rawRoom.ignoredPoints()) {

                room.free(
                        ignoredPoint.x,
                        ignoredPoint.y
                );
            }

            for (Point[] entrance :
                    rawRoom.entrance()) {

                Room.Cell[] entranceCells =
                        new Room.Cell[entrance.length];

                for (int i = 0; i < entrance.length; i++) {

                    entranceCells[i] = new Room.Cell(
                            entrance[i].x,
                            entrance[i].y
                    );
                }

                room.addEntrance(entranceCells);
            }

            for (Point position :
                    rawRoom.playerPositions()) {

                room.addPlayerPosition(
                        position.x,
                        position.y
                );
            }

            rooms.add(room);
        }
    }

    /**
     * Creates the board.
     */
    private void createBoard() {
        Map<Room.Cell, Room> roomByCell =
                new HashMap<>();

        Map<Room.Cell, Room> roomByEntranceCell =
                new HashMap<>();

        Map<Room.Cell, Room> roomByPlayerPosition =
                new HashMap<>();

        for (Room room : rooms) {

            mapRoomCells(
                    room,
                    roomByCell
            );

            mapEntranceCells(
                    room,
                    roomByEntranceCell
            );

            mapPlayerPositions(
                    room,
                    roomByPlayerPosition
            );
        }

        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {

                Room.Cell cell =
                        new Room.Cell(column, row);

                Room room =
                        roomByCell.get(cell);

                Room accessibleRoom =
                        roomByEntranceCell.get(cell);

                Room positionRoom =
                        roomByPlayerPosition.get(cell);

                Tile tile = new Tile(
                        null,
                        accessibleRoom
                );

                if (room != null) {
                    tile.setDisabled(true);
                    tile.setRoom(room);
                }

                if (positionRoom != null) {
                    tile.setRoom(positionRoom);
                    tile.setRoomPosition(true);
                }

                tiles[row][column] = tile;

                if (room == null) {

                    TileAspect tileLook =
                            new TileAspect(tile);

                    if (tile.givesAccessToRoom()) {

                        tileLook.setTileColor(
                                new Color(150, 65, 60)
                        );
                    }

                    JPanel container =
                            new MarbleTilePanel(tileLook);

                    add(container);

                    visibleTiles.add(
                            new PlacedTile(
                                    tileLook,
                                    container,
                                    column,
                                    row
                            )
                    );
                }

                if (positionRoom != null) {

                    TileAspect tileLook =
                            new TileAspect(tile);

                    tileLook.setTileColor(
                            new Color(55, 105, 125)
                    );

                    roomPositionTiles.add(
                            new PlacedTile(
                                    tileLook,
                                    tileLook,
                                    column,
                                    row
                            )
                    );
                }
            }
        }

        for (Room room : rooms) {

            if (room.getOccupiedCells().isEmpty()) {
                continue;
            }

            RoomsLook roomLook =
                    new RoomsLook(room);

            add(roomLook);

            roomLooks.add(roomLook);
        }

        for (PlacedTile tile : roomPositionTiles) {

            add(tile.container());

            setComponentZOrder(
                    tile.container(),
                    0
            );

            visibleTiles.add(tile);
        }
    }

    /**
     * Performs the place pieces operation.
     *
     * @param rawPieces raw pieces (<code>RawPiece[]</code>)
     */
    private void placePieces(RawPiece[] rawPieces) {
        for (RawPiece rawPiece : rawPieces) {

            if (rawPiece == null
                    || rawPiece.piece() == null) {

                throw new IllegalArgumentException(
                        "Raw pieces and their pieces cannot be null."
                );
            }

            Piece piece = rawPiece.piece();

            if (piece.getOwner() != null
                    && piece.getOwner().isEliminated()) {
                continue;
            }

            if (pieces.contains(piece)) {
                throw new IllegalArgumentException(
                        "A piece cannot be placed more than once."
                );
            }

            Tile tile = getTileAt(
                    rawPiece.x(),
                    rawPiece.y()
            );

            if (tile.getPieceOnThisTile() != null) {

                throw new IllegalArgumentException(
                        "Two pieces cannot occupy the same tile."
                );
            }

            if (!isValidDestination(tile)) {

                throw new IllegalArgumentException(
                        "A piece cannot start on a disabled non-room-position tile."
                );
            }

            tile.setPieceOnThisTile(piece);

            piece.setPosition(
                    rawPiece.x(),
                    rawPiece.y()
            );

            pieces.add(piece);
        }
    }

    /**
     * Performs the map room cells operation.
     *
     * @param room room (<code>Room</code>)
     * @param roomByCell room by cell (<code>Map&lt;Room.Cell, Room&gt;</code>)
     */
    private void mapRoomCells(
            Room room,
            Map<Room.Cell, Room> roomByCell
    ) {
        for (Room.Cell cell :
                room.getOccupiedCells()) {

            validateRoomCell(room, cell);

            Room previousRoom =
                    roomByCell.putIfAbsent(cell, room);

            if (previousRoom != null) {

                throw new IllegalArgumentException(
                        "Rooms '"
                                + previousRoom.getName()
                                + "' and '"
                                + room.getName()
                                + "' overlap at grid cell ("
                                + cell.column()
                                + ", "
                                + cell.row()
                                + ")."
                );
            }
        }
    }

    /**
     * Performs the map entrance cells operation.
     *
     * @param room room (<code>Room</code>)
     * @param roomByEntranceCell room by entrance cell (<code>Map&lt;Room.Cell, Room&gt;</code>)
     */
    private void mapEntranceCells(
            Room room,
            Map<Room.Cell, Room> roomByEntranceCell
    ) {
        for (List<Room.Cell> entrance :
                room.getEntrances()) {

            for (Room.Cell cell : entrance) {

                validateRoomCell(room, cell);

                Room previousRoom =
                        roomByEntranceCell.putIfAbsent(
                                cell,
                                room
                        );

                if (previousRoom != null
                        && previousRoom != room) {

                    throw new IllegalArgumentException(
                            "Rooms '"
                                    + previousRoom.getName()
                                    + "' and '"
                                    + room.getName()
                                    + "' use the same entrance tile ("
                                    + cell.column()
                                    + ", "
                                    + cell.row()
                                    + ")."
                    );
                }
            }
        }
    }

    /**
     * Performs the map player positions operation.
     *
     * @param room room (<code>Room</code>)
     * @param roomByPlayerPosition room by player position (<code>Map&lt;Room.Cell, Room&gt;</code>)
     */
    private void mapPlayerPositions(
            Room room,
            Map<Room.Cell, Room> roomByPlayerPosition
    ) {
        for (Room.Cell cell :
                room.getPlayerPositions()) {

            validateRoomCell(room, cell);

            if (!room.occupies(
                    cell.column(),
                    cell.row()
            )) {

                throw new IllegalArgumentException(
                        "Player position ("
                                + cell.column()
                                + ", "
                                + cell.row()
                                + ") is not inside room '"
                                + room.getName()
                                + "'."
                );
            }

            Room previousRoom =
                    roomByPlayerPosition.putIfAbsent(
                            cell,
                            room
                    );

            if (previousRoom != null
                    && previousRoom != room) {

                throw new IllegalArgumentException(
                        "Rooms '"
                                + previousRoom.getName()
                                + "' and '"
                                + room.getName()
                                + "' use the same player position ("
                                + cell.column()
                                + ", "
                                + cell.row()
                                + ")."
                );
            }
        }
    }

    /**
     * Finds the empty room position.
     *
     * @param room room (<code>Room</code>)
     * @return the resulting <code>Room.Cell</code> value
     */
    private Room.Cell findEmptyRoomPosition(Room room) {
        if (!rooms.contains(room)) {
            throw new IllegalArgumentException(
                    "Room does not belong to this board."
            );
        }

        for (Room.Cell cell :
                room.getPlayerPositions()) {

            Tile tile = getTileAt(
                    cell.column(),
                    cell.row()
            );

            if (tile.getPieceOnThisTile() == null) {
                return cell;
            }
        }

        return null;
    }

    /**
     * Validates the room cell.
     *
     * @param room room (<code>Room</code>)
     * @param cell cell (<code>Room.Cell</code>)
     */
    private void validateRoomCell(
            Room room,
            Room.Cell cell
    ) {
        if (!isInsideBoard(
                cell.column(),
                cell.row()
        )) {

            throw new IllegalArgumentException(
                    "Room '"
                            + room.getName()
                            + "' uses grid cell ("
                            + cell.column()
                            + ", "
                            + cell.row()
                            + ") outside the "
                            + columns
                            + "x"
                            + rows
                            + " board."
            );
        }
    }

    /**
     * Validates the coordinates.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    private void validateCoordinates(int x, int y) {
        if (!isInsideBoard(x, y)) {

            throw new IllegalArgumentException(
                    "Tile coordinates ("
                            + x
                            + ", "
                            + y
                            + ") are outside the "
                            + columns
                            + "x"
                            + rows
                            + " board."
            );
        }
    }

    /**
     * Sets the tile size.
     *
     * @param tileSize tile size (<code>int</code>)
     */
    public void setTileSize(int tileSize) {
        if (tileSize <= 0) {
            throw new IllegalArgumentException(
                    "Tile size must be positive."
            );
        }

        if (fixedTileSize == tileSize) {
            return;
        }

        fixedTileSize = tileSize;

        setPreferredSize(
                new Dimension(
                        columns * tileSize + FRAME_MARGIN * 2,
                        rows * tileSize + FRAME_MARGIN * 2
                )
        );

        revalidate();
        repaint();
    }

    /**
     * Calculates the tile size.
     *
     * @return the resulting <code>int</code> value
     */
    private int calculateTileSize() {
        if (fixedTileSize > 0) {
            return fixedTileSize;
        }

        int width = Math.max(
                0,
                getWidth() - FRAME_MARGIN * 2
        );

        int height = Math.max(
                0,
                getHeight() - FRAME_MARGIN * 2
        );

        return Math.min(
                width / columns,
                height / rows
        );
    }

    /**
     * Performs the do layout operation.
     */
    @Override
    public void doLayout() {
        super.doLayout();

        int tileSize = calculateTileSize();

        if (tileSize <= 0) {
            return;
        }

        int startX =
                (getWidth() - columns * tileSize) / 2;

        int startY =
                (getHeight() - rows * tileSize) / 2;

        for (PlacedTile tile : visibleTiles) {

            int x =
                    startX
                            + tile.column() * tileSize;

            int y =
                    startY
                            + tile.row() * tileSize;

            tile.container().setBounds(
                    x,
                    y,
                    tileSize,
                    tileSize
            );

            tile.look().setGridLineThickness(
                    Math.max(
                            1,
                            tileSize / 25
                    )
            );

            if (tile.container()
                    instanceof MarbleTilePanel marblePanel) {

                marblePanel.doLayout();
            }
        }

        for (RoomsLook roomLook : roomLooks) {

            roomLook.placeOnGrid(
                    startX,
                    startY,
                    tileSize,
                    tileSize
            );
        }

        repaint();
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        int tileSize = calculateTileSize();

        if (tileSize <= 0) {
            return;
        }

        int boardWidth = columns * tileSize;
        int boardHeight = rows * tileSize;

        int startX =
                (getWidth() - boardWidth) / 2;

        int startY =
                (getHeight() - boardHeight) / 2;

        Graphics2D g2 =
                (Graphics2D) graphics.create();

        try {
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setRenderingHint(
                    RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY
            );

            g2.clipRect(
                    0,
                    0,
                    getWidth(),
                    getHeight()
            );

            paintAntiqueWoodTable(
                    g2,
                    startX,
                    startY,
                    boardWidth,
                    boardHeight,
                    tileSize
            );

            g2.setColor(Color.BLACK);

            g2.setStroke(
                    new BasicStroke(
                            Math.max(
                                    2.0f,
                                    tileSize / 10.0f
                            )
                    )
            );

            g2.drawRect(
                    startX,
                    startY,
                    boardWidth,
                    boardHeight
            );

        } finally {
            g2.dispose();
        }
    }

    /**
     * Paints the antique wood table.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param boardX board x (<code>int</code>)
     * @param boardY board y (<code>int</code>)
     * @param boardWidth board width (<code>int</code>)
     * @param boardHeight board height (<code>int</code>)
     * @param tileSize tile size (<code>int</code>)
     */
    private void paintAntiqueWoodTable(
            Graphics2D g2,
            int boardX,
            int boardY,
            int boardWidth,
            int boardHeight,
            int tileSize
    ) {
        int paddingX = FRAME_MARGIN - 5;
        int paddingTop = FRAME_MARGIN - 5;
        int paddingBottom = FRAME_MARGIN - 5;

        int tableX = boardX - paddingX;
        int tableY = boardY - paddingTop;

        int tableWidth =
                boardWidth + paddingX * 2;

        int tableHeight =
                boardHeight
                        + paddingTop
                        + paddingBottom;

        int arc =
                Math.max(
                        28,
                        tileSize + 10
                );

        RoundRectangle2D tableShape =
                new RoundRectangle2D.Double(
                        tableX,
                        tableY,
                        tableWidth,
                        tableHeight,
                        arc,
                        arc
                );

        RoundRectangle2D innerTopShape =
                new RoundRectangle2D.Double(
                        tableX + 10,
                        tableY + 10,
                        tableWidth - 20,
                        tableHeight - 20,
                        arc - 8,
                        arc - 8
                );

        g2.setColor(
                new Color(0, 0, 0, 55)
        );

        g2.fill(
                new RoundRectangle2D.Double(
                        tableX + 4,
                        tableY + 4,
                        tableWidth,
                        tableHeight,
                        arc,
                        arc
                )
        );

        Paint oldPaint = g2.getPaint();

        g2.setPaint(
                new GradientPaint(
                        tableX,
                        tableY,
                        new Color(78, 46, 24),
                        tableX,
                        tableY + tableHeight,
                        new Color(42, 23, 11)
                )
        );

        g2.fill(tableShape);

        g2.setPaint(
                new GradientPaint(
                        tableX,
                        tableY,
                        new Color(120, 74, 40),
                        tableX,
                        tableY + tableHeight,
                        new Color(82, 48, 25)
                )
        );

        g2.fill(innerTopShape);

        Shape previousClip = g2.getClip();

        g2.clip(innerTopShape);

        int plankCount = 8;

        double plankWidth =
                (double) tableWidth / plankCount;

        for (int i = 0; i < plankCount; i++) {

            int x =
                    (int) Math.round(
                            tableX + i * plankWidth
                    );

            int width =
                    (int) Math.ceil(plankWidth);

            Color plankColor =
                    i % 2 == 0
                            ? new Color(134, 84, 47, 145)
                            : new Color(105, 63, 35, 135);

            g2.setColor(plankColor);

            g2.fillRect(
                    x,
                    tableY,
                    width,
                    tableHeight
            );

            g2.setColor(
                    new Color(255, 235, 205, 28)
            );

            g2.drawLine(
                    x + width / 3,
                    tableY + 8,
                    x + width / 3,
                    tableY + tableHeight - 8
            );

            g2.setColor(
                    new Color(60, 30, 14, 35)
            );

            g2.drawLine(
                    x + (width * 2) / 3,
                    tableY + 10,
                    x + (width * 2) / 3,
                    tableY + tableHeight - 10
            );
        }

        g2.setClip(previousClip);

        g2.setColor(
                new Color(255, 235, 205, 30)
        );

        g2.fillRoundRect(
                tableX + 14,
                tableY + 14,
                tableWidth - 28,
                Math.max(24, tableHeight / 6),
                arc - 10,
                arc - 10
        );

        g2.setColor(
                new Color(58, 31, 15)
        );

        g2.setStroke(
                new BasicStroke(
                        Math.min(
                                6f,
                                Math.max(3f, tileSize / 7f)
                        )
                )
        );

        g2.draw(tableShape);

        g2.setColor(
                new Color(170, 120, 72, 130)
        );

        g2.setStroke(
                new BasicStroke(
                        Math.max(
                                2f,
                                tileSize / 12f
                        )
                )
        );

        g2.draw(innerTopShape);

        g2.setPaint(oldPaint);
    }

    /**
     * Finds the focus piece.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>Piece</code> value
     */
    private Piece findFocusPiece(String name) {
        if (name == null) {
            return null;
        }

        if (animatedPiece != null
                && animatedPiece.getOwner() != null
                && !animatedPiece.getOwner().isEliminated()
                && name.equalsIgnoreCase(
                animatedPiece.getOwner().getName()
        )) {

            return animatedPiece;
        }

        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {

                Tile tile = tiles[row][column];

                Piece piece =
                        tile == null
                                ? null
                                : tile.getPieceOnThisTile();

                if (piece != null
                        && piece.getOwner() != null
                        && !piece.getOwner().isEliminated()
                        && name.equalsIgnoreCase(
                        piece.getOwner().getName()
                )) {

                    return piece;
                }
            }
        }

        return null;
    }

    /**
     * Returns the result of the focus point operation.
     *
     * @param piece piece (<code>Piece</code>)
     * @return the resulting <code>Point</code> value
     */
    private Point focusPoint(Piece piece) {
        if (piece == null) {
            return null;
        }

        int size = calculateTileSize();

        if (size <= 0) {
            return null;
        }

        double column = piece.getX();
        double row = piece.getY();

        if (piece == animatedPiece
                && animatedPosition != null) {

            column = animatedPosition.x;
            row = animatedPosition.y;
        }

        if (column < 0
                || row < 0
                || column >= columns
                || row >= rows) {
            return null;
        }

        return new Point(
                (int) Math.round(
                        (getWidth() - columns * size) / 2
                                + (column + 0.5) * size
                ),

                (int) Math.round(
                        (getHeight() - rows * size) / 2
                                + (row + 0.5) * size
                )
        );
    }

    /** Identify the actual piece by its match ID, not its display name. */
    public Point findPlayerFocusPointById(int playerId) {
        for (Piece piece : pieces) {
            if (piece.getOwner() != null && !piece.getOwner().isEliminated()
                    && piece.getOwner().getPlayerID() == playerId) {
                return focusPoint(piece);
            }
        }
        return null;
    }

    /**
     * Finds the player focus point.
     * Delegates to <code>focusPoint</code>.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>Point</code> value
     */
    public Point findPlayerFocusPoint(String name) {
        return focusPoint(
                findFocusPiece(name)
        );
    }

    /**
     * Sets the player focus effect.
     *
     * @param name name (<code>String</code>)
     * @param progress progress (<code>double</code>)
     */
    public void setPlayerFocusEffect(
            String name,
            double progress
    ) {
        if (name == null) {
            clearPlayerFocusEffect();
            return;
        }

        if (!Objects.equals(playerFocusName, name)
                || progress < playerFocusPulse) {

            playerFocusVisualStartedAt =
                    System.nanoTime();
        }

        playerFocusName = name;

        playerFocusPulse =
                Math.max(
                        0.0,
                        Math.min(1.0, progress)
                );

        repaint(getVisibleRect());
    }

    /**
     * Clears the player focus effect.
     */
    public void clearPlayerFocusEffect() {
        if (playerFocusName == null) {
            return;
        }

        playerFocusName = null;
        playerFocusPulse = 0.0;
        playerFocusVisualStartedAt = 0L;

        repaint(getVisibleRect());
    }

    /**
     * Paints the player focus.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    private void paintPlayerFocus(Graphics graphics) {
        Piece piece =
                findFocusPiece(playerFocusName);

        Point center = focusPoint(piece);

        if (piece == null || center == null) {
            return;
        }

        int tileSize = calculateTileSize();

        java.awt.Rectangle visible =
                getVisibleRect();

        double elapsed =
                (System.nanoTime()
                        - playerFocusVisualStartedAt)
                        / 1_000_000.0;

        PlayerFocusBubble.paintAtmosphere(
                graphics,
                visible,
                center,
                tileSize,
                playerFocusPulse,
                elapsed
        );

        paintCameraFocus(
                graphics,
                center.x,
                center.y,
                tileSize,
                piece.getColor(),
                playerFocusPulse
        );

        PlayerFocusBubble.paint(
                graphics,
                visible,
                center,
                tileSize,
                playerFocusName,
                playerFocusPulse
        );
    }

    /**
     * Paints the camera focus.
     *
     * @param graphics graphics (<code>Graphics</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param tileSize tile size (<code>int</code>)
     * @param color color (<code>Color</code>)
     * @param progress progress (<code>double</code>)
     */
    private static void paintCameraFocus(
            Graphics graphics,
            int x,
            int y,
            int tileSize,
            Color color,
            double progress
    ) {
        if (tileSize <= 0
                || !Double.isFinite(progress)
                || progress >= 1.0) {
            return;
        }

        progress =
                Math.max(0.0, progress);

        Color tint =
                color == null
                        ? new Color(214, 179, 113)
                        : color;

        Graphics2D g =
                (Graphics2D) graphics.create();

        try {
            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            float fade =
                    (float) Math.min(
                            1.0,
                            (1.0 - progress) * 2.5
                    );

            float radius =
                    Math.max(
                            6f,
                            tileSize * 1.45f
                    );

            g.setPaint(
                    new java.awt.RadialGradientPaint(
                            x,
                            y,
                            radius,
                            new float[]{
                                    0f,
                                    .55f,
                                    1f
                            },
                            new Color[]{
                                    new Color(
                                            tint.getRed(),
                                            tint.getGreen(),
                                            tint.getBlue(),
                                            0
                                    ),
                                    new Color(
                                            tint.getRed(),
                                            tint.getGreen(),
                                            tint.getBlue(),
                                            (int) (70 * fade)
                                    ),
                                    new Color(
                                            tint.getRed(),
                                            tint.getGreen(),
                                            tint.getBlue(),
                                            0
                                    )
                            }
                    )
            );

            g.fill(
                    new java.awt.geom.Ellipse2D.Double(
                            x - radius,
                            y - radius,
                            radius * 2,
                            radius * 2
                    )
            );

            for (int i = 0; i < 2; i++) {

                double phase =
                        progress * 2.0
                                - i * .38;

                if (phase < 0) {
                    continue;
                }

                phase %= 1.0;

                double r =
                        tileSize
                                * (.62 + phase * .88);

                int alpha =
                        (int) (
                                200
                                        * (1.0 - phase)
                                        * fade
                        );

                g.setColor(
                        new Color(
                                tint.getRed(),
                                tint.getGreen(),
                                tint.getBlue(),
                                alpha
                        )
                );

                g.setStroke(
                        new BasicStroke(
                                Math.max(
                                        1.4f,
                                        tileSize * .065f
                                )
                        )
                );

                g.draw(
                        new java.awt.geom.Ellipse2D.Double(
                                x - r,
                                y - r,
                                2 * r,
                                2 * r
                        )
                );
            }

            double inner =
                    tileSize * .55;

            g.setColor(
                    new Color(
                            244,
                            215,
                            164,
                            (int) (210 * fade)
                    )
            );

            g.setStroke(
                    new BasicStroke(
                            Math.max(
                                    1.2f,
                                    tileSize * .045f
                            )
                    )
            );

            g.draw(
                    new java.awt.geom.Ellipse2D.Double(
                            x - inner,
                            y - inner,
                            inner * 2,
                            inner * 2
                    )
            );

        } finally {
            g.dispose();
        }
    }
}