package activation.Screen.Lobby;

/** An actor follows its assigned route in either direction. Only the roster may add an actor. */
final class LobbyActor {
    enum Phase { ENTERING, TURNING, IDLE, LEAVING }
    LobbyRoster.Entry player;
    final CourtyardPath path;
    Phase phase;
    double x, y, travelled, animationTime, opacity, turnDuration;
    String previousClip;
    double previousFrameTime;
    int bearing;
    String turn;
    final double idleOffset;

    LobbyActor(LobbyRoster.Entry player, boolean enter) {
        this.player = player;
        path = CourtyardPath.SLOTS[player.slot()];
        idleOffset = (player.playerID() * .329 + player.slot() * .811) % 2;
        phase = enter ? Phase.ENTERING : Phase.IDLE;
        opacity = enter ? 0 : 1;
        travelled = enter ? 0 : path.length;
        path.sample(travelled, this);
    }

    private void rememberFrame(LobbyAssets.CharacterSprites sprites) {
        previousClip = clipName(sprites);
        previousFrameTime = animationTime + (phase == Phase.IDLE ? idleOffset : 0);
    }

    void leave(LobbyAssets.CharacterSprites sprites) {
        if (phase != Phase.LEAVING) {
            rememberFrame(sprites);
            phase = Phase.LEAVING;
            animationTime = 0;
        }
    }

    void rejoin(LobbyRoster.Entry entry) {
        player = entry;
        if (phase == Phase.LEAVING) { phase = Phase.ENTERING; animationTime = 0; }
    }

    String clipName(LobbyAssets.CharacterSprites sprites) {
        return switch (phase) {
            case IDLE -> "idle";
            case TURNING -> turn;
            case LEAVING -> sprites.clips().containsKey("walk_away") ? "walk_away" : "walk_forward";
            case ENTERING -> bearing < 0 ? "walk_diagonal_left" : bearing > 0 ? "walk_diagonal_right" : "walk_forward";
        };
    }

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
