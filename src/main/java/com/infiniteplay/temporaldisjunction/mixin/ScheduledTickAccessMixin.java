package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.TickPriority;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScheduledTickAccess.class)
public interface ScheduledTickAccessMixin {
    @Inject(at = @At("HEAD"), method = "scheduleTick(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;ILnet/minecraft/world/ticks/TickPriority;)V", cancellable = true)
    private void temporaldisjunction$suppressScheduledBlockTickDuringRewind(BlockPos pos, Block block, int delay, TickPriority priority, CallbackInfo info) {
        Level level = temporaldisjunction$level();
        DisjunctionField region = temporaldisjunction$rewindRegion(pos, level);
        if (region != null) {
            info.cancel();
        }
    }

    @Inject(at = @At("HEAD"), method = "scheduleTick(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;I)V", cancellable = true)
    private void temporaldisjunction$suppressScheduledBlockTickDuringRewind(BlockPos pos, Block block, int delay, CallbackInfo info) {
        Level level = temporaldisjunction$level();
        DisjunctionField region = temporaldisjunction$rewindRegion(pos, level);
        if (region != null) {
            info.cancel();
        }
    }

    @Inject(at = @At("HEAD"), method = "scheduleTick(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/Fluid;ILnet/minecraft/world/ticks/TickPriority;)V", cancellable = true)
    private void temporaldisjunction$suppressScheduledFluidTickDuringRewind(BlockPos pos, Fluid fluid, int delay, TickPriority priority, CallbackInfo info) {
        Level level = temporaldisjunction$level();
        DisjunctionField region = temporaldisjunction$rewindRegion(pos, level);
        if (region != null) {
            info.cancel();
        }
    }

    @Inject(at = @At("HEAD"), method = "scheduleTick(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/Fluid;I)V", cancellable = true)
    private void temporaldisjunction$suppressScheduledFluidTickDuringRewind(BlockPos pos, Fluid fluid, int delay, CallbackInfo info) {
        Level level = temporaldisjunction$level();
        DisjunctionField region = temporaldisjunction$rewindRegion(pos, level);
        if (region != null) {
            info.cancel();
        }
    }

    @Unique
    private Level temporaldisjunction$level() {
        if (!((Object) this instanceof Level level) || level.isClientSide()) {
            return null;
        }
        return level;
    }

    @Unique
    private DisjunctionField temporaldisjunction$rewindRegion(BlockPos pos, Level level) {
        if (level == null) {
            return null;
        }
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atLowerCornerOf(pos),
                level.dimension().identifier().toString()
        );
        return region != null && region.isRewind ? region : null;
    }
}
