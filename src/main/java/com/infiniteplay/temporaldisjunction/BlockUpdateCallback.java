package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.block.BlockState;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;

public interface BlockUpdateCallback {

    Event<BlockUpdateCallback> EVENT = EventFactory.createArrayBacked(BlockUpdateCallback.class,
            (listeners) -> (blockPos,old,new_) -> {
                for (BlockUpdateCallback listener : listeners) {
                    ActionResult result = listener.fire(blockPos,old,new_);

                    if(result != ActionResult.PASS) {
                        return result;
                    }
                }

                return ActionResult.PASS;
            });

    ActionResult fire(BlockPos blockPos, BlockState old,BlockState new_);
}
