
package Networking.packets;

import Networking.Server;
import Networking.common.Packet;
import Networking.common.PacketType;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents the join packet.
 * Extends <code>Packet</code>.
 */
public final class JoinPacket extends Packet {

    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID =
            Server.serialVersionUID;

    /** Computer name stored as <code>String</code>. */
    private final String computerName;

    /** User name stored as <code>String</code>. */
    private final String userName;

    /** Profile ID stored as <code>UUID</code>. */
    private final UUID profileId;
    private final UUID hostTicket;

    public UUID hostTicket() { return hostTicket; }
    /** Supports lobby state stored as <code>boolean</code>. */
    private final boolean supportsLobbyState;
    private final boolean supportsPracticeMatches;
    /** Portrait stored as <code>int[]</code>. */
    private final int[] portrait;

    /**
     * Creates a new <code>JoinPacket</code>.
     *
     * @param computerName computer name (<code>String</code>)
     * @param userName user name (<code>String</code>)
     * @param profileId profile ID (<code>UUID</code>)
     */
    public JoinPacket(
            String computerName,
            String userName,
            UUID profileId
    ) {

        this(computerName, userName, profileId, null, false);
    }

    /**
     * Creates a new <code>JoinPacket</code>.
     *
     * @param computerName computer name (<code>String</code>)
     * @param userName user name (<code>String</code>)
     * @param profileId profile ID (<code>UUID</code>)
     * @param portrait portrait (<code>int[]</code>)
     */
    public JoinPacket(String computerName, String userName, UUID profileId, int[] portrait) {
        this(computerName, userName, profileId, portrait, true);
    }

    public JoinPacket(String computer, String name, UUID profile, int[] pixels, UUID hostTicket) {
        this(computer, name, profile, pixels, true, hostTicket);
    }

    /**
     * Creates a new <code>JoinPacket</code>.
     *
     * @param computerName computer name (<code>String</code>)
     * @param userName user name (<code>String</code>)
     * @param profileId profile ID (<code>UUID</code>)
     * @param portrait portrait (<code>int[]</code>)
     * @param supportsLobbyState supports lobby state (<code>boolean</code>)
     */
    private JoinPacket(String computerName, String userName, UUID profileId, int[] portrait,
                       boolean supportsLobbyState) {
        this(computerName, userName, profileId, portrait, supportsLobbyState, null);
    }

    private JoinPacket(String computerName, String userName, UUID profileId, int[] portrait,
                       boolean supportsLobbyState, UUID hostTicket) {
        super(PacketType.JOIN);
        this.hostTicket = hostTicket;
        this.supportsLobbyState = supportsLobbyState;
        this.supportsPracticeMatches = supportsLobbyState;
        this.portrait = LobbyPortraitPacket.copyPixels(portrait);

        this.computerName = computerName;

        this.userName = userName;

        this.profileId = Objects.requireNonNull(
                profileId,
                "Profile ID cannot be null"
        );
    }

    /**
     * Returns the result of the supports lobby state operation.
     * Reads <code>supportsLobbyState</code>.
     *
     * @return the result of the check
     */
    public boolean supportsLobbyState() { return supportsLobbyState; }
    public boolean supportsPracticeMatches() { return supportsPracticeMatches; }
    /**
     * Returns the result of <code>LobbyPortraitPacket.copyPixels</code>.
     *
     * @return the resulting <code>int[]</code> value
     */
    public int[] portrait() { return LobbyPortraitPacket.copyPixels(portrait); }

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
     * Returns the user name.
     * Reads <code>userName</code>.
     *
     * @return the user name
     */
    public String getUserName() {

        return userName;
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
