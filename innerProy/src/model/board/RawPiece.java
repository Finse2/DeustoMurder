package model.board;

import model.Piece;

/**
 * Represents the data record for raw piece.
 * @param piece piece (<code>Piece</code>)
 * @param x x (<code>int</code>)
 * @param y y (<code>int</code>)
 */
public record RawPiece(Piece piece, int x, int y) {
}
