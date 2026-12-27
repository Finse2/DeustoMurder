package Networking.server;

import model.Actor;
import model.Card;
import model.Player;
import model.Room;
import model.Weapon;
import model.board.BoardFactory;
import model.board.RawRoom;

import java.awt.Point;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Stateless helpers for the server administrative commands: argument checks,
 * player lookup, card listings and teleport destinations.
 * <code>GameServer.executeAdminCommand</code> keeps every change to match state,
 * under the server's monitor; nothing here reads or writes server fields.
 */
final class AdminCommands {

    private AdminCommands() {
    }

    /**
     * Requires an exact number of arguments.
     *
     * @param args command arguments
     * @param count expected count (<code>int</code>)
     * @param usage usage text shown on failure (<code>String</code>)
     * @throws IllegalArgumentException when the count differs
     */
    static void requireArguments(String[] args, int count, String usage) {
        if (args.length != count) throw new IllegalArgumentException("USAGE: " + usage);
    }

    /**
     * Requires the single argument <code>CONFIRM</code>.
     *
     * @param args command arguments
     * @param command command name (<code>String</code>)
     * @throws IllegalArgumentException when the confirmation is missing
     */
    static void requireConfirmation(String[] args, String command) {
        requireArguments(args, 1, command + " CONFIRM");
        if (!args[0].equalsIgnoreCase("CONFIRM")) {
            throw new IllegalArgumentException("USAGE: " + command + " CONFIRM");
        }
    }

    /**
     * Parses a number inside an inclusive range.
     *
     * @param value text to parse (<code>String</code>)
     * @param min lowest accepted value (<code>int</code>)
     * @param max highest accepted value (<code>int</code>)
     * @return the parsed number
     * @throws IllegalArgumentException when the text is not a number in range
     */
    static int number(String value, int min, int max) {
        try {
            int number = Integer.parseInt(value);
            if (number >= min && number <= max) return number;
        } catch (NumberFormatException ignored) {}
        throw new IllegalArgumentException("Expected a number from " + min + " to " + max);
    }

    /**
     * Finds the one player matching a selector, by ID or by name ignoring case.
     *
     * @param players match players (<code>List&lt;Player&gt;</code>)
     * @param selector player ID or name (<code>String</code>)
     * @return the matching player
     * @throws IllegalArgumentException when no player or several players match
     */
    static Player player(List<Player> players, String selector) {
        List<Player> matches = players.stream()
                .filter(p -> selector.equals(Integer.toString(p.getPlayerID()))
                        || selector.equalsIgnoreCase(p.getName())).toList();
        if (matches.size() != 1) throw new IllegalArgumentException("Unknown or ambiguous player. Use the ID from PLAYERS.");
        return matches.getFirst();
    }

    /**
     * Lists cards one per line, prefixed by their kind.
     *
     * @param cards cards to list (<code>List&lt;Card&gt;</code>)
     * @return the listing
     */
    static String cards(List<Card> cards) {
        return cards.stream().map(AdminCommands::cardName).collect(Collectors.joining("\n"));
    }

    /**
     * Finds the first free player position in a room, by room name ignoring case.
     *
     * @param room room name (<code>String</code>)
     * @param mover player being moved, whose own position does not count as taken (<code>Player</code>)
     * @param players match players (<code>List&lt;Player&gt;</code>)
     * @return the free position, or <code>null</code> for an unknown or full room
     */
    static Point freeRoomPosition(String room, Player mover, List<Player> players) {
        for (RawRoom raw : BoardFactory.createRawRooms()) {
            if (!raw.name().equalsIgnoreCase(room)) continue;
            for (Point position : raw.playerPositions()) {
                boolean occupied = players.stream().anyMatch(other -> other != mover
                        && !other.isEliminated() && other.getPiece().getX() == position.x
                        && other.getPiece().getY() == position.y);
                if (!occupied) return position;
            }
        }
        return null;
    }

    private static String cardName(Card card) {
        if (card instanceof Actor actor) return "SUSPECT: " + actor.getName();
        if (card instanceof Weapon weapon) return "WEAPON: " + weapon.getName();
        if (card instanceof Room room) return "ROOM: " + room.getName();
        return String.valueOf(card);
    }
}
