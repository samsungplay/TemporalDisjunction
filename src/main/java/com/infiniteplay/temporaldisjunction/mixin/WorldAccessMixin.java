package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.*;
import net.minecraft.world.tick.OrderedTick;
import net.minecraft.world.tick.ScheduledTickView;
import net.minecraft.world.tick.TickPriority;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldAccess.class)
public interface WorldAccessMixin extends RegistryWorldView, WorldView, ScheduledTickView {
    @Shadow
    public abstract WorldProperties getLevelProperties();

    @Shadow
    public abstract long getTickOrder();

    @Inject(at = @At(value = "HEAD"), method = "createOrderedTick(Lnet/minecraft/util/math/BlockPos;Ljava/lang/Object;I)Lnet/minecraft/world/tick/OrderedTick;", cancellable = true)
    private <T> void onCreateOrderedTick(BlockPos pos, T type, int delay, CallbackInfoReturnable<OrderedTick> info) {
        try {
            String dimension = ((World) this).getRegistryKey().getValue().toString();
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(), pos.getY(), pos.getZ()), dimension);
            long time = this.getLevelProperties().getTime();
            long originalDelay = delay;
            if (region != null) {
                delay = region.isRewind ? 1000000 : (int) (delay / region.getTimeMultiplier());
                OrderedTick<T> orderedTick = new OrderedTick<T>(type, pos, time + (long) delay, this.getTickOrder());
                region.saveOrderedTick(originalDelay, orderedTick);
                info.setReturnValue(orderedTick);
            }

        } catch (Exception e) {

        }
    }

    @Inject(at = @At(value = "HEAD"), method = "createOrderedTick(Lnet/minecraft/util/math/BlockPos;Ljava/lang/Object;ILnet/minecraft/world/tick/TickPriority;)Lnet/minecraft/world/tick/OrderedTick;", cancellable = true)
    private <T> void onCreateOrderedTick2(BlockPos pos, T type, int delay, TickPriority priority, CallbackInfoReturnable<OrderedTick<T>> info) {
        try {
            String dimension = ((World) this).getRegistryKey().getValue().toString();
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(), pos.getY(), pos.getZ()), dimension);
            long time = this.getLevelProperties().getTime();
            long originalDelay = delay;
            if (region != null) {
                delay = region.isRewind ? 1000000 : (int) (delay / region.getTimeMultiplier());
                OrderedTick<T> orderedTick = new OrderedTick<T>(type, pos, time + (long) delay, this.getTickOrder());
                region.saveOrderedTick(originalDelay, orderedTick);
                info.setReturnValue(orderedTick);
            }

        } catch (Exception e) {

        }
    }
}
