package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;

import java.io.Serial;

/** Echoed on the existing authenticated TCP connection; timestamps stay on the client. */
public final class PingPacket extends Packet {
    @Serial
    private static final long serialVersionUID = 1L;
    private final long nonce;

    public PingPacket(long nonce) {
        super(PacketType.PING);
        this.nonce = nonce;
    }

    public long getNonce() { return nonce; }
}
