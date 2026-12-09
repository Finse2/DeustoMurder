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

/**
 * Represents the investigation skin.
 */
final class InvestigationSkin {
    /** Ink stored as <code>Color</code>. */
    static final Color INK = new Color(14, 11, 16);
    /** Panel stored as <code>Color</code>. */
    static final Color PANEL = new Color(23, 17, 22);
    /** Surface stored as <code>Color</code>. */
    static final Color SURFACE = new Color(36, 25, 30);
    /** Gold stored as <code>Color</code>. */
    static final Color GOLD = new Color(191, 157, 111);
    /** Ivory stored as <code>Color</code>. */
    static final Color IVORY = new Color(242, 229, 208);
    /** Muted stored as <code>Color</code>. */
    static final Color MUTED = new Color(174, 155, 140);
    /** Crimson stored as <code>Color</code>. */
    static final Color CRIMSON = new Color(104, 35, 54);
    /** Edge stored as <code>Color</code>. */
    static final Color EDGE = new Color(101, 76, 57);
    /** Heading stored as <code>Font</code>. */
    static final Font HEADING = new Font("Georgia", Font.BOLD, 16);
    /** Detail stored as <code>Font</code>. */
    static final Font DETAIL = new Font("SansSerif", Font.PLAIN, 11);
    /** Tool title stored as <code>Font</code>. */
    private static final Font TOOL_TITLE = new Font("Georgia", Font.BOLD, 11);
    /** Tool detail stored as <code>Font</code>. */
    private static final Font TOOL_DETAIL = new Font("SansSerif", Font.PLAIN, 9);
    /** Outline stored as <code>BasicStroke</code>. */
    private static final BasicStroke OUTLINE = new BasicStroke(1f);
    /** Icon stroke stored as <code>BasicStroke</code>. */
    private static final BasicStroke ICON_STROKE = new BasicStroke(1.35f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    /**
     * Creates a new <code>InvestigationSkin</code>.
     */
    private InvestigationSkin() {}

    /**
     * Returns the result of the graphics operation.
     *
     * @param source source (<code>Graphics</code>)
     * @return the resulting <code>Graphics2D</code> value
     */
    static Graphics2D graphics(Graphics source) {
        Graphics2D g = (Graphics2D) source.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    /**
     * Returns the result of the plate operation.
     *
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param w w (<code>double</code>)
     * @param h h (<code>double</code>)
     * @param corner corner (<code>double</code>)
     * @return the resulting <code>Shape</code> value
     */
    static Shape plate(double x, double y, double w, double h, double corner) {
        double c = Math.max(0, Math.min(corner, Math.min(w, h) / 2));
        Path2D p = new Path2D.Double();
        p.moveTo(x + c, y); p.lineTo(x + w - c, y);
        p.lineTo(x + w, y + c); p.lineTo(x + w, y + h - c);
        p.lineTo(x + w - c, y + h); p.lineTo(x + c, y + h);
        p.lineTo(x, y + h - c); p.lineTo(x, y + c); p.closePath();
        return p;
    }

    /**
     * Paints the plate.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param active active (<code>boolean</code>)
     * @param pressed pressed (<code>boolean</code>)
     * @param danger danger (<code>boolean</code>)
     */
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

    /**
     * Returns the result of the frame operation.
     *
     * @param padding padding (<code>int</code>)
     * @return the resulting <code>Border</code> value
     */
    static Border frame(int padding) { return new FrameBorder(padding); }

    /**
     * Represents the frame border.
     * Extends <code>AbstractBorder</code>.
     */
    private static final class FrameBorder extends AbstractBorder {
        /** Padding stored as <code>int</code>. */
        private final int padding;
        /**
         * Creates a new <code>FrameBorder</code>.
         * Updates <code>this.padding</code>.
         *
         * @param padding padding (<code>int</code>)
         */
        FrameBorder(int padding) { this.padding = Math.max(3, padding); }
        /**
         * Returns the border insets.
         *
         * @param c c (<code>Component</code>)
         * @param i i (<code>Insets</code>)
         * @return the border insets
         */
        @Override public Insets getBorderInsets(Component c, Insets i) {
            i.top = i.left = i.bottom = i.right = padding; return i;
        }
        /**
         * Returns the border insets.
         *
         * @param c c (<code>Component</code>)
         * @return the border insets
         */
        @Override public Insets getBorderInsets(Component c) { return new Insets(padding, padding, padding, padding); }
        /**
         * Paints the border.
         *
         * @param c c (<code>Component</code>)
         * @param graphics graphics (<code>Graphics</code>)
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         * @param w w (<code>int</code>)
         * @param h h (<code>int</code>)
         */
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

    /**
     * Returns the result of the section label operation.
     *
     * @param text text (<code>String</code>)
     * @return the resulting <code>JLabel</code> value
     */
    static JLabel sectionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(HEADING); label.setForeground(IVORY); return label;
    }

    /**
     * Returns the result of the command operation.
     *
     * @param title title (<code>String</code>)
     * @param detail detail (<code>String</code>)
     * @param icon icon (<code>String</code>)
     * @param portrait portrait (<code>BufferedImage</code>)
     * @param action action (<code>Runnable</code>)
     * @return the resulting <code>JButton</code> value
     */
    static JButton command(String title, String detail, String icon, BufferedImage portrait, Runnable action) {
        JButton button = new Command(title, detail, icon, portrait);
        if (action != null) button.addActionListener(e -> action.run());
        return button;
    }

    /**
     * Returns the result of the compact operation.
     * Delegates to <code>command</code>.
     *
     * @param title title (<code>String</code>)
     * @return the resulting <code>JButton</code> value
     */
    static JButton compact(String title) { return command(title, "", "", null, null); }

    /**
     * Returns the result of the action operation.
     *
     * @param title title (<code>String</code>)
     * @param detail detail (<code>String</code>)
     * @param icon icon (<code>String</code>)
     * @param primary primary (<code>boolean</code>)
     * @param danger danger (<code>boolean</code>)
     * @return the resulting <code>JButton</code> value
     */
    static JButton action(String title, String detail, String icon, boolean primary, boolean danger) {
        return new ActionButton(title, detail, icon, primary, danger);
    }

    /**
     * Returns the result of the mix operation.
     *
     * @param from from (<code>Color</code>)
     * @param to to (<code>Color</code>)
     * @param amount amount (<code>double</code>)
     * @return the resulting <code>Color</code> value
     */
    private static Color mix(Color from, Color to, double amount) {
        double t = Math.max(0, Math.min(1, amount));
        return new Color((int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * t),
                (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * t),
                (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * t));
    }

    /**
     * Represents the action button.
     * Extends <code>JButton</code>.
     */
    private static final class ActionButton extends JButton {
        /** Title stored as <code>Font</code>. */
        private static final Font TITLE = new Font("Georgia", Font.BOLD, 13);
        /** Subtitle stored as <code>Font</code>. */
        private static final Font SUBTITLE = new Font("SansSerif", Font.PLAIN, 10);
        /** Detail stored as <code>String</code>. */
        private final String detail, icon;
        /** Primary stored as <code>boolean</code>. */
        private final boolean primary, danger;
        /** Emphasis stored as <code>double</code>. */
        private double emphasis;
        /** Updated at stored as <code>long</code>. */
        private long updatedAt;
        /** Animation stored as <code>Timer</code>. */
        private final Timer animation = new Timer(16, e -> tick());

        /**
         * Creates a new <code>ActionButton</code>.
         *
         * @param title title (<code>String</code>)
         * @param detail detail (<code>String</code>)
         * @param icon icon (<code>String</code>)
         * @param primary primary (<code>boolean</code>)
         * @param danger danger (<code>boolean</code>)
         */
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
        /**
         * Returns the result of the target operation.
         *
         * @return the resulting <code>double</code> value
         */
        private double target() {
            return isEnabled() && (isSelected() || getModel().isRollover() || getModel().isPressed() || hasFocus()) ? 1 : 0;
        }
        /**
         * Updates the value or state handled by this method.
         */
        private void update() {
            if (!isShowing() || !isEnabled()) { animation.stop(); emphasis = target(); repaint(); return; }
            if (Math.abs(emphasis - target()) < .008) { emphasis = target(); animation.stop(); repaint(); return; }
            if (!animation.isRunning()) { updatedAt = System.nanoTime(); animation.start(); }
            repaint();
        }
        /**
         * Performs the tick operation.
         */
        private void tick() {
            if (!isShowing()) { animation.stop(); return; }
            long now = System.nanoTime();
            double dt = Math.max(0, Math.min(.05, (now - updatedAt) / 1e9)); updatedAt = now;
            emphasis += (target() - emphasis) * (1 - Math.exp(-19 * dt));
            if (Math.abs(emphasis - target()) < .008) { emphasis = target(); animation.stop(); }
            repaint();
        }
        /**
         * Removes the notify.
         */
        @Override public void removeNotify() { animation.stop(); super.removeNotify(); }
        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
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
        /**
         * Returns the result of the ellipsize operation.
         *
         * @param fm fm (<code>FontMetrics</code>)
         * @param text text (<code>String</code>)
         * @param width width (<code>int</code>)
         * @return the resulting <code>String</code> value
         */
        private static String ellipsize(FontMetrics fm, String text, int width) {
            if (width <= 0) return "";
            if (fm.stringWidth(text) <= width) return text;
            int end = text.length();
            while (end > 0 && fm.stringWidth(text.substring(0,end) + "…") > width) end--;
            return end == 0 ? "" : text.substring(0,end) + "…";
        }
        /**
         * Draws the action icon.
         *
         * @param g graphics context used for rendering
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         * @param icon icon (<code>String</code>)
         */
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

    /**
     * Represents the command.
     * Extends <code>JButton</code>.
     */
    private static final class Command extends JButton {
        /** Detail stored as <code>String</code>. */
        private final String detail, icon;
        /** Portrait stored as <code>BufferedImage</code>. */
        private final BufferedImage portrait;
        /**
         * Creates a new <code>Command</code>.
         *
         * @param title title (<code>String</code>)
         * @param detail detail (<code>String</code>)
         * @param icon icon (<code>String</code>)
         * @param portrait portrait (<code>BufferedImage</code>)
         */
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
        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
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
        /**
         * Paints the icon.
         *
         * @param g graphics context used for rendering
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         */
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
