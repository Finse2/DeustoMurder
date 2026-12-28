package deustomurder.gdx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** The 21 cards of the real game, each with the art file it uses under innerProy/ressources. */
final class Cards {

    enum Category {
        SUSPECT("SOSPECHOSOS"), WEAPON("ARMAS"), ROOM("HABITACIONES");

        final String title;

        Category(String title) {
            this.title = title;
        }
    }

    record Card(Category category, String name, String art) {
        @Override
        public String toString() {
            return name;
        }
    }

    static final List<Card> SUSPECTS = List.of(
            suspect("Garaizar"), suspect("Luka"), suspect("David"),
            suspect("Andrada"), suspect("Antal"), suspect("Bringas"));

    static final List<Card> WEAPONS = List.of(
            weapon("Machete"), weapon("Tiza"), weapon("Teclado"),
            weapon("Cable"), weapon("Silla"), weapon("Destornillador"));

    /** Row-major order of the 3x3 board layout. Decanato has no card art in the repository. */
    static final List<Card> ROOMS = List.of(
            room("CRAI"), room("Cafetería"), room("Laboratorios"),
            room("Baños"), room("Decanato"), room("DeustoTech"),
            room("Sala de máquinas"), room("Aula E208"), room("Polideportivo"));

    static final List<Card> ALL;

    static {
        List<Card> all = new ArrayList<>(SUSPECTS);
        all.addAll(WEAPONS);
        all.addAll(ROOMS);
        ALL = Collections.unmodifiableList(all);
    }

    private Cards() {
    }

    static List<Card> of(Category category) {
        return switch (category) {
            case SUSPECT -> SUSPECTS;
            case WEAPON -> WEAPONS;
            case ROOM -> ROOMS;
        };
    }

    private static Card suspect(String name) {
        return new Card(Category.SUSPECT, name, "cardAspects/ActorCard/" + name.toUpperCase(Locale.ROOT) + ".png");
    }

    private static Card weapon(String name) {
        return new Card(Category.WEAPON, name, "cardAspects/ActorWeapon/" + name.toUpperCase(Locale.ROOT) + ".png");
    }

    private static Card room(String name) {
        return new Card(Category.ROOM, name, "cardAspects/ActorRoom/" + name + ".png");
    }
}
