package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.command.TimeCommand;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TimeCommand.class)
public class TimeCommandMixin {

    @Unique
    private static void snapshotTimeOfDay(World world) {
        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TIME_SKIP, world.getRegistryKey(), world.getTimeOfDay());
        RewindEngine.remember(world.getRegistryKey().getValue().toString(), world.getTime(), memory);
    }

    @Inject(at = @At(value = "HEAD"), method = "executeAdd")
    private static void onAddTime(ServerCommandSource source, int time, CallbackInfoReturnable<Integer> cir) {
        if (source.getPosition() != null)
            snapshotTimeOfDay(source.getWorld());
    }

    @Inject(at = @At(value = "HEAD"), method = "executeSet")
    private static void onSetTime(ServerCommandSource source, int time, CallbackInfoReturnable<Integer> cir) {
        if (source.getPosition() != null)
            snapshotTimeOfDay(source.getWorld());
    }
}
