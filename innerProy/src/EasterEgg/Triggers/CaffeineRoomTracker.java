package EasterEgg.Triggers;

/** Counts consecutive real visits to the two coffee locations in one match. */
public final class CaffeineRoomTracker {
    private static final int REQUIRED_VISITS = 5;
    private int streak;
    private boolean unlocked;

    /** Returns true only on the fifth qualifying room entry, once per match. */
    public boolean recordEntry(String origin, String destination) {
        if (unlocked || destination == null || destination.isBlank()
                || (origin != null && origin.equalsIgnoreCase(destination))) {
            return false;
        }
        if (!destination.equalsIgnoreCase("Maquinas")
                && !destination.equalsIgnoreCase("Cafeteria")) {
            streak = 0;
            return false;
        }
        if (++streak == REQUIRED_VISITS) {
            unlocked = true;
            return true;
        }
        return false;
    }

    public int getStreak() { return streak; }
    public boolean isUnlocked() { return unlocked; }
}
