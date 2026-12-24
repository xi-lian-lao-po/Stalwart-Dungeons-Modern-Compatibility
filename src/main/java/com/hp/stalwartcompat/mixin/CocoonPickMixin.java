package com.hp.stalwartcompat.mixin;

import com.hp.stalwartcompat.Ailments;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class CocoonPickMixin {

    @Inject(method = "pick(F)V", at = @At("TAIL"))
    private void stalwart$pickCocoon(float tick, CallbackInfo callback) {
        var minecraft = (Minecraft)(Object)this;
        var rider = minecraft.player;
        if (rider == null || rider.isSpectator() || minecraft.getCameraEntity() != rider
                || !(rider.getVehicle() instanceof Ailments.Cocoon pod) || !pod.isAlive() || !pod.isPickable()
                || minecraft.crosshairPickEntity == pod) return;
        var eye = rider.getEyePosition(tick);
        double reach = rider.entityInteractionRange();
        if (pod.getBoundingBox().inflate(pod.getPickRadius()).distanceToSqr(eye) > reach * reach) return;
        minecraft.hitResult = new EntityHitResult(pod, eye);
        minecraft.crosshairPickEntity = pod;
    }
}
