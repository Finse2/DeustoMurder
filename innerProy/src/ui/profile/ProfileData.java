
package ui.profile;

/**
 * Represents the data record for profile data.
 * @param playerName player name (<code>String</code>)
 * @param gamesPlayed games played (<code>int</code>)
 * @param gamesWon games won (<code>int</code>)
 * @param gamesLost games lost (<code>int</code>)
 * @param totalPoints total points (<code>int</code>)
 */
public record ProfileData(
        String playerName,
        int gamesPlayed,
        int gamesWon,
        int gamesLost,
        int totalPoints
) {

    /** Xp per level stored as <code>int</code>. */
    private static final int XP_PER_LEVEL = 1000;

    /** Default player name stored as <code>String</code>. */
    private static final String DEFAULT_PLAYER_NAME =
            "Investigator";

    // CONSTRUCTOR

    /**
     * Creates a new <code>ProfileData</code>.
     *
     * @param playerName player name (<code>String</code>)
     * @param gamesPlayed games played (<code>int</code>)
     * @param gamesWon games won (<code>int</code>)
     * @param gamesLost games lost (<code>int</code>)
     * @param totalPoints total points (<code>int</code>)
     */
    public ProfileData {

        playerName = playerName == null || playerName.isBlank()
                ? DEFAULT_PLAYER_NAME
                : playerName.trim();

        if (gamesPlayed < 0
                || gamesWon < 0
                || gamesLost < 0
                || totalPoints < 0) {

            throw new IllegalArgumentException(
                    "Statistics cannot be negative"
            );
        }

        if ((long) gamesWon + gamesLost > gamesPlayed) {

            throw new IllegalArgumentException(
                    "Invalid game statistics"
            );
        }
    }

    // DEFAULT PROFILE

    /**
     * Returns the result of the empty operation.
     *
     * @param playerName player name (<code>String</code>)
     * @return the resulting <code>ProfileData</code> value
     */
    public static ProfileData empty(String playerName) {

        return new ProfileData(
                playerName,
                0,
                0,
                0,
                0
        );
    }

    // STATISTICS

    /**
     * Returns the win rate.
     *
     * @return the win rate
     */
    public double getWinRate() {

        if (gamesPlayed == 0) {
            return 0.0;
        }

        return (double) gamesWon / gamesPlayed * 100;
    }

    /**
     * Returns the loss rate.
     *
     * @return the loss rate
     */
    public double getLossRate() {

        if (gamesPlayed == 0) {
            return 0.0;
        }

        return (double) gamesLost / gamesPlayed * 100;
    }

    /**
     * Returns the completed games.
     *
     * @return the completed games
     */
    public int getCompletedGames() {

        return gamesWon + gamesLost;
    }

    /**
     * Returns the unresolved games.
     *
     * @return the unresolved games
     */
    public int getUnresolvedGames() {

        return gamesPlayed - getCompletedGames();
    }

    // RANK SYSTEM

    /**
     * Returns the rank.
     *
     * @return the rank
     */
    public String getRank() {

        if (gamesWon >= 50) {
            return "Legendary Investigator";
        }

        if (gamesWon >= 25) {
            return "Master Detective";
        }

        if (gamesWon >= 10) {
            return "Senior Investigator";
        }

        if (gamesWon >= 5) {
            return "Detective";
        }

        return "Junior Investigator";
    }

    // LEVEL SYSTEM

    /**
     * Returns the level.
     *
     * @return the level
     */
    public int getLevel() {

        return 1 + totalPoints / XP_PER_LEVEL;
    }

    /**
     * Returns the level progress.
     *
     * @return the level progress
     */
    public int getLevelProgress() {

        return totalPoints % XP_PER_LEVEL;
    }

    /**
     * Returns the xp per level.
     * Reads <code>XP_PER_LEVEL</code>.
     *
     * @return the xp per level
     */
    public int getXpPerLevel() {

        return XP_PER_LEVEL;
    }

    /**
     * Returns the xp to next level.
     *
     * @return the xp to next level
     */
    public int getXpToNextLevel() {

        return XP_PER_LEVEL - getLevelProgress();
    }

    /**
     * Returns the level progress percentage.
     *
     * @return the level progress percentage
     */
    public double getLevelProgressPercentage() {

        return (double) getLevelProgress()
                / XP_PER_LEVEL * 100;
    }

    // ACHIEVEMENTS

    /**
     * Reports whether the first case is present.
     *
     * @return whether the first case is present
     */
    public boolean hasFirstCase() {
        return gamesWon >= 1;
    }

    /**
     * Reports whether the detective is present.
     *
     * @return whether the detective is present
     */
    public boolean hasDetective() {
        return gamesWon >= 5;
    }

    /**
     * Reports whether the master mind is present.
     *
     * @return whether the master mind is present
     */
    public boolean hasMasterMind() {
        return gamesWon >= 25;
    }

    /**
     * Reports whether the legend is present.
     *
     * @return whether the legend is present
     */
    public boolean hasLegend() {
        return gamesWon >= 50;
    }

    /**
     * Returns the unlocked achievements.
     *
     * @return the unlocked achievements
     */
    public int getUnlockedAchievements() {

        int unlocked = 0;

        if (hasFirstCase()) unlocked++;
        if (hasDetective()) unlocked++;
        if (hasMasterMind()) unlocked++;
        if (hasLegend()) unlocked++;

        return unlocked;
    }

    /**
     * Returns the achievement progress.
     *
     * @param requiredWins required wins (<code>int</code>)
     * @return the achievement progress
     */
    public int getAchievementProgress(int requiredWins) {

        if (requiredWins <= 0) {

            throw new IllegalArgumentException(
                    "Required wins must be positive"
            );
        }

        return Math.min(gamesWon, requiredWins);
    }

    // PROFILE COPY

    /**
     * Returns the result of the with player name operation.
     *
     * @param newName new name (<code>String</code>)
     * @return the resulting <code>ProfileData</code> value
     */
    public ProfileData withPlayerName(String newName) {

        return new ProfileData(
                newName,
                gamesPlayed,
                gamesWon,
                gamesLost,
                totalPoints
        );
    }
}
