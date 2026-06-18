package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;


import java.util.concurrent.CompletableFuture;

public class TemporalDisjunctionRecipeProvider extends FabricRecipeProvider {


    public TemporalDisjunctionRecipeProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registriesFuture) {
        super(output, registriesFuture);
    }

    @Override
    public String getName() {
        return "TemporalDisjunctionRecipeProvider";
    }

    @Override
    protected RecipeProvider createRecipeProvider(HolderLookup.Provider provider, RecipeOutput recipeOutput) {
        return new RecipeProvider(provider, recipeOutput) {
            @Override
            public void buildRecipes() {
                shaped(RecipeCategory.REDSTONE, Items.COMMAND_BLOCK)
                        .pattern("ODO")
                        .pattern("DSD")
                        .pattern("ODO")
                        .define('O', Items.COPPER_BLOCK)
                        .define('D', Items.DIAMOND_BLOCK)
                        .define('S', Items.OBSERVER)
                        .group("command_blocks")
                        .unlockedBy(getHasName(Items.COPPER_BLOCK), has(Items.COPPER_BLOCK))
                        .save(output);

                shaped(RecipeCategory.REDSTONE, Items.CHAIN_COMMAND_BLOCK)
                        .pattern("III")
                        .pattern("ICI")
                        .pattern("IHI")
                        .define('I', Items.OXIDIZED_COPPER)
                        .define('C', Items.COMMAND_BLOCK)
                        .define('H', Items.IRON_CHAIN)
                        .group("command_blocks")
                        .unlockedBy(getHasName(Items.COMMAND_BLOCK), has(Items.COMMAND_BLOCK))
                        .save(output);

                shaped(RecipeCategory.REDSTONE, Items.REPEATING_COMMAND_BLOCK)
                        .pattern("AAA")
                        .pattern("ACA")
                        .pattern("ARA")
                        .define('A', Items.AMETHYST_BLOCK)
                        .define('C', Items.CHAIN_COMMAND_BLOCK)
                        .define('R', Items.REPEATER)
                        .group("command_blocks")
                        .unlockedBy(getHasName(Items.CHAIN_COMMAND_BLOCK), has(Items.CHAIN_COMMAND_BLOCK))
                        .save(output);

                shapeless(RecipeCategory.TOOLS, ModItems.TEMPORAL_FRAGMENT, 9)
                        .requires(ModItems.TEMPORAL_INGOT)
                        .group("temporal_materials")
                        .unlockedBy(getHasName(ModItems.TEMPORAL_INGOT), has(ModItems.TEMPORAL_INGOT))
                        .save(output);

                shapeless(RecipeCategory.TOOLS, ModItems.TEMPORAL_INGOT, 9)
                        .requires(ModBlocks.TEMPORAL_BLOCK)
                        .group("temporal_materials")
                        .unlockedBy(getHasName(ModBlocks.TEMPORAL_BLOCK), has(ModBlocks.TEMPORAL_BLOCK))
                        .save(output);

                shaped(RecipeCategory.TOOLS, ModItems.TEMPORAL_INGOT)
                        .pattern("FFF")
                        .pattern("FFF")
                        .pattern("FFF")
                        .define('F', ModItems.TEMPORAL_FRAGMENT)
                        .group("temporal_materials")
                        .unlockedBy(getHasName(ModItems.TEMPORAL_FRAGMENT), has(ModItems.TEMPORAL_FRAGMENT))
                        .save(output, recipeKey("temporal_ingot_from_fragments"));

                shaped(RecipeCategory.TOOLS, ModBlocks.TEMPORAL_BLOCK)
                        .pattern("III")
                        .pattern("III")
                        .pattern("III")
                        .define('I', ModItems.TEMPORAL_INGOT)
                        .group("temporal_materials")
                        .unlockedBy(getHasName(ModItems.TEMPORAL_INGOT), has(ModItems.TEMPORAL_INGOT))
                        .save(output);

                shaped(RecipeCategory.COMBAT, ModItems.TEMPORAL_INSULATOR_BOOTS)
                        .pattern("I I")
                        .pattern("I I")
                        .define('I', ModItems.TEMPORAL_INGOT)
                        .group("temporal_armors")
                        .unlockedBy(getHasName(ModItems.TEMPORAL_INGOT), has(ModItems.TEMPORAL_INGOT))
                        .save(output);

                shaped(RecipeCategory.COMBAT, ModItems.TEMPORAL_INSULATOR_CHESTPLATE)
                        .pattern("I I")
                        .pattern("III")
                        .pattern("III")
                        .define('I', ModItems.TEMPORAL_INGOT)
                        .group("temporal_armors")
                        .unlockedBy(getHasName(ModItems.TEMPORAL_INGOT), has(ModItems.TEMPORAL_INGOT))
                        .save(output);

                shaped(RecipeCategory.COMBAT, ModItems.TEMPORAL_INSULATOR_LEGGINGS)
                        .pattern("III")
                        .pattern("I I")
                        .pattern("I I")
                        .define('I', ModItems.TEMPORAL_INGOT)
                        .group("temporal_armors")
                        .unlockedBy(getHasName(ModItems.TEMPORAL_INGOT), has(ModItems.TEMPORAL_INGOT))
                        .save(output);

                shaped(RecipeCategory.COMBAT, ModItems.TEMPORAL_INSULATOR_HELMET)
                        .pattern("III")
                        .pattern("I I")
                        .define('I', ModItems.TEMPORAL_INGOT)
                        .group("temporal_armors")
                        .unlockedBy(getHasName(ModItems.TEMPORAL_INGOT), has(ModItems.TEMPORAL_INGOT))
                        .save(output);

                shaped(RecipeCategory.REDSTONE, ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK)
                        .pattern("ECE")
                        .pattern("TRT")
                        .pattern("NBN")
                        .define('E', ModItems.TEMPORAL_ESSENCE)
                        .define('C', Items.CLOCK)
                        .define('T', ModBlocks.TEMPORAL_BLOCK)
                        .define('B', Items.ECHO_SHARD)
                        .define('N', Items.NETHERITE_BLOCK)
                        .define('R', Items.REPEATING_COMMAND_BLOCK)
                        .group("temporal_disjunction_unit")
                        .unlockedBy(getHasName(ModItems.TEMPORAL_ESSENCE), has(ModItems.TEMPORAL_ESSENCE))
                        .save(output);

                shaped(RecipeCategory.REDSTONE, ModItems.MTDU)
                        .pattern("ECE")
                        .pattern("IDI")
                        .pattern("TRT")
                        .define('E', ModItems.TEMPORAL_ESSENCE)
                        .define('C', Items.RECOVERY_COMPASS)
                        .define('I', ModBlocks.TEMPORAL_BLOCK)
                        .define('D', ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK)
                        .define('T', Items.ENDER_EYE)
                        .define('R', Items.REDSTONE_BLOCK)
                        .group("mtdu")
                        .unlockedBy(getHasName(ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK), has(ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK))
                        .save(output);
            }
        };
    }

    private static ResourceKey<Recipe<?>> recipeKey(String name) {
        return ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath("temporaldisjunction", name));
    }
}
