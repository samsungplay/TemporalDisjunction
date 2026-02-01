package com.infiniteplay.temporaldisjunction.mixin.client;


import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractSignEditScreen.class)
public interface IAbstractSignEditScreen {

    @Accessor
    SignBlockEntity getBlockEntity();
}
