package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;

/**
 * This class represents a packet that is sent when a user successfully joins The game.
 * It contains the player ID assigned to the user by the server, which is used to inform the user of their player ID after they have joined the game.
 */
public final class JoinAcceptedPacket extends Packet {
    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID = 1L;
    /** Player ID stored as <code>int</code>. */
    private final int playerID;
    /** Supports lobby state stored as <code>boolean</code>. */
    private final boolean supportsLobbyState;
    /** Supports ping stored as <code>boolean</code>. */
    private final boolean supportsPing;

    /**
     * Creates a new <code>JoinAcceptedPacket</code>.
     *
     * @param playerID player ID (<code>int</code>)
     */
    public JoinAcceptedPacket(int playerID) {
        this(playerID, false);
    }

    /**
     * Creates a new <code>JoinAcceptedPacket</code>.
     *
     * @param playerID player ID (<code>int</code>)
     * @param supportsLobbyState supports lobby state (<code>boolean</code>)
     */
    public JoinAcceptedPacket(int playerID, boolean supportsLobbyState) {
        super(PacketType.JOIN_ACCEPTED);
        this.playerID = playerID;
        this.supportsLobbyState = supportsLobbyState;
        this.supportsPing = true;
    }

    /**
     * Returns the result of the supports lobby state operation.
     * Reads <code>supportsLobbyState</code>.
     *
     * @return the result of the check
     */
    public boolean supportsLobbyState() { return supportsLobbyState; }
    /**
     * Returns the result of the supports ping operation.
     * Reads <code>supportsPing</code>.
     *
     * @return the result of the check
     */
    public boolean supportsPing() { return supportsPing; }
    /**
     * Returns the player ID.
     * Reads <code>playerID</code>.
     *
     * @return the player ID
     */
    public int getPlayerID() {
        return playerID;
    }
}
