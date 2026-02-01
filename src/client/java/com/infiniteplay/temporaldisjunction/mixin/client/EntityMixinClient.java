package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Entity.class)
public abstract class EntityMixinClient {

    @Shadow
    public abstract Vec3d getEntityPos();

    @Inject(at = @At(value = "HEAD"), method = "move", cancellable = true)
    private void onMove(MovementType type, Vec3d movement, CallbackInfo info) {
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(this.getEntityPos());

        if (region != null && region.isRewind && !TemporalDisjunctionUnit.isEntityImmune((Entity) (Object) this)) {
            info.cancel();
        }
    }

    @ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private double modifyLookDeltaX(double value) {
        return scaleLookDelta(value);
    }

    @ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private double modifyLookDeltaY(double value) {
        return scaleLookDelta(value);
    }

    @Unique
    private double scaleLookDelta(double value) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || (Object) this != client.player) {
            return value;
        }
        if (TemporalDisjunctionUnitClient.isPlayerImmune(client.player)) {
            return value;
        }
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(this.getEntityPos());
        if (region == null || region.isRewind) {
            return value;
        }
        return value * region.getTimeMultiplier();
    }

}
