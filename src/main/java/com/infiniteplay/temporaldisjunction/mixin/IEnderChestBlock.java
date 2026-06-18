package com.infiniteplay.temporaldisjunction.mixin;


import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.EnderChestBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EnderChestBlock.class)
public interface IEnderChestBlock {

    @Accessor("CONTAINER_TITLE")
    static Component getCONTAINER_NAME() {
        return null;
    }
}
