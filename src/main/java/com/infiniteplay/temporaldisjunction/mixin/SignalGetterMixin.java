package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SignalGetter.class)
public interface SignalGetterMixin {
    @Inject(at = @At("HEAD"), method = "getDirectSignal", cancellable = true)
    private void temporaldisjunction$suppressDirectSignalDuringRewind(BlockPos pos, Direction direction, CallbackInfoReturnable<Integer> info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.setReturnValue(0);
        }
    }

    @Inject(at = @At("HEAD"), method = "getDirectSignalTo", cancellable = true)
    private void temporaldisjunction$suppressDirectSignalToDuringRewind(BlockPos pos, CallbackInfoReturnable<Integer> info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.setReturnValue(0);
        }
    }

    @Inject(at = @At("HEAD"), method = "getControlInputSignal", cancellable = true)
    private void temporaldisjunction$suppressControlInputSignalDuringRewind(BlockPos pos, Direction direction, boolean diodeOnly, CallbackInfoReturnable<Integer> info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.setReturnValue(0);
        }
    }

    @Inject(at = @At("HEAD"), method = "hasSignal", cancellable = true)
    private void temporaldisjunction$suppressHasSignalDuringRewind(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.setReturnValue(false);
        }
    }

    @Inject(at = @At("HEAD"), method = "getSignal", cancellable = true)
    private void temporaldisjunction$suppressSignalDuringRewind(BlockPos pos, Direction direction, CallbackInfoReturnable<Integer> info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.setReturnValue(0);
        }
    }

    @Inject(at = @At("HEAD"), method = "hasNeighborSignal", cancellable = true)
    private void temporaldisjunction$suppressHasNeighborSignalDuringRewind(BlockPos pos, CallbackInfoReturnable<Boolean> info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.setReturnValue(false);
        }
    }

    @Inject(at = @At("HEAD"), method = "getBestNeighborSignal", cancellable = true)
    private void temporaldisjunction$suppressBestNeighborSignalDuringRewind(BlockPos pos, CallbackInfoReturnable<Integer> info) {
        if (temporaldisjunction$isInRewindRegion(pos)) {
            info.setReturnValue(0);
        }
    }

    @Unique
    private boolean temporaldisjunction$isInRewindRegion(BlockPos pos) {
        if (!((Object) this instanceof Level level) || level.isClientSide()) {
            return false;
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atLowerCornerOf(pos),
                level.dimension().identifier().toString()
        );
        return region != null && region.isRewind;
    }
}
