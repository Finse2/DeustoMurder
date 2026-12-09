package game.ai.model;

/**
 * Represents the data record for move option.
 * @param x x (<code>int</code>)
 * @param y y (<code>int</code>)
 * @param distance distance (<code>int</code>)
 * @param roomName room name (<code>String</code>)
 * @param accusationRoom accusation room (<code>boolean</code>)
 */
public record MoveOption(int x, int y, int distance, String roomName, boolean accusationRoom) {
    /**
     * Creates a new <code>MoveOption</code>.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param distance distance (<code>int</code>)
     * @param roomName room name (<code>String</code>)
     * @param accusationRoom accusation room (<code>boolean</code>)
     */
    public MoveOption {
        if (x < 0 || y < 0 || distance < 1) throw new IllegalArgumentException("Invalid move");
        if (accusationRoom && (roomName == null || roomName.isBlank()))
            throw new IllegalArgumentException("Missing accusation room");
    }
}
