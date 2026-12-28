package deustomurder.gdx;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import deustomurder.gdx.Cards.Card;
import deustomurder.gdx.Cards.Category;
import deustomurder.gdx.Match.Player;
import deustomurder.gdx.Match.Refutation;
import deustomurder.gdx.Match.Source;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.Deflater;

/**
 * A playable simulation of a DeustoMurder match in libGDX: World3D draws the board and this class
 * runs the turns and draws the 2D layer. By default the four detectives are
 * computer players and the match plays itself; TAB hands David to the user.
 */
public final class GameplaySim extends ApplicationAdapter {

    private enum Phase {
        INTRO, TURN_START, ROLLING, CHOOSE_MOVE, MOVING, CHOOSE_SUGGESTION, SUMMONING, REVEAL,
        HUMAN_END, CHOOSE_ACCUSATION, ACCUSING, GAME_OVER
    }

    /** What to run: the options of DesktopLauncher. */
    record Options(String resources, long seed, boolean play, String shots, String video, float bench, float maxSeconds) {
        boolean scripted() {
            return shots != null || video != null || bench > 0;
        }
    }

    // Layout of the 2D layer, in units of a 1280x720 canvas (y grows upwards).
    private static final float VW = 1280, VH = 720;
    private static final float PX = 916, PW = 344, COL_B = PX + 178;
    private static final float NB_TOP = 522, ROW_H = 18, BTN_Y = 208, BTN_H = 34;
    private static final float INTRO_TIME = 6.5f, ROLL_TIME = 1.35f, WALK_SPEED = 4.6f, REVEAL_TIME = 2.9f, ACCUSE_TIME = 3.4f;
    private static final float END_TIME = 11f, PANEL_SHIFT = 0.28f;

    private static final Color BG = hex("0d1117"), PAPER = hex("161b22"), LINE = hex("30363d"),
            INK = hex("f0f6fc"), SOFT = hex("9aa4af"), GOLD = hex("e3b341"), CRIMSON = hex("f85149"), IVORY = hex("efe6d2"), BLUE = hex("58a6ff");
    /** Colour of each suspect, taken from the clothes on their cards. */
    private static final Color[] TOKEN = {hex("d8485f"), hex("a45cf0"), hex("3f8cff"), hex("ff4d4d"), hex("36c26a"), hex("f5b82e")};

    private final Options options;
    private ShapeRenderer shapes;
    private SpriteBatch batch;
    private Assets assets;
    private World3D world;
    private Director director;
    private Soundtrack sound;
    private Recorder recorder;
    private FrameStats stats;
    private int picX, picY, picW, picH;
    private float centerX = VW / 2, panelIn;
    private final GlyphLayout layout = new GlyphLayout();
    private final Matrix4 canvas = new Matrix4(), panelCanvas = new Matrix4(), identity = new Matrix4(), stampMatrix = new Matrix4();
    private final Vector2 mouse = new Vector2(), tmp2 = new Vector2();
    private final Color tint = new Color();

    private Match match;
    private Phase phase = Phase.INTRO;
    private float phaseTime, speed = 1f, clock, fpsClock;
    private String fpsText = "";
    private boolean paused, userControl, showSolution;
    private int dieA = 1, dieB = 1;
    private boolean dieLanded;
    private final Vector2 diceAt = new Vector2();
    private Board.Search reach;

    private final Vector2[] goal = new Vector2[6];
    private final boolean[] vanishing = new boolean[6];
    private final List<Vector2> path = new ArrayList<>();
    private int movingSuspect = -1, moveDest, stepsHeard;
    private float walked, pathLength;

    private Card[] suggestion, accusation;
    private Refutation refutation;
    private boolean accusationCorrect;
    private final Map<Category, Card> picks = new EnumMap<>(Category.class);
    private final EnumSet<Category> pickable = EnumSet.noneOf(Category.class);
    private final ArrayDeque<String> log = new ArrayDeque<>();
    private final Map<Player, String> notebookTitle = new HashMap<>();
    private String prompt = "", turnLabel = "", revealCaption = "", suggestionCaption = "", winnerText = "";

    private final Button buttonA = new Button(PX, BTN_Y, 164), buttonB = new Button(PX + 176, BTN_Y, 164);

    // --shots: captures of each phase, then close.
    private final EnumSet<Phase> captured = EnumSet.noneOf(Phase.class);
    private float shotClock, driverCooldown;
    private int shotCount;

    public GameplaySim(Options options) {
        this.options = options;
    }

    // ------------------------------------------------------------------------------- lifecycle

    @Override
    public void create() {
        Gpu.useCoreProfileShaders();
        fitPicture(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        shapes = new ShapeRenderer(5000, null);
        batch = new SpriteBatch();
        assets = new Assets(options.resources(), Math.max(1f, picH / VH));
        canvas.setToOrtho2D(0, 0, VW, VH);
        batch.setProjectionMatrix(canvas);
        shapes.setProjectionMatrix(canvas);
        match = new Match(options.seed());
        world = new World3D(match.board, options.resources(), TOKEN, picW, picH);
        director = new Director(world);
        sound = new Soundtrack(options.resources(), !options.scripted());
        if (options.video() != null) recorder = new Recorder(Path.of(options.video(), "frames.i420"), picW, picH);
        if (options.bench() > 0) stats = new FrameStats(options.bench());
        for (int i = 0; i < goal.length; i++) goal[i] = new Vector2();
        userControl = options.play();
        if (options.shots() != null) speed = 2f;
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                onKey(keycode);
                return true;
            }

            @Override
            public boolean touchDown(int screenX, int screenY, int pointer, int button) {
                toCanvas(screenX, screenY, tmp2);
                onClick(tmp2.x, tmp2.y);
                return true;
            }
        });
        measureLegend();
        newMatch(options.seed());
    }

    @Override
    public void resize(int width, int height) {
        if (world == null || width == 0 || height == 0) return;
        fitPicture(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        world.resize(picW, picH);
    }

    /** The largest 16:9 picture that fits the window. */
    private void fitPicture(int width, int height) {
        picW = Math.min(width, height * 16 / 9) / 4 * 4;
        picH = picW * 9 / 16;
        picX = (width - picW) / 2;
        picY = (height - picH) / 2;
    }

    private void toCanvas(int screenX, int screenY, Vector2 out) {
        float density = Gdx.graphics.getBackBufferWidth() / (float) Gdx.graphics.getWidth();
        out.set((screenX * density - picX) / picW * VW, VH - (screenY * density - picY) / picH * VH);
    }

    @Override
    public void dispose() {
        shapes.dispose();
        batch.dispose();
        assets.dispose();
        world.dispose();
        sound.dispose();
        if (recorder != null) recorder.dispose();
    }

    private void newMatch(long seed) {
        match = new Match(seed);
        log.clear();
        notebookTitle.clear();
        for (Player p : match.players) notebookTitle.put(p, "CUADERNO DE " + p.name.toUpperCase());
        for (int i = 0; i < goal.length; i++) {
            goal[i].set(restPosition(i, match.suspectNode[i]));
            world.people[i].at.set(goal[i]);
            world.people[i].dissolve = 0;
            world.people[i].walking = false;
            vanishing[i] = false;
        }
        movingSuspect = -1;
        world.clearMarks();
        addLog("Nueva partida. Pistas públicas: " + String.join(", ", match.publicCards.stream().map(Card::name).toList()));
        winnerText = turnLabel = prompt = "";
        suggestion = accusation = null;
        refutation = null;
        sound.music("investigation", 0.55f);
        setPhase(Phase.INTRO);
    }

    @Override
    public void render() {
        float dt = recorder != null ? 1 / 60f : Math.min(Gdx.graphics.getDeltaTime(), 1 / 20f);
        float scaled = paused ? 0 : dt * speed;
        clock += dt;
        sound.tick(dt);
        update(scaled);
        movePeople(scaled);
        if (options.play() && options.scripted()) drive(dt);
        direct(scaled);
        placeDice();
        world.update(scaled);
        if (recorder == null) toCanvas(Gdx.input.getX(), Gdx.input.getY(), mouse);
        configureButtons();
        hover();

        world.render();
        drawLabels();
        drawPanel();
        drawOverlay();
        finishFrame(dt);
    }

    private void finishFrame(float dt) {
        if (recorder != null) recorder.frame(world);
        if (options.shots() != null) capture(dt);
        if (recorder == null) {
            Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0);
            Gdx.gl.glClearColor(0, 0, 0, 1);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
            world.show(picX, picY, picW, picH);
        }
        fpsClock += dt;
        if (fpsClock > 0.5f) {
            fpsClock = 0;
            fpsText = Gdx.graphics.getFramesPerSecond() + " FPS";
        }
        if (stats != null && stats.frame()) {
            stats.print(picW, picH, world.drawCalls);
            stats = null;
            Gdx.app.exit();
        }
        boolean over = phase == Phase.GAME_OVER && phaseTime > END_TIME || options.maxSeconds() > 0 && clock >= options.maxSeconds();
        if (recorder != null && over) {
            sound.writeCues(Gdx.files.absolute(options.video() + "/cues.tsv"));
            System.out.printf("vídeo: %d fotogramas, %dx%d · turnos %d · %s%n", recorder.frames, picW, picH, match.turn, winnerText);
            recorder.dispose();
            recorder = null;
            Gdx.app.exit();
        }
    }

    // ------------------------------------------------------------------------------- game flow

    private void update(float dt) {
        if (dt <= 0) return;
        phaseTime += dt;
        Player p = match.currentPlayer();
        switch (phase) {
            case INTRO -> {
                if (phaseTime > INTRO_TIME) setPhase(Phase.TURN_START);
            }
            case TURN_START -> beginTurn(p);
            case ROLLING -> {
                if (!dieLanded && phaseTime > 0.62f) {
                    dieLanded = true;
                    sound.effect("dice_0" + (1 + match.turn % 3), 0.8f);
                }
                if (phaseTime > ROLL_TIME) {
                    reach = match.board.search(match.nodeOf(p), dieA + dieB);
                    world.mark(match.board, reach);
                    addLog(p.name + " saca un " + (dieA + dieB) + ".");
                    prompt = isBot(p) ? p.name + " elige adónde ir…" : "Elige una casilla o una habitación iluminada.";
                    setPhase(Phase.CHOOSE_MOVE);
                }
            }
            case CHOOSE_MOVE -> {
                if (isBot(p) && phaseTime > 1.15f) {
                    startMove(p, Bot.chooseDestination(match.board, reach, match.nodeOf(p), p, match.rnd));
                }
            }
            case MOVING -> advanceMove(p, dt);
            case CHOOSE_SUGGESTION -> {
                if (isBot(p) && phaseTime > 0.8f) {
                    Card[] s = Bot.chooseSuggestion(p, match.roomOf(p), match.rnd);
                    suggest(p, s[0], s[1], s[2]);
                }
            }
            case SUMMONING -> {
                if (phaseTime > 1.9f) {
                    refutation = match.refute(p, suggestion[0], suggestion[1], suggestion[2]);
                    if (refutation == null) {
                        revealCaption = "Nadie puede refutar la sugerencia";
                        addLog("Nadie puede refutar.");
                        sound.effect("notification", 0.7f);
                    } else {
                        revealCaption = refutation.refuter().name + " enseña una carta a " + p.name;
                        addLog(revealCaption + ".");
                        sound.effect("evidence", 0.7f);
                    }
                    setPhase(Phase.REVEAL);
                }
            }
            case REVEAL -> {
                if (phaseTime > REVEAL_TIME) {
                    match.learn(p, suggestion, refutation);
                    finishAction(p);
                }
            }
            case HUMAN_END -> {
                if (isBot(p)) endTurn();
            }
            case CHOOSE_ACCUSATION -> {
                if (isBot(p)) setPhase(Phase.HUMAN_END);
            }
            case ACCUSING -> {
                if (phaseTime > ACCUSE_TIME) resolveAccusation(p);
            }
            case GAME_OVER -> {
                if (options.shots() == null && recorder == null && !userControl && phaseTime > END_TIME) newMatch(System.nanoTime());
            }
        }
    }

    private void beginTurn(Player p) {
        if (p.eliminated) {
            endTurn();
            return;
        }
        turnLabel = "TURNO " + match.turn + "  ·  " + p.name.toUpperCase();
        Card[] sure = isBot(p) ? Bot.certainSolution(p) : null;
        if (sure != null) {
            accuse(p, sure);
        } else {
            prompt = isBot(p) ? p.name + " lanza los dados." : "Tu turno: lanzando los dados.";
            dieA = 1 + match.rnd.nextInt(6);
            dieB = 1 + match.rnd.nextInt(6);
            dieLanded = false;
            diceAt.set(at(match.suspectIndex(p.suspect)));
            if (match.turn > 1) sound.effect("turn", 0.45f);
            sound.effect("dice_shake", 0.6f);
            setPhase(Phase.ROLLING);
        }
    }

    private void startMove(Player p, int dest) {
        movingSuspect = match.suspectIndex(p.suspect);
        moveDest = dest;
        layPath(reach.pathTo(dest));
        walked = 0;
        stepsHeard = 0;
        world.clearMarks();
        world.people[movingSuspect].walking = true;
        setPhase(Phase.MOVING);
    }

    /** Corners of the walk: tile centres, and the door tile when the walk leaves or enters a room. */
    private void layPath(List<Integer> nodes) {
        path.clear();
        path.add(new Vector2(at(movingSuspect)));
        for (int k = 0; k < nodes.size(); k++) {
            int node = nodes.get(k);
            if (!Board.isRoomNode(node)) {
                if (k > 0 && k < nodes.size() - 1) path.add(nodeCenter(node));
                continue;
            }
            int outside = nodes.get(k == 0 ? 1 : k - 1);
            for (Board.Door d : match.board.rooms[Board.roomOf(node)].doors) {
                if (d.outside() == outside) path.add(new Vector2(d.insideX() + 0.5f, d.insideY() + 0.5f));
            }
        }
        path.add(new Vector2(restPosition(movingSuspect, moveDest)));
        pathLength = 0;
        for (int i = 1; i < path.size(); i++) pathLength += path.get(i).dst(path.get(i - 1));
    }

    private void advanceMove(Player p, float dt) {
        World3D.Person person = world.people[movingSuspect];
        // Slows down over the first and last half tile.
        float ends = Math.min(walked, pathLength - walked);
        walked += dt * WALK_SPEED * MathUtils.clamp(0.35f + ends * 1.3f, 0.35f, 1f);
        person.walked = walked;
        if ((int) (walked / 0.95f) > stepsHeard) {
            stepsHeard++;
            sound.effect("movement", 0.35f);
        }
        if (walked >= pathLength) {
            person.at.set(path.get(path.size() - 1));
            person.walking = false;
            goal[movingSuspect].set(person.at);
            match.suspectNode[movingSuspect] = moveDest;
            movingSuspect = -1;
            arrive(p);
            return;
        }
        float left = walked;
        int i = 1;
        while (i < path.size() - 1 && left > path.get(i).dst(path.get(i - 1))) left -= path.get(i).dst(path.get(i++ - 1));
        Vector2 from = path.get(i - 1), to = path.get(i);
        float length = Math.max(0.001f, from.dst(to));
        person.at.set(from).lerp(to, Math.min(1, left / length));
        person.heading.set(to).sub(from).scl(1 / length);
    }

    /** Everyone who is not walking: small shuffles slide, long ones vanish and appear in the new place. */
    private void movePeople(float dt) {
        if (dt <= 0) return;
        for (int i = 0; i < goal.length; i++) {
            if (i == movingSuspect) continue;
            World3D.Person p = world.people[i];
            goal[i].set(restPosition(i, match.suspectNode[i]));
            if (!vanishing[i] && p.at.dst2(goal[i]) > 1.5f) {
                vanishing[i] = true;
                sound.effect("private_message", 0.35f);
            }
            if (vanishing[i]) {
                p.dissolve += dt * 2.2f;
                if (p.dissolve >= 1) {
                    p.dissolve = 1;
                    p.at.set(goal[i]);
                    vanishing[i] = false;
                }
            } else {
                p.at.lerp(goal[i], 1 - (float) Math.exp(-dt * 9));
                p.dissolve = Math.max(0, p.dissolve - dt * 1.8f);
            }
        }
    }

    private void arrive(Player p) {
        Card room = match.roomOf(p);
        if (room == null) {
            finishAction(p);
            return;
        }
        addLog(p.name + " entra en " + room.name() + ".");
        sound.effect("door", 0.6f);
        prompt = isBot(p) ? p.name + " prepara una sugerencia…" : "Elige un sospechoso y un arma para sugerir.";
        openPicker(EnumSet.of(Category.SUSPECT, Category.WEAPON));
        setPhase(Phase.CHOOSE_SUGGESTION);
    }

    private void suggest(Player p, Card suspect, Card weapon, Card room) {
        suggestion = new Card[]{suspect, weapon, room};
        suggestionCaption = p.name + " sugiere: " + suspect.name() + ", con " + article(weapon) + ", en " + room.name();
        addLog(suggestionCaption + ".");
        match.summon(suspect, room);
        refutation = null;
        prompt = "Se convoca a " + suspect.name() + " a " + room.name() + ".";
        setPhase(Phase.SUMMONING);
    }

    private void accuse(Player p, Card[] cards) {
        accusation = cards;
        accusationCorrect = match.isSolution(cards[0], cards[1], cards[2]);
        addLog(p.name + " acusa: " + cards[0].name() + ", " + article(cards[1]) + ", " + cards[2].name() + ".");
        prompt = p.name + " abre el sobre…";
        sound.music("tension", 0.6f);
        sound.effect("accusation", 0.8f);
        setPhase(Phase.ACCUSING);
    }

    private void resolveAccusation(Player p) {
        if (accusationCorrect) {
            winnerText = p.name + " resuelve el caso en el turno " + match.turn;
            addLog(winnerText + ".");
            prompt = !options.scripted() && !userControl ? "Nueva partida en unos segundos. R reinicia." : "Pulsa R para otra partida.";
            sound.music("victory", 0.8f);
            sound.effect("victory", 0.8f);
            setPhase(Phase.GAME_OVER);
            return;
        }
        p.eliminated = true;
        sound.effect("defeat", 0.7f);
        sound.music("investigation", 0.55f);
        addLog(p.name + " se equivoca y queda fuera; seguirá enseñando cartas.");
        if (!match.anyoneLeft()) {
            winnerText = "Nadie ha resuelto el caso";
            setPhase(Phase.GAME_OVER);
        } else {
            endTurn();
        }
    }

    private void finishAction(Player p) {
        if (isBot(p)) {
            endTurn();
        } else {
            prompt = "Termina el turno o haz tu acusación final.";
            setPhase(Phase.HUMAN_END);
        }
    }

    private void endTurn() {
        match.advance();
        setPhase(Phase.TURN_START);
    }

    private Vector2 at(int suspect) {
        return world.people[suspect].at;
    }

    private void setPhase(Phase next) {
        phase = next;
        phaseTime = 0;
    }

    private boolean isBot(Player p) {
        return !(userControl && p.userSeat);
    }

    private void openPicker(EnumSet<Category> categories) {
        picks.clear();
        pickable.clear();
        pickable.addAll(categories);
    }

    private void addLog(String line) {
        log.addFirst(line);
        while (log.size() > 8) log.removeLast();
    }

    private static String article(Card weapon) {
        return switch (weapon.name()) {
            case "Machete", "Teclado", "Cable", "Destornillador" -> "el " + weapon.name().toLowerCase();
            default -> "la " + weapon.name().toLowerCase();
        };
    }
    // ------------------------------------------------------------------------------- stage direction

    /** Camera, spotlight, room lamp and panel for the current phase. */
    private void direct(float dt) {
        Player p = match.currentPlayer();
        int active = match.suspectIndex(p.suspect);
        boolean playing = phase != Phase.INTRO && phase != Phase.GAME_OVER;
        world.activePerson = playing ? active : -1;
        boolean inRoom = playing && phase != Phase.MOVING && phase != Phase.ROLLING && phase != Phase.CHOOSE_MOVE
                && Board.isRoomNode(match.suspectNode[active]);
        world.activeRoom = inRoom ? Board.roomOf(match.suspectNode[active]) : -1;

        float x = at(active).x, z = at(active).y;
        if (dt > 0) {
            switch (phase) {
                case INTRO -> director.intro(Math.min(1, phaseTime / INTRO_TIME), dt);
                case GAME_OVER -> director.orbit(dt);
                case CHOOSE_MOVE -> {
                    if (isBot(p)) director.follow(MathUtils.lerp(x, Board.W / 2f, 0.4f), MathUtils.lerp(z, Board.H / 2f, 0.4f), 18f, 50f, dt);
                    else director.overview(dt);
                }
                case TURN_START, ROLLING -> director.follow(x + 0.4f, z + 0.4f, 9.5f, 40f, dt);
                case MOVING -> director.follow(x, z, 11.5f, 44f, dt);
                case HUMAN_END, CHOOSE_ACCUSATION -> director.follow(x, z, 14f, 46f, dt);
                default -> {
                    float rx = x, rz = z;
                    if (inRoom) {
                        Board.Room r = match.board.rooms[world.activeRoom];
                        rx = r.x + r.w / 2f;
                        rz = r.y + r.h / 2f;
                    }
                    director.follow(rx, rz + 0.3f, 8.2f, 38f, dt);
                }
            }
        }
        float k = 1 - (float) Math.exp(-dt * 5);
        panelIn += ((playing ? 1 : 0) - panelIn) * k;
        world.shift = PANEL_SHIFT * panelIn;
        centerX = VW / 2 * (1 - PANEL_SHIFT * panelIn);
        float dim = switch (phase) {
            case REVEAL, ACCUSING -> 0.85f;
            case GAME_OVER -> 0.62f;
            default -> 0;
        };
        world.dim += (dim - world.dim) * k;
    }

    /** Two dice fall next to the active detective, bounce, and stop with the rolled faces up. */
    private void placeDice() {
        boolean shown = phase == Phase.ROLLING || phase == Phase.CHOOSE_MOVE && phaseTime < 0.7f;
        float t = phase == Phase.ROLLING ? phaseTime : ROLL_TIME;
        float leave = phase == Phase.CHOOSE_MOVE ? MathUtils.clamp((phaseTime - 0.35f) / 0.35f, 0, 1) : 0;
        for (int i = 0; i < 2; i++) {
            World3D.Die die = world.dice[i];
            die.visible = shown;
            if (!shown) continue;
            float size = 0.46f, u = MathUtils.clamp((t - i * 0.06f) / 1.05f, 0, 1), rest = 1 - Interpolation.pow2Out.apply(u);
            float height = u < 0.52f ? 3.2f * (1 - (u / 0.52f) * (u / 0.52f)) : u < 0.8f ? 0.75f * hop((u - 0.52f) / 0.28f) : 0.18f * hop((u - 0.8f) / 0.2f);
            float x = diceAt.x + 0.85f + i * 0.62f + rest * 2.6f, z = diceAt.y + 0.75f + i * 0.22f + rest * 1.4f;
            float spin = rest * (640 + i * 150);
            int face = i == 0 ? dieA : dieB;
            float s = size * (1 - leave);
            die.model.idt().translate(x, size / 2 + 0.01f + height + leave * 0.5f, z)
                    .rotate(0, 1, 0, 24 + i * 37 + spin * 0.4f).rotate(1, 0, 0, spin).rotate(0, 0, 1, spin * 0.7f);
            switch (face) {
                case 2 -> die.model.rotate(1, 0, 0, -90);
                case 3 -> die.model.rotate(0, 0, 1, 90);
                case 4 -> die.model.rotate(0, 0, 1, -90);
                case 5 -> die.model.rotate(1, 0, 0, 90);
                case 6 -> die.model.rotate(1, 0, 0, 180);
                default -> {
                }
            }
            die.model.scale(s, s, s);
        }
    }

    private static float hop(float u) {
        return 4 * u * (1 - u);
    }

    /** Lights the tile or room under the pointer while the user chooses a move. */
    private void hover() {
        world.hover[2] = -1;
        if (phase != Phase.CHOOSE_MOVE || isBot(match.currentPlayer())) return;
        int node = nodeOnCanvas(mouse.x, mouse.y);
        if (node < 0 || !reach.reaches(node)) return;
        float x = node % Board.W, y = node / Board.W, w = 1, h = 1;
        if (Board.isRoomNode(node)) {
            Board.Room r = match.board.rooms[Board.roomOf(node)];
            x = r.x;
            y = r.y;
            w = r.w;
            h = r.h;
        }
        world.hover[0] = x;
        world.hover[1] = y;
        world.hover[2] = x + w;
        world.hover[3] = y + h;
    }

    // ------------------------------------------------------------------------------- input

    private void onKey(int key) {
        switch (key) {
            case Input.Keys.SPACE -> paused = !paused;
            case Input.Keys.NUM_1 -> speed = 1f;
            case Input.Keys.NUM_2 -> speed = 2f;
            case Input.Keys.NUM_3 -> speed = 4f;
            case Input.Keys.E -> showSolution = !showSolution;
            case Input.Keys.R -> newMatch(System.nanoTime());
            case Input.Keys.ESCAPE -> Gdx.app.exit();
            case Input.Keys.TAB -> {
                userControl = !userControl;
                addLog(userControl ? "Tomas el control de David." : "La IA vuelve a jugar con David.");
            }
            default -> {
            }
        }
    }

    private void onClick(float x, float y) {
        if (phase == Phase.INTRO) {
            setPhase(Phase.TURN_START);
            return;
        }
        Player p = match.currentPlayer();
        if (isBot(p)) return;
        configureButtons();
        if (buttonA.hit(x, y)) {
            buttonA.action.run();
            return;
        }
        if (buttonB.hit(x, y)) {
            buttonB.action.run();
            return;
        }
        if (phase == Phase.CHOOSE_MOVE) {
            int node = nodeOnCanvas(x, y);
            if (reach.reaches(node)) startMove(p, node);
        } else if (phase == Phase.CHOOSE_SUGGESTION || phase == Phase.CHOOSE_ACCUSATION) {
            Card card = cardOnCanvas(x, y);
            if (card != null && pickable.contains(card.category())) picks.put(card.category(), card);
        }
    }

    /** Sets what the two panel buttons say and do in the current phase. */
    private void configureButtons() {
        buttonA.visible = buttonB.visible = false;
        Player p = match.currentPlayer();
        if (isBot(p)) return;
        switch (phase) {
            case CHOOSE_SUGGESTION -> {
                buttonA.set("Sugerir", picks.size() == 2, () ->
                        suggest(p, picks.get(Category.SUSPECT), picks.get(Category.WEAPON), match.roomOf(p)));
                buttonB.set("No sugerir", true, () -> finishAction(p));
            }
            case HUMAN_END -> {
                buttonA.set("Terminar turno", true, this::endTurn);
                buttonB.set("Acusar", true, () -> {
                    openPicker(EnumSet.allOf(Category.class));
                    prompt = "Acusación final: elige sospechoso, arma y habitación. Si fallas, quedas fuera.";
                    setPhase(Phase.CHOOSE_ACCUSATION);
                });
            }
            case CHOOSE_ACCUSATION -> {
                buttonA.set("Acusar", picks.size() == 3, () -> accuse(p, new Card[]{
                        picks.get(Category.SUSPECT), picks.get(Category.WEAPON), picks.get(Category.ROOM)}));
                buttonB.set("Cancelar", true, () -> {
                    prompt = "Termina el turno o haz tu acusación final.";
                    setPhase(Phase.HUMAN_END);
                });
            }
            default -> {
            }
        }
    }

    /** The board node under a canvas position, or -1 over the panel and outside the board. */
    private int nodeOnCanvas(float x, float y) {
        if (x > PX - 18) return -1;
        world.pick(x / VW, y / VH, tmp2);
        return match.board.nodeAt(MathUtils.floor(tmp2.x), MathUtils.floor(tmp2.y));
    }

    private Card cardOnCanvas(float x, float y) {
        int row = (int) ((NB_TOP - y) / ROW_H);
        if (y > NB_TOP || row < 0) return null;
        if (x >= PX && x < COL_B - 8) {
            if (row >= 1 && row <= 6) return Cards.SUSPECTS.get(row - 1);
            if (row >= 8 && row <= 13) return Cards.WEAPONS.get(row - 8);
        } else if (x >= COL_B && x < PX + PW && row >= 1 && row <= 9) {
            return Cards.ROOMS.get(row - 1);
        }
        return null;
    }

    // ------------------------------------------------------------------------------- geometry

    private Vector2 nodeCenter(int node) {
        if (Board.isRoomNode(node)) {
            Board.Room r = match.board.rooms[Board.roomOf(node)];
            return new Vector2(r.x + r.w / 2f, r.y + r.h / 2f);
        }
        return new Vector2(node % Board.W + 0.5f, node / Board.W + 0.5f);
    }

    private final Vector2 restTmp = new Vector2();

    /** Where a suspect stands: its own spot inside a room, or the tile centre nudged if the tile is shared. */
    private Vector2 restPosition(int suspect, int node) {
        if (Board.isRoomNode(node)) {
            Board.Room r = match.board.rooms[Board.roomOf(node)];
            return restTmp.set(r.x + r.w / 2f + (suspect % 3 - 1) * 1.35f + (suspect / 3) * 0.35f, r.y + 2.0f + (suspect / 3) * 1.15f);
        }
        int before = 0;
        for (int i = 0; i < suspect; i++) if (match.suspectNode[i] == node) before++;
        return restTmp.set(node % Board.W + 0.5f + before * 0.22f, node / Board.W + 0.5f + before * 0.18f);
    }

    // ------------------------------------------------------------------------------- drawing: board labels

    private void drawLabels() {
        float alpha = panelIn * (1 - Math.min(1, world.dim * 1.6f));
        if (alpha < 0.03f) return;
        beginShapes();
        for (Board.Room r : match.board.rooms) label(r, alpha, true);
        shapes.end();
        batch.begin();
        for (Board.Room r : match.board.rooms) label(r, alpha, false);
        batch.end();
    }

    private void label(Board.Room r, float alpha, boolean plate) {
        world.project(r.x + r.w / 2f, 0.62f, r.y, tmp2);
        float x = tmp2.x * VW, y = tmp2.y * VH;
        if (x < 0 || x > PX - 18 || y < 0 || y > VH) return;
        boolean target = phase == Phase.CHOOSE_MOVE && reach.reaches(Board.roomNode(r.index));
        String name = Cards.ROOMS.get(r.index).name().toUpperCase();
        layout.setText(assets.mono, name);
        if (plate) {
            float w = layout.width + 18;
            shapes.setColor(BG.r, BG.g, BG.b, 0.78f * alpha);
            shapes.rect(x - w / 2, y - 10, w, 20);
            Color edge = showSolution && match.solution.get(Category.ROOM) == Cards.ROOMS.get(r.index) ? CRIMSON : GOLD;
            shapes.setColor(edge.r, edge.g, edge.b, (target ? 1f : 0.45f) * alpha);
            shapes.rect(x - w / 2, y - 11, w, target ? 2 : 1);
        } else {
            centered(assets.mono, name, x, y + 5, fade(target ? GOLD : INK, alpha));
        }
    }

    private Color fade(Color c, float alpha) {
        return tint.set(c.r, c.g, c.b, c.a * alpha);
    }

    // ------------------------------------------------------------------------------- drawing: panel

    private void drawPanel() {
        Player current = match.currentPlayer();
        Player viewer = userControl ? match.players.get(0) : current;
        if (panelIn < 0.01f) return;
        panelCanvas.set(canvas).translate((1 - panelIn) * (PW + 60), 0, 0);
        shapes.setProjectionMatrix(panelCanvas);
        batch.setProjectionMatrix(panelCanvas);
        boolean picker = !isBot(current) && (phase == Phase.CHOOSE_SUGGESTION || phase == Phase.CHOOSE_ACCUSATION);

        beginShapes();
        shapes.setColor(BG.r, BG.g, BG.b, 0.90f);
        shapes.rect(PX - 18, 0, VW - PX + 18, VH);
        shapes.setColor(GOLD.r, GOLD.g, GOLD.b, 0.55f);
        shapes.rect(PX - 18, 0, 1, VH);
        drawDie(PX, 560, dieA);
        drawDie(PX + 54, 560, dieB);
        for (Card card : Cards.ALL) {
            float x = cellX(card), y = cellTop(card) - ROW_H;
            if (picker && picks.get(card.category()) == card) {
                shapes.setColor(GOLD.r, GOLD.g, GOLD.b, 0.28f);
                shapes.rect(x - 4, y + 1, 168, ROW_H - 1);
            } else if (picker && pickable.contains(card.category()) && cardOnCanvas(mouse.x, mouse.y) == card) {
                shapes.setColor(1, 1, 1, 0.07f);
                shapes.rect(x - 4, y + 1, 168, ROW_H - 1);
            }
            Source source = viewer.known.get(card);
            if (source != null) {
                shapes.setColor(sourceColor(source));
                shapes.rect(x, y + 6, 6, 6);
                layout.setText(assets.small, card.name());
                shapes.setColor(SOFT.r, SOFT.g, SOFT.b, 0.8f);
                shapes.rect(x + 12, y + 8.5f, layout.width, 1);
            }
            if (showSolution && match.solution.get(card.category()) == card) {
                outline(x - 4, y + 1, 168, ROW_H - 1, 1.5f, CRIMSON);
            }
        }
        legendSquares();
        buttonA.drawShape();
        buttonB.drawShape();
        shapes.end();

        batch.begin();
        text(assets.title, "DEUSTO MURDER", PX, 704, INK);
        text(assets.mono, SUBTITLE, PX, 668, GOLD);
        text(assets.body, turnLabel, PX, 640, INK);
        assets.small.setColor(SOFT);
        assets.small.draw(batch, prompt, PX + 118, 600, PW - 118, Align.left, true);
        text(assets.mono, notebookTitle.get(viewer), PX, NB_TOP + 20, GOLD);
        text(assets.mono, Category.SUSPECT.title, PX, NB_TOP - 4, SOFT);
        text(assets.mono, Category.WEAPON.title, PX, NB_TOP - 7 * ROW_H - 4, SOFT);
        text(assets.mono, Category.ROOM.title, COL_B, NB_TOP - 4, SOFT);
        for (Card card : Cards.ALL) {
            boolean known = viewer.known.containsKey(card);
            Color c = picker && picks.get(card.category()) == card ? GOLD : known ? SOFT : INK;
            text(assets.small, card.name(), cellX(card) + 12, cellTop(card) - 2, c);
        }
        for (int i = 0; i < LEGEND.length; i++) text(assets.mono, LEGEND[i], legendX[i] + 11, 262, SOFT);
        buttonA.drawText();
        buttonB.drawText();
        // The buttons only exist when the user plays; otherwise the log takes their place.
        float y = userControl ? 160 : 226;
        text(assets.mono, "REGISTRO", PX, y, GOLD);
        y -= 20;
        for (String line : log) {
            assets.small.setColor(INK);
            layout.setText(assets.small, line, INK, PW, Align.left, true);
            if (y - layout.height < 52) break;
            assets.small.draw(batch, layout, PX, y);
            y -= layout.height + 6;
        }
        text(assets.mono, userControl ? "JUEGAS CON DAVID" : "MODO SIMULACIÓN", PX, 38, userControl ? GOLD : SOFT);
        if (recorder == null) {
            text(assets.mono, paused ? "PAUSA" : speed == 1 ? "x1" : speed == 2 ? "x2" : "x4", PX + 190, 38, SOFT);
            text(assets.mono, fpsText, PX + 250, 38, GOLD);
            text(assets.mono, "ESPACIO pausa · 1-3 ritmo · TAB jugar · E sobre", PX, 20, SOFT);
        }
        batch.end();
        shapes.setProjectionMatrix(canvas);
        batch.setProjectionMatrix(canvas);
    }

    private static final String SUBTITLE = "SIMULACIÓN DE PARTIDA · LIBGDX " + com.badlogic.gdx.Version.VERSION;
    private static final String[] LEGEND = {"mano", "pública", "enseñada", "deducida"};
    private final float[] legendX = new float[LEGEND.length];

    /** Square and label positions of the notebook legend, measured once with the real font. */
    private void measureLegend() {
        float x = PX;
        for (int i = 0; i < LEGEND.length; i++) {
            legendX[i] = x;
            layout.setText(assets.mono, LEGEND[i]);
            x += 12 + layout.width + 18;
        }
    }

    private void legendSquares() {
        Source[] order = Source.values();
        for (int i = 0; i < order.length; i++) {
            shapes.setColor(sourceColor(order[i]));
            shapes.rect(legendX[i], 252, 6, 6);
        }
    }

    private static Color sourceColor(Source s) {
        return switch (s) {
            case HAND -> GOLD;
            case PUBLIC -> SOFT;
            case SHOWN -> CRIMSON;
            case DEDUCED -> BLUE;
        };
    }

    private static float cellX(Card card) {
        return card.category() == Category.ROOM ? COL_B : PX;
    }

    private static float cellTop(Card card) {
        int row = switch (card.category()) {
            case SUSPECT -> 1 + Cards.SUSPECTS.indexOf(card);
            case WEAPON -> 8 + Cards.WEAPONS.indexOf(card);
            case ROOM -> 1 + Cards.ROOMS.indexOf(card);
        };
        return NB_TOP - row * ROW_H;
    }

    /** The result of the roll, hidden while the 3D dice are in the air. */
    private void drawDie(float x, float y, int face) {
        float size = 44;
        boolean known = phase != Phase.ROLLING || phaseTime > 1.1f;
        shapes.setColor(0, 0, 0, 0.45f);
        shapes.rect(x + 2, y - 3, size, size);
        shapes.setColor(known ? INK : LINE);
        shapes.rect(x, y, size, size);
        if (!known) return;
        shapes.setColor(BG);
        float c = size / 2, d = size * 0.27f, r = size * 0.075f;
        boolean[] pips = switch (face) {
            case 1 -> new boolean[]{false, false, false, false, true, false, false, false, false};
            case 2 -> new boolean[]{true, false, false, false, false, false, false, false, true};
            case 3 -> new boolean[]{true, false, false, false, true, false, false, false, true};
            case 4 -> new boolean[]{true, false, true, false, false, false, true, false, true};
            case 5 -> new boolean[]{true, false, true, false, true, false, true, false, true};
            default -> new boolean[]{true, false, true, true, false, true, true, false, true};
        };
        for (int i = 0; i < 9; i++) {
            if (pips[i]) shapes.circle(x + c + (i % 3 - 1) * d, y + c - (i / 3 - 1) * d, r, 16);
        }
    }

    // ------------------------------------------------------------------------------- drawing: overlays

    private void drawOverlay() {
        switch (phase) {
            case INTRO -> drawIntro();
            case REVEAL -> drawReveal();
            case ACCUSING -> drawAccusation();
            case GAME_OVER -> drawGameOver();
            case SUMMONING -> drawBanner(suggestionCaption, ramp(phaseTime, 0, 0.35f));
            default -> {
            }
        }
    }

    private void curtain(float alpha) {
        if (alpha <= 0) return;
        beginShapes();
        shapes.setColor(0, 0, 0, Math.min(1, alpha));
        shapes.rect(0, 0, VW, VH);
        shapes.end();
    }

    private void drawIntro() {
        float t = phaseTime, in = ramp(t, 0.9f, 1.1f), out = 1 - ramp(t, INTRO_TIME - 1.3f, 0.8f), a = in * out;
        beginShapes();
        float w = 560 * Interpolation.pow3Out.apply(in);
        for (int side = -1; side <= 1; side += 2) {
            shapes.rect(VW / 2 + Math.min(0, side * w / 2), 318, w / 2, 1.5f,
                    fadeCopy(GOLD, side < 0 ? 0 : a), fadeCopy(GOLD, side < 0 ? a : 0), fadeCopy(GOLD, side < 0 ? a : 0), fadeCopy(GOLD, side < 0 ? 0 : a));
        }
        shapes.end();
        batch.begin();
        centered(assets.huge, "DEUSTO MURDER", VW / 2, 392, fade(INK, a));
        centered(assets.body, "Seis sospechosos. Seis armas. Nueve habitaciones.", VW / 2, 300, fade(INK, a * ramp(t, 1.7f, 0.8f)));
        centered(assets.mono, SUBTITLE, VW / 2, 262, fade(GOLD, a * ramp(t, 2.3f, 0.8f)));
        batch.end();
        curtain(1 - ramp(t, 0.1f, 1.2f));
    }

    private static Color fadeCopy(Color c, float alpha) {
        return new Color(c.r, c.g, c.b, alpha);
    }

    /** 0 before start, 1 after start + length. */
    private static float ramp(float t, float start, float length) {
        return MathUtils.clamp((t - start) / length, 0, 1);
    }

    private void drawBanner(String line, float alpha) {
        float right = PX - 18, y = 96;
        beginShapes();
        shapes.setColor(BG.r, BG.g, BG.b, 0.82f * alpha);
        shapes.rect(0, y - 28, right, 56);
        shapes.setColor(GOLD.r, GOLD.g, GOLD.b, alpha);
        shapes.rect(0, y - 28, right * Interpolation.pow3Out.apply(alpha), 1.5f);
        shapes.rect(right * (1 - Interpolation.pow3Out.apply(alpha)), y + 27, right * Interpolation.pow3Out.apply(alpha), 1.5f);
        shapes.end();
        batch.begin();
        centered(assets.lead, line, centerX, y + 8, fade(INK, alpha));
        batch.end();
    }

    private void drawReveal() {
        Player p = match.currentPlayer();
        float enter = Interpolation.pow3Out.apply(ramp(phaseTime, 0, 0.45f)), leave = ramp(phaseTime, REVEAL_TIME - 0.25f, 0.25f);
        float flip = Interpolation.smooth.apply(ramp(phaseTime, 0.55f, 0.6f)), a = enter * (1 - leave);
        boolean faceUp = flip > 0.5f && refutation != null
                && (!userControl || p.userSeat || refutation.refuter().userSeat);
        float squash = Math.abs(MathUtils.cos(flip * MathUtils.PI)), cy = 340 - 240 * (1 - enter) + 60 * leave;

        batch.begin();
        centered(assets.small, suggestionCaption, centerX, 606, fade(SOFT, a));
        centered(assets.lead, revealCaption, centerX, 572, fade(refutation == null ? CRIMSON : INK, a));
        batch.end();
        if (refutation == null) {
            batch.begin();
            centered(assets.small, "Ningún otro detective tiene esas cartas.", centerX, 530, fade(SOFT, a));
            batch.end();
            for (int i = 0; i < 3; i++) {
                float show = Interpolation.pow3Out.apply(ramp(phaseTime, 0.15f + i * 0.12f, 0.4f));
                card(suggestion[i], centerX + (i - 1) * 205, 350 - 60 * (1 - show), 180, 224, true, show * (1 - leave));
            }
            return;
        }
        card(refutation.card(), centerX, cy, 262 * squash, 330, faceUp, a);
        batch.begin();
        if (faceUp) centered(assets.title, refutation.card().name(), centerX, 140, fade(GOLD, a * ramp(phaseTime, 0.95f, 0.3f)));
        else if (flip > 0.5f) centered(assets.small, "Solo " + p.name + " ve la carta", centerX, 140, fade(SOFT, a));
        batch.end();
    }

    private void drawAccusation() {
        Player p = match.currentPlayer();
        batch.begin();
        centered(assets.title, p.name + " hace su acusación final", centerX, 610, fade(INK, ramp(phaseTime, 0.1f, 0.4f)));
        batch.end();
        for (int i = 0; i < 3; i++) {
            float show = Interpolation.pow3Out.apply(ramp(phaseTime, 0.35f + i * 0.45f, 0.45f));
            card(accusation[i], centerX + (i - 1) * 250, 380 - 90 * (1 - show), 222, 276, true, show);
        }
        batch.begin();
        for (int i = 0; i < 3; i++) {
            centered(assets.body, accusation[i].name(), centerX + (i - 1) * 250, 226, fade(INK, ramp(phaseTime, 0.7f + i * 0.45f, 0.3f)));
        }
        batch.end();
        if (phaseTime > 2.2f) stamp(accusationCorrect ? "CORRECTA" : "INCORRECTA", accusationCorrect ? GOLD : CRIMSON, centerX, 130, phaseTime - 2.2f, 0);
    }

    private void drawGameOver() {
        float t = phaseTime;
        batch.begin();
        centered(assets.title, winnerText, centerX, 640, fade(INK, ramp(t, 0.3f, 0.6f)));
        batch.end();
        for (int i = 0; i < 3; i++) {
            Card c = match.solution.get(Category.values()[i]);
            float show = Interpolation.pow3Out.apply(ramp(t, 0.2f + i * 0.12f, 0.6f));
            card(c, centerX + (i - 1) * 290, 415 - 70 * (1 - show), 250, 310, true, show);
            batch.begin();
            centered(assets.body, c.name(), centerX + (i - 1) * 290, 246, fade(INK, show));
            batch.end();
        }
        batch.begin();
        centered(assets.small, prompt, centerX, 40, fade(SOFT, recorder == null ? 1 : 0));
        batch.end();
        if (t > 1.6f) stamp("CASO CERRADO", CRIMSON, centerX, 140, t - 1.6f, 5);
        if (recorder != null) curtain(ramp(t, END_TIME - 1.4f, 1.2f));
    }

    /** Falls from a larger size and settles, slightly rotated. */
    private void stamp(String label, Color c, float x, float y, float t, float angle) {
        float k = ramp(t, 0, 0.3f), scale = 2.2f - 1.2f * Interpolation.pow3In.apply(k);
        stampMatrix.idt().translate(x, y, 0).rotate(0, 0, 1, angle).scale(scale, scale, 1);
        shapes.setTransformMatrix(stampMatrix);
        batch.setTransformMatrix(stampMatrix);
        layout.setText(assets.stamp, label);
        float half = layout.width / 2 + 26;
        beginShapes();
        shapes.setColor(BG.r, BG.g, BG.b, 0.6f * k);
        shapes.rect(-half, -40, half * 2, 80);
        outline(-half, -40, half * 2, 80, 4, fade(c, k));
        shapes.end();
        batch.begin();
        centered(assets.stamp, label, 0, 17, fade(c, k));
        batch.end();
        shapes.setTransformMatrix(identity);
        batch.setTransformMatrix(identity);
    }

    /** One playing card: soft shadow, ivory frame, gold hairline and the art of the game. */
    private void card(Card card, float cx, float cy, float w, float h, boolean faceUp, float alpha) {
        if (w < 1 || alpha <= 0) return;
        float x = cx - w / 2, y = cy - h / 2;
        beginShapes();
        for (int i = 6; i > 0; i--) {
            shapes.setColor(0, 0, 0, 0.09f * alpha);
            shapes.rect(x - i * 3, y - i * 3 - 8, w + i * 6, h + i * 6);
        }
        shapes.setColor(fade(faceUp ? IVORY : PAPER, alpha));
        shapes.rect(x, y, w, h);
        outline(x, y, w, h, 2.5f, fade(GOLD, alpha));
        shapes.end();
        if (w < 24) return;
        batch.begin();
        if (!faceUp) {
            centered(assets.huge, "?", cx, cy + 34, fade(CRIMSON, alpha));
            if (w > 140) centered(assets.mono, "DEUSTO MURDER", cx, y + 40, fade(GOLD, alpha));
        } else {
            // The art fills the frame; what a card at rest (4:5) would hide at the sides stays hidden while it turns.
            float inset = 10, aw = w - inset * 2, ah = h - inset - 36, restW = h * 0.8f - inset * 2;
            Texture art = assets.art.get(card);
            if (art != null) {
                int sw = (int) (art.getWidth() * Math.min(1, restW / ah)), sx = (art.getWidth() - sw) / 2;
                batch.setColor(1, 1, 1, alpha);
                batch.draw(art, cx - aw / 2, cy + h / 2 - inset - ah, aw, ah, sx, 0, sw, art.getHeight(), false, false);
                batch.setColor(Color.WHITE);
            } else {
                centered(assets.title, card.name(), cx, cy + 14, fade(BG, alpha));
            }
            if (w > 120) centered(assets.mono, card.category().title, cx, y + 23, fade(BG, alpha));
        }
        batch.end();
    }

    // ------------------------------------------------------------------------------- drawing helpers

    /** SpriteBatch.end() turns blending off, so every shape pass turns it back on. */
    private void beginShapes() {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeType.Filled);
    }

    private void outline(float x, float y, float w, float h, float t, Color c) {
        shapes.setColor(c);
        shapes.rect(x, y, w, t);
        shapes.rect(x, y + h - t, w, t);
        shapes.rect(x, y, t, h);
        shapes.rect(x + w - t, y, t, h);
    }

    private void text(BitmapFont font, String s, float x, float yTop, Color c) {
        font.setColor(c);
        font.draw(batch, s, x, yTop);
    }

    private void centered(BitmapFont font, String s, float cx, float yTop, Color c) {
        font.setColor(c);
        layout.setText(font, s);
        font.draw(batch, layout, cx - layout.width / 2, yTop);
    }

    private static Color hex(String rgb) {
        return Color.valueOf(rgb);
    }

    /** A panel button whose label, state and action change with the phase. */
    private final class Button {
        final float x, y, w;
        String label = "";
        boolean visible, enabled;
        Runnable action = () -> {
        };

        Button(float x, float y, float w) {
            this.x = x;
            this.y = y;
            this.w = w;
        }

        void set(String label, boolean enabled, Runnable action) {
            this.label = label;
            this.enabled = enabled;
            this.action = action;
            this.visible = true;
        }

        boolean hit(float px, float py) {
            return visible && enabled && px >= x && px <= x + w && py >= y && py <= y + BTN_H;
        }

        void drawShape() {
            if (!visible) return;
            boolean hover = hit(mouse.x, mouse.y);
            shapes.setColor(!enabled ? LINE : hover ? GOLD : new Color(GOLD.r, GOLD.g, GOLD.b, 0.85f));
            shapes.rect(x, y, w, BTN_H);
        }

        void drawText() {
            if (visible) centered(assets.body, label, x + w / 2, y + 24, enabled ? BG : SOFT);
        }
    }

    // ------------------------------------------------------------------------------- --shots mode

    /** With --play, a scripted user clicks through David's turns; board clicks go through the 3D camera. */
    private void drive(float dt) {
        if (!userControl || isBot(match.currentPlayer())) return;
        driverCooldown -= dt;
        if (driverCooldown > 0 || phaseTime < 0.5f) return;
        driverCooldown = 0.35f;
        Player p = match.currentPlayer();
        switch (phase) {
            case CHOOSE_MOVE -> {
                int dest = Bot.chooseDestination(match.board, reach, match.nodeOf(p), p, match.rnd);
                if (phaseTime < 1.8f) return;
                Vector2 c = nodeCenter(dest);
                world.project(c.x, 0, c.y, tmp2);
                onClick(tmp2.x * VW, tmp2.y * VH);
            }
            case CHOOSE_SUGGESTION -> {
                Card[] wish = Bot.chooseSuggestion(p, match.roomOf(p), match.rnd);
                if (!picks.containsKey(Category.SUSPECT)) clickCard(wish[0]);
                else if (!picks.containsKey(Category.WEAPON)) clickCard(wish[1]);
                else onClick(buttonA.x + 20, buttonA.y + 10);
            }
            case HUMAN_END -> {
                Button b = Bot.certainSolution(p) != null ? buttonB : buttonA;
                onClick(b.x + 20, b.y + 10);
            }
            case CHOOSE_ACCUSATION -> {
                Card[] sure = Bot.certainSolution(p);
                if (!picks.containsKey(Category.SUSPECT)) clickCard(sure[0]);
                else if (!picks.containsKey(Category.WEAPON)) clickCard(sure[1]);
                else if (!picks.containsKey(Category.ROOM)) clickCard(sure[2]);
                else onClick(buttonA.x + 20, buttonA.y + 10);
            }
            default -> {
            }
        }
    }

    private void clickCard(Card card) {
        onClick(cellX(card) + 30, cellTop(card) - ROW_H / 2);
    }

    private void capture(float dt) {
        shotClock += dt;
        boolean wanted = !captured.contains(phase) && switch (phase) {
            case INTRO -> phaseTime > 3.2f;
            case ROLLING -> phaseTime > 0.8f;
            case CHOOSE_MOVE -> phaseTime > 1.0f;
            case MOVING -> phaseTime > 0.8f;
            case SUMMONING -> phaseTime > 1.3f;
            case REVEAL -> phaseTime > 1.6f;
            case ACCUSING -> phaseTime > 2.9f;
            case GAME_OVER -> phaseTime > 2.6f;
            case CHOOSE_SUGGESTION, HUMAN_END, CHOOSE_ACCUSATION -> phaseTime > 0.3f && !isBot(match.currentPlayer());
            default -> false;
        };
        if (wanted) {
            captured.add(phase);
            Pixmap shot = Pixmap.createFromFrameBuffer(0, 0, picW, picH);
            ByteBuffer pixels = shot.getPixels();
            for (int i = 3; i < pixels.limit(); i += 4) pixels.put(i, (byte) 255);
            String name = String.format("%02d-%s.png", ++shotCount, phase.name().toLowerCase());
            PixmapIO.writePNG(Gdx.files.absolute(options.shots() + "/" + name), shot, Deflater.DEFAULT_COMPRESSION, true);
            shot.dispose();
            System.out.println("captura " + name);
        }
        if ((phase == Phase.GAME_OVER && phaseTime > 3.2f) || shotClock > 400f) {
            System.out.println("fin: " + winnerText + " · turnos " + match.turn);
            Gdx.app.exit();
        }
    }
}
