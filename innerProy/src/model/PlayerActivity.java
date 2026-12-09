package model;

/**
 * Represents the player activity.
 */
public class PlayerActivity {
    /** Max inactive turns stored as <code>int</code>. */
    private static final int MAX_INACTIVE_TURNS = 5;
    /** Max inactive time stored as <code>long</code>. */
    private static final long MAX_INACTIVE_TIME = 10 * 60 * 1000;

    /** Inactive turns stored as <code>int</code>. */
    private int inactiveTurns;
    /** Last activity time stored as <code>long</code>. */
    private long lastActivityTime;

    /**
     * Creates a new <code>PlayerActivity</code>.
     */
    public PlayerActivity() {
        inactiveTurns = 0;
        lastActivityTime = System.currentTimeMillis();
    }

    /**
     * Registers the activity.
     */
    public void registerActivity () {
        inactiveTurns = 0;
        lastActivityTime = System.currentTimeMillis();
    }

    /**
     * Registers the inactive turn.
     */
    public void registerInactiveTurn() {
        inactiveTurns++;
    }

    /**
     * Returns the inactive turns.
     * Reads <code>inactiveTurns</code>.
     *
     * @return the inactive turns
     */
    public int getInactiveTurns() {
        return inactiveTurns;
    }

    /**
     * Returns the last activity time.
     * Reads <code>lastActivityTime</code>.
     *
     * @return the last activity time
     */
    public long getLastActivityTime() {
        return lastActivityTime;
    }

    /**
     * Reports whether the too many inactive turns is present.
     *
     * @return whether the too many inactive turns is present
     */
    public boolean hasTooManyInactiveTurns() {
        return inactiveTurns >= MAX_INACTIVE_TURNS;
    }

    /**
     * Reports whether the been inactive too long is present.
     *
     * @return whether the been inactive too long is present
     */
    public boolean hasBeenInactiveTooLong() {
        long currentTime = System.currentTimeMillis();
        return currentTime - lastActivityTime == MAX_INACTIVE_TIME;
    }



}
