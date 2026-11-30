package Networking.packets;

import Networking.Server;
import Networking.common.Packet;
import Networking.common.PacketType;
import Networking.common.GameActionType;

public final class GameActionPacket extends Packet {

    private static final long serialVersionUID =
            Server.serialVersionUID;

    private final GameActionType actionType;

    private final int playerID;

    private final int x;

    private final int y;

    public GameActionPacket(
            GameActionType actionType,
            int playerID,
            int x,
            int y
    ) {

        super(PacketType.GAME_ACTION);

        this.actionType = actionType;
        this.playerID = playerID;
        this.x = x;
        this.y = y;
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
}