package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CreativeModeInventoryScreen.class)
public interface ICreativeInventoryScreen {

    @Invoker("selectTab")
    void invokeSetSelectedTab(CreativeModeTab group);
}
