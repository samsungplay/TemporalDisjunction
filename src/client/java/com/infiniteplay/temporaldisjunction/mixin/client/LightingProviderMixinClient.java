package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.FieldLightingProvider;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelLightEngine.class)
public class LightingProviderMixinClient {
    @Shadow
    @Final
    private @Nullable LightEngine<?, ?> skyEngine;

    @Shadow
    @Final
    private @Nullable LightEngine<?, ?> blockEngine;

    @Shadow
    @Final
    protected LevelHeightAccessor levelHeightAccessor;


    @Inject(at = @At(value = "HEAD"), method = "getRawBrightness", cancellable = true)
    private void onGetLight(BlockPos pos, int ambientDarkness, CallbackInfoReturnable<Integer> info) {

        DisjunctionField region =
                TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3(pos.getX(), pos.getY(), pos.getZ()));
        if (region != null) {
            ambientDarkness = FieldLightingProvider.calcAmbientDarkness(region);
            int i = this.skyEngine == null ? 0 : this.skyEngine.getLightValue(pos) - ambientDarkness;
            int j = this.blockEngine == null ? 0 : this.blockEngine.getLightValue(pos);
            info.setReturnValue(Math.max(j, i));
        }

    }
}
