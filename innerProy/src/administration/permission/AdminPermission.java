
package administration.permission;

/**
 * Enumerates the supported admin permission.
 */
public enum AdminPermission {

    // ADMINISTRATIVE CONSOLE

    /** Enumeration value for access admin terminal. */
    ACCESS_ADMIN_TERMINAL,

    /** Enumeration value for view server status. */
    VIEW_SERVER_STATUS,

    /** Enumeration value for view audit log. */
    VIEW_AUDIT_LOG,

    // SESSION MANAGEMENT

    /** Enumeration value for pause match. */
    PAUSE_MATCH,

    /** Enumeration value for resume match. */
    RESUME_MATCH,

    // INVESTIGATION OVERRIDES

    /** Enumeration value for inspect player hands. */
    INSPECT_PLAYER_HANDS,

    /** Enumeration value for view solution. */
    VIEW_SOLUTION,

    /** Enumeration value for override dice. */
    OVERRIDE_DICE,

    /** Enumeration value for teleport player. */
    TELEPORT_PLAYER,

    // SYSTEM OVERRIDES

    /** Enumeration value for reset match. */
    RESET_MATCH,

    /** Enumeration value for collapse match. */
    COLLAPSE_MATCH,

    // SPECIAL GAME MODE

    /** Enumeration value for manage architect trial. */
    MANAGE_ARCHITECT_TRIAL,
    /** Enumeration value for grant achievements. */
    GRANT_ACHIEVEMENTS,
    /** Enumeration value for set turn time. */
    SET_TURN_TIME,
    /** Enumeration value for force win. */
    FORCE_WIN,
    /** Enumeration value for kick player. */
    KICK_PLAYER,
    /** Enumeration value for reset achievements. */
    RESET_ACHIEVEMENTS
}
