package game.history;

import java.time.Instant;
import java.util.Objects;

/**
 * Represents the game event.
 */
public class GameEvent {

    // IMPLEMENTACIONES

    /*
    Añadir un eventID
    Registrar el número de turno (turnNumber)
    Guardar la habitación de origen y destino de un movimiento
    Añadir datos adicionales, como cartas reveladas o acusaciones
    Implementar métodos para generar un resumen legible del evento
    Validar que los datos obligatorios sean correctos
     */

    /**
     * Enumerates the supported type.
     */
    public enum Type {
        /** Enumeration value for game started. */
        GAME_STARTED,
        /** Enumeration value for player joined. */
        PLAYER_JOINED,
        /** Enumeration value for player left. */
        PLAYER_LEFT,
        /** Enumeration value for player moved. */
        PLAYER_MOVED,
        /** Enumeration value for turn started. */
        TURN_STARTED,
        /** Enumeration value for turn ended. */
        TURN_ENDED,
        /** Enumeration value for suggestion made. */
        SUGGESTION_MADE,
        /** Enumeration value for suggestion refuted. */
        SUGGESTION_REFUTED,
        /** Enumeration value for accusation made. */
        ACCUSATION_MADE,
        /** Enumeration value for accusation correct. */
        ACCUSATION_CORRECT,
        /** Enumeration value for accusation incorrect. */
        ACCUSATION_INCORRECT,
        /** Enumeration value for player disconnected. */
        PLAYER_DISCONNECTED,
        /** Enumeration value for game finished. */
        GAME_FINISHED,
        /** Enumeration value for custom. */
        CUSTOM
    }

    /** Timestamp stored as <code>Instant</code>. */
    private final Instant timestamp;
    /** Type stored as <code>Type</code>. */
    private final Type type;
    /** Player ID stored as <code>Integer</code>. */
    private final Integer playerId;
    /** Player name stored as <code>String</code>. */
    private final String playerName;
    /** Description stored as <code>String</code>. */
    private final String description;

    /**
     * Creates a new <code>GameEvent</code>.
     *
     * @param type type (<code>Type</code>)
     * @param playerId player ID (<code>Integer</code>)
     * @param playerName player name (<code>String</code>)
     * @param description description (<code>String</code>)
     */
    public GameEvent (Type type, Integer playerId, String playerName, String description) {
        this(Instant.now(), type, playerId, playerName, description);
    }

    // Constructor adicional para conservar la fecha original de eventos importados.
    /**
     * Creates a new <code>GameEvent</code>.
     *
     * @param timestamp timestamp (<code>Instant</code>)
     * @param type type (<code>Type</code>)
     * @param playerId player ID (<code>Integer</code>)
     * @param playerName player name (<code>String</code>)
     * @param description description (<code>String</code>)
     */
    public GameEvent (Instant timestamp, Type type, Integer playerId, String playerName, String description) {
        this.timestamp = Objects.requireNonNull(timestamp, "timestamp");
        this.type = Objects.requireNonNull(type, "type");
        this.playerId = playerId;
        this.playerName = playerName == null ? "" : playerName;
        this.description = description == null ? "" : description;
    }

    /**
     * Returns the timestamp.
     * Reads <code>timestamp</code>.
     *
     * @return the timestamp
     */
    public Instant getTimestamp() {
        return timestamp;
    }

    /**
     * Returns the type.
     * Reads <code>type</code>.
     *
     * @return the type
     */
    public Type getType() {
        return type;
    }

    /**
     * Returns the player ID.
     * Reads <code>playerId</code>.
     *
     * @return the player ID
     */
    public Integer getPlayerId () {
        return playerId;
    }

    /**
     * Returns the player name.
     * Reads <code>playerName</code>.
     *
     * @return the player name
     */
    public String getPlayerName() {
        return playerName;
    }

    /**
     * Returns the description.
     * Reads <code>description</code>.
     *
     * @return the description
     */
    public String getDescription() {
        return description;
    }

    /**
     * Returns a string representation of this object.
     *
     * @return string representation of this object
     */
    @Override

    public String toString () {
        String player = playerId == null
                ? "System"
                : playerName + " (#" + playerId + ")";

        return "[" + timestamp + "] "
                + type + " | "
                + player + " | "
                + description;
    }
}
