package com.infiniteplay.temporaldisjunction;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

import java.util.Map;

public class TemporalInsulatorSuitMaterial {
    public static final int BASE_DURABILITY = 15;
    public static final ResourceKey<EquipmentAsset> TEMPORAL_INSULATOR_SUIT_MATERIAL = ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("temporaldisjunction", "temporal_insulator"));

    public static final ArmorMaterial INSTANCE = new ArmorMaterial(
            BASE_DURABILITY,
            Map.of(
                    ArmorType.HELMET, 3,
                    ArmorType.CHESTPLATE, 8,
                    ArmorType.LEGGINGS, 6,
                    ArmorType.BOOTS, 3
            ),
            5,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            0.0F,
            0.0F,
            ItemTags.REPAIRS_NETHERITE_ARMOR,
            TEMPORAL_INSULATOR_SUIT_MATERIAL
    );
}
