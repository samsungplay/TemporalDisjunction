package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.packets.TDUBlockEntitySyncS2CPacket;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.mojang.serialization.MapCodec;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

public class TemporalDisjunctionUnitBlock extends BaseEntityBlock {

    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final EnumProperty<StructureMode> MODE = EnumProperty.create("mode", StructureMode.class);

    protected TemporalDisjunctionUnitBlock(BlockBehaviour.Properties settings) {
        super(settings);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(MODE, StructureMode.DATA));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(TemporalDisjunctionUnitBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
        builder.add(MODE);
    }


    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TemporalDisjunctionUnitBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type) {
        if (world.isClientSide()) {
            return null;
        }
        return createTickerHelper(type, ModBlockEntities.TEMPORAL_DISJUNCTION_UNIT_BLOCK_ENTITY,
                (tickerWorld, pos, tickerState, blockEntity) -> blockEntity.tickServer((ServerLevel) tickerWorld));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (!world.isClientSide() && blockEntity instanceof TemporalDisjunctionUnitBlockEntity tdu) {

            TemporalDisjunctionMod.LOGGER.info("Syncing TDU block entity with player : " + player.getStringUUID());

            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            buf.writeBlockPos(blockEntity.getBlockPos());
            buf.writeFloat(tdu.maxFieldSize);
            buf.writeInt(tdu.fieldExtensionLevel);
            buf.writeInt(tdu.temporalIntensityLevel);
            buf.writeFloat(tdu.minTimeMultiplier);
            buf.writeFloat(tdu.maxTimeMultiplier);
            ServerPlayNetworking.send((ServerPlayer) player, new TDUBlockEntitySyncS2CPacket(buf));
            return InteractionResult.SUCCESS_SERVER;

        } else if (world.isClientSide() && blockEntity instanceof TemporalDisjunctionUnitBlockEntity tdu) {
            return tdu.usedBy(player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }


        return InteractionResult.PASS;


    }


    @Override
    public void setPlacedBy(Level world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack itemStack) {
        if (!world.isClientSide()) {
            if (placer != null) {
                BlockEntity blockEntity = world.getBlockEntity(pos);
                if (blockEntity instanceof StructureBlockEntity structureBlockEntity) {
                    structureBlockEntity.createdBy(placer);
                }
                if (blockEntity instanceof TemporalDisjunctionUnitBlockEntity tdu) {
                    int level = EnchantmentUtils.getLevel(itemStack, ModEnchantmentEffects.FIELD_EXTENSION);
                    tdu.maxFieldSize = EnchantmentUtils.getMaxFieldSize(level);
                    tdu.fieldExtensionLevel = level;
                    level = EnchantmentUtils.getLevel(itemStack, ModEnchantmentEffects.TEMPORAL_INTENSITY);
                    tdu.temporalIntensityLevel = level;
                    tdu.minTimeMultiplier = EnchantmentUtils.getMinMultiplier(level);
                    tdu.maxTimeMultiplier = EnchantmentUtils.getMaxMultiplier(level);
                }


            }


        }
    }


    @Override
    public BlockState playerWillDestroy(Level world, BlockPos pos, BlockState state, Player player) {
        if (!world.isClientSide()) {
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (blockEntity instanceof TemporalDisjunctionUnitBlockEntity tdu) {
                tdu.deInitRegion(true);


                if (player.gameMode() != GameType.CREATIVE) {
                    int level = tdu.fieldExtensionLevel;
                    ItemStack itemStack = new ItemStack(ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK, 1);

                    EnchantmentUtils.addEnchantment(world, itemStack, ModEnchantmentEffects.FIELD_EXTENSION, level);
                    level = tdu.temporalIntensityLevel;
                    EnchantmentUtils.addEnchantment(world, itemStack, ModEnchantmentEffects.TEMPORAL_INTENSITY, level);
                    popResource(world, pos, itemStack);
                }

            }

        }
        return super.playerWillDestroy(world, pos, state, player);
    }

    @Override
    public void destroy(LevelAccessor world, BlockPos pos, BlockState state) {
        if (!world.isClientSide()) {
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (blockEntity instanceof TemporalDisjunctionUnitBlockEntity tdu) {
                tdu.deInitRegion(true);
//               int level = ((QuantumEncapsulatorBlockEntity) blockEntity).level;
//               ItemStack itemStack = new ItemStack(ExampleMod.QUANTUM_ENCAPSULATOR_BLOCK,1);
//               itemStack.addEnchantment(ExampleMod.REACH,level);
//               dropStack((World) world,pos,itemStack);
            }

        }

        super.destroy(world, pos, state);
    }


    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }


    @Override
    protected void neighborChanged(BlockState state, Level world, BlockPos pos, Block sourceBlock, @Nullable Orientation wireOrientation, boolean notify) {

        world.setBlock(pos, state.setValue(ACTIVE, world.hasNeighborSignal(pos)), 3);
        if (world instanceof ServerLevel serverLevel) {

            BlockEntity blockEntity = world.getBlockEntity(pos);


            if (blockEntity instanceof StructureBlockEntity structureBlockEntity) {

                boolean bl = world.hasNeighborSignal(pos);

                boolean bl2 = structureBlockEntity.isPowered();
                if (bl && !bl2) {

                    structureBlockEntity.setPowered(true);
                    this.doAction(serverLevel, structureBlockEntity, true);
                } else if (!bl && bl2) {

                    structureBlockEntity.setPowered(false);
                    this.doAction(serverLevel, structureBlockEntity, false);
                }

            }
        }
    }


    private void doAction(ServerLevel world, StructureBlockEntity blockEntity, boolean powered) {

        //TemporalDisjunctionMod.LOGGER.info(blockEntity.getClass().getName());

        if (blockEntity instanceof TemporalDisjunctionUnitBlockEntity) {

            TemporalDisjunctionUnitBlockEntity entity = (TemporalDisjunctionUnitBlockEntity) blockEntity;

            entity.isRedstonePowered = powered;
            if (powered) {
                entity.initRegion(world);
            } else {
                entity.deInitRegion(true);
            }


        }


    }


}
