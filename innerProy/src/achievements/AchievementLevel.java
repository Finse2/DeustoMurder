package achievements;

public enum AchievementLevel {

    LOCKED(0),
    BRONZE(1),
    GOLD(2),
    DIAMOND(3),
    CHAMP(4);

    private final int rank;

    AchievementLevel(int rank) {
        this.rank = rank;
    }

    public int getRank() {
        return rank;
    }

    public boolean isUnlocked() {
        return this != LOCKED;
    }

    public boolean isHigherThan(AchievementLevel other) {
        return this.rank > other.rank;
    }

    public boolean isAtLeast(AchievementLevel other) {
        return this.rank >= other.rank;
    }

    public AchievementLevel getNextLevel() {
        return switch (this) {
            case LOCKED -> BRONZE;
            case BRONZE -> GOLD;
            case GOLD -> DIAMOND;
            case DIAMOND -> CHAMP;
            case CHAMP -> null;
        };
    }

    public static AchievementLevel fromRank(int rank) {
        for (AchievementLevel level : values()) {
            if (level.rank == rank) {
                return level;
            }
        }

        throw new IllegalArgumentException(
                "Invalid achievement rank: " + rank
        );
    }

    public String getDisplayName() {
        return switch (this) {
            case LOCKED -> "Locked";
            case BRONZE -> "Bronze";
            case GOLD -> "Gold";
            case DIAMOND -> "Diamond";
            case CHAMP -> "Champ";
        };
    }
}