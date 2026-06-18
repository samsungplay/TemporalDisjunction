package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerRecipeBook;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

@Mixin(ServerRecipeBook.class)
public class ServerRecipeBookMixin {

    @Inject(at = @At("HEAD"), method = "addRecipes")
    private void onUnlockRecipes(Collection<RecipeHolder<?>> recipes, ServerPlayer owner, CallbackInfoReturnable<Integer> info) {
        snapshotRecipeBook(owner, "unlock", recipes);
    }

    @Inject(at = @At("HEAD"), method = "removeRecipes")
    private void onLockRecipes(Collection<RecipeHolder<?>> recipes, ServerPlayer owner, CallbackInfoReturnable<Integer> info) {
        snapshotRecipeBook(owner, "lock", recipes);
    }

    private void snapshotRecipeBook(ServerPlayer owner, String action, Collection<RecipeHolder<?>> recipes) {
        String dimension = owner.level().dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(owner.position(), dimension);

        if (region == null || !region.isRewind) {
            long time = region == null ? owner.level().getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.RECIPE_BOOK_UPDATE,
                    owner.level().dimension(),
                    owner.position(),
                    owner.getUUID(),
                    action,
                    recipes
            );

            RewindEngine.remember(dimension, time, memory);
        }
    }
}
