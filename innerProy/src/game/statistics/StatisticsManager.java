package game.statistics;

import model.Player;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Represents the statistics manager.
 */
public class StatisticsManager {

    // IMPLEMENTACIONES:

    /*
    Ranking por victorias y win-rate
    Consultar los mejores jugadores de una categoría
    Filtrar estadísticas por periodo
    Añadir un sistema de puntos configurable
    Importar estadísticas desde un CSV
    Guardar y recuperar estadísticas entre ejecuciones
    Detectar estadísticas inconsistentes
    Generar informes generales de todas las partidas
     */

    /** Statistics by player ID stored as <code>Map&lt;Integer, PlayerStatistics&gt;</code>. */
    private final Map<Integer, PlayerStatistics> statisticsByPlayerId = new HashMap<>();
    /** Games played stored as <code>Map&lt;String, Integer&gt;</code>. */
    private final Map<String, Integer> gamesPlayed = new HashMap<>();
    /** Games won stored as <code>Map&lt;String, Integer&gt;</code>. */
    private final Map<String, Integer> gamesWon = new HashMap<>();

    /**
     * Returns the or create.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>int</code>)
     * @param playerName player name (<code>String</code>)
     * @return the or create
     */
    public synchronized PlayerStatistics getOrCreate(int playerId, String playerName) {
        PlayerStatistics statistics = statisticsByPlayerId.get(playerId);

        if (statistics == null) {
            statistics = new PlayerStatistics(playerId, playerName);

            statisticsByPlayerId.put(playerId, statistics);
        } else {
            statistics.updateName(playerName);
        }

        return statistics;
    }

    /**
     * Records the game finished.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>int</code>)
     * @param playerName player name (<code>String</code>)
     * @param won won (<code>boolean</code>)
     * @param durationMillis duration millis (<code>long</code>)
     */
    public synchronized void recordGameFinished(int playerId, String playerName, boolean won, long durationMillis) {
        getOrCreate(playerId, playerName).recordGameFinished(won, durationMillis);
    }

    /**
     * Records the accusation.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>int</code>)
     * @param playerName player name (<code>String</code>)
     * @param correct correct (<code>boolean</code>)
     */
    public synchronized void recordAccusation(int playerId, String playerName, boolean correct) {
        getOrCreate(playerId, playerName).recordAccusation(correct);
    }

    /**
     * Returns the statistics.
     * Delegates to <code>statisticsByPlayerId.get</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>int</code>)
     * @return the statistics
     */
    public synchronized PlayerStatistics getStatistics(int playerId) {
        return statisticsByPlayerId.get(playerId);
    }

    /**
     * Returns the all statistics.
     * Execution is synchronized on the method's monitor.
     *
     * @return the all statistics
     */
    public synchronized List<PlayerStatistics> getAllStatistics() {
        return new ArrayList<>(statisticsByPlayerId.values());
    }

    /**
     * Returns the leaderboard.
     * Execution is synchronized on the method's monitor.
     *
     * @return the leaderboard
     */
    public synchronized List<PlayerStatistics> getLeaderboard() {
        List<PlayerStatistics> result = getAllStatistics();

        result.sort(Comparator.comparingInt(
                        PlayerStatistics::getWins).reversed()
                .thenComparing(
                        Comparator.comparingDouble(
                                PlayerStatistics::getWinRate).reversed())
                .thenComparing(
                        PlayerStatistics::getPlayerName,
                        String.CASE_INSENSITIVE_ORDER));

        return result;
    }

    /**
     * Returns the registered player count.
     * Delegates to <code>statisticsByPlayerId.size</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the registered player count
     */
    public synchronized int getRegisteredPlayerCount() {
        return statisticsByPlayerId.size();
    }

    /**
     * Removes the player.
     * Delegates to <code>statisticsByPlayerId.remove</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>int</code>)
     */
    public synchronized void removePlayer(int playerId) {
        statisticsByPlayerId.remove(playerId);
    }

    /**
     * Performs the export csv operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param destination destination (<code>Path</code>)
     * @throws IOException if an input or output operation fails
     */
    public synchronized void exportCSV(Path destination) throws IOException {
        Objects.requireNonNull(destination);

        Path parent = destination.toAbsolutePath().getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        try (BufferedWriter writer = Files.newBufferedWriter(destination, StandardCharsets.UTF_8)) {
            writer.write("playerId,playerName,gamesPlayed,wins,losses," +
                    "winRate,accusationsMade,correctAccusations," +
                    "incorrectAccusations,averageGameDurationMillis");

            writer.newLine();

            for (PlayerStatistics stats : getLeaderboard()) {
                writer.write(stats.getPlayerId() + ",");
                writer.write(csv(stats.getPlayerName()) + ",");
                writer.write(stats.getGamesPlayed() + ",");
                writer.write(stats.getWins() + ",");
                writer.write(stats.getLosses() + ",");
                writer.write(stats.getWinRate() + ",");
                writer.write(stats.getAccusationsMade() + ",");
                writer.write(stats.getCorrectAccusations() + ",");
                writer.write(stats.getIncorrectAccusations() + ",");
                writer.write(
                        stats.getAverageGameDurationMillis() + "");
                writer.newLine();
            }
        }
    }

    /**
     * Returns the result of the csv operation.
     *
     * @param value value (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private static String csv(String value) {
        if (value == null) {
            return "";
        }

        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    /**
     * Records the game.
     *
     * @param players players (<code>List&lt;Player&gt;</code>)
     * @param winner winner (<code>Player</code>)
     */
    public void recordGame(List<Player> players, Player winner) {
        for (Player player : players) {
            String playerName = player.getName();

            gamesPlayed.put(playerName, gamesPlayed.getOrDefault(playerName, 0) + 1);

            gamesWon.putIfAbsent(playerName, 0);

            if (winner != null && winner.equals(player)) {
                gamesWon.put(playerName, gamesWon.get(playerName) + 1);
            }
        }
    }
    /**
     * Restores the statistics.
     * Execution is synchronized on the method's monitor.
     *
     * @param statistics statistics (<code>PlayerStatistics</code>)
     */
    public synchronized void restoreStatistics(PlayerStatistics statistics) {
        Objects.requireNonNull(statistics, "statistics");

        statisticsByPlayerId.put(
                statistics.getPlayerId(),
                statistics
        );
    }
}
