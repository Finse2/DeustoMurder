package ui.match.inGameScreen;

import game.cosmetics.Cosmetics;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** A purely visual envelope. It never contains or receives solution data. */
final class TableEnvelope extends JComponent {
    static final Color GOLD = new Color(211, 176, 115);
    private double opening;
    void setOpening(double value) {
        double next = Math.max(0, Math.min(1, value));
        if (Double.compare(opening, next) == 0) return;
        opening = next;
        repaint();
    }
    TableEnvelope() {
        setName("table.solutionEnvelope");
        setPreferredSize(new Dimension(108, 126));
        setMinimumSize(new Dimension(70, 94));
        setToolTipText("Sealed solution — opens only after the investigation ends.");
        setOpaque(false);
    }
    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            // Reserve room above for the raised flap (74/154 body heights),
            // below for the shadow, and at the bottom for the caption.
            double availableHeight = getHeight() - 22.0;
            double w = Math.min(98.0, Math.min(getWidth() - 12.0, availableHeight / (.64 * 1.56)));
            double h = w * .64;
            if (w <= 0) return;
            double fullHeight = h * 1.56;
            double y = 2 + Math.max(0, (availableHeight - fullHeight) / 2) + h * .50;
            draw(g, (getWidth()-w)/2, y, w, h, opening, 1);
            quality(g); g.setColor(GOLD); g.setFont(new Font("SansSerif", Font.BOLD, 9));
            centered(g,"SEALED SOLUTION",getWidth()/2.0,getHeight()-6);
        } finally { g.dispose(); }
    }
    static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
    static void centered(Graphics2D g,String text,double x,double baseline) {
        g.drawString(text,(float)(x-g.getFontMetrics().stringWidth(text)/2.0),(float)baseline);
    }
    /** Draw a matching envelope at arbitrary size, with a folded flap and wax seal. */
    static void draw(Graphics2D graphics,double x,double y,double w,double h,double opening,double alpha) {
        if(w<=0 || h<=0 || alpha<=0) return;
        Graphics2D g=(Graphics2D)graphics.create();
        try {
            quality(g); g.setComposite(AlphaComposite.SrcOver.derive((float)Math.min(1,alpha)));
            g.translate(x,y); g.scale(w/240,h/154);
            g.setColor(new Color(0,0,0,90)); g.fillRoundRect(5,8,240,154,10,10);
            g.setPaint(new GradientPaint(0,0,new Color(216,188,141),0,154,new Color(143,104,72)));
            g.fillRoundRect(0,0,240,154,8,8);
            g.setColor(new Color(94,57,38)); g.setStroke(new BasicStroke(1.7f)); g.drawRoundRect(0,0,240,154,8,8);
            Path2D folds=new Path2D.Double(); folds.moveTo(2,151); folds.lineTo(120,65); folds.lineTo(238,151); g.draw(folds);
            double flapY=92-166*Math.max(0,Math.min(1,opening));
            Path2D flap=new Path2D.Double(); flap.moveTo(1,2); flap.lineTo(239,2); flap.lineTo(120,flapY); flap.closePath();
            g.setColor(new Color(224,197,155)); g.fill(flap); g.setColor(new Color(110,74,46)); g.draw(flap);
            if(opening<.98) {
                Graphics2D seal=(Graphics2D)g.create();
                try {
                    seal.setComposite(AlphaComposite.SrcOver.derive((float)(Math.min(1,alpha)*(1-opening))));
                    Cosmetics.Skin skin = Cosmetics.envelopeSeal();
                    seal.setColor(skin == Cosmetics.Skin.CLASSIC ? new Color(104,34,43) : skin.light); seal.fillOval(99,73,42,42);
                    seal.setColor(skin == Cosmetics.Skin.CLASSIC ? new Color(158,71,74) : skin.accent); seal.setStroke(new BasicStroke(2)); seal.drawOval(104,78,32,32);
                    seal.setColor(skin.accent); seal.setFont(new Font("Georgia",Font.BOLD,13)); centered(seal,skin.mark,120,99);
                } finally { seal.dispose(); }
            }
            g.setColor(new Color(72,48,36)); g.setFont(new Font("Georgia",Font.BOLD,14)); centered(g,"CONFIDENTIAL",120,140);
        } finally { g.dispose(); }
    }
    // Render the intricate back once at 3x resolution, then reuse the premultiplied sprite.
    private static final int SPRITE_SCALE = 3;
    private static final BufferedImage CARD_BACK_SPRITE = createCardBackSprite();
    private static BufferedImage createCardBackSprite() {
        BufferedImage image = new BufferedImage(64 * SPRITE_SCALE, 84 * SPRITE_SCALE,
                BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = image.createGraphics();
        try {
            g.translate(32 * SPRITE_SCALE, 42 * SPRITE_SCALE);
            g.scale(SPRITE_SCALE, SPRITE_SCALE);
            paintCardBack(g, 0, 0, 1, 0);
        } finally { g.dispose(); }
        return image;
    }
    static void cardBack(Graphics2D graphics,double x,double y,double scale,double angle) {
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            g.translate(x, y); g.rotate(angle); g.scale(scale, scale);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            if (Cosmetics.customBack()) Cosmetics.paintBack(g, -25, -35, 50, 70);
            else g.drawImage(CARD_BACK_SPRITE, -32, -42, 64, 84, null);
        } finally { g.dispose(); }
    }
    private static void paintCardBack(Graphics2D graphics,double x,double y,double scale,double angle) {
        Graphics2D g=(Graphics2D)graphics.create();
        try {
            quality(g); g.translate(x,y); g.rotate(angle); g.scale(scale,scale);
            g.setColor(new Color(0,0,0,100)); g.fillRoundRect(-23,-32,50,70,7,7);
            g.setPaint(new GradientPaint(0,-35,new Color(115,49,65),0,35,new Color(39,23,34)));
            g.fillRoundRect(-25,-35,50,70,7,7); g.setColor(GOLD); g.setStroke(new BasicStroke(1.4f));
            g.drawRoundRect(-25,-35,50,70,7,7); g.drawRoundRect(-21,-31,42,62,5,5); g.drawOval(-14,-14,28,28);
            g.setFont(new Font("Georgia",Font.BOLD,14)); centered(g,"DM",0,5);
        } finally { g.dispose(); }
    }
}
