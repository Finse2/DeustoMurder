package game.ai.model;

import java.util.Objects;

public record BotAction(Type type, MoveOption move, Theory theory) {
    public enum Type { ROLL_DICE, MOVE, USE_SECRET_PASSAGE, SUGGEST, ACCUSE, END_TURN }
    public BotAction {
        Objects.requireNonNull(type);
        if ((type == Type.MOVE) != (move != null)) throw new IllegalArgumentException("Move payload mismatch");
        if ((type == Type.SUGGEST || type == Type.ACCUSE) != (theory != null))
            throw new IllegalArgumentException("Theory payload mismatch");
    }
    public static BotAction roll() { return new BotAction(Type.ROLL_DICE, null, null); }
    public static BotAction move(MoveOption option) { return new BotAction(Type.MOVE, Objects.requireNonNull(option), null); }
    public static BotAction passage() { return new BotAction(Type.USE_SECRET_PASSAGE, null, null); }
    public static BotAction suggest(Theory theory) { return new BotAction(Type.SUGGEST, null, Objects.requireNonNull(theory)); }
    public static BotAction accuse(Theory theory) { return new BotAction(Type.ACCUSE, null, Objects.requireNonNull(theory)); }
    public static BotAction end() { return new BotAction(Type.END_TURN, null, null); }
}
