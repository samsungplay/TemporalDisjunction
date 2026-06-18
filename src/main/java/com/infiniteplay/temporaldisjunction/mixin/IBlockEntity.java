package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BlockEntity.class)
public interface IBlockEntity {

    @Mutable
    @Accessor("type")
    void setType(BlockEntityType<?> type);


}
