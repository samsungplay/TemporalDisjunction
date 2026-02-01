package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModBlockEntities {

    public static BlockEntityType<TemporalDisjunctionUnitBlockEntity> TEMPORAL_DISJUNCTION_UNIT_BLOCK_ENTITY;

    private static <T extends BlockEntity> BlockEntityType<T> register(
            String name,
            FabricBlockEntityTypeBuilder.Factory<? extends T> entityFactory,
            Block... blocks
    ) {
        Identifier id = Identifier.of("temporaldisjunction", name);
        return Registry.register(Registries.BLOCK_ENTITY_TYPE, id, FabricBlockEntityTypeBuilder.<T>create(entityFactory, blocks).build());
    }

    public static void initialize() {
        TEMPORAL_DISJUNCTION_UNIT_BLOCK_ENTITY = register("temporal_disjunction_unit_block_entity", TemporalDisjunctionUnitBlockEntity::new, ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK);
    }

}
