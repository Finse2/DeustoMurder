package ui.match.inGameScreen;

import ui.SoundEffect;
import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

final class InvestigationSkin {
    static final Color INK = new Color(14, 11, 16);
    static final Color PANEL = new Color(23, 17, 22);
    static final Color SURFACE = new Color(36, 25, 30);
    static final Color GOLD = new Color(191, 157, 111);
    static final Color IVORY = new Color(242, 229, 208);
    static final Color MUTED = new Color(174, 155, 140);
    static final Color CRIMSON = new Color(104, 35, 54);
    static final Color EDGE = new Color(101, 76, 57);
    static final Font HEADING = new Font("Georgia", Font.BOLD, 16);
    static final Font DETAIL = new Font("SansSerif", Font.PLAIN, 11);
    private static final Font TOOL_TITLE = new Font("Georgia", Font.BOLD, 11);
    private static final Font TOOL_DETAIL = new Font("SansSerif", Font.PLAIN, 9);
    private static final BasicStroke OUTLINE = new BasicStroke(1f);
    private static final BasicStroke ICON_STROKE = new BasicStroke(1.35f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    private InvestigationSkin() {}

    static Graphics2D graphics(Graphics source) {
        Graphics2D g = (Graphics2D) source.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    static Shape plate(double x, double y, double w, double h, double corner) {
        double c = Math.max(0, Math.min(corner, Math.min(w, h) / 2));
        Path2D p = new Path2D.Double();
        p.moveTo(x + c, y); p.lineTo(x + w - c, y);
        p.lineTo(x + w, y + c); p.lineTo(x + w, y + h - c);
        p.lineTo(x + w - c, y + h); p.lineTo(x + c, y + h);
        p.lineTo(x, y + h - c); p.lineTo(x, y + c); p.closePath();
        return p;
    }

    static void paintPlate(Graphics2D g, int x, int y, int w, int h, boolean active, boolean pressed, boolean danger) {
        if (w < 3 || h < 3) return;
        Shape shape = plate(x, y, w, h, 7);
        Color top = active ? (danger ? new Color(91, 29, 42) : CRIMSON) : new Color(35, 25, 30);
        Color bottom = active ? new Color(43, 18, 30) : INK;
        if (pressed) top = new Color(54, 25, 33);
        g.setPaint(new GradientPaint(x, y, top, x, y + h, bottom));
        g.fill(shape);
        g.setStroke(OUTLINE);
        g.setColor(active ? GOLD : EDGE); g.draw(shape);
        int line = Math.min(19, w / 4);
        g.setColor(new Color(191, 157, 111, active ? 220 : 95));
        g.drawLine(x + 10, y, x + 10 + line, y);
        g.drawLine(x + w - 10 - line, y + h, x + w - 10, y + h);
    }

    static Border frame(int padding) { return new FrameBorder(padding); }

    private static final class FrameBorder extends AbstractBorder {
        private final int padding;
        FrameBorder(int padding) { this.padding = Math.max(3, padding); }
        @Override public Insets getBorderInsets(Component c, Insets i) {
            i.top = i.left = i.bottom = i.right = padding; return i;
        }
        @Override public Insets getBorderInsets(Component c) { return new Insets(padding, padding, padding, padding); }
        @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int w, int h) {
            if (w < 12 || h < 12) return;
            Graphics2D g = graphics(graphics);
            try {
                g.translate(x, y);
                g.setColor(new Color(0, 0, 0, 100)); g.drawRect(0, 0, w - 1, h - 1);
                g.setColor(EDGE); g.draw(plate(1, 1, w - 3, h - 3, 5));
                g.setColor(new Color(191, 157, 111, 42)); g.draw(plate(4, 4, w - 9, h - 9, 3));
                g.setColor(new Color(191, 157, 111, 165));
                int len = Math.min(13, Math.min(w, h) / 4);
                for (int xx : new int[]{7, w - 8}) for (int yy : new int[]{7, h - 8}) {
                    int dx = xx == 7 ? 1 : -1, dy = yy == 7 ? 1 : -1;
                    g.drawLine(xx, yy, xx + dx * len, yy); g.drawLine(xx, yy, xx, yy + dy * len);
                }
            } finally { g.dispose(); }
        }
    }

    static JLabel sectionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(HEADING); label.setForeground(IVORY); return label;
    }

    static JButton command(String title, String detail, String icon, BufferedImage portrait, Runnable action) {
        JButton button = new Command(title, detail, icon, portrait);
        if (action != null) button.addActionListener(e -> action.run());
        return button;
    }

    static JButton compact(String title) { return command(title, "", "", null, null); }

    static JButton action(String title, String detail, String icon, boolean primary, boolean danger) {
        return new ActionButton(title, detail, icon, primary, danger);
    }

    private static Color mix(Color from, Color to, double amount) {
        double t = Math.max(0, Math.min(1, amount));
        return new Color((int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * t),
                (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * t),
                (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * t));
    }

    private static final class ActionButton extends JButton {
        private static final Font TITLE = new Font("Georgia", Font.BOLD, 13);
        private static final Font SUBTITLE = new Font("SansSerif", Font.PLAIN, 10);
        private final String detail, icon;
        private final boolean primary, danger;
        private double emphasis;
        private long updatedAt;
        private final Timer animation = new Timer(16, e -> tick());

        ActionButton(String title, String detail, String icon, boolean primary, boolean danger) {
            super(title);
            this.detail = detail; this.icon = icon; this.primary = primary; this.danger = danger;
            setPreferredSize(new Dimension(280, 44)); setMinimumSize(new Dimension(130, 44));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 44)); setAlignmentX(Component.CENTER_ALIGNMENT);
            setOpaque(false); setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false);
            setRolloverEnabled(true); setToolTipText(detail); setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getModel().addChangeListener(e -> update());
            addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusGained(java.awt.event.FocusEvent e) { update(); }
                @Override public void focusLost(java.awt.event.FocusEvent e) { update(); }
            });
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { if (isEnabled()) SoundEffect.playHover(); }
            });
            addActionListener(e -> SoundEffect.playClick());
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0) {
                    if (isShowing()) update(); else { animation.stop(); emphasis = target(); }
                }
            });
        }
        private double target() {
            return isEnabled() && (isSelected() || getModel().isRollover() || getModel().isPressed() || hasFocus()) ? 1 : 0;
        }
        private void update() {
            if (!isShowing() || !isEnabled()) { animation.stop(); emphasis = target(); repaint(); return; }
            if (Math.abs(emphasis - target()) < .008) { emphasis = target(); animation.stop(); repaint(); return; }
            if (!animation.isRunning()) { updatedAt = System.nanoTime(); animation.start(); }
            repaint();
        }
        private void tick() {
            if (!isShowing()) { animation.stop(); return; }
            long now = System.nanoTime();
            double dt = Math.max(0, Math.min(.05, (now - updatedAt) / 1e9)); updatedAt = now;
            emphasis += (target() - emphasis) * (1 - Math.exp(-19 * dt));
            if (Math.abs(emphasis - target()) < .008) { emphasis = target(); animation.stop(); }
            repaint();
        }
        @Override public void removeNotify() { animation.stop(); super.removeNotify(); }
        @Override protected void paintComponent(Graphics graphics) {
            int w = getWidth(), h = getHeight(); if (w < 20 || h < 20) return;
            Graphics2D g = graphics(graphics);
            try {
                double t = isEnabled() ? Math.max(primary ? .48 : 0, emphasis) : 0;
                Color top = mix(new Color(33, 24, 29), danger ? new Color(100, 33, 44) : CRIMSON, t);
                Color bottom = mix(INK, new Color(49, 18, 30), t);
                if (!isEnabled()) { top = new Color(27, 21, 25); bottom = new Color(19, 15, 19); }
                if (getModel().isPressed() && isEnabled()) top = mix(top, INK, .28);
                Shape shape = plate(1, 1, w - 3, h - 3, 7);
                g.setPaint(new GradientPaint(0, 0, top, 0, h, bottom)); g.fill(shape);
                g.setColor(mix(isEnabled() ? EDGE : new Color(64, 46, 44), GOLD, t)); g.draw(shape);
                g.setColor(new Color(191,157,111,(int) (isEnabled() ? 75 + 145*t : 40)));
                g.drawLine(10,1,29,1); g.drawLine(w-29,h-2,w-10,h-2);
                Color iconColor = isEnabled() ? GOLD : new Color(104, 87, 76);
                g.setColor(iconColor); g.setStroke(ICON_STROKE);
                drawActionIcon(g, 19, h/2, icon);
                g.setColor(new Color(191,157,111, isEnabled() ? 55 : 30)); g.drawLine(35,8,35,h-8);
                g.setFont(TITLE); g.setColor(isEnabled() ? IVORY : new Color(126,113,107));
                g.drawString(ellipsize(g.getFontMetrics(), getText(), w-59), 44, h/2-2);
                g.setFont(SUBTITLE); g.setColor(isEnabled() ? MUTED : new Color(102,91,88));
                g.drawString(ellipsize(g.getFontMetrics(), detail, w-59), 44, h/2+12);
                g.setColor(iconColor); g.drawLine(w-14,h/2-4,w-10,h/2); g.drawLine(w-10,h/2,w-14,h/2+4);
                if (hasFocus() && isEnabled()) {
                    g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{2,3},0));
                    g.draw(plate(4,4,w-9,h-9,5));
                }
            } finally { g.dispose(); }
        }
        private static String ellipsize(FontMetrics fm, String text, int width) {
            if (width <= 0) return "";
            if (fm.stringWidth(text) <= width) return text;
            int end = text.length();
            while (end > 0 && fm.stringWidth(text.substring(0,end) + "…") > width) end--;
            return end == 0 ? "" : text.substring(0,end) + "…";
        }
        private static void drawActionIcon(Graphics2D g, int x, int y, String icon) {
            switch (icon) {
                case "dice" -> {
                    g.drawRoundRect(x-9,y-9,18,18,4,4);
                    for (int[] p : new int[][]{{-5,-5},{5,-5},{0,0},{-5,5},{5,5}})
                        g.fillOval(x+p[0]-1,y+p[1]-1,3,3);
                }
                case "notebook", "clues" -> {
                    g.drawRoundRect(x-7,y-10,15,20,3,3);
                    for (int i=-5;i<=5;i+=5) {g.drawLine(x-10,y+i,x-5,y+i);g.drawLine(x-2,y+i,x+5,y+i);}
                }
                case "accusation" -> {
                    g.drawOval(x-9,y-9,18,18);g.drawLine(x,y-5,x,y+1);g.fillOval(x-1,y+4,3,3);
                }
                case "end" -> {
                    g.drawRoundRect(x-9,y-9,18,18,4,4);g.drawLine(x-5,y,x+5,y);g.drawLine(x+1,y-4,x+5,y);g.drawLine(x+1,y+4,x+5,y);
                }
                default -> g.draw(plate(x-7,y-7,14,14,4));
            }
        }
    }

    private static final class Command extends JButton {
        private final String detail, icon;
        private final BufferedImage portrait;
        Command(String title, String detail, String icon, BufferedImage portrait) {
            super(title);
            this.detail = detail; this.icon = icon; this.portrait = portrait;
            boolean compact = icon.isEmpty();
            setPreferredSize(new Dimension(compact ? Math.max(38, title.length() * 8 + 18) : 106, compact ? 29 : 48));
            setMinimumSize(new Dimension(compact ? 28 : 64, compact ? 25 : 35));
            setOpaque(false); setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false);
            setRolloverEnabled(true); setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(detail.isEmpty() ? title : detail);
            addChangeListener(e -> repaint());
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { if (isEnabled()) SoundEffect.playHover(); }
            });
            addActionListener(e -> SoundEffect.playClick());
        }
        @Override protected void paintComponent(Graphics graphics) {
            int w = getWidth(), h = getHeight();
            if (w < 10 || h < 10) return;
            Graphics2D g = graphics(graphics);
            try {
                boolean active = isEnabled() && (getModel().isRollover() || getModel().isPressed() || hasFocus());
                paintPlate(g, 1, 2, w - 3, h - 5, active, getModel().isPressed(), "quit".equals(icon));
                g.setFont(TOOL_TITLE);
                g.setColor(isEnabled() ? ("quit".equals(icon) ? new Color(224, 172, 171) : IVORY) : MUTED);
                FontMetrics fm = g.getFontMetrics();
                if (icon.isEmpty()) {
                    g.drawString(getText(), (w - fm.stringWidth(getText())) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
                } else {
                    String text = getText();
                    int textWidth = fm.stringWidth(text);
                    boolean horizontal = w >= 34 + textWidth + 8;
                    int ix = horizontal ? 17 : w / 2, iy = horizontal ? h / 2 : Math.max(12, h / 2 - 9);
                    paintIcon(g, ix, iy);
                    g.setFont(TOOL_TITLE);
                    g.setColor(isEnabled() ? ("quit".equals(icon) ? new Color(224, 172, 171) : IVORY) : MUTED);
                    if (horizontal) {
                        int tx = 34; boolean sub = w >= tx + g.getFontMetrics(TOOL_DETAIL).stringWidth(detail) + 5 && h >= 40;
                        g.drawString(text, tx, sub ? h / 2 - 2 : (h + fm.getAscent() - fm.getDescent()) / 2);
                        if (sub) { g.setFont(TOOL_DETAIL); g.setColor(MUTED); g.drawString(detail, tx, h / 2 + 11); }
                    } else if (textWidth + 8 <= w) {
                        g.drawString(text, (w - textWidth) / 2, h - 8);
                    }
                }
                if (hasFocus() && isEnabled()) {
                    g.setColor(GOLD); g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{2, 3}, 0));
                    g.draw(plate(4, 5, w - 9, h - 11, 4));
                }
            } finally { g.dispose(); }
        }
        private void paintIcon(Graphics2D g, int x, int y) {
            g.setColor(GOLD); g.setStroke(ICON_STROKE);
            if ("profile".equals(icon)) {
                Shape circle = new Ellipse2D.Double(x - 10, y - 10, 20, 20);
                g.setColor(SURFACE); g.fill(circle);
                if (portrait != null && portrait.getWidth() > 0 && portrait.getHeight() > 0) {
                    Shape clip = g.getClip(); g.clip(circle);
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    double scale = Math.max(20.0 / portrait.getWidth(), 20.0 / portrait.getHeight());
                    int iw = (int) Math.ceil(portrait.getWidth() * scale), ih = (int) Math.ceil(portrait.getHeight() * scale);
                    g.drawImage(portrait, x - iw / 2, y - ih / 2, iw, ih, null); g.setClip(clip);
                } else { g.setColor(MUTED); g.fillOval(x - 3, y - 6, 6, 6); g.fillRoundRect(x - 6, y + 1, 12, 8, 6, 6); }
                g.setColor(GOLD); g.draw(circle);
            } else if ("settings".equals(icon)) {
                Path2D gear = new Path2D.Double();
                for (int i = 0; i < 32; i++) {
                    double a = i * Math.PI / 16, radius = (i % 4 == 0 || i % 4 == 3) ? 7 : 10;
                    double px = x + Math.cos(a) * radius, py = y + Math.sin(a) * radius;
                    if (i == 0) gear.moveTo(px, py); else gear.lineTo(px, py);
                }
                gear.closePath(); g.draw(gear); g.drawOval(x - 3, y - 3, 6, 6);
            } else if ("quit".equals(icon)) {
                g.drawRoundRect(x - 10, y - 9, 13, 18, 2, 2);
                g.drawLine(x - 3, y, x + 10, y); g.drawLine(x + 6, y - 4, x + 10, y); g.drawLine(x + 6, y + 4, x + 10, y);
            }
        }
    }
}
