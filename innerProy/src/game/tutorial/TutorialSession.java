package game.tutorial;

import game.accusations.AccusationValidator;
import game.core.GameSetup;
import game.turns.ServerMovementValidator;
import game.turns.TurnRules;
import model.*;
import model.board.BoardFactory;
import model.board.RawRoom;
import java.awt.Point;
import java.util.*;

/** A deliberately small training case. No match, network, profile or achievement service. */
// La sesión mantiene un jugador de entrenamiento y las colecciones de
// cartas del propio tutorial.
// El índice de capítulo y el paso determinan la interacción
// disponible.
// Los indicadores de avance no representan un resultado de una partida
// multijugador.
// Mantiene el estado de una sesión de aprendizaje separada de las partidas reales.
// Reutiliza la configuración del tablero y los validadores para enseñar las reglas existentes.
public final class TutorialSession {
    /** Chapters stored as <code>int</code>. */
    public static final int CHAPTERS=10, COLS=23, ROWS=22;
    /**
     * Enumerates the supported display.
     */
    public enum Display { /** Enumeration value for cards. */ CARDS, /** Enumeration value for map. */ MAP, /** Enumeration value for dice. */ DICE, /** Enumeration value for notes. */ NOTES, /** Enumeration value for theory. */ THEORY, /** Enumeration value for dossier. */ DOSSIER }
    /**
     * Represents the data record for choice.
     * @param label label (<code>String</code>)
     * @param used used (<code>boolean</code>)
     */
    public record Choice(String label, boolean used) {}
    /** Rooms stored as <code>RawRoom[]</code>. */
    private final RawRoom[] rooms=BoardFactory.createRawRooms();
    /** Validator stored as <code>ServerMovementValidator</code>. */
    private final ServerMovementValidator validator=new ServerMovementValidator();
    /** Actors stored as <code>List&lt;Actor&gt;</code>. */
    private final List<Actor> actors=GameSetup.createActors();
    /** Weapons stored as <code>List&lt;Weapon&gt;</code>. */
    private final List<Weapon> weapons=GameSetup.createWeapons();
    /** Crime rooms stored as <code>List&lt;Room&gt;</code>. */
    private final List<Room> crimeRooms=GameSetup.createRoomCards();
    /** Rules stored as <code>TurnRules</code>. */
    private final TurnRules rules=new TurnRules();
    /** Player stored as <code>Player</code>. */
    private final Player player=new Player(actors.get(0),new ArrayList<>(),1,"Training investigator");
    /** Accusation stored as <code>RawRoom</code>. */
    private final RawRoom accusation, crime, passage, other;
    /** Solution room stored as <code>Room</code>. */
    private final Room solutionRoom, excludedRoom;
    /** Start stored as <code>Point</code>. */
    private final Point start, crimePosition, accusationPosition;
    /** Solution stored as <code>List&lt;Card&gt;</code>. */
    private final List<Card> solution;
    /** Marks stored as <code>Set&lt;Integer&gt;</code>. */
    private final Set<Integer> marks=new LinkedHashSet<>();
    /** Blocked stored as <code>Set&lt;Point&gt;</code>. */
    private final Set<Point> blocked=new HashSet<>();
    /** Entrances stored as <code>Set&lt;Point&gt;</code>. */
    private final Set<Point> entrances=new HashSet<>();
    /** Reachable stored as <code>Set&lt;Point&gt;</code>. */
    private final Set<Point> reachable=new LinkedHashSet<>();
    /** Movement stored as <code>List&lt;Point&gt;</code>. */
    private List<Point> movement=List.of();
    /** Chapter stored as <code>int</code>. */
    private int chapter,step, moves, actorChoice=-1, weaponChoice=-1, roomChoice=-1;
    /** Complete stored as <code>boolean</code>. */
    private boolean complete;
    /** Feedback stored as <code>String</code>. */
    private String feedback="";
    /** Totals stored as <code>int[]</code>. */
    private final int[] totals={3,3,3,2,2,2,4,3,4,13};

    /**
     * Creates a new <code>TutorialSession</code>.
     */
    public TutorialSession(){
        accusation=Arrays.stream(rooms).filter(r->GameSetup.isAccusationRoom(r.name())).findFirst().orElseThrow();
        accusationPosition=new Point(accusation.playerPositions().getFirst());
        RawRoom selected=null;Point origin=null;
        // El constructor examina salas que dispongan de posiciones para
        // jugadores y que no sean la sala de acusación.
        // Comprueba distancias a partir de la geometría del tablero.
        // Si no encuentra una ruta de entrenamiento válida se informa mediante
        // una excepción.
        // Se busca una sala de práctica alcanzable según la geometría real del tablero.
        // La selección no depende exclusivamente de una posición fija para todos los diseños.
        for(RawRoom room:rooms){
            if(GameSetup.isAccusationRoom(room.name())||room.playerPositions().isEmpty())continue;
            Point pos=room.playerPositions().getFirst();player.getPiece().setPosition(pos.x,pos.y);
            if(validator.shortestDistance(player,List.of(player),accusationPosition.x,accusationPosition.y,7)<1)continue;
            for(Point[] entry:room.entrance())for(Point p:entry){
                player.getPiece().setPosition(p.x,p.y);
                if(validator.shortestDistance(player,List.of(player),pos.x,pos.y,7)>0){selected=room;origin=new Point(p);break;}
            }
            if(selected!=null)break;
        }
        if(selected==null)throw new IllegalStateException("No training route found on the current board");
        crime=selected;start=origin;crimePosition=new Point(crime.playerPositions().getFirst());
        other=Arrays.stream(rooms).filter(r->r!=crime&&!GameSetup.isAccusationRoom(r.name())).findFirst().orElseThrow();
        passage=Arrays.stream(rooms).filter(r->GameSetup.getSecretPassageDestination(r.name())!=null).findFirst().orElseThrow();
        solutionRoom=crimeRooms.stream().filter(r->r.getName().equalsIgnoreCase(crime.name())).findFirst().orElseThrow();
        excludedRoom=crimeRooms.stream().filter(r->r.getName().equalsIgnoreCase(other.name())).findFirst().orElseThrow();
        solution=List.of(actors.get(1),weapons.get(1),solutionRoom);
        for(RawRoom r:rooms){int[] a=r.area();for(int y=a[1];y<a[1]+a[3];y++)for(int x=a[0];x<a[0]+a[2];x++){Point p=new Point(x,y);if(!r.ignoredPoints().contains(p))blocked.add(p);}for(Point[] e:r.entrance())entrances.addAll(Arrays.asList(e));}
        reset(0);
    }
    /**
     * Resets the value or state handled by this method.
     *
     * @param chapter chapter (<code>int</code>)
     */
    public void reset(int chapter){if(chapter<0||chapter>=CHAPTERS)throw new IllegalArgumentException("Invalid chapter");this.chapter=chapter;step=moves=0;marks.clear();complete=false;actorChoice=weaponChoice=roomChoice=-1;feedback="";movement=List.of();reachable.clear();setPosition(chapter==5?passage.playerPositions().getFirst():chapter==6?crimePosition:chapter==8?accusationPosition:start);rules.beginTurn(roomAt(position()));if(chapter==6){rules.beginTurn(null);rules.registerDiceRoll();rules.registerMovement(crime.name(),false);} }
    /**
     * Returns the result of the chapter operation.
     * Reads <code>chapter</code>.
     *
     * @return the resulting <code>int</code> value
     */
    public int chapter(){return chapter;} /**
     * Returns the result of the step operation.
     * Reads <code>step</code>.
     *
     * @return the resulting <code>int</code> value
     */
    public int step(){return step;} /**
     * Returns the result of the total operation.
     *
     * @return the resulting <code>int</code> value
     */
    public int total(){return totals[chapter];} /**
     * Completes the value or state handled by this method.
     * Reads <code>complete</code>.
     *
     * @return the result of the check
     */
    public boolean complete(){return complete;} /**
     * Returns the result of the feedback operation.
     * Reads <code>feedback</code>.
     *
     * @return the resulting <code>String</code> value
     */
    public String feedback(){return feedback;}
    /**
     * Returns the result of <code>rooms.clone</code>.
     *
     * @return the resulting <code>RawRoom[]</code> value
     */
    public RawRoom[] rooms(){return rooms.clone();} /**
     * Returns the result of the position operation.
     *
     * @return the resulting <code>Point</code> value
     */
    public Point position(){return new Point(player.getPiece().getX(),player.getPiece().getY());}
    /**
     * Returns the result of <code>Set.copyOf</code>.
     *
     * @return the resulting <code>Set&lt;Point&gt;</code> value
     */
    public Set<Point> reachable(){return Set.copyOf(reachable);} /**
     * Returns the result of the moves operation.
     * Reads <code>moves</code>.
     *
     * @return the resulting <code>int</code> value
     */
    public int moves(){return moves;} /**
     * Returns the result of the target room operation.
     *
     * @return the resulting <code>String</code> value
     */
    public String targetRoom(){return chapter==9&&step>=10?accusation.name():crime.name();}
    /**
     * Returns the result of <code>rules.getCurrentRoom</code>.
     *
     * @return the resulting <code>String</code> value
     */
    public String currentRoom(){return rules.getCurrentRoom();} /**
     * Returns the result of the blocked operation.
     * Delegates to <code>blocked.contains</code>.
     *
     * @param p p (<code>Point</code>)
     * @return the result of the check
     */
    public boolean blocked(Point p){return blocked.contains(p);} /**
     * Returns the result of the entrance operation.
     * Delegates to <code>entrances.contains</code>.
     *
     * @param p p (<code>Point</code>)
     * @return the result of the check
     */
    public boolean entrance(Point p){return entrances.contains(p);}
    /**
     * Returns the result of <code>Set.copyOf</code>.
     *
     * @return the resulting <code>Set&lt;Integer&gt;</code> value
     */
    public Set<Integer> marks(){return Set.copyOf(marks);} /**
     * Returns the result of the take movement operation.
     *
     * @return the resulting <code>List&lt;Point&gt;</code> value
     */
    public List<Point> takeMovement(){List<Point> p=movement;movement=List.of();return p;}
    /**
     * Returns the result of the room at operation.
     *
     * @param p p (<code>Point</code>)
     * @return the resulting <code>String</code> value
     */
    public String roomAt(Point p){RawRoom r=validator.getRoomAt(p);return r==null?null:r.name();}
    /**
     * Returns the result of the area at operation.
     *
     * @param p p (<code>Point</code>)
     * @return the resulting <code>String</code> value
     */
    public String areaAt(Point p){for(RawRoom r:rooms){int[] a=r.area();if(p.x>=a[0]&&p.x<a[0]+a[2]&&p.y>=a[1]&&p.y<a[1]+a[3]&&!r.ignoredPoints().contains(p))return r.name();}return null;}
    /**
     * Returns the result of the display operation.
     *
     * @return the resulting <code>Display</code> value
     */
    public Display display(){if(complete)return Display.DOSSIER;return switch(chapter){case 0,1->Display.CARDS;case 2,4,5->Display.MAP;case 3->Display.DICE;case 6,8->Display.THEORY;case 7->Display.NOTES;case 9->switch(step){case 0,1,6->Display.CARDS;case 2,9->Display.DICE;case 3,10->Display.MAP;case 7,8->Display.NOTES;default->Display.THEORY;};default->throw new IllegalStateException();};}
    /**
     * Returns the result of the instruction operation.
     *
     * @return the resulting <code>String</code> value
     */
    public String instruction(){if(complete)return chapter==9?"YOU ARE READY, DETECTIVE. The training case is solved.":"Field exercise completed. Repeat it or continue to the next chapter.";return switch(chapter){
        case 0->"Open each of the three classified evidence categories.";
        case 1->"Inspect your two known cards and the public clue. None can be part of the solution.";
        case 2->switch(step){case 0->"Select a room on the board to inspect it.";case 1->"Select a marked entrance (gold square).";default->"Locate the final accusation room in the centre of the board.";};
        case 3->step==0?"Roll the two training dice. The fixed result teaches movement without luck.":"End your turn. Rolling is sufficient if no accusation is required.";
        case 4->step==0?"Roll the dice to reveal legal destinations.":"Select a gold destination inside "+crime.name()+". Other cells may be legal, but this exercise requires entering the room.";
        case 5->step==0?"Use the passage from "+passage.name()+" before rolling.":"A passage replaces the ordinary move. Make a suggestion in "+rules.getCurrentRoom()+".";
        case 6->switch(step){case 0->"Test the suspect "+actors.get(0).getName()+" to learn how a private refutation works.";case 1->"Choose a weapon.";case 2->"Choose your current room: "+crime.name()+".";default->"A rival holds a matching card. Inspect the private refutation.";};
        case 7->"Mark every known card as excluded. Do not mark the remaining candidate.";
        case 8->switch(step){case 0->"You are in the accusation room. Choose the suspect from the training evidence: "+actors.get(1).getName()+".";case 1->"Choose the weapon: "+weapons.get(1).getName()+".";case 2->"Choose the crime location: "+crime.name()+".";default->"Submit your theory. A wrong accusation eliminates the investigator; a correct one wins.";};
        case 9->switch(step){case 0->"Inspect your known weapon.";case 1->"Inspect your known room. This case has only two candidates per category.";case 2->"Roll the dice (3 + 4).";case 3->"Enter "+crime.name()+" through a legal entrance.";case 4->"Test the suspect "+actors.get(0).getName()+" in your suggestion.";case 5->"Choose the unknown weapon "+weapons.get(1).getName()+" and confirm the suggestion in your current room.";case 6->"Inspect the private refutation. The rival holds "+actors.get(0).getName()+".";case 7->"Exclude the known suspect and weapon from the case notes.";case 8->"Exclude the known room and finish your notes.";case 9->"End the previous turn and roll for the accusation room. The other investigator's turn is simulated.";case 10->"Move to the central accusation room using a legal destination.";case 11->"Select the remaining suspect and weapon.";default->"Select the remaining crime room and submit the accusation.";};
        default->"";};}
    /**
     * Returns the result of the choices operation.
     *
     * @return the resulting <code>List&lt;Choice&gt;</code> value
     */
    public List<Choice> choices(){if(complete)return List.of();return switch(chapter){
        case 0->markedChoices("SUSPECT","WEAPON","LOCATION");case 1->markedChoices(actors.get(0).getName()+" / PRIVATE",weapons.get(0).getName()+" / PRIVATE",other.name()+" / PUBLIC");
        case 2->List.of(new Choice(step==0?"Inspect a room":step==1?"Inspect an entrance":"Find accusation room",false));
        case 3->plain(step==0?"ROLL THE DICE":"END TURN");case 4->plain(step==0?"ROLL THE DICE":"SELECT ROOM TILE");case 5->plain(step==0?"USE SECRET PASSAGE":"SUGGEST IN "+rules.getCurrentRoom());
        case 6->switch(step){case 0->plain(actors.get(0).getName(),actors.get(1).getName());case 1->plain(weapons.get(0).getName(),weapons.get(1).getName());case 2->plain(crime.name(),other.name());default->plain("INSPECT PRIVATE CARD");};
        case 7->markedChoices(actors.get(0).getName()+" / KNOWN",weapons.get(0).getName()+" / KNOWN",other.name()+" / KNOWN",actors.get(1).getName()+" / UNKNOWN");
        case 8->switch(step){case 0->plain(actors.get(0).getName(),actors.get(1).getName());case 1->plain(weapons.get(0).getName(),weapons.get(1).getName());case 2->plain(crime.name(),other.name());default->plain("SUBMIT ACCUSATION");};
        case 9->switch(step){case 0->plain("INSPECT "+weapons.get(0).getName());case 1->plain("INSPECT "+other.name());case 2->plain("ROLL THE DICE");case 3,10->plain("SELECT ROOM TILE");case 4->plain(actors.get(0).getName(),actors.get(1).getName());case 5->plain(weapons.get(0).getName(),weapons.get(1).getName());case 6->plain("REVEAL PRIVATE CARD");case 7->plain("EXCLUDE "+actors.get(0).getName(),"EXCLUDE "+weapons.get(0).getName(),"EXCLUDE "+actors.get(1).getName());case 8->plain("EXCLUDE "+other.name(),"EXCLUDE "+crime.name());case 9->plain("NEXT TURN / ROLL");case 11->plain(actors.get(0).getName()+" / "+weapons.get(0).getName(),actors.get(1).getName()+" / "+weapons.get(1).getName(),actors.get(1).getName()+" / "+weapons.get(0).getName(),actors.get(0).getName()+" / "+weapons.get(1).getName());default->plain(crime.name(),other.name());};default->List.of();};}
    /**
     * Returns the result of the plain operation.
     *
     * @param labels labels (<code>String[]</code>)
     * @return the resulting <code>List&lt;Choice&gt;</code> value
     */
    private List<Choice> plain(String... labels){return Arrays.stream(labels).map(s->new Choice(s,false)).toList();}
    /**
     * Returns the result of the marked choices operation.
     *
     * @param labels labels (<code>String[]</code>)
     * @return the resulting <code>List&lt;Choice&gt;</code> value
     */
    private List<Choice> markedChoices(String... labels){List<Choice> list=new ArrayList<>();for(int i=0;i<labels.length;i++)list.add(new Choice(labels[i],marks.contains(i)));return List.copyOf(list);}
    /**
     * Returns the result of the reject operation.
     *
     * @param message message (<code>String</code>)
     * @return the result of the check
     */
    private boolean reject(String message){feedback=message;return false;}
    /**
     * Returns the result of the advance operation.
     *
     * @param message message (<code>String</code>)
     * @return the result of the check
     */
    private boolean advance(String message){feedback=message;if(++step>=total())complete=true;return true;}
    // reset limpia las marcas, elecciones, mensajes y desplazamientos del
    // capítulo.
    // La posición inicial se adapta al contenido que se quiere enseñar.
    // El método display selecciona la representación de cartas, mapa,
    // dados, notas, teoría o dossier según el estado de aprendizaje.
    // La interacción de los dados solo se activa en los pasos que necesitan una tirada.
    // El resto de la navegación conserva la secuencia prevista para cada capítulo.
    /**
     * Rolls the action.
     *
     * @return the result of the check
     */
    public boolean rollAction(){return !complete&&((chapter==3||chapter==4)&&step==0||chapter==9&&(step==2||step==9));}
    /**
     * Returns the result of the choose operation.
     *
     * @param index index (<code>int</code>)
     * @return the result of the check
     */
    public boolean choose(int index){if(complete||index<0||index>=choices().size())return false;feedback="";
        switch(chapter){
            case 0,1,7:{if(chapter==7&&index==3)return reject("An unknown card is not evidence. Keep it as a candidate.");if(!marks.add(index))return reject("Already recorded. Inspect another card.");return advance(chapter==0?"Category inspected.":"Known evidence recorded; exclude it from the solution.");}
            case 2:{Point target=step==0?crimePosition:step==1?crime.entrance().getFirst()[0]:accusationPosition;return selectTile(target);}
            case 3:{if(step==0)return roll();if(!rules.canEndTurn())return reject("Roll before ending the turn.");return advance("Turn completed.");}
            case 4:{if(step==0)return roll();return selectTile(crimePosition);}
            case 5:{if(step==0){Point from=position();Point dest=validator.getSecretPassageDestination(player,List.of(player));String name=rules.getSecretPassageDestination();if(dest==null||!rules.registerSecretPassage(name))return reject("Passage unavailable.");setPosition(dest);movement=List.of(from,dest);return advance("Arrived in "+name+". Dice and normal movement are now unavailable.");}if(!rules.registerSuggestion(rules.getCurrentRoom()))return reject("Suggestion unavailable.");return advance("Suggestion accepted after using the passage.");}
            case 6:{if(step==0){if(index!=0)return reject("Test the indicated suspect to obtain the prepared refutation.");actorChoice=index;return advance("Suspect selected.");}if(step==1){weaponChoice=index;return advance("Weapon selected.");}if(step==2){if(index!=0||!rules.registerSuggestion(crime.name()))return reject("The room must match your current room, and only one suggestion is allowed.");return advance("Suggestion accepted. A training rival has the selected suspect card.");}return advance("Private card: "+actors.get(actorChoice).getName()+". Only the investigator sees it.");}
            case 8:{if(step==0){actorChoice=index;return advance("Suspect recorded.");}if(step==1){weaponChoice=index;return advance("Weapon recorded.");}if(step==2){roomChoice=index;return advance("Theory ready.");}return accuse();}
            case 9:{switch(step){case 0,1:return advance("Known card recorded.");case 2,9:return roll();case 3:return selectTile(crimePosition);case 4:if(index!=0)return reject("Test the first suspect to obtain the prepared refutation.");actorChoice=0;return advance("Suspect selected.");case 5:if(index!=1||!rules.registerSuggestion(crime.name()))return reject("Use the unknown weapon and current room.");weaponChoice=1;return advance("Suggestion accepted; a rival can refute it.");case 6:return advance("Private evidence: "+actors.get(0).getName()+". This suspect is excluded.");case 7:if(index==2)return reject("That suspect is still unknown.");if(!marks.add(index))return reject("Already excluded.");if(marks.size()==2)return advance("Suspect and weapon excluded.");feedback="One more known card to exclude.";return true;case 8:if(index!=0)return reject("Only the known room can be excluded.");marks.add(2);return advance("Notes complete. One candidate remains per category.");case 10:return selectTile(accusationPosition);case 11:actorChoice=index==0||index==3?0:1;weaponChoice=index==0||index==2?0:1;return advance("Suspect and weapon recorded.");default:roomChoice=index;return accuse();}}
            default:return false;
        }
    }
    // Antes de la tirada se comprueba que las reglas autoricen registrar
    // los dados.
    // La cantidad fija de siete movimientos corresponde a tres más cuatro.
    // Para los capítulos que requieren desplazamiento se examinan las
    // posiciones del tablero y se guardan las alcanzables.
    // La tirada de entrenamiento es fija para que el recorrido y las instrucciones sean reproducibles.
    // Las casillas alcanzables se calculan con el validador de movimientos del juego.
    /**
     * Rolls the value or state handled by this method.
     *
     * @return the result of the check
     */
    private boolean roll(){if(chapter==9&&step==9){if(!rules.canEndTurn())return reject("End the current turn first.");rules.beginTurn(roomAt(position()));}if(!rules.registerDiceRoll())return reject("Dice already rolled or unavailable.");moves=7;reachable.clear();if(chapter==4||chapter==9){for(int y=0;y<ROWS;y++)for(int x=0;x<COLS;x++)if(validator.shortestDistance(player,List.of(player),x,y,moves)>0)reachable.add(new Point(x,y));}return advance("3 + 4 = 7 movement points.");}
    /**
     * Selects the tile.
     *
     * @param p p (<code>Point</code>)
     * @return the result of the check
     */
    public boolean selectTile(Point p){if(p==null||complete||p.x<0||p.y<0||p.x>=COLS||p.y>=ROWS)return false;
        if(chapter==2){String room=areaAt(p);if(step==0)return room!=null?advance("Inspected "+room+"."):reject("Select a room, not a corridor.");if(step==1)return entrance(p)?advance("Entrance located."):reject("An entrance is marked in gold.");return GameSetup.isAccusationRoom(room)?advance("Accusation room located."):reject("Find the central accusation room.");}
        if(!(chapter==4&&step==1||chapter==9&&(step==3||step==10)))return reject("Complete the current action first.");
        String room=roomAt(p),area=areaAt(p),expected=targetRoom();Point target=p;
        if(room==null&&area!=null&&area.equalsIgnoreCase(expected)){RawRoom r=Arrays.stream(rooms).filter(x->x.name().equalsIgnoreCase(area)).findFirst().orElseThrow();target=r.playerPositions().stream().filter(reachable::contains).findFirst().orElse(p);room=roomAt(target);}
        // La selección de destino distingue una posición de ficha de un área
        // visual de sala.
        // Cuando se pulsa una sala prevista se busca una posición alcanzable
        // dentro de ella.
        // También se verifica que el destino corresponda al objetivo
        // pedagógico del paso actual.
        // La selección de una casilla debe respetar el estado de turno y la distancia disponible.
        // Una casilla visualmente accesible no se acepta si las reglas no permiten el movimiento.
        if(!rules.canMove()||!reachable.contains(target))return reject("Not reachable with the current roll. Use a gold destination or the indicated room.");
        if(!expected.equalsIgnoreCase(room))return reject("Legal destination, but this exercise requires "+expected+".");
        Point from=position();List<Point> path=path(from,target);if(path.isEmpty())return reject("No corridor route found for this destination.");if(!rules.registerMovement(room,rules.getCurrentRoom()!=null))return reject("Movement unavailable.");movement=path;setPosition(target);reachable.clear();moves=0;return advance("Entered "+room+".");}
    /**
     * Returns the result of the accuse operation.
     *
     * @return the result of the check
     */
    private boolean accuse(){if(!rules.requiresAccusation())return reject("Final accusations require the accusation room.");boolean correct=new AccusationValidator().isCorrectAccusation(roomChoice==0?solutionRoom:excludedRoom,actors.get(actorChoice),weapons.get(weaponChoice),solution);if(correct)return advance("CASE SOLVED — Correct accusation.");reset(chapter);return reject("Incorrect accusation: you would be eliminated. The training exercise has restarted; no real result was recorded.");}
    /**
     * Sets the position.
     *
     * @param p p (<code>Point</code>)
     */
    private void setPosition(Point p){player.getPiece().setPosition(p.x,p.y);}
    // La cola de búsqueda visita los vecinos ortogonales dentro de las
    // dimensiones del tablero.
    // El mapa de padres sirve además para no visitar dos veces una misma
    // posición.
    // Cuando el origen está en una sala, la búsqueda comienza a partir de
    // sus entradas accesibles.
    // La ruta se reconstruye mediante una búsqueda en anchura que registra el padre de cada casilla.
    // El recorrido sirve para representar el desplazamiento del jugador en el tutorial.
    /**
     * Returns the result of the path operation.
     *
     * @param from from (<code>Point</code>)
     * @param to to (<code>Point</code>)
     * @return the resulting <code>List&lt;Point&gt;</code> value
     */
    private List<Point> path(Point from,Point to){RawRoom initial=validator.getRoomAt(from),destination=validator.getRoomAt(to);Map<Point,Point> parent=new HashMap<>();ArrayDeque<Point> queue=new ArrayDeque<>();parent.put(from,null);
        if(initial==null)queue.add(from);else for(Point[] e:initial.entrance())for(Point p:e)if(!blocked(p)&&!parent.containsKey(p)){parent.put(p,from);queue.add(p);}
        while(!queue.isEmpty()){Point p=queue.removeFirst();if(destination!=null&&destination.entrance().stream().flatMap(Arrays::stream).anyMatch(p::equals)){parent.put(to,p);break;}for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){Point n=new Point(p.x+d[0],p.y+d[1]);if(n.x>=0&&n.x<COLS&&n.y>=0&&n.y<ROWS&&!blocked(n)&&!parent.containsKey(n)){parent.put(n,p);queue.add(n);}}}
        // Si el destino pertenece a una sala, alcanzar una de sus entradas
        // permite conectar el recorrido con la posición final.
        // La lista resultante se entrega como copia.
        // Una acusación incorrecta reinicia el capítulo de entrenamiento y
        // comunica la consecuencia que tendría en una partida real.
        // Si el destino no fue visitado, no existe una ruta encontrada por la búsqueda.
        // En caso contrario, se invierte la cadena de padres para obtener el camino desde el origen.
        if(!parent.containsKey(to))return List.of();List<Point> result=new ArrayList<>();for(Point p=to;p!=null;p=parent.get(p))result.add(p);Collections.reverse(result);return List.copyOf(result);}
}
