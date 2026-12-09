package game.ai.strategy;

import game.ai.core.BotDecision;
import game.ai.knowledge.BotKnowledge;
import game.ai.model.*;
import java.util.Optional;
import java.util.List;
import java.util.random.RandomGenerator;

// Esta implementación recibe una instantánea del turno, una vista del
// conocimiento y un generador aleatorio proporcionado por el llamador.
// No mantiene un estado de turno propio ni modifica directamente el
// tablero.
// Cada respuesta contiene como máximo una intención de actuación.
// Si el turno está inactivo se devuelve Optional.empty.
// Los argumentos de la decisión permiten vincular la acción con la
// revisión de la que procede.
// El texto de motivo describe qué alternativa de la estrategia se ha
// elegido.
// Estrategia de dificultad inicial que combina prioridades de turno con elecciones aleatorias.
// Su objetivo es producir acciones válidas sin depender siempre de la deducción avanzada.
/**
 * Represents the rookie strategy.
 * Implements <code>BotStrategy</code>.
 */
public final class RookieStrategy implements BotStrategy {
    /**
     * Returns the result of the decide operation.
     *
     * @param s s (<code>BotSnapshot</code>)
     * @param k k (<code>BotKnowledge.View</code>)
     * @param r r (<code>RandomGenerator</code>)
     * @return the resulting <code>Optional&lt;BotDecision&gt;</code> value
     */
    @Override public Optional<BotDecision> decide(BotSnapshot s, BotKnowledge.View k, RandomGenerator r) {
        if (!s.activeTurn()) return Optional.empty();
        // Cuando no hay adversarios elegibles para responder a una sospecha,
        // se delega en DetectiveStrategy.
        // Si se permite sospechar, se solicita una teoría a StrategySupport
        // con el modo inteligente desactivado.
        // La teoría puede no estar disponible cuando la sala no está
        // representada en el catálogo.
        // Se intenta usar un pasadizo si existe un destino y no se puede
        // tirar, o si la elección aleatoria lo favorece.
        // Si no se selecciona el pasadizo y todavía se permite tirar, se
        // devuelve una acción de dados.
        // El orden de estas comprobaciones determina la prioridad entre
        // acciones permitidas.
        // La comprobación de refutationOrder distingue un orden ausente de un
        // orden presente sin participantes.
        // La delegación se produce únicamente en el segundo caso.
        // La acusación obligatoria tiene prioridad sobre cualquier otra acción disponible.
        // No se intenta tirar los dados ni continuar explorando si el estado exige acusar.
        if (s.mustAccuse()) return result(s, BotAction.accuse(StrategySupport.accusation(k, r)), "Mandatory accusation");
        if (s.refutationOrder().map(List::isEmpty).orElse(false)) return new DetectiveStrategy().decide(s, k, r);
        if (s.canSuggest()) {
            var theory = StrategySupport.suggestion(s, k, r, false);
            if (theory.isPresent()) return result(s, BotAction.suggest(theory.get()), "Random legal suggestion");
        }
        if (s.passageDestination() != null && (!s.canRoll() || r.nextBoolean())) return result(s, BotAction.passage(), "Secret passage");
        if (s.canRoll()) return result(s, BotAction.roll(), "Roll available");
        // La lista de movimientos seguros puede estar vacía incluso cuando hay
        // destinos legales, porque se evita una acusación prematura.
        // Entre las opciones restantes se selecciona una con el generador
        // recibido.
        // Cuando no hay opciones de desplazamiento, la estrategia comprueba si
        // se permite acabar el turno.
        // Si ninguna alternativa resulta aplicable, devuelve una ausencia de
        // decisión.
        // El método result construye la decisión mediante el contrato
        // compartido por BotStrategy.
        // La elección aleatoria de movimiento se limita a las opciones filtradas por la estrategia común.
        // Si no existe un movimiento adecuado, se intenta finalizar el turno cuando está permitido.
        var moves = StrategySupport.safeMoves(s, k);
        if (!moves.isEmpty()) return result(s, BotAction.move(StrategySupport.pick(moves, r)), "Random legal move");
        if (s.canEnd()) return result(s, BotAction.end(), "End turn safely");
        return Optional.empty();
    }
    /**
     * Returns the result of the result operation.
     * Delegates to <code>Optional.of</code>.
     *
     * @param s s (<code>BotSnapshot</code>)
     * @param action action (<code>BotAction</code>)
     * @param reason reason (<code>String</code>)
     * @return the resulting <code>Optional&lt;BotDecision&gt;</code> value
     */
    private Optional<BotDecision> result(BotSnapshot s, BotAction action, String reason) {
        return Optional.of(BotStrategy.decision(s, action, reason));
    }
}
