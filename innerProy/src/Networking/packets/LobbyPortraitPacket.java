package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;

import java.io.Serial;

/** Fixed-size RGB thumbnail. The server determines its owner from the socket. */
public final class LobbyPortraitPacket extends Packet {
    @Serial
    private static final long serialVersionUID = 1L;
    public static final int SIDE = 48;
    private final int[] pixels;

    public LobbyPortraitPacket(int[] pixels) {
        super(PacketType.LOBBY_PORTRAIT);
        this.pixels = copyPixels(pixels);
    }

    public int[] pixels() {
        return copyPixels(pixels);
    }

    static int[] copyPixels(int[] pixels) {
        if (pixels != null && pixels.length != SIDE * SIDE) {
            throw new IllegalArgumentException("Unexpected lobby portrait dimensions");
        }
        return pixels == null ? null : pixels.clone();
    }
}
