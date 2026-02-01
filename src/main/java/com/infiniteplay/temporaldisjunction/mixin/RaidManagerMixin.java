package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.SharedRegionClock;
import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.village.raid.Raid;
import net.minecraft.village.raid.RaidManager;
import net.minecraft.world.PersistentState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RaidManager.class)
public abstract class RaidManagerMixin extends PersistentState {

    @Shadow
    private int currentTime;

    @Shadow
    @Final
    private Int2ObjectMap<Raid> raids;

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "FIELD", target = "Lnet/minecraft/village/raid/RaidManager;currentTime:I", opcode = Opcodes.PUTFIELD)
    )
    private boolean modifyIncrementCurrentTime(RaidManager instance, int value) {

        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @Redirect(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/village/raid/Raid;tick(Lnet/minecraft/server/world/ServerWorld;)V")
    )
    private void modifyRaidTick(Raid raid, ServerWorld world) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                raid.getCenter().toCenterPos(),
                world.getRegistryKey().getValue().toString()
        );
        float multiplier = region == null ? 1.0f : region.getRawTimeMultiplier();
        SharedRegionClock clock = SharedRegionClockManager.getClock(multiplier);
        String tag = "RAID_TICK@" + world.getRegistryKey().getValue() + "@" + System.identityHashCode(raid);
        while (clock.tryConsume(tag, 50_000_000L)) {
            raid.tick(world);
        }
    }

}
