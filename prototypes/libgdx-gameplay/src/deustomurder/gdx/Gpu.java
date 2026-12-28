package deustomurder.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.Disposable;

/** The few OpenGL 3.3 objects libGDX does not wrap: texture arrays and HDR or multisampled targets. */
final class Gpu {
    static final int HDR = 0x8C3A /* R11F_G11F_B10F */, RGBA8 = 0x8058, HALF_FLOAT = 0x140B, POINT_SIZE = 0x8642;

    private Gpu() {
    }

    /** Lets libGDX's own shaders compile in a core profile. Call once before creating any batch. */
    static void useCoreProfileShaders() {
        ShaderProgram.pedantic = false;
        ShaderProgram.prependVertexCode = "#version 330 core\n#define attribute in\n#define varying out\n";
        ShaderProgram.prependFragmentCode = "#version 330 core\n#define varying in\n#define texture2D texture\n"
                + "#define gl_FragColor fragColor\nout vec4 fragColor;\n";
    }

    static ShaderProgram shader(String name, String vertex, String fragment) {
        ShaderProgram program = new ShaderProgram(vertex, fragment);
        if (!program.isCompiled()) throw new IllegalStateException("Shader " + name + ": " + program.getLog());
        return program;
    }

    static void bind(int unit, int target, int texture) {
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0 + unit);
        Gdx.gl.glBindTexture(target, texture);
    }

    static Mesh fullscreenTriangle() {
        Mesh mesh = new Mesh(true, 3, 0, new VertexAttribute(Usage.Position, 2, "a_position"));
        mesh.setVertices(new float[]{-1, -1, 3, -1, -1, 3});
        return mesh;
    }

    /** Same-size RGBA layers sampled in one draw call. */
    static final class TextureArray implements Disposable {
        final int id, width, height, layers;

        TextureArray(int width, int height, int layers, boolean repeat) {
            this.width = width;
            this.height = height;
            this.layers = layers;
            id = Gdx.gl.glGenTexture();
            GL30 gl = Gdx.gl30;
            gl.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, id);
            gl.glTexImage3D(GL30.GL_TEXTURE_2D_ARRAY, 0, RGBA8, width, height, layers, 0,
                    GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, null);
            int wrap = repeat ? GL20.GL_REPEAT : GL20.GL_CLAMP_TO_EDGE;
            gl.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL20.GL_TEXTURE_WRAP_S, wrap);
            gl.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL20.GL_TEXTURE_WRAP_T, wrap);
            gl.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_LINEAR_MIPMAP_LINEAR);
            gl.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_LINEAR);
            gl.glTexParameterf(GL30.GL_TEXTURE_2D_ARRAY, GL20.GL_TEXTURE_MAX_ANISOTROPY_EXT, 8);
        }

        /** Copies an RGBA8888 pixmap into a layer at (x, y) and disposes it. */
        void upload(int layer, int x, int y, Pixmap pixels) {
            Gdx.gl.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, id);
            Gdx.gl.glPixelStorei(GL20.GL_UNPACK_ALIGNMENT, 1);
            Gdx.gl30.glTexSubImage3D(GL30.GL_TEXTURE_2D_ARRAY, 0, x, y, layer, pixels.getWidth(), pixels.getHeight(), 1,
                    GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, pixels.getPixels());
            pixels.dispose();
        }

        void finish() {
            Gdx.gl.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, id);
            Gdx.gl.glGenerateMipmap(GL30.GL_TEXTURE_2D_ARRAY);
        }

        @Override
        public void dispose() {
            Gdx.gl.glDeleteTexture(id);
        }
    }

    /** A colour target, optionally multisampled and with depth, or a depth-only shadow map. */
    static final class Target implements Disposable {
        final int width, height, fbo;
        final int texture;
        private int colorBuffer, depthBuffer;

        private Target(int width, int height, int fbo, int texture) {
            this.width = width;
            this.height = height;
            this.fbo = fbo;
            this.texture = texture;
        }

        static Target color(int width, int height, int format, boolean depth) {
            GL30 gl = Gdx.gl30;
            int texture = gl.glGenTexture(), fbo = gl.glGenFramebuffer();
            gl.glBindTexture(GL20.GL_TEXTURE_2D, texture);
            gl.glTexImage2D(GL20.GL_TEXTURE_2D, 0, format, width, height, 0, format == HDR ? GL20.GL_RGB : GL20.GL_RGBA,
                    format == HDR ? HALF_FLOAT : GL20.GL_UNSIGNED_BYTE, null);
            sampling(GL20.GL_LINEAR);
            gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, fbo);
            gl.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, GL20.GL_TEXTURE_2D, texture, 0);
            Target t = new Target(width, height, fbo, texture);
            if (depth) t.attachDepth(0);
            return t.checked();
        }

        static Target multisampled(int width, int height, int format, int samples) {
            GL30 gl = Gdx.gl30;
            Target t = new Target(width, height, gl.glGenFramebuffer(), 0);
            gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, t.fbo);
            t.colorBuffer = gl.glGenRenderbuffer();
            gl.glBindRenderbuffer(GL20.GL_RENDERBUFFER, t.colorBuffer);
            gl.glRenderbufferStorageMultisample(GL20.GL_RENDERBUFFER, samples, format, width, height);
            gl.glFramebufferRenderbuffer(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, GL20.GL_RENDERBUFFER, t.colorBuffer);
            t.attachDepth(samples);
            return t.checked();
        }

        static Target shadowMap(int size) {
            GL30 gl = Gdx.gl30;
            int texture = gl.glGenTexture(), fbo = gl.glGenFramebuffer();
            gl.glBindTexture(GL20.GL_TEXTURE_2D, texture);
            gl.glTexImage2D(GL20.GL_TEXTURE_2D, 0, GL30.GL_DEPTH_COMPONENT24, size, size, 0,
                    GL20.GL_DEPTH_COMPONENT, GL20.GL_UNSIGNED_INT, null);
            sampling(GL20.GL_LINEAR);
            gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL30.GL_TEXTURE_COMPARE_MODE, GL30.GL_COMPARE_REF_TO_TEXTURE);
            gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL30.GL_TEXTURE_COMPARE_FUNC, GL20.GL_LEQUAL);
            gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, fbo);
            gl.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_DEPTH_ATTACHMENT, GL20.GL_TEXTURE_2D, texture, 0);
            java.nio.IntBuffer none = BufferUtils.newIntBuffer(1);
            none.put(0).flip();
            gl.glDrawBuffers(1, none);
            gl.glReadBuffer(0);
            return new Target(size, size, fbo, texture).checked();
        }

        private static void sampling(int filter) {
            for (int p : new int[]{GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_TEXTURE_MAG_FILTER}) {
                Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, p, filter);
            }
            Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_S, GL20.GL_CLAMP_TO_EDGE);
            Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_T, GL20.GL_CLAMP_TO_EDGE);
        }

        private void attachDepth(int samples) {
            GL30 gl = Gdx.gl30;
            depthBuffer = gl.glGenRenderbuffer();
            gl.glBindRenderbuffer(GL20.GL_RENDERBUFFER, depthBuffer);
            gl.glRenderbufferStorageMultisample(GL20.GL_RENDERBUFFER, samples, GL30.GL_DEPTH_COMPONENT24, width, height);
            gl.glFramebufferRenderbuffer(GL20.GL_FRAMEBUFFER, GL20.GL_DEPTH_ATTACHMENT, GL20.GL_RENDERBUFFER, depthBuffer);
        }

        private Target checked() {
            int status = Gdx.gl.glCheckFramebufferStatus(GL20.GL_FRAMEBUFFER);
            if (status != GL20.GL_FRAMEBUFFER_COMPLETE) throw new IllegalStateException("Framebuffer incompleto: " + status);
            Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0);
            return this;
        }

        void begin() {
            Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, fbo);
            Gdx.gl.glViewport(0, 0, width, height);
        }

        void resolveTo(Target other) {
            GL30 gl = Gdx.gl30;
            gl.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);
            gl.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, other.fbo);
            gl.glBlitFramebuffer(0, 0, width, height, 0, 0, other.width, other.height, GL20.GL_COLOR_BUFFER_BIT, GL20.GL_NEAREST);
        }

        @Override
        public void dispose() {
            Gdx.gl.glDeleteFramebuffer(fbo);
            if (texture != 0) Gdx.gl.glDeleteTexture(texture);
            if (colorBuffer != 0) Gdx.gl.glDeleteRenderbuffer(colorBuffer);
            if (depthBuffer != 0) Gdx.gl.glDeleteRenderbuffer(depthBuffer);
        }
    }
}
