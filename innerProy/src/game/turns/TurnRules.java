
package game.turns;

import game.core.GameSetup;

public final class TurnRules {

    private String initialRoom;
    private String currentRoom;

    private boolean diceRolled;
    private boolean movementCompleted;
    private boolean enteredRoom;
    private boolean suggestionMade;
    private boolean secretPassageUsed;

    public void beginTurn(String roomName) {
        initialRoom = roomName;
        currentRoom = roomName;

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

    public boolean registerDiceRoll() {
        if (!canRollDice()) {
            return false;
        }

        diceRolled = true;
        return true;
    }

    public boolean canMove() {
        return diceRolled
                && !secretPassageUsed
                && !movementCompleted
                && !requiresAccusation();
    }

    public boolean registerMovement(
            String destinationRoom,
            boolean leftInitialRoom
    ) {
        if (!canMove()) {
            return false;
        }

        currentRoom = destinationRoom;
        movementCompleted = true;

        enteredRoom = destinationRoom != null
                && (initialRoom == null
                || !initialRoom.equalsIgnoreCase(destinationRoom)
                || leftInitialRoom);

        return true;
    }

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

    public boolean canUseSecretPassage() {
        return getSecretPassageDestination() != null;
    }

    public boolean registerSecretPassage(String destinationRoom) {
        String expected = getSecretPassageDestination();

        if (expected == null
                || destinationRoom == null
                || !expected.equalsIgnoreCase(destinationRoom)) {
            return false;
        }

        currentRoom = destinationRoom;
        secretPassageUsed = true;
        movementCompleted = true;
        enteredRoom = true;

        return true;
    }

    public boolean canMakeSuggestion() {
        return currentRoom != null
                && enteredRoom
                && !suggestionMade
                && !requiresAccusation();
    }

    public boolean registerSuggestion(String roomName) {
        if (!canMakeSuggestion()
                || roomName == null
                || !currentRoom.equalsIgnoreCase(roomName)) {
            return false;
        }

        suggestionMade = true;
        return true;
    }

    public boolean requiresAccusation() {
        return GameSetup.isAccusationRoom(currentRoom);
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

    public boolean hasCompletedMovement() {
        return movementCompleted;
    }

    public boolean hasEnteredRoom() {
        return enteredRoom;
    }

    public boolean hasMadeSuggestion() {
        return suggestionMade;
    }

    public boolean hasUsedSecretPassage() {
        return secretPassageUsed;
    }
}
