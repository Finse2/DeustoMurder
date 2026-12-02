
package game.turns;

import model.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public class RoundManager {

    private final List<Player> players;
    private int currentPlayerIndex;
    private boolean turnsActive;
    private Consumer<Player> onTurnChanged;

    public RoundManager(List<Player> players) {
        if (players == null) {
            throw new IllegalArgumentException("The player list cannot be null");
        }

        this.players = new ArrayList<>(players);
        this.currentPlayerIndex = 0;
        this.turnsActive = false;
    }

    public void startTurns() {
        currentPlayerIndex = 0;
        turnsActive = false;

        for (int i = 0; i < players.size(); i++) {
            if (!players.get(i).isEliminated()) {
                currentPlayerIndex = i;
                turnsActive = true;
                break;
            }
        }

        notifyTurnChanged();
    }

    public void setOnTurnChanged(Consumer<Player> listener) {
        this.onTurnChanged = listener;
        notifyTurnChanged();
    }

    private void notifyTurnChanged() {
        if (onTurnChanged != null) {
            onTurnChanged.accept(getCurrentPlayer());
        }
    }

    public Player getCurrentPlayer() {
        if (!turnsActive || players.isEmpty()) {
            return null;
        }

        return players.get(currentPlayerIndex);
    }

    public boolean isPlayerTurn(Player player) {
        return turnsActive
                && player != null
                && !player.isEliminated()
                && getCurrentPlayer() == player;
    }

    public void nextTurn() {
        if (!turnsActive || players.isEmpty()) {
            return;
        }

        for (int i = 1; i <= players.size(); i++) {
            int nextIndex = (currentPlayerIndex + i) % players.size();

            if (!players.get(nextIndex).isEliminated()) {
                currentPlayerIndex = nextIndex;
                notifyTurnChanged();
                return;
            }
        }

        stopTurns();
    }

    public void stopTurns() {
        turnsActive = false;
        notifyTurnChanged();
    }

    public boolean areTurnsActive() {
        return turnsActive;
    }

    public int getCurrentPlayerIndex() {
        return currentPlayerIndex;
    }

    public List<Player> getPlayers() {
        return Collections.unmodifiableList(players);
    }

    public int getActivePlayerCount() {
        int count = 0;

        for (Player player : players) {
            if (!player.isEliminated()) {
                count++;
            }
        }

        return count;
    }

    public List<Player> getActivePlayers() {
        List<Player> activePlayers = new ArrayList<>();

        for (Player player : players) {
            if (!player.isEliminated()) {
                activePlayers.add(player);
            }
        }

        return Collections.unmodifiableList(activePlayers);
    }
}
