package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockEntity.class)
public abstract class BlockEntityMixin implements BlockEntityAccessor {

    @Shadow
    public abstract boolean isRemoved();

    @Shadow
    public abstract BlockPos getPos();

    @Shadow
    @Nullable
    public abstract World getWorld();

    @Unique
    private ItemStack[] prevStacks;


    @Override
    public void trackBlockEntityEvents() {
        if (this instanceof Inventory && !this.isRemoved() && this.getWorld() != null && !this.getWorld().isClient()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(this.getPos().getX(), this.getPos().getY(), this.getPos().getZ()), this.getWorld().getRegistryKey().getValue().toString());

            if (prevStacks == null) {
                prevStacks = new ItemStack[((Inventory) this).size()];
            }
            for (int slot = 0; slot < ((Inventory) this).size(); slot++) {

                if (TemporalDisjunctionMod.isServerClosed) {
                    return;
                }

                ItemStack currentStack = ((Inventory) this).getStack(slot).copy();

                if (prevStacks[slot] == null) {
                    prevStacks[slot] = currentStack;
                }

                ItemStack prevStack = prevStacks[slot];

                if (!ItemStack.areEqual(currentStack, prevStack) && !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(prevStack) &&
                        !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(currentStack)) {


                    if (region == null || !region.isRewind) {
                        long time = region == null ? this.getWorld().getTime() : region.time;
                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.BLOCK_ENTITY_INVENTORY_UPDATE, this.getWorld().getRegistryKey(), this.getPos(), slot, prevStack);
                        RewindEngine.remember(this.getWorld().getRegistryKey().getValue().toString(), time, memory);

                    }

                }

                prevStacks[slot] = currentStack;

            }

        }

    }
}
