package deustomurder.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ShortArray;
import deustomurder.gdx.Gpu.Target;
import deustomurder.gdx.Gpu.TextureArray;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * The 3D board. One tile is one unit: x grows to the right, z towards the viewer, y upwards.
 * The whole building is a single mesh and every texture lives in an array, so a frame needs few draw calls.
 */
final class World3D implements Disposable {

    /** One suspect standing or walking on the board. */
    static final class Person {
        final Vector2 at = new Vector2();
        final Vector2 heading = new Vector2(0, 1);
        final Color tint;
        boolean walking;
        float walked, idle, dissolve, active;

        Person(Color tint, float idle) {
            this.tint = tint;
            this.idle = idle;
        }
    }

    static final class Die {
        final Matrix4 model = new Matrix4();
        boolean visible;
    }

    private static final String[] CHARACTERS = {"professor", "butler", "detective", "aristocrat", "businessman", "heiress"};
    private static final String[] WALKS = {"walk_forward", "walk_away", "walk_diagonal_left", "walk_diagonal_right"};
    private static final int IDLE = 36, WALK = 24, FRAMES = IDLE + WALK * 4, CELL_W = 180, CELL_H = 346;
    /** Top-down art of each room in Cards.ROOMS order; the sports hall has none and is painted in code. */
    private static final int[] ROOM_IMAGE = {1, 9, 7, 10, 3, 6, 8, 5, 0};
    private static final int ROOM_W = 1448, ROOM_H = 1086;
    private static final float PERSON_H = 1.28f, PERSON_W = PERSON_H * CELL_W / CELL_H;
    private static final Vector3 MOON = new Vector3(-0.55f, 1.0f, -0.32f).nor();
    private static final int STRIDE = 12, BLOOM = 6;

    final Person[] people = new Person[6];
    final Die[] dice = {new Die(), new Die()};
    final Vector3 eye = new Vector3(10.5f, 20, 30), look = new Vector3(10.5f, 0, 9);
    /** How far the picture centre moves left to leave room for the panel, in half screens. */
    float shift = 0.14f;
    float fade = 1, dim, markTime = -1, time;
    int activePerson = -1, activeRoom = -1;
    final float[] hover = {0, 0, -1, -1};

    private final Mesh building, quad, die, beam, dust, screen;
    private final ShaderProgram world, depth, person, dieShader, beamShader, dustShader, down, up, grade, copy, pack;
    private final TextureArray marble, rooms, sprites;
    private final int marks;
    private final ByteBuffer markPixels = com.badlogic.gdx.utils.BufferUtils.newByteBuffer(Board.W * Board.H * 4);
    private final Target shadow;
    private Target scene, resolved, mirror, picture;
    private final Target[] downs = new Target[BLOOM], ups = new Target[BLOOM];

    private final Matrix4 view = new Matrix4(), proj = new Matrix4(), vp = new Matrix4(), shadowVp = new Matrix4();
    private final Matrix4 inverse = new Matrix4(), identity = new Matrix4();
    private final float[] lampPos = new float[27], lampCol = new float[27], lampPower = new float[9];
    private final float[] peopleData = new float[24], peopleCol = new float[18];
    private final Vector3 right = new Vector3(), upright = new Vector3(), facing = new Vector3(), tmp = new Vector3();
    private final Integer[] order = {0, 1, 2, 3, 4, 5};
    private final Vector3 spot = new Vector3(10, 0, 9);
    private float spotPower;
    int drawCalls;
    /** The building stores its walls and lamps first and its flat floors last. */
    private int wallIndices;

    World3D(Board board, String resources, Color[] tints, int width, int height) {
        for (int i = 0; i < 6; i++) people[i] = new Person(tints[i], i * 0.37f);
        world = Gpu.shader("mundo", Shaders.WORLD_VS, Shaders.WORLD_FS);
        depth = Gpu.shader("sombra", Shaders.DEPTH_VS, Shaders.DEPTH_FS);
        person = Gpu.shader("personaje", Shaders.PERSON_VS, Shaders.PERSON_FS);
        dieShader = Gpu.shader("dado", Shaders.DIE_VS, Shaders.DIE_FS);
        beamShader = Gpu.shader("haz", Shaders.BEAM_VS, Shaders.BEAM_FS);
        dustShader = Gpu.shader("polvo", Shaders.DUST_VS, Shaders.DUST_FS);
        down = Gpu.shader("reducir", Shaders.SCREEN_VS, Shaders.DOWN_FS);
        up = Gpu.shader("ampliar", Shaders.SCREEN_VS, Shaders.UP_FS);
        grade = Gpu.shader("color", Shaders.SCREEN_VS, Shaders.GRADE_FS);
        copy = Gpu.shader("copia", Shaders.SCREEN_VS, Shaders.COPY_FS);
        pack = Gpu.shader("i420", Shaders.SCREEN_VS, Shaders.I420_FS);

        building = buildBoard(board);
        quad = new Mesh(true, 4, 0, new VertexAttribute(Usage.Position, 2, "a_position"));
        quad.setVertices(new float[]{-0.5f, 0, 0.5f, 0, -0.5f, 1, 0.5f, 1});
        die = buildDie();
        beam = buildBeam();
        dust = buildDust(420);
        screen = Gpu.fullscreenTriangle();

        marble = loadMarble(resources);
        rooms = loadRooms(resources);
        sprites = loadPeople(resources);
        marks = Gdx.gl.glGenTexture();
        clearMarks();

        shadow = Target.shadowMap(2048);
        Matrix4 lightView = new Matrix4().setToLookAt(new Vector3(MOON).scl(30).add(10.5f, 0, 9), new Vector3(10.5f, 0, 9), Vector3.Y);
        shadowVp.setToOrtho(-14, 14, -13, 13, 5, 55).mul(lightView);
        for (int r = 0; r < 9; r++) {
            Board.Room room = board.rooms[r];
            lampPos[r * 3] = room.x + room.w / 2f;
            lampPos[r * 3 + 1] = 1.7f;
            lampPos[r * 3 + 2] = room.y + room.h / 2f;
            lampPower[r] = 1;
        }
        resize(width, height);
    }

    // ------------------------------------------------------------------------------- frame

    void resize(int width, int height) {
        if (picture != null && picture.width == width && picture.height == height) return;
        disposeTargets();
        scene = Target.multisampled(width, height, Gpu.HDR, 4);
        resolved = Target.color(width, height, Gpu.HDR, false);
        mirror = Target.color(width / 2, height / 2, Gpu.HDR, true);
        picture = Target.color(width, height, Gpu.RGBA8, false);
        for (int i = 0, w = width / 2, h = height / 2; i < BLOOM; i++, w = Math.max(2, w / 2), h = Math.max(2, h / 2)) {
            downs[i] = Target.color(w, h, Gpu.HDR, false);
            ups[i] = Target.color(w, h, Gpu.HDR, false);
        }
    }

    void update(float dt) {
        time += dt;
        if (markTime >= 0) markTime += dt;
        float k = 1 - (float) Math.exp(-dt * 4);
        for (int r = 0; r < 9; r++) lampPower[r] += ((r == activeRoom ? 2.1f : activeRoom >= 0 ? 0.6f : 1.0f) - lampPower[r]) * k;
        for (int i = 0; i < 6; i++) {
            Person p = people[i];
            p.idle += dt * 12;
            p.active += ((i == activePerson ? 1 : 0) - p.active) * k;
        }
        if (activePerson >= 0) {
            Person p = people[activePerson];
            spot.lerp(tmp.set(p.at.x, 0, p.at.y), 1 - (float) Math.exp(-dt * 7));
        }
        spotPower += ((activePerson >= 0 ? 1 : 0) - spotPower) * k;
    }

    /** Draws the scene into the picture target, which stays bound so that the HUD can be drawn on top. */
    void render() {
        drawCalls = 0;
        prepareCamera();
        prepareUniformData();
        GL20 gl = Gdx.gl;
        gl.glDisable(GL20.GL_CULL_FACE);
        gl.glDisable(GL20.GL_BLEND);
        gl.glEnable(GL20.GL_DEPTH_TEST);
        gl.glDepthMask(true);
        gl.glDepthFunc(GL20.GL_LEQUAL);

        shadow.begin();
        gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
        depth.bind();
        depth.setUniformMatrix("u_vp", shadowVp);
        depth.setUniformMatrix("u_model", identity);
        draw(building, depth, GL20.GL_TRIANGLES);
        for (Die d : dice) {
            if (!d.visible) continue;
            depth.setUniformMatrix("u_model", d.model);
            draw(die, depth, GL20.GL_TRIANGLES);
        }
        right.set(MOON).crs(Vector3.Y).nor().scl(-1);
        drawPeople(shadowVp, 1, true, Vector3.Y);

        mirror.begin();
        gl.glClearColor(0.004f, 0.005f, 0.010f, 1);
        gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        drawScene(-1);

        scene.begin();
        gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        drawScene(1);
        drawAir();

        gl.glDisable(GL20.GL_DEPTH_TEST);
        gl.glDisable(GL20.GL_BLEND);
        gl.glDepthMask(false);
        scene.resolveTo(resolved);
        post();
    }

    private void prepareCamera() {
        proj.setToProjection(0.5f, 90f, 32f, scene.width / (float) scene.height);
        proj.val[Matrix4.M02] = shift;
        view.setToLookAt(eye, look, Vector3.Y);
        vp.set(proj).mul(view);
        inverse.set(vp).inv();
    }

    private void prepareUniformData() {
        for (int r = 0; r < 9; r++) {
            float flicker = 1 + 0.05f * MathUtils.sin(time * 7.3f + r * 2.1f) * MathUtils.sin(time * 4.1f + r);
            float power = lampPower[r] * flicker;
            boolean cold = r == 5 || r == 3 || r == 2;
            lampCol[r * 3] = (cold ? 0.88f : 1.0f) * power;
            lampCol[r * 3 + 1] = (cold ? 0.76f : 0.66f) * power;
            lampCol[r * 3 + 2] = (cold ? 0.66f : 0.36f) * power;
        }
        for (int i = 0; i < 6; i++) {
            Person p = people[i];
            peopleData[i * 4] = p.at.x;
            peopleData[i * 4 + 1] = p.at.y;
            peopleData[i * 4 + 2] = 1 - p.dissolve;
            peopleData[i * 4 + 3] = p.active;
            peopleCol[i * 3] = p.tint.r * p.tint.r;
            peopleCol[i * 3 + 1] = p.tint.g * p.tint.g;
            peopleCol[i * 3 + 2] = p.tint.b * p.tint.b;
        }
    }

    private void lights(ShaderProgram s) {
        s.setUniform3fv("u_lampPos[0]", lampPos, 0, 27);
        s.setUniform3fv("u_lampCol[0]", lampCol, 0, 27);
        s.setUniformf("u_spot", spot.x, 0, spot.z, spotPower);
    }

    private void drawScene(float mirrored) {
        Gpu.bind(1, GL30.GL_TEXTURE_2D_ARRAY, marble.id);
        Gpu.bind(2, GL30.GL_TEXTURE_2D_ARRAY, rooms.id);
        Gpu.bind(3, GL20.GL_TEXTURE_2D, shadow.texture);
        Gpu.bind(4, GL20.GL_TEXTURE_2D, mirrored < 0 ? 0 : mirror.texture);
        Gpu.bind(5, GL20.GL_TEXTURE_2D, marks);
        world.bind();
        world.setUniformi("u_marble", 1);
        world.setUniformi("u_rooms", 2);
        world.setUniformi("u_shadow", 3);
        world.setUniformi("u_reflect", 4);
        world.setUniformi("u_mark", 5);
        world.setUniformMatrix("u_vp", vp);
        world.setUniformMatrix("u_shadowVp", shadowVp);
        world.setUniformf("u_mirror", mirrored);
        world.setUniformf("u_eye", eye);
        world.setUniformf("u_moonDir", MOON);
        world.setUniformf("u_screen", scene.width, scene.height);
        world.setUniformf("u_time", time);
        world.setUniformf("u_markTime", markTime);
        world.setUniformf("u_hover", hover[0], hover[1], hover[2], hover[3]);
        world.setUniform4fv("u_people[0]", peopleData, 0, 24);
        world.setUniform3fv("u_peopleCol[0]", peopleCol, 0, 18);
        lights(world);
        // Walls go first so that the depth test skips the floor behind them; the mirror needs no floor at all.
        building.render(world, GL20.GL_TRIANGLES, 0, wallIndices);
        drawCalls++;
        if (mirrored > 0) {
            building.render(world, GL20.GL_TRIANGLES, wallIndices, building.getNumIndices() - wallIndices);
            drawCalls++;
        }

        if (dice[0].visible) {
            dieShader.bind();
            dieShader.setUniformMatrix("u_vp", vp);
            dieShader.setUniformf("u_mirror", mirrored);
            dieShader.setUniformf("u_eye", eye);
            lights(dieShader);
            for (Die d : dice) {
                dieShader.setUniformMatrix("u_model", d.model);
                draw(die, dieShader, GL20.GL_TRIANGLES);
            }
        }
        // Billboards lean a little towards the camera so that they do not look flattened from above.
        facing.set(eye).sub(look).nor();
        right.set(Vector3.Y).crs(facing).nor();
        upright.set(facing).crs(right).nor().lerp(Vector3.Y, 0.45f).nor();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        drawPeople(vp, mirrored, false, upright);
    }

    private void drawPeople(Matrix4 matrix, float mirrored, boolean shadowPass, Vector3 upVector) {
        Arrays.sort(order, (a, b) -> Float.compare(people[a].at.dst2(eye.x, eye.z), people[b].at.dst2(eye.x, eye.z)) * -1);
        Gpu.bind(1, GL30.GL_TEXTURE_2D_ARRAY, sprites.id);
        person.bind();
        person.setUniformi("u_people", 1);
        person.setUniformMatrix("u_vp", matrix);
        person.setUniformf("u_mirror", mirrored);
        person.setUniformf("u_right", right);
        person.setUniformf("u_up", upVector);
        person.setUniformf("u_size", PERSON_W, PERSON_H);
        person.setUniformf("u_shadowPass", shadowPass ? 1 : 0);
        person.setUniformf("u_facing", facing);
        lights(person);
        for (int i : order) {
            Person p = people[i];
            if (p.dissolve > 0.98f) continue;
            float frame;
            int base, length;
            if (p.walking) {
                base = i * FRAMES + IDLE + WALK * walkDirection(p);
                length = WALK;
                frame = p.walked * WALK / 1.25f;
            } else {
                base = i * FRAMES;
                length = IDLE;
                frame = p.idle;
            }
            int a = (int) frame % length;
            person.setUniformf("u_layers", base + a, base + (a + 1) % length, frame - (int) frame);
            person.setUniformf("u_foot", p.at.x, 0.01f, p.at.y);
            person.setUniformf("u_rim", p.tint.r, p.tint.g, p.tint.b);
            person.setUniformf("u_dissolve", p.dissolve);
            person.setUniformf("u_active", p.active);
            draw(quad, person, GL20.GL_TRIANGLE_STRIP);
        }
    }

    private int walkDirection(Person p) {
        float side = p.heading.x * right.x + p.heading.y * right.z;
        float towards = p.heading.x * facing.x + p.heading.y * facing.z;
        if (Math.abs(side) > Math.abs(towards) * 0.9f) return side < 0 ? 2 : 3;
        return towards > 0 ? 0 : 1;
    }

    private void drawAir() {
        Gdx.gl.glDepthMask(false);
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE);
        beamShader.bind();
        beamShader.setUniformMatrix("u_vp", vp);
        beamShader.setUniformf("u_foot", spot);
        beamShader.setUniformf("u_eye", eye);
        beamShader.setUniformf("u_time", time);
        beamShader.setUniformf("u_power", spotPower);
        draw(beam, beamShader, GL20.GL_TRIANGLES);
        Gdx.gl.glEnable(Gpu.POINT_SIZE);
        dustShader.bind();
        dustShader.setUniformMatrix("u_vp", vp);
        dustShader.setUniformf("u_time", time);
        dustShader.setUniformf("u_scale", scene.height * 1.7f);
        draw(dust, dustShader, GL20.GL_POINTS);
        Gdx.gl.glDisable(Gpu.POINT_SIZE);
    }

    private void post() {
        int source = resolved.texture, sw = resolved.width, sh = resolved.height;
        down.bind();
        down.setUniformi("u_tex", 0);
        for (Target t : downs) {
            t.begin();
            Gpu.bind(0, GL20.GL_TEXTURE_2D, source);
            down.setUniformf("u_texel", 1f / sw, 1f / sh);
            draw(screen, down, GL20.GL_TRIANGLES);
            source = t.texture;
            sw = t.width;
            sh = t.height;
        }
        up.bind();
        up.setUniformi("u_tex", 0);
        up.setUniformi("u_base", 1);
        for (int i = BLOOM - 2; i >= 0; i--) {
            Target from = i == BLOOM - 2 ? downs[BLOOM - 1] : ups[i + 1];
            ups[i].begin();
            Gpu.bind(1, GL20.GL_TEXTURE_2D, downs[i].texture);
            Gpu.bind(0, GL20.GL_TEXTURE_2D, from.texture);
            up.setUniformf("u_texel", 1f / from.width, 1f / from.height);
            draw(screen, up, GL20.GL_TRIANGLES);
        }
        picture.begin();
        Gpu.bind(2, GL20.GL_TEXTURE_2D, ups[1].texture);
        Gpu.bind(1, GL20.GL_TEXTURE_2D, ups[0].texture);
        Gpu.bind(0, GL20.GL_TEXTURE_2D, resolved.texture);
        grade.bind();
        grade.setUniformi("u_tex", 0);
        grade.setUniformi("u_bloom", 1);
        grade.setUniformi("u_blur", 2);
        grade.setUniformf("u_time", time);
        grade.setUniformf("u_fade", 1);
        grade.setUniformf("u_focus", 0.48f);
        grade.setUniformf("u_dim", dim);
        draw(screen, grade, GL20.GL_TRIANGLES);
    }

    /** Copies the finished picture, HUD included, to the window. */
    void show(int x, int y, int width, int height) {
        Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0);
        Gdx.gl.glViewport(x, y, width, height);
        blit(copy);
    }

    /** Packs the finished picture as I420 into a target a quarter as wide and half as tall again. */
    void packInto(Target target) {
        target.begin();
        pack.bind();
        Gdx.gl.glUniform2i(pack.getUniformLocation("u_size"), picture.width, picture.height);
        blit(pack);
    }

    private void blit(ShaderProgram shader) {
        Gdx.gl.glDisable(GL20.GL_BLEND);
        Gpu.bind(0, GL20.GL_TEXTURE_2D, picture.texture);
        shader.bind();
        shader.setUniformi("u_tex", 0);
        draw(screen, shader, GL20.GL_TRIANGLES);
    }

    private void draw(Mesh mesh, ShaderProgram shader, int primitive) {
        mesh.render(shader, primitive);
        drawCalls++;
    }

    // ------------------------------------------------------------------------------- picking and marks

    /** World position to 0..1 screen coordinates, y upwards. */
    Vector2 project(float x, float y, float z, Vector2 out) {
        tmp.set(x, y, z).prj(vp);
        return out.set(tmp.x * 0.5f + 0.5f, tmp.y * 0.5f + 0.5f);
    }

    /** Point of the floor under a 0..1 screen position, y upwards. */
    Vector2 pick(float sx, float sy, Vector2 out) {
        float nx = sx * 2 - 1, ny = sy * 2 - 1;
        Vector3 near = new Vector3(nx, ny, -1).prj(inverse), far = new Vector3(nx, ny, 1).prj(inverse);
        float t = near.y / (near.y - far.y);
        return out.set(near.x + (far.x - near.x) * t, near.z + (far.z - near.z) * t);
    }

    void clearMarks() {
        markTime = -1;
        for (int i = 0; i < markPixels.capacity(); i++) markPixels.put(i, (byte) 0);
        uploadMarks();
    }

    /** Lights the tiles and rooms a move can end on; the wave spreads with the number of steps. */
    void mark(Board board, Board.Search reach) {
        for (int y = 0; y < Board.H; y++) {
            for (int x = 0; x < Board.W; x++) {
                int node = board.nodeAt(x, y);
                markPixels.put((y * Board.W + x) * 4, (byte) (reach.reaches(node) ? reach.dist()[node] : 0));
            }
        }
        uploadMarks();
        markTime = 0;
    }

    private void uploadMarks() {
        markPixels.position(0);
        Gdx.gl.glBindTexture(GL20.GL_TEXTURE_2D, marks);
        Gdx.gl.glTexImage2D(GL20.GL_TEXTURE_2D, 0, Gpu.RGBA8, Board.W, Board.H, 0, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, markPixels);
        Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_NEAREST);
        Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_NEAREST);
    }

    // ------------------------------------------------------------------------------- textures

    private static TextureArray loadMarble(String resources) {
        TextureArray array = new TextureArray(256, 256, 6, true);
        for (int i = 0; i < 6; i++) {
            array.upload(i, 0, 0, fitted(Gdx.files.absolute(resources + "/hallwayTileAspects/marble_" + (i + 1) + ".png"), 256, 256));
        }
        array.finish();
        return array;
    }

    private static TextureArray loadRooms(String resources) {
        TextureArray array = new TextureArray(ROOM_W, ROOM_H, 9, false);
        List<CompletableFuture<Pixmap>> images = new ArrayList<>();
        for (int number : ROOM_IMAGE) {
            FileHandle file = Gdx.files.absolute(resources + "/RomsLook/Imagen" + number + ".png");
            images.add(CompletableFuture.supplyAsync(() -> number == 0 ? sportsHall() : fitted(file, ROOM_W, ROOM_H)));
        }
        for (int r = 0; r < 9; r++) array.upload(r, 0, 0, images.get(r).join());
        array.finish();
        return array;
    }

    /** Loads an image as RGBA of exactly the given size, or a flat dark one if the file is missing. */
    private static Pixmap fitted(FileHandle file, int width, int height) {
        Pixmap out = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        out.setBlending(Pixmap.Blending.None);
        if (!file.exists()) {
            out.setColor(0.22f, 0.20f, 0.19f, 1);
            out.fill();
            return out;
        }
        Pixmap in = new Pixmap(file);
        out.drawPixmap(in, 0, 0, in.getWidth(), in.getHeight(), 0, 0, width, height);
        in.dispose();
        return out;
    }

    /** Wooden court seen from above, with its markings, benches and side shade. */
    private static Pixmap sportsHall() {
        Pixmap p = new Pixmap(ROOM_W, ROOM_H, Pixmap.Format.RGBA8888);
        Random rnd = new Random(5);
        p.setBlending(Pixmap.Blending.None);
        for (int x = 0; x < ROOM_W; x += 26) {
            for (int y = -rnd.nextInt(300); y < ROOM_H; y += 300) {
                float tone = 0.80f + rnd.nextFloat() * 0.25f;
                p.setColor(0.50f * tone, 0.30f * tone, 0.15f * tone, 1);
                p.fillRectangle(x, y, 25, 298);
                p.setColor(0.42f * tone, 0.24f * tone, 0.11f * tone, 1);
                for (int g = 0; g < 4; g++) p.drawLine(x + rnd.nextInt(25), y, x + rnd.nextInt(25), y + 298);
            }
        }
        p.setBlending(Pixmap.Blending.SourceOver);
        int l = 190, t = 200, r = ROOM_W - 190, b = ROOM_H - 170, cx = ROOM_W / 2, cy = (t + b) / 2;
        p.setColor(0.10f, 0.20f, 0.36f, 0.55f);
        p.fillRectangle(l, cy - 130, 210, 260);
        p.fillRectangle(r - 210, cy - 130, 210, 260);
        p.setColor(0.93f, 0.88f, 0.76f, 0.9f);
        for (int w = 0; w < 7; w++) {
            p.drawRectangle(l + w, t + w, r - l - 2 * w, b - t - 2 * w);
            p.drawLine(cx + w - 3, t, cx + w - 3, b);
            p.drawCircle(cx, cy, 105 + w);
            p.drawRectangle(l + w, cy - 130 + w, 210 - 2 * w, 260 - 2 * w);
            p.drawRectangle(r - 210 + w, cy - 130 + w, 210 - 2 * w, 260 - 2 * w);
            p.drawCircle(l + 210, cy, 80 + w);
            p.drawCircle(r - 210, cy, 80 + w);
        }
        for (int row = 0; row < 3; row++) {
            p.setColor(0.17f + row * 0.05f, 0.11f + row * 0.035f, 0.07f + row * 0.02f, 1);
            p.fillRectangle(70, 40 + row * 42, ROOM_W - 140, 36);
            p.setColor(0.30f, 0.20f, 0.12f, 1);
            p.fillRectangle(70, 40 + row * 42, ROOM_W - 140, 5);
        }
        for (int i = 0; i < 60; i++) {
            p.setColor(0, 0, 0, 0.05f);
            p.fillRectangle(0, 0, 60 - i, ROOM_H);
            p.fillRectangle(ROOM_W - 60 + i, 0, 60 - i, ROOM_H);
            p.fillRectangle(0, ROOM_H - 60 + i, ROOM_W, 60 - i);
        }
        return p;
    }

    private static TextureArray loadPeople(String resources) {
        TextureArray array = new TextureArray(CELL_W, CELL_H, FRAMES * 6, false);
        List<CompletableFuture<Pixmap>> cells = new ArrayList<>(FRAMES * 6);
        for (String character : CHARACTERS) {
            String dir = resources + "/lobby/characters/" + character + "/";
            for (int f = 0; f < IDLE; f++) cells.add(cell(dir + "idle", f * 2));
            for (String walk : WALKS) for (int f = 0; f < WALK; f++) cells.add(cell(dir + walk, f));
        }
        for (int i = 0; i < cells.size(); i++) array.upload(i, 0, 0, cells.get(i).join());
        array.finish();
        return array;
    }

    /** Decodes a frame off the render thread, stands it on the bottom centre of its cell and premultiplies it. */
    private static CompletableFuture<Pixmap> cell(String dir, int frame) {
        FileHandle file = Gdx.files.absolute(String.format("%s/%03d.png", dir, frame));
        return CompletableFuture.supplyAsync(() -> {
            Pixmap out = new Pixmap(CELL_W, CELL_H, Pixmap.Format.RGBA8888);
            out.setBlending(Pixmap.Blending.None);
            if (!file.exists()) return out;
            Pixmap in = new Pixmap(file);
            out.drawPixmap(in, (CELL_W - in.getWidth()) / 2, CELL_H - in.getHeight() - 1);
            in.dispose();
            ByteBuffer px = out.getPixels();
            for (int i = 0; i < CELL_W * CELL_H * 4; i += 4) {
                int a = px.get(i + 3) & 255;
                for (int c = 0; c < 3; c++) px.put(i + c, (byte) ((px.get(i + c) & 255) * a / 255));
            }
            return out;
        });
    }

    // ------------------------------------------------------------------------------- geometry

    private static final class Builder {
        final FloatArray v = new FloatArray();
        final ShortArray idx = new ShortArray();

        void quad(Vector3 a, Vector3 b, Vector3 c, Vector3 d, Vector3 n, float u0, float v0, float u1, float v1, float kind, float layer, float seed) {
            int first = v.size / STRIDE;
            Vector3[] p = {a, b, c, d};
            float[][] uv = {{u0, v1}, {u1, v1}, {u1, v0}, {u0, v0}};
            for (int i = 0; i < 4; i++) {
                v.addAll(p[i].x, p[i].y, p[i].z, n.x);
                v.addAll(n.y, n.z, uv[i][0], uv[i][1]);
                v.addAll(kind, layer, seed, 0);
            }
            for (int i : new int[]{0, 1, 2, 0, 2, 3}) idx.add(first + i);
        }

        void floor(float x0, float z0, float x1, float z1, float y, float u0, float v0, float u1, float v1, float kind, float layer) {
            quad(new Vector3(x0, y, z1), new Vector3(x1, y, z1), new Vector3(x1, y, z0), new Vector3(x0, y, z0),
                    Vector3.Y, u0, v0, u1, v1, kind, layer, 0);
        }

        void box(float x0, float y0, float z0, float x1, float y1, float z1, float kind, float seed) {
            Vector3 a = new Vector3(x0, y0, z1), b = new Vector3(x1, y0, z1), c = new Vector3(x1, y1, z1), d = new Vector3(x0, y1, z1);
            Vector3 e = new Vector3(x0, y0, z0), f = new Vector3(x1, y0, z0), g = new Vector3(x1, y1, z0), h = new Vector3(x0, y1, z0);
            quad(d, c, g, h, Vector3.Y, 0, 0, 1, 1, kind, 0, seed);
            quad(a, b, c, d, new Vector3(0, 0, 1), 0, 0, 1, 1, kind, 0, seed);
            quad(f, e, h, g, new Vector3(0, 0, -1), 0, 0, 1, 1, kind, 0, seed);
            quad(b, f, g, c, Vector3.X, 0, 0, 1, 1, kind, 0, seed);
            quad(e, a, d, h, new Vector3(-1, 0, 0), 0, 0, 1, 1, kind, 0, seed);
        }

        Mesh mesh(VertexAttribute... attributes) {
            Mesh m = new Mesh(true, v.size / STRIDE, idx.size, attributes);
            m.setVertices(v.toArray());
            m.setIndices(idx.toArray());
            return m;
        }
    }

    private Mesh buildBoard(Board board) {
        Builder b = new Builder();
        for (Board.Room r : board.rooms) {
            float x0 = r.x, z0 = r.y, x1 = r.x + r.w, z1 = r.y + r.h;
            wall(b, r, Board.Side.TOP, x0, x1, z0);
            wall(b, r, Board.Side.BOTTOM, x0, x1, z1);
            wall(b, r, Board.Side.LEFT, z0, z1, x0);
            wall(b, r, Board.Side.RIGHT, z0, z1, x1);
            int seed = r.index * 4;
            for (float x : new float[]{x0, x1}) {
                for (float z : new float[]{z0, z1}) {
                    b.box(x - 0.13f, 0, z - 0.13f, x + 0.13f, 0.62f, z + 0.13f, 2, 0);
                    b.box(x - 0.16f, 0.62f, z - 0.16f, x + 0.16f, 0.67f, z + 0.16f, 5, 0);
                    b.box(x - 0.07f, 0.67f, z - 0.07f, x + 0.07f, 0.84f, z + 0.07f, 3, seed++);
                    b.box(x - 0.10f, 0.84f, z - 0.10f, x + 0.10f, 0.88f, z + 0.10f, 5, 0);
                }
            }
        }
        // Board edge, brass rim and the table under it.
        float w = Board.W, h = Board.H, e = 0.35f;
        b.box(-e, -0.4f, -e, w + e, -0.02f, 0, 2, 0);
        b.box(-e, -0.4f, h, w + e, -0.02f, h + e, 2, 0);
        b.box(-e, -0.4f, 0, 0, -0.02f, h, 2, 0);
        b.box(w, -0.4f, 0, w + e, -0.02f, h, 2, 0);
        b.box(-0.09f, -0.02f, -0.09f, w + 0.09f, 0.04f, 0, 5, 0);
        b.box(-0.09f, -0.02f, h, w + 0.09f, 0.04f, h + 0.09f, 5, 0);
        b.box(-0.09f, -0.02f, 0, 0, 0.04f, h, 5, 0);
        b.box(w, -0.02f, 0, w + 0.09f, 0.04f, h, 5, 0);
        wallIndices = b.idx.size;
        for (int z = 0; z < Board.H; z++) {
            for (int x = 0; x < Board.W; x++) {
                if (!board.isCorridor(x, z)) continue;
                int turn = (x * 5 + z * 3) % 2;
                b.floor(x, z, x + 1, z + 1, 0, turn, 0, 1 - turn, 1, 0, (x * 7 + z * 13) % 6);
            }
        }
        float crop = (1 - (5f / 4f) / (ROOM_W / (float) ROOM_H)) / 2;
        for (Board.Room r : board.rooms) {
            b.floor(r.x, r.y, r.x + r.w, r.y + r.h, 0, crop, 0, 1 - crop, 1, 1, r.index);
        }
        b.floor(-45, -45, w + 45, h + 45, -0.4f, 0, 0, 1, 1, 4, 0);
        return b.mesh(new VertexAttribute(Usage.Position, 3, "a_position"), new VertexAttribute(Usage.Normal, 3, "a_normal"),
                new VertexAttribute(Usage.TextureCoordinates, 2, "a_uv"), new VertexAttribute(Usage.Generic, 4, "a_mat"));
    }

    /** A low wall along one side, open where there is a door, with a brass post at each jamb. */
    private static void wall(Builder b, Board.Room r, Board.Side side, float from, float to, float at) {
        boolean alongX = side == Board.Side.TOP || side == Board.Side.BOTTOM;
        float gap = -1;
        for (Board.Door d : r.doors) if (d.side() == side) gap = (alongX ? d.insideX() : d.insideY()) + 0.5f;
        float height = side == Board.Side.TOP ? 0.46f : 0.30f, t = 0.075f;
        if (gap < 0) {
            strip(b, alongX, from, to, at, t, 0, height, 2);
            return;
        }
        strip(b, alongX, from, gap - 0.42f, at, t, 0, height, 2);
        strip(b, alongX, gap + 0.42f, to, at, t, 0, height, 2);
        strip(b, alongX, gap - 0.47f, gap - 0.39f, at, 0.10f, 0, height + 0.10f, 5);
        strip(b, alongX, gap + 0.39f, gap + 0.47f, at, 0.10f, 0, height + 0.10f, 5);
        strip(b, alongX, gap - 0.39f, gap + 0.39f, at, 0.05f, 0, 0.012f, 5);
    }

    private static void strip(Builder b, boolean alongX, float from, float to, float at, float t, float y0, float y1, float kind) {
        if (alongX) b.box(from, y0, at - t, to, y1, at + t, kind, 0);
        else b.box(at - t, y0, from, at + t, y1, to, kind, 0);
    }

    /** Unit cube whose opposite faces add up to seven: up 1, south 2, east 3, west 4, north 5, down 6. */
    private static Mesh buildDie() {
        float[] v = new float[6 * 6 * 9];
        Vector3[] normals = {new Vector3(0, 1, 0), new Vector3(0, 0, 1), new Vector3(1, 0, 0),
                new Vector3(-1, 0, 0), new Vector3(0, 0, -1), new Vector3(0, -1, 0)};
        int o = 0;
        for (int f = 0; f < 6; f++) {
            Vector3 n = normals[f], s = new Vector3(n.y, n.z, n.x), t = new Vector3(n).crs(s);
            for (int c : new int[]{0, 1, 2, 0, 2, 3}) {
                float u = c == 1 || c == 2 ? 1 : 0, w = c >= 2 ? 1 : 0;
                v[o++] = n.x * 0.5f + s.x * (u - 0.5f) + t.x * (w - 0.5f);
                v[o++] = n.y * 0.5f + s.y * (u - 0.5f) + t.y * (w - 0.5f);
                v[o++] = n.z * 0.5f + s.z * (u - 0.5f) + t.z * (w - 0.5f);
                v[o++] = n.x;
                v[o++] = n.y;
                v[o++] = n.z;
                v[o++] = u;
                v[o++] = w;
                v[o++] = f + 1;
            }
        }
        Mesh m = new Mesh(true, 36, 0, new VertexAttribute(Usage.Position, 3, "a_position"), new VertexAttribute(Usage.Normal, 3, "a_normal"),
                new VertexAttribute(Usage.TextureCoordinates, 2, "a_uv"), new VertexAttribute(Usage.Generic, 1, "a_face"));
        m.setVertices(v);
        return m;
    }

    private static Mesh buildBeam() {
        int sides = 32;
        float[] v = new float[sides * 6 * 3];
        int o = 0;
        for (int i = 0; i < sides; i++) {
            float a = MathUtils.PI2 * i / sides, b = MathUtils.PI2 * (i + 1) / sides;
            float[][] p = {{a, 0}, {b, 0}, {b, 1}, {a, 0}, {b, 1}, {a, 1}};
            for (float[] q : p) {
                float radius = MathUtils.lerp(0.95f, 0.16f, q[1]);
                v[o++] = MathUtils.cos(q[0]) * radius;
                v[o++] = q[1] * 5;
                v[o++] = MathUtils.sin(q[0]) * radius;
            }
        }
        Mesh m = new Mesh(true, sides * 6, 0, new VertexAttribute(Usage.Position, 3, "a_position"));
        m.setVertices(v);
        return m;
    }

    private static Mesh buildDust(int count) {
        Random rnd = new Random(3);
        float[] v = new float[count * 4];
        for (int i = 0; i < v.length; i++) v[i] = rnd.nextFloat();
        Mesh m = new Mesh(true, count, 0, new VertexAttribute(Usage.Generic, 4, "a_seed"));
        m.setVertices(v);
        return m;
    }

    // ------------------------------------------------------------------------------- disposal

    private void disposeTargets() {
        for (Target t : new Target[]{scene, resolved, mirror, picture}) if (t != null) t.dispose();
        for (int i = 0; i < BLOOM; i++) {
            if (downs[i] != null) downs[i].dispose();
            if (ups[i] != null) ups[i].dispose();
        }
    }

    @Override
    public void dispose() {
        disposeTargets();
        for (Disposable d : new Disposable[]{shadow, marble, rooms, sprites, building, quad, die, beam, dust, screen,
                world, depth, person, dieShader, beamShader, dustShader, down, up, grade, copy, pack}) d.dispose();
        Gdx.gl.glDeleteTexture(marks);
    }
}
