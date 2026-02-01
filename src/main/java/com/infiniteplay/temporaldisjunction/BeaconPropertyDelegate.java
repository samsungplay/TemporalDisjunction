package com.infiniteplay.temporaldisjunction;

import net.minecraft.screen.PropertyDelegate;
import net.minecraft.util.math.BlockPos;

public interface BeaconPropertyDelegate extends PropertyDelegate {
    BlockPos getBlockPos();
}
