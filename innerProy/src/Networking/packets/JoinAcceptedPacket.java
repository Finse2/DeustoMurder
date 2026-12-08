package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;

import java.io.Serial;

/**
 * This class represents a packet that is sent when a user successfully joins The game.
 * It contains the player ID assigned to the user by the server, which is used to inform the user of their player ID after they have joined the game.
 */
public final class JoinAcceptedPacket extends Packet {
    @Serial
    private static final long serialVersionUID = 1L;
    private final int playerID;
    private final boolean supportsLobbyState;
    private final boolean supportsPing;

    public JoinAcceptedPacket(int playerID) {
        this(playerID, false);
    }

    public JoinAcceptedPacket(int playerID, boolean supportsLobbyState) {
        super(PacketType.JOIN_ACCEPTED);
        this.playerID = playerID;
        this.supportsLobbyState = supportsLobbyState;
        this.supportsPing = true;
    }

    public boolean supportsLobbyState() { return supportsLobbyState; }
    public boolean supportsPing() { return supportsPing; }
    public int getPlayerID() {
        return playerID;
    }
}
