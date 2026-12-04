
package ui.profile;

public record ProfileData(
        String playerName,
        int gamesPlayed,
        int gamesWon,
        int gamesLost,
        int totalPoints
) {

    private static final int XP_PER_LEVEL = 1000;

    private static final String DEFAULT_PLAYER_NAME =
            "Investigator";

    // CONSTRUCTOR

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

    public double getWinRate() {

        if (gamesPlayed == 0) {
            return 0.0;
        }

        return (double) gamesWon / gamesPlayed * 100;
    }

    public double getLossRate() {

        if (gamesPlayed == 0) {
            return 0.0;
        }

        return (double) gamesLost / gamesPlayed * 100;
    }

    public int getCompletedGames() {

        return gamesWon + gamesLost;
    }

    public int getUnresolvedGames() {

        return gamesPlayed - getCompletedGames();
    }

    // RANK SYSTEM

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

    public int getLevel() {

        return 1 + totalPoints / XP_PER_LEVEL;
    }

    public int getLevelProgress() {

        return totalPoints % XP_PER_LEVEL;
    }

    public int getXpPerLevel() {

        return XP_PER_LEVEL;
    }

    public int getXpToNextLevel() {

        return XP_PER_LEVEL - getLevelProgress();
    }

    public double getLevelProgressPercentage() {

        return (double) getLevelProgress()
                / XP_PER_LEVEL * 100;
    }

    // ACHIEVEMENTS

    public boolean hasFirstCase() {
        return gamesWon >= 1;
    }

    public boolean hasDetective() {
        return gamesWon >= 5;
    }

    public boolean hasMasterMind() {
        return gamesWon >= 25;
    }

    public boolean hasLegend() {
        return gamesWon >= 50;
    }

    public int getUnlockedAchievements() {

        int unlocked = 0;

        if (hasFirstCase()) unlocked++;
        if (hasDetective()) unlocked++;
        if (hasMasterMind()) unlocked++;
        if (hasLegend()) unlocked++;

        return unlocked;
    }

    public int getAchievementProgress(int requiredWins) {

        if (requiredWins <= 0) {

            throw new IllegalArgumentException(
                    "Required wins must be positive"
            );
        }

        return Math.min(gamesWon, requiredWins);
    }

    // PROFILE COPY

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
