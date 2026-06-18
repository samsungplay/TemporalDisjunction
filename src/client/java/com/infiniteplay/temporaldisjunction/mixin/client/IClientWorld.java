package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.entity.EntityTickList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ClientLevel.class)
public interface IClientWorld {
    @Accessor("tickingEntities")
    EntityTickList getEntityList();

    @Invoker("tickTime")
    void invokeTickTime();

    @Accessor("chunkSource")
    ClientChunkCache getChunkManager();



}
