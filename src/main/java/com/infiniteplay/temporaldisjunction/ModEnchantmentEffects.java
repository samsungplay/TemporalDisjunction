package com.infiniteplay.temporaldisjunction;

import com.mojang.serialization.MapCodec;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.effect.EnchantmentEntityEffect;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class ModEnchantmentEffects {
    public static RegistryKey<Enchantment> FIELD_EXTENSION = of("field_extension");;
    public static RegistryKey<Enchantment> TEMPORAL_INTENSITY = of("temporal_intensity");
    public static RegistryKey<Enchantment> TEMPORAL_INSULATION = of("temporal_insulation_enchantment");
    public static MapCodec<FieldExtensionEnchantmentEffect> FIELD_EXTENSION_EFFECT;
    public static MapCodec<TemporalIntensityEnchantmentEffect> TEMPORAL_INTENSITY_EFFECT;
    public static MapCodec<TemporalInsulationEnchantmentEffect> TEMPORAL_INSULATION_EFFECT;

    private static RegistryKey<Enchantment> of(String path) {
        Identifier id = Identifier.of("temporaldisjunction", path);
        return RegistryKey.of(RegistryKeys.ENCHANTMENT, id);
    }

    private static <T extends EnchantmentEntityEffect> MapCodec<T> register(String id, MapCodec<T> codec) {
        return Registry.register(Registries.ENCHANTMENT_ENTITY_EFFECT_TYPE, Identifier.of("temporaldisjunction", id), codec);
    }

    public static void initialize() {
        FIELD_EXTENSION_EFFECT = register("field_extension_effect", FieldExtensionEnchantmentEffect.CODEC);
        TEMPORAL_INTENSITY_EFFECT = register("temporal_intensity_effect", TemporalIntensityEnchantmentEffect.CODEC);
        TEMPORAL_INSULATION_EFFECT = register("temporal_insulation_enchantment_effect", TemporalInsulationEnchantmentEffect.CODEC);
    }
}
