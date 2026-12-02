
package game.turns;

import utils.AllPaths.BoardRooms;

import java.util.Map;
import java.util.Objects;

public final class TurnRules {

    private static final Map<String, String> PASSAGES = Map.of(
            BoardRooms.NAME_CRAI, BoardRooms.NAME_DECANATO,
            BoardRooms.NAME_DECANATO, BoardRooms.NAME_CRAI,
            BoardRooms.NAME_CAFETERIA, BoardRooms.NAME_MAQUINAS,
            BoardRooms.NAME_MAQUINAS, BoardRooms.NAME_CAFETERIA
    );

    private String initialRoom;
    private String currentRoom;

    private boolean diceRolled;
    private boolean movementCompleted;
    private boolean enteredRoom;
    private boolean suggestionMade;
    private boolean secretPassageUsed;

    public void beginTurn(String room) {
        initialRoom = room;
        currentRoom = room;

        diceRolled = false;
        movementCompleted = false;
        enteredRoom = false;
        suggestionMade = false;
        secretPassageUsed = false;
    }

    public boolean canRollDice() {
        return !diceRolled
                && !secretPassageUsed
                && !movementCompleted
                && !requiresAccusation();
    }

    public void registerDiceRoll() {
        if (!canRollDice()) {
            throw new IllegalStateException(
                    "Dice roll is not allowed"
            );
        }

        diceRolled = true;
    }

    public boolean canMove() {
        return diceRolled
                && !movementCompleted
                && !secretPassageUsed
                && !requiresAccusation();
    }

    public void registerMovement(
            String destinationRoom,
            boolean leftInitialRoom
    ) {
        if (!canMove()) {
            throw new IllegalStateException(
                    "Movement is not allowed"
            );
        }

        currentRoom = destinationRoom;
        movementCompleted = true;

        enteredRoom = destinationRoom != null
                && (initialRoom == null
                || !Objects.equals(initialRoom, destinationRoom)
                || leftInitialRoom);
    }

    public String getSecretPassageDestination() {
        if (initialRoom == null
                || diceRolled
                || secretPassageUsed
                || movementCompleted
                || !Objects.equals(initialRoom, currentRoom)) {
            return null;
        }

        return PASSAGES.get(initialRoom);
    }

    public boolean canUseSecretPassage() {
        return getSecretPassageDestination() != null;
    }

    public void registerSecretPassage(String destinationRoom) {
        String expected = getSecretPassageDestination();

        if (expected == null
                || !expected.equals(destinationRoom)) {
            throw new IllegalStateException(
                    "Secret passage is not allowed"
            );
        }

        currentRoom = destinationRoom;
        secretPassageUsed = true;
        movementCompleted = true;
        enteredRoom = true;
    }

    public boolean canMakeSuggestion() {
        return currentRoom != null
                && enteredRoom
                && !suggestionMade
                && !requiresAccusation();
    }

    public boolean canMakeSuggestion(String room) {
        return canMakeSuggestion()
                && Objects.equals(currentRoom, room);
    }

    public void registerSuggestion(String room) {
        if (!canMakeSuggestion(room)) {
            throw new IllegalStateException(
                    "Suggestion is not allowed"
            );
        }

        suggestionMade = true;
    }

    public boolean requiresAccusation() {
        return BoardRooms.NAME_SALA_ACUSACION.equals(currentRoom);
    }

    public boolean canMakeAccusation() {
        return requiresAccusation();
    }

    public boolean canEndTurn() {
        return !requiresAccusation()
                && (diceRolled || secretPassageUsed);
    }

    public boolean shouldEliminateOnTimeout() {
        return requiresAccusation();
    }

    public String getInitialRoom() {
        return initialRoom;
    }

    public String getCurrentRoom() {
        return currentRoom;
    }

    public boolean hasRolledDice() {
        return diceRolled;
    }

    public boolean hasMadeSuggestion() {
        return suggestionMade;
    }

    public boolean hasUsedSecretPassage() {
        return secretPassageUsed;
    }

    public boolean hasCompletedMovement() {
        return movementCompleted;
    }
}
