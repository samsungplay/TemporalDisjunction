package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.block.entity.JigsawBlockEntity;
import net.minecraft.client.gui.screen.ingame.JigsawBlockScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(JigsawBlockScreen.class)
public interface IJigSawBlockScreen {

    @Accessor
    JigsawBlockEntity getJigsaw();
}
