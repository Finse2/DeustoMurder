package ui.replay;

import Networking.common.Packet;
import Networking.common.PacketType;
import Networking.packets.SpectatorRequestPacket;
import Networking.packets.SpectatorSnapshotPacket;
import game.replay.PublicReplay;
import model.board.BoardFactory;
import model.board.RawRoom;
import ui.noir.NoirDialog;
import ui.noir.NoirTheme;
import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.*;
import java.util.List;

/** A dedicated watcher transport. No ordinary Client and no game-action methods. */
public final class LiveSpectatorDialog extends NoirDialog {
    private volatile Socket connection;
    private volatile boolean closing;
    private final PublicReplay replay=new PublicReplay();
    private PublicReplay.Frame current;
    private String matchId;
    private final JLabel status=new JLabel("Connecting to public match feed...");
    private final JTextArea players=new JTextArea(8,20);
    private final BoardPanel board=new BoardPanel();
    private final JButton review=new JButton("REVIEW OBSERVED MATCH");
    private final SwingWorker<Void,SpectatorSnapshotPacket> worker;
    private static final Color[] COLORS={new Color(213,174,103),new Color(93,169,211),new Color(222,108,116),new Color(137,197,135),new Color(177,145,215),new Color(219,180,158)};
    private final RawRoom[] rooms=BoardFactory.createRawRooms();
    private LiveSpectatorDialog(Window owner,String host,int port){
        super(owner,"LIVE SPECTATOR","Public board only — no private evidence",Dialog.ModalityType.APPLICATION_MODAL);
        JPanel root=new JPanel(new BorderLayout(12,12));root.setBackground(NoirTheme.PANEL);root.setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        status.setForeground(NoirTheme.GOLD);root.add(status,BorderLayout.NORTH);root.add(board,BorderLayout.CENTER);
        players.setEditable(false);players.setLineWrap(true);players.setWrapStyleWord(true);players.setBackground(NoirTheme.SURFACE);players.setForeground(NoirTheme.TEXT);root.add(new JScrollPane(players),BorderLayout.EAST);
        JPanel buttons=new JPanel(new FlowLayout(FlowLayout.CENTER));buttons.setOpaque(false);review.setEnabled(false);review.addActionListener(e->ReplayDialog.show(this,replay.snapshot()));
        JButton close=new JButton("STOP WATCHING");close.addActionListener(e->dispose());buttons.add(review);buttons.add(close);root.add(buttons,BorderLayout.SOUTH);setBody(root);setSize(920,690);setMinimumSize(new Dimension(560,440));setLocationRelativeTo(owner);
        worker=new SwingWorker<>(){
            @Override protected Void doInBackground() throws Exception {
                try(Socket socket=new Socket()){
                    connection=socket;if(closing)return null;
                    socket.connect(new InetSocketAddress(host,port),5000);socket.setSoTimeout(6000);socket.setTcpNoDelay(true);
                    try(ObjectOutputStream out=new ObjectOutputStream(socket.getOutputStream())){
                        out.flush();try(ObjectInputStream in=new ObjectInputStream(socket.getInputStream())){
                            in.setObjectInputFilter(LiveSpectatorDialog::filter);
                            while(!isCancelled()&&!closing){
                                out.writeObject(new SpectatorRequestPacket());out.flush();out.reset();
                                Object reply=in.readObject();if(!(reply instanceof SpectatorSnapshotPacket snapshot)||snapshot.getPacketType()!=PacketType.SPECTATOR_SNAPSHOT)throw new IOException("Unexpected spectator response");
                                if(snapshot.status()==SpectatorSnapshotPacket.LIVE)snapshot.publicFrame();
                                publish(snapshot);if(snapshot.status()!=SpectatorSnapshotPacket.LIVE)break;
                                Thread.sleep(500);
                            }
                        }
                    }
                }finally{connection=null;}return null;
            }
            @Override protected void process(List<SpectatorSnapshotPacket> chunks){
                if(closing)return;for(var snapshot:chunks)applySnapshot(snapshot);
            }
            @Override protected void done(){
                if(closing)return;try{get();}catch(Exception e){status.setText("Connection ended or server does not support spectators.");}
                review.setEnabled(!replay.snapshot().isEmpty());
            }
        };
        worker.execute();
    }
    private static ObjectInputFilter.Status filter(ObjectInputFilter.FilterInfo info){
        if(info.depth()>8||info.arrayLength()>32)return ObjectInputFilter.Status.REJECTED;
        Class<?> c=info.serialClass();if(c==null)return ObjectInputFilter.Status.UNDECIDED;
        return c==SpectatorSnapshotPacket.class||c==Packet.class||c==PacketType.class||c==Enum.class||c==String.class||c==int[].class||c==boolean[].class||c==String[].class
                ?ObjectInputFilter.Status.ALLOWED:ObjectInputFilter.Status.REJECTED;
    }
    public static void connect(Window owner){
        JTextField host=new JTextField("127.0.0.1"),port=new JTextField("5000");JPanel form=new JPanel(new GridLayout(0,2,8,8));form.add(new JLabel("Server address"));form.add(host);form.add(new JLabel("Port"));form.add(port);
        if(JOptionPane.showConfirmDialog(owner,form,"Watch live match",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        int p;try{p=Integer.parseInt(port.getText().strip());if(p<1||p>65535||host.getText().isBlank())throw new IllegalArgumentException();}catch(IllegalArgumentException ex){JOptionPane.showMessageDialog(owner,"Enter a valid server address and port.");return;}
        new LiveSpectatorDialog(owner,host.getText().strip(),p).open();
    }
    private void applySnapshot(SpectatorSnapshotPacket snapshot){
        if(snapshot.status()==SpectatorSnapshotPacket.DENIED){status.setText("Spectating unavailable: host disabled it, no match, or capacity reached.");return;}
        if(snapshot.status()==SpectatorSnapshotPacket.FINISHED){status.setText("Match ended. Public snapshots can now be reviewed.");if(current!=null)replay.record(PublicReplay.Event.FINISHED,-1,-1,current.pieces());return;}
        if(snapshot.status()!=SpectatorSnapshotPacket.LIVE)return;
        if(matchId==null)matchId=snapshot.matchId();if(!matchId.equals(snapshot.matchId()))return;
        current=snapshot.publicFrame();replay.record(current.event(),current.actorId(),current.currentId(),current.pieces());
        status.setText("LIVE  |  Public board  |  Turn time: "+snapshot.seconds()+" s");
        StringBuilder text=new StringBuilder("DETECTIVES\n\n");for(var p:current.pieces())text.append(p.id()==current.currentId()?"> ":"  ").append(p.name()).append(p.eliminated()?" [OUT]":" ("+p.x()+", "+p.y()+")").append('\n');players.setText(text.toString());board.repaint();
    }
    @Override public void dispose(){closing=true;if(worker!=null)worker.cancel(true);Socket s=connection;if(s!=null)try{s.close();}catch(IOException ignored){}super.dispose();}
    private final class BoardPanel extends JPanel{
        BoardPanel(){setBackground(new Color(32,24,22));}
        @Override protected void paintComponent(Graphics graphics){super.paintComponent(graphics);Graphics2D g=(Graphics2D)graphics.create();try{
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            double tile=Math.min((getWidth()-20.0)/PublicReplay.WIDTH,(getHeight()-20.0)/PublicReplay.HEIGHT);if(tile<=1)return;
            g.translate((getWidth()-tile*PublicReplay.WIDTH)/2,(getHeight()-tile*PublicReplay.HEIGHT)/2);
            g.setColor(new Color(68,58,50));g.fillRect(0,0,(int)(tile*PublicReplay.WIDTH),(int)(tile*PublicReplay.HEIGHT));g.setColor(new Color(89,77,65));
            for(int x=0;x<=PublicReplay.WIDTH;x++)g.drawLine((int)(x*tile),0,(int)(x*tile),(int)(PublicReplay.HEIGHT*tile));for(int y=0;y<=PublicReplay.HEIGHT;y++)g.drawLine(0,(int)(y*tile),(int)(PublicReplay.WIDTH*tile),(int)(y*tile));
            for(RawRoom room:rooms){int[] a=room.area();int x=(int)(a[0]*tile),y=(int)(a[1]*tile),w=(int)(a[2]*tile),h=(int)(a[3]*tile);g.setColor(new Color(107,83,60));g.fillRect(x,y,w,h);g.setColor(NoirTheme.GOLD);g.drawRect(x,y,w,h);g.setFont(new Font("SansSerif",Font.PLAIN,Math.max(7,(int)(tile*.45))));Shape clip=g.getClip();g.clipRect(x,y,w,h);g.drawString(room.name(),x+3,y+Math.max(9,(int)tile));g.setClip(clip);}
            if(current!=null){int i=0;for(var p:current.pieces()){Color color=COLORS[i++%COLORS.length];if(p.eliminated())continue;int d=Math.max(5,(int)(tile*.8)),x=(int)((p.x()+.5)*tile-d/2.0),y=(int)((p.y()+.5)*tile-d/2.0);g.setColor(color);g.fillOval(x,y,d,d);g.setColor(p.id()==current.currentId()?Color.WHITE:Color.BLACK);g.setStroke(new BasicStroke(p.id()==current.currentId()?2:1));g.drawOval(x,y,d,d);}}
        }finally{g.dispose();}}
    }
}
