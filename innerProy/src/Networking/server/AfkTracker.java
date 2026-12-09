package Networking.server;

import java.util.HashMap;
import java.util.Map;

/** Server-side AFK counter. All calls are made under GameServer's match lock. */
public final class AfkTracker {
    /** Limit stored as <code>int</code>. */
    private final int limit;
    /** Consecutive missed turns stored as <code>Map&lt;Integer, Integer&gt;</code>. */
    private final Map<Integer, Integer> consecutiveMissedTurns = new HashMap<>();
    /** Current player stored as <code>int</code>. */
    private int currentPlayer = -1;
    /** Active stored as <code>boolean</code>. */
    private boolean active;

    /**
     * Creates a new <code>AfkTracker</code>.
     *
     * @param limit limit (<code>int</code>)
     */
    public AfkTracker(int limit) {
        if (limit < 1) throw new IllegalArgumentException("AFK limit must be positive");
        this.limit = limit;
    }

    /**
     * Performs the begin turn operation.
     *
     * @param playerId player ID (<code>int</code>)
     */
    public void beginTurn(int playerId) {
        // La instancia conserva el máximo de turnos consecutivos sin actividad
        // por jugador.
        // El límite se recibe en el constructor y debe ser positivo.
        // El mapa solo necesita almacenar los jugadores con faltas acumuladas.
        // El identificador -1 representa que no hay un jugador de turno
        // registrado.
        // Al comenzar un turno se asigna su identificador y se reinicia el
        // indicador de actividad, pero no se borra todavía el historial de
        // faltas.
        // La documentación de la clase indica que el bloqueo de la partida de
        // GameServer protege las llamadas.
        // Al comenzar un turno se registra quién puede generar actividad válida.
        // El contador acumulado de turnos perdidos se conserva hasta que ese jugador actúe.
        currentPlayer = playerId;
        active = false;
    }

    /**
     * Records the activity.
     *
     * @param playerId player ID (<code>int</code>)
     */
    public void recordActivity(int playerId) {
        // La actividad recibida para un jugador diferente del actual se
        // ignora.
        // Una acción reconocida del jugador en turno marca el turno como
        // activo y elimina su contador de faltas consecutivas.
        // De este modo la actividad interrumpe la sucesión de turnos perdidos.
        // finishTimedOutTurn también comprueba el identificador actual antes
        // de evaluar el turno.
        // Invalida ese identificador para impedir que el mismo vencimiento se
        // contabilice dos veces.
        // Si hubo actividad, el vencimiento no incrementa el contador.
        // La actividad de otro jugador no afecta al seguimiento del turno actual.
        // Una acción del jugador activo rompe su racha consecutiva de inactividad.
        if (playerId != currentPlayer) return;
        active = true;
        consecutiveMissedTurns.remove(playerId);
    }

    /**
     * Finishes the timed out turn.
     *
     * @param playerId player ID (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    public int finishTimedOutTurn(int playerId) {
        if (playerId != currentPlayer) return 0;
        currentPlayer = -1; // count at most once per turn
        if (active) return 0;
        // Cuando no hubo actividad, se recupera el contador anterior con cero
        // como valor predeterminado.
        // Se suma una falta y se limita el resultado al máximo configurado
        // mediante Math.min.
        // El nuevo valor se guarda y se devuelve al servidor para que pueda
        // decidir qué hacer. removePlayer borra las faltas del jugador que
        // abandona y lo desvincula si era el actual. reset limpia el mapa, el
        // identificador y el indicador de actividad para una nueva partida.
        // El seguimiento no realiza por sí mismo una expulsión.
        // El contador devuelto no supera el límite aunque se encadenen más
        // vencimientos.
        // El mapa no contiene los contadores de quienes han recuperado
        // actividad.
        // Un jugador que no corresponde al turno actual recibe cero al
        // intentar registrar un vencimiento.
        // Solo se incrementa el contador cuando vence un turno sin actividad registrada.
        // El límite superior impide que el valor siga creciendo después de alcanzar el umbral.
        int missed = Math.min(limit, consecutiveMissedTurns.getOrDefault(playerId, 0) + 1);
        consecutiveMissedTurns.put(playerId, missed);
        return missed;
    }

    /**
     * Removes the player.
     *
     * @param playerId player ID (<code>int</code>)
     */
    void removePlayer(int playerId) {
        consecutiveMissedTurns.remove(playerId);
        if (currentPlayer == playerId) currentPlayer = -1;
    }

    /**
     * Resets the value or state handled by this method.
     */
    public void reset() {
        consecutiveMissedTurns.clear();
        currentPlayer = -1;
        active = false;
    }
}
