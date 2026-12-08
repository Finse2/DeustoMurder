package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.UUID;

/** A complete, ordered revision of the server's four physical lobby slots. */
public final class LobbyStatePacket extends Packet {
    @Serial
    private static final long serialVersionUID = 1L;
    public static final int CAPACITY = 4;
    public static final int CHARACTER_COUNT = 6;

    public record Member(int playerID, String name, String computerName, UUID profileId,
                         int slot, Integer character, boolean host, int[] portrait) implements Serializable {
        public Member {
            // Earlier snapshot writers inferred the character from the physical slot.
            int slotLimit = character == null ? CHARACTER_COUNT : CAPACITY;
            if (character == null) character = slot;
            if (profileId == null || slot < 0 || slot >= slotLimit
                    || character < 0 || character >= CHARACTER_COUNT) {
                throw new IllegalArgumentException("Invalid lobby assignment");
            }
            portrait = LobbyPortraitPacket.copyPixels(portrait);
        }

        @Override
        public int[] portrait() {
            return LobbyPortraitPacket.copyPixels(portrait);
        }
    }

    private final long revision;
    private final List<Member> members;

    public LobbyStatePacket(long revision, List<Member> members) {
        super(PacketType.LOBBY_STATE);
        this.revision = revision;
        this.members = List.copyOf(members);
    }

    public long revision() { return revision; }
    public List<Member> members() { return members; }
}
