package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;
import java.util.function.Consumer;

@Mixin(EntityAttributeInstance.class)
public interface IEntityAttributeInstance {
    @Accessor
    Consumer<EntityAttributeInstance> getUpdateCallback();

    @Accessor
    Map<Identifier, EntityAttributeModifier> getPersistentModifiers();

    @Accessor
    double getBaseValue();

    @Accessor
    RegistryEntry<EntityAttribute> getType();
}
