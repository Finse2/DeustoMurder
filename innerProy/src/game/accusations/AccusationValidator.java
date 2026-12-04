package game.accusations;

import game.core.GameSetup;
import model.Actor;
import model.Card;
import model.Room;
import model.Weapon;

import java.util.List;

public final class AccusationValidator {

    public boolean isCorrectAccusation(
            Card room,
            Card actor,
            Card weapon,
            List<Card> solution
    ) {
        if (!(room instanceof Room selectedRoom)
                || !(actor instanceof Actor selectedActor)
                || !(weapon instanceof Weapon selectedWeapon)) {
            return false;
        }

        if (!isValidSolution(solution)) {
            return false;
        }

        if (!isValidName(selectedRoom.getName())
                || !isValidName(selectedActor.getName())
                || !isValidName(selectedWeapon.getName())
                || GameSetup.isAccusationRoom(selectedRoom.getName())) {
            return false;
        }

        boolean correctRoom = false;
        boolean correctActor = false;
        boolean correctWeapon = false;

        for (Card card : solution) {
            switch (card) {
                case Room solutionRoom ->
                        correctRoom = sameName(
                                selectedRoom.getName(),
                                solutionRoom.getName()
                        );

                case Actor solutionActor ->
                        correctActor = sameName(
                                selectedActor.getName(),
                                solutionActor.getName()
                        );

                case Weapon solutionWeapon ->
                        correctWeapon = sameName(
                                selectedWeapon.getName(),
                                solutionWeapon.getName()
                        );
            }
        }

        return correctRoom && correctActor && correctWeapon;
    }

    public boolean isValidSolution(List<Card> solution) {
        if (solution == null || solution.size() != 3) {
            return false;
        }

        int rooms = 0;
        int actors = 0;
        int weapons = 0;

        for (Card card : solution) {
            if (card == null) {
                return false;
            }

            switch (card) {
                case Room room -> {
                    if (!isValidName(room.getName())
                            || GameSetup.isAccusationRoom(room.getName())) {
                        return false;
                    }

                    rooms++;
                }

                case Actor actor -> {
                    if (!isValidName(actor.getName())) {
                        return false;
                    }

                    actors++;
                }

                case Weapon weapon -> {
                    if (!isValidName(weapon.getName())) {
                        return false;
                    }

                    weapons++;
                }
            }
        }

        return rooms == 1 && actors == 1 && weapons == 1;
    }

    private boolean isValidName(String name) {
        return name != null && !name.isBlank();
    }

    private boolean sameName(String first, String second) {
        return isValidName(first)
                && isValidName(second)
                && first.equalsIgnoreCase(second);
    }
}