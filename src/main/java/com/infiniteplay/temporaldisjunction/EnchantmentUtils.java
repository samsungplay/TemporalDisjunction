package com.infiniteplay.temporaldisjunction;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.World;

import java.util.Optional;

public class EnchantmentUtils {
    public static boolean hasEnchantment(ItemStack stack, RegistryKey<Enchantment> enchantment) {
        return stack.getEnchantments().getEnchantments().toString().
                contains(enchantment.getValue().toString());
    }



    public static int getLevel(ItemStack stack, RegistryKey<Enchantment> enchantment){
        for (RegistryEntry<Enchantment> enchantments : stack.getEnchantments().getEnchantments()){
            if (enchantments.toString().contains(enchantment.getValue().toString())){
                return stack.getEnchantments().getLevel(enchantments);
            }
        }
        return 0;
    }

    public static int getMaxFieldSize(int level) {
        return 3 + level;
    }

    private static float getMaxDeviation(int level) {
        double scaled = level / 6.0;
        return (float)(Math.pow(Math.tanh(scaled), 2) * level);
    }

    public static float getMinMultiplier(int level) {
        return 1.0f - getMaxDeviation(level); // may go below 0
    }

    public static float getMaxMultiplier(int level) {
        return 1.0f + getMaxDeviation(level);
    }

    public static RegistryEntry<Enchantment> getEnchantmentRegistryEntry(RegistryWrapper.WrapperLookup wrapperLookup, RegistryKey<Enchantment> enchantment) {
        Registry<Enchantment> reg = (Registry<Enchantment>) wrapperLookup.getOrThrow(RegistryKeys.ENCHANTMENT);
        Optional<RegistryEntry.Reference<Enchantment>> optional = reg.getEntry(enchantment.getValue());
        RegistryEntry.Reference<Enchantment> registryEntry = optional.orElseThrow();
        return registryEntry;
    }

    public static void addEnchantment(World world, ItemStack stack, RegistryKey<Enchantment> enchantment, int level){

        DynamicRegistryManager drm = world.getRegistryManager();
        Registry<Enchantment> reg = drm.getOrThrow(RegistryKeys.ENCHANTMENT);
        Optional<RegistryEntry.Reference<Enchantment>> optional = reg.getEntry(enchantment.getValue());
        RegistryEntry.Reference<Enchantment> registryEntry = optional.orElseThrow();
        stack.addEnchantment(registryEntry, level);

    }

}
