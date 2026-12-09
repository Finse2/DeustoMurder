package ui.match.inGameScreen;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/** Noninteractive, face-down-only animation; no game state is altered. */
final class OpeningDealOverlay extends JComponent {
    private static final int STEP=95, FLIGHT=420, INTRO=180;
    private final JLayeredPane layer;
    private final Supplier<Point> source, envelope, publicTarget;
    private final IntFunction<Point> playerTarget;
    private final List<Flight> flights;
    private final Runnable finished;
    private final TableEnvelope tableEnvelope;
    private final Timer timer;
    private long started;
    private boolean ended;
    private record Flight(int kind,int playerId) {}
    OpeningDealOverlay(JLayeredPane layer,List<Integer> players,int cardsPerPlayer,int publicCount,
                       Supplier<Point> source,Supplier<Point> envelope,Supplier<Point> publicTarget,
                       IntFunction<Point> playerTarget,TableEnvelope tableEnvelope,Runnable finished) {
        this.layer=layer; this.source=source; this.envelope=envelope; this.publicTarget=publicTarget;
        this.playerTarget=playerTarget; this.tableEnvelope=tableEnvelope; this.finished=finished;
        List<Flight> list=new ArrayList<>();
        for(int i=0;i<3;i++) list.add(new Flight(0,0));
        for(int round=0;round<cardsPerPlayer;round++) for(int id:players) list.add(new Flight(1,id));
        for(int i=0;i<publicCount;i++) list.add(new Flight(2,0));
        flights=List.copyOf(list);
        setOpaque(false); setName("table.openingDeal");
        timer=new Timer(16,e->{
            if(!layer.isShowing() || elapsed() >= INTRO + flights.size()*STEP+FLIGHT) cancel();
            else {
                double closing = Math.max(0, Math.min(1,(elapsed()-(INTRO+2*STEP+FLIGHT))/230.0));
                tableEnvelope.setOpening(1-closing);
                setBounds(0,0,layer.getWidth(),layer.getHeight()); repaint();
            }
        });
        timer.setCoalesce(true);
    }
    void start() {
        setBounds(0,0,layer.getWidth(),layer.getHeight());
        layer.add(this,Integer.valueOf(250)); tableEnvelope.setOpening(1); started=System.nanoTime(); timer.start(); repaint();
    }
    void cancel() {
        if(ended) return; ended=true; timer.stop(); tableEnvelope.setOpening(0); layer.remove(this); layer.repaint(); finished.run();
    }
    private long elapsed() {return (System.nanoTime()-started)/1_000_000L;}
    @Override public boolean contains(int x,int y){return false;}
    private Point inside(Point p) {
        int mx=Math.min(32,getWidth()/2),my=Math.min(40,getHeight()/2);
        if(p==null) return new Point(getWidth()/2,getHeight()/2);
        return new Point(Math.max(mx,Math.min(getWidth()-mx,p.x)),Math.max(my,Math.min(getHeight()-my,p.y)));
    }
    @Override protected void paintComponent(Graphics graphics) {
        if(started==0) return;
        Graphics2D g=(Graphics2D)graphics.create();
        try {
            TableEnvelope.quality(g); long t=elapsed(); Point from=inside(source.get());
            int remaining=0; for(int i=0;i<flights.size();i++) if(t<INTRO+i*STEP) remaining++;
            for(int i=Math.min(3,remaining)-1;i>=0;i--) TableEnvelope.cardBack(g,from.x+i*2,from.y+i*2,.68,-.08);
            for(int i=0;i<flights.size();i++) {
                double f=(t-INTRO-i*STEP)/(double)FLIGHT;
                if(f<0||f>1) continue;
                Flight flight=flights.get(i);
                Point to=inside(switch(flight.kind()) {case 0->envelope.get();case 1->playerTarget.apply(flight.playerId());default->publicTarget.get();});
                double eased=f*f*(3-2*f), arc=Math.sin(Math.PI*f);
                double x=from.x+(to.x-from.x)*eased, y=from.y+(to.y-from.y)*eased-arc*30;
                TableEnvelope.cardBack(g,x,y,.68+.14*arc,(i%2==0?1:-1)*.35*arc);
            }
            String label="DEALING THE EVIDENCE";g.setFont(new Font("Georgia",Font.BOLD,13));
            int w=g.getFontMetrics().stringWidth(label)+24;
            g.setColor(new Color(23,18,19,220));g.fillRoundRect((getWidth()-w)/2,8,w,28,10,10);
            g.setColor(TableEnvelope.GOLD);TableEnvelope.centered(g,label,getWidth()/2.0,27);
        } finally {g.dispose();}
    }
}
