package com.infiniteplay.temporaldisjunction;

import net.minecraft.item.equipment.ArmorMaterial;
import net.minecraft.item.equipment.EquipmentAsset;
import net.minecraft.item.equipment.EquipmentAssetKeys;
import net.minecraft.item.equipment.EquipmentType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

import java.util.Map;

public class TemporalInsulatorSuitMaterial {
    public static final int BASE_DURABILITY = 15;
    public static final RegistryKey<EquipmentAsset> TEMPORAL_INSULATOR_SUIT_MATERIAL = RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, Identifier.of("temporaldisjunction", "temporal_insulator"));

    public static final ArmorMaterial INSTANCE = new ArmorMaterial(
            BASE_DURABILITY,
            Map.of(
                    EquipmentType.HELMET, 3,
                    EquipmentType.CHESTPLATE, 8,
                    EquipmentType.LEGGINGS, 6,
                    EquipmentType.BOOTS, 3
            ),
            5,
            SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE,
            0.0F,
            0.0F,
            ItemTags.REPAIRS_NETHERITE_ARMOR,
            TEMPORAL_INSULATOR_SUIT_MATERIAL
    );
}
