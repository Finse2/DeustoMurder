package game.ai.core;

import game.ai.model.*;
import game.ai.knowledge.BotKnowledge.RefutationObservation;
import java.util.*;

/**
 * Represents the bot controller.
 */
public final class BotController {
    /** Match ID stored as <code>UUID</code>. */
    private final UUID matchId;
    /** Bots stored as <code>Map&lt;Integer, ArtificialDetective&gt;</code>. */
    private final Map<Integer, ArtificialDetective> bots = new HashMap<>();
    // El controlador agrupa los detectives asociados a una sola partida.
    // El mapa de bots utiliza el identificador de jugador como clave.
    // El registro exige una partida coincidente y rechaza duplicados
    // mediante putIfAbsent.
    // El estado cerrado impide nuevos registros y consultas.
    // Las operaciones sincronizadas protegen conjuntamente los mapas y el
    // estado del controlador.
    // La consulta contains permite saber si un identificador tiene un bot
    // sin solicitar una decisión.
    // El controlador no almacena la solución ni calcula estrategias
    // directamente.
    // Se registran por separado las revisiones ya utilizadas para tomar una decisión
    // y las últimas revisiones observadas, para evitar acciones duplicadas o antiguas.
    /** Consumed revisions stored as <code>Map&lt;Integer, Long&gt;</code>. */
    private final Map<Integer, Long> consumedRevisions = new HashMap<>();
    /** Latest observed stored as <code>Map&lt;Integer, Long&gt;</code>. */
    private final Map<Integer, Long> latestObserved = new HashMap<>();
    /** Closed stored as <code>boolean</code>. */
    private boolean closed;

    /**
     * Creates a new <code>BotController</code>.
     * Updates <code>this.matchId</code>.
     *
     * @param matchId match ID (<code>UUID</code>)
     */
    public BotController(UUID matchId) { this.matchId = Objects.requireNonNull(matchId); }
    /**
     * Registers the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @param bot bot (<code>ArtificialDetective</code>)
     */
    public synchronized void register(ArtificialDetective bot) {
        requireOpen();
        Objects.requireNonNull(bot);
        if (!matchId.equals(bot.matchId()) || bots.putIfAbsent(bot.playerId(), bot) != null)
            throw new IllegalArgumentException("Invalid or duplicate bot");
    }
    /**
     * Returns the result of the decide operation.
     * Execution is synchronized on the method's monitor.
     *
     * @param state state (<code>BotSnapshot</code>)
     * @return the resulting <code>Optional&lt;BotDecision&gt;</code> value
     */
    public synchronized Optional<BotDecision> decide(BotSnapshot state) {
        requireOpen();
        if (!matchId.equals(state.matchId())) throw new IllegalArgumentException("Wrong match");
        ArtificialDetective bot = bots.get(state.playerId());
        // La decisión consulta primero si existe un bot registrado para ese
        // jugador.
        // Una revisión obsoleta no se procesa aunque el jugador siga
        // registrado.
        // Al actualizar latestObserved se conserva la referencia temporal
        // incluso cuando el turno no pertenece al detective.
        // La comprobación de activeTurn impide producir una acción fuera de
        // turno.
        // Una instantánea anterior a la última observada puede describir un estado que ya no existe.
        // Se descarta antes de pedir a la estrategia que calcule una acción.
        if (bot == null || state.revision() < latestObserved.getOrDefault(state.playerId(), -1L)) return Optional.empty();
        latestObserved.put(state.playerId(), state.revision());
        if (!state.activeTurn() || state.revision() <= consumedRevisions.getOrDefault(state.playerId(), -1L))
            return Optional.empty();
        var decision = bot.decide(state);
        // El mapa consumedRevisions sirve para que una acción ya emitida no
        // vuelva a solicitarse para la misma revisión.
        // Una revisión posterior permite una nueva decisión.
        // Al eliminar un jugador también se eliminan sus dos registros de
        // revisiones.
        // Al cerrar el controlador se limpian todos los mapas y se activa el
        // indicador de cierre.
        // Solo se consume una revisión cuando el bot ha producido una decisión.
        // Una respuesta vacía no impide volver a consultar el mismo estado.
        decision.ifPresent(d -> consumedRevisions.put(state.playerId(), d.revision()));
        return decision;
    }
    /** Publish an authoritative suggestion result, redacting private cards for each recipient. */
    public synchronized Set<Integer> publishEvidence(UUID sourceMatch, RefutationObservation result) {
        requireOpen();
        if (!matchId.equals(sourceMatch)) throw new IllegalArgumentException("Wrong match");
        Objects.requireNonNull(result);
        Set<Integer> updated = new LinkedHashSet<>();
        // Legacy bots without a roster still use the Phase 01 API, not ownership evidence.
        for (ArtificialDetective bot : bots.values()) {
            // El resultado de una sospecha se publica únicamente si pertenece a la
            // misma partida.
            // La observación se comprueba antes de recorrer los detectives.
            // Los modelos antiguos que no disponen de información de posesión no
            // participan en esta actualización.
            // El conjunto devuelto identifica qué detectives aceptaron la
            // evidencia y se entrega como copia inmutable.
            // Cada bot recibe la versión de la refutación que puede conocer como observador.
            // Esto evita compartir cartas privadas con jugadores que no deberían verlas.
            if (bot.ownership().isPresent() && bot.observeRefutation(result.forObserver(bot.playerId()))) {
                updated.add(bot.playerId());
            }
        }
        return Set.copyOf(updated);
    }
    /**
     * Removes the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>int</code>)
     */
    public synchronized void remove(int playerId) { bots.remove(playerId); consumedRevisions.remove(playerId); latestObserved.remove(playerId); }
    /**
     * Returns the result of the contains operation.
     * Delegates to <code>bots.containsKey</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @param playerId player ID (<code>int</code>)
     * @return the result of the check
     */
    public synchronized boolean contains(int playerId) { return bots.containsKey(playerId); }
    /**
     * Closes the resources managed by this object.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void close() { closed = true; bots.clear(); consumedRevisions.clear(); latestObserved.clear(); }
    /**
     * Performs the require open operation.
     */
    private void requireOpen() { if (closed) throw new IllegalStateException("Bot controller closed"); }
}
