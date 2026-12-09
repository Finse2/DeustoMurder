package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;
import Networking.common.ChatChannel;

import java.util.Objects;

/**
 * Represents the chat message packet.
 * Extends <code>Packet</code>.
 */
public final class ChatMessagePacket extends Packet {

    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID = 1L;

    /** Sender ID stored as <code>int</code>. */
    private final int senderID;
    /** Sender name stored as <code>String</code>. */
    private final String senderName;
    /** Message stored as <code>String</code>. */
    private final String message;

    /** Channel stored as <code>ChatChannel</code>. */
    private final ChatChannel channel;
    /** Recipient stored as <code>String</code>. */
    private final String recipient;

    // GENERAL MESSAGE CONSTRUCTOR

    /**
     * Creates a new <code>ChatMessagePacket</code>.
     *
     * @param senderID sender ID (<code>int</code>)
     * @param senderName sender name (<code>String</code>)
     * @param message message (<code>String</code>)
     */
    public ChatMessagePacket(
            int senderID,
            String senderName,
            String message
    ) {

        this(
                senderID,
                senderName,
                message,
                ChatChannel.GENERAL,
                null
        );
    }

    // COMPLETE CONSTRUCTOR

    /**
     * Creates a new <code>ChatMessagePacket</code>.
     *
     * @param senderID sender ID (<code>int</code>)
     * @param senderName sender name (<code>String</code>)
     * @param message message (<code>String</code>)
     * @param channel channel (<code>ChatChannel</code>)
     * @param recipient recipient (<code>String</code>)
     */
    public ChatMessagePacket(
            int senderID,
            String senderName,
            String message,
            ChatChannel channel,
            String recipient
    ) {

        super(PacketType.CHAT_MESSAGE);

        this.senderID = senderID;
        this.senderName = senderName;
        this.message = message;
        this.channel = Objects.requireNonNull(channel);
        this.recipient = recipient;
    }

    /**
     * Returns the sender ID.
     * Reads <code>senderID</code>.
     *
     * @return the sender ID
     */
    public int getSenderID() {
        return senderID;
    }

    /**
     * Returns the sender name.
     * Reads <code>senderName</code>.
     *
     * @return the sender name
     */
    public String getSenderName() {
        return senderName;
    }

    /**
     * Returns the message.
     * Reads <code>message</code>.
     *
     * @return the message
     */
    public String getMessage() {
        return message;
    }

    /**
     * Returns the channel.
     * Reads <code>channel</code>.
     *
     * @return the channel
     */
    public ChatChannel getChannel() {
        return channel;
    }

    /**
     * Returns the recipient.
     * Reads <code>recipient</code>.
     *
     * @return the recipient
     */
    public String getRecipient() {
        return recipient;
    }
}