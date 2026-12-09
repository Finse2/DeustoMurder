package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;

/** Echoed on the existing authenticated TCP connection; timestamps stay on the client. */
public final class PingPacket extends Packet {
    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID = 1L;
    /** Nonce stored as <code>long</code>. */
    private final long nonce;

    /**
     * Creates a new <code>PingPacket</code>.
     *
     * @param nonce nonce (<code>long</code>)
     */
    public PingPacket(long nonce) {
        super(PacketType.PING);
        this.nonce = nonce;
    }

    /**
     * Returns the nonce.
     * Reads <code>nonce</code>.
     *
     * @return the nonce
     */
    public long getNonce() { return nonce; }
}
