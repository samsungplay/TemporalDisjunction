package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Monster.class)
public class HostileEntityMixin {
    @Unique
    private static final ThreadLocal<BlockPos> blockPos = new ThreadLocal<>();
    @Unique
    private static final ThreadLocal<ServerLevelAccessor> world = new ThreadLocal<>();

    @ModifyExpressionValue(
            method = "isDarkEnoughToSpawn",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isThundering()Z")
    )
    private static boolean modifyIsThundering(boolean original) {
        ServerLevel world = HostileEntityMixin.world.get().getLevel();
        DimensionType dimensionType = world.dimensionType();
        BlockPos pos = blockPos.get();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3(pos.getX(), pos.getY(), pos.getZ()),
                world.dimension().identifier().toString()
        );
        return region != null ? region.isThundering(dimensionType) : original;
    }

    @Inject(at = @At(value = "HEAD"), method = "isDarkEnoughToSpawn")
    private static void onIsSpawnInDark(ServerLevelAccessor world, BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> info) {
        blockPos.set(pos);
        HostileEntityMixin.world.set(world);
    }

    @Inject(at = @At(value = "RETURN"), method = "isDarkEnoughToSpawn")
    private static void onIsSpawnInDarkEnd(ServerLevelAccessor world, BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> info) {
        blockPos.remove();
        HostileEntityMixin.world.remove();
    }
}
