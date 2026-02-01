package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.screen.Property;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(ScreenHandler.class)
public interface IScreenHandler {

    @Accessor("type")
    ScreenHandlerType<?> getType();
    @Accessor
    List<Property> getProperties();
}
