package ui.noir;

import java.awt.Color;
import java.awt.Font;

/**
 * Represents the noir theme.
 */
public final class NoirTheme {

    /**
     * Creates a new <code>NoirTheme</code>.
     */
    private NoirTheme() {}

    // BACKGROUNDS
    /** Background stored as <code>Color</code>. */
    public static final Color BACKGROUND =
            new Color(16, 13, 16);

    /** Panel stored as <code>Color</code>. */
    public static final Color PANEL =
            new Color(25, 19, 23);

    /** Surface stored as <code>Color</code>. */
    public static final Color SURFACE =
            new Color(36, 25, 30);

    /** Hover stored as <code>Color</code>. */
    public static final Color HOVER =
            new Color(55, 33, 40);

    // ACCENTS
    /** Crimson stored as <code>Color</code>. */
    public static final Color CRIMSON =
            new Color(163, 43, 67);

    /** Dark crimson stored as <code>Color</code>. */
    public static final Color DARK_CRIMSON =
            new Color(80, 33, 43);

    /** Gold stored as <code>Color</code>. */
    public static final Color GOLD =
            new Color(183, 154, 116);

    // TEXT
    /** Text stored as <code>Color</code>. */
    public static final Color TEXT =
            new Color(241, 229, 207);

    /** Secondary text stored as <code>Color</code>. */
    public static final Color SECONDARY_TEXT =
            new Color(163, 143, 125);

    // BORDERS
    /** Border stored as <code>Color</code>. */
    public static final Color BORDER =
            new Color(112, 81, 61);

    /** Inner border stored as <code>Color</code>. */
    public static final Color INNER_BORDER =
            new Color(78, 48, 56);

    // STATUS COLORS
    /** Success stored as <code>Color</code>. */
    public static final Color SUCCESS =
            new Color(101, 187, 135);

    /** Danger stored as <code>Color</code>. */
    public static final Color DANGER =
            new Color(190, 65, 78);

    // FONTS
    /** Title font stored as <code>Font</code>. */
    public static final Font TITLE_FONT =
            new Font("Georgia", Font.BOLD, 18);

    /** Subtitle font stored as <code>Font</code>. */
    public static final Font SUBTITLE_FONT =
            new Font("Monospaced", Font.PLAIN, 10);

    /** Body font stored as <code>Font</code>. */
    public static final Font BODY_FONT =
            new Font("Arial", Font.PLAIN, 12);

    // EVIDENCE CARD COLORS

    /** Suspect card stored as <code>Color</code>. */
    public static final Color SUSPECT_CARD =
            new Color(80, 33, 43);

    /** Suspect accent stored as <code>Color</code>. */
    public static final Color SUSPECT_ACCENT =
            new Color(201, 139, 139);

    /** Weapon card stored as <code>Color</code>. */
    public static final Color WEAPON_CARD =
            new Color(80, 61, 40);

    /** Weapon accent stored as <code>Color</code>. */
    public static final Color WEAPON_ACCENT =
            new Color(209, 173, 114);

    /** Location card stored as <code>Color</code>. */
    public static final Color LOCATION_CARD =
            new Color(36, 64, 71);

    /** Location accent stored as <code>Color</code>. */
    public static final Color LOCATION_ACCENT =
            new Color(131, 180, 181);

// EVIDENCE CARD DIMENSIONS

    /** Card width stored as <code>int</code>. */
    public static final int CARD_WIDTH = 112;

    /** Card height stored as <code>int</code>. */
    public static final int CARD_HEIGHT = 165;

    /** Card radius stored as <code>int</code>. */
    public static final int CARD_RADIUS = 12;

    /** Card gap stored as <code>int</code>. */
    public static final int CARD_GAP = 12;

    /** Card title font stored as <code>Font</code>. */
    public static final Font CARD_TITLE_FONT =
            new Font("Georgia", Font.BOLD, 13);

    /** Card category font stored as <code>Font</code>. */
    public static final Font CARD_CATEGORY_FONT =
            new Font("Georgia", Font.BOLD, 10);

    // CHAT COLORS

    /** Chat background stored as <code>Color</code>. */
    public static final Color CHAT_BACKGROUND =
            new Color(16, 13, 16);

    /** Chat my bubble stored as <code>Color</code>. */
    public static final Color CHAT_MY_BUBBLE =
            new Color(58, 34, 43);

    /** Chat other bubble stored as <code>Color</code>. */
    public static final Color CHAT_OTHER_BUBBLE =
            new Color(36, 27, 32);

    /** Chat system bubble stored as <code>Color</code>. */
    public static final Color CHAT_SYSTEM_BUBBLE =
            new Color(48, 40, 29);

    /** Chat my border stored as <code>Color</code>. */
    public static final Color CHAT_MY_BORDER =
            new Color(133, 67, 82);

    /** Chat other border stored as <code>Color</code>. */
    public static final Color CHAT_OTHER_BORDER =
            new Color(78, 48, 56);

    /** Chat system border stored as <code>Color</code>. */
    public static final Color CHAT_SYSTEM_BORDER =
            new Color(137, 112, 77);

    /** Chat online stored as <code>Color</code>. */
    public static final Color CHAT_ONLINE =
            new Color(101, 187, 135);

// CHAT FONTS

    /** Chat message font stored as <code>Font</code>. */
    public static final Font CHAT_MESSAGE_FONT =
            new Font("Arial", Font.PLAIN, 12);

    /** Chat username font stored as <code>Font</code>. */
    public static final Font CHAT_USERNAME_FONT =
            new Font("Georgia", Font.BOLD, 12);

    /** Chat timestamp font stored as <code>Font</code>. */
    public static final Font CHAT_TIMESTAMP_FONT =
            new Font("Monospaced", Font.PLAIN, 10);

    /** Chat channel font stored as <code>Font</code>. */
    public static final Font CHAT_CHANNEL_FONT =
            new Font("Georgia", Font.BOLD, 11);

}