package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.gui.screens.inventory.JigsawBlockEditScreen;
import net.minecraft.world.level.block.entity.JigsawBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(JigsawBlockEditScreen.class)
public interface IJigSawBlockScreen {

    @Accessor("jigsawEntity")
    JigsawBlockEntity getJigsaw();
}
