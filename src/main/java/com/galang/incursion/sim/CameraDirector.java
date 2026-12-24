package com.galang.incursion.sim;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class CameraDirector {
    public record Pose(Vec3d pos, float yaw, float pitch) {}

    // {detik, posX,posY,posZ, lihatX,lihatY,lihatZ} relatif ke titik tabrakan
    private static final float[][] KEYS = {
        { 0,    0, 100, 340,     0, 0, 0},   // 1 establishing
        { 7,    0,  90, 320,     0, 0, 0},
        {10, -260,  60, 110,  -160, 0, 0},   // 2 planet pertama
        {18, -150,  90, -130, -145, 0, 0},
        {22,  170,  50, -130,  120, 0, 0},   // 3 planet kedua
        {29,  200,  40,  110,  100, 0, 0},
        {38,    0,  30,  170,    0, 0, 0},   // 4 mendekat
        {43,   10,  25,  140,    0, 0, 0},   // 5 kontak
        {54,   90,  70,  210,    0, 0, 0},   // 6 kehancuran
        {65,    0, 150,  390,    0, 0, 0}    // 7 akhir
    };

    public static Pose pose(float t) {
        int i = 0;
        while (i < KEYS.length - 2 && t > KEYS[i + 1][0]) i++;
        float[] a = KEYS[i], b = KEYS[i + 1];
        float k = MathHelper.clamp((t - a[0]) / (b[0] - a[0]), 0, 1);
        k = k * k * (3 - 2 * k);
        float[] v = new float[7];
        for (int j = 1; j < 7; j++) v[j] = MathHelper.lerp(k, a[j], b[j]);

        double shake = 0;
        float since = t - IncursionSim.IMPACT;
        if (since > 0 && since < 12) shake = 3 * (1 - since / 12);
        Vec3d pos = new Vec3d(v[1] + Math.sin(t * 47) * shake, v[2] + Math.sin(t * 59) * shake, v[3]);
        Vec3d d = new Vec3d(v[4], v[5], v[6]).subtract(pos);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        return new Pose(IncursionSim.anchor.add(pos), yaw, pitch);
    }
}
