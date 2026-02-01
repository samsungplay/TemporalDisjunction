package com.infiniteplay.temporaldisjunction.mixin;


import net.minecraft.block.EnderChestBlock;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EnderChestBlock.class)
public interface IEnderChestBlock {

    @Accessor
    static Text getCONTAINER_NAME() {
        return null;
    }
}
