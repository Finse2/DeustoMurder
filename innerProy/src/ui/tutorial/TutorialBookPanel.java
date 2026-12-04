package ui.tutorial;

import ui.noir.NoirTheme;
import ui.settings.SettingsManager;
import ui.SoundEffect;
import ui.audio.AudioManager;
import java.util.prefs.Preferences;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.Objects;
import java.awt.image.BufferedImage;

public final class TutorialBookPanel extends JPanel {
    private static final long TURN_NANOS=600_000_000L;
    private static final int TARGET_FPS=Math.max(30,Math.min(240,Integer.getInteger("deusto.tutorial.renderFps",120)));
    static Timer animationTimer(Runnable tick){
        Timer timer=new Timer(Math.max(1,(int)Math.round(1000.0/TARGET_FPS)),e->tick.run());
        timer.setCoalesce(true);timer.setInitialDelay(0);return timer;
    }
    private final TutorialBookRenderer renderer;
    private final Runnable onClose;
    private final boolean motion, sound;
    private final TutorialDemoPanel demo;
    private final boolean persistent;
    private final boolean diagnostic=Boolean.getBoolean("deusto.tutorial.debugPerformance");
    private long statsStart,paintNanos,maxPaint; private int frames;
    private boolean opened, dragging, settling, closed, cinematic, closing, indexVisible;
    private double opening, openingFrom, openingTo;
    private long openingStart, openingDuration;
    private BufferedImage backdrop;
    private final JButton index=button("INDEX");
    private final JButton[] chapterButtons=new JButton[TutorialBookRenderer.PAGE_COUNT];
    private int page, destination=-1;
    private double progress, initial, target, dragStart;
    private long started, duration;
    private final Timer clock=animationTimer(this::tick);
    private final JButton toggle=button("OPEN HANDBOOK"), close=button("CLOSE  ×"), previous=button("‹  PREVIOUS"), next=button("NEXT  ›");
    private final JLabel number=new JLabel("",SwingConstants.CENTER);

    public TutorialBookPanel(TutorialBookRenderer renderer,Runnable onClose){
        this(renderer,onClose,SettingsManager.getInstance().isMovementAnimations(),true,true);
    }
    public TutorialBookPanel(TutorialBookRenderer renderer,Runnable onClose,boolean motion,boolean sound){
        this(renderer,onClose,motion,sound,false);
    }
    public TutorialBookPanel(TutorialBookRenderer renderer,Runnable onClose,boolean motion,boolean sound,boolean persistent){
        this.renderer=Objects.requireNonNull(renderer);this.onClose=Objects.requireNonNull(onClose);this.motion=motion;this.sound=sound;
        setLayout(null);setOpaque(true);setBackground(NoirTheme.BACKGROUND);setDoubleBuffered(true);setPreferredSize(new Dimension(1152,720));
        this.persistent=persistent;page=readBookmark();demo=new TutorialDemoPanel(renderer,motion,sound);add(demo);
        add(toggle);add(close);add(previous);add(next);add(number);add(index);
        index.addActionListener(e->showIndex(!indexVisible));
        for(int i=0;i<chapterButtons.length;i++){final int chapter=i;JButton b=button(String.format("%02d  ·  %s",i+1,TutorialBookRenderer.TITLES[i]));chapterButtons[i]=b;add(b);b.setVisible(false);b.addActionListener(e->{showIndex(false);goTo(chapter);});}
        bind("I","index",()->showIndex(!indexVisible));
        bind("SPACE","skip",this::skipOpening);
        number.setFont(NoirTheme.SUBTITLE_FONT.deriveFont(11f));number.setForeground(NoirTheme.GOLD);
        toggle.addActionListener(e->setOpened(!opened));close.addActionListener(e->exit());previous.addActionListener(e->turn(-1));next.addActionListener(e->turn(1));
        bind("ESCAPE","close",this::exit);bind("ENTER","toggle",()->{if(cinematic)skipOpening();else setOpened(!opened);});bind("RIGHT","next",()->{if(!opened)setOpened(true);else turn(1);});bind("LEFT","previous",()->{if(opened&&page==0&&!isTurning())setOpened(false);else turn(-1);});
        MouseAdapter mouse=new MouseAdapter(){
            @Override public void mousePressed(MouseEvent e){if(!SwingUtilities.isLeftMouseButton(e)||!opened||isTurning()||closed||cinematic||indexVisible)return;Point2D p=logical(e);int direction=cornerDirection(p);if(direction==0||!begin(direction))return;dragging=true;dragStart=p.getX();refresh();}
            @Override public void mouseDragged(MouseEvent e){if(!dragging)return;Point2D p=logical(e);progress=clamp((dragStart-p.getX())*(destination>page?1:-1)/600.0);repaint();}
            @Override public void mouseReleased(MouseEvent e){if(!dragging)return;dragging=false;Point2D p=logical(e);double distance=Math.abs(p.getX()-dragStart);progress=clamp((dragStart-p.getX())*(destination>page?1:-1)/600.0);settle(distance<8||progress>=.35);}
            @Override public void mouseMoved(MouseEvent e){setCursor(Cursor.getPredefinedCursor(opened&&!isTurning()&&cornerDirection(logical(e))!=0?Cursor.HAND_CURSOR:Cursor.DEFAULT_CURSOR));}
            @Override public void mouseExited(MouseEvent e){setCursor(Cursor.getDefaultCursor());}
        };addMouseListener(mouse);addMouseMotionListener(mouse);
        getAccessibleContext().setAccessibleName("The Detective's Handbook");setToolTipText("Use arrows or drag a page corner. Escape closes the handbook.");refresh();
    }
    public boolean isOpened(){return opened;}
    public int currentPage(){return page;}
    public boolean isTurning(){return destination>=0;}
    public void setOpened(boolean value){requireEdt();if(closed||closing||isTurning())return;if(cinematic){skipOpening();return;}if(value==opened)return;showIndex(false);animateOpening(value,false);}
    public void setBackdrop(BufferedImage image){requireEdt();backdrop=image;}
    public boolean isCinematic(){return cinematic;}
    public void skipOpening(){requireEdt();if(cinematic&&!closing)endOpening();}
    private void animateOpening(boolean value,boolean exit){
        closing=exit; openingFrom=opened?1:0;openingTo=value?1:0;opening=openingFrom;openingStart=System.nanoTime();openingDuration=value?1_500_000_000L:850_000_000L;cinematic=true;
        if(sound&&!SettingsManager.getInstance().isMuted())SoundEffect.playClick();
        refresh();if(!motion||!isShowing()||openingFrom==openingTo)endOpening();else clock.start();
    }
    private void endOpening(){clock.stop();cinematic=false;opening=openingTo;opened=openingTo==1;if(closing){closed=true;closing=false;backdrop=null;demo.deactivate();onClose.run();return;}refresh();repaint();}
    public void goTo(int chapter){requireEdt();if(closed||cinematic||isTurning()||!opened||chapter<0||chapter>=TutorialBookRenderer.PAGE_COUNT||chapter==page)return;destination=chapter;progress=0;refresh();settle(true);}
    private void showIndex(boolean value){if(closed||cinematic||isTurning()||!opened)value=false;indexVisible=value;for(JButton b:chapterButtons)b.setVisible(value);refresh();doLayout();repaint();}
    public void turn(int direction){requireEdt();if(begin(direction))settle(true);}
    private boolean begin(int direction){if(closed||cinematic||indexVisible||!opened||isTurning()||Math.abs(direction)!=1||page+direction<0||page+direction>=TutorialBookRenderer.PAGE_COUNT)return false;destination=page+direction;progress=0;refresh();return true;}
    private void settle(boolean commit){target=commit?1:0;initial=progress;started=System.nanoTime();duration=Math.max(140_000_000L,(long)(TURN_NANOS*Math.abs(target-initial)));settling=true;if(commit&&sound&&!SettingsManager.getInstance().isMuted())AudioManager.getInstance().play("effects/handbook_page.wav",100);if(!motion||!isShowing())finish(commit);else clock.start();}
    private void tick(){if(cinematic){if(!isShowing()){clock.stop();return;}double t=clamp((System.nanoTime()-openingStart)/(double)openingDuration);opening=openingFrom+(openingTo-openingFrom)*t;if(t>=1)endOpening();else repaint();return;}if(!settling||closed||!isShowing()){clock.stop();return;}double t=clamp((System.nanoTime()-started)/(double)duration);double eased=t*t*(3-2*t);progress=initial+(target-initial)*eased;if(t>=1)finish(target==1);else repaint();}
    private void finish(boolean commit){clock.stop();if(commit){page=destination;saveBookmark();}destination=-1;progress=0;settling=dragging=false;refresh();repaint();}
    private void exit(){if(closed)return;if(closing){endOpening();return;}if(indexVisible)showIndex(false);if(cinematic){clock.stop();openingFrom=opening;openingTo=0;openingStart=System.nanoTime();openingDuration=Math.max(140_000_000L,(long)(850_000_000L*opening));closing=true;refresh();if(!motion||!isShowing())endOpening();else clock.start();return;}destination=-1;settling=dragging=false;animateOpening(false,true);}
    @Override public void removeNotify(){demo.deactivate();clock.stop();destination=-1;settling=dragging=cinematic=false;progress=0;backdrop=null;super.removeNotify();}
    private void refresh(){
        boolean active=opened&&!cinematic&&!isTurning()&&!indexVisible&&!closed;
        if(active)demo.showChapter(page);else demo.deactivate();
        toggle.setText(cinematic?"SKIP ANIMATION":opened?"VIEW COVER":"OPEN HANDBOOK");
        toggle.setEnabled(!isTurning()&&!closing&&!indexVisible);toggle.setVisible(!indexVisible);
        previous.setVisible(opened&&!cinematic&&!indexVisible);next.setVisible(opened&&!cinematic&&!indexVisible);number.setVisible(opened&&!cinematic&&!indexVisible);
        index.setVisible(opened&&!cinematic);index.setText(indexVisible?"BACK TO BOOK":"INDEX");index.setEnabled(!isTurning());
        previous.setEnabled(!isTurning()&&page>0);next.setEnabled(!isTurning()&&page+1<TutorialBookRenderer.PAGE_COUNT);
        number.setText(String.format("%02d — %02d   /   %02d",page*2+1,page*2+2,TutorialBookRenderer.PAGE_COUNT*2));
    }
    private int readBookmark(){if(!persistent)return 0;try{return Math.max(0,Math.min(TutorialBookRenderer.PAGE_COUNT-1,Preferences.userNodeForPackage(TutorialBookPanel.class).getInt("narrativeBookmark",0)));}catch(SecurityException|IllegalStateException e){return 0;}}
    private void saveBookmark(){if(persistent)try{Preferences.userNodeForPackage(TutorialBookPanel.class).putInt("narrativeBookmark",page);}catch(SecurityException|IllegalStateException ignored){}}
    private int cornerDirection(Point2D p){double x=p.getX(),y=p.getY();if(y<115||y>790||!(y<220||y>680))return 0;if(x>=1210&&x<=1320&&page+1<TutorialBookRenderer.PAGE_COUNT)return 1;if(x>=120&&x<=230&&page>0)return -1;return 0;}
    private Point2D logical(MouseEvent e){double s=scale();return new Point2D.Double((e.getX()-(getWidth()-1440*s)/2)/Math.max(s,.0001),(e.getY()-(getHeight()-900*s)/2)/Math.max(s,.0001));}
    private static double clamp(double t){return Math.max(0,Math.min(1,t));}
    private static void requireEdt(){if(!SwingUtilities.isEventDispatchThread())throw new IllegalStateException("Tutorial actions require the EDT");}
    private void bind(String key,String name,Runnable action){getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key),name);getActionMap().put(name,new AbstractAction(){@Override public void actionPerformed(ActionEvent e){action.run();}});}
    private double scale(){return Math.min(getWidth()/1440.0,getHeight()/900.0);}
    @Override public void doLayout(){double s=scale();int ox=(int)((getWidth()-1440*s)/2),oy=(int)((getHeight()-900*s)/2);int h=Math.max(24,(int)(34*s));int w=Math.max(112,(int)(198*s));toggle.setBounds(ox+(int)(720*s)-w/2,oy+(int)(815*s),w,h);int cw=Math.max(78,(int)(118*s));close.setBounds(ox+(int)(1388*s)-cw,oy+(int)(27*s),cw,h);previous.setBounds(ox+(int)(120*s),oy+(int)(815*s),w,h);next.setBounds(ox+(int)(1320*s)-w,oy+(int)(815*s),w,h);number.setBounds(ox+(int)(520*s),oy+(int)(855*s),(int)(400*s),h);index.setBounds(ox+(int)(120*s),oy+(int)(815*s),w,h);if(!indexVisible)index.setBounds(ox+(int)(1120*s)-w,oy+(int)(27*s),w,h);demo.setBounds(ox+(int)(770*s),oy+(int)(258*s),(int)(500*s),(int)(420*s));demo.doLayout();for(int i=0;i<chapterButtons.length;i++){int col=i/5,row=i%5;chapterButtons[i].setBounds(ox+(int)((228+col*520)*s),oy+(int)((260+row*88)*s),(int)(464*s),Math.max(28,(int)(57*s)));}}
    @Override protected void paintComponent(Graphics graphics){long paintStart=diagnostic?System.nanoTime():0;double s=scale();if(s<=0)return;
        int marginX=(int)Math.ceil((getWidth()-1440*s)/2),marginY=(int)Math.ceil((getHeight()-900*s)/2);
        if(marginX>0||marginY>0){graphics.setColor(getBackground());if(marginX>0){graphics.fillRect(0,0,marginX,getHeight());graphics.fillRect(getWidth()-marginX,0,marginX,getHeight());}if(marginY>0){graphics.fillRect(0,0,getWidth(),marginY);graphics.fillRect(0,getHeight()-marginY,getWidth(),marginY);}}Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.translate((getWidth()-1440*s)/2,(getHeight()-900*s)/2);g.scale(s,s);if(cinematic)renderer.paintOpening(g,page,opening,backdrop);else if(isTurning())renderer.paintTurn(g,page,destination,progress);else renderer.paint(g,opened,page);
            if(indexVisible){g.setColor(new Color(10,7,9,210));g.fillRoundRect(175,142,1090,585,22,22);g.setColor(NoirTheme.GOLD);g.drawRoundRect(175,142,1090,585,22,22);g.setFont(NoirTheme.TITLE_FONT.deriveFont(30f));g.drawString("TABLE OF CONTENTS",228,207);g.setFont(NoirTheme.SUBTITLE_FONT.deriveFont(13f));g.drawString("RESTRICTED ARCHIVE / ALL CHAPTERS AVAILABLE",230,231);}}finally{g.dispose();if(diagnostic)measure(paintStart);}}
    private void measure(long start){long now=System.nanoTime(),cost=now-start;if(statsStart==0)statsStart=start;frames++;paintNanos+=cost;maxPaint=Math.max(maxPaint,cost);if(now-statsStart>=2_000_000_000L){Runtime r=Runtime.getRuntime();System.out.printf(java.util.Locale.ROOT,"[Handbook] target=%d | paints/s=%.1f | background avg=%.2f ms | max=%.2f ms | JVM used=%.1f MiB%n",TARGET_FPS,frames*1e9/(now-statsStart),paintNanos/(frames*1e6),maxPaint/1e6,(r.totalMemory()-r.freeMemory())/1048576.0);statsStart=now;paintNanos=maxPaint=0;frames=0;}}
    private static JButton button(String label){JButton b=new JButton(label){@Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);boolean hot=getModel().isRollover()||getModel().isPressed();int w=getWidth(),h=getHeight();Path2D p=new Path2D.Double();p.moveTo(7,1);p.lineTo(w-7,1);p.lineTo(w-1,7);p.lineTo(w-1,h-7);p.lineTo(w-7,h-1);p.lineTo(7,h-1);p.lineTo(1,h-7);p.lineTo(1,7);p.closePath();g.setPaint(new GradientPaint(0,0,hot?NoirTheme.DARK_CRIMSON:NoirTheme.SURFACE,0,h,NoirTheme.BACKGROUND));g.fill(p);g.setColor(hot||hasFocus()?NoirTheme.GOLD:NoirTheme.BORDER);g.draw(p);g.setFont(getFont());g.setColor(NoirTheme.TEXT);FontMetrics fm=g.getFontMetrics();g.drawString(getText(),(w-fm.stringWidth(getText()))/2,(h-fm.getHeight())/2+fm.getAscent());}finally{g.dispose();}}};b.setFont((NoirTheme.TITLE_FONT.getFamily().equals(Font.DIALOG)?new Font(Font.SERIF,Font.BOLD,18):NoirTheme.TITLE_FONT).deriveFont(12f));b.setContentAreaFilled(false);b.setBorderPainted(false);b.setFocusPainted(false);b.setOpaque(false);b.setRolloverEnabled(true);b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));return b;}
}
