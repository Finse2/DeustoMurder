package mockClasses;

import ui.tutorial.TutorialBookPanel;
import ui.tutorial.TutorialBookRenderer;
import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class TutorialBookMock {
    private TutorialBookMock() {}
    public static void main(String[] args) throws Exception {
        if(args.length>0&&args[0].equals("--live-test")){liveTest();return;}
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
        AtomicInteger closes=new AtomicInteger();TutorialBookPanel panel=new TutorialBookPanel(renderer,closes::incrementAndGet,false,false);int checks=0;
        check(!panel.isOpened(),"initial cover");checks++;
        for(int[] size:new int[][]{{1280,720},{1920,1080},{2560,1440},{3840,2160},{1440,900}}){panel.setSize(size[0],size[1]);panel.doLayout();for(boolean opened:new boolean[]{false,true}){panel.setOpened(opened);BufferedImage img=new BufferedImage(size[0],size[1],BufferedImage.TYPE_INT_RGB);Graphics2D g=img.createGraphics();panel.paint(g);g.dispose();check(panel.isOpened()==opened,"book state");checks++;for(Component c:panel.getComponents()){check(c.getX()>=0&&c.getY()>=0&&c.getX()+c.getWidth()<=size[0]&&c.getY()+c.getHeight()<=size[1],"control bounds");checks++;}if(size[0]==1440)ImageIO.write(img,"png",output.resolve(opened?"Open_Book.png":"Closed_Book.png").toFile());}}
        panel.getActionMap().get("previous").actionPerformed(new ActionEvent(panel,0,"left"));check(!panel.isOpened(),"left key");checks++;
        panel.getActionMap().get("next").actionPerformed(new ActionEvent(panel,0,"right"));check(panel.isOpened(),"right key");checks++;
        panel.turn(1);check(panel.currentPage()==1,"forward");checks++;
        panel.turn(1);panel.turn(1);check(panel.currentPage()==2,"upper bound");checks++;
        panel.turn(-1);check(panel.currentPage()==1,"reverse");checks++;
        panel.setSize(1440,900);panel.doLayout();
        mouse(panel,MouseEvent.MOUSE_PRESSED,1300,760);mouse(panel,MouseEvent.MOUSE_DRAGGED,1200,760);mouse(panel,MouseEvent.MOUSE_RELEASED,1200,760);check(panel.currentPage()==1&&!panel.isTurning(),"cancel short drag");checks++;
        mouse(panel,MouseEvent.MOUSE_PRESSED,1300,760);mouse(panel,MouseEvent.MOUSE_DRAGGED,850,760);mouse(panel,MouseEvent.MOUSE_RELEASED,850,760);check(panel.currentPage()==2,"commit long drag");checks++;
        mouse(panel,MouseEvent.MOUSE_PRESSED,140,760);mouse(panel,MouseEvent.MOUSE_RELEASED,140,760);check(panel.currentPage()==1,"corner click reverse");checks++;
        for(int from=0;from<TutorialBookRenderer.PAGE_COUNT;from++)for(int dir:new int[]{-1,1}){int to=from+dir;if(to<0||to>=TutorialBookRenderer.PAGE_COUNT)continue;for(int f=0;f<=20;f++){
            BufferedImage img=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);Graphics2D g=img.createGraphics();renderer.paintTurn(g,from,to,f/20.0);g.dispose();
            if(f==0||f==20){BufferedImage expected=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);g=expected.createGraphics();renderer.paint(g,true,f==0?from:to);g.dispose();check(java.util.Arrays.equals(((java.awt.image.DataBufferInt)img.getRaster().getDataBuffer()).getData(),((java.awt.image.DataBufferInt)expected.getRaster().getDataBuffer()).getData()),"exact endpoints");checks++;}
            if(from==0&&to==1)ImageIO.write(img,"png",output.resolve("Curl_"+f+".png").toFile());checks++;
        }}
        panel.getActionMap().get("close").actionPerformed(new ActionEvent(panel,0,"escape"));check(closes.get()==1,"escape closes");checks++;
        System.out.println("[ OK ] "+checks+" checks passed.");
    }catch(Exception e){throw new IllegalStateException(e);}}
    private static void liveTest() throws Exception {
        TutorialBookRenderer renderer=new TutorialBookRenderer();
        JFrame[] window=new JFrame[1];TutorialBookPanel[] book=new TutorialBookPanel[1];
        SwingUtilities.invokeAndWait(()->{window[0]=new JFrame();book[0]=new TutorialBookPanel(renderer,window[0]::dispose,true,false);window[0].setContentPane(book[0]);window[0].setSize(1152,720);window[0].setVisible(true);book[0].setOpened(true);});
        try {
            SwingUtilities.invokeAndWait(()->{book[0].turn(1);check(book[0].isTurning(),"live turn starts");book[0].turn(1);book[0].turn(-1);});
            awaitTurn(book[0],1);
            SwingUtilities.invokeAndWait(()->{book[0].turn(-1);check(book[0].isTurning(),"reverse starts");});
            awaitTurn(book[0],0);
            SwingUtilities.invokeAndWait(()->{book[0].turn(1);book[0].getActionMap().get("close").actionPerformed(new ActionEvent(book[0],0,"escape"));check(!window[0].isDisplayable()&&!book[0].isTurning(),"close during animation");});
            System.out.println("[ OK ] Live Swing: animation, rapid input, reverse and close passed.");
        }finally{SwingUtilities.invokeAndWait(()->window[0].dispose());}
    }
    private static void awaitTurn(TutorialBookPanel panel,int page) throws Exception {
        long end=System.nanoTime()+4_000_000_000L;boolean[] done={false};
        while(System.nanoTime()<end){SwingUtilities.invokeAndWait(()->done[0]=!panel.isTurning()&&panel.currentPage()==page);if(done[0])return;Thread.sleep(25);}
        throw new AssertionError("Animation did not settle on page "+page);
    }
    private static void mouse(TutorialBookPanel panel,int id,int x,int y){panel.dispatchEvent(new MouseEvent(panel,id,System.currentTimeMillis(),id==MouseEvent.MOUSE_DRAGGED?MouseEvent.BUTTON1_DOWN_MASK:0,x,y,1,false,id==MouseEvent.MOUSE_DRAGGED?MouseEvent.NOBUTTON:MouseEvent.BUTTON1));}
    private static void check(boolean valid,String message){if(!valid)throw new AssertionError(message);}
}
