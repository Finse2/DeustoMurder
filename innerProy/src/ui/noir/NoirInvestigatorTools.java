package ui.noir;

import ui.SoundEffect;
import ui.tutorial.TutorialLauncherButton;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/**
 * Represents the noir investigator tools.
 * Extends <code>JPanel</code>.
 */
public final class NoirInvestigatorTools extends JPanel {
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = new Color(191,157,111), IVORY = new Color(242,229,208), MUTED = new Color(174,155,140);
    /** Title stored as <code>Font</code>. */
    private static final Font TITLE = new Font("Georgia", Font.PLAIN, 13), DETAIL = new Font("SansSerif", Font.PLAIN, 10);
    /** Settings stored as <code>Tool</code>. */
    private final Tool settings = new Tool(false);
    /** Profile stored as <code>Tool</code>. */
    private final Tool profile = new Tool(true);
    /** Handbook stored as <code>TutorialLauncherButton</code>. */
    private final TutorialLauncherButton handbook = new TutorialLauncherButton();

    /**
     * Creates a new <code>NoirInvestigatorTools</code>.
     *
     * @param portrait portrait (<code>BufferedImage</code>)
     */
    public NoirInvestigatorTools(BufferedImage portrait) {
        super(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        setOpaque(false);
        profile.setPicture(portrait);
        add(handbook);
        add(settings);
        add(profile);
    }

    /**
     * Returns the result of the settings button operation.
     * Reads <code>settings</code>.
     *
     * @return the resulting <code>Tool</code> value
     */
    public Tool settingsButton() { return settings; }
    /**
     * Returns the result of the profile button operation.
     * Reads <code>profile</code>.
     *
     * @return the resulting <code>Tool</code> value
     */
    public Tool profileButton() { return profile; }
    /**
     * Sets the animations enabled.
     *
     * @param enabled enabled (<code>boolean</code>)
     */
    public void setAnimationsEnabled(boolean enabled) {
        handbook.setAnimationsEnabled(enabled);
        settings.setAnimationsEnabled(enabled);
        profile.setAnimationsEnabled(enabled);
    }

    /**
     * Represents the tool.
     * Extends <code>JButton</code>.
     */
    public static final class Tool extends JButton {
        /** Portrait tool stored as <code>boolean</code>. */
        private final boolean portraitTool;
        /** Picture stored as <code>BufferedImage</code>. */
        private BufferedImage picture;
        /** Motion stored as <code>boolean</code>. */
        private boolean motion = true;
        /** Emphasis stored as <code>double</code>. */
        private double emphasis;
        /** Last update stored as <code>long</code>. */
        private long lastUpdate;
        /** Animation stored as <code>MenuAnimationClock.Subscription</code>. */
        private final MenuAnimationClock.Subscription animation = MenuAnimationClock.subscribe(this::tick);
        /**
         * Creates a new <code>Tool</code>.
         *
         * @param portraitTool portrait tool (<code>boolean</code>)
         */
        private Tool(boolean portraitTool) {
            super(portraitTool ? "Profile" : "Settings");
            this.portraitTool = portraitTool;
            setPreferredSize(new Dimension(portraitTool ? 116 : 126, 48));
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(portraitTool ? "My Profile - right click to change picture" : "Display and preferences");
            getAccessibleContext().setAccessibleName(portraitTool ? "My profile and statistics" : "Settings");
            getModel().addChangeListener(e -> update());
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { update(); }
                @Override public void focusLost(FocusEvent e) { update(); }
            });
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { if (isEnabled()) SoundEffect.playHover(); }
            });
            addActionListener(e -> SoundEffect.playClick());
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
                if (isShowing()) update(); else stop();
            });
        }
        /**
         * Sets the picture.
         *
         * @param picture picture (<code>BufferedImage</code>)
         */
        public void setPicture(BufferedImage picture) { this.picture = picture; repaint(); }
        /**
         * Sets the animations enabled.
         *
         * @param enabled enabled (<code>boolean</code>)
         */
        private void setAnimationsEnabled(boolean enabled) { motion = enabled; update(); }
        /**
         * Returns the result of the target operation.
         *
         * @return the resulting <code>double</code> value
         */
        private double target() { return isEnabled() && (getModel().isRollover() || getModel().isPressed() || hasFocus()) ? 1 : 0; }
        /**
         * Updates the value or state handled by this method.
         */
        private void update() {
            if (!SwingUtilities.isEventDispatchThread()) { SwingUtilities.invokeLater(this::update); return; }
            if (!isShowing() || !motion) { animation.stop(); emphasis = isShowing() ? target() : 0; repaint(); return; }
            if (Math.abs(emphasis - target()) < .008) { emphasis = target(); animation.stop(); repaint(); return; }
            if (!animation.isRunning()) { lastUpdate = System.nanoTime(); animation.start(); }
            repaint();
        }
        /**
         * Performs the tick operation.
         */
        private void tick() {
            if (!isShowing()) { stop(); return; }
            long now = System.nanoTime();
            double dt = Math.min(.05, Math.max(0, (now - lastUpdate) / 1e9));
            lastUpdate = now;
            double target = target();
            emphasis += (target - emphasis) * (1 - Math.exp(-19 * dt));
            if (Math.abs(emphasis - target) < .008) { emphasis = target; animation.stop(); }
            repaint();
        }
        /**
         * Stops the value or state handled by this method.
         */
        private void stop() {
            if (!SwingUtilities.isEventDispatchThread()) { SwingUtilities.invokeLater(() -> { if (!isShowing()) stop(); }); return; }
            animation.stop(); emphasis = 0;
        }
        /**
         * Removes the notify.
         */
        @Override public void removeNotify() { super.removeNotify(); stop(); }
        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override protected void paintComponent(Graphics graphics) {
            int w = getWidth(), h = getHeight(), cy = h / 2;
            if (w < 50 || h < 30) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                double a = isEnabled() ? emphasis : 0;
                Path2D plate = new Path2D.Double();
                plate.moveTo(8,3); plate.lineTo(w-8,3); plate.lineTo(w-2,9); plate.lineTo(w-2,h-9);
                plate.lineTo(w-8,h-3); plate.lineTo(8,h-3); plate.lineTo(2,h-9); plate.lineTo(2,9); plate.closePath();
                g.setPaint(new GradientPaint(0,0,new Color(30,21,25,215),0,h,new Color(13,10,15,230)));
                g.fill(plate);
                if (a > .001) {
                    g.setPaint(new GradientPaint(0,0,new Color(108,32,49,(int)(195*a)),w,h,new Color(46,17,26,(int)(180*a))));
                    g.fill(plate);
                }
                g.setColor(new Color(191,157,111,(int)(65+155*a))); g.draw(plate);
                g.setColor(new Color(191,157,111,(int)(95+130*a)));
                g.drawLine(13,3,32,3); g.drawLine(w-32,h-3,w-13,h-3);
                g.setColor(new Color(191,157,111,65)); g.drawLine(43,11,43,h-11);
                if (portraitTool) paintPortrait(g,23,cy); else paintGear(g,23,cy);
                g.setFont(TITLE); g.setColor(isEnabled()?IVORY:MUTED);
                g.drawString(portraitTool?"PROFILE":"SETTINGS",51,cy-2);
                g.setFont(DETAIL); g.setColor(MUTED);
                g.drawString(portraitTool?"Case file":"Preferences",51,cy+12);
                if (getModel().isPressed() && isEnabled()) { g.setColor(new Color(255,230,190,20)); g.fill(plate); }
                if (hasFocus() && isEnabled()) {
                    g.setColor(GOLD); g.setStroke(new BasicStroke(1,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER,10,new float[]{2,3},0));
                    g.drawRect(5,6,w-11,h-13);
                }
            } finally { g.dispose(); }
        }
        /**
         * Paints the gear.
         *
         * @param g graphics context used for rendering
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         */
        private void paintGear(Graphics2D g, int x, int y) {
            Path2D gear = new Path2D.Double();
            for (int i=0;i<32;i++) {
                double angle = i*Math.PI/16, radius = (i%4==0 || i%4==3)?8:11;
                double px=x+Math.cos(angle)*radius, py=y+Math.sin(angle)*radius;
                if (i==0) gear.moveTo(px,py); else gear.lineTo(px,py);
            }
            gear.closePath(); g.setColor(GOLD); g.setStroke(new BasicStroke(1.25f)); g.draw(gear);
            g.draw(new Ellipse2D.Double(x-3.5,y-3.5,7,7));
        }
        /**
         * Paints the portrait.
         *
         * @param g graphics context used for rendering
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         */
        private void paintPortrait(Graphics2D g, int x, int y) {
            int size=27, left=x-size/2, top=y-size/2;
            Ellipse2D circle=new Ellipse2D.Double(left,top,size,size);
            g.setColor(new Color(47,37,35)); g.fill(circle);
            if (picture!=null && picture.getWidth()>0 && picture.getHeight()>0) {
                Shape clip=g.getClip(); g.clip(circle);
                double scale=Math.max(size/(double)picture.getWidth(),size/(double)picture.getHeight());
                int pw=(int)Math.ceil(picture.getWidth()*scale), ph=(int)Math.ceil(picture.getHeight()*scale);
                g.drawImage(picture,x-pw/2,y-ph/2,pw,ph,null); g.setClip(clip);
            } else {
                g.setColor(MUTED); g.fillOval(x-4,y-8,8,8); g.fillRoundRect(x-8,y+2,16,10,8,8);
            }
            g.setColor(GOLD); g.setStroke(new BasicStroke(1.15f)); g.draw(circle);
        }
    }
}
