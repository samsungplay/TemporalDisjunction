package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.FieldLightingProvider;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.block.BlockState;
import net.minecraft.block.DaylightDetectorBlock;
import net.minecraft.block.entity.DaylightDetectorBlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.attribute.WorldEnvironmentAttributeAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DaylightDetectorBlock.class)
public abstract class DayLightDetectorBlockMixin {
    @Shadow
    protected static void updateState(BlockState state, World world, BlockPos pos) {
    }

    @Redirect(
            method = "updateState",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getAmbientDarkness()I")
    )
    private static int modifyAmbientDarkness(World world, BlockState state, World worldArg, BlockPos pos) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3d(pos.getX(), pos.getY(), pos.getZ()),
                worldArg.getRegistryKey().getValue().toString()
        );
        return region != null ? FieldLightingProvider.calcAmbientDarkness(region) : world.getAmbientDarkness();
    }

    @Redirect(
            method = "updateState",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getEnvironmentAttributes()Lnet/minecraft/world/attribute/WorldEnvironmentAttributeAccess;")
    )
    private static WorldEnvironmentAttributeAccess modifyEnvironmentAttributes(World world, BlockState state, World worldArg, BlockPos pos) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3d(pos.getX(), pos.getY(), pos.getZ()),
                worldArg.getRegistryKey().getValue().toString()
        );
        if (region == null || !(worldArg instanceof net.minecraft.server.world.ServerWorld serverWorld)) {
            return world.getEnvironmentAttributes();
        }

        long regionTime = serverWorld.getDimension().hasFixedTime()
                ? serverWorld.getTimeOfDay()
                : region.timeOfDay % 24000L;
        return FieldLightingProvider.buildEnvironmentAccess(serverWorld, regionTime, region);
    }

    @Inject(at=@At(value="HEAD"),method="tick", cancellable = true)
    private static void onTick(World world, BlockPos pos, BlockState state, DaylightDetectorBlockEntity entity, CallbackInfo info) {

        if(!world.isClient()) {

            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(),pos.getY(),pos.getZ()),world.getRegistryKey().getValue().toString());
            if(region != null) {
                if (TemporalDisjunctionUnit.shouldTick(region)) {

                    updateState(state, world, pos);
                }
                info.cancel();
            }
        }


    }
}
