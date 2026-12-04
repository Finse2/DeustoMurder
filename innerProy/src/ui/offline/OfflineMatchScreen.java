package ui.offline;

import game.ai.core.BotDifficulty;
import game.ai.integration.DeustoBotAdapter;
import game.ai.model.*;
import game.core.GameSetup;
import game.offline.LocalMatchEngine;
import game.offline.LocalMatchEngine.*;
import game.offline.LocalMatchEngine.Event;
import game.offline.OfflineLaboratory;
import game.turns.DicePathfinder;
import model.Actor;
import model.Player;
import model.board.BoardFactory;
import model.board.RawPiece;
import ui.match.BoardLayout;
import ui.match.inGameScreen.TurnHUD;
import ui.match.inGameScreen.DiceRollPanel;
import ui.noir.NoirActionButton;
import javax.swing.*;
import javax.swing.Timer;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;

/** Offline presentation; never opens a socket or accesses the application database. */
public final class OfflineMatchScreen extends JFrame {
    private static final Color INK = new Color(20,16,20), SURFACE = new Color(35,25,31), GOLD = new Color(194,159,108), IVORY = new Color(239,223,194), MUTED = new Color(170,151,151);
    private static final Font BODY = new Font("SansSerif", Font.PLAIN, 13), HEADING = new Font("Georgia", Font.BOLD, 19);
    private static final int TURN_SECONDS = 60;
    private static final Path DEFAULT_SAVE = Path.of(System.getProperty("user.home"), ".deustoCluedo", "offline", "investigation.dmoff");
    private final JFrame parentMenu;
    private final LocalMatchEngine engine;
    private final Map<Integer, Player> displayPlayers = new LinkedHashMap<>();
    private final JPanel boardHost = new JPanel(new BorderLayout());
    private final TurnHUD hud = new TurnHUD();
    private final DiceRollPanel dice = new DiceRollPanel();
    private final JLabel status = new JLabel("Investigation ready"), diceText = new JLabel("—"), rosterLabel = new JLabel(), resultLabel = new JLabel(" ");
    private final JTextArea history = area(8), hand = area(5), notes = area(5);
    private final JComboBox<MoveOption> destinations = new JComboBox<>();
    private final JButton roll = button("TIRAR DADOS"), move = button("MOVER"), passage = button("PASADIZO"), suggest = button("SOSPECHA"), accuse = button("ACUSACIÓN"), end = button("FIN TURNO"), save = button("GUARDAR"), quit = button("SALIR");
    private final Timer clock = new Timer(120, e -> tick());
    private final CardCatalogue catalogue = DeustoBotAdapter.catalogue();
    private BoardLayout board;
    private View state;
    private boolean busy, closed, terminalShown, updating, failed;
    private long deadline, nextBotAt;
    private int rolledTotal;
    private SwingWorker<?,?> worker;
    private Timer animationFallback;

    public static void main(String[] args) { SwingUtilities.invokeLater(() -> open(null)); }
    public static void open(JFrame owner) {
        if (!SwingUtilities.isEventDispatchThread()) { SwingUtilities.invokeLater(() -> open(owner)); return; }
        String[] options = {"Nueva investigación", "Continuar", "Laboratorio IA", "Volver"};
        int choice = JOptionPane.showOptionDialog(owner, "Juega sin servidor contra los detectives artificiales.",
                "DEUSTOMURDER — SOLO INVESTIGATION", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        if (choice == 0) configure(owner);
        else if (choice == 1) {
            Path file = chooseFile(owner, false);
            if (file != null) start(owner, () -> LocalMatchEngine.load(file));
        } else if (choice == 2) laboratory(owner);
    }
    private static void configure(JFrame owner) {
        List<String> actors = GameSetup.createActors().stream().map(Actor::getName).toList();
        JTextField name = new JTextField("Detective", 18);
        JComboBox<String> character = new JComboBox<>(actors.toArray(String[]::new));
        JSpinner count = new JSpinner(new SpinnerNumberModel(3, 1, 3, 1));
        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 8));
        fields.add(new JLabel("Alias")); fields.add(name); fields.add(new JLabel("Personaje")); fields.add(character);
        fields.add(new JLabel("Número de bots")); fields.add(count);
        List<JComboBox<BotDifficulty>> difficulties = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            JComboBox<BotDifficulty> difficulty = new JComboBox<>(BotDifficulty.values());
            difficulty.setSelectedItem(BotDifficulty.values()[i+1]); difficulties.add(difficulty);
            fields.add(new JLabel("Bot " + (i+1))); fields.add(difficulty);
        }
        count.addChangeListener(e -> { for(int i=0;i<3;i++) difficulties.get(i).setEnabled(i < (Integer)count.getValue()); });
        if (JOptionPane.showConfirmDialog(owner, fields, "Nueva investigación", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        String alias = name.getText().strip();
        if (alias.isBlank() || alias.length() > 40 || alias.matches("(?i)Detective [1-3]")) { error(owner, "Introduce un alias válido (1–40 caracteres, distinto al de los bots)."); return; }
        String selected = (String)character.getSelectedItem();
        List<String> otherActors = actors.stream().filter(a -> !a.equals(selected)).toList();
        List<Participant> players = new ArrayList<>(); players.add(new Participant(alias, selected, null));
        for (int i=0;i<(Integer)count.getValue();i++) players.add(new Participant("Detective " + (i+1), otherActors.get(i), (BotDifficulty)difficulties.get(i).getSelectedItem()));
        start(owner, () -> new LocalMatchEngine(players));
    }
    private record Loaded(LocalMatchEngine engine, View view, SavedPresentation presentation) {}
    private static void start(JFrame owner, Callable<LocalMatchEngine> supplier) {
        JDialog loading = progressDialog(owner, "Preparando investigación…");
        SwingWorker<Loaded,Void> task = new SwingWorker<>() {
            @Override protected Loaded doInBackground() throws Exception {
                LocalMatchEngine match = supplier.call();
                try { return new Loaded(match, match.view(), match.restoredPresentation()); }
                catch(RuntimeException ex) { match.close(); throw ex; }
            }
            @Override protected void done() {
                loading.dispose();
                Loaded loaded = null;
                try {
                    loaded = get(); OfflineMatchScreen screen = new OfflineMatchScreen(owner, loaded.engine(), loaded.view(), loaded.presentation());
                    if (owner != null) owner.setVisible(false);
                    screen.setVisible(true); screen.clock.start();
                } catch (Exception ex) {
                    if (loaded != null) closeAsync(loaded.engine());
                    if (owner != null) owner.setVisible(true);
                    error(owner, message(ex));
                }
            }
        };
        task.execute(); loading.setVisible(true);
    }
    private OfflineMatchScreen(JFrame owner, LocalMatchEngine engine, View initial, SavedPresentation presentation) {
        super("DeustoMurder — Solo Investigation"); this.parentMenu = owner; this.engine = engine;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE); setMinimumSize(new Dimension(960, 680)); setSize(1400, 900); setLocationRelativeTo(owner);
        JPanel root = new JPanel(new BorderLayout(12, 12)); root.setBackground(INK); root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel header = new JPanel(new BorderLayout(10,0)); header.setOpaque(false);
        JLabel title = new JLabel("S O L O   I N V E S T I G A T I O N"); title.setFont(HEADING); title.setForeground(GOLD); header.add(title, BorderLayout.WEST);
        status.setForeground(IVORY); status.setFont(BODY); header.add(status, BorderLayout.CENTER);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0)); tools.setOpaque(false); tools.add(save); tools.add(quit); header.add(tools, BorderLayout.EAST); root.add(header, BorderLayout.NORTH);
        boardHost.setBackground(INK); root.add(boardHost, BorderLayout.CENTER);
        JPanel side = new JPanel(); side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS)); side.setBackground(INK); side.setPreferredSize(new Dimension(325, 850));
        for (JComponent component : new JComponent[]{hud, rosterLabel, resultLabel}) { component.setAlignmentX(LEFT_ALIGNMENT); side.add(component); side.add(Box.createVerticalStrut(7)); }
        rosterLabel.setForeground(IVORY); resultLabel.setForeground(GOLD);
        // Dice are read-only: the authoritative result comes from the engine, never from this animation.
        for (MouseListener listener : dice.getMouseListeners()) dice.removeMouseListener(listener);
        dice.setFocusable(false); dice.setPreferredSize(new Dimension(300,100)); dice.setMaximumSize(new Dimension(Integer.MAX_VALUE,100)); dice.setAlignmentX(LEFT_ALIGNMENT); side.add(dice);
        diceText.setForeground(IVORY); side.add(diceText);
        JPanel controls = new JPanel(new GridLayout(3,2,6,6)); controls.setOpaque(false); for(JButton b : new JButton[]{roll, passage, suggest, accuse, move, end}) controls.add(b); controls.setAlignmentX(LEFT_ALIGNMENT); controls.setMaximumSize(new Dimension(Integer.MAX_VALUE, 135)); side.add(controls);
        destinations.setRenderer(new DefaultListCellRenderer() { @Override public Component getListCellRendererComponent(JList<?> l, Object value, int i, boolean selected, boolean focus) {
            JLabel label = (JLabel)super.getListCellRendererComponent(l,value,i,selected,focus);
            if(value instanceof MoveOption m) label.setText((m.roomName()==null ? "Pasillo" : m.roomName()) + " · (" + m.x()+", "+m.y()+") · "+m.distance()+" pasos"); return label;
        }});
        destinations.setAlignmentX(LEFT_ALIGNMENT); destinations.setMaximumSize(new Dimension(Integer.MAX_VALUE,30)); side.add(destinations);
        addSection(side,"TUS CARTAS / PISTAS PÚBLICAS", hand); addSection(side,"REGISTRO DE INVESTIGACIÓN", history); addSection(side,"NOTAS DE ESTA SESIÓN", notes); notes.setEditable(true);
        JScrollPane right = new JScrollPane(side); right.setPreferredSize(new Dimension(345, 850)); right.setBorder(null); right.getVerticalScrollBar().setUnitIncrement(16); root.add(right, BorderLayout.EAST); setContentPane(root);
        roll.addActionListener(e -> human(BotAction.roll())); passage.addActionListener(e -> human(BotAction.passage())); end.addActionListener(e -> human(BotAction.end()));
        move.addActionListener(e -> { if(destinations.getSelectedItem() instanceof MoveOption m) human(BotAction.move(m)); });
        suggest.addActionListener(e -> chooseTheory(false)); accuse.addActionListener(e -> chooseTheory(true));
        save.addActionListener(e -> save()); quit.addActionListener(e -> requestClose());
        addWindowListener(new WindowAdapter() { @Override public void windowClosing(WindowEvent e) { requestClose(); } });
        state = initial; buildBoard(initial); startTurn(initial); refresh(initial);
        deadline=System.nanoTime()+presentation.secondsRemaining()*1_000_000_000L;
        restoreDice(initial);
        notes.setText(presentation.notes());
        for (PublicEvent event : initial.history()) history.append(describe(initial,event)+"\n");
        history.setCaretPosition(history.getDocument().getLength());
    }
    private void buildBoard(View view) {
        displayPlayers.clear(); Map<String, Actor> actors = new HashMap<>(); GameSetup.createActors().forEach(a -> actors.put(a.getName(),a));
        List<RawPiece> pieces = new ArrayList<>();
        for (PublicPlayer p : view.players()) {
            if(p.eliminated()) continue;
            Player display = new Player(actors.get(p.actor()), new ArrayList<>(), p.id(), p.name()); display.setPlayerID(p.id());
            display.getPiece().setPosition(p.x(),p.y()); displayPlayers.put(p.id(),display); pieces.add(new RawPiece(display.getPiece(),p.x(),p.y()));
        }
        if (board != null) board.cancelMovementAnimation();
        board = new BoardLayout(BoardLayout.GRID_ROWS, BoardLayout.GRID_COLUMNS, BoardFactory.createRawRooms(), pieces.toArray(RawPiece[]::new));
        boardHost.removeAll(); boardHost.add(board,BorderLayout.CENTER); installClicks(board); boardHost.revalidate(); boardHost.repaint();
    }
    private void installClicks(Component component) {
        component.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) {
            if (busy || closed || !SwingUtilities.isLeftMouseButton(e) || !state.humanTurn()) return;
            Point tile = board.pixelToTile(SwingUtilities.convertPoint(e.getComponent(),e.getPoint(),board));
            if (tile != null) state.humanActions().ifPresent(s -> s.moves().stream().filter(m -> m.x()==tile.x && m.y()==tile.y).findFirst().ifPresent(m -> human(BotAction.move(m))));
        }});
        if(component instanceof Container container) for(Component child:container.getComponents()) installClicks(child);
    }
    private void human(BotAction action) {
        if(busy || closed || failed || System.nanoTime() >= deadline || !state.humanTurn() || state.humanActions().map(s -> !s.allows(action,catalogue)).orElse(true)) return;
        long revision = state.revision(); execute(() -> engine.submitHuman(revision,action));
    }
    private void tick() {
        if(closed || failed || state.status()!=Status.PLAYING) return;
        long now = System.nanoTime(); int seconds = (int)Math.max(0, Math.ceil((deadline-now)/1_000_000_000.0)); hud.updateTimer(seconds,TURN_SECONDS);
        if(busy || updating) return;
        if(seconds == 0) { long turn = state.turn(); execute(() -> engine.expireTurn(turn)); }
        else if(!state.humanTurn() && now >= nextBotAt) { long revision=state.revision(); execute(() -> engine.stepBot(revision)); }
    }
    private void execute(Callable<Result> operation) {
        if(busy || closed) return; busy=true; updateActions();
        SwingWorker<Result,Void> task = new SwingWorker<>() {
            @Override protected Result doInBackground() throws Exception { return operation.call(); }
            @Override protected void done() {
                if(closed) return; worker=null;
                try {
                    Result r=get(); if(!r.accepted()) { busy=false; refresh(r.view()); status.setText(r.message()); if(!state.humanTurn()) nextBotAt=System.nanoTime()+1_000_000_000L; return; }
                    View previous=state; View next=r.view(); Event event=next.lastEvent();
                    if(event.type()==EventType.DICE) { rolledTotal=event.firstDie()+event.secondDie(); hud.setDiceResult(event.firstDie(),event.secondDie()); diceText.setText("Dados: " + event.firstDie()+" + "+event.secondDie()+" = "+rolledTotal); animateDice(event, () -> present(previous,next)); }
                    else if(event.type()==EventType.MOVED || event.type()==EventType.PASSAGE) animateMove(previous,next, () -> present(previous,next));
                    else present(previous,next);
                } catch(Exception ex) { busy=false; failed=true; clock.stop(); updateActions(); error(OfflineMatchScreen.this, message(ex)); status.setText("Error de ejecución · sal de la partida"); }
            }
        }; worker=task; task.execute();
    }
    private void animateDice(Event e, Runnable done) {
        final boolean[] completed={false}; Runnable finish=() -> { if(completed[0] || closed) return; completed[0]=true; stopFallback(); dice.setOnRollComplete(null); done.run(); };
        dice.setOnRollComplete((a,b) -> finish.run());
        animationFallback=new Timer(3500,ev -> finish.run()); animationFallback.setRepeats(false); animationFallback.start();
        try { dice.playServerRoll(e.firstDie(),e.secondDie()); } catch(RuntimeException ex) { finish.run(); }
    }
    private void animateMove(View old, View next, Runnable done) {
        Event event=next.lastEvent(); Player proxy=displayPlayers.get(event.playerId()); PublicPlayer target=player(next,event.playerId());
        if(proxy==null || target==null) { buildBoard(next); done.run(); return; }
        var piece=proxy.getPiece(); Point destination=new Point(target.x(),target.y()); int originX=piece.getX(), originY=piece.getY();
        final boolean[] completed={false}; Runnable finish=() -> {
            if(completed[0] || closed) return; completed[0]=true; stopFallback();
            if(board.isMovementAnimating()) board.cancelMovementAnimation();
            try { board.movePiece(piece,originX,originY,target.x(),target.y()); }
            catch(RuntimeException ex) { buildBoard(next); }
            done.run();
        };
        if(event.type()==EventType.PASSAGE) { finish.run(); return; }
        try {
            List<Point> path=DicePathfinder.findPath(board,piece,destination,rolledTotal>0?rolledTotal:12);
            if(path.size()<2) { finish.run(); return; }
            animationFallback=new Timer(3500,e -> finish.run()); animationFallback.setRepeats(false); animationFallback.start();
            board.animatePieceMovement(piece,path,finish); if(!board.isMovementAnimating()) finish.run();
        } catch(RuntimeException ex) { finish.run(); }
    }
    private void stopFallback() { if(animationFallback!=null) { animationFallback.stop(); animationFallback=null; } }
    private void present(View previous, View next) {
        if(closed) return;
        for(PublicPlayer p: next.players()) if(p.eliminated()) { Player proxy=displayPlayers.remove(p.id()); if(proxy!=null) { board.removePiece(proxy.getPiece()); proxy.eliminate(); } }
        if(previous.turn()!=next.turn() || next.status()!=Status.PLAYING) startTurn(next);
        if(next.lastEvent().type()==EventType.MOVED || next.lastEvent().type()==EventType.PASSAGE) hud.setRemainingMoves(0);
        history.append(describe(next,next.history().getLast())+"\n"); history.setCaretPosition(history.getDocument().getLength());
        busy=false; nextBotAt=System.nanoTime()+450_000_000L; refresh(next);
        if(next.status()!=Status.PLAYING && !terminalShown) { terminalShown=true; clock.stop(); SwingUtilities.invokeLater(() -> {
            if(!closed) JOptionPane.showMessageDialog(this, resultLabel.getText()+"\nSolución: "+next.finalSolution().map(OfflineMatchScreen::theoryText).orElse("—"),"Investigación terminada",JOptionPane.INFORMATION_MESSAGE);
        }); }
    }
    private void startTurn(View next) {
        deadline=System.nanoTime()+TURN_SECONDS*1_000_000_000L; nextBotAt=System.nanoTime()+550_000_000L; rolledTotal=0;
        PublicPlayer p=next.currentPlayerId()==null?null:player(next,next.currentPlayerId()); hud.startTurn(p==null?null:p.name()); diceText.setText("Dados: —");
        next.humanActions().ifPresent(s -> { if(s.remainingMoves()>0) { rolledTotal=s.remainingMoves(); diceText.setText("Movimientos disponibles: "+rolledTotal); } });
    }
    private void restoreDice(View view) {
        if (view.currentPlayerId() == null) return;
        int remaining = 0;
        for (int i = view.history().size()-1; i >= 0; i--) {
            Event e = view.history().get(i).event();
            if (e.type()==EventType.TURN_ENDED || e.type()==EventType.TIMEOUT || e.type()==EventType.ACCUSED) break;
            if (e.playerId()!=view.currentPlayerId()) continue;
            if (e.type()==EventType.MOVED || e.type()==EventType.PASSAGE) remaining=-1;
            if (e.type()==EventType.DICE) {
                rolledTotal=e.firstDie()+e.secondDie();
                hud.setDiceResult(e.firstDie(),e.secondDie());
                hud.setRemainingMoves(remaining<0 ? 0 : rolledTotal);
                diceText.setText("Dados: "+e.firstDie()+" + "+e.secondDie()+" = "+rolledTotal);
                break;
            }
        }
        updateActions();
    }
    private void refresh(View next) {
        state=next; PublicPlayer active=next.currentPlayerId()==null?null:player(next,next.currentPlayerId()); board.setActivePlayer(active==null?null:active.name());
        StringBuilder roster=new StringBuilder("<html>");
        for(PublicPlayer p:next.players()) roster.append(p.id()==next.humanId()?"HUMANO · ":p.difficulty()+" · ").append(html(p.name())).append(" / ").append(html(p.actor())).append(p.eliminated()?" · ELIMINADO":"").append("<br>");
        rosterLabel.setText(roster.append("</html>").toString());
        status.setText(next.status()==Status.PLAYING?"Turno "+next.turn()+" · "+(next.humanTurn()?"Tu turno":active==null?"—":active.name()):"Investigación finalizada");
        hand.setText("TUS CARTAS\n"+cardLines(next.ownCards())+"\n\nPISTAS PÚBLICAS\n"+cardLines(next.publicClues()));
        if(next.status()==Status.WON) resultLabel.setText("Victoria: "+player(next,next.winnerId().orElseThrow()).name());
        else if(next.status()==Status.NO_WINNER) resultLabel.setText("Partida sin ganador");
        updateActions();
    }
    private void updateActions() {
        if(state==null) return; boolean enabled=!busy&&!closed&&!failed&&state.humanTurn(); BotSnapshot s=enabled?state.humanActions().orElse(null):null;
        roll.setEnabled(s!=null&&s.canRoll()); passage.setEnabled(s!=null&&s.passageDestination()!=null); suggest.setEnabled(s!=null&&s.canSuggest()); accuse.setEnabled(s!=null&&s.mustAccuse()); end.setEnabled(s!=null&&s.canEnd()); move.setEnabled(s!=null&&!s.moves().isEmpty()); destinations.setEnabled(move.isEnabled());
        save.setEnabled(!busy&&!closed&&!failed&&state.status()==Status.PLAYING);
        MoveOption selected=destinations.getSelectedItem() instanceof MoveOption m?m:null;
        destinations.setModel(new DefaultComboBoxModel<>(s==null?new MoveOption[0]:s.moves().toArray(MoveOption[]::new))); if(selected!=null) destinations.setSelectedItem(selected);
        Set<Point> points=new HashSet<>(); if(s!=null) s.moves().forEach(m -> points.add(new Point(m.x(),m.y()))); board.setReachableTiles(points);
        hud.setPhase(state.status()!=Status.PLAYING?"CASE CLOSED":busy?"PROCESSING":!state.humanTurn()?"AI INVESTIGATING":s!=null&&s.mustAccuse()?"FINAL ACCUSATION REQUIRED":s!=null&&s.canSuggest()?"MAKE A SUGGESTION":s!=null&&s.canRoll()?"ROLL THE DICE":s!=null&&!s.moves().isEmpty()?"SELECT DESTINATION":"END YOUR TURN");
    }
    private void chooseTheory(boolean accusation) {
        if(busy || !state.humanTurn()) return; BotSnapshot snapshot=state.humanActions().orElseThrow();
        if(accusation?!snapshot.mustAccuse():!snapshot.canSuggest()) return;
        JComboBox<String> actor=choices(CardKind.ACTOR), weapon=choices(CardKind.WEAPON), room=choices(CardKind.ROOM);
        if(!accusation) { room.setSelectedItem(snapshot.currentRoom()); room.setEnabled(false); }
        JPanel fields=new JPanel(new GridLayout(0,2,8,8)); fields.add(new JLabel("Sospechoso")); fields.add(actor); fields.add(new JLabel("Arma")); fields.add(weapon); fields.add(new JLabel("Habitación")); fields.add(room);
        if(accusation) { fields.add(new JLabel("Si fallas, quedas eliminado.")); fields.add(new JLabel("")); }
        long revision=state.revision(); int result=JOptionPane.showConfirmDialog(this,fields,accusation?"Acusación final":"Formular sospecha",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE);
        if(result!=JOptionPane.OK_OPTION || busy || closed || state.revision()!=revision) return;
        Theory t=new Theory(new CardRef(CardKind.ACTOR,(String)actor.getSelectedItem()),new CardRef(CardKind.WEAPON,(String)weapon.getSelectedItem()),new CardRef(CardKind.ROOM,(String)room.getSelectedItem()));
        human(accusation?BotAction.accuse(t):BotAction.suggest(t));
    }
    private JComboBox<String> choices(CardKind kind) { return new JComboBox<>(catalogue.cards(kind).stream().map(CardRef::name).toArray(String[]::new)); }
    private void save() {
        if(busy || closed || failed || state.status()!=Status.PLAYING) return; updating=true;
        Path target; try { target=chooseFile(this,true); } finally { updating=false; }
        if(target==null || busy || closed) return;
        SavedPresentation presentation;
        try { presentation = new SavedPresentation((int)Math.min(60,Math.max(0,Math.ceil((deadline-System.nanoTime())/1_000_000_000.0))),notes.getText()); }
        catch(IllegalArgumentException ex) { error(this,"Las notas no pueden superar 16.000 caracteres."); return; }
        busy=true; updateActions(); SwingWorker<Void,Void> task=new SwingWorker<>() {
            @Override protected Void doInBackground() throws Exception { engine.save(target,presentation); return null; }
            @Override protected void done() { if(closed)return; worker=null; busy=false; updateActions(); try {get();status.setText("Guardado: "+target.getFileName());}catch(Exception e){error(OfflineMatchScreen.this,message(e));} }
        }; worker=task; task.execute();
    }
    private void requestClose() {
        if(closed)return; updating=true; int answer; try {answer=JOptionPane.showConfirmDialog(this,"¿Salir de la investigación? Guarda antes si quieres retomarla.","Salir",JOptionPane.YES_NO_OPTION);}finally{updating=false;}
        if(answer!=JOptionPane.YES_OPTION)return; closed=true; clock.stop(); stopFallback(); dice.setOnRollComplete(null); board.cancelMovementAnimation(); if(worker!=null)worker.cancel(true);
        closeAsync(engine); dispose(); if(parentMenu!=null) parentMenu.setVisible(true); else SwingUtilities.invokeLater(() -> open(null));
    }
    private static void closeAsync(LocalMatchEngine engine) { Thread t=new Thread(engine::close,"Offline-Cleanup"); t.setDaemon(true); t.start(); }
    private static PublicPlayer player(View view,int id) { return view.players().stream().filter(p -> p.id()==id).findFirst().orElse(null); }
    private static String html(String s) { return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"); }
    private static String cardLines(List<CardRef> cards) { return cards.isEmpty()?"—":String.join("\n",cards.stream().map(c -> c.kind()+" · "+c.name()).toList()); }
    private static String theoryText(Theory t) { return t.actor().name()+" / "+t.weapon().name()+" / "+t.room().name(); }
    private static String describe(View v, PublicEvent entry) {
        Event e=entry.event(); PublicPlayer p=player(v,e.playerId()); String name=p==null?"Sistema":p.name();
        return "["+e.revision()+"] "+switch(e.type()) {
            case STARTED -> "Investigación iniciada"; case DICE -> name+" tira "+e.firstDie()+" + "+e.secondDie();
            case MOVED -> name+" se mueve a "+(entry.room()==null?"("+entry.x()+", "+entry.y()+")":entry.room()); case PASSAGE -> name+" usa el pasadizo hacia "+entry.room();
            case SUGGESTED -> name+" sospecha: "+theoryText(e.theory())+". "+(e.refuterId()==null?"Nadie refuta":player(v,e.refuterId()).name()+" refuta")+(e.privateReveal()==null?"":". Carta privada: "+e.privateReveal().name());
            case ACCUSED -> name+" acusa: "+theoryText(e.theory())+" · "+(Boolean.TRUE.equals(e.correctAccusation())?"CORRECTA":"INCORRECTA");
            case TURN_ENDED -> name+" termina su turno"; case TIMEOUT -> name+" agota el tiempo"+(entry.eliminated()?" y queda eliminado":""); case CLOSED -> "Sesión cerrada";
        };
    }
    private static Path chooseFile(Component owner,boolean save) {
        JFileChooser chooser=new JFileChooser(DEFAULT_SAVE.getParent().toFile()); chooser.setSelectedFile(DEFAULT_SAVE.toFile()); chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("DeustoMurder offline (*.dmoff)","dmoff"));
        int answer=save?chooser.showSaveDialog(owner):chooser.showOpenDialog(owner); if(answer!=JFileChooser.APPROVE_OPTION)return null;
        Path target=chooser.getSelectedFile().toPath(); if(save&&!target.toString().toLowerCase(Locale.ROOT).endsWith(".dmoff"))target=Path.of(target+".dmoff");
        if(save&&Files.exists(target)&&JOptionPane.showConfirmDialog(owner,"¿Sobrescribir el guardado existente?","Guardar",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return null;
        return target;
    }
    private static void laboratory(JFrame owner) {
        JSpinner games=new JSpinner(new SpinnerNumberModel(4,1,100,1)), actions=new JSpinner(new SpinnerNumberModel(600,50,5000,50));
        JPanel panel=new JPanel(new GridLayout(0,2,8,8)); panel.add(new JLabel("Partidas")); panel.add(games); panel.add(new JLabel("Máximo de acciones por partida")); panel.add(actions);
        if(JOptionPane.showConfirmDialog(owner,panel,"AI Laboratory",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        int total=(Integer)games.getValue(), limit=(Integer)actions.getValue(); JDialog dialog=progressDialog(owner,"Simulando partidas sin interfaz…");
        JProgressBar progress=new JProgressBar(0,total); progress.setStringPainted(true); JButton cancel=new JButton("Cancelar"); JPanel controls=new JPanel(new BorderLayout(6,6)); controls.add(progress,BorderLayout.CENTER);controls.add(cancel,BorderLayout.SOUTH); dialog.add(controls,BorderLayout.SOUTH);dialog.pack();
        SwingWorker<OfflineLaboratory.Report,Integer> task=new SwingWorker<>() {
            @Override protected OfflineLaboratory.Report doInBackground(){return OfflineLaboratory.run(total,20261204L,limit,n -> publish(n));}
            @Override protected void process(List<Integer> chunks){progress.setValue(chunks.getLast());}
            @Override protected void done(){dialog.dispose(); if(isCancelled())return; try{var report=get();JTextArea text=area(18);text.setColumns(55);text.setText(report.summary());JScrollPane scroll=new JScrollPane(text);Object[] options={"Exportar CSV","Cerrar"};if(JOptionPane.showOptionDialog(owner,scroll,"Resultados de IA",JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,options,options[1])==0){JFileChooser c=new JFileChooser();c.setSelectedFile(new java.io.File("offline-ai-results.csv"));if(c.showSaveDialog(owner)==JFileChooser.APPROVE_OPTION){Path p=c.getSelectedFile().toPath();if(!Files.exists(p)||JOptionPane.showConfirmDialog(owner,"¿Sobrescribir?","CSV",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION)Files.writeString(p,report.csv());}}}catch(Exception ex){error(owner,message(ex));}}
        };cancel.addActionListener(e -> task.cancel(true));task.execute();dialog.setVisible(true);
    }
    private static JDialog progressDialog(JFrame owner,String title) { JDialog d=new JDialog(owner,title,true);d.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);JPanel p=new JPanel(new BorderLayout());p.setBorder(BorderFactory.createEmptyBorder(20,28,20,28));p.add(new JLabel(title));d.add(p,BorderLayout.CENTER);d.pack();d.setLocationRelativeTo(owner);return d; }
    private static JTextArea area(int rows) { JTextArea a=new JTextArea(rows,24);a.setEditable(false);a.setLineWrap(true);a.setWrapStyleWord(true);a.setBackground(SURFACE);a.setForeground(IVORY);a.setFont(BODY);a.setCaretColor(IVORY);a.setBorder(BorderFactory.createEmptyBorder(6,6,6,6));return a; }
    private static JButton button(String label) { JButton b=new NoirActionButton(label,"",NoirActionButton.Style.SECONDARY);b.setFont(BODY);b.setPreferredSize(new Dimension(145,38));return b; }
    private static void addSection(JPanel side,String title,JTextArea text) { JLabel label=new JLabel(title);label.setFont(new Font("Monospaced",Font.BOLD,11));label.setForeground(GOLD);label.setAlignmentX(LEFT_ALIGNMENT);side.add(Box.createVerticalStrut(9));side.add(label);JScrollPane scroll=new JScrollPane(text);scroll.setAlignmentX(LEFT_ALIGNMENT);scroll.setPreferredSize(new Dimension(300,text.getRows()*18+12));scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE,text.getRows()*18+12));side.add(scroll); }
    private static String message(Exception ex) { Throwable cause=ex instanceof ExecutionException&&ex.getCause()!=null?ex.getCause():ex;return cause.getMessage()==null?cause.toString():cause.getMessage(); }
    private static void error(Component owner,String message) { JOptionPane.showMessageDialog(owner,message,"DeustoMurder offline",JOptionPane.ERROR_MESSAGE); }
}
