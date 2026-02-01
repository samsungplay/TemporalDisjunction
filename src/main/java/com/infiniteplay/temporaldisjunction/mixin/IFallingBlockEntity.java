package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.entity.FallingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FallingBlockEntity.class)
public interface IFallingBlockEntity {
    @Accessor
    void setBlockState(BlockState block);

}
