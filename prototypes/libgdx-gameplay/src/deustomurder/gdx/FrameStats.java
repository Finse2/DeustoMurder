package deustomurder.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;

import java.util.Arrays;

/** Real frame times for --bench. The first second is discarded as warm-up. */
final class FrameStats {
    private final float limit;
    private final long[] nanos = new long[2_000_000];
    private int count;
    private long last, start;

    FrameStats(float seconds) {
        limit = seconds;
    }

    /** Call once per frame; returns true when the run is over. */
    boolean frame() {
        long now = System.nanoTime();
        if (start == 0) start = now;
        double elapsed = (now - start) / 1e9;
        if (elapsed > 1 && count < nanos.length) nanos[count++] = now - last;
        last = now;
        return elapsed > limit + 1;
    }

    void print(int width, int height, int drawCalls) {
        long[] t = Arrays.copyOf(nanos, count);
        Arrays.sort(t);
        long total = 0, slow = 0;
        for (long n : t) total += n;
        int worst = Math.max(1, count / 100);
        for (int i = count - worst; i < count; i++) slow += t[i];
        System.out.printf("GPU: %s%n", Gdx.gl.glGetString(GL20.GL_RENDERER));
        System.out.printf("Resolución: %dx%d · fotogramas: %d · llamadas de dibujo: %d%n", width, height, count, drawCalls);
        System.out.printf("FPS medios: %.0f · 1%% más lento: %.0f · mediana: %.2f ms · p99: %.2f ms · peor: %.2f ms%n",
                count / (total / 1e9), worst / (slow / 1e9), t[count / 2] / 1e6, t[count * 99 / 100] / 1e6, t[count - 1] / 1e6);
    }
}
