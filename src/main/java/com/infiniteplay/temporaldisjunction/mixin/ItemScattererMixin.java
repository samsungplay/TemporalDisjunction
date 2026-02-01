package com.infiniteplay.temporaldisjunction.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ItemScatterer;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemScatterer.class)
public class ItemScattererMixin {

    @Unique
    private static ThreadLocal<Integer> totalCount = new ThreadLocal<>();

    @Unique
    private static ThreadLocal<World> world = new ThreadLocal<>();


    @WrapOperation(
            method="spawn(Lnet/minecraft/world/World;DDDLnet/minecraft/item/ItemStack;)V",
            at=@At(value="INVOKE", target="Lnet/minecraft/item/ItemStack;split(I)Lnet/minecraft/item/ItemStack;")
    )
    private static ItemStack modifyItemSplit(ItemStack instance, int amount, Operation<ItemStack> original) {
        int k = Math.min(world.get().random.nextInt(21) + 10, instance.getCount());
        totalCount.set(totalCount.get() - k);
        return instance.copyWithCount(k);
    }

    @ModifyExpressionValue(
            method="spawn(Lnet/minecraft/world/World;DDDLnet/minecraft/item/ItemStack;)V",
            at=@At(value="INVOKE", target="Lnet/minecraft/item/ItemStack;isEmpty()Z")
    )
    private static boolean modifyIsEmpty(boolean original) {
        return totalCount.get() <= 0;
    }

    @Inject(at=@At(value="HEAD"), method="spawn(Lnet/minecraft/world/World;DDDLnet/minecraft/item/ItemStack;)V")
    private static void spawn(World world, double x, double y, double z, ItemStack stack, CallbackInfo info) {
        ItemScattererMixin.world.set(world);
        totalCount.set(stack.getCount());
    }

    @Inject(at=@At(value="RETURN"), method="spawn(Lnet/minecraft/world/World;DDDLnet/minecraft/item/ItemStack;)V")
    private static void spawnEnd(World world, double x, double y, double z, ItemStack stack, CallbackInfo info) {
        ItemScattererMixin.world.remove();
        totalCount.remove();
    }


}
