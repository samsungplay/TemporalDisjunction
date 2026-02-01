package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.block.entity.CommandBlockBlockEntity;
import net.minecraft.client.gui.screen.ingame.CommandBlockScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CommandBlockScreen.class)
public interface ICommandBlockScreen {
    @Accessor
    CommandBlockBlockEntity getBlockEntity();
}
