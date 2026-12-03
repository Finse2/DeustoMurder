package ui.achievements;

import ui.noir.NoirTheme;
import javax.swing.*;
import java.awt.*;

public final class AchievementProgressBar extends JProgressBar {
    public AchievementProgressBar(double fraction, Color accent, String accessibleName) {
        super(0, 1000);
        setValue((int) Math.round(1000 * Math.max(0, Math.min(1, fraction))));
        setPreferredSize(new Dimension(180, 7));
        setMinimumSize(new Dimension(40, 7));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 7));
        setOpaque(false); setBorderPainted(false);
        setForeground(accent);
        getAccessibleContext().setAccessibleName(accessibleName);
    }
    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g.setColor(NoirTheme.INNER_BORDER); g.fillRoundRect(0, 0, w, h, h, h);
            int filled = (int) Math.round(w * getPercentComplete());
            if (filled > 0) { g.setColor(getForeground()); g.fillRoundRect(0, 0, filled, h, h, h); }
        } finally { g.dispose(); }
    }
}
