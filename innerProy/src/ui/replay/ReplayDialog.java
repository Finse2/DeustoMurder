package ui.replay;

import game.replay.PublicReplay;
import game.replay.PublicReplay.Frame;
import game.replay.PublicReplay.Piece;
import model.board.BoardFactory;
import model.board.RawRoom;
import ui.noir.NoirDialog;
import ui.noir.NoirTheme;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Isolated playback: never constructs Game, Player, Client, or a live action controller. */
public final class ReplayDialog extends NoirDialog {
    private final List<Frame> frames;
    private final JSlider slider;
    private final JLabel title=new JLabel("",SwingConstants.CENTER);
    private final JButton play=new JButton("PLAY");
    private final JTextArea roster=new JTextArea(8,19);
    private final BoardPreview board=new BoardPreview();
    private final Timer timer=new Timer(650,e->advance());
    private final RawRoom[] rooms=BoardFactory.createRawRooms();
    private static final Color[] COLORS={new Color(213,174,103),new Color(93,169,211),new Color(222,108,116),new Color(137,197,135),new Color(177,145,215),new Color(219,180,158)};
    private ReplayDialog(Window owner,List<Frame> frames){
        super(owner,"PUBLIC MATCH REPLAY","Read-only investigation playback",Dialog.ModalityType.APPLICATION_MODAL);
        this.frames=List.copyOf(frames);slider=new JSlider(0,frames.size()-1,0);
        JPanel root=new JPanel(new BorderLayout(10,10));root.setBackground(NoirTheme.PANEL);root.setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        title.setForeground(NoirTheme.GOLD);root.add(title,BorderLayout.NORTH);
        roster.setEditable(false);roster.setBackground(NoirTheme.SURFACE);roster.setForeground(NoirTheme.TEXT);roster.setLineWrap(true);roster.setWrapStyleWord(true);
        root.add(new JScrollPane(roster),BorderLayout.EAST);root.add(board,BorderLayout.CENTER);
        JPanel controls=new JPanel(new BorderLayout(8,8));controls.setOpaque(false);controls.add(slider,BorderLayout.NORTH);
        JPanel buttons=new JPanel(new FlowLayout(FlowLayout.CENTER));buttons.setOpaque(false);
        JButton prev=new JButton("PREVIOUS"),next=new JButton("NEXT"),save=new JButton("SAVE REPLAY"),close=new JButton("CLOSE");
        JComboBox<String> speed=new JComboBox<>(new String[]{"0.5x","1x","2x","4x"});speed.setSelectedIndex(1);
        speed.addActionListener(e->timer.setDelay(new int[]{1300,650,325,163}[speed.getSelectedIndex()]));
        slider.addChangeListener(e->updateFrame());prev.addActionListener(e->slider.setValue(slider.getValue()-1));next.addActionListener(e->slider.setValue(slider.getValue()+1));
        play.addActionListener(e->{if(timer.isRunning())pause();else{if(slider.getValue()==slider.getMaximum())slider.setValue(0);timer.start();play.setText("PAUSE");}});
        save.addActionListener(e->save(this,frames));close.addActionListener(e->dispose());
        for(JComponent c:new JComponent[]{prev,play,next,speed,save,close})buttons.add(c);
        controls.add(buttons,BorderLayout.CENTER);root.add(controls,BorderLayout.SOUTH);setBody(root);
        timer.setCoalesce(true);setSize(940,720);setMinimumSize(new Dimension(560,440));setLocationRelativeTo(owner);updateFrame();
    }
    public static void show(Window owner,List<Frame> frames){
        if(frames==null||frames.isEmpty()){JOptionPane.showMessageDialog(owner,"No replay events recorded.");return;}
        new ReplayDialog(owner,frames).open();
    }
    private static JFileChooser chooser(){JFileChooser c=new JFileChooser();c.setFileFilter(new FileNameExtensionFilter("DeustoMurder replay (*.dmreplay)","dmreplay"));return c;}
    public static void openArchive(Window owner){
        JFileChooser c=chooser();if(c.showOpenDialog(owner)!=JFileChooser.APPROVE_OPTION)return;
        Path path=c.getSelectedFile().toPath();new SwingWorker<List<Frame>,Void>(){
            @Override protected List<Frame> doInBackground() throws IOException{return PublicReplay.read(path);}
            @Override protected void done(){try{if(owner==null||owner.isDisplayable())show(owner,get());}catch(Exception e){JOptionPane.showMessageDialog(owner,"Unable to open replay: "+e.getMessage());}}
        }.execute();
    }
    private static void save(Window owner,List<Frame> frames){
        JFileChooser c=chooser();if(c.showSaveDialog(owner)!=JFileChooser.APPROVE_OPTION)return;
        Path path=c.getSelectedFile().toPath();if(!path.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".dmreplay"))path=Path.of(path+".dmreplay");
        if(java.nio.file.Files.exists(path)&&JOptionPane.showConfirmDialog(owner,"Replace existing replay?","Save replay",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        Path target=path;new SwingWorker<Void,Void>(){
            @Override protected Void doInBackground()throws IOException{PublicReplay.write(target,frames);return null;}
            @Override protected void done(){try{get();JOptionPane.showMessageDialog(owner,"Replay saved.");}catch(Exception e){JOptionPane.showMessageDialog(owner,"Unable to save replay: "+e.getMessage());}}
        }.execute();
    }
    private void advance(){if(slider.getValue()>=slider.getMaximum())pause();else slider.setValue(slider.getValue()+1);}
    private void pause(){timer.stop();play.setText("PLAY");}
    private void updateFrame(){Frame f=frames.get(slider.getValue());title.setText((slider.getValue()+1)+" / "+frames.size()+"   |   "+f.event()+"   |   "+name(f,f.actorId()));
        StringBuilder text=new StringBuilder("DETECTIVES\n\n");for(Piece p:f.pieces())text.append(p.id()==f.currentId()?"> ":"  ").append(p.name()).append(p.eliminated()?" [OUT]":" ("+p.x()+", "+p.y()+")").append('\n');
        roster.setText(text.toString());board.repaint();}
    private String name(Frame f,int id){return f.pieces().stream().filter(p->p.id()==id).map(Piece::name).findFirst().orElse("System");}
    @Override public void dispose(){timer.stop();super.dispose();}
    private final class BoardPreview extends JPanel{
        BoardPreview(){setBackground(new Color(32,24,22));}
        @Override protected void paintComponent(Graphics graphics){super.paintComponent(graphics);Graphics2D g=(Graphics2D)graphics.create();try{
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            double tile=Math.min((getWidth()-20.0)/PublicReplay.WIDTH,(getHeight()-20.0)/PublicReplay.HEIGHT);if(tile<=1)return;
            g.translate((getWidth()-tile*PublicReplay.WIDTH)/2,(getHeight()-tile*PublicReplay.HEIGHT)/2);
            g.setColor(new Color(68,58,50));g.fillRect(0,0,(int)(tile*PublicReplay.WIDTH),(int)(tile*PublicReplay.HEIGHT));
            g.setColor(new Color(89,77,65));for(int x=0;x<=PublicReplay.WIDTH;x++)g.drawLine((int)(x*tile),0,(int)(x*tile),(int)(PublicReplay.HEIGHT*tile));
            for(int y=0;y<=PublicReplay.HEIGHT;y++)g.drawLine(0,(int)(y*tile),(int)(PublicReplay.WIDTH*tile),(int)(y*tile));
            for(RawRoom room:rooms){int[] a=room.area();int x=(int)(a[0]*tile),y=(int)(a[1]*tile),w=(int)(a[2]*tile),h=(int)(a[3]*tile);g.setColor(new Color(107,83,60));g.fillRect(x,y,w,h);g.setColor(NoirTheme.GOLD);g.drawRect(x,y,w,h);
                g.setFont(new Font("SansSerif",Font.PLAIN,Math.max(7,(int)(tile*.45))));String label=room.name();Shape clip=g.getClip();g.clipRect(x,y,w,h);g.drawString(label,x+3,y+Math.max(9,(int)tile));g.setClip(clip);}
            Frame f=frames.get(slider.getValue());int i=0;for(Piece p:f.pieces()){Color color=COLORS[i++%COLORS.length];if(p.eliminated())continue;int d=Math.max(5,(int)(tile*.8)),x=(int)((p.x()+.5)*tile-d/2.0),y=(int)((p.y()+.5)*tile-d/2.0);g.setColor(color);g.fillOval(x,y,d,d);g.setColor(p.id()==f.currentId()?Color.WHITE:Color.BLACK);g.setStroke(new BasicStroke(p.id()==f.currentId()?2:1));g.drawOval(x,y,d,d);}
        }finally{g.dispose();}}
    }
}
