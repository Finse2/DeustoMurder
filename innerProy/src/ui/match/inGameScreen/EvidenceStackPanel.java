// En esta clase ha colaborado ChatGPT.
package ui.match.inGameScreen;

import model.Card;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * An animated stack of public evidence, shared by live matches and the handbook.
 * Each card travels from the physical stack to a responsive layout and turns
 * over during the journey. Only the supplied public cards are ever rendered.
 *
 * All instance methods are intended for the Swing event dispatch thread.
 */
public final class EvidenceStackPanel extends JComponent {
    private static final long serialVersionUID = 1L;
    private static final Color GOLD = new Color(211, 176, 115);
    private static final Color CREAM = new Color(246, 224, 184);
    private static final double RATIO = 1.4;
    private static final double TRAVEL_MS = 540;
    private static final double STAGGER_MS = 45;
    private static final double MAX_STAGGER_MS = 300;

    /** A cached front image, independent of the source of the public evidence. */
    public record Face(String name, BufferedImage image) {
        public Face {
            Objects.requireNonNull(name);
            Objects.requireNonNull(image);
        }
    }

    private record Pose(double x, double y, double width, double angle) {
        Shape shape() {
            Rectangle2D rectangle = new Rectangle2D.Double(
                    x - width / 2, y - width * RATIO / 2, width, width * RATIO);
            return AffineTransform.getRotateInstance(angle, x, y)
                    .createTransformedShape(rectangle);
        }
    }

    private final List<Face> faces;
    private final boolean motion;
    private final boolean overlay;
    private final Supplier<Rectangle> anchor;
    private final Runnable onCollapsed;
    private final Timer timer;
    private boolean expanded;
    private boolean animating;
    private boolean disposed;
    private double progress;
    private double initialProgress;
    private long started;
    private long duration;
    private int focusedCard = -1;
    private int detailCard = -1;
    private int cachedWidth = -1, cachedHeight = -1, cachedOriginY;
    private List<Pose> cachedDestinations = List.of();

    /** Convert the existing public-clue list; no private hand or solution is accepted here. */
    public static List<Face> publicFaces(List<Card> publicClues) {
        return List.copyOf(publicClues).stream()
                .map(card -> new Face(EvidenceCardRenderer.name(card),
                        EvidenceCardRenderer.createFront(card)))
                .toList();
    }

    /** Build illustrative evidence without accessing a running match. */
    public static Face sample(String category, String name, BufferedImage artwork) {
        var kind = EvidenceCardRenderer.Kind.valueOf(category);
        return new Face(name, EvidenceCardRenderer.createFront(kind, name, artwork));
    }

    /** Standalone handbook illustration with its own clickable stack. */
    public EvidenceStackPanel(List<Face> faces, boolean motion) {
        this(faces, motion, false, null, null);
    }

    /** Match overlay. Anchor coordinates are relative to this component. */
    EvidenceStackPanel(List<Face> faces, boolean motion, boolean overlay,
                       Supplier<Rectangle> anchor, Runnable onCollapsed) {
        this.faces = List.copyOf(faces);
        this.motion = motion;
        this.overlay = overlay;
        this.anchor = anchor;
        this.onCollapsed = onCollapsed;
        setOpaque(false);
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("Click the stack to unfold public evidence");
        // JComponent has no default accessible context; use a concrete accessible context.
        getAccessibleContext().setAccessibleName("Public evidence stack");
        getAccessibleContext().setAccessibleDescription(
                faces.size() + " public cards. Enter unfolds or inspects; Escape closes.");
        timer = TableAnimationTiming.timer(e -> updateAnimation());
        timer.setCoalesce(true);
        installInput();
    }

    @Override public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) accessibleContext = new AccessibleJComponent() {
            private static final long serialVersionUID = 1L;
            @Override public javax.accessibility.AccessibleRole getAccessibleRole() {
                return javax.accessibility.AccessibleRole.PANEL;
            }
        };
        return accessibleContext;
    }

    private void installInput() {
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e) || disposed) return;
                requestFocusInWindow();
                handlePoint(e.getPoint());
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                if (!animating && expanded && detailCard < 0) {
                    int hit = hitCard(e.getPoint());
                    if (focusedCard != hit) {
                        focusedCard = hit;
                        repaint();
                    }
                }
            }
        });
        bind("ENTER", "activate", this::activateFocused);
        bind("SPACE", "toggle", this::toggle);
        bind("ESCAPE", "close", this::closeOrReturn);
        bind("LEFT", "previous", () -> moveFocus(-1));
        bind("RIGHT", "next", () -> moveFocus(1));
        bind("UP", "previousRow", () -> moveFocus(-1));
        bind("DOWN", "nextRow", () -> moveFocus(1));
    }

    private void bind(String key, String name, Runnable operation) {
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), name);
        getActionMap().put(name, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                if (!disposed) operation.run();
            }
        });
    }

    private void moveFocus(int direction) {
        if (!expanded || animating || faces.isEmpty()) return;
        if (detailCard >= 0) {
            detailCard = Math.floorMod(detailCard + direction, faces.size());
        } else {
            focusedCard = focusedCard < 0 ? (direction < 0 ? faces.size()-1 : 0)
                    : Math.floorMod(focusedCard + direction, faces.size());
        }
        repaint();
    }

    private void activateFocused() {
        if (!expanded || animating) {
            toggle();
        } else if (detailCard >= 0) {
            detailCard = -1;
            repaint();
        } else if (focusedCard >= 0) {
            detailCard = focusedCard;
            repaint();
        } else {
            setExpanded(false);
        }
    }

    private void closeOrReturn() {
        if (detailCard >= 0) {
            detailCard = -1;
            repaint();
        } else setExpanded(false);
    }

    private void handlePoint(Point point) {
        if (!expanded || animating) {
            if (overlay || stackArea().contains(point)) toggle();
            return;
        }
        if (detailCard >= 0) {
            detailCard = -1;
            repaint();
            return;
        }
        if (stackArea().contains(point) || closeArea().contains(point)) {
            setExpanded(false);
            return;
        }
        int hit = hitCard(point);
        if (hit >= 0) {
            focusedCard = hit;
            detailCard = hit;
            repaint();
        } else if (overlay) setExpanded(false);
    }

    public boolean isExpanded() { return expanded; }

    public void toggle() { setExpanded(!expanded); }

    /**
     * Retarget from the current frame. Clicking while the cards are moving
     * reverses the movement instead of restarting it.
     */
    public void setExpanded(boolean value) {
        if (disposed || expanded == value) return;
        if (animating) sampleProgress(System.nanoTime());
        expanded = value;
        detailCard = -1;
        focusedCard = -1;
        initialProgress = progress;
        double target = expanded ? 1 : 0;
        if (!motion || !isShowing() || Math.abs(target-progress) < .001) {
            finishAnimation();
            return;
        }
        double total = TRAVEL_MS + Math.min(MAX_STAGGER_MS,
                Math.max(0, faces.size()-1) * STAGGER_MS);
        duration = Math.max(1L, (long)(total * 1_000_000 * Math.abs(target-progress)));
        started = System.nanoTime();
        animating = true;
        timer.start();
        repaint();
    }

    private boolean sampleProgress(long now) {
        if (!animating) return true;
        double elapsed = clamp((now-started)/(double)duration);
        progress = mix(initialProgress, expanded ? 1 : 0, elapsed);
        return elapsed >= 1;
    }

    private void updateAnimation() {
        if (disposed || !isShowing() || sampleProgress(System.nanoTime())) {
            finishAnimation();
        } else repaint();
    }

    private void finishAnimation() {
        animating = false;
        timer.stop();
        progress = expanded ? 1 : 0;
        repaint();
        if (!expanded && onCollapsed != null && !disposed) onCollapsed.run();
    }

    /** Stop the clock without firing the completion callback. */
    public void release() {
        disposed = true;
        timer.stop();
        animating = false;
        detailCard = -1;
    }

    @Override public void removeNotify() {
        timer.stop();
        animating = false;
        progress = expanded ? 1 : 0;
        super.removeNotify();
    }

    private Rectangle stackArea() {
        if (anchor != null) {
            Rectangle value = anchor.get();
            if (value != null && value.width > 0 && value.height > 0) return value;
        }
        int w = Math.max(1, Math.min(96, getWidth()/5));
        int h = Math.max(1, (int)Math.round(w*RATIO));
        return new Rectangle((getWidth()-w)/2,
                Math.max(0, getHeight()-h-24), w, h);
    }

    private Rectangle closeArea() {
        int w = Math.min(90, Math.max(45, getWidth()/5));
        return new Rectangle(Math.max(0,getWidth()-w-10), 8, w, 26);
    }

    /**
     * Cards spread horizontally when possible; a second row is used when
     * needed. Search all row counts for the largest non-overlapping layout.
     */
    private List<Pose> destinations() {
        int n = faces.size();
        if (n == 0) return List.of();
        Rectangle origin = stackArea();
        if (cachedWidth == getWidth() && cachedHeight == getHeight() && cachedOriginY == origin.y)
            return cachedDestinations;
        double margin = Math.min(24, Math.max(8, getWidth()*.045));
        double left = margin;
        double usableW = Math.max(1,getWidth()-2*margin);
        double top = overlay ? 58 : 42;
        double bottom = Math.max(top+1, origin.y-15);
        // Keep the entire arrangement above the stack, including at small sizes.
        double usableH = Math.max(1, bottom-top);
        double gap = Math.min(12, Math.max(3, getWidth()*.018));
        double bestWidth = 0;
        int bestCols = n;
        int bestRows = 1;
        for (int rows = 1; rows <= n; rows++) {
            int cols = (n+rows-1)/rows;
            double byWidth = (usableW-gap*(cols-1))/cols;
            double byHeight = (usableH-gap*(rows-1))/(rows*RATIO);
            double candidate = Math.min(overlay ? 205 : 145,
                    Math.min(byWidth, byHeight));
            if (candidate > bestWidth) {
                bestWidth = candidate;
                bestRows = rows;
                bestCols = cols;
            }
        }
        bestWidth = Math.max(1,bestWidth);
        double rowH = bestWidth*RATIO;
        double gridH = bestRows*rowH+(bestRows-1)*gap;
        double startY = top + Math.max(0,(usableH-gridH)/2)+rowH/2;
        List<Pose> result = new ArrayList<>(n);
        for (int i=0; i<n; i++) {
            int row = i/bestCols, col = i%bestCols;
            int inRow = Math.min(bestCols,n-row*bestCols);
            double totalW = inRow*bestWidth+(inRow-1)*gap;
            double x = left+(usableW-totalW)/2+bestWidth/2+col*(bestWidth+gap);
            result.add(new Pose(x,startY+row*(rowH+gap),bestWidth,0));
        }
        cachedWidth = getWidth(); cachedHeight = getHeight(); cachedOriginY = origin.y;
        cachedDestinations = List.copyOf(result);
        return cachedDestinations;
    }

    private int hitCard(Point point) {
        List<Pose> targets = destinations();
        for (int i=targets.size()-1; i>=0; i--) {
            if (targets.get(i).shape().contains(point)) return i;
        }
        return -1;
    }

    /** Closed-state preview used by the handbook's cached paper spread. */
    public static void paintPreview(Graphics2D graphics, int width, int height, int count) {
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            EvidenceCardRenderer.quality(g);
            paintHeading(g, width, "PUBLIC EVIDENCE", 26);
            int w = Math.max(1,Math.min(96,width/5));
            int h = Math.max(1,(int)Math.round(w*RATIO));
            Rectangle area = new Rectangle((width-w)/2,Math.max(0,height-h-24),w,h);
            paintDeck(g,area,count);
            centered(g,"CLICK THE STACK TO UNFOLD",width/2.0,Math.max(48,area.y-15),width-12,11,CREAM);
        } finally { g.dispose(); }
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            EvidenceCardRenderer.quality(g);
            if (overlay) {
                g.setColor(new Color(10, 7, 10, (int)(180*clamp(progress))));
                g.fillRect(0,0,getWidth(),getHeight());
            } else {
                g.setColor(new Color(25, 16, 18));
                g.fillRect(0,0,getWidth(),getHeight());
                g.setColor(GOLD.darker());
                g.drawRect(1,1,Math.max(0,getWidth()-3),Math.max(0,getHeight()-3));
            }
            paintHeading(g,getWidth(),"PUBLIC EVIDENCE  ·  " + faces.size(),overlay ? 32 : 26);
            Rectangle origin = stackArea();
            if (faces.isEmpty()) {
                centered(g,"No public clues in this case",getWidth()/2.0,
                        getHeight()/2.0,getWidth()-20,16,CREAM);
            } else if (progress > 0) {
                paintSpread(g,origin,destinations());
            }
            if (!overlay || progress > 0) {
                int remaining = remainingInStack();
                paintDeck(g,origin,remaining);
            }
            if (!expanded && !overlay) {
                centered(g,"CLICK THE STACK TO UNFOLD",getWidth()/2.0,
                        Math.max(48,origin.y-15),getWidth()-12,11,CREAM);
            } else if (expanded) {
                paintClose(g);
            }
            if (detailCard >= 0 && progress >= 1) paintDetail(g,faces.get(detailCard));
        } finally { g.dispose(); }
    }

    private int remainingInStack() {
        int count = faces.size();
        double stagger = Math.min(STAGGER_MS, MAX_STAGGER_MS/Math.max(1,count-1));
        double time = progress*(TRAVEL_MS+Math.max(0,count-1)*stagger);
        int remaining = 0;
        for (int i=0; i<count; i++) {
            if (time <= i*stagger) remaining++;
        }
        return remaining;
    }

    private void paintSpread(Graphics2D g, Rectangle origin, List<Pose> targets) {
        int count = faces.size();
        double stagger = Math.min(STAGGER_MS, MAX_STAGGER_MS/Math.max(1,count-1));
        double total = TRAVEL_MS+Math.max(0,count-1)*stagger;
        double time = progress*total;
        for (int i=0; i<count; i++) {
            double q = clamp((time-i*stagger)/TRAVEL_MS);
            if (q <= 0) continue;
            Pose to = targets.get(i);
            double eased = smooth(q);
            double x = mix(origin.getCenterX(),to.x,eased);
            double y = mix(origin.getCenterY(),to.y,eased)-Math.sin(Math.PI*q)*20;
            double w = mix(origin.width,to.width,eased);
            double rotation = Math.sin(Math.PI*q)*(i%2==0?-.22:.22);
            double flipProgress = clamp((q-.23)/.65);
            double flip = Math.max(.035,Math.abs(Math.cos(Math.PI*flipProgress)));
            BufferedImage image = flipProgress < .5 ? EvidenceDeckButton.cardBackImage() : faces.get(i).image();
            paintCard(g,image,x,y,w,rotation,flip,
                    !animating && focusedCard==i);
        }
    }

    private static void paintCard(Graphics2D graphics, BufferedImage image, double x,
                                  double y, double w, double rotation, double flip,
                                  boolean highlight) {
        if (w <= 0) return;
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            g.translate(x,y);
            g.rotate(rotation);
            g.scale(flip,1);
            int iw = Math.max(1,(int)Math.round(w));
            int ih = Math.max(1,(int)Math.round(w*RATIO));
            g.setColor(new Color(0,0,0,95));
            g.fillRoundRect(-iw/2+3,-ih/2+5,iw,ih,8,8);
            g.drawImage(image,-iw/2,-ih/2,iw,ih,null);
            if (highlight) {
                g.setColor(CREAM);
                g.setStroke(new BasicStroke(2));
                g.drawRoundRect(-iw/2,-ih/2,iw,ih,8,8);
            }
        } finally { g.dispose(); }
    }

    private static void paintDeck(Graphics2D g, Rectangle r, int count) {
        int visible = Math.min(3,count);
        double w = r.width*.78;
        for (int i=visible-1;i>=0;i--) {
            double offset = i*4.0;
            paintCard(g,EvidenceDeckButton.cardBackImage(),r.getCenterX()+offset,r.getCenterY()-offset,
                    w, i*.12,1,false);
        }
        if (visible == 0) {
            g.setColor(GOLD);
            g.drawRoundRect(r.x,r.y,r.width,r.height,8,8);
        }
        centered(g,count == 0 ? "—" : Integer.toString(count),r.getCenterX(),r.y+r.height+12,
                Math.max(20,r.width+30),11,CREAM);
    }

    private static void paintHeading(Graphics2D g, int width, String text, int y) {
        centered(g,text,width/2.0,y,Math.max(1,width-110),16,GOLD);
    }

    private void paintClose(Graphics2D g) {
        Rectangle r = closeArea();
        g.setColor(new Color(61,40,44));
        g.fillRoundRect(r.x,r.y,r.width,r.height,7,7);
        g.setColor(GOLD);
        g.drawRoundRect(r.x,r.y,r.width,r.height,7,7);
        centered(g,"FOLD",r.getCenterX(),r.getCenterY()+4,r.width-6,11,CREAM);
    }

    private void paintDetail(Graphics2D g, Face face) {
        g.setColor(new Color(12,8,10,225));
        g.fillRect(0,0,getWidth(),getHeight());
        double w = Math.max(1,Math.min(260,Math.min(getWidth()*.65,(getHeight()-65)/RATIO)));
        paintCard(g,face.image(),getWidth()/2.0,getHeight()/2.0,w,0,1,true);
        centered(g,"CLICK TO RETURN  /  ESC",getWidth()/2.0,getHeight()-12,
                getWidth()-10,12,CREAM);
    }

    private static void centered(Graphics2D g, String text, double x, double y,
                                 int maxWidth, float fontSize, Color color) {
        Font f = new Font("Georgia",Font.BOLD,Math.max(1,(int)fontSize));
        g.setFont(f);
        while (g.getFontMetrics().stringWidth(text)>maxWidth && f.getSize2D()>7) {
            f=f.deriveFont(f.getSize2D()-1);
            g.setFont(f);
        }
        g.setColor(color);
        g.drawString(text,(float)(x-g.getFontMetrics().stringWidth(text)/2.0),(float)y);
    }

    private static double clamp(double p) { return Math.max(0,Math.min(1,p)); }
    private static double mix(double a,double b,double p) { return a+(b-a)*p; }
    private static double smooth(double p) { return p*p*(3-2*p); }
}
