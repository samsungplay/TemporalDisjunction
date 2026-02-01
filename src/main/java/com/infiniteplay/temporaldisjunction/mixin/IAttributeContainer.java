package com.infiniteplay.temporaldisjunction.mixin;


import net.minecraft.entity.attribute.AttributeContainer;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.registry.entry.RegistryEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(AttributeContainer.class)
public interface IAttributeContainer {
    @Accessor
    DefaultAttributeContainer getDefaultAttributes();
    @Accessor
    Map<RegistryEntry<EntityAttribute>, EntityAttributeInstance> getCustom();
}
