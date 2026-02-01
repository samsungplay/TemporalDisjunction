package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.EntityList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ClientWorld.class)
public interface IClientWorld {
    @Accessor
    EntityList getEntityList();

    @Invoker("tickTime")
    void invokeTickTime();

    @Accessor
    ClientChunkManager getChunkManager();



}
