
package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents the player.
 */
public class Player {

    /** Self stored as <code>Actor</code>. */
    final private Actor self;
    /** Piece stored as <code>Piece</code>. */
    private final Piece piece;
    /** Next player ID stored as <code>int</code>. */
    private static int nextPlayerID = 0;
    /** Player ID stored as <code>int</code>. */
    private int playerID;
    /** Name stored as <code>String</code>. */
    private String name;
    /** Player cards stored as <code>List&lt;Card&gt;</code>. */
    private List<Card> player_cards;
    /** Detective notes stored as <code>List&lt;Card&gt;</code>. */
    private final List<Card> detectiveNotes = new ArrayList<>();
    /** Eliminated stored as <code>boolean</code>. */
    private boolean eliminated;

    /**
     * Creates a new <code>Player</code>.
     *
     * @param self self (<code>Actor</code>)
     * @param player_cards player cards (<code>List&lt;Card&gt;</code>)
     * @param playerID player ID (<code>int</code>)
     */
    public Player(Actor self, List<Card> player_cards, int playerID) {
        this(self, player_cards, playerID, self == null ? null : self.getName());
    }

    /**
     * Creates a new <code>Player</code>.
     *
     * @param self self (<code>Actor</code>)
     * @param player_cards player cards (<code>List&lt;Card&gt;</code>)
     * @param playerID player ID (<code>int</code>)
     * @param name name (<code>String</code>)
     */
    public Player(Actor self, List<Card> player_cards, int playerID, String name) {
        this.self = self;
        this.player_cards = player_cards == null ? new ArrayList<>() : player_cards;
        this.playerID = nextPlayerID;
        this.name = name;
        this.piece = new Piece(this);
        nextPlayerID++;
    }

    /**
     * Returns the name.
     * Reads <code>name</code>.
     *
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the name.
     * Updates <code>this.name</code>.
     *
     * @param name name (<code>String</code>)
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Adds the card.
     *
     * @param card card (<code>Card</code>)
     */
    public void addCard(Card card) {
        if (card == null) {
            throw new IllegalArgumentException("Card cannot be null");
        }
        player_cards.add(card);
    }

    /**
     * Returns the cards.
     * Delegates to <code>Collections.unmodifiableList</code>.
     *
     * @return the cards
     */
    public List<Card> getCards() {
        return Collections.unmodifiableList(player_cards);
    }

    /**
     * Moves the up.
     * Delegates to <code>piece.setPosition</code>.
     */
    public void moveUP() {
        piece.setPosition(piece.getX(), piece.getY() + 1);
    }

    /**
     * Moves the down.
     * Delegates to <code>piece.setPosition</code>.
     */
    public void moveDOWN() {
        piece.setPosition(piece.getX(), piece.getY() - 1);
    }

    /**
     * Moves the left.
     * Delegates to <code>piece.setPosition</code>.
     */
    public void moveLEFT() {
        piece.setPosition(piece.getX() - 1, piece.getY());
    }

    /**
     * Moves the right.
     * Delegates to <code>piece.setPosition</code>.
     */
    public void moveRIGHT() {
        piece.setPosition(piece.getX() + 1, piece.getY());
    }

    /**
     * Returns the player pos x.
     * Delegates to <code>piece.getX</code>.
     *
     * @return the player pos x
     */
    public int getPlayerPosX() {
        return piece.getX();
    }

    /**
     * Returns the player pos y.
     * Delegates to <code>piece.getY</code>.
     *
     * @return the player pos y
     */
    public int getPlayerPosY() {
        return piece.getY();
    }

    /**
     * Returns the player ID.
     * Reads <code>playerID</code>.
     *
     * @return the player ID
     */
    public int getPlayerID() {
        return playerID;
    }

    /**
     * Sets the player ID.
     * Updates <code>this.playerID</code>.
     *
     * @param playerID player ID (<code>int</code>)
     */
    public void setPlayerID(int playerID) {
        this.playerID = playerID;
    }

    /**
     * Sets the player pos x.
     * Delegates to <code>piece.setPosition</code>.
     *
     * @param playerPosX player pos x (<code>int</code>)
     */
    public void setPlayerPosX(int playerPosX) {
        piece.setPosition(playerPosX, piece.getY());
    }

    /**
     * Sets the player pos y.
     * Delegates to <code>piece.setPosition</code>.
     *
     * @param playerPosY player pos y (<code>int</code>)
     */
    public void setPlayerPosY(int playerPosY) {
        piece.setPosition(piece.getX(), playerPosY);
    }

    /**
     * Returns the self.
     * Reads <code>self</code>.
     *
     * @return the self
     */
    Actor getSelf() {
        return self;
    }

    /**
     * Returns the piece.
     * Reads <code>piece</code>.
     *
     * @return the piece
     */
    public Piece getPiece() {
        return piece;
    }

    /**
     * Adds the detective note.
     *
     * @param card card (<code>Card</code>)
     */
    public void addDetectiveNote(Card card) {
        if (!detectiveNotes.contains(card)) {
            detectiveNotes.add(card);
        }
    }

    /**
     * Sets the cards.
     *
     * @param newCards new cards (<code>List&lt;Card&gt;</code>)
     */
    public void setCards(List<Card> newCards) {
        player_cards.clear();
        player_cards.addAll(newCards);
    }

    /**
     * Removes the detective note.
     * Delegates to <code>detectiveNotes.remove</code>.
     *
     * @param card card (<code>Card</code>)
     */
    public void removeDetectiveNote(Card card) {
        detectiveNotes.remove(card);
    }

    /**
     * Reports whether the detective note is present.
     * Delegates to <code>detectiveNotes.contains</code>.
     *
     * @param card card (<code>Card</code>)
     * @return whether the detective note is present
     */
    public boolean hasDetectiveNote(Card card) {
        return detectiveNotes.contains(card);
    }

    /**
     * Returns the detective notes.
     * Reads <code>detectiveNotes</code>.
     *
     * @return the detective notes
     */
    public List<Card> getDetectiveNotes() {
        return detectiveNotes;
    }

    /**
     * Reports whether eliminated applies.
     * Reads <code>eliminated</code>.
     *
     * @return whether eliminated applies
     */
    public boolean isEliminated() {
        return eliminated;
    }

    /**
     * Performs the eliminate operation.
     * Updates <code>eliminated</code>.
     */
    public void eliminate() {
        eliminated = true;
    }
}
