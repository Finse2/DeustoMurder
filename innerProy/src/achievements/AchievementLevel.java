package achievements;

/**
 * Enumerates the supported achievement level.
 */
public enum AchievementLevel {

    /** Enumeration value for locked. */
    LOCKED(0),
    /** Enumeration value for bronze. */
    BRONZE(1),
    /** Enumeration value for gold. */
    GOLD(2),
    /** Enumeration value for diamond. */
    DIAMOND(3),
    /** Enumeration value for champ. */
    CHAMP(4);

    /** Rank stored as <code>int</code>. */
    private final int rank;
    /**
     * Creates a new <code>AchievementLevel</code>.
     * Updates <code>this.rank</code>.
     *
     * @param rank rank (<code>int</code>)
     */
    AchievementLevel(int rank) {
        this.rank = rank;
    }
    /**
     * Returns the rank.
     * Reads <code>rank</code>.
     *
     * @return the rank
     */
    public int getRank() {
        return rank;
    }

    /**
     * Reports whether unlocked applies.
     *
     * @return whether unlocked applies
     */
    public boolean isUnlocked() {
        return this != LOCKED;
    }

    /**
     * Reports whether higher than applies.
     *
     * @param other other (<code>AchievementLevel</code>)
     * @return whether higher than applies
     */
    public boolean isHigherThan(AchievementLevel other) {
        return this.rank > other.rank;
    }

    /**
     * Reports whether at least applies.
     *
     * @param other other (<code>AchievementLevel</code>)
     * @return whether at least applies
     */
    public boolean isAtLeast(AchievementLevel other) {
        return this.rank >= other.rank;
    }

    /**
     * Returns the next level.
     *
     * @return the next level
     */
    public AchievementLevel getNextLevel() {
        return switch (this) {
            case LOCKED -> BRONZE;
            case BRONZE -> GOLD;
            case GOLD -> DIAMOND;
            case DIAMOND -> CHAMP;
            case CHAMP -> null;
        };
    }

    /**
     * Creates a value from rank.
     *
     * @param rank rank (<code>int</code>)
     * @return the resulting <code>AchievementLevel</code> value
     */
    public static AchievementLevel fromRank(int rank) {
        for (AchievementLevel level : values()) {
            if (level.rank == rank) {
                return level;
            }
        }
        throw new IllegalArgumentException("Invalid achievement rank: " + rank);
    }
    /**
     * Returns the display name.
     *
     * @return the display name
     */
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