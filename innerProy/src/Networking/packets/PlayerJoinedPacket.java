
package Networking.packets;

import Networking.Server;
import Networking.common.Packet;
import Networking.common.PacketType;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents the player joined packet.
 * Extends <code>Packet</code>.
 */
public final class PlayerJoinedPacket extends Packet {

    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID =
            Server.serialVersionUID;

    /** Player ID stored as <code>int</code>. */
    private final int playerID;

    /** Player name stored as <code>String</code>. */
    private final String playerName;

    /** Computer name stored as <code>String</code>. */
    private final String computerName;

    /** Profile ID stored as <code>UUID</code>. */
    private final UUID profileId;

    /**
     * Creates a new <code>PlayerJoinedPacket</code>.
     *
     * @param playerID player ID (<code>int</code>)
     * @param playerName player name (<code>String</code>)
     * @param computerName computer name (<code>String</code>)
     * @param profileId profile ID (<code>UUID</code>)
     */
    public PlayerJoinedPacket(
            int playerID,
            String playerName,
            String computerName,
            UUID profileId
    ) {

        super(PacketType.PLAYER_JOINED);

        this.playerID = playerID;

        this.playerName = playerName;

        this.computerName = computerName;

        this.profileId = Objects.requireNonNull(
                profileId,
                "Profile ID cannot be null"
        );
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
     * Returns the player name.
     * Reads <code>playerName</code>.
     *
     * @return the player name
     */
    public String getPlayerName() {

        return playerName;
    }

    /**
     * Returns the computer name.
     * Reads <code>computerName</code>.
     *
     * @return the computer name
     */
    public String getComputerName() {

        return computerName;
    }

    /**
     * Returns the profile ID.
     * Reads <code>profileId</code>.
     *
     * @return the profile ID
     */
    public UUID getProfileId() {

        return profileId;
    }
}
