// En esta clase ha colaborado ChatGPT.
package ui.investigation;

import game.core.GameSetup;
import game.investigation.EvidenceKey;
import model.Actor;
import model.Card;
import model.Room;
import model.Weapon;
import java.util.ArrayList;
import java.util.List;

/** Maps only the public catalogue and explicitly supplied public cards. */
final class InvestigationCatalogue {
    private InvestigationCatalogue() {}

    static List<EvidenceKey> cards() {
        List<EvidenceKey> cards = new ArrayList<>();
        GameSetup.createActors().forEach(card -> cards.add(key(card)));
        GameSetup.createWeapons().forEach(card -> cards.add(key(card)));
        // Room cards excludes the central accusation room by design.
        GameSetup.createRoomCards().forEach(card -> cards.add(key(card)));
        return List.copyOf(cards);
    }

    static EvidenceKey key(Card card) {
        if (card instanceof Actor actor)
            return new EvidenceKey(EvidenceKey.Kind.SUSPECT, actor.getName());
        if (card instanceof Weapon weapon)
            return new EvidenceKey(EvidenceKey.Kind.WEAPON, weapon.getName());
        if (card instanceof Room room)
            return new EvidenceKey(EvidenceKey.Kind.ROOM, room.getName());
        throw new IllegalArgumentException("Unsupported evidence category");
    }
}
