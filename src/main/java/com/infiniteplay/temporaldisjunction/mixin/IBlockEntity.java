package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BlockEntity.class)
public interface IBlockEntity {

    @Accessor
    void setType(BlockEntityType<?> type);


}
