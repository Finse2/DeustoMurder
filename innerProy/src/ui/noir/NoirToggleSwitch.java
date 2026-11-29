
package ui.noir;

import javax.swing.*;
import java.awt.*;

public final class NoirToggleSwitch extends JToggleButton {

    public NoirToggleSwitch(boolean selected) {

        setSelected(selected);

        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);

        setPreferredSize(new Dimension(56, 30));
        setMinimumSize(new Dimension(56, 30));

        setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        addItemListener(event -> repaint());
    }

    @Override
    protected void paintComponent(Graphics graphics) {

        Graphics2D g2 =
                (Graphics2D) graphics.create();

        g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        int width = getWidth() - 4;
        int height = getHeight() - 4;

        int x = 2;
        int y = 2;

        if (width <= 0 || height <= 0) {

            g2.dispose();

            return;
        }

        boolean selected = isSelected();

        // BACKGROUND

        g2.setColor(selected
                ? new Color(128, 107, 73)
                : NoirTheme.SURFACE);

        g2.fillRoundRect(
                x, y,
                width, height,
                height, height
        );

        // BORDER

        g2.setColor(selected
                ? NoirTheme.GOLD
                : NoirTheme.BORDER);

        g2.setStroke(new BasicStroke(1.3f));

        g2.drawRoundRect(
                x, y,
                width, height,
                height, height
        );

        // SWITCH THUMB

        int padding = 4;

        int thumbSize = Math.max(
                1, height - padding * 2
        );

        int thumbX = selected
                ? x + width - thumbSize - padding
                : x + padding;

        int thumbY = y + padding;

        // SHADOW

        g2.setColor(new Color(0, 0, 0, 80));

        g2.fillOval(
                thumbX, thumbY + 2,
                thumbSize, thumbSize
        );

        // THUMB COLOR

        g2.setColor(selected
                ? new Color(236, 210, 165)
                : NoirTheme.SECONDARY_TEXT);

        g2.fillOval(
                thumbX, thumbY,
                thumbSize, thumbSize
        );

        if (isFocusOwner()) {

            g2.setColor(NoirTheme.GOLD);

            g2.drawRoundRect(
                    0, 0,
                    getWidth() - 1,
                    getHeight() - 1,
                    height, height
            );
        }

        g2.dispose();
    }
}
