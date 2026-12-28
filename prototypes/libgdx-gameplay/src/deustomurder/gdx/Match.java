package deustomurder.gdx;

import deustomurder.gdx.Cards.Card;
import deustomurder.gdx.Cards.Category;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** State and rules of one match. It has no graphics code, so the self-test can play it headless. */
final class Match {

    /** How a player learnt that a card is not part of the solution. */
    enum Source { HAND, PUBLIC, SHOWN, DEDUCED }

    static final class Player {
        final Card suspect;
        final String name;
        /** The seat the user can take over with TAB. */
        final boolean userSeat;
        final List<Card> hand = new ArrayList<>();
        final Map<Card, Source> known = new LinkedHashMap<>();
        boolean eliminated;

        Player(Card suspect, boolean userSeat) {
            this.suspect = suspect;
            this.name = suspect.name();
            this.userSeat = userSeat;
        }
    }

    record Refutation(Player refuter, Card card) {
    }

    /** The four players of the team, in turn order; the other two suspects are tokens only. */
    private static final String[] SEATS = {"David", "Andrada", "Antal", "Luka"};

    final Board board = new Board();
    final List<Player> players = new ArrayList<>();
    final Map<Category, Card> solution = new EnumMap<>(Category.class);
    final List<Card> publicCards = new ArrayList<>();
    /** Node of every suspect token, in Cards.SUSPECTS order. */
    final int[] suspectNode = Board.START_TILES.clone();
    final Random rnd;
    int current;
    int turn = 1;

    Match(long seed) {
        rnd = new Random(seed);
        for (Category c : Category.values()) {
            List<Card> cards = Cards.of(c);
            solution.put(c, cards.get(rnd.nextInt(cards.size())));
        }
        for (String seat : SEATS) players.add(new Player(suspectNamed(seat), seat.equals("David")));

        List<Card> deck = new ArrayList<>(Cards.ALL);
        deck.removeAll(solution.values());
        Collections.shuffle(deck, rnd);
        int each = deck.size() / players.size();
        for (int i = 0; i < each * players.size(); i++) players.get(i % players.size()).hand.add(deck.get(i));
        // As in the real game, the cards that cannot be dealt evenly become public clues.
        publicCards.addAll(deck.subList(each * players.size(), deck.size()));
        for (Player p : players) {
            p.hand.forEach(card -> p.known.put(card, Source.HAND));
            publicCards.forEach(card -> p.known.putIfAbsent(card, Source.PUBLIC));
        }
    }

    static Card suspectNamed(String name) {
        return Cards.SUSPECTS.stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow();
    }

    Player currentPlayer() {
        return players.get(current);
    }

    int suspectIndex(Card suspect) {
        return Cards.SUSPECTS.indexOf(suspect);
    }

    int nodeOf(Player p) {
        return suspectNode[suspectIndex(p.suspect)];
    }

    /** The room card of the room the player stands in, or null in a corridor. */
    Card roomOf(Player p) {
        int node = nodeOf(p);
        return Board.isRoomNode(node) ? Cards.ROOMS.get(Board.roomOf(node)) : null;
    }

    /** The named suspect is summoned to the room of the suggestion. */
    void summon(Card suspect, Card room) {
        suspectNode[suspectIndex(suspect)] = Board.roomNode(Cards.ROOMS.indexOf(room));
    }

    /** Players to the left answer in order; the first with a matching card shows one of them. */
    Refutation refute(Player who, Card suspect, Card weapon, Card room) {
        int from = players.indexOf(who);
        for (int i = 1; i < players.size(); i++) {
            Player p = players.get((from + i) % players.size());
            List<Card> matches = new ArrayList<>();
            for (Card c : p.hand) if (c == suspect || c == weapon || c == room) matches.add(c);
            if (!matches.isEmpty()) return new Refutation(p, matches.get(rnd.nextInt(matches.size())));
        }
        return null;
    }

    /**
     * Updates what the suggester knows. When nobody refutes, every card of the suggestion that the
     * suggester did not know is in no hand, so it is the solution and the rest of its category is ruled out.
     */
    void learn(Player who, Card[] suggestion, Refutation refutation) {
        if (refutation != null) {
            who.known.putIfAbsent(refutation.card(), Source.SHOWN);
            return;
        }
        for (Card card : suggestion) {
            if (who.known.containsKey(card)) continue;
            for (Card other : Cards.of(card.category())) {
                if (other != card) who.known.putIfAbsent(other, Source.DEDUCED);
            }
        }
    }

    boolean isSolution(Card suspect, Card weapon, Card room) {
        return solution.get(Category.SUSPECT) == suspect
                && solution.get(Category.WEAPON) == weapon
                && solution.get(Category.ROOM) == room;
    }

    boolean anyoneLeft() {
        return players.stream().anyMatch(p -> !p.eliminated);
    }

    /** Passes the turn to the next player still in the game. */
    void advance() {
        if (!anyoneLeft()) return;
        do {
            current = (current + 1) % players.size();
        } while (players.get(current).eliminated);
        turn++;
    }
}
