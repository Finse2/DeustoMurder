package activation.Screen;

import Networking.Client;
import Networking.common.GameActionType;
import Networking.packets.*;
import Networking.server.GameServer;
import achievements.PendingAchievementResult;
import activation.Screen.Lobby.LobbyRoster;
import administration.AdminBootstrap;
import administration.commands.AdminCommandContext;
import administration.commands.AdminCommandManager;
import game.core.GameConfig;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import static Networking.common.GameActionType.*;
import static utils.AllPaths.BoardRooms.NAME_LABORATORIOS;

/** Normal clients on an isolated local server, without top-level Swing windows. */
public final class MatchHandoffTest {
    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
    private static void await(BooleanSupplier ready) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!ready.getAsBoolean()) {
            check(System.nanoTime() < end, "Timeout waiting for the server");
            Thread.sleep(5);
        }
    }

    private static final class Peer implements Client.Listener {
        final Client client;
        final LobbyRoster lobby = new LobbyRoster();
        final BlockingQueue<GameActionPacket> actions = new LinkedBlockingQueue<>();
        volatile MainScreen.MatchStart start;
        volatile GameOverPacket over;
        volatile int choices;

        Peer(int port) { client = new Client("127.0.0.1", port, this); }
        public void onLobbyState(LobbyStatePacket packet) { lobby.apply(packet, client.getPlayerID()); }
        public boolean defersReady() { return true; }
        public void onGameStarted(GameStartPacket packet) { start = new MainScreen.MatchStart(lobby, packet); }
        public void onGameOverPacket(GameOverPacket packet) { over = packet; }
        public void onGameAction(GameActionPacket action) {
            if (action.getActionType() == REFUTATION_CHOICE_REQUEST) choices++;
            actions.offer(action);
        }
        GameActionPacket next(GameActionType expected) throws Exception {
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (true) {
                var action = actions.poll(Math.max(0, end - System.nanoTime()), TimeUnit.NANOSECONDS);
                if (action == null) throw new AssertionError("Waiting for " + expected);
                if (action.getActionType() == expected) return action;
            }
        }
        int roll() throws Exception {
            client.sendGameAction(ROLL_DICE, 0, 0);
            var result = next(DICE_RESULT);
            return result.getX() + result.getY();
        }
        void end() throws Exception {
            client.sendGameAction(END_TURN, 0, 0);
            next(TURN_CHANGED);
        }
    }

    private static boolean singleCard(Peer host, Peer guest) throws Exception {
        for (String actor : GameConfig.ACTOR_NAMES) for (String item : GameConfig.WEAPON_NAMES) {
            var theory = Set.of(actor, item, NAME_LABORATORIOS);
            var matches = guest.start.packet().getCards().stream().filter(c -> theory.contains(c.name())).toList();
            if (matches.size() != 1) continue;
            for (int i = 0; host.roll() < 8; i++) {
                check(i < 48, "Could not roll enough to reach the lab");
                host.end();
                guest.next(TURN_CHANGED);
                guest.roll();
                guest.end();
                host.next(TURN_CHANGED);
            }
            host.client.sendGameAction(MOVE_PLAYER, 2, 7);
            host.next(MOVE_ACCEPTED);
            long start = System.nanoTime();
            host.client.makeSuggestion(actor, item, NAME_LABORATORIOS);
            var reply = host.next(SUGGESTION_REFUTED);
            var notice = guest.next(SUGGESTION_REFUTED);
            check(matches.getFirst().name().equals(reply.getCardName()), "Wrong private card");
            check(notice.getCardName() == null && notice.getCardType() == null, "Private card in public notice");
            check(guest.choices == 0, "One legal choice should never show a dialog");
            System.out.println("PASS immediate private reply in " + (System.nanoTime() - start) / 1_000_000 + " ms");
            host.end();
            return true;
        }
        return false;
    }

    private static boolean session(String scenario) throws Exception {
        UUID id = UUID.randomUUID();
        GameServer server = new GameServer(0, id, new Random(7), true);
        Thread thread = Thread.ofPlatform().daemon().start(server::start);
        await(server::isRunning);
        Peer h = new Peer(server.getPort()), g = new Peer(server.getPort());
        try {
            h.client.connectAsHost(server.hostTicket(), "Host", "PC", id, null);
            await(() -> h.lobby.snapshot().size() == 1);
            g.client.connect("Guest", "PC", UUID.randomUUID());
            await(() -> h.lobby.snapshot().size() == 2);
            h.client.startGame();
            await(() -> h.start != null && g.start != null);
            UUID match = h.start.packet().getMatchId();
            if (scenario.equals("depart")) {
                g.client.disconnect();
                await(() -> h.lobby.snapshot().size() == 1);
                check(h.start.members().size() == 2, "Lost original seats before board construction");
                h.client.ready(match);
                h.next(TURN_TIMER_UPDATE);
                h.roll();
                System.out.println("PASS guest departure during startup, surviving host still plays");
                return true;
            }
            h.client.ready(match);
            g.client.ready(match);
            h.next(TURN_TIMER_UPDATE);
            g.next(TURN_TIMER_UPDATE);
            if (scenario.equals("single")) return singleCard(h, g);

            char[] password = UUID.randomUUID().toString().toCharArray();
            var service = AdminBootstrap.createLocalService(password);
            var contextId = service.openContext();
            try {
                var session = AdminCommandContext.fromSession(service.login("000", password, contextId).orElseThrow());
                var result = new AdminCommandManager(service).execute(scenario, session);
                check(result.success(), result.output());
                await(() -> h.over != null && g.over != null);
                for (Peer peer : List.of(h, g)) {
                    check(peer.over.isPracticeMatch() && peer.over.getAchievementResult() == null,
                            "Administrative result eligible for progression");
                }
                try {
                    PendingAchievementResult.from(h.over, id, h.client.getPlayerID());
                    throw new AssertionError("Practice result entered the journal");
                } catch (IllegalArgumentException expected) { }
                System.out.println("PASS " + scenario + " excluded from career for both clients");
            } finally {
                Arrays.fill(password, '\0');
                service.closeContext(contextId);
            }
            return true;
        } finally {
            g.client.disconnect();
            h.client.disconnect();
            server.stop();
            thread.join(4000);
            check(!thread.isAlive(), "Server did not stop");
        }
    }

    public static void main(String[] args) throws Exception {
        session("depart");
        session("FORCE_WIN Host");
        session("COLLAPSE CONFIRM");
        for (int i = 0; i < 12; i++) if (session("single")) return;
        throw new AssertionError("No suitable one-card deal");
    }
}
