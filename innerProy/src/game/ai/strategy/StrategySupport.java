package game.ai.strategy;

import game.ai.knowledge.BotKnowledge;
import game.ai.model.*;
import java.util.*;
import java.util.random.RandomGenerator;

/**
 * Represents the strategy support.
 */
final class StrategySupport {
    /**
     * Creates a new <code>StrategySupport</code>.
     */
    private StrategySupport() {}
    /**
     * Returns the result of the pick operation.
     * Delegates to <code>values.get</code>.
     *
     * @param <T> type parameter used by this method
     * @param values values (<code>List&lt;T&gt;</code>)
     * @param random random (<code>RandomGenerator</code>)
     * @return the resulting <code>T</code> value
     */
    static <T> T pick(List<T> values, RandomGenerator random) { return values.get(random.nextInt(values.size())); }
    // La utilidad tiene constructor privado porque sus operaciones no
    // necesitan una instancia.
    // La función pick requiere una lista no vacía y utiliza un índice
    // aleatorio dentro de sus límites.
    // Para formular una acusación se consulta primero la teoría cierta; si
    // falta, se escoge una carta de cada categoría mediante candidate.
    // Primero se consideran las cartas que siguen siendo candidatas según el conocimiento disponible.
    // Si no hay candidatas, se recurre al catálogo de la categoría como alternativa.
    /**
     * Returns the result of the candidate operation.
     *
     * @param knowledge knowledge (<code>BotKnowledge.View</code>)
     * @param kind kind (<code>CardKind</code>)
     * @param random random (<code>RandomGenerator</code>)
     * @return the resulting <code>CardRef</code> value
     */
    static CardRef candidate(BotKnowledge.View knowledge, CardKind kind, RandomGenerator random) {
        List<CardRef> candidates = knowledge.candidates(kind);
        return pick(candidates.isEmpty() ? knowledge.catalogue().cards(kind) : candidates, random);
    }
    /**
     * Returns the result of the accusation operation.
     *
     * @param knowledge knowledge (<code>BotKnowledge.View</code>)
     * @param random random (<code>RandomGenerator</code>)
     * @return the resulting <code>Theory</code> value
     */
    static Theory accusation(BotKnowledge.View knowledge, RandomGenerator random) {
        return knowledge.certainTheory().orElseGet(() -> new Theory(candidate(knowledge, CardKind.ACTOR, random),
                candidate(knowledge, CardKind.WEAPON, random), candidate(knowledge, CardKind.ROOM, random)));
    }
    // Las opciones marcadas como sala de acusación se distinguen del resto
    // mediante MoveOption.
    // Incluso con teoría cierta, puede no existir un movimiento inmediato
    // hacia esa sala.
    // En ese caso se mantienen los movimientos que no llevan a ella.
    // La lista se obtiene filtrando la instantánea, sin crear destinos
    // nuevos.
    // Entrar en la sala de acusación es una decisión especial, porque obliga a formular una teoría final.
    // Se prioriza ese destino con una teoría cierta y se excluye cuando no se dispone de ella.
    /**
     * Returns the result of the safe moves operation.
     *
     * @param state state (<code>BotSnapshot</code>)
     * @param knowledge knowledge (<code>BotKnowledge.View</code>)
     * @return the resulting <code>List&lt;MoveOption&gt;</code> value
     */
    static List<MoveOption> safeMoves(BotSnapshot state, BotKnowledge.View knowledge) {
        if (knowledge.certainTheory().isPresent()) {
            List<MoveOption> accusations = state.moves().stream().filter(MoveOption::accusationRoom).toList();
            if (!accusations.isEmpty()) return accusations;
        }
        return state.moves().stream().filter(m -> !m.accusationRoom()).toList();
    }
    /**
     * Returns the result of the suggestion operation.
     *
     * @param state state (<code>BotSnapshot</code>)
     * @param knowledge knowledge (<code>BotKnowledge.View</code>)
     * @param random random (<code>RandomGenerator</code>)
     * @param smart smart (<code>boolean</code>)
     * @return the resulting <code>Optional&lt;Theory&gt;</code> value
     */
    static Optional<Theory> suggestion(BotSnapshot state, BotKnowledge.View knowledge, RandomGenerator random, boolean smart) {
        // La selección simple combina un actor y un arma del catálogo con la
        // sala actual.
        // En modo inteligente se recorren todas las combinaciones de actores y
        // armas, manteniendo fija la sala.
        // El cálculo no necesita inspeccionar las cartas secretas de otros
        // jugadores.
        // La sala de una sospecha debe coincidir con la sala ocupada por el detective.
        // Si no existe en el catálogo, no se puede construir una teoría válida para ese lugar.
        var room = knowledge.catalogue().room(state.currentRoom());
        if (room.isEmpty()) return Optional.empty();
        if (!smart) return Optional.of(new Theory(pick(knowledge.catalogue().cards(CardKind.ACTOR), random),
                pick(knowledge.catalogue().cards(CardKind.WEAPON), random), room.get()));
        List<Theory> best = new ArrayList<>();
        int bestScore = Integer.MIN_VALUE;
        for (CardRef actor : knowledge.catalogue().cards(CardKind.ACTOR)) {
            for (CardRef weapon : knowledge.catalogue().cards(CardKind.WEAPON)) {
                Theory theory = new Theory(actor, weapon, room.get());
                // Cada actor o arma todavía no excluidos aporta tres puntos.
                // El número de intentos anteriores se limita a tres antes de
                // multiplicar la penalización por ocho.
                // Al encontrar una puntuación superior se descarta la lista de mejores
                // opciones anterior.
                // El contador de intentos se obtiene para cada teoría completa, no
                // únicamente para la carta de actor o arma.
                // La puntuación favorece las cartas que todavía no se han descartado.
                // También penaliza las teorías repetidas para diversificar las investigaciones.
                int score = (knowledge.excluded().contains(actor) ? 0 : 3) + (knowledge.excluded().contains(weapon) ? 0 : 3)
                        - 8 * Math.min(3, knowledge.attempts(theory));
                if (score > bestScore) { best.clear(); bestScore = score; }
                if (score == bestScore) best.add(theory);
            }
        }
        // Las combinaciones con puntuación igual al máximo se añaden a la
        // lista.
        // La elección final es uniforme entre esos candidatos mediante pick.
        // De este modo la heurística mantiene prioridades sin fijar una única
        // respuesta determinista para cada empate.
        // Se conservan todas las teorías empatadas con la mejor puntuación.
        // La selección aleatoria evita que los empates se resuelvan siempre por el orden del catálogo.
        return Optional.of(pick(best, random));
    }
}
