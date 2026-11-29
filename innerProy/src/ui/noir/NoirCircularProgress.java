
package ui.noir;

import javax.swing.*;
import java.awt.*;

public final class NoirCircularProgress extends JComponent {

    private int maximum = 60;
    private int value = 60;

    private String subtitle = "SECONDS";

    private Color progressColor = NoirTheme.GOLD;

    public NoirCircularProgress() {

        setOpaque(false);

        setPreferredSize(new Dimension(92, 92));
        setMinimumSize(new Dimension(65, 65));
    }

    public void setMaximum(int maximum) {

        this.maximum = Math.max(1, maximum);

        setValue(value);
    }

    public void setValue(int value) {

        this.value = Math.max(
                0,
                Math.min(maximum, value)
        );

        repaint();
    }

    public void setSubtitle(String subtitle) {

        this.subtitle = subtitle == null ? "" : subtitle;

        repaint();
    }

    public void setProgressColor(Color color) {

        progressColor = color == null
                ? NoirTheme.GOLD
                : color;

        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {

        super.paintComponent(graphics);

        Graphics2D g2 = (Graphics2D) graphics.create();

        try {

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON
            );

            int size = Math.min(
                    getWidth(),
                    getHeight()
            ) - 14;

            if (size <= 0) return;

            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;

            float thickness = Math.max(
                    3f, size / 13f
            );

            g2.setStroke(new BasicStroke(
                    thickness,
                    BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND
            ));

            // BACKGROUND RING

            g2.setColor(NoirTheme.INNER_BORDER);

            g2.drawOval(x, y, size, size);

            // PROGRESS RING

            double progress = (double) value / maximum;

            g2.setColor(progressColor);

            g2.drawArc(
                    x, y,
                    size, size,
                    90,
                    -(int) Math.round(progress * 360)
            );

            // CENTRAL VALUE

            String text = formatValue();

            g2.setColor(NoirTheme.TEXT);

            g2.setFont(new Font(
                    "Georgia",
                    Font.BOLD,
                    Math.max(12, size / 4)
            ));

            FontMetrics fm = g2.getFontMetrics();

            g2.drawString(
                    text,
                    (getWidth() - fm.stringWidth(text)) / 2,
                    getHeight() / 2
            );

            // SUBTITLE

            g2.setColor(NoirTheme.SECONDARY_TEXT);

            g2.setFont(new Font(
                    "Monospaced",
                    Font.PLAIN,
                    Math.max(8, size / 10)
            ));

            fm = g2.getFontMetrics();

            g2.drawString(
                    subtitle,
                    (getWidth() - fm.stringWidth(subtitle)) / 2,
                    getHeight() / 2 + 15
            );

        } finally {

            g2.dispose();
        }
    }

    private String formatValue() {

        if (maximum >= 60) {

            int minutes = value / 60;
            int seconds = value % 60;

            return String.format(
                    "%02d:%02d",
                    minutes,
                    seconds
            );
        }

        return String.valueOf(value);
    }
}
