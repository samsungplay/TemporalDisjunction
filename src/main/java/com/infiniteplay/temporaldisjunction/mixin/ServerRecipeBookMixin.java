package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerRecipeBook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

@Mixin(ServerRecipeBook.class)
public class ServerRecipeBookMixin {

    @Inject(at=@At(value="HEAD"),method="unlockRecipes")
    private void onUnlockRecipes(Collection<RecipeEntry<?>> recipes, ServerPlayerEntity owner, CallbackInfoReturnable<Integer> info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(owner.getEntityPos(),owner.getEntityWorld().getRegistryKey().getValue().toString());

        if(region == null || !region.isRewind) {

            long time = region == null ? owner.getEntityWorld().getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.RECIPE_BOOK_UPDATE,owner.getEntityWorld().getRegistryKey(),owner.getEntityPos(),owner.getUuid(),"unlock",recipes);

            RewindEngine.remember(owner.getEntityWorld().getRegistryKey().getValue().toString(),time,memory);


//            ExampleMod.logPlayer(owner,"criterion+");x
        }

    }

    @Inject(at=@At(value="HEAD"),method="lockRecipes")
    private void onLockRecipes(Collection<RecipeEntry<?>> recipes, ServerPlayerEntity owner, CallbackInfoReturnable<Integer> info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(owner.getEntityPos(),owner.getEntityWorld().getRegistryKey().getValue().toString());


        if(region == null || !region.isRewind) {

            long time = region == null ? owner.getEntityWorld().getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.RECIPE_BOOK_UPDATE,owner.getEntityWorld().getRegistryKey(),owner.getEntityPos(),owner.getUuid(),"lock",recipes);

            RewindEngine.remember(owner.getEntityWorld().getRegistryKey().getValue().toString(),time,memory);

//            ExampleMod.logPlayer(owner,"criterion-");
        }
    }
}
