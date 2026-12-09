package game.core;

import model.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents the game state.
 */
public class GameState {

    // IMPLEMENTACIONES

    /*
    Guardar si la partida está preparada, iniciada, finalizada o en otro estado definido por las reglas
    Guardar el jugador que tiene el turno actual
    Guardar la solución correcta
    Mantener el estado de los jugadores, incluyendo eliminaciones o participación
    Registrar si la partida ha terminado
    Guardar el ganador, si existe
    Permitir consultar el estado de la partida
    Actualizar el estado de cuando empieza o termina una partida
    Evitar transiciones inválidas, como iniciar una partida ya finalizada sin reiniciarla por ejemplo
    Permitir restablecer el estado para una nueva partida
     */

    /*
    No debería implementar: creación de las habitaciones, personajes y armas, barajado o reparto de cartas, la lógica
    de validación de acusaciones, la ejecución completa de los turnos o el registro de acontecimiento (GameHistory)
     */

    /**
     * Enumerates the supported status.
     */
    public enum Status {
            /** Enumeration value for ready. */
            READY, /** Enumeration value for running. */ RUNNING, /** Enumeration value for finished. */ FINISHED
}

    /** Players stored as <code>List&lt;Player&gt;</code>. */
    private final List<Player> players;
    /** Status stored as <code>Status</code>. */
    private Status status;
    /** Winner stored as <code>Player</code>. */
    private Player winner;

    /**
     * Creates a new <code>GameState</code>.
     *
     * @param players players (<code>List&lt;Player&gt;</code>)
     */
    public GameState (List <Player> players) {
        if (players == null || players.isEmpty()) {
            throw new IllegalArgumentException("Players cannot be null");
        }

        this.players = new ArrayList<>(players);
        this.status = Status.READY;
        this.winner = null;
    }

    // INICIAR LA PARTIDA

    /**
     * Starts the value or state handled by this method.
     */
    public void start () {
        if (players.isEmpty()) {
            throw new IllegalStateException("There are no players");
        }

        status = Status.RUNNING;
    }

    // FINALIZAR LA PARTIDA

    /**
     * Finishes the value or state handled by this method.
     */
    public void finish() {
        if (status == Status.FINISHED) {
            return;
        }

        status = Status.FINISHED;
    }

    // REGISTRAR GANADOR

    /**
     * Sets the winner.
     *
     * @param winner winner (<code>Player</code>)
     */
    public void setWinner (Player winner) {
        if (status != Status.RUNNING) {
            throw new IllegalStateException("The game is not running");
        }

        if (winner != null && !players.contains(winner)) {
            throw new IllegalArgumentException("Winner must belong to the game");
        }

        this.winner = winner;

        finish();
    }

    // CONSULTAR ESTADO

    /**
     * Returns the status.
     * Reads <code>status</code>.
     *
     * @return the status
     */
    public Status getStatus() {
        return status;
    }

    /**
     * Reports whether started applies.
     *
     * @return whether started applies
     */
    public boolean isStarted() {
        return status == Status.RUNNING;
    }

    /**
     * Reports whether finished applies.
     *
     * @return whether finished applies
     */
    public boolean isFinished() {
        return status == Status.FINISHED;
    }

    /**
     * Checks whether this object can continue.
     *
     * @return whether the requested continue operation is possible
     */
    public boolean canContinue() {
        return status == Status.RUNNING;
    }

    /**
     * Returns the winner.
     * Reads <code>winner</code>.
     *
     * @return the winner
     */
    public Player getWinner() {
        return winner;
    }

    /**
     * Returns the players.
     *
     * @return the players
     */
    public List<Player> getPlayers() {
        return new ArrayList<>(players);
    }

}
