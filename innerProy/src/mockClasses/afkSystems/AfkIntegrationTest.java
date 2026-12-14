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

/**
 * Represents the AFK integration test.
 */
public class AfkIntegrationTest {
  /**
   * Checks the value or state handled by this method.
   *
   * @param b b (<code>boolean</code>)
   * @param msg msg (<code>String</code>)
   */
  static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
  /**
   * Performs the wait for operation.
   *
   * @param b b (<code>BooleanSupplier</code>)
   * @throws Exception if the operation reports this exception
   */
  static void waitFor(BooleanSupplier b) throws Exception {long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(!b.getAsBoolean()){if(System.nanoTime()>end)throw new AssertionError("Timeout");Thread.sleep(10);}}
  /**
   * Returns the result of the field operation.
   *
   * @param n n (<code>String</code>)
   * @return the resulting <code>Field</code> value
   * @throws Exception if the operation reports this exception
   */
  static Field field(String n)throws Exception{Field f=GameServer.class.getDeclaredField(n);f.setAccessible(true);return f;}
  /**
   * Returns the result of the current operation.
   *
   * @param s s (<code>GameServer</code>)
   * @return the resulting <code>int</code> value
   * @throws Exception if the operation reports this exception
   */
  static int current(GameServer s)throws Exception{synchronized(s){Game g=(Game)field("activeGame").get(s);return g==null?-1:g.getCurrentPlayer().getPlayerID();}}
  /**
   * Performs the expire operation.
   *
   * @param s s (<code>GameServer</code>)
   * @throws Exception if the operation reports this exception
   */
  static void expire(GameServer s)throws Exception{synchronized(s){field("turnDeadlineNanos").setLong(s,System.nanoTime()-1);Method m=GameServer.class.getDeclaredMethod("tickTurnTimer",long.class);m.setAccessible(true);m.invoke(s,field("turnSequence").getLong(s));}}
  /**
   * Represents the l.
   * Implements <code>Client.Listener</code>.
   */
  static class L implements Client.Listener {/** ID stored as <code>int</code>. */ volatile int id=-1;/** Started stored as <code>boolean</code>. */ volatile boolean started;/** Kicked stored as <code>int</code>. */ volatile int kicked;/** Eliminated stored as <code>int</code>. */ volatile int eliminated=-1;/**
   * Handles the connected event.
   * Updates <code>this.id</code>.
   *
   * @param id ID (<code>int</code>)
   */
  public void onConnected(int id){this.id=id;}/**
   * Handles the game started event.
   * Updates <code>started</code>.
   */
  public void onGameStarted(){started=true;}/**
   * Handles the game action event.
   *
   * @param p p (<code>GameActionPacket</code>)
   */
  volatile int turn = -1;
  volatile boolean ended;
  public void onGameOverPacket(Networking.packets.GameOverPacket p) { ended = p.sessionEnded(); }
  public void onGameAction(GameActionPacket p){
    if (p.getActionType() == GameActionType.TURN_TIMER_UPDATE) turn = p.getPlayerID();
    if(p.getActionType()==GameActionType.PLAYER_KICKED_AFK)kicked=p.getX();if(p.getActionType()==GameActionType.PLAYER_ELIMINATED)eliminated=p.getPlayerID();} /**
   * Handles the error event.
   *
   * @param e e (<code>Exception</code>)
   */
  public void onError(Exception e){} }
  /**
   * Entry point for <code>AfkIntegrationTest</code>.
   *
   * @param args command-line arguments
   * @throws Exception if the operation reports this exception
   */
  public static void main(String[] args)throws Exception{
    AfkTracker t=new AfkTracker(3);t.beginTurn(1);check(t.finishTimedOutTurn(1)==1,"first");check(t.finishTimedOutTurn(1)==0,"duplicate");t.beginTurn(2);check(t.finishTimedOutTurn(2)==1,"independent");t.beginTurn(1);t.recordActivity(2);check(t.finishTimedOutTurn(1)==2,"wrong player");t.beginTurn(1);t.recordActivity(1);check(t.finishTimedOutTurn(1)==0,"reset");t.beginTurn(1);check(t.finishTimedOutTurn(1)==1,"reset counter");t.beginTurn(1);check(t.finishTimedOutTurn(1)==2,"second");t.beginTurn(1);check(t.finishTimedOutTurn(1)==3,"third");t.reset();t.beginTurn(1);check(t.finishTimedOutTurn(1)==1,"match reset");System.out.println("PASS tracker");
    UUID hostId=UUID.randomUUID();GameServer s=new GameServer(0,hostId,java.util.random.RandomGenerator.getDefault(),true);Thread server=new Thread(s::start);server.setDaemon(true);server.start();waitFor(s::isRunning);int port=s.getPort();L hl=new L(),gl=new L(),jl=new L();Client h=new Client("127.0.0.1",port,hl),g=new Client("127.0.0.1",port,gl),j=new Client("127.0.0.1",port,jl);
    try{h.connectAsHost(s.hostTicket(),"Host","PC",hostId,null);waitFor(()->hl.id>0);g.connect("Guest","PC",UUID.randomUUID());j.connect("Other","PC",UUID.randomUUID());waitFor(()->s.getRegisteredPlayerCount()==3 && hl.id>0 && gl.id>0 && jl.id>0);h.startGame();waitFor(()->hl.started&&gl.started&&jl.started);
      waitFor(()->hl.turn>0 && gl.turn>0 && jl.turn>0);
      int hostTimeouts=0;
      for(int i=0;i<12 && hostTimeouts<3;i++){
        int id=current(s);waitFor(()->(id==hl.id?hl:id==gl.id?gl:jl).turn==id);if(id==hl.id){expire(s);hostTimeouts++;}else{Client active=id==gl.id?g:j;active.sendGameAction(GameActionType.ROLL_DICE,0,0);active.sendGameAction(GameActionType.END_TURN,0,0);waitFor(()->{try{return current(s)!=id;}catch(Exception e){throw new RuntimeException(e);}});}
      }
      waitFor(()->hl.kicked==3&&!h.isConnected()&&gl.eliminated==hl.id&&jl.eliminated==hl.id);check(s.isRunning(),"host stopped server");check(g.isConnected()&&j.isConnected(),"guests disconnected");check(current(s)!=hl.id,"host still current");check(s.getRegisteredPlayerCount()==2,"host still registered");System.out.println("PASS host kicked; guests remain connected; turn advances");
      int first=current(s);waitFor(()->(first==gl.id?gl:jl).turn==first);Client current=first==gl.id?g:j;current.sendGameAction(GameActionType.ROLL_DICE,0,0);current.sendGameAction(GameActionType.END_TURN,0,0);waitFor(()->{try{return current(s)!=first;}catch(Exception e){throw new RuntimeException(e);}});System.out.println("PASS guests can play after kick");
      int investigator = current(s);
      waitFor(() -> (investigator == gl.id ? gl : jl).turn == investigator);
      mockClasses.NetworkMatchIntegrationMock.solveMatch(investigator == gl.id ? g : j, investigator);
      waitFor(()->gl.ended && jl.ended);
      System.out.println("PASS guests receive final results with main-menu destination");
      g.disconnect();j.disconnect();waitFor(()->!s.isRunning());System.out.println("PASS detached server shuts down when guests leave");
    }finally{h.disconnect();g.disconnect();j.disconnect();s.stop();}
  }
}
