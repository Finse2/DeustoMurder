
package Networking.packets;

import Networking.Server;
import Networking.common.Packet;
import Networking.common.PacketType;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

public final class JoinPacket extends Packet {

    @Serial
    private static final long serialVersionUID = Server.serialVersionUID;

    private final String computerName;

    private final String userName;

    private final UUID profileId;
    private final boolean supportsLobbyState;
    private final int[] portrait;

    public JoinPacket(
            String computerName,
            String userName,
            UUID profileId
    ) {

        this(computerName, userName, profileId, null, false);
    }

    public JoinPacket(String computerName, String userName, UUID profileId, int[] portrait) {
        this(computerName, userName, profileId, portrait, true);
    }

    private JoinPacket(String computerName, String userName, UUID profileId, int[] portrait,
                       boolean supportsLobbyState) {
        super(PacketType.JOIN);
        this.supportsLobbyState = supportsLobbyState;
        this.portrait = LobbyPortraitPacket.copyPixels(portrait);

        this.computerName = computerName;

        this.userName = userName;

        this.profileId = Objects.requireNonNull(
                profileId,
                "Profile ID cannot be null"
        );
    }

    public boolean supportsLobbyState() { return supportsLobbyState; }
    public int[] portrait() { return LobbyPortraitPacket.copyPixels(portrait); }

    public String getComputerName() {

        return computerName;
    }

    public String getUserName() {

        return userName;
    }

    public UUID getProfileId() {

        return profileId;
    }
}
