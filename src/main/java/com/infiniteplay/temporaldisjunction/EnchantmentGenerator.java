package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricDynamicRegistryProvider;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentTarget;
import net.minecraft.world.item.enchantment.LevelBasedValue;

import java.util.concurrent.CompletableFuture;

public class EnchantmentGenerator extends FabricDynamicRegistryProvider {
    public EnchantmentGenerator(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registriesFuture) {
        super(output, registriesFuture);
    }

    @Override
    protected void configure(HolderLookup.Provider registries, Entries entries) {
        register(entries, ModEnchantmentEffects.FIELD_EXTENSION, Enchantment.enchantment(
                                Enchantment.definition(
                                        registries.lookupOrThrow(Registries.ITEM).getOrThrow(ItemTags.WEAPON_ENCHANTABLE),
                                        1,
                                        100,
                                        Enchantment.dynamicCost(1, 10),
                                        Enchantment.dynamicCost(1, 15),
                                        5,
                                        EquipmentSlotGroup.HAND
                                )
                        )
                        .withEffect(
                                EnchantmentEffectComponents.POST_ATTACK,
                                EnchantmentTarget.ATTACKER,
                                EnchantmentTarget.VICTIM,
                                new FieldExtensionEnchantmentEffect(LevelBasedValue.perLevel(0.4f, 0.2f))
                        )
        );

        register(entries, ModEnchantmentEffects.TEMPORAL_INTENSITY, Enchantment.enchantment(
                                Enchantment.definition(
                                        registries.lookupOrThrow(Registries.ITEM).getOrThrow(ItemTags.WEAPON_ENCHANTABLE),
                                        1,
                                        50,
                                        Enchantment.dynamicCost(1, 10),
                                        Enchantment.dynamicCost(1, 15),
                                        5,
                                        EquipmentSlotGroup.HAND
                                )
                        )
                        .withEffect(
                                EnchantmentEffectComponents.POST_ATTACK,
                                EnchantmentTarget.ATTACKER,
                                EnchantmentTarget.VICTIM,
                                new TemporalIntensityEnchantmentEffect(LevelBasedValue.perLevel(0.4f, 0.2f))
                        )
        );

        register(entries, ModEnchantmentEffects.TEMPORAL_INSULATION, Enchantment.enchantment(
                                Enchantment.definition(
                                        registries.lookupOrThrow(Registries.ITEM).getOrThrow(ItemTags.WEAPON_ENCHANTABLE),
                                        1,
                                        1,
                                        Enchantment.dynamicCost(1, 10),
                                        Enchantment.dynamicCost(1, 15),
                                        5,
                                        EquipmentSlotGroup.HAND
                                )
                        )
                        .withEffect(
                                EnchantmentEffectComponents.POST_ATTACK,
                                EnchantmentTarget.ATTACKER,
                                EnchantmentTarget.VICTIM,
                                new TemporalInsulationEnchantmentEffect(LevelBasedValue.perLevel(0.4f, 0.2f))
                        )
        );
    }

    private void register(Entries entries, ResourceKey<Enchantment> key, Enchantment.Builder builder, ResourceCondition... resourceConditions) {
        entries.add(key, builder.build(key.identifier()), resourceConditions);
    }

    @Override
    public String getName() {
        return "TemporalDisjunctionEnchantmentGenerator";
    }
}
