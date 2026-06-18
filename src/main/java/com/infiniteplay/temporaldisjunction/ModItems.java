package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Rarity;

import java.util.function.Function;

public class ModItems {

    public static final Item TEMPORAL_INGOT = register("temporal_ingot", Item::new, new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON));
    public static final Item MTDU = register("mtdu", MTDUItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    public static final Item TEMPORAL_FRAGMENT = register("temporal_fragment", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    public static final Item TEMPORAL_ESSENCE = register("temporal_essence", Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    public static final Item TEMPORAL_INSULATOR_HELMET = register(
            "temporal_insulator_helmet",
            Item::new,
            new Item.Properties().humanoidArmor(TemporalInsulatorSuitMaterial.INSTANCE, ArmorType.HELMET).durability(ArmorType.HELMET.getDurability(TemporalInsulatorSuitMaterial.BASE_DURABILITY)).rarity(Rarity.RARE)
    );
    public static final Item TEMPORAL_INSULATOR_CHESTPLATE = register("temporal_insulator_chestplate",
           Item::new,
            new Item.Properties().humanoidArmor(TemporalInsulatorSuitMaterial.INSTANCE, ArmorType.CHESTPLATE).durability(ArmorType.CHESTPLATE.getDurability(TemporalInsulatorSuitMaterial.BASE_DURABILITY)).rarity(Rarity.RARE)
    );

    public static final Item TEMPORAL_INSULATOR_LEGGINGS = register(
            "temporal_insulator_leggings",
            Item::new,
            new Item.Properties().humanoidArmor(TemporalInsulatorSuitMaterial.INSTANCE, ArmorType.LEGGINGS).durability(ArmorType.LEGGINGS.getDurability(TemporalInsulatorSuitMaterial.BASE_DURABILITY)).rarity(Rarity.RARE)
    );

    public static final Item TEMPORAL_INSULATOR_BOOTS = register(
            "temporal_insulator_boots",
            Item::new,
            new Item.Properties().humanoidArmor(TemporalInsulatorSuitMaterial.INSTANCE, ArmorType.BOOTS).durability(ArmorType.BOOTS.getDurability(TemporalInsulatorSuitMaterial.BASE_DURABILITY)).rarity(Rarity.RARE)
    );

    public static void initialize() {


        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register((creativeTab) -> {
            creativeTab.accept(TEMPORAL_INGOT);
            creativeTab.accept(TEMPORAL_FRAGMENT);
            creativeTab.accept(TEMPORAL_ESSENCE);
        });


        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.REDSTONE_BLOCKS).register((creativeTab) -> {
            creativeTab.accept(MTDU);
        });


        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register((creativeTab) -> {
            creativeTab.accept(TEMPORAL_INSULATOR_HELMET);
            creativeTab.accept(TEMPORAL_INSULATOR_CHESTPLATE);
            creativeTab.accept(TEMPORAL_INSULATOR_LEGGINGS);
            creativeTab.accept(TEMPORAL_INSULATOR_BOOTS);
        });

    }
    public static Item register(String name, Function<Item.Properties, Item> itemFactory, Item.Properties settings) {
        // Create the item key.
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("temporaldisjunction", name));

        // Create the item instance.
        Item item = itemFactory.apply(settings.setId(itemKey));

        // Register the item.
        Registry.register(BuiltInRegistries.ITEM, itemKey, item);

        return item;
    }

    private static ResourceKey<CreativeModeTab> vanillaTab(String name) {
        return ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace(name));
    }
}
