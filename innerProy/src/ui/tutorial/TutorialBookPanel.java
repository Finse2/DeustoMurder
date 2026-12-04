package ui.tutorial;

import ui.noir.NoirTheme;
import ui.noir.MenuAnimationClock;
import ui.settings.SettingsManager;
import ui.SoundEffect;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.Objects;

public final class TutorialBookPanel extends JPanel {
    private static final long TURN_NANOS=600_000_000L;
    private final TutorialBookRenderer renderer;
    private final Runnable onClose;
    private final boolean motion, sound;
    private boolean opened, dragging, settling, closed;
    private int page, destination=-1;
    private double progress, initial, target, dragStart;
    private long started, duration;
    private final MenuAnimationClock.Subscription clock=MenuAnimationClock.subscribe(this::tick);
    private final JButton toggle=button("OPEN HANDBOOK"), close=button("CLOSE  ×"), previous=button("‹  PREVIOUS"), next=button("NEXT  ›");
    private final JLabel number=new JLabel("",SwingConstants.CENTER);

    public TutorialBookPanel(TutorialBookRenderer renderer,Runnable onClose){
        this(renderer,onClose,SettingsManager.getInstance().isMovementAnimations(),true);
    }
    public TutorialBookPanel(TutorialBookRenderer renderer,Runnable onClose,boolean motion,boolean sound){
        this.renderer=Objects.requireNonNull(renderer);this.onClose=Objects.requireNonNull(onClose);this.motion=motion;this.sound=sound;
        setLayout(null);setOpaque(true);setBackground(NoirTheme.BACKGROUND);setDoubleBuffered(true);setPreferredSize(new Dimension(1152,720));
        add(toggle);add(close);add(previous);add(next);add(number);
        number.setFont(NoirTheme.SUBTITLE_FONT.deriveFont(11f));number.setForeground(NoirTheme.GOLD);
        toggle.addActionListener(e->setOpened(!opened));close.addActionListener(e->exit());previous.addActionListener(e->turn(-1));next.addActionListener(e->turn(1));
        bind("ESCAPE","close",this::exit);bind("ENTER","toggle",()->setOpened(!opened));bind("RIGHT","next",()->{if(!opened)setOpened(true);else turn(1);});bind("LEFT","previous",()->{if(opened&&page==0&&!isTurning())setOpened(false);else turn(-1);});
        MouseAdapter mouse=new MouseAdapter(){
            @Override public void mousePressed(MouseEvent e){if(!SwingUtilities.isLeftMouseButton(e)||!opened||isTurning()||closed)return;Point2D p=logical(e);int direction=cornerDirection(p);if(direction==0||!begin(direction))return;dragging=true;dragStart=p.getX();refresh();}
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
    public void setOpened(boolean value){requireEdt();if(closed||isTurning())return;opened=value;refresh();repaint();}
    public void turn(int direction){requireEdt();if(begin(direction))settle(true);}
    private boolean begin(int direction){if(closed||!opened||isTurning()||Math.abs(direction)!=1||page+direction<0||page+direction>=TutorialBookRenderer.PAGE_COUNT)return false;destination=page+direction;progress=0;refresh();return true;}
    private void settle(boolean commit){target=commit?1:0;initial=progress;started=System.nanoTime();duration=Math.max(140_000_000L,(long)(TURN_NANOS*Math.abs(target-initial)));settling=true;if(commit&&sound&&!SettingsManager.getInstance().isMuted())SoundEffect.playClick();if(!motion||!isShowing())finish(commit);else clock.start();}
    private void tick(){if(!settling||closed||!isShowing()){clock.stop();return;}double t=clamp((System.nanoTime()-started)/(double)duration);double eased=t*t*(3-2*t);progress=initial+(target-initial)*eased;if(t>=1)finish(target==1);else repaint();}
    private void finish(boolean commit){clock.stop();if(commit)page=destination;destination=-1;progress=0;settling=dragging=false;refresh();repaint();}
    private void exit(){if(closed)return;closed=true;clock.stop();destination=-1;settling=dragging=false;onClose.run();}
    @Override public void removeNotify(){clock.stop();destination=-1;settling=dragging=false;progress=0;refresh();super.removeNotify();}
    private void refresh(){toggle.setText(opened?"VIEW COVER":"OPEN HANDBOOK");toggle.setEnabled(!isTurning());previous.setVisible(opened);next.setVisible(opened);number.setVisible(opened);previous.setEnabled(!isTurning()&&page>0);next.setEnabled(!isTurning()&&page+1<TutorialBookRenderer.PAGE_COUNT);number.setText(String.format("%02d — %02d   /   %02d",page*2+1,page*2+2,TutorialBookRenderer.PAGE_COUNT*2));}
    private int cornerDirection(Point2D p){double x=p.getX(),y=p.getY();if(y<115||y>790||!(y<220||y>680))return 0;if(x>=1210&&x<=1320&&page+1<TutorialBookRenderer.PAGE_COUNT)return 1;if(x>=120&&x<=230&&page>0)return -1;return 0;}
    private Point2D logical(MouseEvent e){double s=scale();return new Point2D.Double((e.getX()-(getWidth()-1440*s)/2)/Math.max(s,.0001),(e.getY()-(getHeight()-900*s)/2)/Math.max(s,.0001));}
    private static double clamp(double t){return Math.max(0,Math.min(1,t));}
    private static void requireEdt(){if(!SwingUtilities.isEventDispatchThread())throw new IllegalStateException("Tutorial actions require the EDT");}
    private void bind(String key,String name,Runnable action){getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key),name);getActionMap().put(name,new AbstractAction(){@Override public void actionPerformed(ActionEvent e){action.run();}});}
    private double scale(){return Math.min(getWidth()/1440.0,getHeight()/900.0);}
    @Override public void doLayout(){double s=scale();int ox=(int)((getWidth()-1440*s)/2),oy=(int)((getHeight()-900*s)/2);int h=Math.max(24,(int)(34*s));int w=Math.max(112,(int)(198*s));toggle.setBounds(ox+(int)(720*s)-w/2,oy+(int)(815*s),w,h);int cw=Math.max(78,(int)(118*s));close.setBounds(ox+(int)(1388*s)-cw,oy+(int)(27*s),cw,h);previous.setBounds(ox+(int)(120*s),oy+(int)(815*s),w,h);next.setBounds(ox+(int)(1320*s)-w,oy+(int)(815*s),w,h);number.setBounds(ox+(int)(520*s),oy+(int)(855*s),(int)(400*s),h);}
    @Override protected void paintComponent(Graphics graphics){super.paintComponent(graphics);double s=scale();if(s<=0)return;Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.translate((getWidth()-1440*s)/2,(getHeight()-900*s)/2);g.scale(s,s);if(isTurning())renderer.paintTurn(g,page,destination,progress);else renderer.paint(g,opened,page);}finally{g.dispose();}}
    private static JButton button(String label){JButton b=new JButton(label){@Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);boolean hot=getModel().isRollover()||getModel().isPressed();int w=getWidth(),h=getHeight();Path2D p=new Path2D.Double();p.moveTo(7,1);p.lineTo(w-7,1);p.lineTo(w-1,7);p.lineTo(w-1,h-7);p.lineTo(w-7,h-1);p.lineTo(7,h-1);p.lineTo(1,h-7);p.lineTo(1,7);p.closePath();g.setPaint(new GradientPaint(0,0,hot?NoirTheme.DARK_CRIMSON:NoirTheme.SURFACE,0,h,NoirTheme.BACKGROUND));g.fill(p);g.setColor(hot||hasFocus()?NoirTheme.GOLD:NoirTheme.BORDER);g.draw(p);g.setFont(getFont());g.setColor(NoirTheme.TEXT);FontMetrics fm=g.getFontMetrics();g.drawString(getText(),(w-fm.stringWidth(getText()))/2,(h-fm.getHeight())/2+fm.getAscent());}finally{g.dispose();}}};b.setFont((NoirTheme.TITLE_FONT.getFamily().equals(Font.DIALOG)?new Font(Font.SERIF,Font.BOLD,18):NoirTheme.TITLE_FONT).deriveFont(12f));b.setContentAreaFilled(false);b.setBorderPainted(false);b.setFocusPainted(false);b.setOpaque(false);b.setRolloverEnabled(true);b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));return b;}
}
