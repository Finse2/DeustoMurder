package ui.match.inGameScreen;

import model.Card;
import ui.match.RefutationDialog;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Objects;
import java.util.function.Supplier;

/** A presentation-only evidence transfer. Null evidence means a public, face-down card. */
final class EvidenceFlightOverlay extends JComponent {
    private static final long FLIGHT_MS = 850, FLIP_MS = 550, HOLD_MS = 1800, FADE_MS = 250;
    private static final Color GOLD = new Color(211, 176, 115);
    private final JLayeredPane layer;
    private final Supplier<Point> source, target;
    private final Card privateCard;
    private final Runnable completed;
    private final Timer timer;
    private long started;
    private boolean ended;

    EvidenceFlightOverlay(JLayeredPane layer, Supplier<Point> source, Supplier<Point> target,
                          Card privateCard, Runnable completed) {
        this.layer = Objects.requireNonNull(layer);
        this.source = Objects.requireNonNull(source);
        this.target = Objects.requireNonNull(target);
        this.privateCard = privateCard;
        this.completed = completed;
        setOpaque(false);
        setFocusable(false);
        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
    }

    void start() {
        setBounds(0, 0, layer.getWidth(), layer.getHeight());
        // Above board/curtain, below cinematic and toast layers.
        layer.add(this, Integer.valueOf(150), 0);
        started = System.nanoTime();
        timer.start();
        repaint();
    }

    private double elapsed() { return (System.nanoTime() - started) / 1_000_000.0; }
    private long duration() { return privateCard == null ? FLIGHT_MS + FADE_MS
            : FLIGHT_MS + FLIP_MS + HOLD_MS + FADE_MS; }

    private void tick() {
        if (ended) return;
        if (elapsed() >= duration()) { finish(true); return; }
        if (getWidth() != layer.getWidth() || getHeight() != layer.getHeight()) {
            setBounds(0, 0, layer.getWidth(), layer.getHeight());
        }
        repaint();
    }

    void cancel() { finish(false); }

    private void finish(boolean notify) {
        if (ended) return;
        ended = true;
        timer.stop();
        layer.remove(this);
        layer.revalidate();
        layer.repaint();
        if (notify && completed != null) completed.run();
    }

    // Do not steal board clicks, mouse movement, or keyboard focus.
    @Override public boolean contains(int x, int y) { return false; }

    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
    private static double smooth(double t) { return t*t*(3-2*t); }
    private static double mix(double a, double b, double t) { return a+(b-a)*t; }

    private Point2D anchor(Supplier<Point> supplier, boolean outgoing, int w, int h) {
        Point p = supplier.get();
        double padX = Math.min(40, w/2.0), padY = Math.min(50, h/2.0);
        return new Point2D.Double(clamp(p == null ? w*(outgoing ? .16 : .84) : p.x, padX, w-padX),
                clamp(p == null ? h*.66 : p.y, padY, h-padY));
    }

    @Override protected void paintComponent(Graphics graphics) {
        int w = getWidth(), h = getHeight();
        if (ended || w < 40 || h < 40) return;
        double time = Math.max(0, elapsed());
        Point2D a = anchor(source, true, w, h), b = anchor(target, false, w, h);
        double p = clamp(time/FLIGHT_MS, 0, 1);
        double q = clamp((time-FLIGHT_MS)/FLIP_MS, 0, 1);
        double flightSize = Math.min(90, Math.min(w*.23, h*.29));
        double largeSize = Math.min(245, Math.min(w*.50, h*.68));
        double arc = Math.min(h*.26, Math.max(28, a.distance(b)*.23));
        double x = mix(a.getX(), b.getX(), p);
        double y = clamp(mix(a.getY(), b.getY(), p)-4*arc*p*(1-p), 28, h-28);
        double size = flightSize*(.62 + .38*Math.sin(Math.PI*p));
        double rotation = (1-p)*-.52 + Math.sin(Math.PI*p)*.42;
        double flip = 1;
        boolean face = false;
        float opacity = (float)clamp((duration()-time)/FADE_MS, 0, 1);
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (time >= FLIGHT_MS) {
                rotation = 0;
                size = flightSize*.62;
                if (privateCard != null) {
                    double t = smooth(q);
                    x = mix(b.getX(), w/2.0, t); y = mix(b.getY(), h*.49, t);
                    size = mix(size, largeSize, t);
                    flip = Math.max(.035, Math.abs(Math.cos(Math.PI*q)));
                    face = q >= .5;
                    g.setComposite(AlphaComposite.SrcOver.derive((float)(.45*t*opacity)));
                    g.setColor(Color.BLACK); g.fillRect(0,0,w,h);
                    g.setComposite(AlphaComposite.SrcOver.derive(opacity));
                    if (q > .75) {
                        g.setFont(new Font("Georgia", Font.BOLD, 13)); g.setColor(GOLD);
                        centered(g,"PRIVATE EVIDENCE", w/2.0, Math.max(17, y-size*.7-12), w-20);
                    }
                } else {
                    size *= 1 + .2*Math.sin(Math.PI*clamp((time-FLIGHT_MS)/FADE_MS,0,1));
                }
            } else {
                // A short, faint arc trail behind the travelling card.
                g.setColor(new Color(211,176,115,75));
                g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D trail = new Path2D.Double();
                double from = Math.max(0,p-.22);
                for (int i=0;i<=12;i++) {
                    double u=mix(from,p,i/12.0), tx=mix(a.getX(),b.getX(),u);
                    double ty=clamp(mix(a.getY(),b.getY(),u)-4*arc*u*(1-u),28,h-28);
                    if (i==0) trail.moveTo(tx,ty); else trail.lineTo(tx,ty);
                }
                g.draw(trail);
            }
            g.setComposite(AlphaComposite.SrcOver.derive(opacity));
            g.translate(x,y); g.rotate(rotation); g.scale(size/100.0*flip,size/100.0);
            paintCard(g,face);
        } finally { g.dispose(); }
    }

    private void paintCard(Graphics2D g, boolean face) {
        Shape border = new RoundRectangle2D.Double(-50,-70,100,140,9,9);
        g.setColor(new Color(0,0,0,100)); g.fill(new RoundRectangle2D.Double(-46,-65,100,140,9,9));
        g.setPaint(new GradientPaint(0,-70,face?new Color(236,221,189):new Color(102,45,61),
                0,70,face?new Color(197,171,131):new Color(38,23,34)));
        g.fill(border); g.setStroke(new BasicStroke(1.6f)); g.setColor(GOLD); g.draw(border);
        g.setStroke(new BasicStroke(.9f)); g.draw(new RoundRectangle2D.Double(-44,-64,88,128,6,6));
        if (!face) {
            g.setColor(GOLD); g.setFont(new Font("Georgia",Font.BOLD,32)); centered(g,"DM",0,9,80);
            g.setFont(new Font("Georgia",Font.BOLD,8)); centered(g,"CONFIDENTIAL",0,38,80);
            return;
        }
        // The face is reached only for a locally authorized private card.
        g.setColor(new Color(53,34,32)); g.setFont(new Font("SansSerif",Font.BOLD,9));
        centered(g,privateCard.getCardType().toUpperCase(java.util.Locale.ROOT),0,-49,84);
        BufferedImage image = privateCard.getMainBackgroundImage();
        if (image == null) image = privateCard.getFrontCircleImage();
        if (image != null) {
            double s = Math.min(80.0/image.getWidth(), 77.0/image.getHeight());
            int iw = Math.max(1,(int)Math.round(image.getWidth()*s)), ih = Math.max(1,(int)Math.round(image.getHeight()*s));
            g.drawImage(image,-iw/2,-5-ih/2,iw,ih,null);
        } else {
            g.setFont(new Font("Georgia",Font.BOLD,28)); centered(g,"?",0,8,80);
        }
        g.setColor(new Color(53,34,32)); g.setFont(new Font("Georgia",Font.BOLD,10));
        centered(g,RefutationDialog.nameOf(privateCard),0,49,84);
    }

    private static void centered(Graphics2D g,String text,double x,double baseline,int maxWidth) {
        Font font = g.getFont();
        while (g.getFontMetrics().stringWidth(text)>maxWidth && font.getSize2D()>5f) {
            font=font.deriveFont(font.getSize2D()-.5f); g.setFont(font);
        }
        FontMetrics fm=g.getFontMetrics();
        Shape previous=g.getClip(); g.clip(new Rectangle2D.Double(x-maxWidth/2.0,baseline-fm.getAscent()-1,maxWidth,fm.getHeight()+2));
        g.drawString(text,(float)(x-fm.stringWidth(text)/2.0),(float)baseline); g.setClip(previous);
    }
}
