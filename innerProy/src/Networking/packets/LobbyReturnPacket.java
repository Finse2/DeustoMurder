package Networking.packets;

import Networking.Server;
import Networking.common.Packet;
import Networking.common.PacketType;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

public final class LobbyReturnPacket extends Packet {

    @Serial
    private static final long serialVersionUID = Server.serialVersionUID;

    public enum Phase {
        REQUEST,
        CONFIRMED,
        STATUS,
        REJECTED
    }

    private final UUID matchId;
    private final Phase phase;

    private final int returnedPlayers;
    private final int expectedPlayers;

    private final String message;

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

    public static LobbyReturnPacket request(UUID matchId) {
        return new LobbyReturnPacket(
                matchId,
                Phase.REQUEST,
                0,
                0,
                ""
        );
    }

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

    public UUID getMatchId() {
        return matchId;
    }

    public Phase getPhase() {
        return phase;
    }

    public int getReturnedPlayers() {
        return returnedPlayers;
    }

    public int getExpectedPlayers() {
        return expectedPlayers;
    }

    public int getRemainingPlayers() {
        return expectedPlayers - returnedPlayers;
    }

    public String getMessage() {
        return message;
    }

    public boolean isRequest() {
        return phase == Phase.REQUEST;
    }

    public boolean isConfirmed() {
        return phase == Phase.CONFIRMED;
    }

    public boolean isStatus() {
        return phase == Phase.STATUS;
    }

    public boolean isRejected() {
        return phase == Phase.REJECTED;
    }

    public boolean areAllPlayersReturned() {
        return (phase == Phase.CONFIRMED
                || phase == Phase.STATUS)
                && returnedPlayers == expectedPlayers;
    }
}