package mockClasses.afkSystems;
import Networking.Client;
import Networking.common.GameActionType;
import Networking.packets.GameActionPacket;
import Networking.server.AfkTracker;
import Networking.server.GameServer;
import game.core.Game;
import java.lang.reflect.*;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

public class AfkIntegrationTest {
  static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
  static void waitFor(BooleanSupplier b) throws Exception {long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(!b.getAsBoolean()){if(System.nanoTime()>end)throw new AssertionError("Timeout");Thread.sleep(10);}}
  static Field field(String n)throws Exception{Field f=GameServer.class.getDeclaredField(n);f.setAccessible(true);return f;}
  static int current(GameServer s)throws Exception{synchronized(s){Game g=(Game)field("activeGame").get(s);return g==null?-1:g.getCurrentPlayer().getPlayerID();}}
  static void expire(GameServer s)throws Exception{synchronized(s){field("turnDeadlineNanos").setLong(s,System.nanoTime()-1);Method m=GameServer.class.getDeclaredMethod("tickTurnTimer",long.class);m.setAccessible(true);m.invoke(s,field("turnSequence").getLong(s));}}
  static class L implements Client.Listener {volatile int id=-1;volatile boolean started;volatile int kicked;volatile int eliminated=-1;public void onConnected(int id){this.id=id;}public void onGameStarted(){started=true;}public void onGameAction(GameActionPacket p){if(p.getActionType()==GameActionType.PLAYER_KICKED_AFK)kicked=p.getX();if(p.getActionType()==GameActionType.PLAYER_ELIMINATED)eliminated=p.getPlayerID();} public void onError(Exception e){} }
  public static void main(String[] args)throws Exception{
    AfkTracker t=new AfkTracker(3);t.beginTurn(1);check(t.finishTimedOutTurn(1)==1,"first");check(t.finishTimedOutTurn(1)==0,"duplicate");t.beginTurn(2);check(t.finishTimedOutTurn(2)==1,"independent");t.beginTurn(1);t.recordActivity(2);check(t.finishTimedOutTurn(1)==2,"wrong player");t.beginTurn(1);t.recordActivity(1);check(t.finishTimedOutTurn(1)==0,"reset");t.beginTurn(1);check(t.finishTimedOutTurn(1)==1,"reset counter");t.beginTurn(1);check(t.finishTimedOutTurn(1)==2,"second");t.beginTurn(1);check(t.finishTimedOutTurn(1)==3,"third");t.reset();t.beginTurn(1);check(t.finishTimedOutTurn(1)==1,"match reset");System.out.println("PASS tracker");
    UUID hostId=UUID.randomUUID();GameServer s=new GameServer(0,hostId);Thread server=new Thread(s::start);server.setDaemon(true);server.start();waitFor(s::isRunning);int port=s.getPort();L hl=new L(),gl=new L(),jl=new L();Client h=new Client("127.0.0.1",port,hl),g=new Client("127.0.0.1",port,gl),j=new Client("127.0.0.1",port,jl);
    try{h.connect("Host","PC",hostId);g.connect("Guest","PC",UUID.randomUUID());j.connect("Other","PC",UUID.randomUUID());waitFor(()->s.getRegisteredPlayerCount()==3 && hl.id>0 && gl.id>0 && jl.id>0);h.startGame();waitFor(()->hl.started&&gl.started&&jl.started);
      int hostTimeouts=0;
      for(int i=0;i<12 && hostTimeouts<3;i++){
        int id=current(s);if(id==hl.id){expire(s);hostTimeouts++;}else{Client active=id==gl.id?g:j;active.sendGameAction(GameActionType.ROLL_DICE,0,0);active.sendGameAction(GameActionType.END_TURN,0,0);waitFor(()->{try{return current(s)!=id;}catch(Exception e){throw new RuntimeException(e);}});}
      }
      waitFor(()->hl.kicked==3&&!h.isConnected()&&gl.eliminated==hl.id&&jl.eliminated==hl.id);check(s.isRunning(),"host stopped server");check(g.isConnected()&&j.isConnected(),"guests disconnected");check(current(s)!=hl.id,"host still current");check(s.getRegisteredPlayerCount()==2,"host still registered");System.out.println("PASS host kicked; guests remain connected; turn advances");
      int first=current(s);Client current=first==gl.id?g:j;current.sendGameAction(GameActionType.ROLL_DICE,0,0);current.sendGameAction(GameActionType.END_TURN,0,0);waitFor(()->{try{return current(s)!=first;}catch(Exception e){throw new RuntimeException(e);}});System.out.println("PASS guests can play after kick");
      g.disconnect();j.disconnect();waitFor(()->!s.isRunning());System.out.println("PASS detached server shuts down when guests leave");
    }finally{h.disconnect();g.disconnect();j.disconnect();s.stop();}
  }
}
