package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.FieldLightingProvider;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.World;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.chunk.light.LightingProvider;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LightingProvider.class)
public class LightingProviderMixin {

    @Shadow
    @Final
    private @Nullable ChunkLightProvider<?, ?> skyLightProvider;

    @Shadow
    @Final
    private @Nullable ChunkLightProvider<?, ?> blockLightProvider;

    @Shadow
    @Final
    protected HeightLimitView world;


    @Inject(at = @At(value = "HEAD"), method = "getLight", cancellable = true)
    private void onGetLight(BlockPos pos, int ambientDarkness, CallbackInfoReturnable<Integer> info) {

        World world1 = (World) world;

        if (!world1.isClient()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(), pos.getY(), pos.getZ()), ((World) world).getRegistryKey().getValue().toString());

            if (region != null) {
                ambientDarkness = FieldLightingProvider.calcAmbientDarkness(region);
                int i = this.skyLightProvider == null ? 0 : this.skyLightProvider.getLightLevel(pos) - ambientDarkness;
                int j = this.blockLightProvider == null ? 0 : this.blockLightProvider.getLightLevel(pos);
                info.setReturnValue(Math.max(j, i));
            }
        }


    }

}
