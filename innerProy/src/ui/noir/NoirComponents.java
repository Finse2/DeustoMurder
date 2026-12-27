package ui.noir;

import javax.swing.*;
import java.awt.*;

/**
 * Small noir building blocks shared by several dialogs and toggle buttons.
 */
public final class NoirComponents {

    private NoirComponents() {
    }

    /**
     * Creates a gold, left-aligned section title.
     *
     * @param title title (<code>String</code>)
     * @param font font of the calling dialog (<code>Font</code>)
     * @return the title label
     */
    public static JLabel sectionTitle(String title, Font font) {

        JLabel label = new JLabel(title);

        label.setFont(font);

        label.setForeground(NoirTheme.GOLD);

        label.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        return label;
    }

    /**
     * Creates a one-pixel horizontal divider in the border color.
     *
     * @return the divider
     */
    public static JComponent divider() {

        JComponent divider = new JComponent() {

            @Override
            protected void paintComponent(Graphics g) {

                g.setColor(NoirTheme.BORDER);

                g.drawLine(
                        0, 0,
                        getWidth(), 0
                );
            }
        };

        divider.setPreferredSize(
                new Dimension(1, 1)
        );

        divider.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 1)
        );

        divider.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        return divider;
    }

    /**
     * Applies the shared look of {@link NoirCheckBox} and {@link NoirRadioButton}:
     * body font, no default painting, rollover, hand cursor and a fixed height.
     *
     * @param button toggle button (<code>AbstractButton</code>)
     * @param height row height in pixels (<code>int</code>)
     */
    static void styleToggle(AbstractButton button, int height) {

        button.setFont(NoirTheme.BODY_FONT);
        button.setForeground(NoirTheme.TEXT);

        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);

        button.setPreferredSize(new Dimension(180, height));
        button.setMinimumSize(new Dimension(100, height));
        button.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, height)
        );

        button.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );
    }
}
