package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.*;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKey;
import net.minecraft.screen.*;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.NbtWriteView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.ErrorReporter;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.Merchant;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;
import java.util.Iterator;
import java.util.UUID;

@Mixin(Entity.class)
public abstract class EntityMixin implements EntityEventAccessor {

    private DisjunctionField lastEnteredRegion;

    @Shadow
    public abstract EntityType<?> getType();

    
    @Shadow
    public abstract UUID getUuid();


    @Shadow
    public float yaw;

    @Shadow
    public float pitch;

    @Shadow
    private Vec3d velocity;


    @Shadow
    public abstract String getUuidAsString();


    @Shadow
    public abstract void writeData(WriteView view);

    @Shadow
    public abstract ErrorReporter.Context getErrorReporterContext();

    @Shadow
    @Final
    private static Logger LOGGER;

    @Shadow
    public abstract DynamicRegistryManager getRegistryManager();

    @Shadow
    public abstract void setPos(double x, double y, double z);

    @Shadow
    public abstract void setBoundingBox(Box boundingBox);

    @Shadow
    protected abstract Box calculateBoundingBox();


    @Shadow
    protected abstract boolean getFlag(int index);

    @Shadow
    public abstract BlockPos getWorldSpawnPos(ServerWorld world, BlockPos basePos);

    @Shadow
    @Nullable
    private Entity.RemovalReason removalReason;

    @Shadow
    public abstract void setPose(EntityPose pose);

    @Shadow
    public abstract void updatePosition(double x, double y, double z);

    @Shadow
    public abstract double getX();

    @Shadow
    public abstract double getY();

    @Shadow
    public abstract double getZ();


    @Shadow
    public abstract float getPitch();

    @Shadow
    public abstract float getYaw();

    @Shadow
    public abstract Vec3d getVelocity();

    @Shadow
    public abstract Vec3d getEntityPos();

    @Shadow
    public abstract World getEntityWorld();

    @Unique
    private ItemStack[] prevStacks;

    @Unique
    private int[] prevIndices = null;

    @Unique
    private ItemStack[] enderChestPrevStacks;

    @Unique
    private ScreenHandler playerLastScreenHandler;

    @Unique
    private EntityLocation prevEntityLocation;


    @Override
    public void trackEntityEvents(@Nullable DisjunctionField region) {

        try {
            long time = region != null ? region.time : this.getEntityWorld().getTime();

            //track player related events
            if (this.getType() == EntityType.PLAYER) {

                ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;

                Inventory inventory = player.getEnderChestInventory();

                if (enderChestPrevStacks == null) {
                    enderChestPrevStacks = new ItemStack[inventory.size()];
                }

                for (int i = 0; i < inventory.size(); i++) {
                    ItemStack currentStack = inventory.getStack(i).copy();

                    if (enderChestPrevStacks[i] == null) {
                        enderChestPrevStacks[i] = currentStack;
                    }

                    ItemStack prevStack = enderChestPrevStacks[i];
                    if (!ItemStack.areEqual(currentStack, prevStack)) {
                        Vec3d pos = getEntityPos();
                        RegistryKey<World> dimension = this.getEntityWorld().getRegistryKey();
                        if(region == null || !region.isRewind) {
                            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENDER_CHEST_INVENTORY_UPDATE, dimension, pos, getUuid(), i, prevStack);
                            RewindEngine.remember(dimension.getValue().toString(), time, memory);
                        }
//                            ExampleMod.log(this.getClass().getSimpleName() + "::" + "Echest Inventory update!:" + i + "," + prevStack.getItem().toString() + " -> " + currentStack.getItem().toString());

                    }

                    enderChestPrevStacks[i] = currentStack;
                }
                //...


                ScreenHandler currentScreenHandler = player.currentScreenHandler;

                if (playerLastScreenHandler == null) {
                    playerLastScreenHandler = currentScreenHandler;
                }

                if (!currentScreenHandler.getClass().getName().equals(playerLastScreenHandler.getClass().getName()) || prevStacks == null || prevIndices == null) {

                    BlockPos blockPos = null;

                    boolean isEntity = false;

                    UUID entityUUID = null;


                    for (Slot slot : playerLastScreenHandler.slots) {
                        if (slot.inventory instanceof BlockEntity) {
                            blockPos = ((BlockEntity) slot.inventory).getPos();
                            break;
                        } else if (!(slot.inventory instanceof AbstractHorseEntity) && slot.inventory instanceof Entity) { //slot.inventory here+
                            blockPos = ((Entity) slot.inventory).getBlockPos();
                            isEntity = true;
                            entityUUID = ((Entity) slot.inventory).getUuid();
                            break;
                        }
                    }


                    if (blockPos != null && !isEntity) {

                        if(region == null || !region.isRewind) {
                            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CLOSE_SCREEN, this.getEntityWorld().getRegistryKey(), getEntityPos(), getUuid(), "handled", blockPos);

                            RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
                        }


//                    this.sendMessage(new LiteralText("screen handler set event! last screen handler:" + lastScreenHandler.syncId + "," + lastScreenHandler.getType()),false);

                    } else if (blockPos != null && isEntity) {
                        if(region == null || !region.isRewind) {
                            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CLOSE_SCREEN, this.getEntityWorld().getRegistryKey(), getEntityPos(), getUuid(), "entity", entityUUID);
                            RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
                        }

//                    this.sendMessage(new LiteralText("screen handler entity set event! last screen handler:" + lastScreenHandler.syncId + "," + lastScreenHandler.getType()),false);

                    } else {
                        if (playerLastScreenHandler instanceof HorseScreenHandler) {
                            if(region == null || !region.isRewind) {
                                MemoryBundle memory = new MemoryBundle(
                                        MemoryBundle.MemoryType.CLOSE_SCREEN,
                                        this.getEntityWorld().getRegistryKey(),
                                        getEntityPos(),
                                        getUuid(),
                                        "horse",
                                        ((IMountScreenHandler) playerLastScreenHandler).getMount().getUuid()
                                );

                                RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
                            }

//                        this.sendMessage(new LiteralText("screen handler set event! last screen handler:" + lastScreenHandler.syncId + ", HORSE"),false);


                        } else if (playerLastScreenHandler instanceof MerchantScreenHandler) {

                            Merchant merchant = ((IMerchantScreenHandler) playerLastScreenHandler).getMerchant();

                            if (merchant instanceof VillagerEntity) {

                                if(region == null || !region.isRewind) {
//                            this.sendMessage(new LiteralText("screen handler set event! last screen handler:" + lastScreenHandler.syncId + ", VILLAGER " + ((VillagerEntity) merchant).getUuid()),false);
                                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CLOSE_SCREEN, this.getEntityWorld().getRegistryKey(), getEntityPos(), getUuid(), "villager", ((VillagerEntity) merchant).getUuid());
                                    RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
                                }


                            }


                        }
                        else if(playerLastScreenHandler instanceof BeaconScreenHandler) {
                           PropertyDelegate propertyDelegate = ((BeaconScreenHandler)playerLastScreenHandler).propertyDelegate;
                           if(propertyDelegate instanceof BeaconPropertyDelegate) {
                               BlockPos pos = ((BeaconPropertyDelegate) propertyDelegate).getBlockPos();
                               if(region == null || !region.isRewind) {
                                   MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CLOSE_SCREEN, this.getEntityWorld().getRegistryKey(), getEntityPos(), getUuid(), "handled", pos);
                                   RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
                               }
                           }
                        }



                    }


                    prevStacks = new ItemStack[player.currentScreenHandler.slots.size()];
                    prevIndices = new int[player.currentScreenHandler.slots.size()];
                    Arrays.fill(prevIndices, -1);
                }

                playerLastScreenHandler = currentScreenHandler;

                if (player.currentScreenHandler != null) {
                    Iterator<Slot> slots = player.currentScreenHandler.slots.iterator();

                    int i = 0;

                    while (slots.hasNext()) {
                        Slot slot = (Slot) slots.next();
                        if (!(slot.inventory instanceof PlayerInventory)) {
                            continue;
                        }
                        int index = slot.getIndex();
                        ItemStack currentStack = slot.getStack().copy();

                        if (prevIndices[i] == -1) {
                            prevIndices[i] = index;
                        }

                        if (prevStacks[i] == null) {
                            prevStacks[i] = currentStack;
                        }


                        ItemStack prevStack = prevStacks[i];

                        int prevIndex = prevIndices[i];

                        if (!ItemStack.areEqual(currentStack, prevStack) && !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(prevStack) &&
                        !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(currentStack)) {

                            Vec3d pos = getEntityPos();

                            RegistryKey<World> dimension = this.getEntityWorld().getRegistryKey();

                            if(region == null || !region.isRewind) {

                                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.PLAYER_INVENTORY_UPDATE, dimension, pos, getUuid(), slot.inventory, prevIndex, prevStack);

                                RewindEngine.remember(dimension.getValue().toString(), time, memory);

                            }

//                            player.sendMessage(Text.literal(slot.inventory.getClass().getName() + "::" + slot.inventory.hashCode() + "Inventory update!:" + prevIndex + "," + prevStack.getItem().toString()), false);

                        }

                        prevStacks[i] = currentStack;
                        prevIndices[i] = index;
                        i++;
                    }


                }


            }
            //track non-player related events
            else {
                if (this instanceof Inventory || (Object) this instanceof AbstractHorseEntity ||
                         this instanceof InventoryOwner) {

                    Inventory inventory = null;

                    if(this instanceof Inventory) {
                        inventory = (Inventory) this;
                    }
                    else if((Object) this instanceof AbstractHorseEntity) {
                        inventory = ((AbstractHorseEntity)(Object)this).items;
                    }
                    else if(this instanceof InventoryOwner) {
                        inventory = ((InventoryOwner)this).getInventory();
                    }

                    if (prevStacks == null) {
                        prevStacks = new ItemStack[inventory.size()];
                    }

                    for (int i = 0; i < inventory.size(); i++) {
                        ItemStack currentStack = inventory.getStack(i).copy();

                        if (prevStacks[i] == null) {
                            prevStacks[i] = currentStack;
                        }

                        ItemStack prevStack = prevStacks[i];
                        if (!ItemStack.areEqual(currentStack, prevStack) && !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(prevStack) &&
                                !TemporalDisjunctionUnit.isItemImmuneToRewindEffects(currentStack)) {
                            Vec3d pos = getEntityPos();
                            RegistryKey<World> dimension = this.getEntityWorld().getRegistryKey();
                            if(region == null || !region.isRewind) {
                                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_INVENTORY_UPDATE, dimension, pos, getUuid(), i, prevStack);
                                RewindEngine.remember(dimension.getValue().toString(), time, memory);
                            }
//                            ExampleMod.log(this.getClass().getSimpleName() + "::" + "Inventory update!:" + i + "," + prevStack.getItem().toString() + " -> " + currentStack.getItem().toString());

                        }
                        prevStacks[i] = currentStack;
                    }
                }

            }

            //track events common for both non player and player

            trackMovement(time);


        } catch (Exception e) {
            e.printStackTrace();
        }

    }

    @Unique
    private static final double MIN_POSITION_DELTA_SQ = 0.01; // ~0.1 blocks
    @Unique
    private static final float MIN_ROTATION_DELTA = 1.5f;        // 1.5 degrees

    @Unique
    private Vec3d lastRecordedPos = null;
    @Unique
    private Vec2f lastRecordedRot = null;

    @Unique
    private void trackMovement(long time) {
        Vec3d currentPos = this.getEntityPos();
        Vec2f currentRot = new Vec2f(this.getPitch(), this.getYaw());

        if (lastRecordedPos == null || lastRecordedRot == null) {
            snapshotPosition(currentPos, currentRot, time);
            return;
        }

        boolean moved = currentPos.squaredDistanceTo(lastRecordedPos) > MIN_POSITION_DELTA_SQ;
        boolean rotated = Math.abs(currentRot.x - lastRecordedRot.x) > MIN_ROTATION_DELTA ||
                Math.abs(currentRot.y - lastRecordedRot.y) > MIN_ROTATION_DELTA;

        if (moved || rotated) {
            snapshotPosition(currentPos, currentRot, time);
        }
    }

    @Unique
    private void snapshotPosition(Vec3d pos, Vec2f rot, long time) {
        lastRecordedPos = pos;
        lastRecordedRot = rot;
        MemoryBundle memory = new MemoryBundle(
                MemoryBundle.MemoryType.ENTITY_POSITION,
                this.getUuid(),
                this.getEntityWorld().getRegistryKey(),
                pos,
                rot.x, rot.y,
                this.getVelocity()
        );
        RewindEngine.remember(this.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);
    }

    @Inject(at = @At(value = "HEAD"), method = "tick")
    private void onTick(CallbackInfo info) {



        if (this.getType() != EntityType.PLAYER && this.getType() != EntityType.ITEM) {

            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());


            if (region != null && (lastEnteredRegion == null || !lastEnteredRegion.equals(region)) && !this.getEntityWorld().isClient()) {
                Entity thisEntity = ((ServerWorld) this.getEntityWorld()).getEntity(this.getUuid());
                if (lastEnteredRegion != null)
                    lastEnteredRegion.onLeaveRegion(thisEntity);
                lastEnteredRegion = region;

//                TemporalDisjunctionMod.LOGGER.info("enter");


                region.onEnterRegion(thisEntity);


//            this.sendMessage(new LiteralText("Entered a quantum region"),false);


            } else if (region == null && lastEnteredRegion != null && !this.getEntityWorld().isClient()) {
                Entity thisEntity = ((ServerWorld) this.getEntityWorld()).getEntity(this.getUuid());
                lastEnteredRegion.onLeaveRegion(thisEntity);
                lastEnteredRegion = null;

//                TemporalDisjunctionMod.LOGGER.info("leave");


            }
        }
    }

    @Inject(at = @At(value = "HEAD"), method = "onStruckByLightning", cancellable = true)
    private void onStruckByLightning(ServerWorld world, LightningEntity lightning, CallbackInfo info) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());
        //TemporalDisjunctionMod.LOGGER.info("strucklightning event called!");
        if (region != null && region.isRewind) { //TemporalDisjunctionMod.LOGGER.info("strucklighting event cancelled");
            info.cancel();
            return;
        }
        //


    }

    @Inject(at = @At(value = "HEAD"), method = "getVelocity", cancellable = true)
    private void onGetVelocity(CallbackInfoReturnable<Vec3d> info) {


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());

        if (region != null && region.isRewind && !this.getEntityWorld().isClient() && !TemporalDisjunctionUnit.isEntityImmune(((ServerWorld) this.getEntityWorld()).getEntity(this.getUuid())))
            info.setReturnValue(TemporalDisjunctionMod.entityVelocityMap.getOrDefault(this.getUuid(), this.velocity));
        return;
    }


    @Inject(at = @At(value = "HEAD"), method = "move", cancellable = true)
    private void onMove(MovementType movementType, Vec3d movement, CallbackInfo info) {
        if(!this.getEntityWorld().isClient()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), this.getEntityWorld().getRegistryKey().getValue().toString());

            if (region != null && region.isRewind && !TemporalDisjunctionUnit.isEntityImmune((Entity) (Object) this)) {
                info.cancel();
            }
        }

    }


    @Inject(at = @At(value = "HEAD"), method = "setRemoved")
    private void onEntityDestroy(Entity.RemovalReason reason, CallbackInfo info) {

//        if (this.getType() != EntityType.ITEM && this.getType() != EntityType.LIGHTNING_BOLT && this.getType() != EntityType.EXPERIENCE_ORB)
//            TemporalDisjunctionMod.LOGGER.info("entity destroyed; " + this.getType() + ","+ reason + "," + this.getEntityWorld().isClient());

        if (getEntityWorld().isClient()) {
            return;
        }

        if ((Object) this instanceof LivingEntity) {
            if (reason == Entity.RemovalReason.KILLED) {
                return;
            }
        }

        if((Object) this instanceof ItemEntity) {

            ItemEntity item = (ItemEntity) (Object) this;
            if(item.getStack().isOf(ModItems.MTDU)) {
                String fieldId = item.getStack().getOrDefault(ModComponents.FIELD_ID,"");
                item.getStack().set(ModComponents.FIELD_ID, "");
                if(!fieldId.isEmpty()) {
                    TemporalDisjunctionUnit.deEncapsulateRegionServer(fieldId);
                }
            }

        }

        EntityMixin entity = this;
        String dimension = this.getEntityWorld().getRegistryKey().getValue().toString();


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), dimension);


        if (region == null || !region.isRewind) {


            if (reason != Entity.RemovalReason.UNLOADED_TO_CHUNK && reason != Entity.RemovalReason.UNLOADED_WITH_PLAYER) {
//               //TemporalDisjunctionMod.LOGGER.info("Entity death: " + this.getType() + "," + this.getUuid());
                long time = region == null ? this.getEntityWorld().getTime() : region.time;

                NbtWriteView writeView = NbtWriteView.create(new ErrorReporter.Logging(this.getErrorReporterContext(), LOGGER), this.getRegistryManager());

                entity.writeData(writeView);


                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_DESTROY, this.getUuid(), entity.getEntityWorld().getRegistryKey(),
                        writeView
                        , entity.getType(), entity.getEntityPos(), entity.yaw, entity.pitch);
                ;
                RewindEngine.remember(dimension, time, memory);
            }

            TemporalDisjunctionMod.entityVelocityMap.remove(this.getUuid());

            UUID thisUUID = UUID.fromString(this.getUuidAsString());

//
            TemporalDisjunctionMod.attributeContainerMap.removeByValue(thisUUID);
            TemporalDisjunctionMod.attributeInstanceMap.removeByValue(thisUUID);


        }


    }


    @Inject(at = @At(value = "TAIL"), method = "addPassenger(Lnet/minecraft/entity/Entity;)V")
    private void onEntityMount(Entity passenger, CallbackInfo info) {
        String dimension = this.getEntityWorld().getRegistryKey().getValue().toString();


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), dimension);


        if ((region == null || !region.isRewind) && !this.getEntityWorld().isClient()) {


            long time = region == null ? this.getEntityWorld().getTime() : region.time;
            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_MOUNT, this.getUuid(), this.getEntityWorld().getRegistryKey(), this.getEntityPos(), passenger.getUuid(), passenger.getEntityPos());
            ;
            RewindEngine.remember(dimension, time, memory);


        }


    }


    @Inject(at = @At(value = "TAIL"), method = "removePassenger(Lnet/minecraft/entity/Entity;)V")
    private void onEntityDismount(Entity passenger, CallbackInfo info) {

        String dimension = this.getEntityWorld().getRegistryKey().getValue().toString();


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(this.getEntityPos(), dimension);


        if ((region == null || !region.isRewind) && !this.getEntityWorld().isClient()) {


            long time = region == null ? this.getEntityWorld().getTime() : region.time;
            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_DISMOUNT, this.getUuid(), this.getEntityWorld().getRegistryKey(), this.getEntityPos(), passenger.getUuid(), passenger.getEntityPos());
            ;
            RewindEngine.remember(dimension, time, memory);


        }


    }


}
