package ui.tutorial;

import game.tutorial.TutorialSession;
import model.board.RawRoom;
import ui.noir.NoirTheme;
import ui.noir.MenuAnimationClock;
import java.awt.image.BufferedImage;
import ui.match.PlayerMovementAnimator;
import ui.match.inGameScreen.DiceRollPanel;
import ui.SoundEffect;
import ui.settings.SettingsManager;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Point2D;
import java.util.List;
import java.util.Set;

/** Live controls on the right-hand paper page; independent of the real match UI. */
final class TutorialExercisePanel extends JPanel {
    /** Paper stored as <code>Color</code>. */
    private static final Color PAPER=new Color(222,203,165), INK=new Color(54,35,29), FADED=new Color(112,82,59);
    /** Session stored as <code>TutorialSession</code>. */
    private final TutorialSession session;
    /** Renderer stored as <code>TutorialBookRenderer</code>. */
    private final TutorialBookRenderer renderer;
    /** Store stored as <code>TutorialProgressStore</code>. */
    private final TutorialProgressStore store;
    /** Changed stored as <code>Runnable</code>. */
    private final Runnable changed;
    /** Motion stored as <code>boolean</code>. */
    private final boolean motion,sound;
    /** Heading stored as <code>JLabel</code>. */
    private final JLabel heading=new JLabel(), progress=new JLabel(), result=new JLabel("",SwingConstants.CENTER);
    /** Instruction stored as <code>JTextArea</code>. */
    private final JTextArea instruction=area(), feedback=area();
    /** Choices stored as <code>ExerciseButton[]</code>. */
    private final ExerciseButton[] choices=new ExerciseButton[4];
    /** Card clock stored as <code>MenuAnimationClock.Subscription</code>. */
    private final MenuAnimationClock.Subscription cardClock=MenuAnimationClock.subscribe(this::cardTick);
    /** Flipping stored as <code>int</code>. */
    private int flipping=-1; /** Flip started stored as <code>long</code>. */ private long flipStarted,stampStarted; /** Flip progress stored as <code>double</code>. */ private double flipProgress,stampProgress=1;
    /** Stamping stored as <code>boolean</code>. */
    private boolean stamping;
    /** Restart stored as <code>JButton</code>. */
    private final JButton restart=button("REPEAT EXERCISE");
    /** Map stored as <code>BoardPreview</code>. */
    private final BoardPreview map=new BoardPreview();
    /** Stage stored as <code>JPanel</code>. */
    private final JPanel stage=new JPanel(null);
    /** Animator stored as <code>PlayerMovementAnimator</code>. */
    private final PlayerMovementAnimator animator=new PlayerMovementAnimator();
    /** Dice stored as <code>DiceRollPanel</code>. */
    private DiceRollPanel dice;
    /** Animated stored as <code>Point2D.Double</code>. */
    private Point2D.Double animated;
    /** Busy stored as <code>boolean</code>. */
    private boolean busy;
    /** Hover stored as <code>String</code>. */
    private String hover="";
    /** Chapter stored as <code>int</code>. */
    private int chapter=-1;
    /**
     * Creates a new <code>TutorialExercisePanel</code>.
     *
     * @param renderer renderer (<code>TutorialBookRenderer</code>)
     * @param session session (<code>TutorialSession</code>)
     * @param store store (<code>TutorialProgressStore</code>)
     * @param motion motion (<code>boolean</code>)
     * @param sound sound (<code>boolean</code>)
     * @param changed changed (<code>Runnable</code>)
     */
    TutorialExercisePanel(TutorialBookRenderer renderer,TutorialSession session,TutorialProgressStore store,boolean motion,boolean sound,Runnable changed){
        this.renderer=renderer;this.session=session;this.store=store;this.motion=motion;this.sound=sound;this.changed=changed;
        setLayout(null);setOpaque(false);setDoubleBuffered(true);heading.setForeground(INK);progress.setForeground(FADED);result.setForeground(INK);
        stage.setOpaque(false);stage.add(map);add(stage);add(heading);add(progress);add(instruction);add(result);add(feedback);add(restart);
        for(int i=0;i<choices.length;i++){final int id=i;choices[i]=new ExerciseButton("");choices[i].addActionListener(e->choose(id));add(choices[i]);}
        restart.addActionListener(e->{stop();session.reset(chapter);update();});getAccessibleContext().setAccessibleName("Interactive field exercise");setVisible(false);
    }
    /**
     * Shows the chapter.
     *
     * @param page page (<code>int</code>)
     */
    void showChapter(int page){if(chapter!=page){stop();chapter=page;session.reset(page);}update();setVisible(true);}
    /**
     * Performs the deactivate operation.
     */
    void deactivate(){if(!isVisible()&&!busy)return;stop();setVisible(false);}
    /**
     * Resets the value or state handled by this method.
     */
    void reset(){stop();chapter=-1;}
    /**
     * Stops the value or state handled by this method.
     */
    private void stop(){cardClock.stop();flipping=-1;flipProgress=0;stamping=false;stampProgress=1;animator.stop();animated=null;busy=false;removeDice();}
    /**
     * Removes the dice.
     */
    private void removeDice(){if(dice!=null){dice.setOnRollComplete(null);stage.remove(dice);dice=null;stage.revalidate();stage.repaint();}}
    /**
     * Performs the choose operation.
     *
     * @param i i (<code>int</code>)
     */
    private void choose(int i){if(busy)return;if(session.display()==TutorialSession.Display.CARDS&&motion&&isShowing()){busy=true;flipping=i;flipStarted=System.nanoTime();flipProgress=0;update();cardClock.start();return;}if(session.rollAction()&&motion&&isShowing()){busy=true;removeDice();dice=new DiceRollPanel();for(MouseListener l:dice.getMouseListeners())dice.removeMouseListener(l);dice.setFocusable(false);stage.add(dice);DiceRollPanel startedDice=dice;dice.setOnRollComplete((a,b)->SwingUtilities.invokeLater(()->{if(!busy||dice!=startedDice||!isVisible())return;busy=false;removeDice();apply(i);}));update();dice.playServerRoll(3,4);return;}apply(i);}
    /**
     * Performs the card tick operation.
     */
    private void cardTick(){if(!isShowing()){cardClock.stop();return;}if(stamping){stampProgress=Math.min(1,(System.nanoTime()-stampStarted)/500_000_000.0);if(stampProgress>=1){stamping=false;cardClock.stop();}repaint();return;}if(flipping<0){cardClock.stop();return;}flipProgress=Math.min(1,(System.nanoTime()-flipStarted)/400_000_000.0);choices[flipping].repaint();if(flipProgress>=1){int selected=flipping;flipping=-1;cardClock.stop();busy=false;apply(selected);}}
    /**
     * Applies the value or state handled by this method.
     *
     * @param i i (<code>int</code>)
     */
    private void apply(int i){boolean was=session.complete();boolean accepted=session.choose(i);finishAction(was,accepted);}
    /**
     * Performs the tile operation.
     *
     * @param point point (<code>Point</code>)
     */
    private void tile(Point point){if(busy)return;boolean was=session.complete();boolean accepted=session.selectTile(point);finishAction(was,accepted);}
    /**
     * Finishes the action.
     *
     * @param was was (<code>boolean</code>)
     * @param accepted accepted (<code>boolean</code>)
     */
    private void finishAction(boolean was,boolean accepted){
        if(accepted&&sound&&!SettingsManager.getInstance().isMuted())SoundEffect.playClick();
        record(was);List<Point> path=session.takeMovement();if(motion&&isShowing()&&path.size()>1){busy=true;animated=new Point2D.Double(path.getFirst().x,path.getFirst().y);update();animator.animate(path,p->{animated=p;map.repaint();},()->{animated=null;busy=false;update();});}else{update();}
    }
    /**
     * Records the value or state handled by this method.
     *
     * @param was was (<code>boolean</code>)
     */
    private void record(boolean was){if(!was&&session.complete()){store.complete(chapter);changed.run();if(motion&&isShowing()){stamping=true;stampProgress=0;stampStarted=System.nanoTime();cardClock.start();}}}
    /**
     * Updates the value or state handled by this method.
     */
    private void update(){if(chapter<0)return;heading.setText(session.complete()?(chapter==9?"CASE SOLVED":"COMPLETED"):"Field exercise");progress.setText(String.format("TRAINING / %02d    ·    %d/%d%s",chapter+1,session.step(),session.total(),store.isComplete(chapter)?"    ·    COMPLETED":""));instruction.setText(session.instruction());feedback.setText(busy?"Action in progress...":session.feedback());
        boolean showMap=session.display()==TutorialSession.Display.MAP||animated!=null;map.setVisible(showMap&&dice==null);if(dice!=null)dice.setVisible(true);stage.setVisible(showMap||dice!=null);
        result.setVisible(!stage.isVisible());result.setText(switch(session.display()){case CARDS->"CLASSIFIED EVIDENCE";case DICE->session.step()>0&&chapter==3?"3 + 4  =  7":"TWO TRAINING DICE";case NOTES->"DEDUCTION / CASE NOTES";case THEORY->"CONFIDENTIAL THEORY";case DOSSIER->chapter==9?"YOU ARE READY, DETECTIVE":"FIELD REPORT FILED";default->"";});
        List<TutorialSession.Choice> list=session.choices();for(int i=0;i<choices.length;i++){boolean visible=i<list.size();choices[i].setVisible(visible);if(visible){var c=list.get(i);choices[i].setText((c.used()?"✓  ":"")+c.label());choices[i].card=session.display()==TutorialSession.Display.CARDS;choices[i].revealed=c.used()||session.chapter()==0;choices[i].setToolTipText(c.label());choices[i].setEnabled(!busy&&!c.used());}}restart.setEnabled(!busy);doLayout();repaint();}
    /**
     * Performs the do layout operation.
     */
    @Override public void doLayout(){int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;float s=Math.min(w/520f,h/596f);int m=Math.max(6,Math.round(15*s)),inner=w-2*m;heading.setFont(titleFont(Math.max(15,30*s)));heading.setBounds(m,Math.round(17*s),inner,Math.round(36*s));progress.setFont(NoirTheme.SUBTITLE_FONT.deriveFont(Math.max(8,12*s)));progress.setBounds(m,Math.round(58*s),inner,Math.round(23*s));instruction.setFont(NoirTheme.BODY_FONT.deriveFont(Math.max(10,17*s)));instruction.setBounds(m,Math.round(88*s),inner,Math.round(97*s));stage.setBounds(m,Math.round(190*s),inner,Math.round(275*s));map.setBounds(0,0,inner,stage.getHeight());if(dice!=null)dice.setBounds(0,0,inner,stage.getHeight());result.setFont(titleFont(Math.max(12,21*s)));result.setBounds(m,Math.round(205*s),inner,Math.round(55*s));
        int count=session.choices().size();boolean board=stage.isVisible();int y=Math.round((board?465:280)*s);int gap=Math.max(3,Math.round(6*s)),bh=Math.max(23,Math.round((board?34:58)*s));int cols=board||count>2?2:1, bw=(inner-(cols-1)*gap)/cols;
        boolean cards=session.display()==TutorialSession.Display.CARDS&&!session.complete();if(cards){cols=Math.max(1,count);gap=Math.max(6,Math.round(10*s));bw=(inner-(cols-1)*gap)/cols;y=Math.round(282*s);bh=Math.round(152*s);if(count==1)bw=Math.min(inner,Math.round(220*s));}
        for(int i=0;i<choices.length;i++){JButton b=choices[i];b.setFont(NoirTheme.BODY_FONT.deriveFont(Font.BOLD,Math.max(9,14*s)));b.setBounds(cards&&count==1?(w-bw)/2:m+(i%cols)*(bw+gap),y+(i/cols)*(bh+gap),count==1&&!cards?inner:bw,bh);}
        feedback.setFont(NoirTheme.BODY_FONT.deriveFont(Math.max(9,13*s)));feedback.setBounds(m,Math.round((board?505:448)*s),inner,Math.round((board?53:102)*s));restart.setFont(NoirTheme.SUBTITLE_FONT.deriveFont(Math.max(8,11*s)));restart.setBounds(m,Math.round(558*s),inner,Math.max(21,Math.round(29*s)));}
    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setPaint(new GradientPaint(0,0,new Color(228,211,179),getWidth(),getHeight(),PAPER));g.fillRoundRect(0,0,getWidth(),getHeight(),7,7);g.setColor(new Color(133,99,65,125));g.drawRoundRect(0,0,getWidth()-1,getHeight()-1,7,7);int y=(int)(getHeight()*0.14);g.drawLine(10,y,getWidth()-10,y);int bw=getWidth()-20;g.setColor(new Color(112,82,59,45));g.fillRoundRect(10,y+2,bw,3,3,3);g.setColor(NoirTheme.GOLD.darker());g.fillRoundRect(10,y+2,(int)(bw*session.step()/(double)session.total()),3,3,3);if(session.complete()&&chapter>=0){int w=getWidth()/2,h=getHeight()/8;double cx=getWidth()/2.0,cy=getHeight()*.56;
        if(chapter==9){int fw=(int)(getWidth()*.73),fh=(int)(getHeight()*.23),fx=(getWidth()-fw)/2,fy=(int)(cy-fh/2.0);g.setPaint(new GradientPaint(fx,fy,new Color(199,171,122),fx+fw,fy+fh,new Color(156,119,76)));g.fillRoundRect(fx,fy,fw,fh,9,9);g.setColor(FADED);g.drawRoundRect(fx,fy,fw,fh,9,9);g.drawRoundRect(fx+7,fy+7,fw-14,fh-14,6,6);}
        double p=stampProgress,scale=1+.28*Math.pow(1-p,2);g.translate(cx,cy);g.rotate(-.07);g.scale(scale,scale);g.setComposite(AlphaComposite.SrcOver.derive((float)Math.min(1,p*2+.05)));g.setColor(new Color(115,66,34,205));g.setStroke(new BasicStroke(2));g.drawRoundRect(-w/2,-h/2,w,h,7,7);g.drawRoundRect(-w/2+4,-h/2+4,w-8,h-8,5,5);g.setFont(titleFont(Math.max(12,getWidth()/22f)));String t=chapter==9?"CASE SOLVED":"COMPLETED";g.drawString(t,-g.getFontMetrics().stringWidth(t)/2,g.getFontMetrics().getAscent()/3);}}finally{g.dispose();}}
    /**
     * Returns the result of the area operation.
     *
     * @return the resulting <code>JTextArea</code> value
     */
    private static JTextArea area(){JTextArea a=new JTextArea();a.setEditable(false);a.setFocusable(false);a.setOpaque(false);a.setForeground(INK);a.setLineWrap(true);a.setWrapStyleWord(true);a.setBorder(null);return a;}
    /**
     * Returns the result of the button operation.
     *
     * @param text text (<code>String</code>)
     * @return the resulting <code>JButton</code> value
     */
    private JButton button(String text){JButton b=new ExerciseButton(text);b.setBackground(NoirTheme.DARK_CRIMSON);b.setForeground(NoirTheme.TEXT);b.setOpaque(false);b.setContentAreaFilled(false);b.setFocusPainted(false);b.setBorderPainted(false);b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));return b;}
    /**
     * Returns the result of the title font operation.
     *
     * @param size size (<code>float</code>)
     * @return the resulting <code>Font</code> value
     */
    private static Font titleFont(float size){Font f=NoirTheme.TITLE_FONT;return (f.getFamily().equals(Font.DIALOG)?new Font(Font.SERIF,Font.BOLD,18):f).deriveFont(size);}
    /**
     * Represents the exercise button.
     * Extends <code>JButton</code>.
     */
    private final class ExerciseButton extends JButton {
        /** Card stored as <code>boolean</code>. */
        boolean card,revealed;
        /**
         * Creates a new <code>ExerciseButton</code>.
         *
         * @param text text (<code>String</code>)
         */
        ExerciseButton(String text){super(text);setOpaque(false);setContentAreaFilled(false);setBorderPainted(false);setFocusPainted(false);setRolloverEnabled(true);setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));}
        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);int w=getWidth(),h=getHeight();if(w<4||h<4)return;boolean active=flipping>=0&&choices[flipping]==this,face=revealed||active&&flipProgress>=.5,hot=getModel().isRollover()&&isEnabled();if(active){g.translate(w/2.0,0);g.scale(Math.max(.04,Math.abs(Math.cos(Math.PI*flipProgress))),1);g.translate(-w/2.0,0);}String label=getText().replace("✓  ","").replace("INSPECT ","").replace("REVEAL PRIVATE CARD","PRIVATE REFUTATION");String name=label.split(" / ")[0];BufferedImage image=renderer.artwork(name);Color base=NoirTheme.DARK_CRIMSON;if(card&&(label.contains("WEAPON")||label.contains("Tiza")||label.contains("Machete")))base=NoirTheme.WEAPON_CARD;else if(card&&(label.contains("LOCATION")||label.contains("PUBLIC")))base=NoirTheme.LOCATION_CARD;
            g.setColor(new Color(54,35,29,60));g.fillRoundRect(3,4,w-4,h-4,9,9);g.setPaint(new GradientPaint(0,0,hot?base.brighter():base,0,h,NoirTheme.BACKGROUND));g.fillRoundRect(0,0,w-4,h-5,8,8);g.setColor(hot||hasFocus()?new Color(245,208,139):NoirTheme.GOLD);g.drawRoundRect(0,0,w-5,h-6,8,8);if(card){g.drawRoundRect(6,6,w-17,h-18,5,5);if(face&&image!=null){int aw=w-20,ah=h-48;g.drawImage(image,10,10,aw,ah,null);}else{g.setStroke(new BasicStroke(1.3f));int r=Math.min(w/4,h/5),cx=(w-4)/2,cy=h/2-9;g.drawOval(cx-r,cy-r,2*r,2*r);g.drawOval(cx-r+4,cy-r+4,2*r-8,2*r-8);g.setFont(titleFont(Math.max(15,r)));g.drawString(face?"✓":"?",cx-g.getFontMetrics().stringWidth(face?"✓":"?")/2,cy+g.getFontMetrics().getAscent()/3);}String caption=face?name:session.chapter()==1?(label.contains("PUBLIC")?"PUBLIC CLUE":"PRIVATE CARD"):session.chapter()==0?label:"INSPECT EVIDENCE";drawFit(g,caption,w,h-17,Math.max(10,w/11f));}else{drawFit(g,getText(),w,(h+g.getFontMetrics().getAscent())/2-2,Math.max(9,getFont().getSize2D()));}if(!isEnabled()&&!active&&!face){g.setColor(new Color(0,0,0,80));g.fillRoundRect(0,0,w-4,h-5,8,8);}
        }finally{g.dispose();}}
        /**
         * Draws the fit.
         *
         * @param g graphics context used for rendering
         * @param value value (<code>String</code>)
         * @param width width (<code>int</code>)
         * @param y y (<code>int</code>)
         * @param size size (<code>float</code>)
         */
        private void drawFit(Graphics2D g,String value,int width,int y,float size){Font f=titleFont(size);while(size>8&&g.getFontMetrics(f).stringWidth(value)>width-16){size-=.5f;f=f.deriveFont(size);}g.setFont(f);g.setColor(NoirTheme.TEXT);g.drawString(value,(width-g.getFontMetrics().stringWidth(value))/2,y);}
    }
    /**
     * Represents the board preview.
     * Extends <code>JComponent</code>.
     */
    private final class BoardPreview extends JComponent {
        /**
         * Creates a new <code>BoardPreview</code>.
         */
        BoardPreview(){setToolTipText("Training board: gold cells mark legal destinations or entrances");getAccessibleContext();MouseAdapter mouse=new MouseAdapter(){@Override public void mouseMoved(MouseEvent e){Point p=cell(e);String name=p==null?null:session.areaAt(p);hover=name==null?"":name;setToolTipText(name==null?"Corridor / entrance":name);repaint();}@Override public void mouseExited(MouseEvent e){hover="";repaint();}@Override public void mouseClicked(MouseEvent e){if(SwingUtilities.isLeftMouseButton(e)){Point p=cell(e);if(p!=null)tile(p);}}};addMouseListener(mouse);addMouseMotionListener(mouse);}
        /**
         * Returns the result of <code>Math.min</code>.
         *
         * @return the resulting <code>double</code> value
         */
        private double cellSize(){return Math.min((getWidth()-8)/23.0,(getHeight()-25)/22.0);}
        /**
         * Returns the result of the cell operation.
         *
         * @param e event supplied by the caller
         * @return the resulting <code>Point</code> value
         */
        private Point cell(MouseEvent e){double s=cellSize();if(s<=0)return null;double x=(e.getX()-(getWidth()-23*s)/2)/s,y=(e.getY()-2)/s;return x>=0&&y>=0&&x<23&&y<22?new Point((int)x,(int)y):null;}
        /** Cached board stored as <code>BufferedImage</code>. */
        private BufferedImage cachedBoard;
        /**
         * Returns the result of the board image operation.
         *
         * @return the resulting <code>BufferedImage</code> value
         */
        private BufferedImage boardImage(){if(cachedBoard!=null)return cachedBoard;int tile=32;BufferedImage image=new BufferedImage(23*tile,22*tile,BufferedImage.TYPE_INT_RGB);Graphics2D g=image.createGraphics();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.scale(tile,tile);for(int y=0;y<22;y++)for(int x=0;x<23;x++){Point p=new Point(x,y);g.setColor(session.blocked(p)?new Color(94,70,53):new Color(195,180,148));g.fillRect(x,y,1,1);g.setColor(new Color(85,62,43,105));g.setStroke(new BasicStroke(.035f));g.draw(new java.awt.geom.Rectangle2D.Double(x,y,1,1));if(session.entrance(p)){g.setColor(new Color(175,133,64));g.fill(new java.awt.geom.Rectangle2D.Double(x+.12,y+.12,.76,.76));}}
            for(RawRoom room:session.rooms()){int[] a=room.area();BufferedImage art=renderer.artwork(room.name());if(art!=null){Shape clip=g.getClip();java.awt.geom.Area mask=new java.awt.geom.Area(new Rectangle(a[0],a[1],a[2],a[3]));for(Point ignored:room.ignoredPoints())mask.subtract(new java.awt.geom.Area(new Rectangle(ignored.x,ignored.y,1,1)));g.clip(mask);g.drawImage(art,a[0],a[1],a[2],a[3],null);g.setColor(new Color(20,12,8,90));g.fillRect(a[0],a[1],a[2],a[3]);g.setClip(clip);}g.setColor(new Color(237,218,180));g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,1).deriveFont(.78f));String label=room.name();if(label.length()>13)label=label.substring(0,12)+"…";g.drawString(label,(float)(a[0]+a[2]/2.0-g.getFontMetrics().stringWidth(label)/2.0),(float)(a[1]+a[3]/2.0));}
        }finally{g.dispose();}cachedBoard=image;return image;}
        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override protected void paintComponent(Graphics graphics){double s=cellSize();if(s<=0)return;Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.translate((getWidth()-23*s)/2,2);g.scale(s,s);g.drawImage(boardImage(),0,0,23,22,null);for(Point point:session.reachable()){g.setColor(new Color(246,196,85,200));g.fill(new java.awt.geom.Rectangle2D.Double(point.x+.1,point.y+.1,.8,.8));}if(!hover.isEmpty())for(RawRoom room:session.rooms())if(room.name().equals(hover)){int[] a=room.area();g.setColor(new Color(255,215,140));g.setStroke(new BasicStroke(.13f));g.drawRect(a[0],a[1],a[2],a[3]);break;}
            Point pos=session.position();double px=animated==null?pos.x:animated.x,py=animated==null?pos.y:animated.y;g.setColor(NoirTheme.DARK_CRIMSON);g.fill(new java.awt.geom.Ellipse2D.Double(px+.06,py+.06,.88,.88));g.setStroke(new BasicStroke(.13f));g.setColor(new Color(255,230,173));g.draw(new java.awt.geom.Ellipse2D.Double(px+.06,py+.06,.88,.88));
        }finally{g.dispose();}Graphics2D text=(Graphics2D)graphics.create();try{text.setFont(NoirTheme.BODY_FONT.deriveFont(Math.max(9,getWidth()/48f)));text.setColor(INK);String label=hover.isEmpty()?"Gold = entrance / legal tile · "+session.moves()+" moves":hover;text.drawString(label,4,getHeight()-4);}finally{text.dispose();}}
    }
}
