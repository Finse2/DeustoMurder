package Networking.server;

import Networking.Client;
import Networking.common.GameActionType;
import Networking.packets.GameActionPacket;
import Networking.packets.GameStartPacket;
import administration.commands.AdminCommand;
import utils.AllPaths.BoardRooms;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * Guards the server administrative commands over a real loopback match:
 * argument validation, pause and resume, hand and solution inspection, dice and
 * timer overrides, teleport, and the three ways an administrator ends a match.
 */
public final class AdminCommandTest {
    private enum Ending { COLLAPSE, FORCE_WIN, KICK }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > end) throw new AssertionError("Timed out waiting for state transition");
            Thread.sleep(10);
        }
    }

    private static void rejects(GameServer server, AdminCommand command, String expected, String... args) {
        try {
            String result = server.executeAdminCommand(command, args);
            throw new AssertionError(command + " should fail, returned: " + result);
        } catch (IllegalArgumentException | IllegalStateException expectedFailure) {
            check(expectedFailure.getMessage().contains(expected),
                    command + " failed with an unexpected message: " + expectedFailure.getMessage());
        }
    }

    private static final class Peer implements Client.Listener {
        final Client client;
        volatile GameStartPacket start;
        volatile GameActionPacket timer, dice, pause, teleport;
        volatile int turnChanges;
        Peer(int port) { client = new Client("127.0.0.1", port, this); }
        public boolean defersReady() { return true; }
        public void onGameStarted(GameStartPacket packet) { start = packet; }
        public void onGameAction(GameActionPacket p) {
            switch (p.getActionType()) {
                case TURN_TIMER_UPDATE -> timer = p;
                case DICE_RESULT -> dice = p;
                case ADMIN_PAUSE_STATE -> pause = p;
                case ADMIN_TELEPORT -> teleport = p;
                case TURN_CHANGED -> turnChanges++;
                default -> { }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        for (Ending ending : Ending.values()) run(ending);
    }

    private static void run(Ending ending) throws Exception {
        UUID hostId = UUID.randomUUID();
        GameServer server = new GameServer(0, hostId, new Random(7), true);
        Thread thread = Thread.ofPlatform().daemon().start(server::start);
        await(server::isRunning);
        Peer h = new Peer(server.getPort()), g = new Peer(server.getPort());
        try {
            rejects(server, AdminCommand.PAUSE, "NO ACTIVE LOCAL MATCH.");
            h.client.connectAsHost(server.hostTicket(), "Host", "PC", hostId, null);
            await(() -> h.client.getPlayerID() > 0);
            g.client.connect("Guest", "PC", UUID.randomUUID());
            await(() -> g.client.getPlayerID() > 0);
            h.client.startGame(true);
            await(() -> h.start != null && g.start != null);
            UUID match = h.start.getMatchId();
            h.client.ready(match);
            g.client.ready(match);
            await(() -> h.timer != null && g.timer != null);
            Peer first = h.start.getCurrentPlayerID() == h.client.getPlayerID() ? h : g;
            String firstId = Integer.toString(first.client.getPlayerID());
            Peer other = first == h ? g : h;
            String otherId = Integer.toString(other.client.getPlayerID());

            // Argument validation.
            rejects(server, AdminCommand.PAUSE, "USAGE: PAUSE", "now");
            rejects(server, AdminCommand.SET_DICE, "Expected a number from 2 to 12", "13");
            rejects(server, AdminCommand.SET_DICE, "Expected a number from 2 to 12", "x");
            rejects(server, AdminCommand.INSPECT_HAND, "USAGE: INSPECT_HAND <PLAYER>");
            rejects(server, AdminCommand.INSPECT_HAND, "Unknown or ambiguous player", "Nobody");
            rejects(server, AdminCommand.COLLAPSE, "USAGE: COLLAPSE CONFIRM", "yes");
            rejects(server, AdminCommand.TELEPORT, "USAGE: TELEPORT", firstId);
            rejects(server, AdminCommand.TELEPORT, "Unknown room or no free position", firstId, "Nowhere");
            rejects(server, AdminCommand.HELP, "Not a server administrative command.");

            // Read-only inspection.
            String hand = server.executeAdminCommand(AdminCommand.INSPECT_HAND, new String[]{"Guest"});
            check(hand.startsWith("Guest\n") && hand.lines().count() > 1, "hand listing: " + hand);
            String byId = server.executeAdminCommand(AdminCommand.INSPECT_HAND,
                    new String[]{Integer.toString(g.client.getPlayerID())});
            check(byId.equals(hand), "selector by ID and by name agree");
            String solution = server.executeAdminCommand(AdminCommand.REVEAL_SOLUTION, new String[0]);
            check(solution.lines().count() == 3 && solution.contains("SUSPECT: ")
                    && solution.contains("WEAPON: ") && solution.contains("ROOM: "), "solution: " + solution);

            // Pause and resume.
            check(server.executeAdminCommand(AdminCommand.PAUSE, new String[0]).equals("MATCH PAUSED."), "pause");
            await(() -> h.pause != null && h.pause.getX() == 1);
            check(server.executeAdminCommand(AdminCommand.PAUSE, new String[0]).equals("Match already paused."),
                    "second pause");
            check(server.executeAdminCommand(AdminCommand.SET_TURN_TIME, new String[]{"40"})
                    .equals("Turn timer reset to 40 seconds."), "timer while paused");
            await(() -> h.timer.getX() == 40);
            check(server.executeAdminCommand(AdminCommand.RESUME, new String[0]).equals("MATCH RESUMED."), "resume");
            await(() -> h.pause.getX() == 0);
            check(server.executeAdminCommand(AdminCommand.RESUME, new String[0]).equals("Match is not paused."),
                    "second resume");
            check(server.executeAdminCommand(AdminCommand.SET_TURN_TIME, new String[]{"90"})
                    .equals("Turn timer reset to 90 seconds."), "timer while running");
            await(() -> h.timer.getX() == 90);

            // Teleporting a waiting player leaves the current turn intact; a forced total then applies.
            String teleported = server.executeAdminCommand(AdminCommand.TELEPORT,
                    new String[]{otherId, BoardRooms.NAME_CAFETERIA});
            check(teleported.endsWith(" teleported to " + BoardRooms.NAME_CAFETERIA), "teleport: " + teleported);
            await(() -> h.teleport != null && g.teleport != null);
            check(h.teleport.getPlayerID() == other.client.getPlayerID(), "teleport broadcast");
            check(server.executeAdminCommand(AdminCommand.SET_DICE, new String[]{"7"})
                    .equals("Next legal dice roll: 7"), "set dice");
            first.client.sendGameAction(GameActionType.ROLL_DICE, 0, 0);
            await(() -> h.dice != null);
            check(h.dice.getX() + h.dice.getY() == 7, "forced dice total");
            rejects(server, AdminCommand.TELEPORT, "Teleport only before", firstId, BoardRooms.NAME_CAFETERIA);
            System.out.println("PASS admin validation, inspection, pause, timer, teleport and dice (" + ending + ")");

            if (ending == Ending.COLLAPSE) {
                // The clock alone ends the turn once the shortest allowed duration runs out.
                int before = h.turnChanges;
                check(server.executeAdminCommand(AdminCommand.SET_TURN_TIME, new String[]{"5"})
                        .equals("Turn timer reset to 5 seconds."), "short timer");
                long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(9);
                while (h.turnChanges == before && System.nanoTime() < end) Thread.sleep(25);
                check(h.turnChanges > before, "turn expires when the clock runs out");
                System.out.println("PASS turn clock expiry advances the turn");
            }
            switch (ending) {
                case COLLAPSE -> check(server.executeAdminCommand(AdminCommand.COLLAPSE, new String[]{"CONFIRM"})
                        .equals("MATCH ENDED WITHOUT WINNER."), "collapse");
                case FORCE_WIN -> check(server.executeAdminCommand(AdminCommand.FORCE_WIN, new String[]{"Guest"})
                        .equals("Forced winner: Guest"), "force win");
                case KICK -> {
                    rejects(server, AdminCommand.KICK, "Cannot kick the host", "Host");
                    check(server.executeAdminCommand(AdminCommand.KICK, new String[]{"Guest"})
                            .equals("Disconnected Guest"), "kick");
                    await(() -> !g.client.isConnected());
                }
            }
            if (ending != Ending.KICK) {
                await(() -> server.getCompletedMatch().isPresent());
                rejects(server, AdminCommand.PAUSE, "NO ACTIVE LOCAL MATCH.");
            }
            System.out.println("PASS admin " + ending + " ends the match");
        } finally {
            g.client.disconnect();
            h.client.disconnect();
            server.stop();
            thread.join(5000);
            check(!thread.isAlive(), "server shutdown");
        }
    }
}
