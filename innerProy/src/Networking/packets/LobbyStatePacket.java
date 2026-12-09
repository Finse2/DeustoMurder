package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;
import java.io.Serializable;
import java.util.List;
import java.util.UUID;

/** A complete, ordered revision of the server's four physical lobby slots. */
public final class LobbyStatePacket extends Packet {
    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID = 1L;
    /** Capacity stored as <code>int</code>. */
    public static final int CAPACITY = 4;
    /** Character count stored as <code>int</code>. */
    public static final int CHARACTER_COUNT = 6;

    /**
     * Represents the data record for member.
     * Implements <code>Serializable</code>.
     * @param playerID player ID (<code>int</code>)
     * @param name name (<code>String</code>)
     * @param computerName computer name (<code>String</code>)
     * @param profileId profile ID (<code>UUID</code>)
     * @param slot slot (<code>int</code>)
     * @param character character (<code>Integer</code>)
     * @param host host (<code>boolean</code>)
     * @param portrait portrait (<code>int[]</code>)
     */
    public record Member(int playerID, String name, String computerName, UUID profileId,
                         int slot, Integer character, boolean host, int[] portrait) implements Serializable {
        /**
         * Creates a new <code>Member</code>.
         *
         * @param playerID player ID (<code>int</code>)
         * @param name name (<code>String</code>)
         * @param computerName computer name (<code>String</code>)
         * @param profileId profile ID (<code>UUID</code>)
         * @param slot slot (<code>int</code>)
         * @param character character (<code>Integer</code>)
         * @param host host (<code>boolean</code>)
         * @param portrait portrait (<code>int[]</code>)
         */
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

        /**
         * Returns the result of <code>LobbyPortraitPacket.copyPixels</code>.
         *
         * @return the resulting <code>int[]</code> value
         */
        @Override
        public int[] portrait() {
            return LobbyPortraitPacket.copyPixels(portrait);
        }
    }

    /** Revision stored as <code>long</code>. */
    private final long revision;
    /** Members stored as <code>List&lt;Member&gt;</code>. */
    private final List<Member> members;

    /**
     * Creates a new <code>LobbyStatePacket</code>.
     *
     * @param revision revision (<code>long</code>)
     * @param members members (<code>List&lt;Member&gt;</code>)
     */
    public LobbyStatePacket(long revision, List<Member> members) {
        super(PacketType.LOBBY_STATE);
        this.revision = revision;
        this.members = List.copyOf(members);
    }

    /**
     * Returns the result of the revision operation.
     * Reads <code>revision</code>.
     *
     * @return the resulting <code>long</code> value
     */
    public long revision() { return revision; }
    /**
     * Returns the result of the members operation.
     * Reads <code>members</code>.
     *
     * @return the resulting <code>List&lt;Member&gt;</code> value
     */
    public List<Member> members() { return members; }
}
