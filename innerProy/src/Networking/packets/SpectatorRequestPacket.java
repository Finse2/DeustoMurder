package Networking.packets;
import Networking.common.Packet;
import Networking.common.PacketType;
/** A spectator may request public board state and nothing else. */
public final class SpectatorRequestPacket extends Packet {
    private static final long serialVersionUID=1L;
    public SpectatorRequestPacket(){super(PacketType.SPECTATOR_REQUEST);}
}
