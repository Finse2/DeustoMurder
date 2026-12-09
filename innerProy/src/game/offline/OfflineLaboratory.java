package game.offline;

import game.ai.core.BotDifficulty;
import game.core.GameSetup;
import game.offline.LocalMatchEngine.*;
import java.util.*;
import java.util.function.IntConsumer;

/** Headless evaluation with rotating seats and a fixed action budget. */
public final class OfflineLaboratory {
    /**
     * Creates a new <code>OfflineLaboratory</code>.
     */
    private OfflineLaboratory() {}
    /**
     * Represents the data record for row.
     * @param difficulty difficulty (<code>BotDifficulty</code>)
     * @param games games (<code>int</code>)
     * @param wins wins (<code>int</code>)
     */
    public record Row(BotDifficulty difficulty, int games, int wins) {
        /**
         * Returns the result of the win rate operation.
         *
         * @return the resulting <code>double</code> value
         */
        public double winRate() { return games == 0 ? 0 : 100.0 * wins / games; }
    }
    /**
     * Represents the data record for report.
     * @param requested requested (<code>int</code>)
     * @param completed completed (<code>int</code>)
     * @param noWinner no winner (<code>int</code>)
     * @param truncated truncated (<code>int</code>)
     * @param actions actions (<code>long</code>)
     * @param turns turns (<code>long</code>)
     * @param suggestions suggestions (<code>long</code>)
     * @param refutations refutations (<code>long</code>)
     * @param accusations accusations (<code>long</code>)
     * @param elapsedMillis elapsed millis (<code>long</code>)
     * @param rows rows (<code>List&lt;Row&gt;</code>)
     */
    public record Report(int requested, int completed, int noWinner, int truncated, long actions,
                         long turns, long suggestions, long refutations, long accusations, long elapsedMillis,
                         List<Row> rows) {
        /**
         * Creates a new <code>Report</code>.
         * Updates <code>rows</code>.
         *
         * @param requested requested (<code>int</code>)
         * @param completed completed (<code>int</code>)
         * @param noWinner no winner (<code>int</code>)
         * @param truncated truncated (<code>int</code>)
         * @param actions actions (<code>long</code>)
         * @param turns turns (<code>long</code>)
         * @param suggestions suggestions (<code>long</code>)
         * @param refutations refutations (<code>long</code>)
         * @param accusations accusations (<code>long</code>)
         * @param elapsedMillis elapsed millis (<code>long</code>)
         * @param rows rows (<code>List&lt;Row&gt;</code>)
         */
        public Report { rows = List.copyOf(rows); }
        /**
         * Returns the result of the summary operation.
         *
         * @return the resulting <code>String</code> value
         */
        public String summary() {
            StringBuilder s = new StringBuilder("AI LABORATORY\n\n");
            s.append(String.format(Locale.ROOT,"Partidas: %d / %d%nSin ganador: %d%nLímite de acciones: %d%nAcciones: %d%nTurnos: %d%nSospechas: %d%nRefutaciones: %d%nAcusaciones: %d%nTiempo: %.2f s%n%n", completed,requested,noWinner,truncated,actions,turns,suggestions,refutations,accusations,elapsedMillis/1000.0));
            for (Row r : rows) s.append(String.format(Locale.ROOT,"%-12s %d / %d victorias (%.1f%%)%n",r.difficulty(),r.wins(),r.games(),r.winRate()));
            return s.toString();
        }
        /**
         * Returns the result of the csv operation.
         *
         * @return the resulting <code>String</code> value
         */
        public String csv() {
            StringBuilder s = new StringBuilder("difficulty,games,wins,win_rate_pct\n");
            for (Row r : rows) s.append(String.format(Locale.ROOT,"%s,%d,%d,%.4f%n",r.difficulty(),r.games(),r.wins(),r.winRate()));
            return s.toString();
        }
    }
    /**
     * Runs the task implemented by this object.
     *
     * @param games games (<code>int</code>)
     * @param seed seed (<code>long</code>)
     * @param actionLimit action limit (<code>int</code>)
     * @param progress progress (<code>IntConsumer</code>)
     * @return the resulting <code>Report</code> value
     */
    public static Report run(int games, long seed, int actionLimit, IntConsumer progress) {
        if (games < 1 || games > 1000) throw new IllegalArgumentException("Choose 1–1000 matches");
        BotDifficulty[] levels = BotDifficulty.values();
        if (levels.length != 4) throw new IllegalStateException("Expected four difficulty levels");
        int[] wins = new int[levels.length];
        int completed = 0, draws = 0, truncated = 0;
        long actions = 0, turns = 0, suggestions = 0, refutations = 0, accusations = 0;
        long started = System.nanoTime(); Random random = new Random(seed);
        var actors = GameSetup.createActors().stream().map(a -> a.getName()).toList();
        for (int i = 0; i < games && !Thread.currentThread().isInterrupted(); i++) {
            List<String> casting = new ArrayList<>(actors); Collections.shuffle(casting, random);
            List<Participant> roster = new ArrayList<>();
            BotDifficulty[] seat = new BotDifficulty[4];
            for (int j = 0; j < 4; j++) {
                seat[j] = levels[(i+j)%4];
                roster.add(new Participant("Agent " + (j+1), casting.get(j), j == 0 ? null : seat[j]));
            }
            var result = LocalMatchEngine.simulate(roster, seat[0], random.nextLong(), actionLimit);
            if (Thread.currentThread().isInterrupted()) break;
            completed++; actions += result.actions(); turns += result.turns(); suggestions += result.suggestions();
            refutations += result.refutations(); accusations += result.accusations();
            if (result.status() == Status.WON && result.winnerId() != null) wins[seat[result.winnerId()].ordinal()]++;
            else if (result.status() == Status.NO_WINNER) draws++;
            else truncated++;
            if (progress != null) progress.accept(completed);
        }
        List<Row> rows = new ArrayList<>();
        for (BotDifficulty level : levels) rows.add(new Row(level, completed, wins[level.ordinal()]));
        return new Report(games, completed, draws, truncated, actions, turns, suggestions, refutations, accusations,
                (System.nanoTime()-started)/1_000_000, rows);
    }
    /**
     * Entry point for <code>OfflineLaboratory</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        int count = args.length == 0 ? 4 : Integer.parseInt(args[0]);
        int limit = args.length < 2 ? 600 : Integer.parseInt(args[1]);
        System.out.println(run(count, 20261204L, limit, n -> System.out.println("Match " + n + " / " + count)).summary());
    }
}
