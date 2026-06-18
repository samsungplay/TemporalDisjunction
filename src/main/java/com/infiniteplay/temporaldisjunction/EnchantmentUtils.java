package com.infiniteplay.temporaldisjunction;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

public class EnchantmentUtils {
    public static boolean hasEnchantment(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        return getLevel(stack, enchantment) > 0;
    }

    public static int getLevel(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        for (Holder<Enchantment> holder : stack.getEnchantments().keySet()) {
            if (holder.is(enchantment)) {
                return stack.getEnchantments().getLevel(holder);
            }
        }
        return 0;
    }

    public static int getMaxFieldSize(int level) {
        return 3 + level;
    }

    private static float getMaxDeviation(int level) {
        double scaled = level / 6.0;
        return (float) (Math.pow(Math.tanh(scaled), 2) * level);
    }

    public static float getMinMultiplier(int level) {
        return 1.0f - getMaxDeviation(level);
    }

    public static float getMaxMultiplier(int level) {
        return 1.0f + getMaxDeviation(level);
    }

    public static Holder<Enchantment> getEnchantmentRegistryEntry(HolderLookup.Provider wrapperLookup, ResourceKey<Enchantment> enchantment) {
        return wrapperLookup.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment);
    }

    public static void addEnchantment(Level world, ItemStack stack, ResourceKey<Enchantment> enchantment, int level) {
        Holder<Enchantment> registryEntry = world.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(enchantment);
        stack.enchant(registryEntry, level);
    }
}
