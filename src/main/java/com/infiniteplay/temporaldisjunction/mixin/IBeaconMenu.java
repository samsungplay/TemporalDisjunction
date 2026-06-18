package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BeaconMenu.class)
public interface IBeaconMenu {
    @Accessor("beaconData")
    ContainerData getBeaconData();
}
