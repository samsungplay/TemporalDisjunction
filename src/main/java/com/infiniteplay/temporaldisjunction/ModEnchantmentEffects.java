package com.infiniteplay.temporaldisjunction;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;

public class ModEnchantmentEffects {
    public static ResourceKey<Enchantment> FIELD_EXTENSION = of("field_extension");
    public static ResourceKey<Enchantment> TEMPORAL_INTENSITY = of("temporal_intensity");
    public static ResourceKey<Enchantment> TEMPORAL_INSULATION = of("temporal_insulation_enchantment");
    public static MapCodec<FieldExtensionEnchantmentEffect> FIELD_EXTENSION_EFFECT;
    public static MapCodec<TemporalIntensityEnchantmentEffect> TEMPORAL_INTENSITY_EFFECT;
    public static MapCodec<TemporalInsulationEnchantmentEffect> TEMPORAL_INSULATION_EFFECT;

    private static ResourceKey<Enchantment> of(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("temporaldisjunction", path));
    }

    private static <T extends EnchantmentEntityEffect> MapCodec<T> register(String id, MapCodec<T> codec) {
        return Registry.register(
                BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE,
                Identifier.fromNamespaceAndPath("temporaldisjunction", id),
                codec
        );
    }

    public static void initialize() {
        FIELD_EXTENSION_EFFECT = register("field_extension_effect", FieldExtensionEnchantmentEffect.CODEC);
        TEMPORAL_INTENSITY_EFFECT = register("temporal_intensity_effect", TemporalIntensityEnchantmentEffect.CODEC);
        TEMPORAL_INSULATION_EFFECT = register("temporal_insulation_enchantment_effect", TemporalInsulationEnchantmentEffect.CODEC);
    }
}
