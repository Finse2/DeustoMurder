package Networking.packets;

import Networking.common.Packet;
import Networking.common.PacketType;
import game.replay.PublicReplay;
import java.util.ArrayList;
import java.util.List;

/** Explicit public allowlist: never carries a Game, Player, Card, hand, or private packet. */
public final class SpectatorSnapshotPacket extends Packet {
    private static final long serialVersionUID=1L;
    public static final int LIVE=0, DENIED=1, FINISHED=2;
    private final int status,currentId,seconds;
    private final String matchId;
    private final int[] ids,xs,ys;
    private final String[] names;
    private final boolean[] eliminated;
    public SpectatorSnapshotPacket(int status,String matchId,int currentId,int seconds,List<PublicReplay.Piece> pieces){
        super(PacketType.SPECTATOR_SNAPSHOT);this.status=status;this.matchId=matchId;this.currentId=currentId;this.seconds=Math.max(0,seconds);
        int n=pieces.size();if(n>PublicReplay.MAX_PLAYERS)throw new IllegalArgumentException("Too many pieces");
        ids=new int[n];xs=new int[n];ys=new int[n];names=new String[n];eliminated=new boolean[n];
        for(int i=0;i<n;i++){var p=pieces.get(i);ids[i]=p.id();xs[i]=p.x();ys[i]=p.y();names[i]=p.name();eliminated[i]=p.eliminated();}
    }
    public int status(){return status;}
    public int seconds(){return Math.max(0,seconds);}
    public String matchId(){return matchId;}
    public PublicReplay.Frame publicFrame(){
        if(status!=LIVE||matchId==null||ids==null||xs==null||ys==null||names==null||eliminated==null)throw new IllegalArgumentException("No live snapshot");
        int n=ids.length;if(n<1||n>PublicReplay.MAX_PLAYERS||xs.length!=n||ys.length!=n||names.length!=n||eliminated.length!=n)throw new IllegalArgumentException("Malformed public roster");
        List<PublicReplay.Piece> pieces=new ArrayList<>(n);
        for(int i=0;i<n;i++)pieces.add(new PublicReplay.Piece(ids[i],names[i],xs[i],ys[i],eliminated[i]));
        return new PublicReplay.Frame(PublicReplay.Event.OTHER,-1,currentId,pieces);
    }
}
