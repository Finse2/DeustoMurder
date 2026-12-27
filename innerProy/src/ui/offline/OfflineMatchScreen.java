// En esta clase ha colaborado ChatGPT.
package ui.offline;

import game.replay.PublicReplay;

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
import model.Card;
import model.Room;
import model.Weapon;
import model.Player;
import activation.Screen.Lobby.LobbyRoster;
import game.history.GameHistory;
import game.history.GameEvent;
import ui.chat.Chat;
import ui.audio.MusicManager;
import ui.match.AccusationCard;
import ui.match.RefutationDialog;
import ui.match.cardDisplayer.PlayersCardsRenderer;
import ui.match.cardDisplayer.PlayersHandsRendererHeader;
import ui.match.inGameScreen.InGameScreen;
import ui.match.inGameScreen.GameActionsPanel;
import ui.noir.NoirTheme;
import ui.noir.NoirToastManager;
import utils.AllPaths.DefaultCardModels.ActorsData;
import utils.AllPaths.DefaultCardModels.WeaponsData;
import utils.AllPaths.DefaultCardModels.RoomsData;
import model.board.BoardFactory;
import model.board.RawPiece;
import ui.match.BoardLayout;
import ui.match.inGameScreen.TurnHUD;
import ui.match.inGameScreen.DiceRollPanel;
import ui.noir.NoirActionButton;
import ui.noir.NoirDialog;
import ui.noir.NoirComboBox;
import ui.noir.NoirTextField;
import ui.noir.NoirScrollBarUI;
import javax.swing.*;
import javax.swing.Timer;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import ui.match.inGameScreen.WinnerScreen;

/** Local controller for the same InGameScreen used by online matches. */
public final class OfflineMatchScreen {
    /** Ink stored as <code>Color</code>. */
    private static final Color INK = NoirTheme.BACKGROUND, SURFACE = NoirTheme.SURFACE, GOLD = NoirTheme.GOLD, IVORY = NoirTheme.TEXT, MUTED = NoirTheme.SECONDARY_TEXT;
    /** Body stored as <code>Font</code>. */
    private static final Font BODY = NoirTheme.BODY_FONT;
    /** Turn seconds stored as <code>int</code>. */
    private static final int TURN_SECONDS = 150;
    /** Refutation seconds stored as <code>int</code>. */
    private static final int REFUTATION_SECONDS = 20;
    /** Default save stored as <code>Path</code>. */
    private static final Path DEFAULT_SAVE = Path.of(System.getProperty("user.home"), ".deustoCluedo", "offline", "investigation.dmoff");
    /** Parent menu stored as <code>JFrame</code>. */
    private final JFrame parentMenu;
    /** Engine stored as <code>LocalMatchEngine</code>. */
    private final LocalMatchEngine engine;
    /** Statistics profile stored as <code>String</code>. */
    private final String statisticsProfile;
    /** Display players stored as <code>Map&lt;Integer, Player&gt;</code>. */
    private final Map<Integer, Player> displayPlayers = new LinkedHashMap<>();
    /** History stored as <code>GameHistory</code>. */
    private final GameHistory history = new GameHistory();
    /** Notes stored as <code>JTextArea</code>. */
    private final JTextArea notes = area(7);
    /** Clock stored as <code>Timer</code>. */
    private final Timer clock = new Timer(120, e -> tick());
    /** Catalogue stored as <code>CardCatalogue</code>. */
    private final CardCatalogue catalogue = DeustoBotAdapter.catalogue();
    /** Screen stored as <code>InGameScreen</code>. */
    private final InGameScreen screen;
    /** Board stored as <code>BoardLayout</code>. */
    private final BoardLayout board;
    /** Actions stored as <code>GameActionsPanel</code>. */
    private final GameActionsPanel actions;
    /** Hud stored as <code>TurnHUD</code>. */
    private final TurnHUD hud;
    /** Dice stored as <code>DiceRollPanel</code>. */
    private final DiceRollPanel dice;
    /** Save button stored as <code>JButton</code>. */
    private final JButton saveButton;
    /** State stored as <code>View</code>. */
    private View state;
    /** Animated refutation revision stored as <code>long</code>. */
    private long animatedRefutationRevision = -1;
    /** Busy stored as <code>boolean</code>. */
    private boolean busy, closed, terminalShown, updating, failed, lastInteractive;
    /** Deadline stored as <code>long</code>. */
    private long deadline, nextBotAt;
    /** Rolled total stored as <code>int</code>. */
    private int rolledTotal;
    /** Worker stored as <code>SwingWorker&lt;?, ?&gt;</code>. */
    private SwingWorker<?,?> worker;
    /** Animation fallback stored as <code>Timer</code>. */
    private Timer animationFallback;
    /** Dice finished stored as <code>Runnable</code>. */
    private Runnable diceFinished;
    /** Refutation dialog stored as <code>RefutationDialog</code>. */
    private RefutationDialog refutationDialog;
    /** Refutation deadline stored as <code>long</code>. */
    private long refutationDeadline;
    /** Revealed evidence stored as <code>Set&lt;CardRef&gt;</code>. */
    private final Set<CardRef> revealedEvidence = new LinkedHashSet<>();

    /**
     * Entry point for <code>OfflineMatchScreen</code>.
     * Delegates to <code>SwingUtilities.invokeLater</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> open(null)); }
    /**
     * Opens the value or state handled by this method.
     *
     * @param owner owner (<code>JFrame</code>)
     */
    public static void open(JFrame owner) {
        if (!SwingUtilities.isEventDispatchThread()) { SwingUtilities.invokeLater(() -> open(owner)); return; }
        JPanel menu = vertical();
        menu.add(section("CASE FILE / LOCAL SESSION"));
        menu.add(copy("Open a case without a server. Your opponents are artificial detectives."));
        menu.add(Box.createVerticalStrut(12));
        int choice = options(owner, "SOLO INVESTIGATION", "Choose how to enter the investigation", menu,
                new String[]{"NEW INVESTIGATION", "CONTINUE INVESTIGATION", "AI LABORATORY", "BACK"},
                new String[]{"Start a new case against bots", "Resume a saved case", "Run and compare AI simulations", "Return to the courtyard"}, true);
        if (choice == 0) configure(owner);
        else if (choice == 1) {
            Path file = chooseFile(owner, false);
            if (file != null) start(owner, () -> LocalMatchEngine.load(file), false);
        } else if (choice == 2) laboratory(owner);
    }
    /**
     * Performs the configure operation.
     *
     * @param owner owner (<code>JFrame</code>)
     */
    private static void configure(JFrame owner) {
        List<String> actors = GameSetup.createActors().stream().map(Actor::getName).toList();
        JTextField name = new NoirTextField("Detective");
        JComboBox<String> character = new NoirComboBox<>(actors.toArray(String[]::new));
        JComboBox<Integer> count = new NoirComboBox<>(new Integer[]{1,2,3});
        count.setSelectedItem(3);
        JPanel fields = fields();
        addField(fields,"INVESTIGATOR ALIAS",name);
        addField(fields,"CHARACTER",character);
        addField(fields,"AI OPPONENTS",count);
        List<JComboBox<BotDifficulty>> difficulties = new ArrayList<>();
        for (int i=0;i<3;i++) {
            JComboBox<BotDifficulty> difficulty = new NoirComboBox<>(BotDifficulty.values());
            difficulty.setSelectedItem(BotDifficulty.values()[i+1]); difficulties.add(difficulty);
            addField(fields,"DETECTIVE 0"+(i+1),difficulty);
        }
        count.addActionListener(e -> { for(int i=0;i<3;i++) difficulties.get(i).setEnabled(i < (Integer)count.getSelectedItem()); });
        JPanel body = vertical(); body.add(section("INVESTIGATOR ASSIGNMENT")); body.add(Box.createVerticalStrut(8)); body.add(fields);
        body.add(Box.createVerticalStrut(10)); body.add(copy("Rookie: random  ·  Detective: heuristic  ·  Inspector: logic  ·  Mastermind: probability"));
        while(true) {
            if(!confirm(owner,"NEW INVESTIGATION","Prepare your local case",body,"BEGIN INVESTIGATION",false)) return;
            String alias=name.getText().strip();
            if(alias.isBlank() || alias.length()>40 || alias.matches("(?i)Detective [1-3]")) { error(owner,"Choose an alias of 1–40 characters, different from the bots."); continue; }
            String selected=(String)character.getSelectedItem();
            List<String> otherActors=actors.stream().filter(a -> !a.equals(selected)).toList();
            List<Participant> players=new ArrayList<>(); players.add(new Participant(alias,selected,null));
            for(int i=0;i<(Integer)count.getSelectedItem();i++) players.add(new Participant("Detective "+(i+1),otherActors.get(i),(BotDifficulty)difficulties.get(i).getSelectedItem()));
            start(owner,() -> new LocalMatchEngine(players), true); return;
        }
    }
    /**
     * Represents the data record for loaded.
     * @param engine engine (<code>LocalMatchEngine</code>)
     * @param view view (<code>View</code>)
     * @param presentation presentation (<code>SavedPresentation</code>)
     */
    private record Loaded(LocalMatchEngine engine, View view, SavedPresentation presentation) {}
    /**
     * Starts the value or state handled by this method.
     *
     * @param owner owner (<code>JFrame</code>)
     * @param supplier supplier (<code>Callable&lt;LocalMatchEngine&gt;</code>)
     */
    private static void start(JFrame owner, Callable<LocalMatchEngine> supplier, boolean newMatch) {
        NoirDialog loading = progressDialog(owner, "PREPARING INVESTIGATION", "Assigning cards and preparing the crime scene", null);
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
                    screen.openMatch(loaded.presentation(), newMatch);
                } catch (Exception ex) {
                    if (loaded != null) closeAsync(loaded.engine());
                    if (owner != null) owner.setVisible(true);
                    error(owner, message(ex));
                }
            }
        };
        task.execute(); loading.open();
    }
    /**
     * Creates a new <code>OfflineMatchScreen</code>.
     *
     * @param owner owner (<code>JFrame</code>)
     * @param engine engine (<code>LocalMatchEngine</code>)
     * @param initial initial (<code>View</code>)
     * @param presentation presentation (<code>SavedPresentation</code>)
     */
    private OfflineMatchScreen(JFrame owner, LocalMatchEngine engine, View initial, SavedPresentation presentation) {
        this.parentMenu = owner;
        this.engine = engine;
        this.statisticsProfile = ui.profile.ProfileStatistics.currentKey();
        this.state = initial;
        List<Actor> actors = GameSetup.createActors();
        Map<String, Actor> byName = new HashMap<>();
        for (Actor actor : actors) byName.put(actor.getName(), actor);
        List<RawPiece> pieces = new ArrayList<>();
        for (PublicPlayer p : initial.players()) {
            if (p.eliminated()) continue;
            Actor actor = byName.get(p.actor());
            for (ActorsData data : ActorsData.values()) {
                if (data.getName().equalsIgnoreCase(p.actor())) {
                    actor = new Actor(p.actor(), data.getColor());
                    break;
                }
            }
            Player display = new Player(Objects.requireNonNull(actor), new ArrayList<>(), p.id(), p.name());
            display.setPlayerID(p.id());
            display.getPiece().setPosition(p.x(), p.y());
            displayPlayers.put(p.id(), display);
            pieces.add(new RawPiece(display.getPiece(), p.x(), p.y()));
        }
        board = new BoardLayout(BoardLayout.GRID_ROWS, BoardLayout.GRID_COLUMNS, BoardFactory.createRawRooms(), pieces.toArray(RawPiece[]::new));
        PlayersHandsRendererHeader[] headers = {
                new PlayersHandsRendererHeader(Actor.class, 0),
                new PlayersHandsRendererHeader(Weapon.class, 0),
                new PlayersHandsRendererHeader(Room.class, 0)
        };
        PlayersCardsRenderer hand = new PlayersCardsRenderer(headers, initial.ownCards().stream().map(OfflineMatchScreen::renderCard).toArray());
        PublicPlayer human = player(initial, initial.humanId());
        Chat chat = new Chat(initial.players().stream().map(PublicPlayer::name).toList(), human.name());
        screen = new InGameScreen(board, actors, hand, chat, history, new LobbyRoster());
        saveButton = screen.configureOffline(this::save, this::requestClose);
        if (owner != null) screen.setBounds(owner.getBounds());
        actions = screen.getActionsPanel();
        hud = screen.getTurnHUD();
        dice = screen.getDiceRollPanel();
        screen.setPublicClues(initial.publicClues().stream().map(OfflineMatchScreen::renderCard).toList());
        screen.updateEvidenceCount(initial.ownCards().size());
        notes.setEditable(true);
        notes.setText(presentation.notes());
        actions.notebook().setPlayerName(presentation.investigator());
        actions.notebook().restoreMarks(presentation.marks());

        String previousCaffeineRoom = null;
        for (PublicEvent entry : initial.history()) {
            record(initial, entry);
            Event event = entry.event();
            if (event.playerId() == initial.humanId()
                    && (event.type() == EventType.MOVED || event.type() == EventType.PASSAGE)) {
                screen.recordCaffeineRoomEntry(previousCaffeineRoom, entry.room(), false);
                previousCaffeineRoom = entry.room();
            }

            if (event.type() == EventType.SUGGESTED && event.playerId()== initial.humanId() && event.privateReveal() != null) {
                registerPrivateEvidence(initial, event.privateReveal());
            }
        }

        actions.setOnDiceRequested(() -> human(BotAction.roll()));
        actions.setOnDiceRolled((a,b) -> { if (diceFinished != null) diceFinished.run(); });
        actions.setOnSecretPassageRequested(() -> human(BotAction.passage()));
        actions.setOnEndTurnRequested(() -> human(BotAction.end()));
        actions.setOnSuggestionConfirmed(selection -> human(BotAction.suggest(theory(selection))));
        actions.setOnAccusationConfirmed(selection -> human(BotAction.accuse(theory(selection))));
        installClicks(board);
        screen.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) { cleanup(); }
        });
        updateActions();
    }
    /**
     * Returns the result of the theory operation.
     *
     * @param s s (<code>AccusationCard.AccusationSelection</code>)
     * @return the resulting <code>Theory</code> value
     */
    private static Theory theory(AccusationCard.AccusationSelection s) {
        return new Theory(new CardRef(CardKind.ACTOR,s.actor().getName()), new CardRef(CardKind.WEAPON,s.weapon().getName()), new CardRef(CardKind.ROOM,s.room().getName()));
    }
    /**
     * Renders the card.
     *
     * @param ref ref (<code>CardRef</code>)
     * @return the resulting <code>Card</code> value
     */
    private static Card renderCard(CardRef ref) {
        return switch (ref.kind()) {
            case ACTOR -> {
                Actor card=GameSetup.createActors().stream().filter(a -> a.getName().equals(ref.name())).findFirst().orElseThrow();
                card.setNameToRender(card.getName());
                for (ActorsData d : ActorsData.values()) if(d.getName().equalsIgnoreCase(card.getName())) {
                    card.setRenderImages(d.getMainBackgroundImage(),d.getFrontCircleImage());
                    card.setCardBackGroundColor(d.getColor().darker().darker()); break;
                }
                yield card;
            }
            case WEAPON -> {
                Weapon card=GameSetup.createWeapons().stream().filter(w -> w.getName().equals(ref.name())).findFirst().orElseThrow();
                card.setNameToRender(card.getName());
                for (WeaponsData d : WeaponsData.values()) if(d.getName().equalsIgnoreCase(card.getName())) {
                    card.setRenderImages(d.getMainBackgroundImage(),d.getFrontCircleImage());
                    card.setCardBackGroundColor(new Color(60,35,25)); break;
                }
                yield card;
            }
            case ROOM -> {
                Room card=GameSetup.createRoomCards().stream().filter(r -> r.getName().equals(ref.name())).findFirst().orElseThrow();
                card.setNameToRender(card.getName());
                RoomsData d=RoomsData.fromRoomName(card.getName());
                if(d!=null) card.setRenderImages(d.getMainBackgroundImage(),d.getFrontCircleImage());
                card.setCardBackGroundColor(new Color(20,50,70)); yield card;
            }
        };
    }
    /**
     * Opens the match.
     *
     * @param presentation presentation (<code>SavedPresentation</code>)
     */
    private void recordReplay(View view, PublicReplay.Event event, int actorId) {
        try {
            screen.recordPublicReplay(event, actorId, view.currentPlayerId() == null ? -1 : view.currentPlayerId(),
                    view.players().stream().map(p -> new PublicReplay.Piece(p.id(), p.name(), p.x(), p.y(), p.eliminated())).toList());
        } catch (RuntimeException ex) { System.err.println("[REPLAY] " + ex.getMessage()); }
    }

    private void openMatch(SavedPresentation presentation, boolean newMatch) {
        recordReplay(state, newMatch ? PublicReplay.Event.START : PublicReplay.Event.RESUMED, -1);
        boolean intro = newMatch && state.history().size() == 1
                && state.lastEvent().type() == EventType.STARTED
                && screen.prepareOpeningDeal(() -> beginOfflineClock(presentation));
        screen.setVisible(true);
        startTurn(state);
        restoreDice(state);
        // Offline time is locally owned: start the full turn only after the deal.
        deadline = System.nanoTime() + presentation.secondsRemaining() * 1_000_000_000L;
        if (intro) {
            updateActions();
            SwingUtilities.invokeLater(() -> {
                if (!closed && !failed) {
                    screen.playOpeningDeal(state.players().stream().map(PublicPlayer::id).toList(),
                            state.humanId(), state.ownCards().size(), state.publicClues().size());
                }
            });
        } else {
            beginOfflineClock(presentation);
        }
    }

    private void beginOfflineClock(SavedPresentation presentation) {
        if (closed || failed || !screen.isShowing() || state.status() != Status.PLAYING) return;
        deadline = System.nanoTime() + presentation.secondsRemaining() * 1_000_000_000L;
        nextBotAt = System.nanoTime() + 550_000_000L;
        hud.updateTimer(presentation.secondsRemaining(), TURN_SECONDS);
        clock.start();
        updateActions();
    }
    /**
     * Performs the install clicks operation.
     *
     * @param component component (<code>Component</code>)
     */
    private void installClicks(Component component) {
        MouseAdapter listener=new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e) || e.isShiftDown() || !canInteract()) return;
                MoveOption m=destination(e);
                if(m!=null) human(BotAction.move(m));
            }
            @Override public void mouseMoved(MouseEvent e) {
                if(!canInteract() || !board.isHighlightMovesEnabled()) { board.clearPreviewPath(); return; }
                MoveOption m=destination(e);
                Player p=displayPlayers.get(state.humanId());
                if(m==null || p==null) { board.clearPreviewPath(); return; }
                board.setPreviewPath(DicePathfinder.findPath(board,p.getPiece(),new Point(m.x(),m.y()),rolledTotal));
            }
            @Override public void mouseExited(MouseEvent e) {
                if(board.pixelToTile(SwingUtilities.convertPoint(e.getComponent(),e.getPoint(),board))==null) board.clearPreviewPath();
            }
        };
        component.addMouseListener(listener);
        component.addMouseMotionListener(listener);
        if(component instanceof Container container) for(Component child:container.getComponents()) installClicks(child);
    }
    /**
     * Returns the result of the destination operation.
     *
     * @param e event supplied by the caller
     * @return the resulting <code>MoveOption</code> value
     */
    private MoveOption destination(MouseEvent e) {
        Point tile=board.pixelToTile(SwingUtilities.convertPoint(e.getComponent(),e.getPoint(),board));
        if(tile==null) return null;
        return state.humanActions().stream().flatMap(s -> s.moves().stream()).filter(m -> m.x()==tile.x && m.y()==tile.y).findFirst().orElse(null);
    }
    /**
     * Checks whether this object can interact.
     *
     * @return whether the requested interact operation is possible
     */
    private boolean canInteract() {
        return !screen.isOpeningDealPending() && !busy && !closed && !failed && !updating && state.refutationChoice().isEmpty() && !screen.isTurnTransitionActive() && state.humanTurn() && System.nanoTime()<deadline;
    }
    /**
     * Performs the human operation.
     *
     * @param action action (<code>BotAction</code>)
     */
    private void human(BotAction action) {
        if(!canInteract() || state.humanActions().map(s -> !s.allows(action,catalogue)).orElse(true)) return;
        long revision=state.revision(); execute(() -> engine.submitHuman(revision,action));
    }
    /**
     * Performs the tick operation.
     */
    private void tick() {
        if(closed || failed || screen.isOpeningDealPending() || state.status()!=Status.PLAYING) return;
        long now=System.nanoTime(); int seconds=(int)Math.max(0,Math.ceil((deadline-now)/1_000_000_000.0));
        hud.updateTimer(seconds,TURN_SECONDS);
        if(busy || updating || screen.isTurnTransitionActive()) return;
        if(state.refutationChoice().isPresent()) {
            RefutationChoice choice = state.refutationChoice().orElseThrow();
            if(now >= refutationDeadline || seconds == 0) {
                closeRefutationDialog();
                execute(() -> engine.resolveRefutationAutomatically(choice.revision()));
            }
            return;
        }
        if(seconds==0) { long turn=state.turn(); execute(() -> engine.expireTurn(turn)); }
        else if(!state.humanTurn() && now>=nextBotAt) { long revision=state.revision(); execute(() -> engine.stepBot(revision)); }
        else if(lastInteractive!=canInteract()) updateActions();
    }
    /**
     * Executes the value or state handled by this method.
     *
     * @param operation operation (<code>Callable&lt;Result&gt;</code>)
     */
    private void execute(Callable<Result> operation) {
        if(busy || closed || failed) return;
        busy=true; board.clearPreviewPath(); updateActions();
        SwingWorker<Result,Void> task=new SwingWorker<>() {
            private Exception statisticsError;
            @Override protected Result doInBackground() throws Exception {
                Result result = operation.call();
                View view = result.view();
                if (result.accepted() && (view.status() == Status.WON || view.status() == Status.NO_WINNER)) {
                    try {
                        ui.profile.ProfileStatistics.Outcome outcome = view.status() == Status.NO_WINNER
                                ? ui.profile.ProfileStatistics.Outcome.DRAW
                                : view.winnerId().orElseThrow() == view.humanId()
                                ? ui.profile.ProfileStatistics.Outcome.WIN : ui.profile.ProfileStatistics.Outcome.LOSS;
                        ui.profile.ProfileStatistics.recordOffline(statisticsProfile, engine.statisticsId(), outcome);
                    } catch (Exception ex) { statisticsError = ex; }
                }
                return result;
            }
            @Override protected void done() {
                if(closed) return; worker=null;
                try {
                    Result r=get();
                    if(!r.accepted()) {
                        busy=false; state=r.view(); updateActions();
                        if (state.refutationChoice().isPresent() && refutationDialog != null) refutationDialog.allowRetry();
                        else if (state.refutationChoice().isEmpty()) closeRefutationDialog();
                        screen.showNotification(NoirToastManager.Type.WARNING,"ACTION REJECTED",r.message());
                        nextBotAt=System.nanoTime()+1_000_000_000L; return;
                    }
                    if (statisticsError != null) {
                        screen.showNotification(NoirToastManager.Type.ERROR, "STATISTICS NOT SAVED",
                                "The local result could not be archived.");
                        utils.AppLog.error(OfflineMatchScreen.class, "Could not save offline match statistics.", statisticsError);
                    }
                    View previous=state, next=r.view();
                    if (next.refutationChoice().isPresent()) {
                        // The previous event has already been presented; do not animate or record it again.
                        state = next;
                        busy = false;
                        showRefutationChoice(next.refutationChoice().orElseThrow());
                        updateActions();
                        return;
                    }
                    closeRefutationDialog();
                    Event event=next.lastEvent();
                    if(event.type()==EventType.DICE) animateDice(event,() -> present(previous,next));
                    else if(event.type()==EventType.MOVED || event.type()==EventType.PASSAGE) animateMove(next,() -> present(previous,next));
                    else if (event.type() == EventType.SUGGESTED && event.refuterId() != null) {
                        Card face = event.playerId() == next.humanId() && event.privateReveal() != null
                                ? renderCard(event.privateReveal()) : null;
                        // busy remains true until the animation completes, so no bot action can overtake it.
                        if (screen.animateRefutation(event.refuterId(), event.playerId(), face,
                                () -> present(previous, next))) {
                            animatedRefutationRevision = event.revision();
                        } else present(previous, next);
                    } else present(previous,next);
                } catch(Exception ex) { fail(ex); }
            }
        };
        worker=task; task.execute();
    }
    /**
     * Shows the refutation choice.
     *
     * @param choice choice (<code>RefutationChoice</code>)
     */
    private void showRefutationChoice(RefutationChoice choice) {
        closeRefutationDialog();
        refutationDeadline = Math.min(deadline, System.nanoTime() + REFUTATION_SECONDS * 1_000_000_000L);
        List<Card> eligible = choice.eligibleCards().stream().map(OfflineMatchScreen::renderCard).toList();
        if (System.nanoTime() >= refutationDeadline) {
            execute(() -> engine.resolveRefutationAutomatically(choice.revision()));
            return;
        }
        PublicPlayer investigator = player(state, choice.investigatorId());
        String name = investigator == null ? "Detective" : investigator.name();
        refutationDialog = new RefutationDialog(screen, name, theoryText(choice.theory()), eligible,
                refutationDeadline, card -> {
            if (closed || failed || busy || updating || state.refutationChoice().isEmpty()
                    || state.refutationChoice().orElseThrow().revision() != choice.revision())
                throw new IllegalStateException("Refutation is no longer available");
            if (System.nanoTime() >= refutationDeadline) {
                closeRefutationDialog();
                execute(() -> engine.resolveRefutationAutomatically(choice.revision()));
                return;
            }
            CardRef selected = DeustoBotAdapter.card(card);
            execute(() -> engine.selectRefutationCard(choice.revision(), selected));
        });
        refutationDialog.open();
    }

    /**
     * Closes the refutation dialog.
     */
    private void closeRefutationDialog() {
        if (refutationDialog != null) { refutationDialog.dispose(); refutationDialog = null; }
    }

    /**
     * Performs the animate dice operation.
     *
     * @param e event supplied by the caller
     * @param done done (<code>Runnable</code>)
     */
    private void animateDice(Event e,Runnable done) {
        rolledTotal=e.firstDie()+e.secondDie();
        hud.setPhase("ROLLING DICE"); actions.clearDiceResult();
        final boolean[] complete={false};
        Runnable finish=() -> {
            if(complete[0] || closed) return;
            complete[0]=true; stopFallback(); diceFinished=null;
            dice.setVisible(false); hud.setDiceResult(e.firstDie(),e.secondDie()); done.run();
        };
        diceFinished=finish;
        animationFallback=new Timer(6000,ev -> finish.run()); animationFallback.setRepeats(false); animationFallback.start();
        try { dice.playServerRoll(e.firstDie(),e.secondDie()); } catch(RuntimeException ex) { finish.run(); }
    }
    /**
     * Performs the animate move operation.
     *
     * @param next next (<code>View</code>)
     * @param done done (<code>Runnable</code>)
     */
    private void animateMove(View next,Runnable done) {
        Event event=next.lastEvent(); Player proxy=displayPlayers.get(event.playerId()); PublicPlayer target=player(next,event.playerId());
        if(proxy==null || target==null) { fail(new IllegalStateException("Missing display piece")); return; }
        var piece=proxy.getPiece(); Point destination=new Point(target.x(),target.y()); int originX=piece.getX(),originY=piece.getY();
        final boolean[] complete={false};
        Runnable finish=() -> {
            if(complete[0] || closed) return;
            complete[0]=true; stopFallback();
            if(board.isMovementAnimating()) board.cancelMovementAnimation();
            try { board.movePiece(piece,originX,originY,target.x(),target.y()); done.run(); }
            catch(RuntimeException ex) { fail(ex); }
        };
        if(event.type()==EventType.PASSAGE) { finish.run(); return; }
        try {
            List<Point> path=DicePathfinder.findPath(board,piece,destination,rolledTotal>0?rolledTotal:12);
            if(path.size()<2) { finish.run(); return; }
            animationFallback=new Timer(6000,e -> finish.run()); animationFallback.setRepeats(false); animationFallback.start();
            board.animatePieceMovement(piece,path,finish); if(!board.isMovementAnimating()) finish.run();
        } catch(RuntimeException ex) { finish.run(); }
    }
    /**
     * Stops the fallback.
     */
    private void stopFallback() { if(animationFallback!=null) { animationFallback.stop(); animationFallback=null; } }
    /**
     * Performs the present operation.
     *
     * @param previous previous (<code>View</code>)
     * @param next next (<code>View</code>)
     */
    private void present(View previous,View next) {
        if(closed) return;
        try {
            Event e=next.lastEvent();
            for(PublicPlayer p:next.players()) if(p.eliminated()) {
                Player proxy=displayPlayers.remove(p.id());
                if(proxy!=null) { board.removePiece(proxy.getPiece()); proxy.eliminate(); }
            }
            state=next;
            PublicReplay.Event publicEvent = switch (e.type().name()) {
                case "MOVED" -> PublicReplay.Event.MOVE;
                case "PASSAGE" -> PublicReplay.Event.PASSAGE;
                case "DICE" -> PublicReplay.Event.DICE;
                case "SUGGESTED" -> PublicReplay.Event.SUGGESTION;
                case "ACCUSED" -> PublicReplay.Event.ACCUSATION;
                case "TURN_ENDED" -> PublicReplay.Event.TURN;
                case "TIMEOUT" -> PublicReplay.Event.TIMEOUT;
                default -> PublicReplay.Event.OTHER;
            };
            recordReplay(next, publicEvent, e.playerId());
            if(!next.history().isEmpty()) record(next,next.history().getLast());
            if(previous.turn()!=next.turn() || next.status()!=Status.PLAYING) startTurn(next);
            else if(e.type()==EventType.MOVED || e.type()==EventType.PASSAGE) hud.setRemainingMoves(0);
            notifyEvent(next,e);
            if (e.playerId() == next.humanId()
                    && (e.type() == EventType.MOVED || e.type() == EventType.PASSAGE)) {
                PublicPlayer before = player(previous, next.humanId());
                PublicPlayer after = player(next, next.humanId());
                if (before != null && after != null) {
                    screen.recordCaffeineRoomEntry(before.room(), after.room());
                }
            }
            busy=false; nextBotAt=System.nanoTime()+450_000_000L; updateActions();
            if ((next.status() == Status.WON || next.status() == Status.NO_WINNER) && !terminalShown) {
                terminalShown = true;
                clock.stop();
                screen.stopTurnTransition();
                history.record(
                        GameEvent.Type.GAME_FINISHED,
                        null,
                        "System",
                        "Investigation finished."
                );
                showWinnerScreen(next);
            }
        } catch(RuntimeException ex) { fail(ex); }
    }

    /**
     * Shows the winner screen.
     *
     * @param result result (<code>View</code>)
     */
    private void showWinnerScreen(View result) {
        if (closed) {
            return;
        }
        if (result.status() != Status.WON
                && result.status() != Status.NO_WINNER) {
            return;
        }
        int winnerId = result.winnerId().orElse(-1);
        PublicPlayer winner = winnerId >= 0 ? player(result, winnerId) : null;
        String winnerName = winner == null ? "No winner" : winner.name();
        boolean humanWon = winnerId == result.humanId() && result.status() == Status.WON;
        Theory solution = result.finalSolution().orElseThrow(() -> new IllegalStateException("Finished match has no final solution."));
        WinnerScreen winnerScreen = new WinnerScreen(
                winnerId,
                winnerName,
                solution.actor().name(),
                solution.weapon().name(),
                solution.room().name(),
                result.humanId(),
                "RETURN TO MAIN MENU",
                null
        );
        recordReplay(result, PublicReplay.Event.FINISHED, winnerId);
        winnerScreen.setPublicReplay(screen.publicReplaySnapshot());
        winnerScreen.setLocationRelativeTo(screen);
        winnerScreen.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                returnToMenu();
            }
        });

        // Release the offline match without reopening the menu.
        cleanup(false);

        // Dispose the previous investigation window.
        screen.dispose();

        // Display the result.
        winnerScreen.setVisible(true);

        // Play result music after disposing the board.
        MusicManager music = MusicManager.getInstance();

        if (humanWon) {
            music.playVictoryMusic();
        } else {
            music.playDefeatMusic();
        }
    }

    /**
     * Notifies the event.
     *
     * @param v v (<code>View</code>)
     * @param e event supplied by the caller
     */
    private void notifyEvent(View v, Event e) {
        PublicPlayer p = player(v, e.playerId());
        String name = p == null ? "Detective" : p.name();
        switch(e.type()) {
            case SUGGESTED -> handleSuggestionResult(v,e);
            case ACCUSED -> {
                if (Boolean.TRUE.equals(e.correctAccusation())) {
                    screen.showNotification(NoirToastManager.Type.SUCCESS, "CASE SOLVED", name + " has Solved the murder.");
                } else {
                    screen.notifyAccusationIncorrect(name);
                }
            }
            case TIMEOUT -> screen.showNotification(NoirToastManager.Type.ERROR, "TURN EXPIRED", name + " ran out of time.");

            case PASSAGE -> screen.showNotification(NoirToastManager.Type.INFO, "SECRET PASSAGE", name + " used a secret passage.");

            default -> {}
        }
    }

    /**
     * Handles the suggestion result.
     *
     * @param v v (<code>View</code>)
     * @param e event supplied by the caller
     */
    private void handleSuggestionResult(View v, Event e) {
        PublicPlayer Investigator = player(v, e.playerId());

        String InvestigatorName = Investigator == null ? "Detective" : Investigator.name();

        screen.getChat().addSystemMessage(InvestigatorName + " suggests: " + theoryText(e.theory()));

        if (e.refuterId() == null) {
            String message = InvestigatorName + "'s suggestion could not be refuted.";
            screen.getChat().addSystemMessage(message);
            screen.showNotification(NoirToastManager.Type.INFO, "NO REFUTATION",message);
            return;
        }

        PublicPlayer refuter = player(v, e.refuterId());
        String refuterName = refuter == null ? "Detective" : refuter.name();
        String publicMessage = refuterName + " has refuted " + InvestigatorName + "'s suggestion.";
        screen.getChat().addSystemMessage(publicMessage);

        if (e.playerId() == v.humanId() && e.privateReveal() != null) {
            CardRef evidence = e.privateReveal();
            registerPrivateEvidence(v, evidence);
            String privateMessage = refuterName + " revealed " + evidence.name() + " ("+ evidence.kind() + ").";
            screen.getChat().addSystemMessage("[PRIVATE] " + privateMessage);
            screen.showNotification(NoirToastManager.Type.SUCCESS, "Private Evidence Revealed",privateMessage);
            // Keep the original accessible dialog if animation is disabled or unavailable.
            if (animatedRefutationRevision != e.revision()) {
                notice(screen, "PRIVATE EVIDENCE REVEALED", "Only you can see this evidence", privateMessage,false);
            }
        } else {
            screen.showNotification(NoirToastManager.Type.INFO, "SUGGESTION REFUTED",publicMessage);
        }
    }

    /**
     * Registers the private evidence.
     *
     * @param v v (<code>View</code>)
     * @param evidence evidence (<code>CardRef</code>)
     */
    private void registerPrivateEvidence(View v, CardRef evidence) {
        if (evidence == null) {
            return;
        }
        if (!revealedEvidence.add(evidence)) {
            return;
        }
        Player human = displayPlayers.get(v.humanId());
        if (human != null){
            human.addDetectiveNote(renderCard(evidence));
        }
    }



    /**
     * Records the value or state handled by this method.
     *
     * @param v v (<code>View</code>)
     * @param entry entry (<code>PublicEvent</code>)
     */
    private void record(View v,PublicEvent entry) {
        Event e=entry.event(); PublicPlayer p=player(v,e.playerId());
        GameEvent.Type type=switch(e.type()) {
            case STARTED -> GameEvent.Type.GAME_STARTED;
            case MOVED,PASSAGE -> GameEvent.Type.PLAYER_MOVED;
            case SUGGESTED -> GameEvent.Type.SUGGESTION_MADE;
            case ACCUSED -> Boolean.TRUE.equals(e.correctAccusation())?GameEvent.Type.ACCUSATION_CORRECT:GameEvent.Type.ACCUSATION_INCORRECT;
            case TURN_ENDED,TIMEOUT -> GameEvent.Type.TURN_ENDED;
            case CLOSED -> GameEvent.Type.GAME_FINISHED;
            default -> GameEvent.Type.CUSTOM;
        };
        history.record(type,p==null?null:p.id(),p==null?"System":p.name(),describe(v,entry));
        if (e.type() == EventType.SUGGESTED && e.refuterId() != null) {
            PublicPlayer refuter = player(v, e.refuterId());
            String refuterName = refuter == null ? "Detective" : refuter.name();
            String investigatorName = p == null ? "Detective" : p.name();
            history.record(GameEvent.Type.SUGGESTION_REFUTED, e.refuterId(),refuterName, refuterName + " refuted " + investigatorName + "'s suggestion.");
        }
    }
    /**
     * Starts the turn.
     *
     * @param next next (<code>View</code>)
     */
    private void startTurn(View next) {
        closeRefutationDialog();
        deadline=System.nanoTime()+TURN_SECONDS*1_000_000_000L;
        nextBotAt=System.nanoTime()+550_000_000L; rolledTotal=0;
        actions.closeInvestigationDialogs(); actions.clearDiceResult();
        PublicPlayer p=next.status()!=Status.PLAYING || next.currentPlayerId()==null?null:player(next,next.currentPlayerId());
        hud.startTurn(p==null?null:p.name()); screen.setActivePlayer(p==null?null:p.name());
        if(p!=null) history.record(GameEvent.Type.TURN_STARTED,p.id(),p.name(),p.name()+" is investigating.");
    }
    /**
     * Restores the dice.
     *
     * @param view view (<code>View</code>)
     */
    private void restoreDice(View view) {
        if(view.currentPlayerId()==null) return;
        boolean moved=false;
        for(int i=view.history().size()-1;i>=0;i--) {
            Event e=view.history().get(i).event();
            if(e.type()==EventType.TURN_ENDED || e.type()==EventType.TIMEOUT || e.type()==EventType.ACCUSED) break;
            if(e.playerId()!=view.currentPlayerId()) continue;
            if(e.type()==EventType.MOVED || e.type()==EventType.PASSAGE) moved=true;
            if(e.type()==EventType.DICE) { rolledTotal=e.firstDie()+e.secondDie(); hud.setDiceResult(e.firstDie(),e.secondDie()); hud.setRemainingMoves(moved?0:rolledTotal); break; }
        }
    }
    /**
     * Updates the actions.
     */
    private void updateActions() {
        lastInteractive=canInteract();
        BotSnapshot s=lastInteractive?state.humanActions().orElse(null):null;
        actions.getDiceButton().setEnabled(s!=null&&s.canRoll());
        actions.getSecretPassageButton().setEnabled(s!=null&&s.passageDestination()!=null);
        actions.getSuggestionButton().setEnabled(s!=null&&s.canSuggest());
        actions.getAccusationButton().setEnabled(s!=null&&s.mustAccuse());
        actions.getEndTurnButton().setEnabled(s!=null&&s.canEnd());
        actions.setSuggestionRoom(s!=null&&s.canSuggest()?s.currentRoom():null);
        saveButton.setEnabled(!screen.isOpeningDealPending()&&!busy&&!closed&&!failed&&!updating&&state.status()==Status.PLAYING&&state.refutationChoice().isEmpty());
        Set<Point> points=new HashSet<>(); if(s!=null) s.moves().forEach(m -> points.add(new Point(m.x(),m.y())));
        board.setReachableTiles(points);
        hud.setPhase(state.status()!=Status.PLAYING?"CASE CLOSED":failed?"INVESTIGATION ERROR":screen.isOpeningDealPending()?"DEALING THE EVIDENCE":busy?"PROCESSING":state.refutationChoice().isPresent()?"CHOOSE PRIVATE EVIDENCE":!state.humanTurn()?"AI INVESTIGATING":s!=null&&s.mustAccuse()?"FINAL ACCUSATION REQUIRED":s!=null&&s.canSuggest()?"MAKE A SUGGESTION":s!=null&&s.canRoll()?"ROLL THE DICE":s!=null&&!s.moves().isEmpty()?"SELECT DESTINATION":"END YOUR TURN");
    }
    /**
     * Performs the fail operation.
     *
     * @param ex ex (<code>Exception</code>)
     */
    private void fail(Exception ex) {
        if(closed || failed) return;
        failed=true; busy=false; clock.stop(); stopFallback(); diceFinished=null;
        closeRefutationDialog();
        actions.closeInvestigationDialogs(); updateActions(); error(screen,message(ex));
    }
    /**
     * Saves the value or state handled by this method.
     */
    private void save() {
        if(screen.isOpeningDealPending() || busy || closed || failed || updating || state.status()!=Status.PLAYING || state.refutationChoice().isPresent()) return;
        updating=true; updateActions(); Path target=null;
        try {
            if(!confirm(screen,"ARCHIVE INVESTIGATION","Optional notes for your saved case",scroll(notes),"CHOOSE FILE",false)) return;
            target=chooseFile(screen,true);
        } finally { updating=false; updateActions(); }
        if(target==null || busy || closed) return;
        final Path destination=target;
        SavedPresentation presentation;
        try {
            presentation = new SavedPresentation(
                    (int) Math.min(TURN_SECONDS, Math.max(0,
                            Math.ceil((deadline - System.nanoTime()) / 1_000_000_000.0))),
                    notes.getText(), actions.notebook().markedCards(), actions.notebook().getPlayerName());
        }
        catch(IllegalArgumentException ex) { error(screen, ex.getMessage()); return; }
        busy=true; updateActions(); SwingWorker<Void,Void> task=new SwingWorker<>() {
            @Override protected Void doInBackground() throws Exception { engine.save(destination,presentation); return null; }
            @Override protected void done() { if(closed)return; worker=null; busy=false; updateActions(); try {get();screen.showNotification(NoirToastManager.Type.SUCCESS,"CASE SAVED",destination.getFileName().toString());}catch(Exception e){error(screen,message(e));} }
        }; worker=task; task.execute();
    }
    /**
     * Performs the request close operation.
     */
    private void requestClose() {
        if(closed || updating) return;
        updating=true; boolean answer;
        try { answer=confirm(screen,"LEAVE INVESTIGATION","Unsaved progress will be lost",copy("Save your case first if you want to continue it later."),"LEAVE",true); }
        finally { updating=false; }
        if(answer) { cleanup(); screen.dispose(); }
    }
    /**
     * Performs the cleanup operation.
     * Delegates to <code>cleanup</code>.
     */
    private void cleanup() {
        cleanup(true);
    }
    /**
     * Performs the cleanup operation.
     *
     * @param reopenMenu reopen menu (<code>boolean</code>)
     */
    private void cleanup(boolean reopenMenu) {
        if (closed) {
            return;
        }
        closed = true;
        clock.stop();
        stopFallback();
        diceFinished = null;
        closeRefutationDialog();
        actions.closeInvestigationDialogs();
        screen.stopTurnTransition();
        board.cancelMovementAnimation();
        if (worker != null) {
            worker.cancel(true);
        }
        closeAsync(engine);
        if (reopenMenu) {
            returnToMenu();
        }
    }
    /**
     * Performs the return to menu operation.
     * Delegates to <code>SwingUtilities.invokeLater</code>.
     */
    private void returnToMenu() {
        SwingUtilities.invokeLater(() -> {
            MusicManager music = MusicManager.getInstance();
            music.setMenuIntensity(1f);
            music.playMenuMusic();
            if (parentMenu != null) {
                parentMenu.setVisible(true);
            } else {
                open(null);
            }
        });
    }
    /**
     * Closes the async.
     *
     * @param engine engine (<code>LocalMatchEngine</code>)
     */
    private static void closeAsync(LocalMatchEngine engine) { Thread t=new Thread(engine::close,"Offline-Cleanup"); t.setDaemon(true); t.start(); }
    /**
     * Returns the result of the player operation.
     *
     * @param view view (<code>View</code>)
     * @param id ID (<code>int</code>)
     * @return the resulting <code>PublicPlayer</code> value
     */
    private static PublicPlayer player(View view,int id) { return view.players().stream().filter(p -> p.id()==id).findFirst().orElse(null); }
    /**
     * Returns the result of the theory text operation.
     *
     * @param t t (<code>Theory</code>)
     * @return the resulting <code>String</code> value
     */
    private static String theoryText(Theory t) { return t.actor().name()+" / "+t.weapon().name()+" / "+t.room().name(); }
    /**
     * Returns the result of the describe operation.
     *
     * @param v v (<code>View</code>)
     * @param entry entry (<code>PublicEvent</code>)
     * @return the resulting <code>String</code> value
     */
    private static String describe(View v, PublicEvent entry) {
        Event e=entry.event(); PublicPlayer p=player(v,e.playerId()); String name=p==null?"System":p.name();
        return "["+e.revision()+"] "+switch(e.type()) {
            case STARTED -> "Investigation started"; case DICE -> name+" rolled "+e.firstDie()+" + "+e.secondDie();
            case MOVED -> name+" moved to "+(entry.room()==null?"("+entry.x()+", "+entry.y()+")":entry.room()); case PASSAGE -> name+" used the secret passage to "+entry.room();
            case SUGGESTED -> name+" suspects: "+theoryText(e.theory())+". "+(e.refuterId()==null?"No refutation":player(v,e.refuterId()).name()+" refuted")+(e.privateReveal()==null?"":". Private evidence: "+e.privateReveal().name());
            case ACCUSED -> name+" accuses: "+theoryText(e.theory())+" · "+(Boolean.TRUE.equals(e.correctAccusation())?"CORRECT":"INCORRECT");
            case TURN_ENDED -> name+" ended the turn"; case TIMEOUT -> name+" ran out of time"+(entry.eliminated()?" and was eliminated":""); case CLOSED -> "Session closed";
        };
    }
    /**
     * Returns the result of the choose file operation.
     * Delegates to <code>choosePath</code>.
     *
     * @param owner owner (<code>Component</code>)
     * @param save save (<code>boolean</code>)
     * @return the resulting <code>Path</code> value
     */
    private static Path chooseFile(Component owner,boolean save) {
        return choosePath(owner,DEFAULT_SAVE,".dmoff",save);
    }
    /**
     * Returns the result of the choose path operation.
     *
     * @param owner owner (<code>Component</code>)
     * @param initial initial (<code>Path</code>)
     * @param extension extension (<code>String</code>)
     * @param save save (<code>boolean</code>)
     * @return the resulting <code>Path</code> value
     */
    private static Path choosePath(Component owner,Path initial,String extension,boolean save) {
        Path absolute=initial.toAbsolutePath().normalize();
        NoirDialog dialog=dialog(owner,save?"ARCHIVE CASE FILE":"OPEN CASE FILE",save?"Choose where to store your file":"Select a saved investigation");
        JTextField path=new NoirTextField(absolute.toString());
        JTextField directory=new NoirTextField(absolute.getParent().toString());
        DefaultListModel<Path> entries=new DefaultListModel<>(); JList<Path> list=new JList<>(entries);
        list.setFont(BODY); list.setBackground(SURFACE); list.setForeground(IVORY); list.setSelectionBackground(new Color(83,42,55)); list.setSelectionForeground(IVORY);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); list.setFixedCellHeight(29);
        list.setCellRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> l,Object value,int index,boolean selected,boolean focus){
                JLabel label=(JLabel)super.getListCellRendererComponent(l,value,index,selected,focus);
                if(value instanceof Path entry) label.setText((Files.isDirectory(entry)?"[ DIR ]   ":"[ FILE ]  ")+entry.getFileName());
                label.setBackground(selected?new Color(83,42,55):SURFACE); label.setForeground(IVORY); label.setFont(BODY); return label;
            }
        });
        JLabel feedback=new JLabel(" "); feedback.setForeground(MUTED); feedback.setFont(BODY); feedback.setAlignmentX(Component.LEFT_ALIGNMENT);
        Path[] current={absolute.getParent()}; Path[] selected={null}; boolean[] browsingInitialized={false};
        java.util.function.Consumer<Path> browse=folder -> {
            Path dir=folder.toAbsolutePath().normalize();
            if(!Files.isDirectory(dir)) { feedback.setText("Directory not found. Enter another folder."); return; }
            try(var stream=Files.list(dir)) {
                List<Path> items=stream.filter(f -> Files.isDirectory(f)||f.toString().toLowerCase(Locale.ROOT).endsWith(extension))
                        .sorted(Comparator.comparing((Path f)->!Files.isDirectory(f)).thenComparing(f->f.getFileName().toString(),String.CASE_INSENSITIVE_ORDER)).limit(2000).toList();
                current[0]=dir; directory.setText(dir.toString()); entries.clear(); items.forEach(entries::addElement);
                if(browsingInitialized[0]&&save) {
                    Path name=absolute.getFileName();
                    try {Path typed=Path.of(path.getText().strip()); if(typed.getFileName()!=null&&!typed.toString().isBlank())name=typed.getFileName();}catch(InvalidPathException ignored){}
                    path.setText(dir.resolve(name).toString());
                }
                browsingInitialized[0]=true;
                feedback.setText(items.isEmpty()?"No matching files in this folder.":items.size()+" entries · double-click a folder to open it");
            } catch(java.io.IOException|SecurityException ex) {feedback.setText("Cannot read this directory.");}
        };
        JButton go=dialogButton("OPEN FOLDER","",NoirActionButton.Style.SECONDARY), up=dialogButton("PARENT","",NoirActionButton.Style.SECONDARY);
        go.setPreferredSize(new Dimension(130,38)); up.setPreferredSize(new Dimension(110,38));
        Runnable navigate=()-> {try{browse.accept(Path.of(directory.getText().strip()));}catch(InvalidPathException ex){feedback.setText("Invalid directory path.");}};
        go.addActionListener(e->navigate.run()); directory.addActionListener(e->navigate.run());
        up.addActionListener(e->{if(current[0].getParent()!=null)browse.accept(current[0].getParent());});
        list.addListSelectionListener(e->{if(!e.getValueIsAdjusting()&&list.getSelectedValue()!=null&&!Files.isDirectory(list.getSelectedValue()))path.setText(list.getSelectedValue().toString());});
        list.addMouseListener(new MouseAdapter(){@Override public void mouseClicked(MouseEvent e){if(e.getClickCount()==2&&list.getSelectedValue()!=null&&Files.isDirectory(list.getSelectedValue()))browse.accept(list.getSelectedValue());}});
        Path existing=current[0]; while(existing!=null&&!Files.isDirectory(existing))existing=existing.getParent(); if(existing!=null)browse.accept(existing);
        JPanel navigation=new JPanel(new BorderLayout(8,0)); navigation.setOpaque(false); navigation.add(directory,BorderLayout.CENTER); JPanel navButtons=new JPanel(new GridLayout(1,2,5,0)); navButtons.setOpaque(false); navButtons.add(up); navButtons.add(go); navigation.add(navButtons,BorderLayout.EAST);
        JPanel body=vertical(); body.add(section("DIRECTORY")); body.add(Box.createVerticalStrut(5)); navigation.setAlignmentX(Component.LEFT_ALIGNMENT); navigation.setMaximumSize(new Dimension(Integer.MAX_VALUE,navigation.getPreferredSize().height)); body.add(navigation); body.add(Box.createVerticalStrut(8));
        JScrollPane files=scroll(list); files.setPreferredSize(new Dimension(580,190)); files.setAlignmentX(Component.LEFT_ALIGNMENT); body.add(files); body.add(Box.createVerticalStrut(5)); body.add(feedback); body.add(Box.createVerticalStrut(10)); body.add(section("FILE PATH")); path.setAlignmentX(Component.LEFT_ALIGNMENT); path.setMaximumSize(new Dimension(Integer.MAX_VALUE,path.getPreferredSize().height)); body.add(path); body.add(Box.createVerticalStrut(12));
        JButton accept=dialogButton(save?"SAVE FILE":"OPEN FILE","",NoirActionButton.Style.PRIMARY), cancel=dialogButton("CANCEL","",NoirActionButton.Style.SECONDARY);
        accept.setPreferredSize(new Dimension(280,48)); cancel.setPreferredSize(new Dimension(280,48)); JPanel buttons=new JPanel(new GridLayout(1,2,8,0)); buttons.setOpaque(false); buttons.add(accept); buttons.add(cancel); buttons.setAlignmentX(Component.LEFT_ALIGNMENT); body.add(buttons);
        accept.addActionListener(e->{
            try {
                String value=path.getText().strip(); if(value.isEmpty()){feedback.setText("Enter a file path.");return;}
                Path file=Path.of(value); if(!file.isAbsolute())file=current[0].resolve(file); file=file.normalize();
                if(Files.isDirectory(file)){feedback.setText("Select a file, not a directory.");return;}
                if(save&&!file.toString().toLowerCase(Locale.ROOT).endsWith(extension))file=Path.of(file+extension);
                if(Files.isDirectory(file)){feedback.setText("The target is a directory.");return;}
                if(!save&&(!Files.isRegularFile(file)||!file.toString().toLowerCase(Locale.ROOT).endsWith(extension))){feedback.setText("Choose an existing "+extension+" file.");return;}
                if(save&&Files.exists(file)&&!confirm(dialog,"OVERWRITE FILE","Replace the existing file",copy(file.getFileName().toString()),"OVERWRITE",true))return;
                selected[0]=file; dialog.dispose();
            }catch(InvalidPathException ex){feedback.setText("Invalid file path.");}
        });
        cancel.addActionListener(e->dialog.dispose()); path.addActionListener(e->accept.doClick());
        dialog.setBody(body); dialog.pack(); dialog.open(); dialog.dispose(); return selected[0];
    }
    /**
     * Performs the laboratory operation.
     *
     * @param owner owner (<code>JFrame</code>)
     */
    private static void laboratory(JFrame owner) {
        JTextField games=new NoirTextField("4"), actions=new NoirTextField("600");
        JPanel panel=fields(); addField(panel,"NUMBER OF MATCHES (1–100)",games); addField(panel,"ACTION LIMIT (50–5000)",actions);
        int gameCount, actionLimit;
        while(true){
            if(!confirm(owner,"AI LABORATORY","Simulate and compare detective strategies",panel,"RUN SIMULATION",false))return;
            try{gameCount=Integer.parseInt(games.getText().strip()); actionLimit=Integer.parseInt(actions.getText().strip()); if(gameCount<1||gameCount>100||actionLimit<50||actionLimit>5000)throw new NumberFormatException();break;}
            catch(NumberFormatException ex){error(owner,"Enter between 1 and 100 matches and between 50 and 5000 actions.");}
        }
        final int total=gameCount, limit=actionLimit;
        JProgressBar progress=progress(total); JButton cancel=dialogButton("CANCEL","Stop the experiment",NoirActionButton.Style.SECONDARY);
        JPanel controls=vertical(); controls.add(progress); controls.add(Box.createVerticalStrut(12)); controls.add(cancel);
        NoirDialog dialog=progressDialog(owner,"RUNNING EXPERIMENT","Simulating matches without a board",controls);
        SwingWorker<OfflineLaboratory.Report,Integer> task=new SwingWorker<>() {
            @Override protected OfflineLaboratory.Report doInBackground(){return OfflineLaboratory.run(total,20261204L,limit,n -> publish(n));}
            @Override protected void process(List<Integer> chunks){progress.setValue(chunks.getLast());}
            @Override protected void done(){
                dialog.dispose(); if(isCancelled())return;
                try {
                    var report=get(); JTextArea text=area(18); text.setColumns(55); text.setText(report.summary()); text.setCaretPosition(0);
                    if(options(owner,"EXPERIMENT RESULTS","AI performance and investigation statistics",scroll(text),new String[]{"EXPORT CSV","CLOSE"},new String[]{"Save the full report","Return to the menu"},false)==0) {
                        Path target=choosePath(owner,Path.of("offline-ai-results.csv"),".csv",true);
                        if(target!=null) {Files.createDirectories(target.toAbsolutePath().getParent());Files.writeString(target,report.csv());}
                    }
                } catch(Exception ex){error(owner,message(ex));}
            }
        };
        cancel.addActionListener(e -> {cancel.setEnabled(false); task.cancel(true);}); task.execute(); dialog.open();
    }
    /**
     * Returns the result of the progress dialog operation.
     *
     * @param owner owner (<code>Component</code>)
     * @param title title (<code>String</code>)
     * @param subtitle subtitle (<code>String</code>)
     * @param content content (<code>JComponent</code>)
     * @return the resulting <code>NoirDialog</code> value
     */
    private static NoirDialog progressDialog(Component owner,String title,String subtitle,JComponent content) {
        NoirDialog dialog=dialog(owner,title,subtitle); dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        JPanel body=vertical();
        if(content==null) { JProgressBar progress=progress(100); progress.setIndeterminate(true); progress.setStringPainted(false); body.add(progress); }
        else body.add(content);
        dialog.setBody(body); dialog.pack(); return dialog;
    }
    /**
     * Returns the result of the dialog operation.
     *
     * @param owner owner (<code>Component</code>)
     * @param title title (<code>String</code>)
     * @param subtitle subtitle (<code>String</code>)
     * @return the resulting <code>NoirDialog</code> value
     */
    private static NoirDialog dialog(Component owner,String title,String subtitle) {
        Window window=owner instanceof Window w?w:owner==null?null:SwingUtilities.getWindowAncestor(owner);
        NoirDialog dialog=new NoirDialog(window,title,subtitle,Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE); return dialog;
    }
    /**
     * Returns the result of the vertical operation.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private static JPanel vertical() { JPanel p=new JPanel(); p.setOpaque(false); p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS)); p.setBorder(BorderFactory.createEmptyBorder(8,0,4,0)); return p; }
    /**
     * Returns the result of the fields operation.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private static JPanel fields() { JPanel p=new JPanel(new GridLayout(0,2,10,9)); p.setOpaque(false); return p; }
    /**
     * Adds the field.
     *
     * @param fields fields (<code>JPanel</code>)
     * @param title title (<code>String</code>)
     * @param control control (<code>JComponent</code>)
     */
    private static void addField(JPanel fields,String title,JComponent control) { fields.add(section(title)); fields.add(control); }
    /**
     * Returns the result of the section operation.
     *
     * @param title title (<code>String</code>)
     * @return the resulting <code>JLabel</code> value
     */
    private static JLabel section(String title) { JLabel l=new JLabel(title); l.setFont(NoirTheme.TITLE_FONT.deriveFont(13f)); l.setForeground(GOLD); l.setAlignmentX(Component.LEFT_ALIGNMENT); return l; }
    /**
     * Copies the value or state handled by this method.
     *
     * @param text text (<code>String</code>)
     * @return the resulting <code>JTextArea</code> value
     */
    private static JTextArea copy(String text) { JTextArea a=area(2); a.setText(text); a.setColumns(44); a.setBackground(INK); a.setFocusable(false); a.setAlignmentX(Component.LEFT_ALIGNMENT); a.setRows(Math.max(2,(text.length()+43)/44+1)); a.setMaximumSize(new Dimension(Integer.MAX_VALUE,a.getPreferredSize().height)); return a; }
    /**
     * Returns the result of the dialog button operation.
     *
     * @param title title (<code>String</code>)
     * @param subtitle subtitle (<code>String</code>)
     * @param style style (<code>NoirActionButton.Style</code>)
     * @return the resulting <code>JButton</code> value
     */
    private static JButton dialogButton(String title,String subtitle,NoirActionButton.Style style) { JButton b=new NoirActionButton(title,subtitle,style); b.setPreferredSize(new Dimension(420,54)); b.setMaximumSize(new Dimension(Integer.MAX_VALUE,54)); b.setAlignmentX(Component.LEFT_ALIGNMENT); return b; }
    /**
     * Returns the result of the options operation.
     * Delegates to <code>options</code>.
     *
     * @param owner owner (<code>Component</code>)
     * @param title title (<code>String</code>)
     * @param subtitle subtitle (<code>String</code>)
     * @param content content (<code>JComponent</code>)
     * @param labels labels (<code>String[]</code>)
     * @param subtitles subtitles (<code>String[]</code>)
     * @param stacked stacked (<code>boolean</code>)
     * @return the resulting <code>int</code> value
     */
    private static int options(Component owner,String title,String subtitle,JComponent content,String[] labels,String[] subtitles,boolean stacked) {
        return options(owner,title,subtitle,content,labels,subtitles,stacked,false);
    }
    /**
     * Returns the result of the options operation.
     *
     * @param owner owner (<code>Component</code>)
     * @param title title (<code>String</code>)
     * @param subtitle subtitle (<code>String</code>)
     * @param content content (<code>JComponent</code>)
     * @param labels labels (<code>String[]</code>)
     * @param subtitles subtitles (<code>String[]</code>)
     * @param stacked stacked (<code>boolean</code>)
     * @param danger danger (<code>boolean</code>)
     * @return the resulting <code>int</code> value
     */
    private static int options(Component owner,String title,String subtitle,JComponent content,String[] labels,String[] subtitles,boolean stacked,boolean danger) {
        NoirDialog dialog=dialog(owner,title,subtitle); int[] choice={-1}; JPanel body=vertical(); content.setAlignmentX(Component.LEFT_ALIGNMENT); body.add(content); body.add(Box.createVerticalStrut(12));
        JPanel buttons=new JPanel(new GridLayout(stacked?labels.length:1,stacked?1:labels.length,8,8)); buttons.setOpaque(false); buttons.setAlignmentX(Component.LEFT_ALIGNMENT);
        for(int i=0;i<labels.length;i++) { final int index=i; JButton button=dialogButton(labels[i],subtitles[i],i==0?(danger?NoirActionButton.Style.DANGER:NoirActionButton.Style.PRIMARY):NoirActionButton.Style.SECONDARY); if(!stacked) button.setPreferredSize(new Dimension(255,52)); button.addActionListener(e -> {choice[0]=index; dialog.dispose();}); buttons.add(button); }
        body.add(buttons); dialog.setBody(body); dialog.pack(); dialog.open(); dialog.dispose(); return choice[0];
    }
    /**
     * Returns the result of the confirm operation.
     *
     * @param owner owner (<code>Component</code>)
     * @param title title (<code>String</code>)
     * @param subtitle subtitle (<code>String</code>)
     * @param body body (<code>JComponent</code>)
     * @param action action (<code>String</code>)
     * @param danger danger (<code>boolean</code>)
     * @return the result of the check
     */
    private static boolean confirm(Component owner,String title,String subtitle,JComponent body,String action,boolean danger) {return options(owner,title,subtitle,body,new String[]{action,"CANCEL"},new String[]{"","Return without changes"},false,danger)==0;}
    /**
     * Performs the notice operation.
     *
     * @param owner owner (<code>Component</code>)
     * @param title title (<code>String</code>)
     * @param subtitle subtitle (<code>String</code>)
     * @param message message (<code>String</code>)
     * @param danger danger (<code>boolean</code>)
     */
    private static void notice(Component owner,String title,String subtitle,String message,boolean danger) {
        JTextArea text=area(Math.min(10,Math.max(3,(message.length()+49)/50))); text.setColumns(50); text.setText(message); text.setCaretPosition(0);
        options(owner,title,subtitle,scroll(text),new String[]{"CLOSE"},new String[]{""},false,danger);
    }
    /**
     * Returns the result of the progress operation.
     *
     * @param maximum maximum (<code>int</code>)
     * @return the resulting <code>JProgressBar</code> value
     */
    private static JProgressBar progress(int maximum) { JProgressBar p=new JProgressBar(0,maximum); p.setUI(new javax.swing.plaf.basic.BasicProgressBarUI(){ @Override protected Color getSelectionForeground(){return INK;} @Override protected Color getSelectionBackground(){return IVORY;} }); p.setForeground(GOLD); p.setBackground(SURFACE); p.setFont(BODY); p.setBorder(BorderFactory.createLineBorder(GOLD)); p.setStringPainted(true); p.setPreferredSize(new Dimension(420,22)); p.setMaximumSize(new Dimension(Integer.MAX_VALUE,22)); p.setAlignmentX(Component.LEFT_ALIGNMENT); return p; }
    /**
     * Returns the result of the scroll operation.
     *
     * @param component component (<code>Component</code>)
     * @return the resulting <code>JScrollPane</code> value
     */
    private static JScrollPane scroll(Component component) { JScrollPane s=new JScrollPane(component); s.setBackground(INK); s.getViewport().setBackground(INK); s.setBorder(BorderFactory.createLineBorder(new Color(80,60,55))); s.getVerticalScrollBar().setUI(new NoirScrollBarUI()); s.getHorizontalScrollBar().setUI(new NoirScrollBarUI()); return s; }
    /**
     * Returns the result of the area operation.
     *
     * @param rows rows (<code>int</code>)
     * @return the resulting <code>JTextArea</code> value
     */
    private static JTextArea area(int rows) { JTextArea a=new JTextArea(rows,24);a.setEditable(false);a.setLineWrap(true);a.setWrapStyleWord(true);a.setBackground(SURFACE);a.setForeground(IVORY);a.setFont(BODY);a.setCaretColor(IVORY);a.setBorder(BorderFactory.createEmptyBorder(6,6,6,6));return a; }
    /**
     * Returns the result of the message operation.
     *
     * @param ex ex (<code>Exception</code>)
     * @return the resulting <code>String</code> value
     */
    private static String message(Exception ex) { Throwable cause=ex instanceof ExecutionException&&ex.getCause()!=null?ex.getCause():ex;return cause.getMessage()==null?cause.toString():cause.getMessage(); }
    /**
     * Performs the error operation.
     * Delegates to <code>notice</code>.
     *
     * @param owner owner (<code>Component</code>)
     * @param message message (<code>String</code>)
     */
    private static void error(Component owner,String message) { notice(owner,"INVESTIGATION ERROR","The operation could not be completed",message,true); }
}
