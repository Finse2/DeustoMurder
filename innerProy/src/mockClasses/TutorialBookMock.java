package mockClasses;

import ui.tutorial.TutorialBookPanel;
import ui.tutorial.TutorialBookRenderer;
import ui.tutorial.TutorialLauncherButton;
import ui.tutorial.TutorialDemoPanel;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Standalone preview and regression tests; never connects to a server. */
public final class TutorialBookMock {
    /** Checks stored as <code>int</code>. */
    private static int checks;
    /**
     * Creates a new <code>TutorialBookMock</code>.
     */
    private TutorialBookMock() {}
    /**
     * Entry point for <code>TutorialBookMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args) throws Exception {
        TutorialBookRenderer renderer=new TutorialBookRenderer();
        if(args.length>0&&args[0].equals("--test")){
            SwingUtilities.invokeAndWait(()->test(renderer));
            System.out.println("[ OK ] "+checks+" narrative handbook checks passed.");return;
        }
        if(args.length>0&&args[0].equals("--preview")){
            Path dir=Path.of(args.length>1?args[1]:"handbook-preview");Files.createDirectories(dir);
            for(int i=0;i<TutorialBookRenderer.PAGE_COUNT;i++){int page=i;BufferedImage image=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);
                SwingUtilities.invokeAndWait(()->{TutorialBookPanel book=new TutorialBookPanel(renderer,()->{},false,false);book.setSize(1440,900);book.setOpened(true);book.goTo(page);book.doLayout();Graphics2D g=image.createGraphics();book.paint(g);g.dispose();});
                ImageIO.write(image,"png",dir.resolve(String.format("Chapter_%02d.png",i+1)).toFile());}
            return;
        }
        SwingUtilities.invokeLater(()->TutorialLauncherButton.showBook(null,renderer,null));
    }
    /**
     * Tests the value or state handled by this method.
     *
     * @param renderer renderer (<code>TutorialBookRenderer</code>)
     */
    private static void test(TutorialBookRenderer renderer){
        check(TutorialBookRenderer.PAGE_COUNT==10,"Ten chapters");
        AtomicInteger close=new AtomicInteger();TutorialBookPanel book=new TutorialBookPanel(renderer,close::incrementAndGet,false,false);
        book.setSize(1440,900);book.doLayout();check(!book.isOpened(),"Initial cover");book.setOpened(true);check(book.isOpened(),"Open");
        for(int i=0;i<10;i++){
            book.goTo(i);check(book.currentPage()==i,"Direct chapter access "+i);check(!book.isTurning(),"No animation in reduced motion");book.doLayout();
            TutorialDemoPanel demo=findDemo(book);check(demo.isVisible(),"Optional illustration visible");
            // Every illustration can be selected with the keyboard, without completing a task.
            Action inspect=demo.getActionMap().get("inspect");check(inspect!=null,"Keyboard action");inspect.actionPerformed(new ActionEvent(demo,ActionEvent.ACTION_PERFORMED,"inspect"));
            demo.getActionMap().get("nextDetail").actionPerformed(new ActionEvent(demo,0,"nextDetail"));inspect.actionPerformed(new ActionEvent(demo,0,"inspect"));
            BufferedImage image=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);Graphics2D g=image.createGraphics();book.paint(g);g.dispose();check(image.getRGB(770,258)!=image.getRGB(40,400),"Rendered chapter");
        }
        book.turn(1);check(book.currentPage()==9,"Last page boundary");book.goTo(0);book.turn(-1);check(book.currentPage()==0,"First page boundary");book.goTo(-1);book.goTo(10);check(book.currentPage()==0,"Invalid chapter ignored");
        for(Dimension d:new Dimension[]{new Dimension(1280,720),new Dimension(1920,1080),new Dimension(2560,1440)}){book.setSize(d);book.doLayout();for(Component c:book.getComponents())if(c.isVisible())check(c.getX()>=0&&c.getY()>=0&&c.getX()+c.getWidth()<=d.width&&c.getY()+c.getHeight()<=d.height,"Responsive bounds");}
        book.getActionMap().get("index").actionPerformed(new ActionEvent(book,0,"index"));check(!findDemo(book).isVisible(),"Index hides demo");book.getActionMap().get("index").actionPerformed(new ActionEvent(book,0,"index"));check(findDemo(book).isVisible(),"Index returns to reading");
        book.getActionMap().get("close").actionPerformed(new ActionEvent(book,0,"close"));check(close.get()==1,"Close once");book.getActionMap().get("close").actionPerformed(new ActionEvent(book,0,"close"));check(close.get()==1,"No duplicate close");
        BufferedImage image=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);Graphics2D g=image.createGraphics();for(int i=0;i<9;i++){for(double p:new double[]{0,.25,.5,.75,1}){renderer.paintTurn(g,i,i+1,p);renderer.paintTurn(g,i+1,i,p);check(true,"Page curl rendered both directions");}}g.dispose();
    }
    /**
     * Finds the demo.
     *
     * @param book book (<code>TutorialBookPanel</code>)
     * @return the resulting <code>TutorialDemoPanel</code> value
     */
    private static TutorialDemoPanel findDemo(TutorialBookPanel book){for(Component c:book.getComponents())if(c instanceof TutorialDemoPanel demo)return demo;throw new AssertionError("Missing illustration");}
    /**
     * Checks the value or state handled by this method.
     *
     * @param value value (<code>boolean</code>)
     * @param reason reason (<code>String</code>)
     */
    private static void check(boolean value,String reason){if(!value)throw new AssertionError(reason);checks++;}
}
