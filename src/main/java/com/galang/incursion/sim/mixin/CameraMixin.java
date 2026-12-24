package com.galang.incursion.sim.mixin;

import com.galang.incursion.sim.CameraDirector;
import com.galang.incursion.sim.IncursionSim;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void incursion$cinematic(BlockView area, Entity entity, boolean thirdPerson,
                                     boolean inverse, float delta, CallbackInfo ci) {
        if (!IncursionSim.cinematic) return;
        CameraDirector.Pose p = CameraDirector.pose(IncursionSim.time(delta));
        setRotation(p.yaw(), p.pitch());
        setPos(p.pos());
    }
}
