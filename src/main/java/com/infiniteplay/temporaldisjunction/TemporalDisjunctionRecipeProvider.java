package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.minecraft.data.recipe.RecipeExporter;
import net.minecraft.data.recipe.RecipeGenerator;
import net.minecraft.item.Items;
import net.minecraft.recipe.book.RecipeCategory;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.Identifier;

import java.util.concurrent.CompletableFuture;

public class TemporalDisjunctionRecipeProvider extends FabricRecipeProvider {
    public TemporalDisjunctionRecipeProvider(FabricDataOutput output, CompletableFuture<RegistryWrapper.WrapperLookup> registriesFuture) {
        super(output, registriesFuture);
    }

    @Override
    protected RecipeGenerator getRecipeGenerator(RegistryWrapper.WrapperLookup wrapperLookup, RecipeExporter recipeExporter) {
        return new RecipeGenerator(wrapperLookup, recipeExporter) {
            @Override
            public void generate() {

                createShaped(RecipeCategory.REDSTONE, Items.COMMAND_BLOCK)
                        .pattern("ODO")
                        .pattern("DSD")
                        .pattern("ODO")
                        .input('O', Items.COPPER_BLOCK)
                        .input('D', Items.DIAMOND_BLOCK)
                        .input('S', Items.OBSERVER)
                        .group("command_blocks")
                        .criterion(hasItem(Items.COPPER_BLOCK), conditionsFromItem(Items.COPPER_BLOCK))
                        .offerTo(exporter);

                createShaped(RecipeCategory.REDSTONE, Items.CHAIN_COMMAND_BLOCK)
                        .pattern("III")
                        .pattern("ICI")
                        .pattern("IHI")
                        .input('I', Items.OXIDIZED_COPPER)
                        .input('C', Items.COMMAND_BLOCK)
                        .input('H', Items.IRON_CHAIN)
                        .group("command_blocks")
                        .criterion(hasItem(Items.COMMAND_BLOCK), conditionsFromItem(Items.COMMAND_BLOCK))
                        .offerTo(exporter);

                createShaped(RecipeCategory.REDSTONE, Items.REPEATING_COMMAND_BLOCK)
                        .pattern("AAA")
                        .pattern("ACA")
                        .pattern("ARA")
                        .input('A', Items.AMETHYST_BLOCK)
                        .input('C', Items.CHAIN_COMMAND_BLOCK)
                        .input('R', Items.REPEATER)
                        .group("command_blocks")
                        .criterion(hasItem(Items.CHAIN_COMMAND_BLOCK), conditionsFromItem(Items.CHAIN_COMMAND_BLOCK))
                        .offerTo(exporter);

                createShapeless(RecipeCategory.TOOLS, ModItems.TEMPORAL_FRAGMENT, 9)
                        .input(ModItems.TEMPORAL_INGOT)
                        .group("temporal_materials")
                        .criterion(hasItem(ModItems.TEMPORAL_INGOT), conditionsFromItem(ModItems.TEMPORAL_INGOT))
                        .offerTo(exporter);

                createShapeless(RecipeCategory.TOOLS, ModItems.TEMPORAL_INGOT, 9)
                        .input(ModBlocks.TEMPORAL_BLOCK)
                        .group("temporal_materials")
                        .criterion(hasItem(ModBlocks.TEMPORAL_BLOCK), conditionsFromItem(ModBlocks.TEMPORAL_BLOCK))
                        .offerTo(exporter);

                createShaped(RecipeCategory.TOOLS, ModItems.TEMPORAL_INGOT)
                        .pattern("FFF")
                        .pattern("FFF")
                        .pattern("FFF")
                        .input('F', ModItems.TEMPORAL_FRAGMENT)
                        .group("temporal_materials")
                        .criterion(hasItem(ModItems.TEMPORAL_FRAGMENT), conditionsFromItem(ModItems.TEMPORAL_FRAGMENT))
                        .offerTo(exporter, RegistryKey.of(RegistryKeys.RECIPE, Identifier.of("temporaldisjunction", "temporal_ingot_from_fragments")));

                createShaped(RecipeCategory.TOOLS, ModBlocks.TEMPORAL_BLOCK)
                        .pattern("III")
                        .pattern("III")
                        .pattern("III")
                        .input('I', ModItems.TEMPORAL_INGOT)
                        .group("temporal_materials")
                        .criterion(hasItem(ModItems.TEMPORAL_INGOT), conditionsFromItem(ModItems.TEMPORAL_INGOT))
                        .offerTo(exporter);

                createShaped(RecipeCategory.COMBAT, ModItems.TEMPORAL_INSULATOR_BOOTS)
                        .pattern("I I")
                        .pattern("I I")
                        .input('I', ModItems.TEMPORAL_INGOT)
                        .group("temporal_armors")
                        .criterion(hasItem(ModItems.TEMPORAL_INGOT), conditionsFromItem(ModItems.TEMPORAL_INGOT))
                        .offerTo(exporter);

                createShaped(RecipeCategory.COMBAT, ModItems.TEMPORAL_INSULATOR_CHESTPLATE)
                        .pattern("I I")
                        .pattern("III")
                        .pattern("III")
                        .input('I', ModItems.TEMPORAL_INGOT)
                        .group("temporal_armors")
                        .criterion(hasItem(ModItems.TEMPORAL_INGOT), conditionsFromItem(ModItems.TEMPORAL_INGOT))
                        .offerTo(exporter);

                createShaped(RecipeCategory.COMBAT, ModItems.TEMPORAL_INSULATOR_LEGGINGS)
                        .pattern("III")
                        .pattern("I I")
                        .pattern("I I")
                        .input('I', ModItems.TEMPORAL_INGOT)
                        .group("temporal_armors")
                        .criterion(hasItem(ModItems.TEMPORAL_INGOT), conditionsFromItem(ModItems.TEMPORAL_INGOT))
                        .offerTo(exporter);

                createShaped(RecipeCategory.COMBAT, ModItems.TEMPORAL_INSULATOR_HELMET)
                        .pattern("III")
                        .pattern("I I")
                        .input('I', ModItems.TEMPORAL_INGOT)
                        .group("temporal_armors")
                        .criterion(hasItem(ModItems.TEMPORAL_INGOT), conditionsFromItem(ModItems.TEMPORAL_INGOT))
                        .offerTo(exporter);

                createShaped(RecipeCategory.REDSTONE, ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK)
                        .pattern("ECE")
                        .pattern("TRT")
                        .pattern("NBN")
                        .input('E', ModItems.TEMPORAL_ESSENCE)
                        .input('C', Items.CLOCK)
                        .input('T', ModBlocks.TEMPORAL_BLOCK)
                        .input('B', Items.ECHO_SHARD)
                        .input('N', Items.NETHERITE_BLOCK)
                        .input('R', Items.REPEATING_COMMAND_BLOCK)
                        .group("temporal_disjunction_unit")
                        .criterion(hasItem(ModItems.TEMPORAL_ESSENCE), conditionsFromItem(ModItems.TEMPORAL_ESSENCE))
                        .offerTo(exporter);

                createShaped(RecipeCategory.REDSTONE, ModItems.MTDU)
                        .pattern("ECE")
                        .pattern("IDI")
                        .pattern("TRT")
                        .input('E', ModItems.TEMPORAL_ESSENCE)
                        .input('C', Items.RECOVERY_COMPASS)
                        .input('I', ModBlocks.TEMPORAL_BLOCK)
                        .input('D', ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK)
                        .input('T', Items.ENDER_EYE)
                        .input('R', Items.REDSTONE_BLOCK)
                        .group("mtdu")
                        .criterion(hasItem(ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK), conditionsFromItem(ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK))
                        .offerTo(exporter);



            }
        };
    }

    @Override
    public String getName() {
        return "TemporalDisjunctionRecipeProvider";
    }
}
