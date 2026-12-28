package deustomurder.gdx;

/** GLSL 3.30 sources. The #version line is added by Gpu.useCoreProfileShaders. */
final class Shaders {
    private Shaders() {
    }

    private static final String COMMON = """
            vec3 lin(vec3 c) { return pow(c, vec3(2.2)); }
            float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
            float noise(vec2 p) {
                vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
            }
            """;

    private static final String LIGHTS = """
            uniform vec3 u_lampPos[9];
            uniform vec3 u_lampCol[9];
            uniform vec4 u_spot;
            vec3 lampLight(vec3 pos, vec3 n, float wrap) {
                vec3 sum = vec3(0.0);
                // Rooms are 7x6 tiles apart and a lamp reaches less than 5, so only the four nearest can matter.
                ivec2 cell = clamp(ivec2(floor((pos.xz - vec2(3.5, 3.0)) / vec2(7.0, 6.0))), ivec2(0), ivec2(1));
                for (int k = 0; k < 4; k++) {
                    int i = (cell.y + (k >> 1)) * 3 + cell.x + (k & 1);
                    vec3 d = u_lampPos[i] - pos;
                    float r2 = dot(d, d);
                    float window = clamp(1.0 - r2 * r2 / 500.0, 0.0, 1.0);
                    float ndl = clamp((dot(n, d) * inversesqrt(r2) + wrap) / (1.0 + wrap), 0.0, 1.0);
                    sum += u_lampCol[i] * ndl * window * window / (1.0 + 0.55 * r2);
                }
                return sum;
            }
            float spotLight(vec3 pos) {
                return u_spot.w * smoothstep(1.7, 0.35, length(pos.xz - u_spot.xz));
            }
            """;

    static final String WORLD_VS = """
            in vec3 a_position; in vec3 a_normal; in vec2 a_uv; in vec4 a_mat;
            uniform mat4 u_vp, u_shadowVp;
            uniform float u_mirror;
            out vec3 v_pos, v_n; out vec2 v_uv; flat out vec4 v_mat; out vec3 v_shadow;
            void main() {
                v_pos = a_position; v_n = a_normal; v_uv = a_uv; v_mat = a_mat;
                v_shadow = (u_shadowVp * vec4(a_position + a_normal * 0.03, 1.0)).xyz * 0.5 + 0.5;
                gl_Position = u_vp * vec4(a_position * vec3(1.0, u_mirror, 1.0), 1.0);
            }
            """;

    /** Materials: 0 marble, 1 room floor, 2 stone, 3 lantern flame, 4 table, 5 brass. */
    static final String WORLD_FS = COMMON + LIGHTS + """
            in vec3 v_pos, v_n; in vec2 v_uv; flat in vec4 v_mat; in vec3 v_shadow;
            uniform sampler2DArray u_marble, u_rooms;
            uniform sampler2DShadow u_shadow;
            uniform sampler2D u_reflect, u_mark;
            uniform vec3 u_eye, u_moonDir;
            uniform vec2 u_screen;
            uniform vec4 u_hover, u_people[6];
            uniform vec3 u_peopleCol[6];
            uniform float u_time, u_markTime;
            const vec3 GOLD = vec3(1.0, 0.50, 0.09);

            float moonShadow() {
                // Four bilinear comparisons cover sixteen texels.
                vec3 p = vec3(v_shadow.xy, v_shadow.z - 0.0012);
                const vec2 o = vec2(0.9, -0.9) / 2048.0;
                return (texture(u_shadow, p + vec3(o.xx, 0.0)) + texture(u_shadow, p + vec3(o.xy, 0.0))
                      + texture(u_shadow, p + vec3(o.yx, 0.0)) + texture(u_shadow, p + vec3(o.yy, 0.0))) * 0.25;
            }

            void main() {
                int kind = int(v_mat.x + 0.5);
                vec3 n = normalize(v_n), V = normalize(u_eye - v_pos), albedo, emit = vec3(0.0);
                float gloss = 0.0;
                vec2 cell = fract(v_pos.xz);
                if (kind == 0) {
                    albedo = lin(texture(u_marble, vec3(v_uv, v_mat.y)).rgb) * vec3(0.50, 0.49, 0.52);
                    float edge = min(min(cell.x, 1.0 - cell.x), min(cell.y, 1.0 - cell.y));
                    albedo *= mix(0.25, 1.0, smoothstep(0.004, 0.028, edge));
                    gloss = smoothstep(0.01, 0.04, edge);
                } else if (kind == 1) {
                    albedo = lin(texture(u_rooms, vec3(v_uv, v_mat.y)).rgb) * 1.15;
                } else if (kind == 2) {
                    vec2 q = abs(n.y) > 0.5 ? v_pos.xz : vec2(v_pos.x + v_pos.z, v_pos.y);
                    float g = noise(q * 9.0) * 0.5 + noise(q * 31.0) * 0.5;
                    albedo = mix(vec3(0.13, 0.095, 0.07), vec3(0.30, 0.225, 0.16), g) * (abs(n.y) > 0.5 ? 1.25 : 0.8);
                } else if (kind == 3) {
                    albedo = vec3(0.0);
                    float flicker = 0.85 + 0.15 * sin(u_time * 9.0 + v_mat.z * 7.0) * sin(u_time * 5.3 + v_mat.z * 3.0);
                    emit = vec3(1.0, 0.50, 0.16) * 5.0 * flicker;
                } else if (kind == 4) {
                    float grain = noise(vec2(v_pos.x * 0.35, v_pos.z * 7.0)) * 0.6 + noise(vec2(v_pos.x * 2.0, v_pos.z * 40.0)) * 0.4;
                    float plank = smoothstep(0.0, 0.03, abs(fract(v_pos.z / 3.0) - 0.5) - 0.0);
                    albedo = mix(vec3(0.030, 0.016, 0.010), vec3(0.085, 0.045, 0.024), grain) * mix(0.4, 1.0, plank);
                } else {
                    albedo = vec3(0.55, 0.36, 0.12); gloss = 0.5;
                }

                float shadow = moonShadow();
                float ndl = max(dot(n, u_moonDir), 0.0);
                vec3 moon = vec3(0.36, 0.48, 0.86) * 0.85;
                vec3 light = mix(vec3(0.030, 0.032, 0.045), vec3(0.085, 0.10, 0.16), n.y * 0.5 + 0.5);
                light += moon * ndl * shadow + lampLight(v_pos, n, 0.25);
                light += vec3(1.0, 0.76, 0.46) * 0.75 * spotLight(v_pos) * max(n.y, 0.25);

                vec3 rings = vec3(0.0);
                if (n.y > 0.5 && v_pos.y < 0.05 && kind <= 1) {
                    for (int i = 0; i < 6; i++) {
                        vec2 d = v_pos.xz - u_people[i].xy;
                        float r = length(d);
                        if (r > 1.0) continue;
                        light *= mix(1.0, smoothstep(0.02, 0.42, r), 0.75 * u_people[i].z);
                        float ring = smoothstep(0.035, 0.012, abs(r - 0.37)), active_ = u_people[i].w;
                        float dash = smoothstep(0.2, 0.4, abs(sin(atan(d.y, d.x) * 4.0 + u_time * 1.6)));
                        rings += u_peopleCol[i] * u_people[i].z * (ring * mix(0.45, 1.5, active_)
                                + active_ * dash * 1.0 * smoothstep(0.03, 0.01, abs(r - 0.47 - 0.02 * sin(u_time * 4.0))));
                    }
                }

                vec3 color = albedo * light;
                if (kind == 0) {
                    vec2 wobble = (vec2(noise(v_pos.xz * 5.0), noise(v_pos.xz * 5.0 + 9.0)) - 0.5) * 0.006;
                    vec3 mirror = texture(u_reflect, gl_FragCoord.xy / u_screen + wobble).rgb;
                    float fresnel = 0.16 + 0.55 * pow(1.0 - max(dot(n, V), 0.0), 3.0);
                    color += mirror * fresnel * gloss;
                }
                if (gloss > 0.0) {
                    vec3 h = normalize(V + u_moonDir);
                    color += moon * shadow * pow(max(dot(n, h), 0.0), 90.0) * 0.55 * gloss;
                }

                if (kind <= 1 && u_markTime >= 0.0) {
                    float dist = texelFetch(u_mark, ivec2(floor(v_pos.xz)), 0).r * 255.0;
                    if (dist > 0.5) {
                        float wave = smoothstep(dist - 1.0, dist + 0.5, u_markTime * 16.0);
                        float front = exp(-pow(u_markTime * 16.0 - dist - 1.0, 2.0) * 0.5);
                        vec2 b = kind == 0 ? abs(cell - 0.5) * 2.0 : abs(v_uv - 0.5) * 2.0;
                        float edge = max(b.x, b.y);
                        float frame = kind == 0 ? smoothstep(0.70, 0.76, edge) * smoothstep(0.90, 0.84, edge) : smoothstep(0.86, 0.90, edge);
                        float fill = kind == 0 ? 0.10 * smoothstep(0.90, 0.84, edge) : 0.05;
                        emit += GOLD * wave * (frame * (0.42 + 0.16 * sin(u_time * 4.0 - dist * 0.5)) + fill * 0.6 + front * 0.5);
                    }
                    vec2 inside = step(u_hover.xy, v_pos.xz) * step(v_pos.xz, u_hover.zw);
                    emit += GOLD * 0.55 * inside.x * inside.y;
                }
                fragColor = vec4(color + emit + rings, 1.0);
            }
            """;

    static final String DEPTH_VS = """
            in vec3 a_position;
            uniform mat4 u_vp, u_model;
            void main() { gl_Position = u_vp * u_model * vec4(a_position, 1.0); }
            """;
    static final String DEPTH_FS = "void main() { fragColor = vec4(1.0); }\n";

    static final String PERSON_VS = """
            in vec2 a_position;
            uniform mat4 u_vp;
            uniform vec3 u_foot, u_right, u_up;
            uniform vec2 u_size;
            uniform float u_mirror;
            out vec2 v_uv; out vec3 v_pos;
            void main() {
                v_uv = vec2(a_position.x + 0.5, 1.0 - a_position.y);
                v_pos = u_foot + u_right * a_position.x * u_size.x + u_up * a_position.y * u_size.y;
                gl_Position = u_vp * vec4(v_pos * vec3(1.0, u_mirror, 1.0), 1.0);
            }
            """;
    static final String PERSON_FS = COMMON + LIGHTS + """
            in vec2 v_uv; in vec3 v_pos;
            uniform sampler2DArray u_people;
            uniform vec3 u_layers, u_rim, u_facing, u_right;
            uniform float u_dissolve, u_shadowPass, u_active;
            float alphaAt(vec2 uv) { return texture(u_people, vec3(uv, u_layers.x)).a; }
            void main() {
                vec4 a = texture(u_people, vec3(v_uv, u_layers.x)), b = texture(u_people, vec3(v_uv, u_layers.y));
                vec4 c = mix(a, b, u_layers.z);
                float grain = noise(v_uv * vec2(22.0, 44.0)) * 0.7 + (1.0 - v_uv.y) * 0.3;
                float burn = grain - u_dissolve * 1.15;
                if (c.a < (u_shadowPass > 0.5 ? 0.5 : 0.04) || burn < -0.02) discard;
                vec3 albedo = lin(c.rgb / max(c.a, 0.01)) * 2.1 + 0.006;
                vec3 n = normalize(u_facing + u_right * (v_uv.x - 0.5) * 2.2 + vec3(0.0, 0.25, 0.0));
                vec3 light = vec3(0.17, 0.19, 0.26) + lampLight(v_pos, n, 0.6) * 0.8 + vec3(1.0, 0.80, 0.55) * spotLight(v_pos) * 0.55;
                light += vec3(0.36, 0.48, 0.86) * max(dot(n, normalize(vec3(-0.5, 0.8, -0.2))), 0.0) * 0.8;
                float left = 1.0 - alphaAt(v_uv + vec2(-0.035, -0.006)), top = 1.0 - alphaAt(v_uv + vec2(0.012, -0.014));
                vec3 rim = mix(vec3(0.30, 0.42, 0.75), u_rim, 0.65) * clamp(left + top * 0.8, 0.0, 1.0) * mix(0.25, 0.55, u_active);
                vec3 color = albedo * light + rim;
                color += vec3(1.0, 0.5, 0.12) * 6.0 * smoothstep(0.10, 0.0, burn) * step(0.001, u_dissolve);
                fragColor = vec4(color * c.a, c.a);
            }
            """;

    static final String DIE_VS = """
            in vec3 a_position; in vec3 a_normal; in vec2 a_uv; in float a_face;
            uniform mat4 u_vp, u_model;
            uniform float u_mirror;
            out vec3 v_pos, v_n; out vec2 v_uv; flat out float v_face;
            void main() {
                vec4 p = u_model * vec4(a_position, 1.0);
                v_pos = p.xyz; v_n = mat3(u_model) * a_normal; v_uv = a_uv; v_face = a_face;
                gl_Position = u_vp * vec4(p.xyz * vec3(1.0, u_mirror, 1.0), 1.0);
            }
            """;
    static final String DIE_FS = LIGHTS + """
            in vec3 v_pos, v_n; in vec2 v_uv; flat in float v_face;
            uniform vec3 u_eye;
            float pip(vec2 at) { return smoothstep(0.105, 0.085, length(v_uv - at)); }
            void main() {
                int f = int(v_face + 0.5);
                float l = 0.24, h = 0.76, p = 0.0;
                if (f % 2 == 1) p += pip(vec2(0.5));
                if (f >= 2) p += pip(vec2(l, l)) + pip(vec2(h, h));
                if (f >= 4) p += pip(vec2(l, h)) + pip(vec2(h, l));
                if (f == 6) p += pip(vec2(l, 0.5)) + pip(vec2(h, 0.5));
                vec3 n = normalize(v_n), V = normalize(u_eye - v_pos);
                vec2 e = abs(v_uv - 0.5) * 2.0;
                float bevel = smoothstep(0.86, 1.0, max(e.x, e.y));
                vec3 ink = f == 1 ? vec3(0.55, 0.02, 0.02) : vec3(0.02);
                vec3 albedo = mix(vec3(0.82, 0.76, 0.64), ink, clamp(p, 0.0, 1.0));
                vec3 light = vec3(0.20, 0.22, 0.30) + lampLight(v_pos, n, 0.4) + vec3(1.0, 0.85, 0.62) * (0.35 + 0.75 * max(n.y, 0.0));
                float spec = pow(max(dot(n, normalize(V + normalize(vec3(-0.4, 1.0, 0.3)))), 0.0), 40.0);
                fragColor = vec4(albedo * light * (1.0 + 0.35 * bevel) + spec * 0.5, 1.0);
            }
            """;

    /** Light cone over the active detective. */
    static final String BEAM_VS = """
            in vec3 a_position;
            uniform mat4 u_vp; uniform vec3 u_foot;
            out float v_h; out vec3 v_pos, v_n;
            void main() {
                v_h = a_position.y / 5.0;
                v_pos = a_position + vec3(u_foot.x, 0.0, u_foot.z);
                v_n = normalize(vec3(a_position.x, 0.2, a_position.z));
                gl_Position = u_vp * vec4(v_pos, 1.0);
            }
            """;
    static final String BEAM_FS = COMMON + """
            in float v_h; in vec3 v_pos, v_n;
            uniform vec3 u_eye; uniform float u_time, u_power;
            void main() {
                vec3 V = normalize(u_eye - v_pos);
                float soft = pow(abs(dot(normalize(v_n.xz), normalize(V.xz))), 2.5);
                float haze = 0.6 + 0.4 * noise(vec2(v_pos.x + v_pos.z, v_pos.y * 1.5 - u_time * 0.25) * 2.0);
                float a = soft * haze * smoothstep(1.0, 0.35, v_h) * smoothstep(0.0, 0.12, v_h) * u_power;
                fragColor = vec4(vec3(1.0, 0.74, 0.42) * a * 0.10, 0.0);
            }
            """;

    /** Dust motes: positions come from the vertex id, so the CPU does no work for them. */
    static final String DUST_VS = """
            in vec4 a_seed;
            uniform mat4 u_vp; uniform float u_time, u_scale;
            out float v_a;
            void main() {
                float t = u_time * (0.02 + 0.03 * a_seed.w) + a_seed.w;
                vec3 p = vec3(a_seed.x * 25.0 - 2.0 + sin(u_time * 0.3 + a_seed.w * 40.0) * 0.4,
                              fract(a_seed.y + t) * 4.0, a_seed.z * 22.0 - 2.0 + cos(u_time * 0.23 + a_seed.x * 40.0) * 0.4);
                gl_Position = u_vp * vec4(p, 1.0);
                gl_PointSize = clamp(u_scale * (0.018 + 0.03 * a_seed.w) / gl_Position.w, 1.0, 26.0);
                v_a = sin(fract(a_seed.y + t) * 3.14159) * (0.4 + 0.6 * sin(u_time * 1.3 + a_seed.x * 90.0));
            }
            """;
    static final String DUST_FS = """
            in float v_a;
            void main() {
                float d = length(gl_PointCoord - 0.5) * 2.0;
                fragColor = vec4(vec3(1.0, 0.70, 0.38) * max(v_a, 0.0) * smoothstep(1.0, 0.0, d) * 0.40, 0.0);
            }
            """;

    static final String SCREEN_VS = """
            in vec2 a_position; out vec2 v_uv;
            void main() { v_uv = a_position * 0.5 + 0.5; gl_Position = vec4(a_position, 0.0, 1.0); }
            """;
    static final String DOWN_FS = """
            in vec2 v_uv; uniform sampler2D u_tex; uniform vec2 u_texel;
            vec3 s(float x, float y) { return min(texture(u_tex, v_uv + vec2(x, y) * u_texel).rgb, vec3(12.0)); }
            void main() {
                vec3 c = s(0, 0) * 0.125 + (s(-2, -2) + s(2, -2) + s(-2, 2) + s(2, 2)) * 0.03125
                       + (s(0, -2) + s(0, 2) + s(-2, 0) + s(2, 0)) * 0.0625 + (s(-1, -1) + s(1, -1) + s(-1, 1) + s(1, 1)) * 0.125;
                fragColor = vec4(c, 1.0);
            }
            """;
    static final String UP_FS = """
            in vec2 v_uv; uniform sampler2D u_tex, u_base; uniform vec2 u_texel;
            vec3 s(float x, float y) { return texture(u_tex, v_uv + vec2(x, y) * u_texel).rgb; }
            void main() {
                vec3 c = s(0, 0) * 4.0 + (s(-1, 0) + s(1, 0) + s(0, -1) + s(0, 1)) * 2.0 + s(-1, -1) + s(1, -1) + s(-1, 1) + s(1, 1);
                fragColor = vec4(mix(texture(u_base, v_uv).rgb, c / 16.0, 0.62), 1.0);
            }
            """;
    /** Bloom, depth of field towards the top and bottom, filmic curve, vignette and grain. */
    static final String GRADE_FS = COMMON + """
            in vec2 v_uv; uniform sampler2D u_tex, u_bloom, u_blur;
            uniform float u_time, u_fade, u_focus, u_dim;
            vec3 aces(vec3 x) { return clamp(x * (2.51 * x + 0.03) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0); }
            void main() {
                float away = smoothstep(0.24, 0.62, abs(v_uv.y - u_focus));
                vec3 c = mix(texture(u_tex, v_uv).rgb, texture(u_blur, v_uv).rgb, max(away * 0.85, u_dim));
                c = mix(c, texture(u_bloom, v_uv).rgb, 0.13);
                c *= 1.40 * (1.0 - 0.72 * u_dim);
                vec2 q = v_uv - 0.5;
                c *= 1.0 - 0.95 * smoothstep(0.15, 0.95, dot(q, q) * 2.2);
                c = pow(aces(c), vec3(1.0 / 2.2));
                float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
                c = mix(vec3(l), c, 1.10);
                c += (1.0 - l) * vec3(-0.004, 0.002, 0.012) + (fract(52.9829189 * fract(dot(gl_FragCoord.xy + 5.588238 * floor(u_time * 60.0), vec2(0.06711056, 0.00583715)))) - 0.5) * 0.012;
                fragColor = vec4(clamp(c, 0.0, 1.0) * u_fade, 1.0);
            }
            """;
    static final String COPY_FS = "in vec2 v_uv; uniform sampler2D u_tex; void main() { fragColor = vec4(texture(u_tex, v_uv).rgb, 1.0); }\n";

    /** Packs the picture as planar I420 (BT.709, limited range), four bytes per texel, top row first. */
    static final String I420_FS = """
            uniform sampler2D u_tex; uniform ivec2 u_size;
            float value(int x, int y) {
                if (y < u_size.y) {
                    vec3 c = texelFetch(u_tex, ivec2(x, u_size.y - 1 - y), 0).rgb;
                    return (16.0 + 219.0 * dot(c, vec3(0.2126, 0.7152, 0.0722))) / 255.0;
                }
                int r = y - u_size.y, quarter = u_size.y / 4, half_ = u_size.x / 2;
                bool cr = r >= quarter;
                if (cr) r -= quarter;
                int cy = r * 2 + (x >= half_ ? 1 : 0), cx = x % half_;
                vec3 c = textureLod(u_tex, vec2(float(cx * 2 + 1) / float(u_size.x), 1.0 - float(cy * 2 + 1) / float(u_size.y)), 0.0).rgb;
                float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
                return (128.0 + 224.0 * (cr ? (c.r - l) / 1.5748 : (c.b - l) / 1.8556)) / 255.0;
            }
            void main() {
                ivec2 p = ivec2(gl_FragCoord.xy);
                fragColor = vec4(value(p.x * 4, p.y), value(p.x * 4 + 1, p.y), value(p.x * 4 + 2, p.y), value(p.x * 4 + 3, p.y));
            }
            """;
}
