package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;

/** Fixed-size RGB thumbnail. The server determines its owner from the socket. */
public final class LobbyPortraitPacket extends Packet {
    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID = 1L;
    /** Side stored as <code>int</code>. */
    public static final int SIDE = 48;
    /** Pixels stored as <code>int[]</code>. */
    private final int[] pixels;

    /**
     * Creates a new <code>LobbyPortraitPacket</code>.
     *
     * @param pixels pixels (<code>int[]</code>)
     */
    public LobbyPortraitPacket(int[] pixels) {
        super(PacketType.LOBBY_PORTRAIT);
        this.pixels = copyPixels(pixels);
    }

    /**
     * Returns the result of <code>copyPixels</code>.
     *
     * @return the resulting <code>int[]</code> value
     */
    public int[] pixels() {
        return copyPixels(pixels);
    }

    /**
     * Copies the pixels.
     *
     * @param pixels pixels (<code>int[]</code>)
     * @return the resulting <code>int[]</code> value
     */
    static int[] copyPixels(int[] pixels) {
        if (pixels != null && pixels.length != SIDE * SIDE) {
            throw new IllegalArgumentException("Unexpected lobby portrait dimensions");
        }
        return pixels == null ? null : pixels.clone();
    }
}
