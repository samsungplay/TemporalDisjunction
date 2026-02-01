package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.equipment.EquipmentType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

import java.util.function.Function;

public class ModItems {
    public static final Item TEMPORAL_INGOT = register("temporal_ingot", Item::new, new Item.Settings().maxCount(64).rarity(Rarity.UNCOMMON));
    public static final Item MTDU = register("mtdu", MTDUItem::new, new Item.Settings().maxCount(1).rarity(Rarity.EPIC));
    public static final Item TEMPORAL_FRAGMENT = register("temporal_fragment", Item::new, new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON));
    public static final Item TEMPORAL_ESSENCE = register("temporal_essence", Item::new, new Item.Settings().maxCount(1).rarity(Rarity.RARE));

    public static final Item TEMPORAL_INSULATOR_HELMET = register(
            "temporal_insulator_helmet",
            Item::new,
            new Item.Settings().armor(TemporalInsulatorSuitMaterial.INSTANCE, EquipmentType.HELMET).maxDamage(EquipmentType.HELMET.getMaxDamage(TemporalInsulatorSuitMaterial.BASE_DURABILITY)).rarity(Rarity.RARE)
    );
    public static final Item TEMPORAL_INSULATOR_CHESTPLATE = register("temporal_insulator_chestplate",
           Item::new,
            new Item.Settings().armor(TemporalInsulatorSuitMaterial.INSTANCE, EquipmentType.CHESTPLATE).maxDamage(EquipmentType.CHESTPLATE.getMaxDamage(TemporalInsulatorSuitMaterial.BASE_DURABILITY)).rarity(Rarity.RARE)
    );

    public static final Item TEMPORAL_INSULATOR_LEGGINGS = register(
            "temporal_insulator_leggings",
            Item::new,
            new Item.Settings().armor(TemporalInsulatorSuitMaterial.INSTANCE, EquipmentType.LEGGINGS).maxDamage(EquipmentType.LEGGINGS.getMaxDamage(TemporalInsulatorSuitMaterial.BASE_DURABILITY)).rarity(Rarity.RARE)
    );

    public static final Item TEMPORAL_INSULATOR_BOOTS = register(
            "temporal_insulator_boots",
            Item::new,
            new Item.Settings().armor(TemporalInsulatorSuitMaterial.INSTANCE, EquipmentType.BOOTS).maxDamage(EquipmentType.BOOTS.getMaxDamage(TemporalInsulatorSuitMaterial.BASE_DURABILITY)).rarity(Rarity.RARE)
    );

    public static void initialize() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS)
                .register((itemGroup) -> {
                    itemGroup.add(TEMPORAL_INGOT);
                    itemGroup.add(TEMPORAL_FRAGMENT);
                    itemGroup.add(TEMPORAL_ESSENCE);
                });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.REDSTONE)
                .register((itemGroup) -> {
                    itemGroup.add(MTDU);
                });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT)
                .register((itemGroup) -> {
                    itemGroup.add(TEMPORAL_INSULATOR_HELMET);
                    itemGroup.add(TEMPORAL_INSULATOR_CHESTPLATE);
                    itemGroup.add(TEMPORAL_INSULATOR_LEGGINGS);
                    itemGroup.add(TEMPORAL_INSULATOR_BOOTS);
                });
    }
    public static Item register(String name, Function<Item.Settings, Item> itemFactory, Item.Settings settings) {
        // Create the item key.
        RegistryKey<Item> itemKey = RegistryKey.of(RegistryKeys.ITEM, Identifier.of("temporaldisjunction", name));

        // Create the item instance.
        Item item = itemFactory.apply(settings.registryKey(itemKey));

        // Register the item.
        Registry.register(Registries.ITEM, itemKey, item);

        return item;
    }

}