package game.ai.model;

public record MoveOption(int x, int y, int distance, String roomName, boolean accusationRoom) {
    public MoveOption {
        if (x < 0 || y < 0 || distance < 1) throw new IllegalArgumentException("Invalid move");
        if (accusationRoom && (roomName == null || roomName.isBlank()))
            throw new IllegalArgumentException("Missing accusation room");
    }
}
