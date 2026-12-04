package ui.tutorial;

import ui.noir.MenuAnimationClock;
import ui.noir.NoirTheme;
import ui.settings.SettingsManager;
import ui.SoundEffect;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

public final class TutorialLauncherButton extends JButton {
    private double emphasis, appearance;
    private boolean motion=true, loading;
    private long last;
    private final MenuAnimationClock.Subscription clock=MenuAnimationClock.subscribe(this::tick);
    public TutorialLauncherButton(){
        super("Handbook");setPreferredSize(new Dimension(136,48));setOpaque(false);setContentAreaFilled(false);setBorderPainted(false);setFocusPainted(false);setRolloverEnabled(true);setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("Detective's Handbook");getAccessibleContext().setAccessibleName("Detective's Handbook tutorial");
        getModel().addChangeListener(e->update());addActionListener(e->launch());
        addHierarchyListener(e->{if((e.getChangeFlags()&HierarchyEvent.SHOWING_CHANGED)!=0){if(isShowing())update();else stop();}});
        addMouseListener(new MouseAdapter(){@Override public void mouseEntered(MouseEvent e){if(isEnabled()&&!SettingsManager.getInstance().isMuted())SoundEffect.playHover();}});
    }
    public void setAnimationsEnabled(boolean enabled){motion=enabled;update();}
    private double target(){return isEnabled()&&(getModel().isRollover()||getModel().isPressed())?1:0;}
    private void update(){if(!SwingUtilities.isEventDispatchThread()){SwingUtilities.invokeLater(this::update);return;}if(!isShowing()){stop();return;}if(!motion){appearance=1;emphasis=target();clock.stop();repaint();return;}if(!clock.isRunning()){last=System.nanoTime();clock.start();}}
    private void tick(){if(!isShowing()){stop();return;}long now=System.nanoTime();double dt=Math.min(.05,(now-last)/1e9);last=now;appearance=Math.min(1,appearance+dt*2.7);emphasis+=(target()-emphasis)*(1-Math.exp(-20*dt));if(appearance>=1&&Math.abs(emphasis-target())<.005){emphasis=target();clock.stop();}repaint();}
    private void stop(){clock.stop();appearance=emphasis=0;}
    @Override public void removeNotify(){stop();super.removeNotify();}
    @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();try{
        int w=getWidth(),h=getHeight();if(w<50||h<25)return;g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);g.setComposite(AlphaComposite.SrcOver.derive((float)(motion?appearance:1)));
        Path2D plate=new Path2D.Double();plate.moveTo(8,3);plate.lineTo(w-8,3);plate.lineTo(w-2,9);plate.lineTo(w-2,h-9);plate.lineTo(w-8,h-3);plate.lineTo(8,h-3);plate.lineTo(2,h-9);plate.lineTo(2,9);plate.closePath();
        g.setPaint(new GradientPaint(0,0,NoirTheme.SURFACE,0,h,NoirTheme.BACKGROUND));g.fill(plate);g.setColor(new Color(108,32,49,(int)(180*emphasis)));g.fill(plate);g.setColor(new Color(191,157,111,(int)(65+155*emphasis)));g.draw(plate);g.drawLine(43,11,43,h-11);
        Graphics2D icon=(Graphics2D)g.create();try{icon.translate(23,h/2.0-emphasis);icon.scale(1+.12*emphasis,1+.12*emphasis);icon.setColor(NoirTheme.GOLD);icon.setStroke(new BasicStroke(1.3f));double spread=3+8*emphasis;Path2D book=new Path2D.Double();book.moveTo(0,-10);book.quadTo(-spread,-14,-13,-10);book.lineTo(-13,10);book.quadTo(-spread,7,0,12);book.quadTo(spread,7,13,10);book.lineTo(13,-10);book.quadTo(spread,-14,0,-10);book.closePath();icon.draw(book);icon.drawLine(0,-10,0,12);icon.drawLine(-10,-5,-3,-5);icon.drawLine(3,-5,10,-5);icon.drawLine(-10,0,-3,0);icon.drawLine(3,0,10,0);}finally{icon.dispose();}
        g.setFont(NoirTheme.TITLE_FONT.deriveFont(Font.PLAIN,13f));g.setColor(NoirTheme.TEXT);g.drawString("HANDBOOK",51,h/2-2);g.setFont(NoirTheme.BODY_FONT.deriveFont(10f));g.setColor(NoirTheme.SECONDARY_TEXT);g.drawString(loading?"Preparing...":"Field manual",51,h/2+12);
        if(getModel().isPressed()){g.setColor(new Color(255,230,190,20));g.fill(plate);}
    }finally{g.dispose();}}
    private void launch(){if(loading)return;Window owner=SwingUtilities.getWindowAncestor(this);if(owner==null)return;loading=true;setEnabled(false);if(!SettingsManager.getInstance().isMuted())SoundEffect.playClick();
        BufferedImage snapshot=capture(owner);
        SwingWorker<TutorialBookRenderer,Void> worker=new SwingWorker<>(){
            @Override protected TutorialBookRenderer doInBackground(){return new TutorialBookRenderer();}
            @Override protected void done(){try{if(owner.isShowing())showBook(owner,get(),snapshot);}catch(Exception e){java.util.logging.Logger.getLogger(TutorialLauncherButton.class.getName()).log(java.util.logging.Level.WARNING,"Unable to open handbook",e);}finally{loading=false;setEnabled(true);getModel().setRollover(false);emphasis=0;repaint();}}
        };worker.execute();
    }
    private static BufferedImage capture(Window owner){int w=owner.getWidth(),h=owner.getHeight();if(w<=0||h<=0)return null;double s=Math.min(1,1440.0/w);BufferedImage img=new BufferedImage(Math.max(1,(int)(w*s)),Math.max(1,(int)(h*s)),BufferedImage.TYPE_INT_RGB);Graphics2D g=img.createGraphics();try{g.scale(s,s);owner.paint(g);}finally{g.dispose();}return img;}
    public static void showBook(Window owner,TutorialBookRenderer renderer,BufferedImage backdrop){
        if(!SwingUtilities.isEventDispatchThread())throw new IllegalStateException("Handbook requires EDT");
        JDialog dialog=new JDialog(owner,"The Detective's Handbook",Dialog.ModalityType.APPLICATION_MODAL);dialog.setUndecorated(true);dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        TutorialBookPanel panel=new TutorialBookPanel(renderer,dialog::dispose);panel.setBackdrop(backdrop);dialog.setContentPane(panel);dialog.pack();if(owner!=null)dialog.setBounds(owner.getBounds());else{Rectangle b=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();dialog.setSize(Math.min(b.width,1440),Math.min(b.height,900));dialog.setLocationRelativeTo(null);}
        dialog.addWindowListener(new WindowAdapter(){@Override public void windowOpened(WindowEvent e){panel.setOpened(true);}});dialog.setVisible(true);
    }
}
