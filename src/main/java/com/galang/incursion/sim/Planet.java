package com.galang.incursion.sim;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.*;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Planet kubus: tiap sisi dibagi 4x4 bongkahan supaya bisa pecah. */
public class Planet {
    static final int N = 32, CHUNK = 8;
    static final float CELL = 3f, R = N * CELL / 2, DEPTH = 6f;

    private record Box(float[] p, int color, float shade) {}
    private static class Piece {
        final List<Box> boxes = new ArrayList<>();
        Vector3f center, axis;
        float speed, spin;
    }

    private final List<Piece> pieces = new ArrayList<>();
    private final long seed;

    public Planet(long seed) {
        this.seed = seed;
        Random rnd = new Random(seed);
        Vector3f[][] faces = {
            {v(1,0,0), v(0,0,1), v(0,1,0)}, {v(-1,0,0), v(0,1,0), v(0,0,1)},
            {v(0,1,0), v(1,0,0), v(0,0,1)}, {v(0,-1,0), v(0,0,1), v(1,0,0)},
            {v(0,0,1), v(0,1,0), v(1,0,0)}, {v(0,0,-1), v(1,0,0), v(0,1,0)}
        };
        for (Vector3f[] f : faces)
            for (int cu = 0; cu < N; cu += CHUNK)
                for (int cv = 0; cv < N; cv += CHUNK) build(f, cu, cv, rnd);
    }

    private static Vector3f v(float x, float y, float z) { return new Vector3f(x, y, z); }

    private static Vector3f at(Vector3f[] f, float a, float b, float h) {
        return new Vector3f(f[0]).mul(R + h).add(new Vector3f(f[1]).mul(a)).add(new Vector3f(f[2]).mul(b));
    }

    private void build(Vector3f[] f, int cu, int cv, Random rnd) {
        Piece piece = new Piece();
        float mid = CHUNK * CELL / 2;
        piece.center = at(f, cu * CELL - R + mid, cv * CELL - R + mid, 0);
        piece.axis = v(rnd.nextFloat() - .5f, rnd.nextFloat() - .5f, rnd.nextFloat() - .5f).normalize();
        piece.speed = 4 + rnd.nextFloat() * 8;
        piece.spin = .1f + rnd.nextFloat() * .4f;

        for (int i = cu; i < cu + CHUNK; i++)
            for (int j = cv; j < cv + CHUNK; j++) {
                float a = i * CELL - R, b = j * CELL - R;
                Vector3f p = at(f, a + CELL / 2, b + CELL / 2, 0);
                float land = fbm(p.x / 28, p.y / 28, p.z / 28);
                float dry = fbm(p.x / 40 + 31, p.y / 40, p.z / 40);
                float h = 0;
                int color;
                if (land < .50f) color = land < .40f ? 0x1B3F8B : 0x2E63C4;
                else {
                    h = 1 + Math.round((land - .5f) * 30);
                    if (h > 6) color = 0xF2F5F7;
                    else if (h > 4) color = 0x7D7D7D;
                    else if (dry > .58f) color = 0xD9C98C;
                    else color = 0x5B9B3A;
                }
                box(piece, f, a, b, a + CELL, b + CELL, -DEPTH, h, color);
                if (color != 0x5B9B3A) continue;
                float r = rnd.nextFloat();
                if (dry < .45f && r < .35f) {            // hutan
                    box(piece, f, a + .5f, b + .5f, a + 2.5f, b + 2.5f, h, h + 2.5f, 0x2F6B25);
                } else if (r > .93f) {                   // rumah desa + atap
                    box(piece, f, a + .4f, b + .4f, a + 2.6f, b + 2.6f, h, h + 1.6f, 0xB58A57);
                    box(piece, f, a + .2f, b + .2f, a + 2.8f, b + 2.8f, h + 1.6f, h + 2.3f, 0x8E3B2E);
                }
            }
        pieces.add(piece);
    }

    private void box(Piece piece, Vector3f[] f, float a0, float b0, float a1, float b1, float h0, float h1, int color) {
        Vector3f[] c = new Vector3f[8];
        for (int k = 0; k < 8; k++)
            c[k] = at(f, (k & 1) == 0 ? a0 : a1, (k & 2) == 0 ? b0 : b1, (k & 4) == 0 ? h0 : h1);
        int[][] quads = {{4,5,7,6}, {0,1,5,4}, {2,3,7,6}, {0,2,6,4}, {1,3,7,5}};
        float[] shade = {1f, .72f, .72f, .6f, .6f};
        for (int q = 0; q < 5; q++) {
            float[] p = new float[12];
            for (int k = 0; k < 4; k++) {
                Vector3f s = c[quads[q][k]];
                p[k * 3] = s.x; p[k * 3 + 1] = s.y; p[k * 3 + 2] = s.z;
            }
            piece.boxes.add(new Box(p, color, shade[q]));
        }
    }

    public static float distance(float t) {
        float contact = R + 5;
        if (t < IncursionSim.IMPACT) {
            float k = t / IncursionSim.IMPACT;
            return 180 + (contact - 180) * k * k;       // makin lama makin cepat
        }
        return contact - Math.min(t - IncursionSim.IMPACT, 10) * 1.5f;
    }

    public void render(Vec3d rel, float t, int side) {
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();

        float x = (float) rel.x + side * distance(t), y = (float) rel.y, z = (float) rel.z;
        float spin = Math.min(t, IncursionSim.IMPACT) * .02f * side;
        BufferBuilder buf = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        Matrix4f m = new Matrix4f();

        for (Piece p : pieces) {
            m.translation(x, y, z).rotateY(spin);
            // sisi yang menghadap planet lain pecah duluan
            Vector3f world = new Vector3f(p.center).rotateY(spin);
            float dt = t - IncursionSim.IMPACT - (R + side * world.x) / (2 * R) * 8;
            if (dt > 0) {
                Vector3f out = new Vector3f(p.center).normalize().mul(p.speed * dt);
                m.translate(out).translate(p.center).rotate(p.spin * dt, p.axis)
                 .translate(-p.center.x, -p.center.y, -p.center.z);
            }
            for (Box b : p.boxes) quad(buf, m, b.p, b.color, b.shade, 255);
        }
        // inti lava, mengecil setelah tabrakan
        float core = (R - DEPTH - 1) * Math.max(0, 1 - Math.max(0, t - IncursionSim.IMPACT) / 20);
        m.translation(x, y, z).rotateY(spin);
        if (core > 0) cube(buf, m, core, 0xFF6A00, 255);
        BufferRenderer.drawWithGlobalProgram(buf.end());

        if (t < IncursionSim.IMPACT) {                   // atmosfer kubus
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(false);
            BufferBuilder air = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            int glow = 20 + (int) (25 * t / IncursionSim.IMPACT);
            cube(air, m, R + 10, 0x4DA6FF, glow);
            cube(air, m, R + 13, 0x4DA6FF, glow / 2);
            BufferRenderer.drawWithGlobalProgram(air.end());
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
        RenderSystem.enableCull();
    }

    private static void cube(BufferBuilder buf, Matrix4f m, float s, int color, int alpha) {
        float[][] q = {
            {s,-s,-s, s,s,-s, s,s,s, s,-s,s}, {-s,-s,-s, -s,-s,s, -s,s,s, -s,s,-s},
            {-s,s,-s, -s,s,s, s,s,s, s,s,-s}, {-s,-s,-s, s,-s,-s, s,-s,s, -s,-s,s},
            {-s,-s,s, s,-s,s, s,s,s, -s,s,s}, {-s,-s,-s, -s,s,-s, s,s,-s, s,-s,-s}
        };
        for (float[] p : q) quad(buf, m, p, color, 1, alpha);
    }

    private static void quad(BufferBuilder buf, Matrix4f m, float[] p, int c, float shade, int alpha) {
        int r = (int) ((c >> 16 & 255) * shade), g = (int) ((c >> 8 & 255) * shade), b = (int) ((c & 255) * shade);
        for (int i = 0; i < 12; i += 3)
            buf.vertex(m, p[i], p[i + 1], p[i + 2]).color(r, g, b, alpha);
    }

    private float hash(int x, int y, int z) {
        long h = seed + x * 341873128712L + y * 132897987541L + z * 42317861L;
        h = (h ^ (h >>> 13)) * 1274126177L;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f;
    }

    private float noise(float x, float y, float z) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        float fx = x - ix, fy = y - iy, fz = z - iz, sum = 0;
        for (int k = 0; k < 8; k++) {
            int dx = k & 1, dy = k >> 1 & 1, dz = k >> 2;
            sum += hash(ix + dx, iy + dy, iz + dz)
                 * (dx == 1 ? fx : 1 - fx) * (dy == 1 ? fy : 1 - fy) * (dz == 1 ? fz : 1 - fz);
        }
        return sum;
    }

    private float fbm(float x, float y, float z) {
        return noise(x, y, z) * .65f + noise(x * 3, y * 3, z * 3) * .35f;
    }
}
