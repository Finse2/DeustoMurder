package deustomurder.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.Disposable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Writes every frame as raw I420; the colour conversion runs on the GPU. */
final class Recorder implements Disposable {
    private final Gpu.Target packed;
    private final ByteBuffer pixels;
    private final FileChannel out;
    int frames;

    Recorder(Path file, int width, int height) {
        packed = Gpu.Target.color(width / 4, height * 3 / 2, Gpu.RGBA8, false);
        pixels = BufferUtils.newByteBuffer(width * height * 3 / 2);
        try {
            out = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void frame(World3D world) {
        world.packInto(packed);
        pixels.clear();
        Gdx.gl.glPixelStorei(GL20.GL_PACK_ALIGNMENT, 1);
        Gdx.gl.glReadPixels(0, 0, packed.width, packed.height, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, pixels);
        try {
            while (pixels.hasRemaining()) out.write(pixels);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        frames++;
    }

    @Override
    public void dispose() {
        packed.dispose();
        try {
            out.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
