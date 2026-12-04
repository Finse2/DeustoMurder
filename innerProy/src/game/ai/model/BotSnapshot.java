package game.ai.model;

import java.util.*;
import game.ai.pathfinding.PathPlanner.Routes;

// La revisión identifica la versión del estado de partida y no puede
// ser negativa.
// Los movimientos restantes tampoco pueden ser negativos.
// Las sobrecargas del constructor permiten omitir rutas o el orden de
// refutación cuando esa información no está disponible.
// Routes.EMPTY representa la ausencia de rutas adicionales.
// Instantánea de las posibilidades de actuación de un bot en una revisión concreta.
// Describe las acciones que el motor permite, en lugar de delegar las reglas de la partida en la estrategia.
public record BotSnapshot(UUID matchId, int playerId, long revision, boolean activeTurn,
                          String currentRoom, int remainingMoves, boolean canRoll,
                          boolean canSuggest, boolean mustAccuse, boolean canEnd,
                          String passageDestination, List<MoveOption> moves, Routes routes, Optional<List<Integer>> refutationOrder) {
    public BotSnapshot(UUID matchId, int playerId, long revision, boolean activeTurn,
                       String currentRoom, int remainingMoves, boolean canRoll, boolean canSuggest,
                       boolean mustAccuse, boolean canEnd, String passageDestination, List<MoveOption> moves, Routes routes) {
        this(matchId, playerId, revision, activeTurn, currentRoom, remainingMoves, canRoll, canSuggest,
                mustAccuse, canEnd, passageDestination, moves, routes, Optional.empty());
    }
    public BotSnapshot(UUID matchId, int playerId, long revision, boolean activeTurn,
                       String currentRoom, int remainingMoves, boolean canRoll, boolean canSuggest,
                       boolean mustAccuse, boolean canEnd, String passageDestination, List<MoveOption> moves) {
        this(matchId, playerId, revision, activeTurn, currentRoom, remainingMoves, canRoll, canSuggest,
                mustAccuse, canEnd, passageDestination, moves, Routes.EMPTY);
    }
    public BotSnapshot {
        Objects.requireNonNull(matchId);
        if (revision < 0 || remainingMoves < 0) throw new IllegalArgumentException("Invalid state");
        // La lista de movimientos legales se conserva independientemente de
        // las colecciones originales.
        // Las rutas aportadas deben corresponder a movimientos incluidos en
        // esa lista.
        // También se comprueba que ninguna opción tenga una distancia superior
        // a los movimientos restantes.
        // Se realizan copias defensivas de las colecciones para impedir que el llamador
        // modifique posteriormente las opciones que recibió la estrategia.
        moves = List.copyOf(moves);
        Objects.requireNonNull(routes);
        refutationOrder = Objects.requireNonNull(refutationOrder).map(List::copyOf);
        // El orden de respuesta se representa con identificadores de jugadores
        // y se copia antes de conservarlo.
        // El método withRefutationOrder genera una nueva instantánea con los
        // mismos datos del turno y la nueva lista, en lugar de modificar la
        // instancia existente.
        // La lista de refutación no puede incluir al propio detective ni repetir adversarios.
        // Una lista ausente y una lista presente pero vacía representan situaciones diferentes.
        if (refutationOrder.isPresent()) {
            var order = refutationOrder.get();
            if (order.contains(playerId) || new HashSet<>(order).size() != order.size())
                throw new IllegalArgumentException("Invalid eligible refutation order");
        }
        if (!moves.containsAll(routes.moves().keySet())) throw new IllegalArgumentException("Routes contain illegal moves");
        if (moves.stream().anyMatch(m -> m.distance() > remainingMoves))
            throw new IllegalArgumentException("Move exceeds remaining dice");
        if (canSuggest && (currentRoom == null || currentRoom.isBlank()))
            throw new IllegalArgumentException("Suggestion needs a room");
        // Una sospecha disponible requiere un nombre de sala no vacío.
        // La posibilidad de tirar dados no puede coexistir con sospechas, fin
        // de turno ni movimientos ya ofrecidos.
        // En un turno inactivo no se admiten permisos de actuación ni destinos
        // de pasadizo.
        // La acusación obligatoria es incompatible con las demás acciones de turno.
        // Esta comprobación impide construir una instantánea con permisos contradictorios.
        if (mustAccuse && (currentRoom == null || currentRoom.isBlank() || canRoll || canSuggest || canEnd || passageDestination != null || !moves.isEmpty()))
            throw new IllegalArgumentException("Accusation must be exclusive");
        if (canRoll && (canSuggest || canEnd || !moves.isEmpty()))
            throw new IllegalArgumentException("Cannot roll after movement");
        if (!activeTurn && (canRoll || canSuggest || mustAccuse || canEnd || passageDestination != null || !moves.isEmpty()))
            throw new IllegalArgumentException("Inactive bot cannot act");
    }
    /** The authoritative match supplies only eligible opponents, in response order. An empty list means no eligible opponents. */
    public BotSnapshot withRefutationOrder(List<Integer> order) {
        return new BotSnapshot(matchId, playerId, revision, activeTurn, currentRoom, remainingMoves, canRoll,
                canSuggest, mustAccuse, canEnd, passageDestination, moves, routes, Optional.of(List.copyOf(order)));
    }
    // La validación distingue los tipos de BotAction mediante un switch.
    // Un movimiento debe estar entre las opciones de la instantánea.
    // Usar un pasadizo requiere un destino presente.
    // La acusación exige el permiso obligatorio y una teoría del catálogo.
    // Finalizar requiere canEnd.
    // Una acción nula o un turno inactivo se rechazan antes del switch.
    // La comprobación de la sala actual utiliza una comparación de nombres
    // que ignora las mayúsculas y minúsculas.
    // Comprueba una propuesta de la estrategia contra los permisos de esta revisión.
    // Las teorías deben pertenecer al catálogo y las sospechas deben respetar la sala actual.
    public boolean allows(BotAction action, CardCatalogue catalogue) {
        if (!activeTurn || action == null) return false;
        return switch (action.type()) {
            case ROLL_DICE -> canRoll;
            case MOVE -> moves.contains(action.move());
            case USE_SECRET_PASSAGE -> passageDestination != null;
            case SUGGEST -> canSuggest && catalogue.contains(action.theory()) &&
                    action.theory().room().name().equalsIgnoreCase(currentRoom);
            case ACCUSE -> mustAccuse && catalogue.contains(action.theory());
            case END_TURN -> canEnd;
        };
    }
}
