package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.BeaconPropertyDelegate;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.EntityEventAccessor;
import com.infiniteplay.temporaldisjunction.MemoryBundle;
import com.infiniteplay.temporaldisjunction.ModComponents;
import com.infiniteplay.temporaldisjunction.ModItems;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;
import java.util.UUID;

@Mixin(Entity.class)
public abstract class EntityMixin implements EntityEventAccessor {
    @Unique
    private static final double MIN_POSITION_DELTA_SQ = 0.01;

    @Unique
    private static final float MIN_ROTATION_DELTA = 1.5f;

    @Unique
    private DisjunctionField lastEnteredRegion;

    @Unique
    private ItemStack[] prevStacks;

    @Unique
    private int[] prevIndices;

    @Unique
    private ItemStack[] enderChestPrevStacks;

    @Unique
    private AbstractContainerMenu playerLastScreenHandler;

    @Unique
    private Vec3 lastRecordedPos;

    @Unique
    private Vec2 lastRecordedRot;

    @Shadow
    private Vec3 deltaMovement;

    @Shadow
    public abstract EntityType<?> getType();

    @Shadow
    public abstract UUID getUUID();

    @Shadow
    public abstract String getStringUUID();

    @Shadow
    public abstract void saveWithoutId(ValueOutput output);

    @Shadow
    public abstract RegistryAccess registryAccess();

    @Shadow
    public abstract Level level();

    @Shadow
    public abstract Vec3 position();

    @Shadow
    public abstract Vec3 getDeltaMovement();

    @Shadow
    public abstract float getXRot();

    @Shadow
    public abstract float getYRot();

    @Shadow
    public abstract BlockPos blockPosition();

    @Shadow
    public abstract void setPose(Pose pose);

    @Shadow
    public abstract int getRemainingFireTicks();

    @Override
    public void trackEntityEvents(@Nullable DisjunctionField region) {
        try {
            long time = region != null ? region.time : this.level().getGameTime();

            if (this.getType() == EntityType.PLAYER) {
                trackPlayerEvents((ServerPlayer) (Object) this, region, time);
            } else {
                trackNonPlayerInventory(region, time);
            }

            trackMovement(time);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Unique
    private void trackPlayerEvents(ServerPlayer player, @Nullable DisjunctionField region, long time) {
        Container enderChestInventory = player.getEnderChestInventory();

        if (enderChestPrevStacks == null) {
            enderChestPrevStacks = new ItemStack[enderChestInventory.getContainerSize()];
        }

        for (int i = 0; i < enderChestInventory.getContainerSize(); i++) {
            ItemStack currentStack = enderChestInventory.getItem(i).copy();
            if (enderChestPrevStacks[i] == null) {
                enderChestPrevStacks[i] = currentStack;
            }

            ItemStack prevStack = enderChestPrevStacks[i];
            if (!ItemStack.matches(currentStack, prevStack) && shouldRemember(region)) {
                MemoryBundle memory = new MemoryBundle(
                        MemoryBundle.MemoryType.ENDER_CHEST_INVENTORY_UPDATE,
                        this.level().dimension(),
                        this.position(),
                        this.getUUID(),
                        i,
                        prevStack
                );
                RewindEngine.remember(dimensionString(), time, memory);
            }

            enderChestPrevStacks[i] = currentStack;
        }

        AbstractContainerMenu currentScreenHandler = player.containerMenu;
        if (playerLastScreenHandler == null) {
            playerLastScreenHandler = currentScreenHandler;
        }

        if (currentScreenHandler != null
                && (!currentScreenHandler.getClass().getName().equals(playerLastScreenHandler.getClass().getName())
                || prevStacks == null
                || prevIndices == null)) {
            rememberClosedScreen(playerLastScreenHandler, region, time);
            prevStacks = new ItemStack[currentScreenHandler.slots.size()];
            prevIndices = new int[currentScreenHandler.slots.size()];
            Arrays.fill(prevIndices, -1);
        }

        playerLastScreenHandler = currentScreenHandler;
        trackPlayerInventorySlots(player, region, time);
    }

    @Unique
    private void rememberClosedScreen(AbstractContainerMenu previousScreenHandler, @Nullable DisjunctionField region, long time) {
        if (previousScreenHandler == null || !shouldRemember(region)) {
            return;
        }

        BlockPos blockPos = null;
        boolean isEntity = false;
        UUID entityUUID = null;

        for (Slot slot : previousScreenHandler.slots) {
            if (slot.container instanceof BlockEntity blockEntity) {
                blockPos = blockEntity.getBlockPos();
                break;
            } else if (!(slot.container instanceof AbstractHorse) && slot.container instanceof Entity entity) {
                blockPos = entity.blockPosition();
                isEntity = true;
                entityUUID = entity.getUUID();
                break;
            }
        }

        if (blockPos != null && !isEntity) {
            rememberCloseScreen(time, "handled", blockPos);
        } else if (blockPos != null) {
            rememberCloseScreen(time, "entity", entityUUID);
        } else if (previousScreenHandler instanceof HorseInventoryMenu) {
            rememberCloseScreen(time, "horse", ((IMountScreenHandler) previousScreenHandler).getMount().getUUID());
        } else if (previousScreenHandler instanceof MerchantMenu) {
            Merchant merchant = ((IMerchantScreenHandler) previousScreenHandler).getMerchant();
            if (merchant instanceof Villager villager) {
                rememberCloseScreen(time, "villager", villager.getUUID());
            }
        } else if (previousScreenHandler instanceof BeaconMenu beaconMenu) {
            ContainerData beaconData = ((IBeaconMenu) beaconMenu).getBeaconData();
            if (beaconData instanceof BeaconPropertyDelegate beaconPropertyDelegate) {
                rememberCloseScreen(time, "handled", beaconPropertyDelegate.getBlockPos());
            }
        }
    }

    @Unique
    private void rememberCloseScreen(long time, String type, Object target) {
        MemoryBundle memory = new MemoryBundle(
                MemoryBundle.MemoryType.CLOSE_SCREEN,
                this.level().dimension(),
                this.position(),
                this.getUUID(),
                type,
                target
        );
        RewindEngine.remember(dimensionString(), time, memory);
    }

    @Unique
    private void trackPlayerInventorySlots(ServerPlayer player, @Nullable DisjunctionField region, long time) {
        if (player.containerMenu == null) {
            return;
        }

        int i = 0;
        for (Slot slot : player.containerMenu.slots) {
            if (!(slot.container instanceof net.minecraft.world.entity.player.Inventory)) {
                continue;
            }

            if (i >= prevStacks.length) {
                break;
            }

            int index = slot.getContainerSlot();
            ItemStack currentStack = slot.getItem().copy();

            if (prevIndices[i] == -1) {
                prevIndices[i] = index;
            }
            if (prevStacks[i] == null) {
                prevStacks[i] = currentStack;
            }

            ItemStack prevStack = prevStacks[i];
            int prevIndex = prevIndices[i];

            if (!ItemStack.matches(currentStack, prevStack)
                    && !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(prevStack)
                    && !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(currentStack)
                    && shouldRemember(region)) {
                MemoryBundle memory = new MemoryBundle(
                        MemoryBundle.MemoryType.PLAYER_INVENTORY_UPDATE,
                        this.level().dimension(),
                        this.position(),
                        this.getUUID(),
                        slot.container,
                        prevIndex,
                        prevStack
                );
                RewindEngine.remember(dimensionString(), time, memory);
            }

            prevStacks[i] = currentStack;
            prevIndices[i] = index;
            i++;
        }
    }

    @Unique
    private void trackNonPlayerInventory(@Nullable DisjunctionField region, long time) {
        Container inventory = getEntityInventory();
        if (inventory == null) {
            return;
        }

        int inventorySize = inventory.getContainerSize();
        if (prevStacks == null) {
            prevStacks = new ItemStack[inventorySize];
        } else if (prevStacks.length != inventorySize) {
            ItemStack[] resizedPrevStacks = new ItemStack[inventorySize];
            System.arraycopy(prevStacks, 0, resizedPrevStacks, 0, Math.min(prevStacks.length, inventorySize));
            for (int i = 0; i < resizedPrevStacks.length; i++) {
                if (resizedPrevStacks[i] == null) {
                    resizedPrevStacks[i] = ItemStack.EMPTY;
                }
            }
            prevStacks = resizedPrevStacks;
        }

        for (int i = 0; i < inventorySize; i++) {
            ItemStack currentStack = inventory.getItem(i).copy();
            if (prevStacks[i] == null) {
                prevStacks[i] = currentStack;
            }

            ItemStack prevStack = prevStacks[i];
            if (!ItemStack.matches(currentStack, prevStack)
                    && !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(prevStack)
                    && !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(currentStack)
                    && shouldRemember(region)) {
                MemoryBundle memory = new MemoryBundle(
                        MemoryBundle.MemoryType.ENTITY_INVENTORY_UPDATE,
                        this.level().dimension(),
                        this.position(),
                        this.getUUID(),
                        i,
                        prevStack
                );
                RewindEngine.remember(dimensionString(), time, memory);
            }

            prevStacks[i] = currentStack;
        }
    }

    @Unique
    private Container getEntityInventory() {
        Object self = this;
        if (self instanceof Container container) {
            return container;
        }
        if (self instanceof AbstractHorse horse) {
            return ((IHorseBaseEntity) horse).getInventory();
        }
        if (self instanceof InventoryCarrier inventoryCarrier) {
            return inventoryCarrier.getInventory();
        }
        return null;
    }

    @Unique
    private void trackMovement(long time) {
        Vec3 currentPos = this.position();
        Vec2 currentRot = new Vec2(this.getXRot(), this.getYRot());

        if (lastRecordedPos == null || lastRecordedRot == null) {
            snapshotPosition(currentPos, currentRot, time);
            return;
        }

        boolean moved = currentPos.distanceToSqr(lastRecordedPos) > MIN_POSITION_DELTA_SQ;
        boolean rotated = Math.abs(currentRot.x - lastRecordedRot.x) > MIN_ROTATION_DELTA
                || Math.abs(currentRot.y - lastRecordedRot.y) > MIN_ROTATION_DELTA;

        if (moved || rotated) {
            snapshotPosition(currentPos, currentRot, time);
        }
    }

    @Unique
    private void snapshotPosition(Vec3 pos, Vec2 rot, long time) {
        lastRecordedPos = pos;
        lastRecordedRot = rot;
        MemoryBundle memory = new MemoryBundle(
                MemoryBundle.MemoryType.ENTITY_POSITION,
                this.getUUID(),
                this.level().dimension(),
                pos,
                rot.x,
                rot.y,
                this.getDeltaMovement()
        );
        RewindEngine.remember(dimensionString(), time, memory);
    }

    @Inject(at = @At(value = "HEAD"), method = "tick")
    private void onTick(CallbackInfo info) {
        if (this.getType() == EntityType.PLAYER || this.getType() == EntityType.ITEM) {
            return;
        }

        DisjunctionField region = getCurrentRegion();
        if (region != null && (lastEnteredRegion == null || !lastEnteredRegion.equals(region)) && !this.level().isClientSide()) {
            Entity self = (Entity) (Object) this;
            if (lastEnteredRegion != null) {
                lastEnteredRegion.onLeaveRegion(self);
            }
            lastEnteredRegion = region;
            region.onEnterRegion(self);
        } else if (region == null && lastEnteredRegion != null && !this.level().isClientSide()) {
            lastEnteredRegion.onLeaveRegion((Entity) (Object) this);
            lastEnteredRegion = null;
        }
    }

    @Inject(at = @At(value = "HEAD"), method = "thunderHit", cancellable = true)
    private void onStruckByLightning(ServerLevel world, LightningBolt lightning, CallbackInfo info) {
        DisjunctionField region = getCurrentRegion();
        if (region != null && region.isRewind) {
            info.cancel();
        }
    }

    @Inject(at = @At(value = "HEAD"), method = "getDeltaMovement", cancellable = true)
    private void onGetVelocity(CallbackInfoReturnable<Vec3> info) {
        if (this.level().isClientSide()) {
            return;
        }

        DisjunctionField region = getCurrentRegion();
        Entity self = (Entity) (Object) this;
        if (region != null && region.isRewind && !TemporalDisjunctionUnit.isEntityImmune(self)) {
            info.setReturnValue(TemporalDisjunctionMod.entityVelocityMap.getOrDefault(this.getUUID(), this.deltaMovement));
        }
    }

    @Inject(at = @At(value = "HEAD"), method = "move", cancellable = true)
    private void onMove(MoverType movementType, Vec3 movement, CallbackInfo info) {
        if (this.level().isClientSide()) {
            return;
        }

        DisjunctionField region = getCurrentRegion();
        if (region != null && region.isRewind && !TemporalDisjunctionUnit.isEntityImmune((Entity) (Object) this)) {
            info.cancel();
        }
    }

    @Inject(at = @At("HEAD"), method = "setRemainingFireTicks")
    private void temporaldisjunction$rememberFireTicks(int fireTicks, CallbackInfo info) {
        if (this.level().isClientSide()) {
            return;
        }

        Entity self = (Entity) (Object) this;
        DisjunctionField region = getCurrentRegion();
        if (!shouldRemember(region) || TemporalDisjunctionUnit.isEntityImmune(self)) {
            return;
        }

        int previousFireTicks = this.getRemainingFireTicks();
        if (previousFireTicks == fireTicks) {
            return;
        }

        long time = region == null ? this.level().getGameTime() : region.time;
        MemoryBundle memory = new MemoryBundle(
                MemoryBundle.MemoryType.ENTITY_FIRE_TICKS,
                this.getUUID(),
                this.level().dimension(),
                this.position(),
                previousFireTicks
        );
        RewindEngine.remember(dimensionString(), time, memory);
    }

    @Inject(at = @At(value = "HEAD"), method = "setRemoved")
    private void onEntityDestroy(Entity.RemovalReason reason, CallbackInfo info) {
        if (this.level().isClientSide()) {
            return;
        }

        if ((Object) this instanceof LivingEntity && reason == Entity.RemovalReason.KILLED) {
            return;
        }

        if ((Object) this instanceof ItemEntity item && item.getItem().getItem() == ModItems.MTDU) {
            String fieldId = item.getItem().getOrDefault(ModComponents.FIELD_ID, "");
            item.getItem().set(ModComponents.FIELD_ID, "");
            if (!fieldId.isEmpty()) {
                TemporalDisjunctionUnit.deEncapsulateRegionServer(fieldId);
            }
        }

        DisjunctionField region = getCurrentRegion();
        if (!shouldRemember(region)) {
            return;
        }

        if (reason != Entity.RemovalReason.UNLOADED_TO_CHUNK && reason != Entity.RemovalReason.UNLOADED_WITH_PLAYER) {
            long time = region == null ? this.level().getGameTime() : region.time;
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, this.registryAccess());
            this.saveWithoutId(output);

            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.ENTITY_DESTROY,
                    this.getUUID(),
                    this.level().dimension(),
                    output,
                    this.getType(),
                    this.position(),
                    this.getYRot(),
                    this.getXRot()
            );
            RewindEngine.remember(dimensionString(), time, memory);
        }

        TemporalDisjunctionMod.entityVelocityMap.remove(this.getUUID());

        UUID thisUUID = UUID.fromString(this.getStringUUID());
        TemporalDisjunctionMod.attributeContainerMap.removeByValue(thisUUID);
        TemporalDisjunctionMod.attributeInstanceMap.removeByValue(thisUUID);
    }

    @Inject(at = @At(value = "TAIL"), method = "addPassenger(Lnet/minecraft/world/entity/Entity;)V")
    private void onEntityMount(Entity passenger, CallbackInfo info) {
        rememberPassengerChange(MemoryBundle.MemoryType.ENTITY_MOUNT, passenger);
    }

    @Inject(at = @At(value = "TAIL"), method = "removePassenger(Lnet/minecraft/world/entity/Entity;)V")
    private void onEntityDismount(Entity passenger, CallbackInfo info) {
        rememberPassengerChange(MemoryBundle.MemoryType.ENTITY_DISMOUNT, passenger);
    }

    @Unique
    private void rememberPassengerChange(MemoryBundle.MemoryType type, Entity passenger) {
        DisjunctionField region = getCurrentRegion();
        if (!shouldRemember(region) || this.level().isClientSide()) {
            return;
        }

        long time = region == null ? this.level().getGameTime() : region.time;
        MemoryBundle memory = new MemoryBundle(
                type,
                this.getUUID(),
                this.level().dimension(),
                this.position(),
                passenger.getUUID(),
                passenger.position()
        );
        RewindEngine.remember(dimensionString(), time, memory);
    }

    @Unique
    private DisjunctionField getCurrentRegion() {
        return TemporalDisjunctionUnit.getDisjunctionFieldOf(this.position(), dimensionString());
    }

    @Unique
    private boolean shouldRemember(@Nullable DisjunctionField region) {
        return region == null || !region.isRewind;
    }

    @Unique
    private String dimensionString() {
        return this.level().dimension().identifier().toString();
    }
}
