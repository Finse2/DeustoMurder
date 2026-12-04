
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

        // El constructor valida que exista una lista de jugadores y copia su
        // estructura.
        // Los objetos Player siguen siendo las mismas referencias para
        // consultar su estado de eliminación.
        // El índice inicial es cero, pero los turnos permanecen inactivos
        // hasta llamar a startTurns.
        // La copia conserva el orden de los turnos aunque el llamador modifique su lista.
        // Los objetos Player se comparten para consultar su estado de eliminación actualizado.
        this.players = new ArrayList<>(players);
        this.currentPlayerIndex = 0;
        this.turnsActive = false;
    }

    public void startTurns() {
        currentPlayerIndex = 0;
        turnsActive = false;

        // La búsqueda inicial examina la lista en su orden original.
        // El primer jugador no eliminado se convierte en el titular del turno.
        // Si no existe ninguno, el indicador turnsActive permanece
        // desactivado. getCurrentPlayer devuelve null cuando no hay turno
        // activo.
        // El primer turno corresponde al primer participante que no haya sido eliminado.
        // Si no hay ninguno, el gestor permanece inactivo.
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
        // El Consumer registrado recibe al jugador actual mediante
        // notifyTurnChanged.
        // Al establecer el listener se notifica inmediatamente el estado
        // existente. isPlayerTurn exige que los turnos estén activos, que el
        // jugador no esté eliminado y que sea la misma referencia que la
        // actual.
        // Al registrar el observador se comunica también el turno actual.
        // Así, la interfaz no necesita esperar al siguiente cambio para mostrar el jugador activo.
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

        // El operador módulo permite volver al comienzo de la lista al superar
        // el último índice.
        // La búsqueda considera como máximo una vuelta completa.
        // Se omiten los jugadores eliminados y se notifica el cambio al
        // encontrar uno válido.
        // Si solo queda un jugador activo, la búsqueda puede volver a
        // seleccionarlo.
        // El índice se actualiza antes de notificar el nuevo titular del
        // turno.
        // Se recorre como máximo una vuelta completa usando aritmética modular.
        // Esto permite pasar del último jugador al primero y saltar a los eliminados.
        for (int i = 1; i <= players.size(); i++) {
            int nextIndex = (currentPlayerIndex + i) % players.size();

            if (!players.get(nextIndex).isEliminated()) {
                currentPlayerIndex = nextIndex;
                notifyTurnChanged();
                return;
            }
        }

        // Si no se encuentra ningún jugador elegible se desactivan los turnos
        // y se notifica el estado. getPlayers devuelve una vista no
        // modificable de la lista. getActivePlayerCount cuenta los
        // participantes no eliminados. getActivePlayers construye una lista
        // filtrada y la expone como no modificable.
        // Si la búsqueda completa no encuentra participantes disponibles, se detienen los turnos.
        // El método no declara un ganador: esa decisión pertenece a las reglas de partida.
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
