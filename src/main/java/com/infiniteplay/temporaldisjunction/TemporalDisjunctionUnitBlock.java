package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.packets.TDUBlockEntitySyncS2CPacket;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.entity.StructureBlockBlockEntity;
import net.minecraft.block.enums.StructureBlockMode;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.block.WireOrientation;
import org.jetbrains.annotations.Nullable;

public class TemporalDisjunctionUnitBlock extends BlockWithEntity {

    public static final BooleanProperty ACTIVE = BooleanProperty.of("active");
    public static final EnumProperty<StructureBlockMode> MODE = Properties.STRUCTURE_BLOCK_MODE;

    protected TemporalDisjunctionUnitBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(ACTIVE, false).with(MODE, StructureBlockMode.DATA));
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return createCodec(TemporalDisjunctionUnitBlock::new);
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
        builder.add(MODE);
    }


    @Override
    public @Nullable BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TemporalDisjunctionUnitBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        if (world.isClient()) {
            return null;
        }
        return validateTicker(type, ModBlockEntities.TEMPORAL_DISJUNCTION_UNIT_BLOCK_ENTITY,
                (tickerWorld, pos, tickerState, blockEntity) -> blockEntity.tickServer((ServerWorld) tickerWorld));
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (!world.isClient() && blockEntity instanceof TemporalDisjunctionUnitBlockEntity) {

            TemporalDisjunctionMod.LOGGER.info("Syncing TDU block entity with player : " + player.getUuidAsString());

            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeBlockPos(blockEntity.getPos());
            buf.writeFloat(((TemporalDisjunctionUnitBlockEntity) blockEntity).maxFieldSize);
            buf.writeInt(((TemporalDisjunctionUnitBlockEntity) blockEntity).fieldExtensionLevel);
            buf.writeInt(((TemporalDisjunctionUnitBlockEntity) blockEntity).temporalIntensityLevel);
            buf.writeFloat(((TemporalDisjunctionUnitBlockEntity) blockEntity).minTimeMultiplier);
            buf.writeFloat(((TemporalDisjunctionUnitBlockEntity) blockEntity).maxTimeMultiplier);
            ServerPlayNetworking.send((ServerPlayerEntity) player, new TDUBlockEntitySyncS2CPacket(buf));
            return ActionResult.SUCCESS_SERVER;

        } else if (world.isClient() && blockEntity instanceof TemporalDisjunctionUnitBlockEntity) {
            return ((TemporalDisjunctionUnitBlockEntity) blockEntity).openScreen(player) ? ActionResult.SUCCESS : ActionResult.PASS;
        }


        return ActionResult.PASS;


    }


    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack itemStack) {
        if (!world.isClient()) {
            if (placer != null) {
                BlockEntity blockEntity = world.getBlockEntity(pos);
                if (blockEntity instanceof StructureBlockBlockEntity) {
                    ((StructureBlockBlockEntity) blockEntity).setAuthor(placer);
                }
                if (blockEntity instanceof TemporalDisjunctionUnitBlockEntity) {
                    int level = EnchantmentUtils.getLevel(itemStack, ModEnchantmentEffects.FIELD_EXTENSION);
                    ((TemporalDisjunctionUnitBlockEntity) blockEntity).maxFieldSize = EnchantmentUtils.getMaxFieldSize(level);
                    ((TemporalDisjunctionUnitBlockEntity) blockEntity).fieldExtensionLevel = level;
                    level = EnchantmentUtils.getLevel(itemStack, ModEnchantmentEffects.TEMPORAL_INTENSITY);
                    ((TemporalDisjunctionUnitBlockEntity) blockEntity).temporalIntensityLevel = level;
                    ((TemporalDisjunctionUnitBlockEntity) blockEntity).minTimeMultiplier = EnchantmentUtils.getMinMultiplier(level);
                    ((TemporalDisjunctionUnitBlockEntity) blockEntity).maxTimeMultiplier = EnchantmentUtils.getMaxMultiplier(level);
                }


            }


        }
    }


    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient()) {
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (blockEntity instanceof TemporalDisjunctionUnitBlockEntity) {
                ((TemporalDisjunctionUnitBlockEntity) blockEntity).deInitRegion(true);


                if (player.getGameMode() != GameMode.CREATIVE) {
                    int level = ((TemporalDisjunctionUnitBlockEntity) blockEntity).fieldExtensionLevel;
                    ItemStack itemStack = new ItemStack(ModBlocks.TEMPORAL_DISJUNCTION_UNIT_BLOCK, 1);

                    EnchantmentUtils.addEnchantment(world, itemStack, ModEnchantmentEffects.FIELD_EXTENSION, level);
                    level = ((TemporalDisjunctionUnitBlockEntity) blockEntity).temporalIntensityLevel;
                    EnchantmentUtils.addEnchantment(world, itemStack, ModEnchantmentEffects.TEMPORAL_INTENSITY, level);
                    dropStack(world, pos, itemStack);
                }

            }

        }
        return super.onBreak(world, pos, state, player);
    }

    @Override
    public void onBroken(WorldAccess world, BlockPos pos, BlockState state) {
        if (!world.isClient()) {
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (blockEntity instanceof TemporalDisjunctionUnitBlockEntity) {
                ((TemporalDisjunctionUnitBlockEntity) blockEntity).deInitRegion(true);
//               int level = ((QuantumEncapsulatorBlockEntity) blockEntity).level;
//               ItemStack itemStack = new ItemStack(ExampleMod.QUANTUM_ENCAPSULATOR_BLOCK,1);
//               itemStack.addEnchantment(ExampleMod.REACH,level);
//               dropStack((World) world,pos,itemStack);
            }

        }

        super.onBroken(world, pos, state);
    }


    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }


    @Override
    public void neighborUpdate(BlockState state, World world, BlockPos pos, Block sourceBlock, @Nullable WireOrientation wireOrientation, boolean notify) {

        world.setBlockState(pos, state.with(ACTIVE, world.isReceivingRedstonePower(pos)));
        if (world instanceof ServerWorld) {

            BlockEntity blockEntity = world.getBlockEntity(pos);


            if (blockEntity instanceof StructureBlockBlockEntity) {

                StructureBlockBlockEntity structureBlockBlockEntity = (StructureBlockBlockEntity) blockEntity;
                boolean bl = world.isReceivingRedstonePower(pos);

                boolean bl2 = structureBlockBlockEntity.isPowered();
                if (bl && !bl2) {

                    structureBlockBlockEntity.setPowered(true);
                    this.doAction((ServerWorld) world, structureBlockBlockEntity, true);
                } else if (!bl && bl2) {

                    structureBlockBlockEntity.setPowered(false);
                    this.doAction((ServerWorld) world, structureBlockBlockEntity, false);
                }

            }
        }
    }


    private void doAction(ServerWorld world, StructureBlockBlockEntity blockEntity, boolean powered) {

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
