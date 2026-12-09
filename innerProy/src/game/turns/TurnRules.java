
package game.turns;

import game.core.GameSetup;

/**
 * Represents the turn rules.
 */
public final class TurnRules {

    /** Initial room stored as <code>String</code>. */
    private String initialRoom;
    /** Current room stored as <code>String</code>. */
    private String currentRoom;

    /** Dice rolled stored as <code>boolean</code>. */
    private boolean diceRolled;
    /** Movement completed stored as <code>boolean</code>. */
    private boolean movementCompleted;
    /** Entered room stored as <code>boolean</code>. */
    private boolean enteredRoom;
    /** Suggestion made stored as <code>boolean</code>. */
    private boolean suggestionMade;
    /** Secret passage used stored as <code>boolean</code>. */
    private boolean secretPassageUsed;

    /**
     * Performs the begin turn operation.
     *
     * @param roomName room name (<code>String</code>)
     */
    public void beginTurn(String roomName) {
        // Se conserva la sala inicial además de la sala actual para distinguir
        // una permanencia de una entrada nueva.
        // Al iniciar turno se reinician los indicadores de dados, movimiento,
        // entrada, sospecha y pasadizo.
        // Registrar una tirada requiere que canRollDice la permita; después no
        // se permite repetirla durante ese turno.
        // Se conserva la sala inicial para distinguir permanecer en ella de volver a entrar durante el turno.
        // Los indicadores de acciones se reinician para no arrastrar permisos del turno anterior.
        initialRoom = roomName;
        currentRoom = roomName;

        diceRolled = false;
        movementCompleted = false;
        enteredRoom = false;
        suggestionMade = false;
        secretPassageUsed = false;
    }

    /**
     * Registers the administrative teleport.
     *
     * @param destinationRoom destination room (<code>String</code>)
     */
    public void registerAdministrativeTeleport(String destinationRoom) {
        currentRoom = destinationRoom;
        enteredRoom = destinationRoom != null;
        movementCompleted = true;
        diceRolled = true;
    }

    /**
     * Checks whether this object can roll dice.
     *
     * @return whether the requested roll dice operation is possible
     */
    public boolean canRollDice() {
        return !diceRolled
                && !secretPassageUsed
                && !movementCompleted
                && !requiresAccusation();
    }

    /**
     * Registers the dice roll.
     *
     * @return the result of the check
     */
    public boolean registerDiceRoll() {
        if (!canRollDice()) {
            return false;
        }

        diceRolled = true;
        return true;
    }

    /**
     * Checks whether this object can move.
     *
     * @return whether the requested move operation is possible
     */
    public boolean canMove() {
        return diceRolled
                && !secretPassageUsed
                && !movementCompleted
                && !requiresAccusation();
    }

    /**
     * Registers the movement.
     *
     * @param destinationRoom destination room (<code>String</code>)
     * @param leftInitialRoom left initial room (<code>boolean</code>)
     * @return the result of the check
     */
    public boolean registerMovement(
            String destinationRoom,
            boolean leftInitialRoom
    ) {
        if (!canMove()) {
            return false;
        }

        currentRoom = destinationRoom;
        movementCompleted = true;

        // Registrar un movimiento requiere una tirada y que todavía no se haya
        // completado otro desplazamiento.
        // Si el destino es un pasillo no se registra una entrada en sala.
        // Volver a la sala inicial puede contar como entrada si el jugador
        // llegó a salir de ella.
        // Llegar a una sala distinta habilita la entrada; volver a la inicial solo cuenta si se ha salido de ella.
        // Terminar el desplazamiento en un pasillo no se considera una entrada en sala.
        enteredRoom = destinationRoom != null
                && (initialRoom == null
                || !initialRoom.equalsIgnoreCase(destinationRoom)
                || leftInitialRoom);

        return true;
    }

    // El destino de pasadizo se consulta a partir de la sala inicial
    // mediante GameSetup.
    // Se descarta si ya se tiraron los dados, se completó el movimiento o
    // se utilizó un pasadizo.
    // La obligación de acusar también impide tomarlo.
    // El pasadizo debe utilizarse desde la sala inicial y antes de tirar los dados o moverse.
    // El destino permitido se consulta en la configuración central del juego.
    /**
     * Returns the secret passage destination.
     *
     * @return the secret passage destination
     */
    public String getSecretPassageDestination() {
        if (initialRoom == null
                || diceRolled
                || movementCompleted
                || secretPassageUsed
                || requiresAccusation()) {
            return null;
        }

        return GameSetup.getSecretPassageDestination(initialRoom);
    }

    /**
     * Checks whether this object can use secret passage.
     *
     * @return whether the requested use secret passage operation is possible
     */
    public boolean canUseSecretPassage() {
        return getSecretPassageDestination() != null;
    }

    /**
     * Registers the secret passage.
     *
     * @param destinationRoom destination room (<code>String</code>)
     * @return the result of the check
     */
    public boolean registerSecretPassage(String destinationRoom) {
        String expected = getSecretPassageDestination();

        if (expected == null
                || destinationRoom == null
                || !expected.equalsIgnoreCase(destinationRoom)) {
            return false;
        }

        currentRoom = destinationRoom;
        // La sala de destino solicitada debe coincidir con la que corresponde
        // al pasadizo.
        // Cuando se registra, se actualiza la sala actual y se considera
        // completado el movimiento.
        // La llegada se registra como entrada en sala para habilitar las
        // reglas de sospecha.
        // El pasadizo consume la posibilidad de movimiento y cuenta como una nueva entrada en sala.
        // El jugador podrá investigar el destino si no es la sala de acusación.
        secretPassageUsed = true;
        movementCompleted = true;
        enteredRoom = true;

        return true;
    }

    // La comprobación de una sospecha exige además que el nombre
    // solicitado coincida con la sala actual.
    // Una vez registrada se activa suggestionMade para impedir otra
    // sospecha en el mismo turno.
    // El método requiresAccusation delega la identificación de la sala
    // especial en GameSetup.
    // Una sospecha requiere una entrada en sala durante el turno y solo se permite una vez.
    // La sala de acusación se excluye porque tiene sus propias reglas.
    /**
     * Checks whether this object can make suggestion.
     *
     * @return whether the requested make suggestion operation is possible
     */
    public boolean canMakeSuggestion() {
        return currentRoom != null
                && enteredRoom
                && !suggestionMade
                && !requiresAccusation();
    }

    /**
     * Registers the suggestion.
     *
     * @param roomName room name (<code>String</code>)
     * @return the result of the check
     */
    public boolean registerSuggestion(String roomName) {
        if (!canMakeSuggestion()
                || roomName == null
                || !currentRoom.equalsIgnoreCase(roomName)) {
            return false;
        }

        suggestionMade = true;
        return true;
    }

    /**
     * Returns the result of <code>GameSetup.isAccusationRoom</code>.
     *
     * @return the result of the check
     */
    public boolean requiresAccusation() {
        return GameSetup.isAccusationRoom(currentRoom);
    }

    /**
     * Returns the result of <code>requiresAccusation</code>.
     *
     * @return whether the requested make accusation operation is possible
     */
    public boolean canMakeAccusation() {
        return requiresAccusation();
    }

    // El fin voluntario exige haber tirado los dados o utilizado un
    // pasadizo y no estar obligado a acusar.
    // La expiración del temporizador implica eliminación si
    // requiresAccusation es verdadero.
    // Las consultas de estado permiten que otras clases apliquen las
    // reglas sin duplicar sus indicadores.
    // No se permite finalizar voluntariamente un turno con una acusación obligatoria pendiente.
    // En los demás casos se exige haber tirado los dados o utilizado un pasadizo.
    /**
     * Checks whether this object can end turn.
     *
     * @return whether the requested end turn operation is possible
     */
    public boolean canEndTurn() {
        return !requiresAccusation()
                && (diceRolled || secretPassageUsed);
    }

    /**
     * Returns the result of <code>requiresAccusation</code>.
     *
     * @return the result of the check
     */
    public boolean shouldEliminateOnTimeout() {
        return requiresAccusation();
    }

    /**
     * Returns the initial room.
     * Reads <code>initialRoom</code>.
     *
     * @return the initial room
     */
    public String getInitialRoom() {
        return initialRoom;
    }

    /**
     * Returns the current room.
     * Reads <code>currentRoom</code>.
     *
     * @return the current room
     */
    public String getCurrentRoom() {
        return currentRoom;
    }

    /**
     * Reports whether the rolled dice is present.
     * Reads <code>diceRolled</code>.
     *
     * @return whether the rolled dice is present
     */
    public boolean hasRolledDice() {
        return diceRolled;
    }

    /**
     * Reports whether the completed movement is present.
     * Reads <code>movementCompleted</code>.
     *
     * @return whether the completed movement is present
     */
    public boolean hasCompletedMovement() {
        return movementCompleted;
    }

    /**
     * Reports whether the entered room is present.
     * Reads <code>enteredRoom</code>.
     *
     * @return whether the entered room is present
     */
    public boolean hasEnteredRoom() {
        return enteredRoom;
    }

    /**
     * Reports whether the made suggestion is present.
     * Reads <code>suggestionMade</code>.
     *
     * @return whether the made suggestion is present
     */
    public boolean hasMadeSuggestion() {
        return suggestionMade;
    }

    /**
     * Reports whether the used secret passage is present.
     * Reads <code>secretPassageUsed</code>.
     *
     * @return whether the used secret passage is present
     */
    public boolean hasUsedSecretPassage() {
        return secretPassageUsed;
    }
}
