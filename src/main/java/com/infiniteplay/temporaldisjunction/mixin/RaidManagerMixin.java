package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.SharedRegionClock;
import com.infiniteplay.temporaldisjunction.SharedRegionClockManager;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raids;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Raids.class)
public abstract class RaidManagerMixin extends SavedData {
    @WrapWithCondition(
            method = "tick",
            at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/raid/Raids;tick:I", opcode = Opcodes.PUTFIELD)
    )
    private boolean modifyIncrementCurrentTime(Raids instance, int value) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @Redirect(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/raid/Raid;tick(Lnet/minecraft/server/level/ServerLevel;)V")
    )
    private void modifyRaidTick(Raid raid, ServerLevel level) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                raid.getCenter().getCenter(),
                level.dimension().identifier().toString()
        );
        float multiplier = region == null ? 1.0f : region.getRawTimeMultiplier();
        String tag = "RAID_TICK@" + level.dimension().identifier() + "@" + System.identityHashCode(raid);
        SharedRegionClock clock = SharedRegionClockManager.getClock(multiplier, tag);
        while (clock.tryConsume(tag, 50_000_000L)) {
            raid.tick(level);
        }
    }

    @WrapOperation(
            method = "createOrExtendRaid",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/EnvironmentAttributeSystem;getValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/core/BlockPos;)Ljava/lang/Object;"
            )
    )
    private Object modifyRaidStartEnvironmentAttributes(
            EnvironmentAttributeSystem access,
            EnvironmentAttribute<?> attribute,
            BlockPos pos,
            Operation<Object> original,
            ServerPlayer player,
            BlockPos triggerPos
    ) {
        ServerLevel level = player.level();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atLowerCornerOf(pos),
                level.dimension().identifier().toString()
        );
        if (region == null) {
            return original.call(access, attribute, pos);
        }

        long regionTime = level.dimensionType().hasFixedTime()
                ? level.getOverworldClockTime()
                : region.timeOfDay % 24000L;
        EnvironmentAttributeSystem.Builder builder = EnvironmentAttributeSystem.builder().addDefaultLayers(level);
        level.dimensionType().timelines().forEach(timeline -> builder.addTimelineLayer(timeline, clock -> regionTime));
        return builder.build().getValue(attribute, pos);
    }
}
