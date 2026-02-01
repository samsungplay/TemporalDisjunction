package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.IAttributeContainer;
import com.infiniteplay.temporaldisjunction.mixin.IEntityAttributeInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.AttributeContainer;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.registry.entry.RegistryEntry;
import org.jetbrains.annotations.Nullable;

public class EntityReferencedAttributeContainer extends AttributeContainer {

    private Entity entity;

    public EntityReferencedAttributeContainer(DefaultAttributeContainer defaultAttributes, Entity entity) {
        super(defaultAttributes);
        this.entity = entity;
    }

    public Entity getEntity() {
        return entity;
    }


    @Override
    public @Nullable EntityAttributeInstance getCustomInstance(RegistryEntry<EntityAttribute> attribute) {
        EntityAttributeInstance instance =

                ((IAttributeContainer) this).getCustom().computeIfAbsent(attribute, (attributex) -> {

                    EntityAttributeInstance instanceInit = ((IAttributeContainer) this).getDefaultAttributes().createOverride(this::updateTrackedStatus, attributex);


                    if (instanceInit == null) return instanceInit;

                    EntityAttributeInstance instance1 = new EntityReferencedEntityAttributeInstance(instanceInit.getAttribute(), ((IEntityAttributeInstance) instanceInit).getUpdateCallback(), this.entity);

                    instance1.setFrom(instanceInit);

                    return instance1;
                });


        return instance;
    }

    public void updateTrackedStatus(EntityAttributeInstance instance) {
        this.getPendingUpdate().add(instance);
        if (((EntityAttribute) instance.getAttribute().value()).isTracked()) {
            this.getTracked().add(instance);
        }

    }
}
