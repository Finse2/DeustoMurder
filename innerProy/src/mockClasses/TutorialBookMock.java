package mockClasses;

import ui.tutorial.TutorialBookPanel;
import ui.tutorial.TutorialBookRenderer;
import ui.tutorial.TutorialProgressStore;
import game.tutorial.TutorialSession;
import java.util.prefs.Preferences;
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
            SwingUtilities.invokeAndWait(()->test(renderer,output));practiceTest();progressTest();return;
        }
        SwingUtilities.invokeLater(()->{
            JFrame frame=new JFrame("DeustoMurder — The Detective's Handbook");
            frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            frame.setUndecorated(true);
            SwingWorker<TutorialBookRenderer,Void> worker=new SwingWorker<>(){
                @Override protected TutorialBookRenderer doInBackground(){return new TutorialBookRenderer();}
                @Override protected void done(){try{frame.setContentPane(new TutorialBookPanel(get(),frame::dispose,ui.settings.SettingsManager.getInstance().isMovementAnimations(),true));frame.pack();Rectangle bounds=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();frame.setSize(Math.min(bounds.width,1440),Math.min(bounds.height,900));frame.setLocationRelativeTo(null);frame.setVisible(true);}catch(Exception e){e.printStackTrace();frame.dispose();}}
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
        panel.goTo(9);panel.turn(1);check(panel.currentPage()==9,"upper bound");checks++;
        panel.goTo(2);check(panel.currentPage()==2,"index jump");checks++;
        panel.turn(-1);check(panel.currentPage()==1,"reverse");checks++;
        panel.setSize(1440,900);panel.doLayout();
        mouse(panel,MouseEvent.MOUSE_PRESSED,1300,760);mouse(panel,MouseEvent.MOUSE_DRAGGED,1200,760);mouse(panel,MouseEvent.MOUSE_RELEASED,1200,760);check(panel.currentPage()==1&&!panel.isTurning(),"cancel short drag");checks++;
        mouse(panel,MouseEvent.MOUSE_PRESSED,1300,760);mouse(panel,MouseEvent.MOUSE_DRAGGED,850,760);mouse(panel,MouseEvent.MOUSE_RELEASED,850,760);check(panel.currentPage()==2,"commit long drag");checks++;
        mouse(panel,MouseEvent.MOUSE_PRESSED,140,760);mouse(panel,MouseEvent.MOUSE_RELEASED,140,760);check(panel.currentPage()==1,"corner click reverse");checks++;
        for(int from=0;from<3;from++)for(int dir:new int[]{-1,1}){int to=from+dir;if(to<0||to>=TutorialBookRenderer.PAGE_COUNT)continue;for(int f=0;f<=20;f++){
            BufferedImage img=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);Graphics2D g=img.createGraphics();renderer.paintTurn(g,from,to,f/20.0);g.dispose();
            if(f==0||f==20){BufferedImage expected=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);g=expected.createGraphics();renderer.paint(g,true,f==0?from:to);g.dispose();check(java.util.Arrays.equals(((java.awt.image.DataBufferInt)img.getRaster().getDataBuffer()).getData(),((java.awt.image.DataBufferInt)expected.getRaster().getDataBuffer()).getData()),"exact endpoints");checks++;}
            if(from==0&&to==1)ImageIO.write(img,"png",output.resolve("Curl_"+f+".png").toFile());checks++;
        }}
        for(int chapter=0;chapter<TutorialBookRenderer.PAGE_COUNT;chapter++){panel.goTo(chapter);check(panel.currentPage()==chapter,"index chapter");checks++;}
        for(int i=0;i<=15;i++){BufferedImage img=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);Graphics2D g=img.createGraphics();renderer.paintOpening(g,0,i/15.0,null);g.dispose();if(i%3==0)ImageIO.write(img,"png",output.resolve("Opening_"+i+".png").toFile());checks++;}
        panel.goTo(0);click(panel,"SUSPECT");click(panel,"WEAPON");click(panel,"LOCATION");check(panel.completedChapters()==1,"chapter completion is recorded");checks++;
        click(panel,"REPEAT EXERCISE");check(panel.completedChapters()==1,"repeat preserves completion");checks++;
        panel.goTo(4);click(panel,"ROLL THE DICE");capture(panel,output.resolve("Training_Board.png"));click(panel,"SELECT ROOM TILE");check(panel.completedChapters()==2,"board chapter completes");checks++;
        panel.goTo(1);capture(panel,output.resolve("Training_Cards.png"));
        panel.goTo(9);clickPrefix(panel,"INSPECT ");clickPrefix(panel,"INSPECT ");click(panel,"ROLL THE DICE");click(panel,"SELECT ROOM TILE");clickChoice(panel,0);clickChoice(panel,1);click(panel,"REVEAL PRIVATE CARD");clickChoice(panel,0);clickChoice(panel,1);clickChoice(panel,0);click(panel,"NEXT TURN / ROLL");click(panel,"SELECT ROOM TILE");clickChoice(panel,1);clickChoice(panel,0);check(panel.completedChapters()==3,"guided case completes via UI");checks++;capture(panel,output.resolve("Case_Solved.png"));
        panel.goTo(9);BufferedImage last=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);Graphics2D lg=last.createGraphics();panel.paint(lg);lg.dispose();ImageIO.write(last,"png",output.resolve("Chapter_X.png").toFile());
        panel.getActionMap().get("close").actionPerformed(new ActionEvent(panel,0,"escape"));check(closes.get()==1,"escape closes");checks++;
        System.out.println("[ OK ] "+checks+" checks passed.");
    }catch(Exception e){throw new IllegalStateException(e);}}
    private static void capture(TutorialBookPanel panel,Path target)throws Exception{panel.doLayout();BufferedImage image=new BufferedImage(panel.getWidth(),panel.getHeight(),BufferedImage.TYPE_INT_RGB);Graphics2D g=image.createGraphics();panel.paint(g);g.dispose();ImageIO.write(image,"png",target.toFile());}
    private static java.util.List<JButton> buttons(Container panel){java.util.List<JButton> result=new java.util.ArrayList<>();for(Component c:panel.getComponents()){if(!c.isVisible())continue;if(c instanceof JButton b&&b.isEnabled())result.add(b);else if(c instanceof Container child)result.addAll(buttons(child));}return result;}
    private static void click(Container panel,String label){JButton button=buttons(panel).stream().filter(b->b.getText().equals(label)).findFirst().orElseThrow(()->new AssertionError("Missing button: "+label));button.doClick(0);}
    private static void clickPrefix(Container panel,String label){JButton button=buttons(panel).stream().filter(b->b.getText().startsWith(label)).findFirst().orElseThrow(()->new AssertionError("Missing button: "+label));button.doClick(0);}
    private static void clickChoice(TutorialBookPanel panel,int index){Container exercise=(Container)panel.getComponent(0);java.util.List<JButton> choices=java.util.Arrays.stream(exercise.getComponents()).filter(c->c instanceof JButton b&&b.isVisible()&&!b.getText().equals("REPEAT EXERCISE")).map(c->(JButton)c).toList();choices.get(index).doClick(0);}
    private static void practiceTest(){TutorialSession s=new TutorialSession();int checks=0;
        int[][] actions={{0,1,2},{0,1,2},{0,0,0},{0,0},{0,0},{0,0},{0,1,0,0},{0,1,2},{1,1,0,0},{0,0,0,0,0,1,0,0,1,0,0,0,1,0}};
        for(int chapter=0;chapter<10;chapter++){s.reset(chapter);for(int choice:actions[chapter]){check(s.choose(choice),"chapter "+chapter+" step "+s.step()+": "+s.feedback());checks++;}check(s.complete(),"chapter "+chapter+" complete");checks++;check(!s.choose(0),"no duplicate action after completion");checks++;}
        s.reset(0);check(s.choose(0),"inspect");check(!s.choose(0)&&s.step()==1,"no duplicate card");checks+=2;
        s.reset(2);check(!s.selectTile(new Point(-1,0)),"outside board");checks++;
        s.reset(4);check(!s.selectTile(s.position()),"cannot move before roll");check(s.choose(0)&&s.moves()==7&&!s.reachable().isEmpty(),"validated reachable tiles");check(!s.selectTile(new Point(-1,0)),"reject outside tile");check(s.choose(0)&&s.complete()&&!s.takeMovement().isEmpty(),"valid movement path");checks+=4;
        s.reset(5);check(s.choose(0)&&!s.currentRoom().isBlank(),"passage resolves destination");check(s.choose(0)&&s.complete(),"suggestion after passage");checks+=2;
        s.reset(6);check(!s.choose(1)&&s.step()==0,"reject wrong guided suspect");check(s.choose(0)&&s.choose(1)&&!s.choose(1),"reject wrong suggestion room");checks+=2;
        s.reset(7);check(!s.choose(3)&&s.step()==0,"unknown evidence not excluded");checks++;
        s.reset(8);check(s.choose(0)&&s.choose(0)&&s.choose(1)&&!s.choose(0)&&s.step()==0&&!s.complete(),"wrong accusation resets only training case");checks++;
        s.reset(9);for(int i=0;i<actions[9].length-2;i++)check(s.choose(actions[9][i]),"guided setup");check(s.choose(0)&&!s.choose(1)&&s.step()==0&&!s.complete(),"wrong guided accusation resets");checks++;
        System.out.println("[ OK ] "+checks+" field exercise checks passed.");
    }
    private static void progressTest() throws Exception {Preferences node=Preferences.userRoot().node("deusto-handbook-mock-"+java.util.UUID.randomUUID());try{TutorialProgressStore a=new TutorialProgressStore(node);a.visit(7);a.complete(2);a.complete(2);a.complete(9);a.flush();TutorialProgressStore b=new TutorialProgressStore(node);check(b.chapter()==7&&b.completedCount()==2&&b.isComplete(2)&&b.isComplete(9),"persistence round trip");b.reset();b.flush();TutorialProgressStore c=new TutorialProgressStore(node);check(c.chapter()==0&&c.completedCount()==0,"reset persistence");System.out.println("[ OK ] Tutorial progress persistence and reset passed.");}finally{node.removeNode();Preferences.userRoot().flush();}}
    private static void liveTest() throws Exception {
        TutorialBookRenderer renderer=new TutorialBookRenderer();
        JFrame[] window=new JFrame[1];TutorialBookPanel[] book=new TutorialBookPanel[1];
        SwingUtilities.invokeAndWait(()->{window[0]=new JFrame();book[0]=new TutorialBookPanel(renderer,window[0]::dispose,true,false);window[0].setContentPane(book[0]);window[0].setSize(1152,720);window[0].setVisible(true);book[0].setOpened(true);book[0].skipOpening();});
        try {
            SwingUtilities.invokeAndWait(()->click(book[0],"SUSPECT"));awaitButton(book[0],"WEAPON");
            SwingUtilities.invokeAndWait(()->click(book[0],"WEAPON"));awaitButton(book[0],"LOCATION");
            SwingUtilities.invokeAndWait(()->click(book[0],"LOCATION"));awaitComplete(book[0],1);
            SwingUtilities.invokeAndWait(()->book[0].goTo(4));awaitTurn(book[0],4);
            SwingUtilities.invokeAndWait(()->click(book[0],"ROLL THE DICE"));awaitButton(book[0],"SELECT ROOM TILE");
            SwingUtilities.invokeAndWait(()->click(book[0],"SELECT ROOM TILE"));awaitComplete(book[0],2);awaitButton(book[0],"REPEAT EXERCISE");
            SwingUtilities.invokeAndWait(()->book[0].goTo(0));awaitTurn(book[0],0);
            SwingUtilities.invokeAndWait(()->{book[0].turn(1);check(book[0].isTurning(),"live turn starts");book[0].turn(1);book[0].turn(-1);});
            awaitTurn(book[0],1);
            SwingUtilities.invokeAndWait(()->{book[0].turn(-1);check(book[0].isTurning(),"reverse starts");});
            awaitTurn(book[0],0);
            SwingUtilities.invokeAndWait(()->{book[0].turn(1);book[0].getActionMap().get("close").actionPerformed(new ActionEvent(book[0],0,"escape"));book[0].getActionMap().get("close").actionPerformed(new ActionEvent(book[0],0,"escape"));check(!window[0].isDisplayable()&&!book[0].isTurning(),"close during animation");});
            System.out.println("[ OK ] Live Swing: card flip, dice callback, movement, animation, rapid input, reverse and close passed.");
        }finally{SwingUtilities.invokeAndWait(()->window[0].dispose());}
    }
    private static void awaitButton(TutorialBookPanel panel,String label)throws Exception{await(()->buttons(panel).stream().anyMatch(b->b.getText().equals(label)),"Button "+label);}
    private static void awaitComplete(TutorialBookPanel panel,int count)throws Exception{await(()->panel.completedChapters()==count,"Completed chapter count "+count);}
    private static void await(java.util.function.BooleanSupplier condition,String message)throws Exception{long end=System.nanoTime()+6_000_000_000L;boolean[] done={false};while(System.nanoTime()<end){SwingUtilities.invokeAndWait(()->done[0]=condition.getAsBoolean());if(done[0])return;Thread.sleep(25);}throw new AssertionError(message);}
    private static void awaitTurn(TutorialBookPanel panel,int page) throws Exception {
        long end=System.nanoTime()+4_000_000_000L;boolean[] done={false};
        while(System.nanoTime()<end){SwingUtilities.invokeAndWait(()->done[0]=!panel.isTurning()&&panel.currentPage()==page);if(done[0])return;Thread.sleep(25);}
        throw new AssertionError("Animation did not settle on page "+page);
    }
    private static void mouse(TutorialBookPanel panel,int id,int x,int y){panel.dispatchEvent(new MouseEvent(panel,id,System.currentTimeMillis(),id==MouseEvent.MOUSE_DRAGGED?MouseEvent.BUTTON1_DOWN_MASK:0,x,y,1,false,id==MouseEvent.MOUSE_DRAGGED?MouseEvent.NOBUTTON:MouseEvent.BUTTON1));}
    private static void check(boolean valid,String message){if(!valid)throw new AssertionError(message);}
}
