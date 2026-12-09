
package Networking.common;

/**
 * Enumerates the supported game action type.
 */
public enum GameActionType {
    /** Enumeration value for roll dice. */
    ROLL_DICE,
    /** Enumeration value for dice result. */
    DICE_RESULT,
    /** Enumeration value for move player. */
    MOVE_PLAYER,
    /** Enumeration value for move accepted. */
    MOVE_ACCEPTED,
    /** Enumeration value for move rejected. */
    MOVE_REJECTED,
    /** Enumeration value for end turn. */
    END_TURN,
    /** Enumeration value for turn changed. */
    TURN_CHANGED,
    /** Enumeration value for end turn rejected. */
    END_TURN_REJECTED,
    /** Enumeration value for turn timer update. */
    TURN_TIMER_UPDATE,
    /** Enumeration value for make accusation. */
    MAKE_ACCUSATION,

    /** Enumeration value for use secret passage. */
    USE_SECRET_PASSAGE,
    /** Enumeration value for secret passage accepted. */
    SECRET_PASSAGE_ACCEPTED,
    /** Enumeration value for secret passage rejected. */
    SECRET_PASSAGE_REJECTED,

    /** Enumeration value for make suggestion. */
    MAKE_SUGGESTION,
    /** Enumeration value for suggestion accepted. */
    SUGGESTION_ACCEPTED,
    /** Enumeration value for suggestion rejected. */
    SUGGESTION_REJECTED,
    /** Enumeration value for suggestion refuted. */
    SUGGESTION_REFUTED,
    /** Enumeration value for suggestion not refuted. */
    SUGGESTION_NOT_REFUTED,

    /** Enumeration value for accusation rejected. */
    ACCUSATION_REJECTED,
    /** Enumeration value for accusation correct. */
    ACCUSATION_CORRECT,
    /** Enumeration value for accusation incorrect. */
    ACCUSATION_INCORRECT,

    /** Enumeration value for player eliminated. */
    PLAYER_ELIMINATED,
    /** Enumeration value for match without winner. */
    MATCH_WITHOUT_WINNER,
    /** Enumeration value for player kicked AFK. */
    PLAYER_KICKED_AFK,

    /** Enumeration value for refutation choice request. */
    REFUTATION_CHOICE_REQUEST,
    /** Enumeration value for select refutation card. */
    SELECT_REFUTATION_CARD,
    /** Enumeration value for refutation choice closed. */
    REFUTATION_CHOICE_CLOSED,
    /** Enumeration value for refutation choice rejected. */
    REFUTATION_CHOICE_REJECTED,
    /** Enumeration value for admin pause state. */
    ADMIN_PAUSE_STATE,
    /** Enumeration value for admin action rejected. */
    ADMIN_ACTION_REJECTED,
    /** Enumeration value for admin teleport. */
    ADMIN_TELEPORT
}
