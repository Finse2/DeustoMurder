package utils;

import java.awt.Font;

/**
 * Represents the all fonts.
 */
public final class AllFonts {

    /**
     * Creates a new <code>AllFonts</code>.
     */
    private AllFonts() {}


    // Georgia


    // plain
    /** Georgia plain 14 stored as <code>Font</code>. */
    public static final Font GEORGIA_PLAIN_14 = new Font("Georgia", Font.PLAIN, 14);
    /** Georgia plain 15 stored as <code>Font</code>. */
    public static final Font GEORGIA_PLAIN_15 = new Font("Georgia", Font.PLAIN, 15);
    /** Georgia plain 17 stored as <code>Font</code>. */
    public static final Font GEORGIA_PLAIN_17 = new Font("Georgia", Font.PLAIN, 17);

    // bold
    /** Georgia bold 14 stored as <code>Font</code>. */
    public static final Font GEORGIA_BOLD_14 = new Font("Georgia", Font.BOLD, 14);
    /** Georgia bold 15 stored as <code>Font</code>. */
    public static final Font GEORGIA_BOLD_15 = new Font("Georgia", Font.BOLD, 15);
    /** Georgia bold 16 stored as <code>Font</code>. */
    public static final Font GEORGIA_BOLD_16 = new Font("Georgia", Font.BOLD, 16);
    /** Georgia bold 17 stored as <code>Font</code>. */
    public static final Font GEORGIA_BOLD_17 = new Font("Georgia", Font.BOLD, 17);
    /** Georgia bold 18 stored as <code>Font</code>. */
    public static final Font GEORGIA_BOLD_18 = new Font("Georgia", Font.BOLD, 18);
    /** Georgia bold 19 stored as <code>Font</code>. */
    public static final Font GEORGIA_BOLD_19 = new Font("Georgia", Font.BOLD, 19);
    /** Georgia bold 21 stored as <code>Font</code>. */
    public static final Font GEORGIA_BOLD_21 = new Font("Georgia", Font.BOLD, 21);
    /** Georgia bold 24 stored as <code>Font</code>. */
    public static final Font GEORGIA_BOLD_24 = new Font("Georgia", Font.BOLD, 24);
    /** Georgia bold 28 stored as <code>Font</code>. */
    public static final Font GEORGIA_BOLD_28 = new Font("Georgia", Font.BOLD, 28);


    // Sans serif


    // plain
    /** Sans serif plain 10 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_PLAIN_10 = new Font("SansSerif", Font.PLAIN, 10);
    /** Sans serif plain 11 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_PLAIN_11 = new Font("SansSerif", Font.PLAIN, 11);
    /** Sans serif plain 13 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_PLAIN_13 = new Font("SansSerif", Font.PLAIN, 13);
    /** Sans serif plain 14 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_PLAIN_14 = new Font("SansSerif", Font.PLAIN, 14);
    /** Sans serif plain 15 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_PLAIN_15 = new Font("SansSerif", Font.PLAIN, 15);

    // bold
    /** Sans serif bold 12 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_BOLD_12 = new Font("SansSerif", Font.BOLD, 12);
    /** Sans serif bold 13 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_BOLD_13 = new Font("SansSerif", Font.BOLD, 13);
    /** Sans serif bold 14 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_BOLD_14 = new Font("SansSerif", Font.BOLD, 14);
    /** Sans serif bold 15 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_BOLD_15 = new Font("SansSerif", Font.BOLD, 15);
    /** Sans serif bold 22 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_BOLD_22 = new Font("SansSerif", Font.BOLD, 22);
    /** Sans serif bold 23 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_BOLD_23 = new Font("SansSerif", Font.BOLD, 23);
    /** Sans serif bold 54 stored as <code>Font</code>. */
    public static final Font SANS_SERIF_BOLD_54 = new Font("SansSerif", Font.BOLD, 54);


    // Arial


    // plain
    /** Arial plain 10 stored as <code>Font</code>. */
    public static final Font ARIAL_PLAIN_10 = new Font("Arial", Font.PLAIN, 10);
    /** Arial plain 11 stored as <code>Font</code>. */
    public static final Font ARIAL_PLAIN_11 = new Font("Arial", Font.PLAIN, 11);
    /** Arial plain 13 stored as <code>Font</code>. */
    public static final Font ARIAL_PLAIN_13 = new Font("Arial", Font.PLAIN, 13);

    // bold
    /** Arial bold 12 stored as <code>Font</code>. */
    public static final Font ARIAL_BOLD_12 = new Font("Arial", Font.BOLD, 12);
    /** Arial bold 19 stored as <code>Font</code>. */
    public static final Font ARIAL_BOLD_19 = new Font("Arial", Font.BOLD, 19);
    /** Arial bold 20 stored as <code>Font</code>. */
    public static final Font ARIAL_BOLD_20 = new Font("Arial", Font.BOLD, 20);
    /** Arial bold 22 stored as <code>Font</code>. */
    public static final Font ARIAL_BOLD_22 = new Font("Arial", Font.BOLD, 22);
    /** Arial bold 25 stored as <code>Font</code>. */
    public static final Font ARIAL_BOLD_25 = new Font("Arial", Font.BOLD, 25);
    /** Arial bold 32 stored as <code>Font</code>. */
    public static final Font ARIAL_BOLD_32 = new Font("Arial", Font.BOLD, 32);


    // Serif

    // plain
    /** Serif plain 13 stored as <code>Font</code>. */
    public static final Font SERIF_PLAIN_13 = new Font("Serif", Font.PLAIN, 13);

    // bold
    /** Serif bold 17 stored as <code>Font</code>. */
    public static final Font SERIF_BOLD_17 = new Font("Serif", Font.BOLD, 17);
    /** Serif bold 25 stored as <code>Font</code>. */
    public static final Font SERIF_BOLD_25 = new Font("Serif", Font.BOLD, 25);

    // bold italic
    /** Serif bold italic 20 stored as <code>Font</code>. */
    public static final Font SERIF_BOLD_ITALIC_20 =
            new Font("Serif", Font.BOLD | Font.ITALIC, 20);


    // Dinamicos


    /**
     * Returns the result of the georgia bold operation.
     *
     * @param size size (<code>int</code>)
     * @return the resulting <code>Font</code> value
     */
    public static Font georgiaBold(int size) {
        return new Font("Georgia", Font.BOLD, size);
    }

    /**
     * Returns the result of the georgia plain operation.
     *
     * @param size size (<code>int</code>)
     * @return the resulting <code>Font</code> value
     */
    public static Font georgiaPlain(int size) {
        return new Font("Georgia", Font.PLAIN, size);
    }

    /**
     * Returns the result of the sans serif bold operation.
     *
     * @param size size (<code>int</code>)
     * @return the resulting <code>Font</code> value
     */
    public static Font sansSerifBold(int size) {
        return new Font("SansSerif", Font.BOLD, size);
    }

    /**
     * Returns the result of the sans serif plain operation.
     *
     * @param size size (<code>int</code>)
     * @return the resulting <code>Font</code> value
     */
    public static Font sansSerifPlain(int size) {
        return new Font("SansSerif", Font.PLAIN, size);
    }

    /**
     * Returns the result of the arial bold operation.
     *
     * @param size size (<code>int</code>)
     * @return the resulting <code>Font</code> value
     */
    public static Font arialBold(int size) {
        return new Font("Arial", Font.BOLD, size);
    }

    /**
     * Returns the result of the arial plain operation.
     *
     * @param size size (<code>int</code>)
     * @return the resulting <code>Font</code> value
     */
    public static Font arialPlain(int size) {
        return new Font("Arial", Font.PLAIN, size);
    }

    /**
     * Returns the result of the serif bold operation.
     *
     * @param size size (<code>int</code>)
     * @return the resulting <code>Font</code> value
     */
    public static Font serifBold(int size) {
        return new Font("Serif", Font.BOLD, size);
    }

    /**
     * Returns the result of the serif plain operation.
     *
     * @param size size (<code>int</code>)
     * @return the resulting <code>Font</code> value
     */
    public static Font serifPlain(int size) {
        return new Font("Serif", Font.PLAIN, size);
    }

    /**
     * Returns the result of the serif bold italic operation.
     *
     * @param size size (<code>int</code>)
     * @return the resulting <code>Font</code> value
     */
    public static Font serifBoldItalic(int size) {
        return new Font("Serif", Font.BOLD | Font.ITALIC, size);
    }
}
