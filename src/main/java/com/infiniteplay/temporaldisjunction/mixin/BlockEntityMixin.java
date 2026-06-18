package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockEntity.class)
public abstract class BlockEntityMixin implements BlockEntityAccessor {

    @Shadow
    public abstract boolean isRemoved();

    @Shadow
    public abstract BlockPos getBlockPos();

    @Shadow
    @Nullable
    public abstract Level getLevel();

    @Unique
    private ItemStack[] prevStacks;


    @Override
    public void trackBlockEntityEvents() {
        Level level = this.getLevel();
        if (this instanceof Container container && !this.isRemoved() && level != null && !level.isClientSide()) {
            BlockPos pos = this.getBlockPos();
            String dimension = level.dimension().identifier().toString();
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3(pos.getX(), pos.getY(), pos.getZ()), dimension);

            if (prevStacks == null) {
                prevStacks = new ItemStack[container.getContainerSize()];
            }
            for (int slot = 0; slot < container.getContainerSize(); slot++) {

                if (TemporalDisjunctionMod.isServerClosed) {
                    return;
                }

                ItemStack currentStack = container.getItem(slot).copy();

                if (prevStacks[slot] == null) {
                    prevStacks[slot] = currentStack;
                }

                ItemStack prevStack = prevStacks[slot];

                if (!ItemStack.matches(currentStack, prevStack) && !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(prevStack) &&
                        !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(currentStack)) {


                    if (region == null || !region.isRewind) {
                        long time = region == null ? level.getGameTime() : region.time;
                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.BLOCK_ENTITY_INVENTORY_UPDATE, level.dimension(), pos, slot, prevStack);
                        RewindEngine.remember(dimension, time, memory);

                    }

                }

                prevStacks[slot] = currentStack;

            }

        }

    }
}
