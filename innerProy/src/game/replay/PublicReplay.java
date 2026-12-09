package game.replay;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Read-only public snapshots; deliberately contains no card, theory, hand or solution type. */
public final class PublicReplay {
    private static final int MAGIC=0x444D5250, VERSION=1;
    public static final int MAX_FRAMES=20000, MAX_PLAYERS=6, WIDTH=23, HEIGHT=22;
    public enum Event { START, RESUMED, TURN, DICE, MOVE, PASSAGE, SUGGESTION, REFUTATION, ACCUSATION, ELIMINATION, TIMEOUT, FINISHED, OTHER }
    public record Piece(int id,String name,int x,int y,boolean eliminated){
        public Piece{
            name=Objects.requireNonNull(name);if(name.length()>128||name.isBlank())throw new IllegalArgumentException("Invalid name");
            if(!eliminated&&(x<0||y<0||x>=WIDTH||y>=HEIGHT))throw new IllegalArgumentException("Invalid position");
        }
    }
    public record Frame(Event event,int actorId,int currentId,List<Piece> pieces){
        public Frame{
            Objects.requireNonNull(event);pieces=List.copyOf(pieces);
            if(pieces.isEmpty()||pieces.size()>MAX_PLAYERS||pieces.stream().map(Piece::id).distinct().count()!=pieces.size())throw new IllegalArgumentException("Invalid roster");
        }
    }
    private final ArrayList<Frame> frames=new ArrayList<>();
    public synchronized void record(Event event,int actorId,int currentId,List<Piece> pieces){
        if(frames.size()>=MAX_FRAMES)return;
        Frame f=new Frame(event,actorId,currentId,pieces);
        if(frames.isEmpty()||!frames.getLast().equals(f))frames.add(f);
    }
    public synchronized List<Frame> snapshot(){return List.copyOf(frames);}
    public static void write(Path path,List<Frame> frames)throws IOException{
        frames=List.copyOf(frames);if(frames.isEmpty()||frames.size()>MAX_FRAMES)throw new IOException("Invalid replay size");
        Path target=path.toAbsolutePath(),parent=target.getParent();Files.createDirectories(parent);
        Path temporary=Files.createTempFile(parent,"dmr-",".tmp");
        try{
            try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temporary)))){
                out.writeInt(MAGIC);out.writeInt(VERSION);out.writeInt(frames.size());
                for(Frame f:frames){out.writeUTF(f.event.name());out.writeInt(f.actorId);out.writeInt(f.currentId);out.writeInt(f.pieces.size());
                    for(Piece p:f.pieces){out.writeInt(p.id);out.writeUTF(p.name);out.writeInt(p.x);out.writeInt(p.y);out.writeBoolean(p.eliminated);}}
            }
            try{Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException e){Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temporary);}
    }
    public static List<Frame> read(Path path)throws IOException{
        if(Files.size(path)>32L*1024*1024)throw new IOException("Replay is too large");
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))){
            if(in.readInt()!=MAGIC||in.readInt()!=VERSION)throw new IOException("Unsupported replay format");
            int count=in.readInt();if(count<1||count>MAX_FRAMES)throw new IOException("Invalid frame count");
            ArrayList<Frame> frames=new ArrayList<>(count);
            for(int i=0;i<count;i++){
                Event event=Event.valueOf(in.readUTF());int actor=in.readInt(),current=in.readInt(),n=in.readInt();
                if(n<1||n>MAX_PLAYERS)throw new IOException("Invalid roster count");
                List<Piece> pieces=new ArrayList<>();for(int j=0;j<n;j++)pieces.add(new Piece(in.readInt(),in.readUTF(),in.readInt(),in.readInt(),in.readBoolean()));
                frames.add(new Frame(event,actor,current,pieces));
            }
            if(in.read()!=-1)throw new IOException("Unexpected trailing data");return List.copyOf(frames);
        }catch(IllegalArgumentException e){throw new IOException("Invalid replay data",e);}
    }
}
