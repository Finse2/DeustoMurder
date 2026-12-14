
package Networking.packets;

import Networking.Server;
import Networking.common.Packet;
import Networking.common.PacketType;
import Networking.common.GameActionType;

/**
 * Represents the game action packet.
 * Extends <code>Packet</code>.
 */
public final class GameActionPacket extends Packet {

    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID = Server.serialVersionUID;

    /** Action type stored as <code>GameActionType</code>. */
    private final GameActionType actionType;
    /** Player ID stored as <code>int</code>. */
    private final int playerID;
    private final java.util.UUID matchId;
    private final long turn;

    public java.util.UUID matchId() { return matchId; }
    public long turn() { return turn; }

    public boolean belongsTo(java.util.UUID match, long number) {
        return matchId != null && matchId.equals(match) && turn == number;
    }

    public GameActionPacket forTurn(java.util.UUID match, long number) {
        return new GameActionPacket(actionType, playerID, x, y, actorName, weaponName,
                roomName, cardType, cardName, match, number);
    }
    /** X stored as <code>int</code>. */
    private final int x;
    /** Y stored as <code>int</code>. */
    private final int y;

    /** Actor name stored as <code>String</code>. */
    private final String actorName;
    /** Weapon name stored as <code>String</code>. */
    private final String weaponName;
    /** Room name stored as <code>String</code>. */
    private final String roomName;
    /** Card type stored as <code>String</code>. */
    private final String cardType;
    /** Card name stored as <code>String</code>. */
    private final String cardName;

    /**
     * Creates a new <code>GameActionPacket</code>.
     *
     * @param actionType action type (<code>GameActionType</code>)
     * @param playerID player ID (<code>int</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    public GameActionPacket(
            GameActionType actionType,
            int playerID,
            int x,
            int y
    ) {
        this(actionType, playerID, x, y,
                null, null, null, null, null);
    }

    /**
     * Creates a new <code>GameActionPacket</code>.
     *
     * @param actionType action type (<code>GameActionType</code>)
     * @param playerID player ID (<code>int</code>)
     * @param actorName actor name (<code>String</code>)
     * @param weaponName weapon name (<code>String</code>)
     * @param roomName room name (<code>String</code>)
     */
    public GameActionPacket(
            GameActionType actionType,
            int playerID,
            String actorName,
            String weaponName,
            String roomName
    ) {
        this(actionType, playerID, 0, 0,
                actorName, weaponName, roomName, null, null);
    }

    /**
     * Creates a new <code>GameActionPacket</code>.
     *
     * @param actionType action type (<code>GameActionType</code>)
     * @param playerID player ID (<code>int</code>)
     * @param cardType card type (<code>String</code>)
     * @param cardName card name (<code>String</code>)
     */
    public GameActionPacket(
            GameActionType actionType,
            int playerID,
            String cardType,
            String cardName
    ) {
        this(actionType, playerID, 0, 0,
                null, null, null, cardType, cardName);
    }

    /**
     * Creates a new <code>GameActionPacket</code>.
     *
     * @param actionType action type (<code>GameActionType</code>)
     * @param playerID player ID (<code>int</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param actorName actor name (<code>String</code>)
     * @param weaponName weapon name (<code>String</code>)
     * @param roomName room name (<code>String</code>)
     * @param cardType card type (<code>String</code>)
     * @param cardName card name (<code>String</code>)
     */
    public GameActionPacket(
            GameActionType actionType,
            int playerID,
            int x,
            int y,
            String actorName,
            String weaponName,
            String roomName,
            String cardType,
            String cardName
    ) {
        this(actionType, playerID, x, y, actorName, weaponName, roomName, cardType, cardName, null, 0);
    }

    private GameActionPacket(GameActionType actionType, int playerID, int x, int y,
                             String actorName, String weaponName, String roomName,
                             String cardType, String cardName, java.util.UUID matchId, long turn) {
        super(PacketType.GAME_ACTION);
        this.matchId = matchId;
        this.turn = turn;

        this.actionType = actionType;
        this.playerID = playerID;
        this.x = x;
        this.y = y;
        this.actorName = actorName;
        this.weaponName = weaponName;
        this.roomName = roomName;
        this.cardType = cardType;
        this.cardName = cardName;
    }

    /**
     * Returns the action type.
     * Reads <code>actionType</code>.
     *
     * @return the action type
     */
    public GameActionType getActionType() {
        return actionType;
    }

    /**
     * Returns the player ID.
     * Reads <code>playerID</code>.
     *
     * @return the player ID
     */
    public int getPlayerID() {
        return playerID;
    }

    /**
     * Returns the x.
     * Reads <code>x</code>.
     *
     * @return the x
     */
    public int getX() {
        return x;
    }

    /**
     * Returns the y.
     * Reads <code>y</code>.
     *
     * @return the y
     */
    public int getY() {
        return y;
    }

    /**
     * Returns the actor name.
     * Reads <code>actorName</code>.
     *
     * @return the actor name
     */
    public String getActorName() {
        return actorName;
    }

    /**
     * Returns the weapon name.
     * Reads <code>weaponName</code>.
     *
     * @return the weapon name
     */
    public String getWeaponName() {
        return weaponName;
    }

    /**
     * Returns the room name.
     * Reads <code>roomName</code>.
     *
     * @return the room name
     */
    public String getRoomName() {
        return roomName;
    }

    /**
     * Returns the card type.
     * Reads <code>cardType</code>.
     *
     * @return the card type
     */
    public String getCardType() {
        return cardType;
    }

    /**
     * Returns the card name.
     * Reads <code>cardName</code>.
     *
     * @return the card name
     */
    public String getCardName() {
        return cardName;
    }
}
