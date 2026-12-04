package mockClasses;

import ui.tutorial.TutorialBookPanel;
import ui.tutorial.TutorialBookRenderer;
import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class TutorialBookMock {
    private TutorialBookMock() {}
    public static void main(String[] args) throws Exception {
        if(args.length>0&&args[0].equals("--test")){
            Path output=args.length>1?Path.of(args[1]):Path.of("handbook-preview");
            Files.createDirectories(output);
            TutorialBookRenderer renderer=new TutorialBookRenderer();
            SwingUtilities.invokeAndWait(()->test(renderer,output));return;
        }
        SwingUtilities.invokeLater(()->{
            JFrame frame=new JFrame("DeustoMurder — The Detective's Handbook");
            frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            frame.setUndecorated(true);
            SwingWorker<TutorialBookRenderer,Void> worker=new SwingWorker<>(){
                @Override protected TutorialBookRenderer doInBackground(){return new TutorialBookRenderer();}
                @Override protected void done(){try{frame.setContentPane(new TutorialBookPanel(get(),frame::dispose));frame.pack();Rectangle bounds=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();frame.setSize(Math.min(bounds.width,1440),Math.min(bounds.height,900));frame.setLocationRelativeTo(null);frame.setVisible(true);}catch(Exception e){e.printStackTrace();frame.dispose();}}
            };worker.execute();
        });
    }
    private static void test(TutorialBookRenderer renderer,Path output){try{
        AtomicInteger closes=new AtomicInteger();TutorialBookPanel panel=new TutorialBookPanel(renderer,closes::incrementAndGet);int checks=0;
        check(!panel.isOpened(),"initial cover");checks++;
        for(int[] size:new int[][]{{1280,720},{1920,1080},{2560,1440},{3840,2160},{1440,900}}){panel.setSize(size[0],size[1]);panel.doLayout();for(boolean opened:new boolean[]{false,true}){panel.setOpened(opened);BufferedImage img=new BufferedImage(size[0],size[1],BufferedImage.TYPE_INT_RGB);Graphics2D g=img.createGraphics();panel.paint(g);g.dispose();check(panel.isOpened()==opened,"book state");checks++;for(Component c:panel.getComponents()){check(c.getX()>=0&&c.getY()>=0&&c.getX()+c.getWidth()<=size[0]&&c.getY()+c.getHeight()<=size[1],"control bounds");checks++;}if(size[0]==1440)ImageIO.write(img,"png",output.resolve(opened?"Open_Book.png":"Closed_Book.png").toFile());}}
        panel.getActionMap().get("cover").actionPerformed(new ActionEvent(panel,0,"left"));check(!panel.isOpened(),"left key");checks++;
        panel.getActionMap().get("open").actionPerformed(new ActionEvent(panel,0,"right"));check(panel.isOpened(),"right key");checks++;
        panel.getActionMap().get("close").actionPerformed(new ActionEvent(panel,0,"escape"));check(closes.get()==1,"escape closes");checks++;
        System.out.println("[ OK ] "+checks+" checks passed.");
    }catch(Exception e){throw new IllegalStateException(e);}}
    private static void check(boolean valid,String message){if(!valid)throw new AssertionError(message);}
}
