package deustomurder.gdx;

import deustomurder.gdx.Cards.Card;
import deustomurder.gdx.Cards.Category;
import deustomurder.gdx.Match.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Decisions of a computer detective. Only what the player has seen is used, never the solution. */
final class Bot {

    private Bot() {
    }

    static List<Card> unknown(Player p, Category category) {
        List<Card> out = new ArrayList<>();
        for (Card c : Cards.of(category)) if (!p.known.containsKey(c)) out.add(c);
        return out;
    }

    /** The solution, once a single card is left unknown in every category; otherwise null. */
    static Card[] certainSolution(Player p) {
        List<Card> s = unknown(p, Category.SUSPECT), w = unknown(p, Category.WEAPON), r = unknown(p, Category.ROOM);
        return s.size() == 1 && w.size() == 1 && r.size() == 1 ? new Card[]{s.get(0), w.get(0), r.get(0)} : null;
    }

    /** Suspect and weapon still unknown to the player, picked at random. */
    static Card[] chooseSuggestion(Player p, Card room, Random rnd) {
        return new Card[]{pick(unknown(p, Category.SUSPECT), Cards.SUSPECTS, rnd),
                pick(unknown(p, Category.WEAPON), Cards.WEAPONS, rnd), room};
    }

    private static Card pick(List<Card> preferred, List<Card> all, Random rnd) {
        List<Card> from = preferred.isEmpty() ? all : preferred;
        return from.get(rnd.nextInt(from.size()));
    }

    /** Enters a reachable room it knows nothing about, or walks towards the nearest one. */
    static int chooseDestination(Board board, Board.Search reach, int from, Player p, Random rnd) {
        Board.Search all = board.search(from, Integer.MAX_VALUE);
        int target = -1, best = Integer.MAX_VALUE;
        for (int pass = 0; pass < 2 && target < 0; pass++) {
            for (int r = 0; r < 9; r++) {
                int node = Board.roomNode(r);
                boolean wanted = pass == 1 || !p.known.containsKey(Cards.ROOMS.get(r));
                if (node == from || !wanted || all.dist()[node] < 0) continue;
                // A reachable room wins over a nearer one that is out of reach this turn.
                int score = all.dist()[node] + (reach.reaches(node) ? 0 : 1000);
                if (score < best) {
                    best = score;
                    target = node;
                }
            }
        }
        if (reach.reaches(target)) return target;

        Board.Search toTarget = board.search(target, Integer.MAX_VALUE);
        int choice = -1, closest = Integer.MAX_VALUE;
        for (int n = 0; n < Board.NODES; n++) {
            if (!reach.reaches(n) || Board.isRoomNode(n)) continue;
            int d = toTarget.dist()[n];
            if (d >= 0 && (d < closest || (d == closest && rnd.nextBoolean()))) {
                closest = d;
                choice = n;
            }
        }
        return choice >= 0 ? choice : target;
    }
}
