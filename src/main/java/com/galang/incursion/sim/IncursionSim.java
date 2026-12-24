package com.galang.incursion.sim;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class IncursionSim implements ClientModInitializer {
    public static final float IMPACT = 40f, END = 65f;
    public static boolean running, cinematic;
    public static Vec3d anchor = Vec3d.ZERO;
    private static int ticks;
    private static boolean oldHud;
    private static Planet a, b;

    public static float time(float delta) { return (ticks + delta) / 20f; }

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((d, r) -> d.register(literal("incursion")
            .then(literal("start").executes(c -> { start(); return 1; }))
            .then(literal("stop").executes(c -> { stop(); return 1; }))
            .then(literal("kamera").executes(c -> { setCinematic(!cinematic); return 1; }))));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!running || mc.isPaused()) return;
            if (++ticks > END * 20) stop();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> stop());

        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            if (!running) return;
            float t = time(ctx.tickCounter().getTickDelta(true));
            Vec3d rel = anchor.subtract(ctx.camera().getPos());
            a.render(rel, t, -1);
            b.render(rel, t, 1);
        });
    }

    private static void start() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        stop();
        if (a == null) { a = new Planet(1234L); b = new Planet(98765L); }
        anchor = mc.player.getPos().add(0, 250, 0);
        ticks = 0;
        running = true;
        setCinematic(true);
    }

    private static void stop() {
        setCinematic(false);
        running = false;
    }

    private static void setCinematic(boolean on) {
        if (!running || on == cinematic) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (on) { oldHud = mc.options.hudHidden; mc.options.hudHidden = true; }
        else mc.options.hudHidden = oldHud;
        cinematic = on;
    }
}
