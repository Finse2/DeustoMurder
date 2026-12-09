
package Networking.packets;

import Networking.Server;
import Networking.common.Packet;
import Networking.common.PacketType;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents the game start packet.
 * Extends <code>Packet</code>.
 */
public final class GameStartPacket extends Packet {

    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID =
            Server.serialVersionUID;

    /**
     * Represents the data record for card data.
     * Implements <code>Serializable</code>.
     * @param type type (<code>String</code>)
     * @param name name (<code>String</code>)
     */
    public record CardData(
            String type,
            String name
    ) implements Serializable {}

    /** Start game stored as <code>boolean</code>. */
    private final boolean startGame;
    private final boolean allowSpectators;
    private final int requestedBots;
    private final String botDifficulty;
    /** Match ID stored as <code>UUID</code>. */
    private final UUID matchId;
    /** Host ID stored as <code>UUID</code>. */
    private final UUID hostId;
    /** Started at stored as <code>long</code>. */
    private final long startedAt;

    /** Current player ID stored as <code>int</code>. */
    private final int currentPlayerID;
    /** Cards stored as <code>List&lt;CardData&gt;</code>. */
    private final List<CardData> cards;
    /** Clues stored as <code>List&lt;CardData&gt;</code>. */
    private final List<CardData> clues;

    // CLIENT START REQUEST

    /**
     * Creates a new <code>GameStartPacket</code>.
     *
     * @param startGame start game (<code>boolean</code>)
     */
    public GameStartPacket(boolean startGame) { this(startGame, false); }

    public GameStartPacket(boolean startGame, boolean allowSpectators) {
        this(startGame, allowSpectators, 0, "DETECTIVE");
    }

    public GameStartPacket(boolean startGame, boolean allowSpectators, int requestedBots, String botDifficulty) {
        super(PacketType.GAME_START);
        this.allowSpectators = allowSpectators;
        this.requestedBots = requestedBots;
        this.botDifficulty = botDifficulty;

        this.startGame = startGame;
        this.matchId = null;
        this.hostId = null;
        this.startedAt = 0;
        this.currentPlayerID = -1;
        this.cards = List.of();
        this.clues = List.of();
    }

    // LEGACY SERVER CONFIRMATION

    /**
     * Creates a new <code>GameStartPacket</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param hostId host ID (<code>UUID</code>)
     * @param startedAt started at (<code>long</code>)
     */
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
                List.of(),
                List.of()
        );
    }

    // SERVER INITIAL GAME STATE

    /**
     * Creates a new <code>GameStartPacket</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param hostId host ID (<code>UUID</code>)
     * @param startedAt started at (<code>long</code>)
     * @param currentPlayerID current player ID (<code>int</code>)
     * @param cards cards (<code>List&lt;CardData&gt;</code>)
     */
    public GameStartPacket(
            UUID matchId,
            UUID hostId,
            long startedAt,
            int currentPlayerID,
            List<CardData> cards
    ) {
        this(
                matchId,
                hostId,
                startedAt,
                currentPlayerID,
                cards,
                List.of()
        );
    }

    // SERVER INITIAL STATE WITH PUBLIC CLUES

    /**
     * Creates a new <code>GameStartPacket</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param hostId host ID (<code>UUID</code>)
     * @param startedAt started at (<code>long</code>)
     * @param currentPlayerID current player ID (<code>int</code>)
     * @param cards cards (<code>List&lt;CardData&gt;</code>)
     * @param clues clues (<code>List&lt;CardData&gt;</code>)
     */
    public GameStartPacket(
            UUID matchId,
            UUID hostId,
            long startedAt,
            int currentPlayerID,
            List<CardData> cards,
            List<CardData> clues
    ) {

        super(PacketType.GAME_START);

        this.startGame = true;
        this.allowSpectators = false;
        this.requestedBots = 0;
        this.botDifficulty = "DETECTIVE";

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
        this.clues = List.copyOf(clues);
    }

    /**
     * Returns the game start.
     * Reads <code>startGame</code>.
     *
     * @return the game start
     */
    public boolean allowsSpectators() { return allowSpectators; }
    public int requestedBots() { return requestedBots; }
    public String botDifficulty() { return botDifficulty == null ? "DETECTIVE" : botDifficulty; }

    public boolean getGameStart() {
        return startGame;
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
     * Returns the host ID.
     * Reads <code>hostId</code>.
     *
     * @return the host ID
     */
    public UUID getHostId() {
        return hostId;
    }

    /**
     * Returns the started at.
     * Reads <code>startedAt</code>.
     *
     * @return the started at
     */
    public long getStartedAt() {
        return startedAt;
    }

    /**
     * Returns the current player ID.
     * Reads <code>currentPlayerID</code>.
     *
     * @return the current player ID
     */
    public int getCurrentPlayerID() {
        return currentPlayerID;
    }

    /**
     * Returns the cards.
     * Reads <code>cards</code>.
     *
     * @return the cards
     */
    public List<CardData> getCards() {
        return cards;
    }

    /**
     * Returns the clues.
     *
     * @return the clues
     */
    public List<CardData> getClues() {
        return clues == null ? List.of() : clues;
    }

    /**
     * Reports whether confirmed applies.
     *
     * @return whether confirmed applies
     */
    public boolean isConfirmed() {

        return startGame
                && matchId != null
                && hostId != null
                && startedAt > 0;
    }
}
