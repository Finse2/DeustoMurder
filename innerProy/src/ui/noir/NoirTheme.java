package ui.noir;

import java.awt.Color;
import java.awt.Font;

public final class NoirTheme {

    private NoirTheme() {}

    // BACKGROUNDS
    public static final Color BACKGROUND =
            new Color(16, 13, 16);

    public static final Color PANEL =
            new Color(25, 19, 23);

    public static final Color SURFACE =
            new Color(36, 25, 30);

    public static final Color HOVER =
            new Color(55, 33, 40);

    // ACCENTS
    public static final Color CRIMSON =
            new Color(163, 43, 67);

    public static final Color DARK_CRIMSON =
            new Color(80, 33, 43);

    public static final Color GOLD =
            new Color(183, 154, 116);

    // TEXT
    public static final Color TEXT =
            new Color(241, 229, 207);

    public static final Color SECONDARY_TEXT =
            new Color(163, 143, 125);

    // BORDERS
    public static final Color BORDER =
            new Color(112, 81, 61);

    public static final Color INNER_BORDER =
            new Color(78, 48, 56);

    // STATUS COLORS
    public static final Color SUCCESS =
            new Color(101, 187, 135);

    public static final Color DANGER =
            new Color(190, 65, 78);

    // FONTS
    public static final Font TITLE_FONT =
            new Font("Georgia", Font.BOLD, 18);

    public static final Font SUBTITLE_FONT =
            new Font("Monospaced", Font.PLAIN, 10);

    public static final Font BODY_FONT =
            new Font("Arial", Font.PLAIN, 12);

    // EVIDENCE CARD COLORS

    public static final Color SUSPECT_CARD =
            new Color(80, 33, 43);

    public static final Color SUSPECT_ACCENT =
            new Color(201, 139, 139);

    public static final Color WEAPON_CARD =
            new Color(80, 61, 40);

    public static final Color WEAPON_ACCENT =
            new Color(209, 173, 114);

    public static final Color LOCATION_CARD =
            new Color(36, 64, 71);

    public static final Color LOCATION_ACCENT =
            new Color(131, 180, 181);

// EVIDENCE CARD DIMENSIONS

    public static final int CARD_WIDTH = 112;

    public static final int CARD_HEIGHT = 165;

    public static final int CARD_RADIUS = 12;

    public static final int CARD_GAP = 12;

    public static final Font CARD_TITLE_FONT =
            new Font("Georgia", Font.BOLD, 13);

    public static final Font CARD_CATEGORY_FONT =
            new Font("Georgia", Font.BOLD, 10);

    // CHAT COLORS

    public static final Color CHAT_BACKGROUND =
            new Color(16, 13, 16);

    public static final Color CHAT_MY_BUBBLE =
            new Color(58, 34, 43);

    public static final Color CHAT_OTHER_BUBBLE =
            new Color(36, 27, 32);

    public static final Color CHAT_SYSTEM_BUBBLE =
            new Color(48, 40, 29);

    public static final Color CHAT_MY_BORDER =
            new Color(133, 67, 82);

    public static final Color CHAT_OTHER_BORDER =
            new Color(78, 48, 56);

    public static final Color CHAT_SYSTEM_BORDER =
            new Color(137, 112, 77);

    public static final Color CHAT_ONLINE =
            new Color(101, 187, 135);

// CHAT FONTS

    public static final Font CHAT_MESSAGE_FONT =
            new Font("Arial", Font.PLAIN, 12);

    public static final Font CHAT_USERNAME_FONT =
            new Font("Georgia", Font.BOLD, 12);

    public static final Font CHAT_TIMESTAMP_FONT =
            new Font("Monospaced", Font.PLAIN, 10);

    public static final Font CHAT_CHANNEL_FONT =
            new Font("Georgia", Font.BOLD, 11);

}