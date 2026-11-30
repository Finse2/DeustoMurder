
package Networking.packets;

import Networking.Server;
import Networking.common.Packet;
import Networking.common.PacketType;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class GameStartPacket extends Packet {

    private static final long serialVersionUID =
            Server.serialVersionUID;

    public record CardData(
            String type,
            String name
    ) implements Serializable {}

    private final boolean startGame;
    private final UUID matchId;
    private final UUID hostId;
    private final long startedAt;

    private final int currentPlayerID;
    private final List<CardData> cards;

    // CLIENT START REQUEST

    public GameStartPacket(boolean startGame) {

        super(PacketType.GAME_START);

        this.startGame = startGame;
        this.matchId = null;
        this.hostId = null;
        this.startedAt = 0;

        this.currentPlayerID = -1;
        this.cards = List.of();
    }

    // LEGACY SERVER CONFIRMATION

    public GameStartPacket(
            UUID matchId,
            UUID hostId,
            long startedAt
    ) {

        this(
                matchId,
                hostId,
                startedAt,
                -1,
                List.of()
        );
    }

    // SERVER INITIAL GAME STATE

    public GameStartPacket(
            UUID matchId,
            UUID hostId,
            long startedAt,
            int currentPlayerID,
            List<CardData> cards
    ) {

        super(PacketType.GAME_START);

        this.startGame = true;

        this.matchId = Objects.requireNonNull(matchId);
        this.hostId = Objects.requireNonNull(hostId);

        if (startedAt <= 0) {

            throw new IllegalArgumentException(
                    "Invalid match start time."
            );
        }

        this.startedAt = startedAt;
        this.currentPlayerID = currentPlayerID;
        this.cards = List.copyOf(cards);
    }

    public boolean getGameStart() {
        return startGame;
    }

    public UUID getMatchId() {
        return matchId;
    }

    public UUID getHostId() {
        return hostId;
    }

    public long getStartedAt() {
        return startedAt;
    }

    public int getCurrentPlayerID() {
        return currentPlayerID;
    }

    public List<CardData> getCards() {
        return cards;
    }

    public boolean isConfirmed() {

        return startGame
                && matchId != null
                && hostId != null
                && startedAt > 0;
    }
}
