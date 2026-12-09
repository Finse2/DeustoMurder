package model.board;

import model.Piece;
import model.Room;

/**
 * Represents the tile.
 */
public class Tile {

    /** Piece on this tile stored as <code>Piece</code>. */
    private Piece pieceOnThisTile;
    /** Disabled stored as <code>boolean</code>. */
    private boolean disabled;
    /** Accessible room stored as <code>Room</code>. */
    private Room accessibleRoom;
    /** Room stored as <code>Room</code>. */
    private Room room;
    /** Room position stored as <code>boolean</code>. */
    private boolean roomPosition;

    /**
     * Creates a new <code>Tile</code>.
     *
     * @param pieceOnThisTile piece on this tile (<code>Piece</code>)
     */
    public Tile(Piece pieceOnThisTile) {
        this(pieceOnThisTile, null);
    }

    /**
     * Creates a new <code>Tile</code>.
     *
     * @param pieceOnThisTile piece on this tile (<code>Piece</code>)
     * @param accessibleRoom accessible room (<code>Room</code>)
     */
    public Tile(Piece pieceOnThisTile, Room accessibleRoom) {
        this.pieceOnThisTile = pieceOnThisTile;
        this.accessibleRoom = accessibleRoom;
    }

    /**
     * Returns the piece on this tile.
     * Reads <code>pieceOnThisTile</code>.
     *
     * @return the piece on this tile
     */
    public Piece getPieceOnThisTile() {
        return pieceOnThisTile;
    }

    /**
     * Sets the piece on this tile.
     * Updates <code>this.pieceOnThisTile</code>.
     *
     * @param pieceOnThisTile piece on this tile (<code>Piece</code>)
     */
    public void setPieceOnThisTile(Piece pieceOnThisTile) {
        this.pieceOnThisTile = pieceOnThisTile;
    }

    /**
     * Reports whether disabled applies.
     * Reads <code>disabled</code>.
     *
     * @return whether disabled applies
     */
    public boolean isDisabled() {
        return disabled;
    }

    /**
     * Sets the disabled.
     * Updates <code>this.disabled</code>.
     *
     * @param disabled disabled (<code>boolean</code>)
     */
    public void setDisabled(boolean disabled) {
        this.disabled = disabled;
    }

    /**
     * Returns the accessible room.
     * Reads <code>accessibleRoom</code>.
     *
     * @return the accessible room
     */
    public Room getAccessibleRoom() {
        return accessibleRoom;
    }

    /**
     * Sets the accessible room.
     * Updates <code>this.accessibleRoom</code>.
     *
     * @param accessibleRoom accessible room (<code>Room</code>)
     */
    public void setAccessibleRoom(Room accessibleRoom) {
        this.accessibleRoom = accessibleRoom;
    }

    /**
     * Returns the result of the gives access to room operation.
     *
     * @return the result of the check
     */
    public boolean givesAccessToRoom() {
        return accessibleRoom != null;
    }

    /**
     * Returns the room.
     * Reads <code>room</code>.
     *
     * @return the room
     */
    public Room getRoom() {
        return room;
    }

    /**
     * Sets the room.
     * Updates <code>this.room</code>.
     *
     * @param room room (<code>Room</code>)
     */
    public void setRoom(Room room) {
        this.room = room;
    }

    /**
     * Reports whether room position applies.
     * Reads <code>roomPosition</code>.
     *
     * @return whether room position applies
     */
    public boolean isRoomPosition() {
        return roomPosition;
    }

    /**
     * Sets the room position.
     * Updates <code>this.roomPosition</code>.
     *
     * @param roomPosition room position (<code>boolean</code>)
     */
    public void setRoomPosition(boolean roomPosition) {
        this.roomPosition = roomPosition;
    }
}
