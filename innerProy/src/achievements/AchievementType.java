package achievements;

/**
 * Enumerates the supported achievement type.
 */
public enum AchievementType {


    // DETECTIVE ACHIEVEMENTS


    /** Enumeration value for win games. */
    WIN_GAMES(false, 1, 10, 50, 100),
    /** Enumeration value for first round win. */
    FIRST_ROUND_WIN(false, 1, 6, 11, 21),
    /** Enumeration value for win within 5 turns. */
    WIN_WITHIN_5_TURNS(false, 1, 5, 15, 30),
    /** Enumeration value for win with no more than 3 suggestions. */
    WIN_WITH_NO_MORE_THAN_3_SUGGESTIONS(false, 1, 5, 15, 30),
    /** Enumeration value for consecutive wins. */
    CONSECUTIVE_WINS(false, 2, 3, 5, 10),
    /** Enumeration value for win games lasting more than 30 rounds. */
    WIN_GAMES_LASTING_MORE_THAN_30_ROUNDS(false, 1, 5, 10, 20),


    // EXPLORATION ACHIEVEMENTS


    /** Enumeration value for total tiles moves. */
    TOTAL_TILES_MOVES(false, 100, 500, 2000, 10000),
    /** Enumeration value for visit every room in a match. */
    VISIT_EVERY_ROOM_IN_A_MATCH(false, 1, 5, 15, 30),
    /** Enumeration value for enter the same room 5 times in one match. */
    ENTER_THE_SAME_ROOM_5_TIMES_IN_ONE_MATCH(false, 1, 5, 10, 25),
    /** Enumeration value for roll double sixes. */
    ROLL_DOUBLE_SIXES(false, 1, 10, 25, 100),
    /** Enumeration value for roll double ones. */
    ROLL_DOUBLE_ONES(false, 1, 10, 25, 100),
    /** Enumeration value for roll double ones 3 times in one match. */
    ROLL_DOUBLE_ONES_3_TIMES_IN_ONE_MATCH(false, 1, 3, 5, 10),


    // MULTIPLAYER ACHIEVEMENTS


    /** Enumeration value for host completed games. */
    HOST_COMPLETED_GAMES(false, 1, 10, 50, 100),
    /** Enumeration value for play matches with a full lobby. */
    PLAY_MATCHES_WITH_A_FULL_LOBBY(false, 1, 10, 25, 50),
    /** Enumeration value for reveal cards to opponents. */
    REVEAL_CARDS_TO_OPPONENTS(false, 10, 50, 200, 500),
    /** Enumeration value for win without revealing any cards. */
    WIN_WITHOUT_REVEALING_ANY_CARDS(false, 1, 5, 15, 30),
    /** Enumeration value for defeat the same opponent. */
    DEFEAT_THE_SAME_OPPONENT(false, 1, 5, 15, 30),
    /** Enumeration value for defeat the previous match winner. */
    DEFEAT_THE_PREVIOUS_MATCH_WINNER(false, 1, 5, 15, 30),


    // FUNNY AND UNLUCKY ACHIEVEMENTS


    /** Enumeration value for make incorrect final accusations. */
    MAKE_INCORRECT_FINAL_ACCUSATIONS(false, 1, 5, 20, 50),
    /** Enumeration value for consecutive losses. */
    CONSECUTIVE_LOSSES(false, 3, 5, 10, 20),
    /** Enumeration value for make an accusation with exactly 2 correct cards. */
    MAKE_AN_ACCUSATION_WITH_EXACTLY_2_CORRECT_CARDS(false, 1, 5, 15, 30),
    /** Enumeration value for make an accusation with all 3 cards wrong. */
    MAKE_AN_ACCUSATION_WITH_ALL_3_CARDS_WRONG(false, 1, 5, 15, 30),
    /** Enumeration value for incorrectly accuse in your first turn. */
    INCORRECTLY_ACCUSE_IN_YOUR_FIRST_TURN(false, 1, 5, 10, 20),


    // CAREER ACHIEVEMENTS


    /** Enumeration value for total completed matches. */
    TOTAL_COMPLETED_MATCHES(false, 1, 10, 50, 200),
    /** Enumeration value for total suggestions made. */
    TOTAL_SUGGESTIONS_MADE(false, 10, 50, 200, 1000),
    /** Enumeration value for total final accusations. */
    TOTAL_FINAL_ACCUSATIONS(false, 5, 25, 100, 500),
    /** Enumeration value for distinct opponents played against. */
    DISTINCT_OPPONENTS_PLAYED_AGAINST(false, 3, 10, 25, 50),
    /** Enumeration value for total achievement milestones unlocked. */
    TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED(false, 10, 30, 70, 160),


    // SECRET DETECTIVE ACHIEVEMENTS


    /** Enumeration value for mind reader. */
    MIND_READER(true, 1, 2, 3, 5),
    /** Enumeration value for the broken record. */
    THE_BROKEN_RECORD(true, 1, 3, 7, 15),
    /** Enumeration value for one room wonder. */
    ONE_ROOM_WONDER(true, 1, 3, 5, 10),
    /** Enumeration value for the impostor. */
    THE_IMPOSTOR(true, 1, 2, 3, 5),


    // SECRET FUNNY ACHIEVEMENTS


    /** Enumeration value for self incrimination. */
    SELF_INCRIMINATION(true, 1, 5, 15, 30),
    /** Enumeration value for the worst suggestion. */
    THE_WORST_SUGGESTION(true, 1, 3, 7, 15),
    /** Enumeration value for the parrot. */
    THE_PARROT(true, 1, 5, 15, 30),
    /** Enumeration value for everyone suspects me. */
    EVERYONE_SUSPECTS_ME(true, 1, 3, 7, 15),


    // SECRET LUCK ACHIEVEMENTS


    /** Enumeration value for the number seven. */
    THE_NUMBER_SEVEN(true, 1, 2, 3, 5),
    /** Enumeration value for perfectly balanced. */
    PERFECTLY_BALANCED(true, 1, 5, 15, 30),
    /** Enumeration value for against all odds. */
    AGAINST_ALL_ODDS(true, 1, 3, 7, 15),
    /** Enumeration value for the unsolved case. */
    THE_UNSOLVED_CASE(true, 1, 2, 3, 5);


    // ATTRIBUTES


    /** Hidden stored as <code>boolean</code>. */
    private final boolean hidden;
    /** Requirements stored as <code>int[]</code>. */
    private final int[] requirements;


    // CONSTRUCTOR


    /**
     * Creates a new <code>AchievementType</code>.
     *
     * @param hidden hidden (<code>boolean</code>)
     * @param requirements requirements (<code>int[]</code>)
     */
    AchievementType(boolean hidden, int... requirements) {

        if (requirements.length != 4) {
            throw new IllegalArgumentException("An achievement must have four requirements.");
        }
        int previous = 0;
        for (int requirement : requirements) {

            if (requirement <= previous) {
                throw new IllegalArgumentException("Requirements must be positive and increasing.");
            }
            previous = requirement;
        }

        this.hidden = hidden;
        this.requirements = requirements.clone();
    }

    // GETTERS


    /**
     * Reports whether hidden applies.
     * Reads <code>hidden</code>.
     *
     * @return whether hidden applies
     */
    public boolean isHidden() {
        return hidden;
    }
    /**
     * Returns the code.
     * Delegates to <code>name</code>.
     *
     * @return the code
     */
    public String getCode() {
        return name();
    }
    /**
     * Returns the requirements.
     * Delegates to <code>requirements.clone</code>.
     *
     * @return the requirements
     */
    public int[] getRequirements() {
        return requirements.clone();
    }
    /**
     * Returns the requirement.
     *
     * @param level level (<code>AchievementLevel</code>)
     * @return the requirement
     */
    public int getRequirement(AchievementLevel level) {
        return switch (level) {
            case LOCKED -> 0;
            case BRONZE -> requirements[0];
            case GOLD -> requirements[1];
            case DIAMOND -> requirements[2];
            case CHAMP -> requirements[3];
        };
    }

    /**
     * Returns the highest level.
     * Reads <code>AchievementLevel.CHAMP</code>.
     *
     * @return the highest level
     */
    public AchievementLevel getHighestLevel() {
        return AchievementLevel.CHAMP;
    }


    // LEVEL EVALUATION


    /**
     * Returns the result of the evaluate level operation.
     *
     * @param progress progress (<code>long</code>)
     * @return the resulting <code>AchievementLevel</code> value
     */
    public AchievementLevel evaluateLevel(long progress) {
        if (progress < 0) {
            throw new IllegalArgumentException(
                    "Achievement progress cannot be negative."
            );
        }

        for (int i = requirements.length - 1; i >= 0; i--) {
            if (progress >= requirements[i]) {
                return AchievementLevel.fromRank(i + 1);
            }
        }
        return AchievementLevel.LOCKED;
    }

    /**
     * Returns the next level.
     *
     * @param progress progress (<code>long</code>)
     * @return the next level
     */
    public AchievementLevel getNextLevel(long progress) {
        return evaluateLevel(progress).getNextLevel();
    }
    /**
     * Reports whether completed applies.
     *
     * @param progress progress (<code>long</code>)
     * @return whether completed applies
     */
    public boolean isCompleted(long progress) {
        return evaluateLevel(progress) == getHighestLevel();
    }
}