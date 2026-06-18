package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.IAttributeContainer;
import com.infiniteplay.temporaldisjunction.mixin.IEntityAttributeInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import org.jetbrains.annotations.Nullable;

public class EntityReferencedAttributeContainer extends AttributeMap {

    private final Entity entity;

    public EntityReferencedAttributeContainer(AttributeSupplier defaultAttributes, Entity entity) {
        super(defaultAttributes);
        this.entity = entity;
    }

    public Entity getEntity() {
        return entity;
    }

    @Override
    public @Nullable AttributeInstance getInstance(Holder<Attribute> attribute) {
        return ((IAttributeContainer) this).getCustom().computeIfAbsent(attribute, key -> {
            AttributeInstance instanceInit = ((IAttributeContainer) this).getDefaultAttributes().createInstance(this::updateTrackedStatus, key);
            if (instanceInit == null) {
                return null;
            }

            AttributeInstance instance = new EntityReferencedEntityAttributeInstance(
                    instanceInit.getAttribute(),
                    ((IEntityAttributeInstance) instanceInit).getUpdateCallback(),
                    this.entity
            );
            instance.replaceFrom(instanceInit);
            return instance;
        });
    }

    public void updateTrackedStatus(AttributeInstance instance) {
        this.getAttributesToUpdate().add(instance);
        if (instance.getAttribute().value().isClientSyncable()) {
            this.getAttributesToSync().add(instance);
        }
    }
}
