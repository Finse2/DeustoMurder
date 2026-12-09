package game.accusations;

import game.core.GameSetup;
import model.Actor;
import model.Card;
import model.Room;
import model.Weapon;

import java.util.List;

/**
 * Represents the accusation validator.
 */
public final class AccusationValidator {

    /**
     * Reports whether correct accusation applies.
     *
     * @param room room (<code>Card</code>)
     * @param actor actor (<code>Card</code>)
     * @param weapon weapon (<code>Card</code>)
     * @param solution solution (<code>List&lt;Card&gt;</code>)
     * @return whether correct accusation applies
     */
    public boolean isCorrectAccusation(
            Card room,
            Card actor,
            Card weapon,
            List<Card> solution
    ) {
        // El método de comparación recibe los tres elementos de la acusación
        // como referencias Card.
        // La comprobación de tipos impide utilizar un arma donde debería
        // figurar una sala.
        // Los patrones del instanceof permiten trabajar después con las
        // referencias concretas sin conversiones explícitas.
        // Cada argumento tiene que pertenecer a la categoría de carta que representa.
        // El pattern matching permite validar el tipo y obtener la referencia concreta en una misma operación.
        if (!(room instanceof Room selectedRoom)
                || !(actor instanceof Actor selectedActor)
                || !(weapon instanceof Weapon selectedWeapon)) {
            return false;
        }

        // Antes de comparar nombres se verifica que la solución tenga la
        // estructura requerida.
        // Se rechazan nombres nulos o vacíos en cualquiera de los elementos
        // seleccionados.
        // La sala destinada a presentar acusaciones no constituye una
        // ubicación válida de la solución del crimen.
        // No se compara la acusación con una solución incompleta o mal formada.
        // Esto distingue los datos válidos del caso de una selección de cartas incorrecta.
        if (!isValidSolution(solution)) {
            return false;
        }

        if (!isValidName(selectedRoom.getName())
                || !isValidName(selectedActor.getName())
                || !isValidName(selectedWeapon.getName())
                || GameSetup.isAccusationRoom(selectedRoom.getName())) {
            return false;
        }

        // Los tres indicadores se inicializan por separado para que cada
        // categoría deba coincidir.
        // El switch sobre la carta de solución identifica si se trata de Room,
        // Actor o Weapon.
        // La comparación no depende de la posición de cada carta dentro de la
        // lista.
        // La acusación solo se considera correcta si coinciden simultáneamente
        // los tres indicadores.
        // La coincidencia se calcula por categoría, sin depender de la posición de cada carta en la lista.
        // Una coincidencia parcial no es suficiente para resolver el caso.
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

    /**
     * Reports whether valid solution applies.
     *
     * @param solution solution (<code>List&lt;Card&gt;</code>)
     * @return whether valid solution applies
     */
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

        // isValidSolution exige exactamente tres cartas y rechaza referencias
        // nulas.
        // Durante el recorrido se contabilizan las categorías y se verifican
        // sus nombres.
        // Dos armas y una sala, por ejemplo, no satisfacen la composición
        // requerida aunque la lista tenga tamaño tres.
        // Comprobar el tamaño de la lista no garantiza por sí solo que la solución tenga tres tipos distintos.
        // Los contadores aseguran que existe exactamente una carta de cada categoría.
        return rooms == 1 && actors == 1 && weapons == 1;
    }

    /**
     * Reports whether valid name applies.
     *
     * @param name name (<code>String</code>)
     * @return whether valid name applies
     */
    private boolean isValidName(String name) {
        return name != null && !name.isBlank();
    }

    // La función isValidName protege las comparaciones de cadenas frente a
    // valores nulos y vacíos. sameName utiliza equalsIgnoreCase después de
    // comprobar ambos argumentos.
    // Esta clase únicamente valida la acusación; la eliminación o la
    // victoria corresponde a la lógica de partida.
    // Se comparan nombres válidos sin distinguir mayúsculas de minúsculas.
    // De esta manera, la identidad de las cartas no depende de que sean la misma instancia Java.
    /**
     * Returns the result of the same name operation.
     *
     * @param first first (<code>String</code>)
     * @param second second (<code>String</code>)
     * @return the result of the check
     */
    private boolean sameName(String first, String second) {
        return isValidName(first)
                && isValidName(second)
                && first.equalsIgnoreCase(second);
    }
}