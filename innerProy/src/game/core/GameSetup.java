package game.core;

import model.Actor;
import model.Room;
import model.Weapon;

import utils.AllPaths.BoardRooms;

import java.util.ArrayList;
import java.util.List;

/** Initial data for the existing board preview (not multiplayer or turn setup). */
public final class GameSetup {

    // ESTA CLASE IMPLEMENTA:

    /*
    Crear la lista de habitaciones, personajes y armas
    Genera la solución secreta
    Mantiene las listas completas de habitaciones, personajes y armas, sin eliminar de ellas las cartas secretas
    Proporcionar acceso a las listas de elementos creados
    Comprobar que existen suficientes cartas para construir la baraja
    Proporcionar los datos que necesita DeckManager para crear la baraja
    Preparar los elementos necesarios para una nueva partida
    Evitar duplicar habitaciones, personajes o armas al reinicializar el juego
     */

    /*
    No debería implementar: reparto de cartas (DeckManager), control de turnos (RoundManager), validación de
    acusaciones (AccusationValidator) y seguimiento del estado de la partida durante el juego (GameState)
     */

    private GameSetup() {
    }
    public static List<Room> createRooms() {
        List<Room> rooms = new ArrayList<>();

        rooms.add(new Room(BoardRooms.NAME_CRAI).occupyRectangle(0, 0, 7, 4));

        rooms.add(new Room(BoardRooms.NAME_BANOS).occupyRectangle(9, 0, 5, 6));

        rooms.add(new Room(BoardRooms.NAME_CAFETERIA).occupyRectangle(16, 0, 7, 5));

        Room laboratorios = new Room(BoardRooms.NAME_LABORATORIOS).occupyRectangle(0, 6, 7, 4);

        laboratorios.free(6, 6);
        laboratorios.free(6, 9);
        rooms.add(laboratorios);

        rooms.add(new Room(BoardRooms.NAME_SALA_ACUSACION).occupyRectangle(9, 7, 5, 6));

        Room deustoTech = new Room(BoardRooms.NAME_DEUSTOTECH).occupyRectangle(16, 7, 7, 7);

        deustoTech.free(16, 13);
        deustoTech.free(17, 13);
        rooms.add(deustoTech);

        rooms.add(new Room(BoardRooms.NAME_AULA_E208).occupyRectangle(0, 11, 6, 4));

        Room maquinas = new Room(BoardRooms.NAME_MAQUINAS).occupyRectangle(0, 17, 6, 5);

        maquinas.free(0, 17);
        maquinas.free(5, 17);
        rooms.add(maquinas);

        Room polideportivo = new Room(BoardRooms.NAME_POLIDEPORTIVO).occupyRectangle(8, 15, 7, 7);

        polideportivo.free(8, 21);
        polideportivo.free(14, 21);
        rooms.add(polideportivo);

        rooms.add(new Room(BoardRooms.NAME_DECANATO).occupyRectangle(17, 16, 6, 6));

        return rooms;
    }


    // CREAR PERSONAJES

    public static List<Actor> createActors() {
        List<Actor> actors = new ArrayList<>();

        for (int i = 0; i < GameConfig.ACTOR_NAMES.size(); i++) {
            actors.add(
                    new Actor(
                            GameConfig.ACTOR_NAMES.get(i),
                            GameConfig.PLAYER_COLORS.get(i)
                    )
            );
        }

        return actors;
    }

    public static List<Weapon> createWeapons () {
        List<Weapon> weapons = new ArrayList<>();

        for (String name : GameConfig.WEAPON_NAMES) {
            weapons.add(new Weapon(name));
        }

        return weapons;
    }
}
