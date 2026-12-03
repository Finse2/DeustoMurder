package ui.achievements;

import achievements.AchievementLevel;
import ui.noir.NoirTheme;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

public final class AchievementTierBadge extends JComponent {
    private final AchievementViewModel model;
    public AchievementTierBadge(AchievementViewModel model) {
        this.model = model;
        setPreferredSize(new Dimension(86, 86));
        setMinimumSize(getPreferredSize());
        setToolTipText(model.masked() ? "Classified" : model.level().getDisplayName());
        getAccessibleContext();
    }

    public static Color color(AchievementLevel level) {
        return switch (level) {
            case LOCKED -> NoirTheme.SECONDARY_TEXT;
            case BRONZE -> new Color(188, 130, 86);
            case GOLD -> new Color(222, 186, 98);
            case DIAMOND -> new Color(136, 209, 229);
            case CHAMP -> new Color(231, 141, 174);
        };
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int size = Math.min(getWidth(), getHeight()) - 6;
            if (size <= 0) return;
            int x = (getWidth() - size) / 2, y = (getHeight() - size) / 2;
            Color accent = color(model.level());
            g.setColor(NoirTheme.BACKGROUND); g.fillOval(x, y, size, size);
            g.setColor(accent); g.setStroke(new BasicStroke(1.7f)); g.drawOval(x + 1, y + 1, size - 2, size - 2);
            BufferedImage icon = model.icon();
            if (icon != null && !model.masked()) {
                if (!model.level().isUnlocked()) g.setComposite(AlphaComposite.SrcOver.derive(.46f));
                drawFit(g, icon, x + size / 7, y + size / 7, size * 5 / 7);
                g.setComposite(AlphaComposite.SrcOver);
            } else {
                g.setColor(accent); g.setFont(NoirTheme.TITLE_FONT.deriveFont(30f));
                String glyph = model.masked() ? "?" : model.level().isUnlocked() ? "★" : "◇";
                FontMetrics fm = g.getFontMetrics();
                g.drawString(glyph, x + (size - fm.stringWidth(glyph)) / 2,
                        y + (size - fm.getHeight()) / 2 + fm.getAscent());
            }
            if (model.border() != null && !model.masked()) drawFit(g, model.border(), x, y, size);
        } finally { g.dispose(); }
    }
    private static void drawFit(Graphics2D g, BufferedImage image, int x, int y, int size) {
        double scale = (double) size / Math.max(image.getWidth(), image.getHeight());
        int w = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(image.getHeight() * scale));
        g.drawImage(image, x + (size - w) / 2, y + (size - h) / 2, w, h, null);
    }
}
