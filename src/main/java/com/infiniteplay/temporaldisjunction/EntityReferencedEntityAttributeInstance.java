package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.IEntityAttributeInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.registry.entry.RegistryEntry;

import java.util.function.Consumer;

public class EntityReferencedEntityAttributeInstance extends EntityAttributeInstance {
    private Entity entity;

    public EntityReferencedEntityAttributeInstance(RegistryEntry<EntityAttribute> type, Consumer<EntityAttributeInstance> updateCallback, Entity entity) {
        super(type, updateCallback);
        this.entity = entity;
    }


    public Entity getEntity() {
        return entity;
    }


    @Override
    public void setBaseValue(double baseValue) {
        if (entity != null && !entity.getEntityWorld().isClient()) {

            double oldBaseValue = ((IEntityAttributeInstance) this).getBaseValue();

//            TemporalDisjunctionMod.LOGGER.info("set base value called!!!" + entity.getType() + "," + oldBaseValue);
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

            if (region == null || !region.isRewind) {

                long time = region == null ? entity.getEntityWorld().getTime() : region.time;

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_ATTRIBUTE_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getEntityPos(), entity.getUuid(), this.getAttribute(), "setbasevalue", oldBaseValue);

                RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);


            }
        }
        super.setBaseValue(baseValue);
    }

    @Override
    public void addPersistentModifier(EntityAttributeModifier modifier) {
        if (entity != null && !entity.getEntityWorld().isClient()) {
//            TemporalDisjunctionMod.LOGGER.info("add persistent modifier called!!!" + entity.getType() + "," + modifier.getName());
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

            if (region == null || !region.isRewind) {

                long time = region == null ? entity.getEntityWorld().getTime() : region.time;

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_ATTRIBUTE_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getEntityPos(), entity.getUuid(), this.getAttribute(), "add", modifier);

                RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);


            }
        }
        super.addPersistentModifier(modifier);
    }

    @Override
    public void addTemporaryModifier(EntityAttributeModifier modifier) {
        if (entity != null && !entity.getEntityWorld().isClient()) {
//            TemporalDisjunctionMod.LOGGER.info("add temporary modifier called!!!" + entity.getType() + "," + modifier.getName());
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

            if (region == null || !region.isRewind) {

                long time = region == null ? entity.getEntityWorld().getTime() : region.time;

                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_ATTRIBUTE_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getEntityPos(), entity.getUuid(), this.getAttribute(), "add", modifier);

                RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);


            }
        }
        super.addTemporaryModifier(modifier);

    }


    @Override
    public void removeModifier(EntityAttributeModifier modifier) {
        if (entity != null && !entity.getEntityWorld().isClient()) {
//            TemporalDisjunctionMod.LOGGER.info("remove modifier called!!!" + entity.getType() + "," + modifier.getName());
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

            if (region == null || !region.isRewind) {

                long time = region == null ? entity.getEntityWorld().getTime() : region.time;


                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_ATTRIBUTE_UPDATE, entity.getEntityWorld().getRegistryKey(), entity.getEntityPos(), entity.getUuid(), this.getAttribute(), ((IEntityAttributeInstance) this).getPersistentModifiers().containsValue(modifier) ? "removePersistent" : "removeTemporary", modifier);

                RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);


            }

        }
        super.removeModifier(modifier);
    }
}
