// En esta clase ha colaborado ChatGPT.
package ui.tutorial;

import model.board.BoardFactory;
import model.board.RawRoom;
import ui.SoundEffect;
import ui.match.inGameScreen.DiceRollPanel;
import ui.match.inGameScreen.EvidenceStackPanel;
import ui.settings.SettingsManager;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import static ui.tutorial.TutorialTheme.*;

/** Optional, replayable illustrations. No scoring, validation or match state. */
public final class TutorialDemoPanel extends JPanel {
    /** W stored as <code>int</code>. */
    static final int W=500,H=420;
    /** Bx stored as <code>int</code>. */
    private static final int BX=54,BY=20,CELL=17;
    /** Plate stored as <code>BufferedImage</code>. */
    private static final BufferedImage PLATE=plateTexture();
    /** Rooms stored as <code>RawRoom[]</code>. */
    private static final RawRoom[] ROOMS=BoardFactory.createRawRooms();
    /** Card names stored as <code>String[]</code>. */
    private static final String[] CARD_NAMES={"David","Teclado","CRAI"};
    /** Note names stored as <code>String[]</code>. */
    private static final String[] NOTE_NAMES={"David","Teclado","CRAI","Luka","Cable","Decanato"};
    /** Path stored as <code>int[][]</code>. */
    private static final int[][] PATH={{7,5},{7,4},{7,3},{7,2},{3,2}};
    /** Renderer stored as <code>TutorialBookRenderer</code>. */
    private final TutorialBookRenderer renderer;
    /** Motion stored as <code>boolean</code>. */
    private final boolean motion,sound;
    /** Clock stored as <code>Timer</code>. */
    private final Timer clock=TutorialBookPanel.animationTimer(this::tick);
    /** Chapter stored as <code>int</code>. */
    private int chapter=-1,selected=-1,mask,hover=-1,keyboard;
    /** Progress stored as <code>double</code>. */
    private double progress;
    /** Started stored as <code>long</code>. */
    private long started;
    /** Running stored as <code>boolean</code>. */
    private boolean running;
    /** Dice stored as <code>DiceRollPanel</code>. */
    private DiceRollPanel dice;
    private EvidenceStackPanel evidenceStack;

    /**
     * Creates a new <code>TutorialDemoPanel</code>.
     *
     * @param renderer renderer (<code>TutorialBookRenderer</code>)
     * @param motion motion (<code>boolean</code>)
     * @param sound sound (<code>boolean</code>)
     */
    TutorialDemoPanel(TutorialBookRenderer renderer,boolean motion,boolean sound) {
        this.renderer=renderer;this.motion=motion;this.sound=sound;
        setLayout(null);setOpaque(true);setBackground(NIGHT);setFocusable(true);
        MouseAdapter mouse=new MouseAdapter(){
            @Override public void mouseMoved(MouseEvent e){int next=hit(logical(e));if(next!=hover){hover=next;setCursor(Cursor.getPredefinedCursor(hover>=0?Cursor.HAND_CURSOR:Cursor.DEFAULT_CURSOR));repaint();}}
            @Override public void mouseExited(MouseEvent e){hover=-1;repaint();}
            @Override public void mousePressed(MouseEvent e){if(SwingUtilities.isLeftMouseButton(e)){int target=hit(logical(e));if(target>=0){requestFocusInWindow();keyboard=target;activate(target);}}}
        };addMouseListener(mouse);addMouseMotionListener(mouse);
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("UP"),"previousDetail");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("DOWN"),"nextDetail");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"),"inspect");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("SPACE"),"inspect");
        getActionMap().put("previousDetail",new AbstractAction(){public void actionPerformed(ActionEvent e){keyboard=Math.floorMod(keyboard-1,hotspotCount());repaint();}});
        getActionMap().put("nextDetail",new AbstractAction(){public void actionPerformed(ActionEvent e){keyboard=(keyboard+1)%hotspotCount();repaint();}});
        getActionMap().put("inspect",new AbstractAction(){public void actionPerformed(ActionEvent e){activate(keyboard);}});
        addFocusListener(new FocusAdapter(){public void focusGained(FocusEvent e){repaint();}public void focusLost(FocusEvent e){repaint();}});
    }
    /**
     * Shows the chapter.
     *
     * @param value value (<code>int</code>)
     */
    void showChapter(int value) {
        if (chapter != value) {
            deactivate();
            chapter = value;
            keyboard = 0;
            getAccessibleContext().setAccessibleName(TutorialPage.ALL.get(value).plate());
            getAccessibleContext().setAccessibleDescription(TutorialPage.ALL.get(value).hint());
            setToolTipText(TutorialPage.ALL.get(value).hint());
            if (chapter == 1) openEvidenceDemonstration();
        }
        setVisible(true);
        revalidate();
        repaint();
    }

    /** Same stack and same fold/unfold animation as the live game, with sample cards. */
    private void openEvidenceDemonstration() {
        evidenceStack = new EvidenceStackPanel(java.util.List.of(
                EvidenceStackPanel.sample("SUSPECT", CARD_NAMES[0], renderer.artwork(CARD_NAMES[0])),
                EvidenceStackPanel.sample("WEAPON", CARD_NAMES[1], renderer.artwork(CARD_NAMES[1])),
                EvidenceStackPanel.sample("LOCATION", CARD_NAMES[2], renderer.artwork(CARD_NAMES[2]))
        ), motion);
        add(evidenceStack);
        doLayout();
    }

    private void stopEvidenceDemonstration() {
        if (evidenceStack != null) {
            evidenceStack.release();
            remove(evidenceStack);
            evidenceStack = null;
        }
    }
    /**
     * Performs the deactivate operation.
     */
    void deactivate(){clock.stop();running=false;stopDice();stopEvidenceDemonstration();chapter=-1;selected=hover=-1;mask=0;progress=0;setVisible(false);}
    /**
     * Stops the dice.
     */
    private void stopDice(){if(dice!=null){DiceRollPanel old=dice;dice=null;old.setOnRollComplete(null);remove(old);revalidate();}}
    /**
     * Removes the notify.
     */
    @Override public void removeNotify(){deactivate();super.removeNotify();}
    /**
     * Returns the result of the logical operation.
     *
     * @param e event supplied by the caller
     * @return the resulting <code>Point2D</code> value
     */
    private Point2D logical(MouseEvent e){return new Point2D.Double(e.getX()*W/(double)Math.max(1,getWidth()),e.getY()*H/(double)Math.max(1,getHeight()));}
    /**
     * Returns the result of the hotspot count operation.
     *
     * @return the resulting <code>int</code> value
     */
    private int hotspotCount(){return switch(chapter){case 1->1;case 2->ROOMS.length;case 6,7,9->2;case 8->6;default->1;};}
    /**
     * Returns the result of the hit operation.
     *
     * @param p p (<code>Point2D</code>)
     * @return the resulting <code>int</code> value
     */
    private int hit(Point2D p){double x=p.getX(),y=p.getY();if(chapter<0||running||dice!=null)return -1;
        if(chapter==1)return -1; // The shared Swing stack handles this chapter.
        if(chapter==2||chapter==6){for(int i=0;i<ROOMS.length;i++){int[] a=ROOMS[i].area();if(new Rectangle(BX+a[0]*CELL,BY+a[1]*CELL,a[2]*CELL,a[3]*CELL).contains(p)||entranceHit(ROOMS[i],p)){if(chapter==2)return i;return switch(i){case 0,9->0;case 2,7->1;default->-1;};}}return -1;}
        if(chapter==7){
            for(int i=0;i<2;i++) if(new Rectangle(35+i*148,64,134,195).contains(p)) return i;
            return -1;
        }
        if(chapter==8){int i=(int)((y-52)/48);return y>=52&&y<340&&x>=55&&x<=445?i:-1;}
        if(chapter==9){for(int i=0;i<2;i++)if(new Rectangle(63+i*226,85,148,220).contains(p))return i;return -1;}
        return x>=20&&x<=480&&y>=20&&y<=365?0:-1;
    }
    /**
     * Returns the result of the entrance hit operation.
     *
     * @param room room (<code>RawRoom</code>)
     * @param p p (<code>Point2D</code>)
     * @return the result of the check
     */
    private static boolean entranceHit(RawRoom room,Point2D p){for(Point[] entrance:room.entrance())for(Point cell:entrance)if(new Rectangle(BX+cell.x*CELL,BY+cell.y*CELL,CELL,CELL).contains(p))return true;return false;}
    /**
     * Performs the activate operation.
     *
     * @param target target (<code>int</code>)
     */
    void activate(int target){if(chapter<0||target<0||target>=hotspotCount()||running||dice!=null)return;if(chapter==1 && evidenceStack!=null){
        evidenceStack.toggle();
        evidenceStack.requestFocusInWindow();
        return;
    }
        selected=target;if(chapter==8)mask^=1<<target;
        if(sound&&!SettingsManager.getInstance().isMuted())SoundEffect.playClick();
        if(chapter==4&&motion&&isShowing()){startDice();return;}
        started=System.nanoTime();progress=motion&&isShowing()?0:1;running=progress<1;if(running)clock.start();repaint();
    }
    /**
     * Starts the dice.
     */
    private void startDice(){DiceRollPanel roll=new DiceRollPanel();dice=roll;progress=0;add(roll);doLayout();roll.setOnRollComplete((a,b)->{if(dice!=roll)return;stopDice();progress=1;repaint();});roll.playServerRoll(3,4);repaint();}
    /**
     * Performs the do layout operation.
     */
    @Override public void doLayout(){
        if(dice!=null)dice.setBounds(getWidth()*28/W,getHeight()*44/H,getWidth()*444/W,getHeight()*292/H);
        if(evidenceStack!=null)evidenceStack.setBounds(0,0,getWidth(),getHeight());
    }
    /**
     * Performs the tick operation.
     */
    private void tick(){if(!running||!isShowing()){clock.stop();running=false;return;}double duration=switch(chapter){case 3->3.6;case 5,6->1.9;case 7->1.3;default->.65;};progress=Math.min(1,(System.nanoTime()-started)/1e9/duration);if(progress>=1){running=false;clock.stop();}repaint();}
    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override protected void paintComponent(Graphics graphics){if(chapter<0)return;Graphics2D g=(Graphics2D)graphics.create();quality(g);g.scale(getWidth()/(double)W,getHeight()/(double)H);paintScene(g,renderer,chapter,selected,mask,progress,hover>=0?hover:hasFocus()?keyboard:-1,dice!=null);g.dispose();}

    /**
     * Builds the map.
     *
     * @param r r (<code>TutorialBookRenderer</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    static BufferedImage buildMap(TutorialBookRenderer r){BufferedImage img=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);Graphics2D g=img.createGraphics();quality(g);
        g.setColor(new Color(48,34,25));g.fillRect(BX-4,BY-4,23*CELL+8,22*CELL+8);
        g.setColor(new Color(167,142,99));g.fillRect(BX,BY,23*CELL,22*CELL);
        g.setColor(new Color(101,77,51,110));for(int x=0;x<=23;x++)g.drawLine(BX+x*CELL,BY,BX+x*CELL,BY+22*CELL);for(int y=0;y<=22;y++)g.drawLine(BX,BY+y*CELL,BX+23*CELL,BY+y*CELL);
        for(RawRoom room:ROOMS){int[] a=room.area();int x=BX+a[0]*CELL,y=BY+a[1]*CELL,w=a[2]*CELL,h=a[3]*CELL;g.setColor(new Color(74,49,38));g.fillRect(x,y,w,h);BufferedImage art=r.artwork(room.name());if(art!=null){g.drawImage(art,x+2,y+2,w-4,h-4,null);g.setColor(new Color(24,16,13,105));g.fillRect(x,y,w,h);}for(Point q:room.ignoredPoints()){g.setColor(new Color(167,142,99));g.fillRect(BX+q.x*CELL,BY+q.y*CELL,CELL,CELL);g.setColor(new Color(101,77,51,110));g.drawRect(BX+q.x*CELL,BY+q.y*CELL,CELL,CELL);}g.setColor(GOLD.darker());g.drawRect(x,y,w,h);String name=room.name().startsWith("Sala de Acus")?"ACUSACIÓN":room.name();Font f=SERIF.deriveFont(Font.BOLD,12f);while(g.getFontMetrics(f).stringWidth(name)>w-6&&f.getSize2D()>8)f=f.deriveFont(f.getSize2D()-1);center(g,name,f,CREAM,x+w/2,y+h/2+4);for(Point[] en:room.entrance())for(Point p:en){g.setColor(new Color(185,110,66));g.fillRect(BX+p.x*CELL+4,BY+p.y*CELL+4,CELL-8,CELL-8);}}
        g.dispose();return img;}
    /**
     * Paints the scene.
     *
     * @param g graphics context used for rendering
     * @param r r (<code>TutorialBookRenderer</code>)
     * @param ch ch (<code>int</code>)
     * @param selected selected (<code>int</code>)
     * @param mask mask (<code>int</code>)
     * @param p p (<code>double</code>)
     * @param hover hover (<code>int</code>)
     * @param rolling rolling (<code>boolean</code>)
     */
    static void paintScene(Graphics2D g,TutorialBookRenderer r,int ch,int selected,int mask,double p,int hover,boolean rolling){quality(g);g.drawImage(PLATE,0,0,null);g.setColor(new Color(114,83,48));g.drawRect(1,1,W-3,H-3);g.setColor(new Color(178,140,83,115));g.drawRect(7,7,W-15,H-15);
        double t=p*p*(3-2*p);String caption="";
        switch(ch){
            case 0->{if(selected<0||p<.15){envelope(g,88,87,324,213,hover>=0);caption="One sealed solution. Three unknown cards.";}else{double reveal=Math.max(0,(t-.15)/.85);for(int i=0;i<3;i++)card(g,r,CARD_NAMES[i],i,35+i*148,67+(int)(25*(1-reveal)),134,212,reveal, false);caption="Illustration only: suspect · weapon · location.";}}
            case 1->{
                EvidenceStackPanel.paintPreview(g,W,H,3);
                caption="Public clues are known to all detectives.";
            }
            case 2->{g.drawImage(r.map(),0,0,null);int i=hover>=0?hover:selected;if(i>=0&&i<ROOMS.length){RawRoom room=ROOMS[i];int[] a=room.area();g.setColor(new Color(235,188,100,65));g.fillRect(BX+a[0]*CELL,BY+a[1]*CELL,a[2]*CELL,a[3]*CELL);g.setColor(CREAM);g.setStroke(new BasicStroke(2));g.drawRect(BX+a[0]*CELL,BY+a[1]*CELL,a[2]*CELL,a[3]*CELL);for(Point[] en:room.entrance())for(Point q:en){g.setColor(GOLD);g.drawOval(BX+q.x*CELL+2,BY+q.y*CELL+2,CELL-4,CELL-4);}caption=room.name()+" · marked doorways";}else caption="Copper squares identify the entrances.";}
            case 3->{String[] names={"ROLL OR USE PASSAGE","MOVE IF ROLLED","SUGGEST IF ELIGIBLE","END TURN"};String[] nums={"I","II","III","IV"};for(int i=0;i<4;i++){int y=52+i*79;boolean active=selected>=0&&p*4>=i;g.setColor(active?GOLD:new Color(108,83,58));g.setStroke(new BasicStroke(2));if(i<3)g.drawLine(87,y+42,87,y+78);g.drawOval(65,y,44,44);center(g,nums[i],SERIF.deriveFont(Font.BOLD,17f),active?CREAM:GOLD,87,y+28);text(g,names[i],SERIF.deriveFont(Font.BOLD,18f),active?CREAM:GOLD,130,y+27);}caption="An eligible suggestion is optional.";}
            case 4->{if(!rolling){die(g,132,108,100,selected<0?1:3,-.13);die(g,270,115,100,selected<0?1:4,.13);center(g,selected<0?"Two six-sided dice":"3 + 4 = 7 moves",SERIF.deriveFont(Font.BOLD,27f),CREAM,250,302);}caption=rolling?"Illustrative roll in motion…":"Example result, never a real match roll.";}
            case 5->{g.drawImage(r.map(),0,0,null);g.setColor(new Color(246,195,84,120));for(int[] q:PATH)g.fillRect(BX+q[0]*CELL,BY+q[1]*CELL,CELL,CELL);g.setColor(CREAM);g.setStroke(new BasicStroke(2,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));for(int i=1;i<PATH.length;i++)g.drawLine(px(PATH[i-1][0]),py(PATH[i-1][1]),px(PATH[i][0]),py(PATH[i][1]));double n=t*(PATH.length-1);int i=Math.min(PATH.length-2,(int)n);double f=n-i;piece(g,px(PATH[i][0])+(px(PATH[i+1][0])-px(PATH[i][0]))*f,py(PATH[i][1])+(py(PATH[i+1][1])-py(PATH[i][1]))*f);caption=p>=1?"CRAI entered through its doorway.":"Illustration: four steps into CRAI.";}
            case 6->{g.drawImage(r.map(),0,0,null);int pair=selected>=0?selected:0;int[][] ends=pair==0?new int[][]{{3,2},{20,19}}:new int[][]{{19,2},{3,19}};double x=px(ends[0][0]),y=py(ends[0][1]),xx=px(ends[1][0]),yy=py(ends[1][1]);g.setColor(new Color(247,207,129));g.setStroke(new BasicStroke(2.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND,10,new float[]{5,6},0));g.draw(new QuadCurve2D.Double(x,y,250,190,xx,yy));double a=1-t;piece(g,a*a*x+2*a*t*250+t*t*xx,a*a*y+2*a*t*190+t*t*yy);caption=pair==0?"CRAI ↔ Decanato":"Cafeteria ↔ Maquinas";}
            case 7->{
                center(g,"RIVAL'S SUGGESTION: DAVID / TECLADO / CRAI",MONO.deriveFont(11f),GOLD,250,27);
                center(g,"Your hand contains two matching cards",SERIF.deriveFont(Font.ITALIC,15f),CREAM,250,50);
                for(int i=0;i<3;i++){
                    boolean chosen=i==selected;
                    card(g,r,CARD_NAMES[i],i,35+i*148,64,134,195,1,i<2&&(hover==i||chosen));
                    if(i==2){g.setColor(new Color(10,8,7,160));g.fillRoundRect(35+i*148,64,134,195,7,7);}
                    center(g,i==2?"NOT IN YOUR HAND":chosen?"SELECTED":"MATCHING",MONO.deriveFont(10f),i==2?GOLD:CREAM,102+i*148,278);
                }
                if(selected<0){envelope(g,143,295,214,78,false);caption="Select one of your matching cards.";}
                else{
                    double lift=Math.min(1,t*2), send=Math.max(0,(t-.45)/.55);
                    if(p<.65){
                        envelope(g,143,295,214,78,true);
                        int fromX=35+selected*148+67;
                        int x=(int)Math.round(fromX+(250-fromX)*lift);
                        int y=(int)Math.round(150+(334-150)*lift);
                        int w=(int)Math.round(74*(1-.45*send)),h=(int)Math.round(100*(1-.45*send));
                        card(g,r,CARD_NAMES[selected],selected,x-w/2,y-h/2,w,h,1,false);
                    }else{
                        g.setComposite(AlphaComposite.SrcOver.derive((float)Math.min(1,(p-.65)/.35)));
                        g.setColor(new Color(212,184,129));g.fillRoundRect(57,295,386,78,6,6);
                        center(g,"PRIVATE REPLY: "+CARD_NAMES[selected].toUpperCase(java.util.Locale.ROOT),SERIF.deriveFont(Font.BOLD,19f),INK,250,324);
                        center(g,"The other matching card stays secret.",SERIF.deriveFont(14f),INK,250,350);
                        g.setComposite(AlphaComposite.SrcOver);
                    }
                    caption=p<1?"Sealing one card for the investigator…":"One card revealed. Try the other to replay.";
                }
            }
            case 8->{g.setColor(new Color(216,189,140));g.fillRect(46,27,408,332);g.setColor(FADED);g.drawRect(52,33,396,320);for(int i=0;i<6;i++){int y=52+i*48;g.setColor(new Color(104,75,45,95));g.drawLine(62,y+41,438,y+41);g.setColor(hover==i?WINE:INK);g.drawRect(72,y+12,21,21);text(g,NOTE_NAMES[i],SERIF.deriveFont(23f),INK,113,y+31);if((mask&(1<<i))!=0){double v=selected==i?t:1;g.setColor(WINE);g.setStroke(new BasicStroke(2.6f));g.drawLine(74,y+22,81,y+30);g.drawLine(81,y+30,91,y+14);g.drawLine(109,y+24,109+(int)(170*v),y+24);}}caption="Illustrative notes only. Mark any line freely.";}
            case 9->{
                center(g,"THE VERDICT OF THE ARCHIVE",MONO.deriveFont(13f),GOLD,250,42);
                for(int i=0;i<2;i++){int x=137+i*226;boolean active=selected==i;double radius=active?60+15*(1-t):60;
                    Graphics2D seal=(Graphics2D)g.create();seal.rotate(active?-.14*(1-t):i==0?-.065:.065,x,163);
                    waxSeal(seal,x,163,radius,i==0?new Color(77,83,51):new Color(108,33,34),i==0?"SOLVED":"FAILED",active||hover==i);seal.dispose();
                    center(g,i==0?"Correct theory":"Wrong theory",SERIF.deriveFont(18f),CREAM,x,263);
                    center(g,i==0?"The case is closed":"The detective is eliminated",SERIF.deriveFont(Font.ITALIC,13f),GOLD,x,286);
                }
                g.setColor(new Color(171,129,75,90));g.drawLine(65,314,435,314);
                center(g,"There is no second accusation.",SERIF.deriveFont(Font.ITALIC,19f),CREAM,250,350);
                caption=selected==0?"Correct accusation: victory.":selected==1?"Wrong accusation: eliminated.":"Two possible verdicts. Touch either seal.";
            }
        }
        g.setColor(new Color(20,14,13,235));g.fillRect(8,395,W-16,17);Font f=SERIF.deriveFont(Font.ITALIC,13f);while(g.getFontMetrics(f).stringWidth(caption)>W-24&&f.getSize2D()>10)f=f.deriveFont(f.getSize2D()-1);center(g,caption,f,CREAM,250,407);
        if(hover>=0){g.setColor(new Color(228,184,110,130));g.setStroke(new BasicStroke(1.4f));g.drawRect(9,9,W-19,H-19);}
    }
    /**
     * Returns the result of the plate texture operation.
     *
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage plateTexture(){
        BufferedImage image=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
        java.util.Random random=new java.util.Random(513);int[] pixels=new int[W*H];
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){
            double d=Math.hypot((x-W*.43)/W,(y-H*.36)/H);
            int v=(int)(18*Math.max(0,1-d*1.6))+random.nextInt(7)-3;
            pixels[y*W+x]=((28+v)<<16)|((20+v)<<8)|(18+v);
        }
        image.setRGB(0,0,W,H,pixels,0,W);return image;
    }
    /**
     * Performs the wax seal operation.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param r r (<code>double</code>)
     * @param color color (<code>Color</code>)
     * @param label label (<code>String</code>)
     * @param hot hot (<code>boolean</code>)
     */
    private static void waxSeal(Graphics2D g,int x,int y,double r,Color color,String label,boolean hot){
        Path2D edge=new Path2D.Double();for(int i=0;i<=96;i++){double a=i*Math.PI/48,rr=r*(1+.045*Math.sin(a*13)+.022*Math.cos(a*7));double xx=x+rr*Math.cos(a),yy=y+rr*Math.sin(a);if(i==0)edge.moveTo(xx,yy);else edge.lineTo(xx,yy);}edge.closePath();
        g.translate(3,6);g.setColor(new Color(0,0,0,140));g.fill(edge);g.translate(-3,-6);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x-r*.28,y-r*.38),(float)(r*1.7),new float[]{0,.6f,1},new Color[]{color.brighter(),color,color.darker().darker()}));g.fill(edge);
        g.setColor(hot?CREAM:GOLD);g.setStroke(new BasicStroke(1.7f));g.draw(edge);
        g.draw(new Ellipse2D.Double(x-r+9,y-r+9,2*r-18,2*r-18));g.draw(new Ellipse2D.Double(x-r+15,y-r+15,2*r-30,2*r-30));
        for(int i=0;i<36;i++){double a=i*Math.PI/18;g.draw(new Line2D.Double(x+(r-9)*Math.cos(a),y+(r-9)*Math.sin(a),x+(r-15)*Math.cos(a),y+(r-15)*Math.sin(a)));}
        center(g,label,SERIF.deriveFont(Font.BOLD,19f),CREAM,x,y+6);
        g.drawLine(x-20,y+17,x+20,y+17);
    }
    /**
     * Returns the result of the px operation.
     *
     * @param x x (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    private static int px(int x){return BX+x*CELL+CELL/2;}/**
     * Returns the result of the py operation.
     *
     * @param y y (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    private static int py(int y){return BY+y*CELL+CELL/2;}
    /**
     * Performs the piece operation.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     */
    private static void piece(Graphics2D g,double x,double y){g.setColor(new Color(22,12,10,160));g.fill(new Ellipse2D.Double(x-9,y-5,20,19));g.setColor(WINE);g.fill(new Ellipse2D.Double(x-8,y-8,16,16));g.setColor(CREAM);g.setStroke(new BasicStroke(2));g.draw(new Ellipse2D.Double(x-8,y-8,16,16));}
    /**
     * Performs the envelope operation.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param hot hot (<code>boolean</code>)
     */
    private static void envelope(Graphics2D g,int x,int y,int w,int h,boolean hot){g.setColor(new Color(13,9,8,90));g.fillRect(x+5,y+7,w,h);g.setPaint(new GradientPaint(x,y,new Color(207,177,122),x+w,y+h,new Color(143,102,64)));g.fillRect(x,y,w,h);g.setColor(FADED);g.drawRect(x,y,w,h);g.drawLine(x,y,x+w/2,y+h*2/3);g.drawLine(x+w,y,x+w/2,y+h*2/3);g.drawLine(x,y+h,x+w/2,y+h/2);g.drawLine(x+w,y+h,x+w/2,y+h/2);int r=Math.min(28,h/3);g.setColor(WINE);g.fillOval(x+w/2-r,y+h*2/3-r,r*2,r*2);g.setColor(hot?CREAM:GOLD);g.drawOval(x+w/2-r+4,y+h*2/3-r+4,r*2-8,r*2-8);center(g,"D",SERIF.deriveFont(Font.BOLD,(float)r),CREAM,x+w/2,y+h*2/3+r/3);}
    /**
     * Performs the card operation.
     *
     * @param g graphics context used for rendering
     * @param r r (<code>TutorialBookRenderer</code>)
     * @param name name (<code>String</code>)
     * @param type type (<code>int</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param face face (<code>double</code>)
     * @param hot hot (<code>boolean</code>)
     */
    private static void card(Graphics2D g,TutorialBookRenderer r,String name,int type,int x,int y,int w,int h,double face,boolean hot){Graphics2D c=(Graphics2D)g.create();double width=Math.max(.035,Math.abs(Math.cos(Math.PI*face)));c.translate(x+w/2.0,y+h/2.0);c.scale(width,1);c.translate(-w/2.0,-h/2.0);c.setColor(new Color(12,9,9,110));c.fillRoundRect(4,5,w,h,7,7);c.setColor(type==0?new Color(74,29,34):type==1?new Color(86,58,33):new Color(37,54,53));c.fillRoundRect(0,0,w,h,7,7);c.setColor(hot?CREAM:GOLD);c.drawRoundRect(1,1,w-3,h-3,7,7);c.drawRect(8,8,w-17,h-17);center(c,new String[]{"SUSPECT","WEAPON","LOCATION"}[type],MONO.deriveFont(11f),CREAM,w/2,24);if(face>=.5){BufferedImage art=r.artwork(name);if(art!=null){c.drawImage(art,13,36,w-26,h-74,null);}else{c.setColor(GOLD);c.drawOval(w/2-29,h/2-39,58,58);center(c,name.substring(0,1),SERIF.deriveFont(Font.BOLD,39f),CREAM,w/2,h/2+2);}center(c,name,SERIF.deriveFont(Font.BOLD,17f),CREAM,w/2,h-17);}else{c.setColor(GOLD);c.drawOval(w/2-32,h/2-36,64,64);c.drawOval(w/2-25,h/2-29,50,50);center(c,"?",SERIF.deriveFont(Font.BOLD,35f),CREAM,w/2,h/2+8);center(c,"SEALED",MONO,CREAM,w/2,h-20);}c.dispose();}
    /**
     * Performs the die operation.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param w w (<code>int</code>)
     * @param value value (<code>int</code>)
     * @param rotation rotation (<code>double</code>)
     */
    private static void die(Graphics2D g,int x,int y,int w,int value,double rotation){Graphics2D d=(Graphics2D)g.create();d.rotate(rotation,x+w/2.0,y+w/2.0);d.setColor(new Color(10,7,6,140));d.fillRoundRect(x+8,y+12,w,w,14,14);d.setPaint(new GradientPaint(x,y,CREAM,x+w,y+w,new Color(164,125,78)));d.fillRoundRect(x,y,w,w,14,14);d.setColor(FADED);d.drawRoundRect(x,y,w,w,14,14);int[] spots=switch(value){case 3->new int[]{0,4,8};case 4->new int[]{0,2,6,8};default->new int[]{4};};d.setColor(INK);for(int i:spots)d.fillOval(x+20+i%3*25,y+20+i/3*25,11,11);d.dispose();}
}
