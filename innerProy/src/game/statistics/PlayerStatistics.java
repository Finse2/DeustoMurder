package game.statistics;

/**
 * Represents the player statistics.
 */
public class PlayerStatistics {

    // IMPLEMENTACIONES:

    /*
    Registrar partidas abandonadas
    Calcular la racha actual y la mejor racha de victorias
    Contar movimientos realizados y movimientos inválidos
    Calcular el número medio de turnos por partida
    Registrar tiempo total jugado y tiempo medio por turno
    Guardar la última partida jugada
    Calcular el porcentaje de acusaciones correctas
    Añadir un sistema de puntos (ELO)
     */

    /** Player ID stored as <code>int</code>. */
    private int playerId;
    /** Player name stored as <code>String</code>. */
    private String playerName;
    /** Games played stored as <code>int</code>. */
    private int gamesPlayed;
    /** Wins stored as <code>int</code>. */
    private int wins;
    /** Losses stored as <code>int</code>. */
    private int losses;
    /** Accusations made stored as <code>int</code>. */
    private int accusationsMade;
    /** Correct accusations stored as <code>int</code>. */
    private int correctAccusations;
    /** Incorrect accusations stored as <code>int</code>. */
    private int incorrectAccusations;
    /** Total game duration millis stored as <code>long</code>. */
    private long totalGameDurationMillis;

    /**
     * Creates a new <code>PlayerStatistics</code>.
     *
     * @param playerId player ID (<code>int</code>)
     * @param playerName player name (<code>String</code>)
     */
    public PlayerStatistics (int playerId, String playerName) {
        this.playerId = playerId;
        this.playerName = playerName == null ? "" : playerName;
    }

    /**
     * Updates the name.
     * Execution is synchronized on the method's monitor.
     *
     * @param name name (<code>String</code>)
     */
    public synchronized void updateName (String name) {
        if (name != null && !name.trim().isEmpty()) {
            playerName = name.trim();
        }
    }

    /**
     * Records the game finished.
     * Execution is synchronized on the method's monitor.
     *
     * @param won won (<code>boolean</code>)
     * @param durationMillis duration millis (<code>long</code>)
     */
    public synchronized void recordGameFinished (boolean won, long durationMillis) {
        gamesPlayed++;

        if (won) {
            wins++;
        } else {
            losses++;
        }

        totalGameDurationMillis += Math.max (0, durationMillis);
    }

    /**
     * Records the accusation.
     * Execution is synchronized on the method's monitor.
     *
     * @param correct correct (<code>boolean</code>)
     */
    public synchronized void recordAccusation (boolean correct) {
        accusationsMade++;

        if (correct) {
            correctAccusations++;
        } else {
             incorrectAccusations++;
            }
        }

        /**
         * Returns the player ID.
         * Reads <code>playerId</code>.
         *
         * @return the player ID
         */
        public int getPlayerId(){
        return playerId;
    }

    /**
     * Returns the player name.
     * Reads <code>playerName</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the player name
     */
    public synchronized String getPlayerName() {
        return playerName;
    }

    /**
     * Returns the games played.
     * Reads <code>gamesPlayed</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the games played
     */
    public synchronized int getGamesPlayed() {
        return gamesPlayed;
    }

    /**
     * Returns the wins.
     * Reads <code>wins</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the wins
     */
    public synchronized int getWins() {
        return wins;
    }

    /**
     * Returns the losses.
     * Reads <code>losses</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the losses
     */
    public synchronized int getLosses() {
        return losses;
    }

    /**
     * Returns the accusations made.
     * Reads <code>accusationsMade</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the accusations made
     */
    public synchronized int getAccusationsMade() {
        return accusationsMade;
    }

    /**
     * Returns the correct accusations.
     * Reads <code>correctAccusations</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the correct accusations
     */
    public synchronized int getCorrectAccusations() {
        return correctAccusations;
    }

    /**
     * Returns the incorrect accusations.
     * Reads <code>incorrectAccusations</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the incorrect accusations
     */
    public synchronized int getIncorrectAccusations() {
        return incorrectAccusations;
    }

    /**
     * Returns the win rate.
     * Execution is synchronized on the method's monitor.
     *
     * @return the win rate
     */
    public synchronized double getWinRate() {
        if (gamesPlayed == 0) {
            return 0;
        }

        return (double) wins / gamesPlayed;
    }

    /**
     * Returns the accusation accuracy.
     * Execution is synchronized on the method's monitor.
     *
     * @return the accusation accuracy
     */
    public synchronized double getAccusationAccuracy() {
        if (accusationsMade == 0) {
            return 0;
        }

        return (double) correctAccusations / accusationsMade;
    }

    /**
     * Returns the average game duration millis.
     * Execution is synchronized on the method's monitor.
     *
     * @return the average game duration millis
     */
    public synchronized long getAverageGameDurationMillis () {
        if (gamesPlayed == 0) {
            return 0;
        }

        return totalGameDurationMillis / gamesPlayed;
    }

    /**
     * Returns a string representation of this object.
     * Execution is synchronized on the method's monitor.
     *
     * @return string representation of this object
     */
    @Override

    public synchronized String toString () {
        return "PlayerStatistics{" +
                "playerId=" + playerId +
                ", playerName='" + playerName + '\'' +
                ", gamesPlayed=" + gamesPlayed +
                ", wins=" + wins +
                ", losses=" + losses +
                ", winRate=" +
                String.format("%.1f%%", getWinRate() * 100) +
                '}';
    }
    /**
     * Returns the total game duration millis.
     * Reads <code>totalGameDurationMillis</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the total game duration millis
     */
    public synchronized long getTotalGameDurationMillis() {
        return totalGameDurationMillis;
    }

    /**
     * Creates a value from persisted.
     *
     * @param playerId player ID (<code>int</code>)
     * @param playerName player name (<code>String</code>)
     * @param gamesPlayed games played (<code>int</code>)
     * @param wins wins (<code>int</code>)
     * @param losses losses (<code>int</code>)
     * @param accusationsMade accusations made (<code>int</code>)
     * @param correctAccusations correct accusations (<code>int</code>)
     * @param incorrectAccusations incorrect accusations (<code>int</code>)
     * @param totalGameDurationMillis total game duration millis (<code>long</code>)
     * @return the resulting <code>PlayerStatistics</code> value
     */
    public static PlayerStatistics fromPersisted(
            int playerId,
            String playerName,
            int gamesPlayed,
            int wins,
            int losses,
            int accusationsMade,
            int correctAccusations,
            int incorrectAccusations,
            long totalGameDurationMillis
    ) {
        if (gamesPlayed < 0 || wins < 0 || losses < 0 ||
                (long) wins + losses != gamesPlayed ||
                accusationsMade < 0 ||
                correctAccusations < 0 ||
                incorrectAccusations < 0 ||
                (long) correctAccusations + incorrectAccusations != accusationsMade ||
                totalGameDurationMillis < 0) {
            throw new IllegalArgumentException("Invalid saved statistics");
        }

        PlayerStatistics stats = new PlayerStatistics(playerId, playerName);

        stats.gamesPlayed = gamesPlayed;
        stats.wins = wins;
        stats.losses = losses;
        stats.accusationsMade = accusationsMade;
        stats.correctAccusations = correctAccusations;
        stats.incorrectAccusations = incorrectAccusations;
        stats.totalGameDurationMillis = totalGameDurationMillis;

        return stats;
    }

}
