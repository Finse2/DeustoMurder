package ui.tutorial;

import java.util.prefs.Preferences;
import java.util.prefs.BackingStoreException;

/** Dedicated tutorial preferences; never touches profile or match storage. */
public final class TutorialProgressStore {
    private static final int MASK=(1<<10)-1;
    private final Preferences preferences;
    private int chapter, completed;
    public TutorialProgressStore(boolean persistent){this(persistent?defaultNode():null);}
    public TutorialProgressStore(Preferences node){Preferences p=node;try{if(p!=null){chapter=Math.max(0,Math.min(9,p.getInt("chapter",0)));completed=p.getInt("completed",0)&MASK;}}catch(SecurityException|IllegalStateException e){p=null;}preferences=p;}
    private static Preferences defaultNode(){try{return Preferences.userNodeForPackage(TutorialProgressStore.class).node("handbook-v1");}catch(SecurityException|IllegalStateException e){return null;}}
    public int chapter(){return chapter;} public boolean isComplete(int page){return page>=0&&page<10&&(completed&(1<<page))!=0;} public int completedCount(){return Integer.bitCount(completed);}
    public void visit(int page){if(page<0||page>=10)throw new IllegalArgumentException("Invalid chapter");chapter=page;write();}
    public void complete(int page){if(page<0||page>=10)throw new IllegalArgumentException("Invalid chapter");completed|=1<<page;write();}
    public void reset(){chapter=completed=0;write();}
    private void write(){if(preferences!=null)try{preferences.putInt("chapter",chapter);preferences.putInt("completed",completed);}catch(SecurityException|IllegalStateException ignored){}}
    public void flushAsync(){if(preferences!=null)java.util.concurrent.CompletableFuture.runAsync(this::flush);}
    public void flush(){if(preferences!=null)try{preferences.flush();}catch(BackingStoreException|SecurityException|IllegalStateException ignored){}}
}
