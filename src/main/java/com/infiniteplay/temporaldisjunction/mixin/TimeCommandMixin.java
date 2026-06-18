package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.TimeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TimeCommand.class)
public class TimeCommandMixin {

    @Unique
    private static void snapshotTimeOfDay(CommandSourceStack source, Holder<WorldClock> clock) {
        long timeOfDay = source.getServer().clockManager().getTotalTicks(clock);
        for (ServerLevel level : source.getServer().getAllLevels()) {
            if (level.dimensionType().defaultClock().filter(clock::equals).isPresent()) {
                DisjunctionField.rememberGlobalTime(level, timeOfDay);
            }
        }
    }

    @Inject(at = @At("HEAD"), method = "addTime")
    private static void onAddTime(CommandSourceStack source, Holder<WorldClock> clock, int time, CallbackInfoReturnable<Integer> cir) {
        snapshotTimeOfDay(source, clock);
    }

    @Inject(at = @At("HEAD"), method = "setTotalTicks")
    private static void onSetTime(CommandSourceStack source, Holder<WorldClock> clock, int time, CallbackInfoReturnable<Integer> cir) {
        snapshotTimeOfDay(source, clock);
    }

    @Inject(at = @At("HEAD"), method = "setTimeToTimeMarker")
    private static void onSetTimeMarker(
            CommandSourceStack source,
            Holder<WorldClock> clock,
            ResourceKey<ClockTimeMarker> marker,
            CallbackInfoReturnable<Integer> cir
    ) throws CommandSyntaxException {
        snapshotTimeOfDay(source, clock);
    }
}
