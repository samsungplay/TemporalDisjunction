package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.IEntityAttributeInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.function.Consumer;

public class EntityReferencedEntityAttributeInstance extends AttributeInstance {
    private final Entity entity;

    public EntityReferencedEntityAttributeInstance(Holder<Attribute> type, Consumer<AttributeInstance> updateCallback, Entity entity) {
        super(type, updateCallback);
        this.entity = entity;
    }

    public Entity getEntity() {
        return entity;
    }

    @Override
    public void setBaseValue(double baseValue) {
        if (entity != null && !entity.level().isClientSide()) {
            double oldBaseValue = ((IEntityAttributeInstance) this).getBaseValue();
            rememberAttributeUpdate("setbasevalue", oldBaseValue);
        }
        super.setBaseValue(baseValue);
    }

    @Override
    public void addPermanentModifier(AttributeModifier modifier) {
        rememberModifierUpdate("add", modifier);
        super.addPermanentModifier(modifier);
    }

    @Override
    public void addTransientModifier(AttributeModifier modifier) {
        rememberModifierUpdate("add", modifier);
        super.addTransientModifier(modifier);
    }

    @Override
    public void removeModifier(AttributeModifier modifier) {
        if (entity != null && !entity.level().isClientSide()) {
            String updateType = ((IEntityAttributeInstance) this).getPersistentModifiers().containsValue(modifier)
                    ? "removePersistent"
                    : "removeTemporary";
            rememberAttributeUpdate(updateType, modifier);
        }
        super.removeModifier(modifier);
    }

    private void rememberModifierUpdate(String updateType, AttributeModifier modifier) {
        if (entity != null && !entity.level().isClientSide()) {
            rememberAttributeUpdate(updateType, modifier);
        }
    }

    private void rememberAttributeUpdate(String updateType, Object value) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                entity.position(),
                entity.level().dimension().identifier().toString()
        );

        if (region == null || !region.isRewind) {
            long time = region == null ? entity.level().getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.ENTITY_ATTRIBUTE_UPDATE,
                    entity.level().dimension(),
                    entity.position(),
                    entity.getUUID(),
                    this.getAttribute(),
                    updateType,
                    value
            );

            RewindEngine.remember(entity.level().dimension().identifier().toString(), time, memory);
        }
    }
}
