package deustomurder.gdx;

import deustomurder.gdx.Cards.Card;
import deustomurder.gdx.Match.Player;

/** Plays whole matches between bots without graphics, using the same rules and decisions as the window. */
final class Simulator {
    private static final int MAX_TURNS = 2000;

    private Simulator() {
    }

    /** Returns the process exit code: 0 when every match ends with a correct accusation. */
    static int run(int matches, long seed) {
        long turns = 0;
        int longest = 0;
        int[] wins = new int[4];
        for (int i = 0; i < matches; i++) {
            Match m = new Match(seed + i);
            int winner = playOut(m);
            if (winner < 0) {
                System.err.println("FALLO: la partida con semilla " + (seed + i) + " no termina bien");
                return 1;
            }
            wins[winner]++;
            turns += m.turn;
            longest = Math.max(longest, m.turn);
        }
        System.out.printf("OK: %d partidas, %.1f turnos de media, la más larga %d.%n",
                matches, turns / (double) matches, longest);
        for (int i = 0; i < 4; i++) {
            System.out.printf("  %s gana %d%n", new Match(0).players.get(i).name, wins[i]);
        }
        return 0;
    }

    /** Index of the winning player, or -1 if the match breaks a rule or never ends. */
    static int playOut(Match m) {
        while (m.turn < MAX_TURNS) {
            Player p = m.currentPlayer();
            Card[] sure = Bot.certainSolution(p);
            if (sure != null) {
                // Bots accuse only when certain, so a wrong accusation means the deduction is broken.
                return m.isSolution(sure[0], sure[1], sure[2]) ? m.players.indexOf(p) : -1;
            }
            int roll = 2 + m.rnd.nextInt(6) + m.rnd.nextInt(6);
            int from = m.nodeOf(p);
            Board.Search reach = m.board.search(from, roll);
            int dest = Bot.chooseDestination(m.board, reach, from, p, m.rnd);
            if (!reach.reaches(dest)) return -1;
            m.suspectNode[m.suspectIndex(p.suspect)] = dest;

            Card room = m.roomOf(p);
            if (room != null) {
                Card[] s = Bot.chooseSuggestion(p, room, m.rnd);
                m.summon(s[0], room);
                m.learn(p, s, m.refute(p, s[0], s[1], s[2]));
            }
            m.advance();
        }
        return -1;
    }
}
