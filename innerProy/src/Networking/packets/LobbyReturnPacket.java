package Networking.packets;

import Networking.Server;
import Networking.common.Packet;
import Networking.common.PacketType;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents the lobby return packet.
 * Extends <code>Packet</code>.
 */
public final class LobbyReturnPacket extends Packet {

    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID =
            Server.serialVersionUID;

    /**
     * Enumerates the supported phase.
     */
    public enum Phase {
        /** Enumeration value for request. */
        REQUEST,
        /** Enumeration value for confirmed. */
        CONFIRMED,
        /** Enumeration value for status. */
        STATUS,
        /** Enumeration value for rejected. */
        REJECTED
    }

    /** Match ID stored as <code>UUID</code>. */
    private final UUID matchId;
    /** Phase stored as <code>Phase</code>. */
    private final Phase phase;

    /** Returned players stored as <code>int</code>. */
    private final int returnedPlayers;
    /** Expected players stored as <code>int</code>. */
    private final int expectedPlayers;

    /** Message stored as <code>String</code>. */
    private final String message;

    /**
     * Creates a new <code>LobbyReturnPacket</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param phase phase (<code>Phase</code>)
     * @param returnedPlayers returned players (<code>int</code>)
     * @param expectedPlayers expected players (<code>int</code>)
     * @param message message (<code>String</code>)
     */
    private LobbyReturnPacket(
            UUID matchId,
            Phase phase,
            int returnedPlayers,
            int expectedPlayers,
            String message
    ) {
        super(PacketType.LOBBY_RETURN);

        this.matchId = Objects.requireNonNull(matchId);
        this.phase = Objects.requireNonNull(phase);

        if (returnedPlayers < 0
                || expectedPlayers < 0
                || returnedPlayers > expectedPlayers) {

            throw new IllegalArgumentException(
                    "Invalid lobby return status."
            );
        }

        this.returnedPlayers = returnedPlayers;
        this.expectedPlayers = expectedPlayers;

        this.message = message == null
                ? ""
                : message.trim();
    }

    /**
     * Returns the result of the request operation.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @return the resulting <code>LobbyReturnPacket</code> value
     */
    public static LobbyReturnPacket request(UUID matchId) {
        return new LobbyReturnPacket(
                matchId,
                Phase.REQUEST,
                0,
                0,
                ""
        );
    }

    /**
     * Returns the result of the confirmed operation.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param returnedPlayers returned players (<code>int</code>)
     * @param expectedPlayers expected players (<code>int</code>)
     * @return the resulting <code>LobbyReturnPacket</code> value
     */
    public static LobbyReturnPacket confirmed(
            UUID matchId,
            int returnedPlayers,
            int expectedPlayers
    ) {
        return new LobbyReturnPacket(
                matchId,
                Phase.CONFIRMED,
                returnedPlayers,
                expectedPlayers,
                "You have returned to the lobby."
        );
    }

    /**
     * Returns the result of the status operation.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param returnedPlayers returned players (<code>int</code>)
     * @param expectedPlayers expected players (<code>int</code>)
     * @return the resulting <code>LobbyReturnPacket</code> value
     */
    public static LobbyReturnPacket status(
            UUID matchId,
            int returnedPlayers,
            int expectedPlayers
    ) {
        return new LobbyReturnPacket(
                matchId,
                Phase.STATUS,
                returnedPlayers,
                expectedPlayers,
                ""
        );
    }

    /**
     * Returns the result of the rejected operation.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param reason reason (<code>String</code>)
     * @return the resulting <code>LobbyReturnPacket</code> value
     */
    public static LobbyReturnPacket rejected(
            UUID matchId,
            String reason
    ) {
        return new LobbyReturnPacket(
                matchId,
                Phase.REJECTED,
                0,
                0,
                reason
        );
    }

    /**
     * Returns the match ID.
     * Reads <code>matchId</code>.
     *
     * @return the match ID
     */
    public UUID getMatchId() {
        return matchId;
    }

    /**
     * Returns the phase.
     * Reads <code>phase</code>.
     *
     * @return the phase
     */
    public Phase getPhase() {
        return phase;
    }

    /**
     * Returns the returned players.
     * Reads <code>returnedPlayers</code>.
     *
     * @return the returned players
     */
    public int getReturnedPlayers() {
        return returnedPlayers;
    }

    /**
     * Returns the expected players.
     * Reads <code>expectedPlayers</code>.
     *
     * @return the expected players
     */
    public int getExpectedPlayers() {
        return expectedPlayers;
    }

    /**
     * Returns the remaining players.
     *
     * @return the remaining players
     */
    public int getRemainingPlayers() {
        return expectedPlayers - returnedPlayers;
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
     * Reports whether request applies.
     *
     * @return whether request applies
     */
    public boolean isRequest() {
        return phase == Phase.REQUEST;
    }

    /**
     * Reports whether confirmed applies.
     *
     * @return whether confirmed applies
     */
    public boolean isConfirmed() {
        return phase == Phase.CONFIRMED;
    }

    /**
     * Reports whether status applies.
     *
     * @return whether status applies
     */
    public boolean isStatus() {
        return phase == Phase.STATUS;
    }

    /**
     * Reports whether rejected applies.
     *
     * @return whether rejected applies
     */
    public boolean isRejected() {
        return phase == Phase.REJECTED;
    }

    /**
     * Returns the result of the are all players returned operation.
     *
     * @return the result of the check
     */
    public boolean areAllPlayersReturned() {
        return (phase == Phase.CONFIRMED
                || phase == Phase.STATUS)
                && returnedPlayers == expectedPlayers;
    }
}