package game.ai.model;

import java.util.Objects;

// El record contiene tres componentes: el tipo de acción, la opción de
// movimiento y la teoría.
// El tipo es obligatorio en todas las instancias.
// Los seis valores del enum representan tirar dados, desplazarse, usar
// un pasadizo, sospechar, acusar y terminar el turno.
// Cada valor indica una intención, no una confirmación de ejecución.
// La revisión y el identificador de jugador se conservan en la
// decisión que contiene esta acción, no aquí.
// La clase no consulta el tablero ni determina si un destino es
// alcanzable.
// Esa validación se efectúa posteriormente mediante BotSnapshot y el
// motor de partida.
// Un movimiento incluye una MoveOption con su destino y distancia.
// Una sospecha y una acusación contienen una Theory con las cartas
// escogidas.
// Las acciones de dados, pasadizo y fin de turno no requieren ninguno
// de esos dos datos.
// Encapsula la intención de un detective artificial y los datos necesarios para ejecutarla.
// No ejecuta el movimiento ni cambia por sí misma el estado de la partida.
/**
 * Represents the data record for bot action.
 * @param type type (<code>Type</code>)
 * @param move move (<code>MoveOption</code>)
 * @param theory theory (<code>Theory</code>)
 */
public record BotAction(Type type, MoveOption move, Theory theory) {
    /**
     * Enumerates the supported type.
     */
    public enum Type { /** Enumeration value for roll dice. */ ROLL_DICE, /** Enumeration value for move. */ MOVE, /** Enumeration value for use secret passage. */ USE_SECRET_PASSAGE, /** Enumeration value for suggest. */ SUGGEST, /** Enumeration value for accuse. */ ACCUSE, /** Enumeration value for end turn. */ END_TURN }
    /**
     * Creates a new <code>BotAction</code>.
     *
     * @param type type (<code>Type</code>)
     * @param move move (<code>MoveOption</code>)
     * @param theory theory (<code>Theory</code>)
     */
    public BotAction {
        // El constructor compacto se ejecuta también al utilizar los métodos
        // de fábrica.
        // La primera comparación comprueba que la presencia de move coincida
        // exactamente con el tipo MOVE.
        // La segunda aplica la misma regla al campo theory para SUGGEST y
        // ACCUSE.
        // Si falta un dato obligatorio o aparece uno que no corresponde al
        // tipo, se lanza IllegalArgumentException. roll, passage y end crean
        // acciones sin carga adicional. move exige explícitamente una opción
        // no nula. suggest y accuse exigen una teoría no nula y seleccionan su
        // tipo correspondiente.
        // Estos métodos permiten construir las combinaciones admitidas sin
        // pasar manualmente valores nulos.
        // Como record, la clase proporciona accesores y comparación por
        // componentes.
        // La estructura del mensaje queda separada de las reglas que autorizan
        // su ejecución en un turno concreto.
        // La comprobación de presencia se expresa mediante desigualdad de
        // booleanos.
        // Se rechazan tanto los datos sobrantes como los datos ausentes.
        // Solo MOVE admite una opción de movimiento y solo SUGGEST o ACCUSE admiten una teoría.
        // Las comprobaciones mantienen coherente el contenido de cada tipo de acción.
        Objects.requireNonNull(type);
        if ((type == Type.MOVE) != (move != null)) throw new IllegalArgumentException("Move payload mismatch");
        if ((type == Type.SUGGEST || type == Type.ACCUSE) != (theory != null))
            throw new IllegalArgumentException("Theory payload mismatch");
    }
    /**
     * Rolls the value or state handled by this method.
     *
     * @return the resulting <code>BotAction</code> value
     */
    public static BotAction roll() { return new BotAction(Type.ROLL_DICE, null, null); }
    /**
     * Moves the value or state handled by this method.
     *
     * @param option option (<code>MoveOption</code>)
     * @return the resulting <code>BotAction</code> value
     */
    public static BotAction move(MoveOption option) { return new BotAction(Type.MOVE, Objects.requireNonNull(option), null); }
    /**
     * Returns the result of the passage operation.
     *
     * @return the resulting <code>BotAction</code> value
     */
    public static BotAction passage() { return new BotAction(Type.USE_SECRET_PASSAGE, null, null); }
    /**
     * Returns the result of the suggest operation.
     *
     * @param theory theory (<code>Theory</code>)
     * @return the resulting <code>BotAction</code> value
     */
    public static BotAction suggest(Theory theory) { return new BotAction(Type.SUGGEST, null, Objects.requireNonNull(theory)); }
    /**
     * Returns the result of the accuse operation.
     *
     * @param theory theory (<code>Theory</code>)
     * @return the resulting <code>BotAction</code> value
     */
    public static BotAction accuse(Theory theory) { return new BotAction(Type.ACCUSE, null, Objects.requireNonNull(theory)); }
    /**
     * Returns the result of the end operation.
     *
     * @return the resulting <code>BotAction</code> value
     */
    public static BotAction end() { return new BotAction(Type.END_TURN, null, null); }
}
