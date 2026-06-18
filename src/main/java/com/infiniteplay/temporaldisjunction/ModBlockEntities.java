package com.infiniteplay.temporaldisjunction;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

public class ModBlockEntities {

    public static BlockEntityType<TemporalDisjunctionUnitBlockEntity> TEMPORAL_DISJUNCTION_UNIT_BLOCK_ENTITY;

    private static <T extends BlockEntity> BlockEntityType<T> register(
            String name,
            FabricBlockEntityTypeBuilder.Factory<? extends T> entityFactory,
            Block... blocks
    ) {
        Identifier id = Identifier.fromNamespaceAndPath("temporaldisjunction", name);
        return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, FabricBlockEntityTypeBuilder.<T>create(entityFactory, blocks).build());
    }

    public static void initialize() {
        TEMPORAL_DISJUNCTION_UNIT_BLOCK_ENTITY = register("temporal_disjunction_unit_block_entity", TemporalDisjunctionUnitBlockEntity::new, ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK);
    }

}
