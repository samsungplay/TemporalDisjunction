package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.*;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.screen.BeaconScreenHandler;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.filter.FilteredMessage;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerCommonNetworkHandler;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.Cooldown;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(ServerPlayNetworkHandler.class)
public abstract class ServerPlayNetworkHandlerMixin extends ServerCommonNetworkHandler {

    @Shadow
    private int sequence;

    @Shadow
    public abstract void syncWithPlayerPosition();

    @Shadow
    public ServerPlayerEntity player;

    @Shadow
    public abstract void tick();

    @Shadow
    private int ticks;

    @Shadow
    private int lastTickMovePacketsCount;

    @Shadow
    private int movePacketsCount;

    @Shadow
    private boolean floating;

    @Shadow
    private int floatingTicks;

    @Shadow
    protected abstract int getMaxAllowedFloatingTicks(Entity vehicle);

    @Shadow
    @Final
    private static Logger LOGGER;

    @Shadow
    private double lastTickX;

    @Shadow
    private double lastTickY;

    @Shadow
    private double lastTickZ;

    @Shadow
    @Nullable
    private Entity topmostRiddenEntity;

    @Shadow
    private double lastTickRiddenX;

    @Shadow
    private double lastTickRiddenY;

    @Shadow
    private double lastTickRiddenZ;

    @Shadow
    private double updatedRiddenX;

    @Shadow
    private double updatedRiddenY;

    @Shadow
    private double updatedRiddenZ;

    @Shadow
    private boolean vehicleFloating;

    @Shadow
    private int vehicleFloatingTicks;

    @Shadow
    @Final
    private Cooldown messageCooldown;

    @Shadow
    @Final
    private Cooldown creativeItemDropCooldown;

    public ServerPlayNetworkHandlerMixin(MinecraftServer server, ClientConnection connection, ConnectedClientData clientData) {
        super(server, connection, clientData);
    }


    @Unique
    private void snapshotBlockEntity(BlockPos pos) {
        ServerWorld serverWorld = this.player.getEntityWorld();
        if (serverWorld.isChunkLoaded(pos)) {

            BlockEntity blockEntity = serverWorld.getBlockEntity(pos);
            if (blockEntity == null) {
                return;
            }
            String dimensionString = serverWorld.getRegistryKey().getValue().toString();
            RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));

            Vec3d vector = new Vec3d(pos.getX(), pos.getY(), pos.getZ());

            NbtCompound nbt = blockEntity.createNbt(serverWorld.getRegistryManager());


            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(vector, dimensionString);

            if (region == null || !region.isRewind) {
//                ExampleMod.log("block entity data saved: (prev data=) " + nbt);
                long time = region == null ? serverWorld.getTime() : region.time;
                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.BLOCK_ENTITY_UPDATE, dimension, pos, nbt);
                if (MemoryBundle.shouldSave(player, server, new Vec3d(pos.getX(), pos.getY(), pos.getZ()), memory)) {
                    RewindEngine.remember(dimensionString, time, memory);
                }
            }
        }

    }


    @Inject(
            method = "onUpdateBeacon",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/server/world/ServerWorld;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void onUpdateBeacon(UpdateBeaconC2SPacket packet, CallbackInfo ci) {
        ScreenHandler var3 = this.player.currentScreenHandler;
        if (var3 instanceof BeaconScreenHandler beaconScreenHandler) {
            if (!this.player.currentScreenHandler.canUse(this.player)) {
                return;
            }
            PropertyDelegate propertyDelegate = beaconScreenHandler.propertyDelegate;

            if (propertyDelegate instanceof BeaconPropertyDelegate) {
                snapshotBlockEntity(((BeaconPropertyDelegate) propertyDelegate).getBlockPos());
            }
        }
    }

    @ModifyExpressionValue(
            method = "onUpdateStructureBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/network/ServerPlayerEntity;isCreativeLevelTwoOp()Z"
            )
    )
    private boolean alwaysAllowStructureBlock(boolean original) {
        if (structureBlockC2SPacket != null) {
            return structureBlockC2SPacket.getMetadata().startsWith("tdu@");
        }
        return original;
    }


    @Unique
    private UpdateStructureBlockC2SPacket structureBlockC2SPacket;

    @Inject(
            method = "onUpdateStructureBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/server/world/ServerWorld;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void onUpdateStructureBlock(UpdateStructureBlockC2SPacket packet, CallbackInfo ci) {
        if (!this.player.isCreativeLevelTwoOp() && !packet.getMetadata().startsWith("tdu@")) {
            return;
        }
        this.structureBlockC2SPacket = packet;
        snapshotBlockEntity(packet.getPos());
    }

    @Inject(
            method = "onUpdateJigsaw",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/server/world/ServerWorld;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void onUpdateJigsawBlock(UpdateJigsawC2SPacket packet, CallbackInfo ci) {
        if (!this.player.isCreativeLevelTwoOp()) {
            return;
        }
        snapshotBlockEntity(packet.getPos());
    }


    @Inject(
            method = "onUpdateCommandBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/server/world/ServerWorld;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void onUpdateCommandBlock(UpdateCommandBlockC2SPacket packet, CallbackInfo ci) {
        if (!this.player.isCreativeLevelTwoOp()) {
            return;
        }
        snapshotBlockEntity(packet.getPos());
    }

    @Inject(at = @At(value = "HEAD"), method = "onSignUpdate")
    private void onUpdateSign(UpdateSignC2SPacket packet, List<FilteredMessage> signText, CallbackInfo ci) {
        snapshotBlockEntity(packet.getPos());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;sendPacket(Lnet/minecraft/network/packet/Packet;)V")
    )
    private boolean modifySendPacket(ServerPlayNetworkHandler instance, Packet packet) {
        return true;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;sequence:I", opcode = Opcodes.PUTFIELD, ordinal = 0)
    )
    private boolean modifySetSequence(ServerPlayNetworkHandler instance, int value) {
        return true;
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;syncWithPlayerPosition()V")
    )
    private boolean modifySyncWithPlayerPosition(ServerPlayNetworkHandler instance) {
        return shouldUpdateMovementCounters();
    }


    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayerEntity;lastX:D", opcode = Opcodes.PUTFIELD, ordinal = 0)
    )
    private boolean modifyLastXSet(ServerPlayerEntity instance, double value) {
        return shouldUpdateMovementCounters();
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayerEntity;lastY:D", opcode = Opcodes.PUTFIELD, ordinal = 0)
    )
    private boolean modifyLastYSet(ServerPlayerEntity instance, double value) {
        return shouldUpdateMovementCounters();
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayerEntity;lastZ:D", opcode = Opcodes.PUTFIELD, ordinal = 0)
    )
    private boolean modifyLastZSet(ServerPlayerEntity instance, double value) {
        return shouldUpdateMovementCounters();
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;playerTick()V")
    )
    private boolean modifyPlayerTick(ServerPlayerEntity player) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.getEntityPos(), player.getEntityWorld().getRegistryKey().getValue().toString());
        if (region != null && region.isRewind && SharedRegionClockManager.getClock(region.getTimeMultiplier()).shouldRun()) {
            ((ILivingEntity) player).invokeTickStatusEffects();
        }
        return TemporalDisjunctionUnit.shouldTick(region) || (TemporalDisjunctionUnit.isPlayerImmune(player) && SharedRegionClockManager.getClock(1.0f).shouldRun());
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;updatePositionAndAngles(DDDFF)V")
    )
    private boolean modifyUpdatePositionAndAngles(ServerPlayerEntity instance, double x, double y, double z, float yaw, float pitch) {
        return shouldTickMovement();
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;ticks:I", opcode = Opcodes.PUTFIELD)
    )
    private boolean modifyIncrementTicks(ServerPlayNetworkHandler instance, int value) {
        return shouldUpdateMovementCounters();
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;lastTickMovePacketsCount:I", opcode = Opcodes.PUTFIELD)
    )
    private boolean modifyLastTickMovePacketsCount(ServerPlayNetworkHandler instance, int value) {
        return shouldUpdateMovementCounters();
    }

    @ModifyExpressionValue(
            method = "tickMovement",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;isSleeping()Z")
    )
    private boolean modifyIsSleeping(boolean original) {
        if (!SharedRegionClockManager.getClock(1.0f).shouldRun()) {
            return true;
        }
        return original;
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;floating:Z", opcode = Opcodes.PUTFIELD)
    )
    private boolean modifyFloatingSet(ServerPlayNetworkHandler instance, boolean value) {
        return shouldTickMovement();
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;floatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1)
    )
    private boolean modifyFloatingTicks(ServerPlayNetworkHandler instance, int value) {
        return shouldTickMovement();
    }

    @WrapOperation(
            method = "tickMovement",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;topmostRiddenEntity:Lnet/minecraft/entity/Entity;", opcode = Opcodes.PUTFIELD, ordinal = 0)
    )
    private void modifySetTopmostRiddenEntity(ServerPlayNetworkHandler instance, Entity value, Operation<Void> original) {
        if (SharedRegionClockManager.getClock(1.0f).shouldRun()) {
            original.call(instance,value);
        } else {
            original.call(instance, new Entity(EntityType.ARROW, this.player.getEntityWorld()) {

                @Nullable
                @Override
                public LivingEntity getControllingPassenger() {
                    return null;
                }

                @Override
                protected void initDataTracker(DataTracker.Builder builder) {

                }

                @Override
                public boolean damage(ServerWorld world, DamageSource source, float amount) {
                    return false;
                }

                @Override
                protected void readCustomData(ReadView view) {

                }

                @Override
                protected void writeCustomData(WriteView view) {

                }
            });
        }
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;topmostRiddenEntity:Lnet/minecraft/entity/Entity;", opcode = Opcodes.PUTFIELD, ordinal = 1)
    )
    private boolean modifySetTopmostRiddenEntity2(ServerPlayNetworkHandler instance, Entity value) {

        return shouldTickMovement();
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;vehicleFloating:Z", opcode = Opcodes.PUTFIELD, ordinal = 1)
    )
    private boolean modifySetVehicleFloating(ServerPlayNetworkHandler instance, boolean value) {

        return shouldTickMovement();
    }

    @WrapWithCondition(
            method = "tickMovement",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;vehicleFloatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 2)
    )
    private boolean modifySetVehicleFloatingTicks(ServerPlayNetworkHandler instance, int value) {
        return shouldTickMovement();
    }

    @Unique
    private boolean shouldTickMovement() {
        if (this.player == null) {
            return SharedRegionClockManager.getClock(1.0f).shouldRun();
        }
        if (TemporalDisjunctionUnit.isPlayerImmune(this.player)) {
            return SharedRegionClockManager.getClock(1.0f).shouldRun();
        }
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                this.player.getEntityPos(),
                this.player.getEntityWorld().getRegistryKey().getValue().toString()
        );
        return TemporalDisjunctionUnit.shouldTick(region);
    }

    @Unique
    private boolean shouldUpdateMovementCounters() {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }



    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;baseTick()V")
    )
    private boolean modifyBaseTick(ServerPlayNetworkHandler instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Cooldown;tick()V")
    )
    private boolean modifyCooldownTick(Cooldown instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @ModifyExpressionValue(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getLastActionTime()J")
    )
    private long modifyPlayerLastActionTime(long original) {

        if (!SharedRegionClockManager.getClock(1.0f).shouldRun()) {
            return -1000L;
        }
        return original;
    }

}
