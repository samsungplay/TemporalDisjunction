package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface IMinecraftClient {
    @Accessor("deltaTracker")
    DeltaTracker.Timer getRenderTickCounter();
}
