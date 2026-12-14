package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;
import java.util.Objects;
import java.util.UUID;

/** Acknowledges completion of board setup for one specific match. */
public final class ReadyPacket extends Packet {
    private static final long serialVersionUID = 1L;
    private final UUID matchId;
    public ReadyPacket(UUID matchId) {
        super(PacketType.READY);
        this.matchId = Objects.requireNonNull(matchId);
    }
    public UUID matchId() { return matchId; }
}
