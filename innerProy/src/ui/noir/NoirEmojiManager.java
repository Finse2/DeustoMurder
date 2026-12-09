package ui.noir;

import javax.swing.text.*;
import javax.swing.*;
import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Represents the noir emoji manager.
 */
public final class NoirEmojiManager {

    /** Emoji directory stored as <code>Path</code>. */
    private static final Path EMOJI_DIRECTORY =
            utils.AppPaths.resolve("innerProy", "ressources", "emojis");

    /** Categories stored as <code>String[]</code>. */
    private static final String[] CATEGORIES = {
            "faces",
            "investigation",
            "reactions"
    };

    /** Cache stored as <code>Map&lt;String, ImageIcon&gt;</code>. */
    private static final Map<String, ImageIcon> CACHE =
            new HashMap<>();

    /**
     * Creates a new <code>NoirEmojiManager</code>.
     */
    private NoirEmojiManager() {
    }

    // CONVERT EMOJI TO FILENAME

    /**
     * Returns the file name.
     *
     * @param emoji emoji (<code>String</code>)
     * @return the file name
     */
    public static String getFileName(String emoji) {

        StringJoiner name = new StringJoiner("-");

        emoji.codePoints()
                .filter(cp -> cp != 0xFE0F)
                .forEach(cp ->
                        name.add(Integer.toHexString(cp))
                );

        return name + ".png";
    }

    // FIND EMOJI FILE

    /**
     * Finds the emoji.
     *
     * @param fileName file name (<code>String</code>)
     * @return the resulting <code>Path</code> value
     */
    private static Path findEmoji(String fileName) {

        for (String category : CATEGORIES) {

            Path path = EMOJI_DIRECTORY
                    .resolve(category)
                    .resolve(fileName);

            if (Files.isRegularFile(path)) {
                return path;
            }
        }

        return null;
    }

    // LOAD AND SCALE EMOJI

    /**
     * Returns the icon.
     *
     * @param emoji emoji (<code>String</code>)
     * @param size size (<code>int</code>)
     * @return the icon
     */
    public static ImageIcon getIcon(String emoji, int size) {

        String fileName = getFileName(emoji);

        String key = fileName + ":" + size;

        if (CACHE.containsKey(key)) {
            return CACHE.get(key);
        }

        Path path = findEmoji(fileName);

        if (path == null) {
            return null;
        }

        ImageIcon original = new ImageIcon(
                path.toString()
        );

        if (original.getIconWidth() <= 0) {
            return null;
        }

        Image scaled = original.getImage()
                .getScaledInstance(
                        size,
                        size,
                        Image.SCALE_SMOOTH
                );

        ImageIcon icon = new ImageIcon(scaled);

        icon.setDescription(emoji);

        CACHE.put(key, icon);

        return icon;
    }

    // CHECK IF EMOJI EXISTS

    /**
     * Reports whether the emoji is present.
     *
     * @param emoji emoji (<code>String</code>)
     * @return whether the emoji is present
     */
    public static boolean hasEmoji(String emoji) {

        return findEmoji(getFileName(emoji)) != null;
    }

    /**
     * Renders the message.
     *
     * @param target target (<code>JTextPane</code>)
     * @param message message (<code>String</code>)
     * @param emojiSize emoji size (<code>int</code>)
     */
    public static void renderMessage(
            JTextPane target,
            String message,
            int emojiSize
    ) {

        StyledDocument document = target.getStyledDocument();

        SimpleAttributeSet textStyle = new SimpleAttributeSet();

        StyleConstants.setForeground(
                textStyle,
                target.getForeground()
        );

        StyleConstants.setFontFamily(
                textStyle,
                target.getFont().getFamily()
        );

        StyleConstants.setFontSize(
                textStyle,
                target.getFont().getSize()
        );

        try {

            document.remove(0, document.getLength());

            int index = 0;

            while (index < message.length()) {

                int cp = message.codePointAt(index);

                int next = index + Character.charCount(cp);

                if (next < message.length()
                        && message.codePointAt(next) == 0xFE0F) {

                    next++;
                }

                String character = message.substring(index, next);

                ImageIcon icon = getIcon(character, emojiSize);

                if (icon != null) {

                    SimpleAttributeSet iconStyle =
                            new SimpleAttributeSet();

                    StyleConstants.setIcon(iconStyle, icon);

                    document.insertString(
                            document.getLength(),
                            "\uFFFC",
                            iconStyle
                    );

                } else {

                    document.insertString(
                            document.getLength(),
                            character,
                            textStyle
                    );
                }

                index = next;
            }

        } catch (BadLocationException e) {

            throw new IllegalStateException(
                    "Could not render message",
                    e
            );
        }
    }

    /**
     * Returns the result of the measure text operation.
     *
     * @param text text (<code>String</code>)
     * @param fm fm (<code>FontMetrics</code>)
     * @param emojiSize emoji size (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    public static int measureText(
            String text,
            FontMetrics fm,
            int emojiSize
    ) {

        int width = 0;
        int index = 0;

        while (index < text.length()) {

            int cp = text.codePointAt(index);

            int next = index + Character.charCount(cp);

            if (next < text.length()
                    && text.codePointAt(next) == 0xFE0F) {

                next++;
            }

            String character = text.substring(index, next);

            if (getIcon(character, emojiSize) != null) {

                width += emojiSize;

            } else {

                width += fm.stringWidth(character);
            }

            index = next;
        }

        return width;
    }
}