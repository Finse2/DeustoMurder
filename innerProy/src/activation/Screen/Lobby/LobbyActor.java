package activation.Screen.Lobby;

import ui.lobby.LobbyRoster;

/** An actor follows its assigned route in either direction. Only the roster may add an actor. */
final class LobbyActor {
    /**
     * Enumerates the supported phase.
     */
    enum Phase { /** Enumeration value for entering. */ ENTERING, /** Enumeration value for turning. */ TURNING, /** Enumeration value for idle. */ IDLE, /** Enumeration value for leaving. */ LEAVING }
    /** Player stored as <code>LobbyRoster.Entry</code>. */
    LobbyRoster.Entry player;
    /** Path stored as <code>CourtyardPath</code>. */
    final CourtyardPath path;
    /** Phase stored as <code>Phase</code>. */
    Phase phase;
    /** X stored as <code>double</code>. */
    double x, y, travelled, animationTime, opacity, turnDuration;
    /** Previous clip stored as <code>String</code>. */
    String previousClip;
    /** Previous frame time stored as <code>double</code>. */
    double previousFrameTime;
    /** Bearing stored as <code>int</code>. */
    int bearing;
    /** Turn stored as <code>String</code>. */
    String turn;
    /** Idle offset stored as <code>double</code>. */
    final double idleOffset;

    /**
     * Creates a new <code>LobbyActor</code>.
     *
     * @param player player (<code>LobbyRoster.Entry</code>)
     * @param enter enter (<code>boolean</code>)
     */
    LobbyActor(LobbyRoster.Entry player, boolean enter) {
        this.player = player;
        path = CourtyardPath.SLOTS[player.slot()];
        idleOffset = (player.playerID() * .329 + player.slot() * .811) % 2;
        phase = enter ? Phase.ENTERING : Phase.IDLE;
        opacity = enter ? 0 : 1;
        travelled = enter ? 0 : path.length;
        path.sample(travelled, this);
    }

    /**
     * Performs the remember frame operation.
     *
     * @param sprites sprites (<code>LobbyAssets.CharacterSprites</code>)
     */
    private void rememberFrame(LobbyAssets.CharacterSprites sprites) {
        previousClip = clipName(sprites);
        previousFrameTime = animationTime + (phase == Phase.IDLE ? idleOffset : 0);
    }

    /**
     * Performs the leave operation.
     *
     * @param sprites sprites (<code>LobbyAssets.CharacterSprites</code>)
     */
    void leave(LobbyAssets.CharacterSprites sprites) {
        if (phase != Phase.LEAVING) {
            rememberFrame(sprites);
            phase = Phase.LEAVING;
            animationTime = 0;
        }
    }

    /**
     * Performs the rejoin operation.
     *
     * @param entry entry (<code>LobbyRoster.Entry</code>)
     */
    void rejoin(LobbyRoster.Entry entry) {
        player = entry;
        if (phase == Phase.LEAVING) { phase = Phase.ENTERING; animationTime = 0; }
    }

    /**
     * Returns the result of the clip name operation.
     *
     * @param sprites sprites (<code>LobbyAssets.CharacterSprites</code>)
     * @return the resulting <code>String</code> value
     */
    String clipName(LobbyAssets.CharacterSprites sprites) {
        return switch (phase) {
            case IDLE -> "idle";
            case TURNING -> turn;
            case LEAVING -> sprites.clips().containsKey("walk_away") ? "walk_away" : "walk_forward";
            case ENTERING -> bearing < 0 ? "walk_diagonal_left" : bearing > 0 ? "walk_diagonal_right" : "walk_forward";
        };
    }

    /**
     * Returns the result of the advance operation.
     *
     * @param dt dt (<code>double</code>)
     * @param sprites sprites (<code>LobbyAssets.CharacterSprites</code>)
     * @param completed completed (<code>java.util.function.BiConsumer&lt;Integer, String&gt;</code>)
     * @return the result of the check
     */
    boolean advance(double dt, LobbyAssets.CharacterSprites sprites, java.util.function.BiConsumer<Integer, String> completed) {
        double speed = sprites.clip(phase == Phase.LEAVING ? "walk_away" : "walk_forward").speed();
        if (speed <= 0 || sprites.fallback()) speed = .84;
        if (phase == Phase.LEAVING) {
            opacity = Math.max(0, opacity - dt * 3.5);
            travelled = Math.max(0, travelled - dt * speed);
            path.sample(travelled, this);
            animationTime += dt;
            if (travelled == 0 && completed != null) completed.accept(player.playerID(), "LEAVING");
            return travelled == 0;
        }
        if (phase == Phase.ENTERING) {
            double remaining = (path.length - travelled) / speed;
            double step = Math.min(dt, remaining);
            travelled = dt >= remaining ? path.length : travelled + step * speed;
            animationTime += step;
            path.sample(travelled, this);
            dt -= step;
            if (travelled < path.length) return false;
            if (completed != null) completed.accept(player.playerID(), "ENTERING");
            rememberFrame(sprites);
            turn = bearing < 0 ? "turn_right" : "turn_left";
            turnDuration = bearing == 0 ? 0 : sprites.clip(turn).duration();
            phase = Phase.TURNING;
            animationTime = 0;
        }
        if (phase == Phase.TURNING) {
            double step = Math.min(dt, turnDuration - animationTime);
            animationTime += step;
            dt -= step;
            if (animationTime < turnDuration) return false;
            if (completed != null) completed.accept(player.playerID(), "TURNING");
            if (turnDuration > 0) rememberFrame(sprites);
            phase = Phase.IDLE;
            animationTime = 0;
        }
        animationTime += dt;
        opacity = Math.min(1, opacity + dt * 2.5);
        return false;
    }
}
