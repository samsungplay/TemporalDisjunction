package com.infiniteplay.temporaldisjunction;

import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.ContainerData;

public interface BeaconPropertyDelegate extends ContainerData {
    BlockPos getBlockPos();
}
