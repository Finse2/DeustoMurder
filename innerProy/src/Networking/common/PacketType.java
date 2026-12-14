package Networking.common;
/**
 * This enum represents the different types of packets that can be sent between the client and server in a networking environment.
 * It is used to facilitate the communication between the client and server by indicating the type of packet being sent.
 */
public enum PacketType {
    /** Enumeration value for join. */
    JOIN,
    /** Enumeration value for join accepted. */
    JOIN_ACCEPTED,
    /** Enumeration value for player joined. */
    PLAYER_JOINED,
    /** Enumeration value for game start. */
    GAME_START,
    /** Enumeration value for player move. */
    PLAYER_MOVE,
    /** Enumeration value for card show. */
    CARD_SHOW,
    /** Enumeration value for game over. */
    GAME_OVER,
    /** Enumeration value for chat message. */
    CHAT_MESSAGE,
    /** Enumeration value for lobby state. */
    LOBBY_STATE,
    /** Enumeration value for lobby portrait. */
    LOBBY_PORTRAIT,
    /** Enumeration value for game action. */
    GAME_ACTION,
    /** Enumeration value for lobby return. */
    LOBBY_RETURN,
    /** Enumeration value for ping. */
    PING,
    SPECTATOR_REQUEST,
    READY,
    SPECTATOR_SNAPSHOT
}
