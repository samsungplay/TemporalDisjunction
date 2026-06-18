package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.FieldLightingProvider;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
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
public class LightingProviderMixin {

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
        if (!(this.levelHeightAccessor instanceof Level world) || world.isClientSide()) {
            return;
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3(pos.getX(), pos.getY(), pos.getZ()),
                world.dimension().identifier().toString()
        );

        if (region != null) {
            ambientDarkness = FieldLightingProvider.calcAmbientDarkness(region);
            int skyLight = this.skyEngine == null ? 0 : this.skyEngine.getLightValue(pos) - ambientDarkness;
            int blockLight = this.blockEngine == null ? 0 : this.blockEngine.getLightValue(pos);
            info.setReturnValue(Math.max(blockLight, skyLight));
        }
    }

}
