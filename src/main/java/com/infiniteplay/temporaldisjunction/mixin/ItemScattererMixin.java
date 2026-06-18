package com.infiniteplay.temporaldisjunction.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Containers.class)
public class ItemScattererMixin {

    @Unique
    private static ThreadLocal<Integer> totalCount = new ThreadLocal<>();

    @WrapOperation(
            method = "dropItemStack",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;split(I)Lnet/minecraft/world/item/ItemStack;")
    )
    private static ItemStack modifyItemSplit(ItemStack instance, int amount, Operation<ItemStack> original) {
        int k = Math.min(amount, totalCount.get());
        totalCount.set(totalCount.get() - k);
        return instance.copyWithCount(k);
    }

    @ModifyExpressionValue(
            method = "dropItemStack",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isEmpty()Z")
    )
    private static boolean modifyIsEmpty(boolean original) {
        return totalCount.get() <= 0;
    }

    @Inject(at = @At(value = "HEAD"), method = "dropItemStack")
    private static void spawn(Level world, double x, double y, double z, ItemStack stack, CallbackInfo info) {
        totalCount.set(stack.getCount());
    }

    @Inject(at = @At(value = "RETURN"), method = "dropItemStack")
    private static void spawnEnd(Level world, double x, double y, double z, ItemStack stack, CallbackInfo info) {
        totalCount.remove();
    }


}
