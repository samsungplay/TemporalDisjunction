package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.FieldLightingProvider;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.entity.DaylightDetectorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DaylightDetectorBlock.class)
public abstract class DayLightDetectorBlockMixin {
    @Shadow
    private static void updateSignalStrength(BlockState state, Level world, BlockPos pos) {
    }

    @Redirect(
            method = "updateSignalStrength",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEffectiveSkyBrightness(Lnet/minecraft/core/BlockPos;)I")
    )
    private static int modifyEffectiveSkyBrightness(Level world, BlockPos pos, BlockState state, Level worldArg, BlockPos posArg) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3(posArg.getX(), posArg.getY(), posArg.getZ()),
                worldArg.dimension().identifier().toString()
        );
        if (region == null) {
            return world.getEffectiveSkyBrightness(pos);
        }

        return world.getBrightness(LightLayer.SKY, pos) - FieldLightingProvider.calcAmbientDarkness(region);
    }

    @Redirect(
            method = "updateSignalStrength",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/attribute/EnvironmentAttributeSystem;getValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/core/BlockPos;)Ljava/lang/Object;")
    )
    private static Object modifyEnvironmentAttribute(
            EnvironmentAttributeSystem attributes,
            EnvironmentAttribute<?> attribute,
            BlockPos attributePos,
            BlockState state,
            Level world,
            BlockPos pos
    ) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3(pos.getX(), pos.getY(), pos.getZ()),
                world.dimension().identifier().toString()
        );
        if (region == null || !(world instanceof ServerLevel serverLevel)) {
            return attributes.getValue(attribute, attributePos);
        }

        if (serverLevel.dimensionType().hasFixedTime()) {
            return attributes.getValue(attribute, attributePos);
        }

        long regionTime = region.timeOfDay % 24000L;
        EnvironmentAttributeSystem.Builder builder = EnvironmentAttributeSystem.builder().addDefaultLayers(serverLevel);
        serverLevel.dimensionType().timelines().forEach(timeline -> builder.addTimelineLayer(timeline, clock -> regionTime));
        return builder.build().getValue(attribute, attributePos);
    }

    @Inject(at = @At(value = "HEAD"), method = "tickEntity", cancellable = true)
    private static void onTick(Level world, BlockPos pos, BlockState state, DaylightDetectorBlockEntity entity, CallbackInfo info) {

        if(!world.isClientSide()) {

            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                    new Vec3(pos.getX(), pos.getY(), pos.getZ()),
                    world.dimension().identifier().toString()
            );
            if(region != null) {
                if (TemporalDisjunctionUnit.shouldTick(region)) {

                    updateSignalStrength(state, world, pos);
                }
                info.cancel();
            }
        }


    }
}
