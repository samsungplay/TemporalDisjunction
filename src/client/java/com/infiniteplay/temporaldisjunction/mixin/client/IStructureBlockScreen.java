package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.block.entity.StructureBlockBlockEntity;
import net.minecraft.client.gui.screen.ingame.StructureBlockScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(StructureBlockScreen.class)
public interface IStructureBlockScreen {
    @Accessor
    StructureBlockBlockEntity getStructureBlock();

}
