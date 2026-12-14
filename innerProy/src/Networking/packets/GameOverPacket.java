
package Networking.packets;

import Networking.Server;
import Networking.common.Packet;
import Networking.common.PacketType;
import Networking.match.NetworkMatchResult;
import Networking.match.NetworkAchievementResult;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents the game over packet.
 * Extends <code>Packet</code>.
 */
public final class GameOverPacket extends Packet {

    /** Achievement result stored as <code>NetworkAchievementResult</code>. */
    private final NetworkAchievementResult achievementResult;

    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID =
            Server.serialVersionUID;

    /** Game over stored as <code>boolean</code>. */
    private final boolean gameOver;
    private boolean practiceMatch;
    private boolean sessionEnded;

    public boolean sessionEnded() { return sessionEnded; }

    public GameOverPacket(NetworkMatchResult result, NetworkAchievementResult evidence,
                          boolean practice, boolean sessionEnded) {
        this(result, evidence, practice);
        this.sessionEnded = sessionEnded;
    }
    /** Winner stored as <code>String</code>. */
    private final String winner;
    /** Winner ID stored as <code>int</code>. */
    private final int winnerID;

    /** Murderer stored as <code>String</code>. */
    private final String murderer;
    /** Weapon stored as <code>String</code>. */
    private final String weapon;
    /** Room stored as <code>String</code>. */
    private final String room;

    /** Match ID stored as <code>UUID</code>. */
    private final UUID matchId;

    /** Match result stored as <code>NetworkMatchResult</code>. */
    private final NetworkMatchResult matchResult;

    // LEGACY COMPLETION REQUEST

    /**
     * Creates a new <code>GameOverPacket</code>.
     *
     * @param gameOver game over (<code>boolean</code>)
     * @param winner winner (<code>String</code>)
     */
    public GameOverPacket(
            boolean gameOver,
            String winner
    ) {

        super(PacketType.GAME_OVER);

        this.gameOver = gameOver;
        this.winner = winner;
        this.winnerID = -1;

        this.murderer = null;
        this.weapon = null;
        this.room = null;

        this.matchId = null;
        this.matchResult = null;
        this.achievementResult = null;
    }

    // LEGACY DETAILED RESULT

    /**
     * Creates a new <code>GameOverPacket</code>.
     *
     * @param winnerID winner ID (<code>int</code>)
     * @param winnerName winner name (<code>String</code>)
     * @param murderer murderer (<code>String</code>)
     * @param weapon weapon (<code>String</code>)
     * @param room room (<code>String</code>)
     */
    public GameOverPacket(
            int winnerID,
            String winnerName,
            String murderer,
            String weapon,
            String room
    ) {

        super(PacketType.GAME_OVER);

        if (winnerID < 0) {

            throw new IllegalArgumentException(
                    "Winner ID cannot be negative."
            );
        }

        this.gameOver = true;
        this.winnerID = winnerID;

        this.winner = requireText(
                winnerName,
                "Winner name"
        );

        this.murderer = requireText(
                murderer,
                "Murderer"
        );

        this.weapon = requireText(
                weapon,
                "Weapon"
        );

        this.room = requireText(
                room,
                "Room"
        );

        this.matchId = null;
        this.matchResult = null;
        this.achievementResult = null;
    }

    // MATCH-AWARE COMPLETION REQUEST

    /**
     * Creates a new <code>GameOverPacket</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     * @param winnerID winner ID (<code>int</code>)
     * @param winnerName winner name (<code>String</code>)
     * @param murderer murderer (<code>String</code>)
     * @param weapon weapon (<code>String</code>)
     * @param room room (<code>String</code>)
     */
    public GameOverPacket(
            UUID matchId,
            int winnerID,
            String winnerName,
            String murderer,
            String weapon,
            String room
    ) {

        super(PacketType.GAME_OVER);

        if (winnerID < 0) {

            throw new IllegalArgumentException(
                    "Winner ID cannot be negative."
            );
        }

        this.gameOver = true;

        this.matchId =
                Objects.requireNonNull(matchId);

        this.winnerID = winnerID;

        this.winner = requireText(
                winnerName,
                "Winner name"
        );

        this.murderer = murderer;
        this.weapon = weapon;
        this.room = room;

        this.matchResult = null;
        this.achievementResult = null;
    }

    // AUTHORITATIVE SERVER RESULT
    /**
     * Creates a new <code>GameOverPacket</code>.
     *
     * @param result result (<code>NetworkMatchResult</code>)
     */
    public GameOverPacket(NetworkMatchResult result) {

        this(result, null);
    }

    /**
     * Creates a new <code>GameOverPacket</code>.
     *
     * @param result result (<code>NetworkMatchResult</code>)
     * @param achievementResult achievement result (<code>NetworkAchievementResult</code>)
     */
    public GameOverPacket(

            NetworkMatchResult result,

            NetworkAchievementResult achievementResult

    ) {

        super(PacketType.GAME_OVER);

        this.matchResult =
                Objects.requireNonNull(result);

        if (achievementResult != null) {

            achievementResult.validateAgainst(result);
        }

        this.achievementResult = achievementResult;

        this.gameOver = true;

        this.matchId = result.matchId();

        this.winnerID =
                result.getWinnerSessionId();

        this.winner =
                result.getWinnerName();

        this.murderer = result.murderer();

        this.weapon = result.weapon();

        this.room = result.room();
    }

    public GameOverPacket(NetworkMatchResult result, NetworkAchievementResult evidence, boolean practice) {
        this(result, evidence);
        practiceMatch = practice;
    }
    /** Virtual AI identities are match-local; mixed games do not enter ranked/profile results. */
    public boolean isPracticeMatch() { return practiceMatch; }

    // VALIDATION

    /**
     * Returns the result of the require text operation.
     *
     * @param text text (<code>String</code>)
     * @param fieldName field name (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private static String requireText(
            String text,
            String fieldName
    ) {

        if (text == null || text.isBlank()) {

            throw new IllegalArgumentException(
                    fieldName + " cannot be blank."
            );
        }

        return text.trim();
    }

    // GETTERS

    /**
     * Returns the game over.
     * Reads <code>gameOver</code>.
     *
     * @return the game over
     */
    public boolean getGameOver() {
        return gameOver;
    }

    /**
     * Returns the winner.
     * Reads <code>winner</code>.
     *
     * @return the winner
     */
    public String getWinner() {
        return winner;
    }

    /**
     * Returns the winner name.
     * Reads <code>winner</code>.
     *
     * @return the winner name
     */
    public String getWinnerName() {
        return winner;
    }

    /**
     * Returns the winner ID.
     * Reads <code>winnerID</code>.
     *
     * @return the winner ID
     */
    public int getWinnerID() {
        return winnerID;
    }

    /**
     * Returns the murderer.
     * Reads <code>murderer</code>.
     *
     * @return the murderer
     */
    public String getMurderer() {
        return murderer;
    }

    /**
     * Returns the weapon.
     * Reads <code>weapon</code>.
     *
     * @return the weapon
     */
    public String getWeapon() {
        return weapon;
    }

    /**
     * Returns the room.
     * Reads <code>room</code>.
     *
     * @return the room
     */
    public String getRoom() {
        return room;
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
     * Returns the match result.
     * Reads <code>matchResult</code>.
     *
     * @return the match result
     */
    public NetworkMatchResult getMatchResult() {
        return matchResult;
    }

    /**
     * Reports whether the match result is present.
     *
     * @return whether the match result is present
     */
    public boolean hasMatchResult() {
        return matchResult != null;
    }

    /**
     * Returns the achievement result.
     * Reads <code>achievementResult</code>.
     *
     * @return the achievement result
     */
    public NetworkAchievementResult getAchievementResult() {

        return achievementResult;
    }

    /**
     * Reports whether the achievement result is present.
     *
     * @return whether the achievement result is present
     */
    public boolean hasAchievementResult() {

        return achievementResult != null;
    }

    /**
     * Reports whether confirmed applies.
     *
     * @return whether confirmed applies
     */
    public boolean isConfirmed() {

        return gameOver
                && matchId != null
                && matchResult != null
                && matchId.equals(
                matchResult.matchId()
        );
    }
}
