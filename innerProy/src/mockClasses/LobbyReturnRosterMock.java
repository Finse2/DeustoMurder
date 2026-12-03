package mockClasses;

import activation.Screen.Lobby.LobbyRoster;
import Networking.packets.LobbyReturnPacket;
import java.util.UUID;

/** Headless regression checks for the returned-lobby state machine. */
public final class LobbyReturnRosterMock {
    private static void check(boolean value, String name) {
        if (!value) throw new AssertionError(name);
        System.out.println("[PASS] " + name);
    }

    public static void main(String[] args) {
        LobbyRoster roster = new LobbyRoster();
        UUID match = UUID.randomUUID();
        roster.markMatchStarted();
        check(roster.isMatchStarted(), "First match marked started");
        roster.applyLobbyReturn(LobbyReturnPacket.status(match, 0, 4));
        check(roster.isMatchStarted(), "Status alone does not return this player");
        roster.applyLobbyReturn(LobbyReturnPacket.rejected(match, "Not finished"));
        check(roster.isMatchStarted(), "Rejection does not reset match");
        roster.applyLobbyReturn(LobbyReturnPacket.confirmed(match, 1, 4));
        check(!roster.isMatchStarted(), "Confirmation resets match state");
        check(roster.isWaitingForReturns(), "Start disabled while others return");
        roster.applyLobbyReturn(LobbyReturnPacket.status(match, 3, 3));
        check(!roster.isWaitingForReturns(), "Departing participant adjusts return count");
        roster.markMatchStarted();
        check(roster.isMatchStarted(), "Second match can start");
        check(!roster.isWaitingForReturns(), "Old return counts cleared");
        roster.disconnect();
        roster.applyLobbyReturn(LobbyReturnPacket.confirmed(match, 3, 3));
        check(roster.isDisconnected(), "Disconnected roster cannot be revived by old packet");
        System.out.println("All lobby return roster checks passed.");
    }
}
