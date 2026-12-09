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
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Represents the tutorial launcher button.
 * Extends <code>JButton</code>.
 */
public final class TutorialLauncherButton extends JButton {
    /** Log stored as <code>Logger</code>. */
    private static final Logger LOG=Logger.getLogger(TutorialLauncherButton.class.getName());
    /** Cached book stored as <code>CompletableFuture&lt;TutorialBookRenderer&gt;</code>. */
    private static CompletableFuture<TutorialBookRenderer> cachedBook;
    /** Emphasis stored as <code>double</code>. */
    private double emphasis, appearance;
    /** Motion stored as <code>boolean</code>. */
    private boolean motion=true, loading;
    /** Last stored as <code>long</code>. */
    private long last;
    /** Clock stored as <code>MenuAnimationClock.Subscription</code>. */
    private final MenuAnimationClock.Subscription clock=MenuAnimationClock.subscribe(this::tick);
    /**
     * Creates a new <code>TutorialLauncherButton</code>.
     */
    public TutorialLauncherButton(){
        super("Handbook");setPreferredSize(new Dimension(136,48));setOpaque(false);setContentAreaFilled(false);setBorderPainted(false);setFocusPainted(false);setRolloverEnabled(true);setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("Detective's Handbook");getAccessibleContext().setAccessibleName("Detective's Handbook tutorial");
        getModel().addChangeListener(e->update());addActionListener(e->launch());
        addHierarchyListener(e->{if((e.getChangeFlags()&HierarchyEvent.SHOWING_CHANGED)!=0){if(isShowing()){prepareBook();update();}else stop();}});
        addMouseListener(new MouseAdapter(){@Override public void mouseEntered(MouseEvent e){if(isEnabled()&&!SettingsManager.getInstance().isMuted())SoundEffect.playHover();}});
    }
    /** Share one immutable set of rendered pages for the life of this JVM. */
    private static synchronized CompletableFuture<TutorialBookRenderer> prepareBook(){
        if(cachedBook==null||cachedBook.isCompletedExceptionally()||cachedBook.isCancelled()){
            cachedBook=new CompletableFuture<>();
            CompletableFuture<TutorialBookRenderer> result=cachedBook;
            Thread worker=new Thread(()->{
                try{long start=System.nanoTime();TutorialBookRenderer book=new TutorialBookRenderer();result.complete(book);
                    if(Boolean.getBoolean("deusto.tutorial.debugPerformance"))System.out.printf(java.util.Locale.ROOT,"[Handbook] preloaded in %.1f ms%n",(System.nanoTime()-start)/1e6);
                }catch(Throwable failure){result.completeExceptionally(failure);}
            },"Handbook-Preload");
            worker.setDaemon(true);worker.setPriority(Thread.NORM_PRIORITY-1);worker.start();
        }
        return cachedBook;
    }
    /**
     * Adds the notify.
     */
    @Override public void addNotify(){super.addNotify();if(isShowing())prepareBook();}
    /**
     * Sets the animations enabled.
     *
     * @param enabled enabled (<code>boolean</code>)
     */
    public void setAnimationsEnabled(boolean enabled){motion=enabled;update();}
    /**
     * Returns the result of the target operation.
     *
     * @return the resulting <code>double</code> value
     */
    private double target(){return isEnabled()&&(getModel().isRollover()||getModel().isPressed())?1:0;}
    /**
     * Updates the value or state handled by this method.
     */
    private void update(){if(!SwingUtilities.isEventDispatchThread()){SwingUtilities.invokeLater(this::update);return;}if(!isShowing()){stop();return;}if(!motion){appearance=1;emphasis=target();clock.stop();repaint();return;}if(!clock.isRunning()){last=System.nanoTime();clock.start();}}
    /**
     * Performs the tick operation.
     */
    private void tick(){if(!isShowing()){stop();return;}long now=System.nanoTime();double dt=Math.min(.05,(now-last)/1e9);last=now;appearance=Math.min(1,appearance+dt*2.7);emphasis+=(target()-emphasis)*(1-Math.exp(-20*dt));if(appearance>=1&&Math.abs(emphasis-target())<.005){emphasis=target();clock.stop();}repaint();}
    /**
     * Stops the value or state handled by this method.
     */
    private void stop(){clock.stop();appearance=emphasis=0;}
    /**
     * Removes the notify.
     */
    @Override public void removeNotify(){stop();super.removeNotify();}
    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();try{
        int w=getWidth(),h=getHeight();if(w<50||h<25)return;g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);g.setComposite(AlphaComposite.SrcOver.derive((float)(motion?appearance:1)));
        Path2D plate=new Path2D.Double();plate.moveTo(8,3);plate.lineTo(w-8,3);plate.lineTo(w-2,9);plate.lineTo(w-2,h-9);plate.lineTo(w-8,h-3);plate.lineTo(8,h-3);plate.lineTo(2,h-9);plate.lineTo(2,9);plate.closePath();
        g.setPaint(new GradientPaint(0,0,NoirTheme.SURFACE,0,h,NoirTheme.BACKGROUND));g.fill(plate);g.setColor(new Color(108,32,49,(int)(180*emphasis)));g.fill(plate);g.setColor(new Color(191,157,111,(int)(65+155*emphasis)));g.draw(plate);g.drawLine(43,11,43,h-11);
        Graphics2D icon=(Graphics2D)g.create();try{icon.translate(23,h/2.0-emphasis);icon.scale(1+.12*emphasis,1+.12*emphasis);icon.setColor(NoirTheme.GOLD);icon.setStroke(new BasicStroke(1.3f));double spread=3+8*emphasis;Path2D book=new Path2D.Double();book.moveTo(0,-10);book.quadTo(-spread,-14,-13,-10);book.lineTo(-13,10);book.quadTo(-spread,7,0,12);book.quadTo(spread,7,13,10);book.lineTo(13,-10);book.quadTo(spread,-14,0,-10);book.closePath();icon.draw(book);icon.drawLine(0,-10,0,12);icon.drawLine(-10,-5,-3,-5);icon.drawLine(3,-5,10,-5);icon.drawLine(-10,0,-3,0);icon.drawLine(3,0,10,0);}finally{icon.dispose();}
        g.setFont(NoirTheme.TITLE_FONT.deriveFont(Font.PLAIN,13f));g.setColor(NoirTheme.TEXT);g.drawString("HANDBOOK",51,h/2-2);g.setFont(NoirTheme.BODY_FONT.deriveFont(10f));g.setColor(NoirTheme.SECONDARY_TEXT);g.drawString("Field manual",51,h/2+12);
        if(getModel().isPressed()){g.setColor(new Color(255,230,190,20));g.fill(plate);}
    }finally{g.dispose();}}
    /**
     * Performs the launch operation.
     */
    private void launch(){
        if(loading)return;Window owner=SwingUtilities.getWindowAncestor(this);if(owner==null)return;
        loading=true;setEnabled(false);
        try{
            // Do not repaint the entire animated mansion synchronously to capture it.
            // A dark cinematic backdrop avoids a costly EDT screenshot.
            CompletableFuture<TutorialBookRenderer> prepared=prepareBook();
            TutorialBookRenderer ready=prepared.getNow(null);
            if(ready!=null){showBook(owner,ready,null);return;}
            JDialog dialog=createDialog(owner);
            JPanel waiting=new JPanel(new GridBagLayout());waiting.setBackground(NoirTheme.BACKGROUND);
            JLabel label=new JLabel("OPENING THE RESTRICTED ARCHIVE…");label.setFont(NoirTheme.TITLE_FONT.deriveFont(24f));label.setForeground(NoirTheme.GOLD);
            waiting.add(label);dialog.setContentPane(waiting);sizeDialog(dialog,owner);
            waiting.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"),"cancel");
            waiting.getActionMap().put("cancel",new AbstractAction(){public void actionPerformed(ActionEvent e){dialog.dispose();}});
            prepared.whenComplete((renderer,error)->SwingUtilities.invokeLater(()->{
                if(!dialog.isDisplayable())return;
                if(error!=null){LOG.log(Level.WARNING,"Unable to prepare handbook",error);label.setText("ARCHIVE UNAVAILABLE — ESC TO RETURN");return;}
                installBook(dialog,renderer,null);dialog.validate();dialog.repaint();
                ((TutorialBookPanel)dialog.getContentPane()).setOpened(true);
            }));
            dialog.setVisible(true);
        }catch(RuntimeException failure){LOG.log(Level.WARNING,"Unable to open handbook",failure);}
        finally{loading=false;setEnabled(true);getModel().setRollover(false);emphasis=0;repaint();}
    }
    /**
     * Creates the dialog.
     *
     * @param owner owner (<code>Window</code>)
     * @return the resulting <code>JDialog</code> value
     */
    private static JDialog createDialog(Window owner){
        JDialog dialog=new JDialog(owner,"The Detective's Handbook",Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setUndecorated(true);dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);return dialog;
    }
    /**
     * Performs the size dialog operation.
     *
     * @param dialog dialog (<code>JDialog</code>)
     * @param owner owner (<code>Window</code>)
     */
    private static void sizeDialog(JDialog dialog,Window owner){
        dialog.pack();
        if(owner!=null)dialog.setBounds(owner.getBounds());else{
            Rectangle b=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            dialog.setSize(Math.min(b.width,1440),Math.min(b.height,900));dialog.setLocationRelativeTo(null);
        }
    }
    /**
     * Returns the result of the install book operation.
     *
     * @param dialog dialog (<code>JDialog</code>)
     * @param renderer renderer (<code>TutorialBookRenderer</code>)
     * @param backdrop backdrop (<code>BufferedImage</code>)
     * @return the resulting <code>TutorialBookPanel</code> value
     */
    private static TutorialBookPanel installBook(JDialog dialog,TutorialBookRenderer renderer,BufferedImage backdrop){
        TutorialBookPanel panel=new TutorialBookPanel(renderer,dialog::dispose);panel.setBackdrop(backdrop);dialog.setContentPane(panel);return panel;
    }
    /**
     * Shows the book.
     *
     * @param owner owner (<code>Window</code>)
     * @param renderer renderer (<code>TutorialBookRenderer</code>)
     * @param backdrop backdrop (<code>BufferedImage</code>)
     */
    public static void showBook(Window owner,TutorialBookRenderer renderer,BufferedImage backdrop){
        if(!SwingUtilities.isEventDispatchThread())throw new IllegalStateException("Handbook requires EDT");
        JDialog dialog=createDialog(owner);TutorialBookPanel panel=installBook(dialog,renderer,backdrop);sizeDialog(dialog,owner);
        dialog.addWindowListener(new WindowAdapter(){@Override public void windowOpened(WindowEvent e){panel.setOpened(true);}});dialog.setVisible(true);
    }
}
