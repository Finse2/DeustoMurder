package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;

import java.io.Serializable;
/*
* The following class is a packet that is sent when a user needs to show a card to another user.
* It contains the card to be shown, the user who is showing the card, the target user who will receive the card,
* and the target user's ID. This packet is used to facilitate the communication between users in the networking environment.
* */
/**
 * Represents the card show packet.
 * Extends <code>Packet</code>.
 */
public final class CardShowPacket extends Packet {
    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID = 1L;

    /** User stored as <code>String</code>. */
    private final String user;
    /** Target user stored as <code>String</code>. */
    private final String targetUser;
    /** Target user ID stored as <code>int</code>. */
    private final int targetUserID;
    /** Show card stored as <code>Serializable</code>. */
    private final Serializable showCard;

    // Constructor for the CardShowPacket class.
    /**
     * Creates a new <code>CardShowPacket</code>.
     *
     * @param showCard show card (<code>Serializable</code>)
     * @param user user (<code>String</code>)
     * @param targetUser target user (<code>String</code>)
     * @param targetUserID target user ID (<code>int</code>)
     */
    public CardShowPacket(Serializable showCard, String user, String targetUser, int targetUserID) {
        super(PacketType.CARD_SHOW);
        this.showCard = showCard;
        this.user = user;
        this.targetUser = targetUser;
        this.targetUserID = targetUserID;
    }

    // Getter method for the showCard field.
    /**
     * Returns the show card.
     * Reads <code>showCard</code>.
     *
     * @return the show card
     */
    public Serializable getShowCard() {
        return showCard;
    }

    // Getter method for the user field.
    /**
     * Returns the user.
     * Reads <code>user</code>.
     *
     * @return the user
     */
    public String getUser() {
        return user;
    }
    // Getter method for the targetUser field.
    /**
     * Returns the target user.
     * Reads <code>targetUser</code>.
     *
     * @return the target user
     */
    public String getTargetUser() {
        return targetUser;
    }
    // Getter method for the targetUserID field.
    /**
     * Returns the target user ID.
     * Reads <code>targetUserID</code>.
     *
     * @return the target user ID
     */
    public int getTargetUserID() {
        return targetUserID;
    }
}
