package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelAccessor.class)
public interface WorldAccessMixin {
    @Shadow
    long nextSubTickCount();

    @Inject(at = @At("HEAD"), method = "createTick(Lnet/minecraft/core/BlockPos;Ljava/lang/Object;I)Lnet/minecraft/world/ticks/ScheduledTick;", cancellable = true)
    private <T> void onCreateScheduledTick(BlockPos pos, T type, int delay, CallbackInfoReturnable<ScheduledTick<T>> info) {
        temporaldisjunction$createRegionTick(pos, type, delay, TickPriority.NORMAL, info);
    }

    @Inject(at = @At("HEAD"), method = "createTick(Lnet/minecraft/core/BlockPos;Ljava/lang/Object;ILnet/minecraft/world/ticks/TickPriority;)Lnet/minecraft/world/ticks/ScheduledTick;", cancellable = true)
    private <T> void onCreateScheduledTick(BlockPos pos, T type, int delay, TickPriority priority, CallbackInfoReturnable<ScheduledTick<T>> info) {
        temporaldisjunction$createRegionTick(pos, type, delay, priority, info);
    }

    private <T> void temporaldisjunction$createRegionTick(
            BlockPos pos,
            T type,
            int delay,
            TickPriority priority,
            CallbackInfoReturnable<ScheduledTick<T>> info
    ) {
        if (!((Object) this instanceof Level level)) {
            return;
        }

        String dimension = level.dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(Vec3.atLowerCornerOf(pos), dimension);
        if (region == null) {
            return;
        }

        if (region.isRewind) {
            info.setReturnValue(new ScheduledTick<>(
                    type,
                    pos,
                    Long.MAX_VALUE,
                    priority,
                    this.nextSubTickCount()
            ));
            return;
        }

        int adjustedDelay = Math.max(1, (int) Math.ceil(delay / region.getTimeMultiplier()));
        ScheduledTick<T> scheduledTick = new ScheduledTick<>(
                type,
                pos,
                level.getGameTime() + adjustedDelay,
                priority,
                this.nextSubTickCount()
        );
        region.saveOrderedTick(delay, level.getGameTime(), region.getRawTimeMultiplier(), scheduledTick);
        info.setReturnValue(scheduledTick);
    }
}
