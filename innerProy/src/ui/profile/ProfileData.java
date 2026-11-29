package ui.profile;

public record ProfileData(
        String playerName,
        int gamesPlayed,
        int gamesWon,
        int gamesLost,
        int totalPoints
) {

    public ProfileData {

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

    public double getWinRate() {

        if (gamesPlayed == 0) {
            return 0.0;
        }

        return (double) gamesWon / gamesPlayed * 100;
    }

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

    public int getLevel() {

        return 1 + totalPoints / 1000;
    }

    public int getLevelProgress() {

        return totalPoints % 1000;
    }
}