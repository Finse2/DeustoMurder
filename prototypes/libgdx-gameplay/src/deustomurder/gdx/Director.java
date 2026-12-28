package deustomurder.gdx;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Moves the camera: each phase asks for a framing and the camera eases into it. */
final class Director {
    private static final float CX = Board.W / 2f, CZ = Board.H / 2f;

    private final World3D world;
    private final Vector3 eyeGoal = new Vector3(), lookGoal = new Vector3();
    private final Vector3 eyeSoft = new Vector3(), lookSoft = new Vector3();
    private float clock;

    Director(World3D world) {
        this.world = world;
    }

    /** Opening flight, from table height up to the whole board. u goes from 0 to 1. */
    void intro(float u, float dt) {
        clock += dt;
        float e = Interpolation.smoother.apply(u);
        world.eye.set(MathUtils.lerp(-3.5f, CX, e), MathUtils.lerp(2.4f, 21f, e), MathUtils.lerp(23f, CZ + 20f, e));
        world.look.set(MathUtils.lerp(7f, CX, e), MathUtils.lerp(0.5f, 0, e), MathUtils.lerp(9f, CZ + 0.6f, e));
        eyeSoft.set(world.eye);
        lookSoft.set(world.look);
    }

    void overview(float dt) {
        frame(CX, CZ + 0.6f, 29f, 46f, 0, dt);
    }

    void orbit(float dt) {
        clock += dt;
        frame(CX, CZ, 24f, 38f, clock * 6f, dt);
    }

    /** Looks at a board point from the given distance and pitch, with a slow sideways drift. */
    void follow(float x, float z, float distance, float pitch, float dt) {
        clock += dt;
        // Near the edge the camera stays over the board instead of showing the empty table.
        x = MathUtils.clamp(x, 4f, Board.W - 4f);
        z = MathUtils.clamp(z, 3f, Board.H - 3f);
        frame(x, z, distance, pitch, 14f * MathUtils.sin(clock * 0.17f), dt);
    }

    private void frame(float x, float z, float distance, float pitch, float yaw, float dt) {
        float flat = distance * MathUtils.cosDeg(pitch);
        lookGoal.set(x, 0.35f, z);
        eyeGoal.set(x + flat * MathUtils.sinDeg(yaw), 0.35f + distance * MathUtils.sinDeg(pitch), z + flat * MathUtils.cosDeg(yaw));
        // Two chained low-pass filters: the camera starts and stops without a jerk.
        float k = 1 - (float) Math.exp(-dt * 4.2f);
        eyeSoft.lerp(eyeGoal, k);
        lookSoft.lerp(lookGoal, k);
        world.eye.lerp(eyeSoft, k);
        world.look.lerp(lookSoft, k);
    }
}
