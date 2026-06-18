package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;
import java.util.function.Consumer;

@Mixin(AttributeInstance.class)
public interface IEntityAttributeInstance {
    @Accessor("onDirty")
    Consumer<AttributeInstance> getUpdateCallback();

    @Accessor("permanentModifiers")
    Map<Identifier, AttributeModifier> getPersistentModifiers();

    @Accessor("baseValue")
    double getBaseValue();

    @Accessor("attribute")
    Holder<Attribute> getType();
}
