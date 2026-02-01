package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.block.PistonBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PistonBlock.class)
public interface IPistonBlock {

    @Accessor
    void setSticky(boolean sticky)
;

}
