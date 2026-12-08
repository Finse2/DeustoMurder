
package Networking.packets;

import Networking.Server;
import Networking.common.Packet;
import Networking.common.PacketType;
import Networking.common.GameActionType;

import java.io.Serial;

public final class GameActionPacket extends Packet {

    @Serial
    private static final long serialVersionUID = Server.serialVersionUID;

    private final GameActionType actionType;
    private final int playerID;
    private final int x;
    private final int y;

    private final String actorName;
    private final String weaponName;
    private final String roomName;
    private final String cardType;
    private final String cardName;

    public GameActionPacket(
            GameActionType actionType,
            int playerID,
            int x,
            int y
    ) {
        this(actionType, playerID, x, y,
                null, null, null, null, null);
    }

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

    public GameActionPacket(
            GameActionType actionType,
            int playerID,
            String cardType,
            String cardName
    ) {
        this(actionType, playerID, 0, 0,
                null, null, null, cardType, cardName);
    }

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
        super(PacketType.GAME_ACTION);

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

    public GameActionType getActionType() {
        return actionType;
    }

    public int getPlayerID() {
        return playerID;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public String getActorName() {
        return actorName;
    }

    public String getWeaponName() {
        return weaponName;
    }

    public String getRoomName() {
        return roomName;
    }

    public String getCardType() {
        return cardType;
    }

    public String getCardName() {
        return cardName;
    }
}
