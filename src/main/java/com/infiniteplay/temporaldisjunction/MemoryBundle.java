package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.*;
import com.infiniteplay.temporaldisjunction.packets.*;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.gossip.GossipContainer;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.*;

import java.util.*;

public class MemoryBundle {

    public enum MemoryType {
        ENTITY_SPAWN, ENTITY_DESTROY, ENTITY_POSITION, ENTITY_DAMAGED, ENTITY_DATA, ENTITY_FIRE_TICKS, ENTITY_TARGET_UPDATE, BRAIN_STATE, ENTITY_MOUNT, ENTITY_DISMOUNT, ENTITY_EQUIP, PLAYER_JOIN, BLOCK_UPDATE, HAND_SWING, SET_WORLD_SPAWN, SET_PLAYER_SPAWN, LEASH_UPDATE, HUNGER_UPDATE, EXP_UPDATE, PLAYER_DIMENSION_UPDATE, OPEN_SCREEN, PLAYER_INVENTORY_UPDATE, ENTITY_INVENTORY_UPDATE, CLOSE_SCREEN, CREATIVE_INVENTORY_SELECT_TAB,
        BLOCK_ENTITY_INVENTORY_UPDATE, SCREEN_PROPERTY_UPDATE, BLOCK_ENTITY_UPDATE, BLOCK_ANIMATION, BLOCK_BREAKING_INFO, GAME_STATE_UPDATE, WEATHER_UPDATE, TIME_SKIP, ADVANCEMENT_UPDATE, RECIPE_BOOK_UPDATE, STATUS_EFFECT_UPDATE, SET_CAMERA_ENTITY, WORLD_BORDER_UPDATE, TITLE_UPDATE, SCOREBOARD_UPDATE, TEAM_UPDATE, ENTITY_ATTRIBUTE_UPDATE, OFFERS_UPDATE, VILLAGER_EXP_UPDATE, VILLAGER_PROGRESS_UPDATE, VILLAGER_GOSSIPS_UPDATE, SLOT,
        ENDER_CHEST_INVENTORY_UPDATE
    }

    MemoryType type;
    Object[] content;
    private long rewindSequence;

    public MemoryBundle(MemoryType type, Object... content) {
        this.type = type;
        this.content = content;

        for (int i = 0; i < content.length; i++) {
            Object cont = content[i];
            if (cont instanceof BlockPos) {
                BlockPos blockPos = (BlockPos) cont;
                content[i] = new BlockPos(blockPos.getX(), blockPos.getY(), blockPos.getZ());
            } else if (cont instanceof ResourceKey<?>) {
                content[i] = ResourceKey.create(Registries.DIMENSION, ((ResourceKey<?>) cont).identifier());
            } else if (cont instanceof UUID) {
                content[i] = UUID.fromString(cont.toString());
            } else if (cont instanceof CompoundTag compoundTag) {
                content[i] = compoundTag.copy();
            }

        }

    }

    long getRewindSequence() {
        return rewindSequence;
    }

    void setRewindSequence(long rewindSequence) {
        this.rewindSequence = rewindSequence;
    }

    public static Set<String> clientOverlapList = new HashSet<>();

    public void logOverLap() {

        String hash = "";
        if (type == MemoryType.BLOCK_ENTITY_UPDATE) {

            hash = this.type.name() + "@" + this.content[content.length - 1] + "@" + ((BlockPos) content[1]).toShortString() + "@" + ((ResourceKey<Level>) content[0]).identifier().toString();
        } else if (type == MemoryType.WORLD_BORDER_UPDATE) {
            hash = this.type.name() + "@" + this.content[content.length - 1] + "@" + ((ResourceKey<Level>) content[0]).identifier().toString();
        }

        clientOverlapList.add(hash);

    }

    public static boolean clientOverlaps(MemoryBundle memoryBundle) {
        String hash = "";
        if (memoryBundle.type == MemoryType.BLOCK_ENTITY_UPDATE) {

            hash = memoryBundle.type.name() + "@" + memoryBundle.content[memoryBundle.content.length - 1] + "@" + ((BlockPos) memoryBundle.content[1]).toShortString() + "@" + ((ResourceKey<Level>) memoryBundle.content[0]).identifier().toString();
        } else if (memoryBundle.type == MemoryType.WORLD_BORDER_UPDATE) {
            hash = memoryBundle.type.name() + "@" + memoryBundle.content[memoryBundle.content.length - 1] + "@" + ((ResourceKey<Level>) memoryBundle.content[0]).identifier().toString();
        }


        return clientOverlapList.contains(hash);
    }

    public boolean rewind(MinecraftServer server, DisjunctionField region, long time) {


        if (type == MemoryType.ENTITY_SPAWN) {
            UUID entityUUID = (UUID) content[0];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[1];
            Vec3 spawnPos = (Vec3) content[2];

            Entity entity = server.getLevel(dimension).getEntity(entityUUID);

            if (region.contains(spawnPos) && entity != null && region.contains(entity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                entity.remove(Entity.RemovalReason.DISCARDED);


                ClientboundRemoveEntitiesPacket packet = new ClientboundRemoveEntitiesPacket(entity.getId());

                for (ServerPlayer player : server.getLevel(dimension).players()) {
                    player.connection.send(packet);
                }

                entity.tick();

                TemporalDisjunctionMod.entityVelocityMap.remove(entityUUID);

                //TemporalDisjunctionMod.LOGGER.info("entity rewind killed: " + entity.getUUID());
                return true;
            }

        } else if (type == MemoryType.TIME_SKIP) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            long timeOfDay = (long) content[1];
            String id = (String) content[2];

            if (region.dimension.equals(dimension.identifier().toString())
                    && (id == null || Objects.equals(region.id, id))) {
                region.timeOfDay = timeOfDay;
                return id != null;
            }

        } else if (type == MemoryType.SET_CAMERA_ENTITY) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID cameraEntityUUID = (UUID) content[2];
            UUID playerEntityUUID = (UUID) content[3];

            ServerPlayer player = server.getPlayerList().getPlayer(playerEntityUUID);

            if (player != null && region.contains(player.position()) && region.contains(pos) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                Entity cameraEntity = server.getLevel(dimension).getEntity(cameraEntityUUID);
                if (cameraEntity != null) {
                    player.setCamera(cameraEntity);
                }
                return true;
            }

        } else if (type == MemoryType.LEASH_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            UUID targetEntityUUID = (UUID) content[1];
            UUID previousLeashHolderUUID = (UUID) content[2];

            Entity targetEntity = server.getLevel(dimension).getEntity(targetEntityUUID);

            if (targetEntity instanceof Mob && !TemporalDisjunctionUnit.isEntityImmune(targetEntity) && region.contains(targetEntity.position()) &&
                    region.dimension.equals(dimension.identifier().toString())) {
                Mob mobEntity = (Mob) targetEntity;
                if (previousLeashHolderUUID == null) {
                    mobEntity.removeLeash();
                } else {
                    Entity previousLeashHolder = server.getLevel(dimension).getEntity(previousLeashHolderUUID);
                    if (previousLeashHolder != null) {
                        mobEntity.setLeashedTo(previousLeashHolder, true);
                    }
                }
                return true;
            }

        } else if (type == MemoryType.BLOCK_ANIMATION) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            BlockPos pos = (BlockPos) content[1];
            Block block;
            int type;
            int data;
            if (content[2] instanceof Block eventBlock) {
                block = eventBlock;
                type = (int) content[3];
                data = (int) content[4];
            } else {
                block = server.getLevel(dimension).getBlockState(pos).getBlock();
                type = (int) content[2];
                data = (int) content[3];
            }


            Vec3 vector = new Vec3(pos.getX(), pos.getY(), pos.getZ());

            if (region.contains(vector) && region.dimension.equals(dimension.identifier().toString())) {
                server.getLevel(dimension).blockEvent(pos, block, type, data);
                return true;
            }

        } else if (type == MemoryType.BLOCK_BREAKING_INFO) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            BlockPos pos = (BlockPos) content[1];
            Vec3 vector = new Vec3(pos.getX(), pos.getY(), pos.getZ());

            int progress = (int) content[2];

            if (region.contains(vector) && region.dimension.equals(dimension.identifier().toString())) {
                server.getLevel(dimension).destroyBlockProgress(Integer.MIN_VALUE, pos, progress);
                return true;
            }


        } else if (type == MemoryType.WEATHER_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            String regionId = (String) content[1];

            if (!region.dimension.equals(dimension.identifier().toString())
                    || (regionId != null && !Objects.equals(region.id, regionId))) {
                return false;
            }

            ServerLevel level = server.getLevel(dimension);
            if (level == null) {
                return false;
            }

            region.clearWeatherTime = (int) content[2];
            region.rainTime = (int) content[3];
            region.thunderTime = (int) content[4];
            region.isRaining = (boolean) content[5];
            region.isThundering = (boolean) content[6];
            region.rainGradientPrev = (float) content[7];
            region.rainGradient = (float) content[8];
            region.thunderGradientPrev = (float) content[9];
            region.thunderGradient = (float) content[10];
            region.syncWeatherToPlayers(level);
            return regionId != null;
        } else if (type == MemoryType.GAME_STATE_UPDATE) {

            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];

            ClientboundGameEventPacket packet = (ClientboundGameEventPacket) content[1];


            if (region.dimension.equals(dimension.identifier().toString())) {

                if (packet.getEvent() == ClientboundGameEventPacket.CHANGE_GAME_MODE) {

                    ServerPlayer player = server.getPlayerList().getPlayer((UUID) content[2]);

                    Vec3 pos = (Vec3) content[3];

                    if (player != null && region.contains(player.position()) && region.contains(pos) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                        player.setGameMode((GameType) content[4]);

                        return true;

                    }
                }


            }

        } else if (type == MemoryType.OFFERS_UPDATE) {

            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID uuid = (UUID) content[2];

            Entity entity = server.getLevel(dimension).getEntity(uuid);

            if (region.dimension.equals(dimension.identifier().toString()) && region.contains(pos) && entity instanceof Villager && region.contains(entity.position()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                MerchantOffers list = (MerchantOffers) content[3];

                ((Villager) entity).setOffers(list);


                refreshVillagerMerchantViews(server, (Villager) entity, list);

                //TemporalDisjunctionMod.LOGGER.info("offers rewind");
                return true;

            }

        } else if (type == MemoryType.VILLAGER_EXP_UPDATE) {

            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID uuid = (UUID) content[2];

            Entity entity = server.getLevel(dimension).getEntity(uuid);

            if (region.dimension.equals(dimension.identifier().toString()) && region.contains(pos) && entity instanceof Villager && region.contains(entity.position()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                int amount = (int) content[3];

                ((Villager) entity).setVillagerXp(amount);


                refreshVillagerMerchantViews(server, (Villager) entity, ((Villager) entity).getOffers());

                //TemporalDisjunctionMod.LOGGER.info("exp rewind");
                return true;

            }

        } else if (type == MemoryType.VILLAGER_PROGRESS_UPDATE) {

            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID uuid = (UUID) content[2];

            Entity entity = server.getLevel(dimension).getEntity(uuid);

            if (region.dimension.equals(dimension.identifier().toString()) && region.contains(pos) && entity instanceof Villager && region.contains(entity.position()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                Villager villager = (Villager) entity;
                VillagerData data = (VillagerData) content[3];
                int levelUpTimer = (int) content[4];
                boolean levelingUp = (boolean) content[5];
                long lastRestockTime = content.length > 6 ? (long) content[6] : 0L;
                int restocksToday = content.length > 7 ? (int) content[7] : 0;
                long lastRestockCheckTime = content.length > 8 ? (long) content[8] : 0L;

                villager.setVillagerData(data);
                ((IVillagerEntity) villager).setLevelUpTimer(levelUpTimer);
                ((IVillagerEntity) villager).setLevelingUp(levelingUp);
                ((IVillagerEntity) villager).setLastRestockTime(lastRestockTime);
                ((IVillagerEntity) villager).setRestocksToday(restocksToday);
                ((IVillagerEntity) villager).setLastRestockCheckTime(lastRestockCheckTime);

                refreshVillagerMerchantViews(server, villager, villager.getOffers());

                return true;

            }

        } else if (type == MemoryType.VILLAGER_GOSSIPS_UPDATE) {

            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID uuid = (UUID) content[2];

            Entity entity = server.getLevel(dimension).getEntity(uuid);

            if (region.dimension.equals(dimension.identifier().toString()) && region.contains(pos) && entity instanceof Villager && region.contains(entity.position()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                CompoundTag nbt = (CompoundTag) content[3];

                GossipContainer rememberedGossips = nbt.read("gossips", GossipContainer.CODEC).get();
                long lastGossipTime = content.length > 4 ? (long) content[4] : 0L;
                long lastGossipDecayTime = content.length > 5 ? (long) content[5] : 0L;

                ((VillagerEntityAccessor) entity).setGossip(rememberedGossips);
                ((IVillagerEntity) entity).setGossipStartTime(lastGossipTime);
                ((IVillagerEntity) entity).setLastGossipDecayTime(lastGossipDecayTime);
                recomputeVillagerSpecialPricesForOpenMenus(server, (Villager) entity);

                return true;
            }

        } else if (type == MemoryType.SLOT) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID uuid = (UUID) content[2];
            int slot = (int) content[3];

            ServerPlayer player = server.getPlayerList().getPlayer(uuid);


            if (player != null && region.contains(player.position()) && region.contains(pos) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

                buf.writeInt(slot);

                player.getInventory().setSelectedSlot(slot);

                ServerPlayNetworking.send(player, new SlotS2CPacket(buf));

                return true;

            }
        } else if (type == MemoryType.SCOREBOARD_UPDATE) {

            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            EntityType entityType = (EntityType) content[1];
            UUID uuid = (UUID) content[2];

            Entity entity = entityType != EntityType.PLAYER ? server.getLevel(dimension).getEntity(uuid) : server.getPlayerList().getPlayer(uuid);

            if (entity != null && region.contains(entity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                String type = (String) content[3];
                if (type.equals("set")) {
                    String objectiveName = (String) content[4];
                    int prevScore = (int) content[5];
                    Scoreboard scoreboard = server.getScoreboard();
                    Objective objective = scoreboard.getObjective(objectiveName);
                    if (objective != null) {
                        ScoreAccess scoreAccess = scoreboard.getOrCreatePlayerScore(entity, objective);
                        scoreAccess.set(prevScore);
                    }

                } else if (type.equals("reset")) {
                    String objectiveName = (String) content[4];
                    Scoreboard scoreboard = server.getScoreboard();
                    Objective objective = scoreboard.getObjective(objectiveName);
                    if (objective != null)
                        scoreboard.resetSinglePlayerScore(entity, objective);
                }
                return true;
            }
        } else if (type == MemoryType.ENTITY_DESTROY) {
            UUID entityUUID = (UUID) content[0];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[1];
            TagValueOutput data = (TagValueOutput) content[2];
            EntityType entityType = (EntityType) content[3];
            Vec3 pos = (Vec3) content[4];
            float yaw = (float) content[5];
            float pitch = (float) content[6];
            ServerLevel level = server.getLevel(dimension);

            if (!region.contains(pos) || !region.dimension.equals(dimension.identifier().toString())) return false;
            if (level == null) return false;


            if (entityType == EntityType.PLAYER) {

                ServerPlayer playerEntity = server.getPlayerList().getPlayer(entityUUID);
                if (playerEntity != null && region.contains(playerEntity.position()) && !TemporalDisjunctionUnit.isEntityImmune(playerEntity)) {


                    playerEntity.teleportTo(level, pos.x, pos.y, pos.z, Set.of(), yaw, pitch, false);
                    ((IEntity) playerEntity).setRemovalReason(null);
                    playerEntity.setHealth(1.0f);
                    ((ILivingEntity) playerEntity).setDeathTime(0);
                    ((ILivingEntity) playerEntity).temporaldisjunction$setHurtTime(0);
                    ((ILivingEntity) playerEntity).setDead(false);
                    ((LivingEntityAccessor) playerEntity).setRewindReviveTicks(60);
                    playerEntity.setPose(Pose.STANDING);
                    playerEntity.refreshDimensions();
                    playerEntity.closeContainer();
                    ServerPlayNetworking.send(playerEntity, new PlayerCloseScreenS2CPacket(new FriendlyByteBuf(Unpooled.buffer())));
                    playerEntity.tick();

                }

                return true;

            }


            Entity existingEntity = level.getEntity(entityUUID);
            if (existingEntity != null) {
                existingEntity.remove(Entity.RemovalReason.DISCARDED);
            }

            Entity entity = entityType.create(level, EntitySpawnReason.COMMAND);
            if (entity == null) {
                return false;
            }
            ((IEntity) entity).setRemovalReason(null);
            entity.setUUID(entityUUID);
            entity.load(TagValueInput.create(ProblemReporter.DISCARDING, entity.registryAccess(), data.buildResult()));
            entity.teleportTo(level, pos.x, pos.y, pos.z, Set.of(), yaw, pitch, false);

            if (entity instanceof LivingEntity livingEntity) {
                livingEntity.setHealth(1.0f);
                ((ILivingEntity) livingEntity).setDeathTime(0);
                ((ILivingEntity) livingEntity).temporaldisjunction$setHurtTime(0);
                ((ILivingEntity) livingEntity).setDead(false);
                ((LivingEntityAccessor) livingEntity).setRewindReviveTicks(60);
                livingEntity.setPose(Pose.STANDING);
                livingEntity.refreshDimensions();
            }

            if (!TemporalDisjunctionUnit.isEntityImmune(entity)) {
                if (!level.addFreshEntity(entity)) {
                    return false;
                }

                Entity finalEntity = entity;
                server.submit(() -> {
                    finalEntity.level().broadcastEntityEvent(finalEntity, (byte) 127);
                });

//
//                new Thread(() -> {
//                    try {
//                        Thread.sleep(50);
//
//
//                    } catch (InterruptedException e) {
//                        e.printStackTrace();
//                    }
////
//                }).start();


                return true;
            }
//

        } else if (type == MemoryType.ENTITY_DAMAGED) {
            UUID entityUUID = (UUID) content[0];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[1];
            Vec3 damagedPos = (Vec3) content[2];
            Entity entity = server.getLevel(dimension).getEntity(entityUUID);

            if (region.contains(damagedPos) && entity instanceof LivingEntity && region.contains(entity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                entity.level().broadcastDamageEvent(entity, entity.damageSources().generic());
                return true;
            }


        } else if (type == MemoryType.TEAM_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            UUID entityUUID = (UUID) content[1];
            Vec3 pos = (Vec3) content[2];
            String entityName = (String) content[3];

            Entity entity = server.getLevel(dimension).getEntity(entityUUID);

            if (region.contains(pos) && entity != null && region.contains(entity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                String type = (String) content[4];

                try {
                    if (type.equals("leave")) {
                        String teamName = (String) content[5];
                        PlayerTeam team = server.getScoreboard().getPlayerTeam(teamName);
                        if (team == null) {
                            return true;
                        }

                        server.getScoreboard().addPlayerToTeam(entityName, team);

                    } else if (type.equals("join")) {
                        String teamName = (String) content[5];
                        PlayerTeam team = server.getScoreboard().getPlayerTeam(teamName);
                        if (team == null) {
                            return true;
                        }

                        server.getScoreboard().removePlayerFromTeam(entityName, team);

                    }
                } catch (IllegalStateException ignored) {

                }

                return true;
            }

        } else if (type == MemoryType.ENTITY_POSITION) {
            UUID entityUUID = (UUID) content[0];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[1];
            Vec3 position = (Vec3) content[2];
            float pitch = (float) content[3];
            float yaw = (float) content[4];
            Vec3 velocity = (Vec3) content[5];


            Entity entity = server.getLevel(dimension).getEntity(entityUUID);
            if (entity != null && region.contains(position) && region.contains(entity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                TemporalDisjunctionMod.entityVelocityMap.put(entityUUID, velocity);

                if (!entity.isPassenger())
                    entity.teleportTo((ServerLevel) entity.level(), position.x, position.y, position.z, Set.of(), yaw, pitch, false);

                return true;

            }

        } else if (type == MemoryType.ENTITY_DATA) {
            UUID entityUUID = (UUID) content[0];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[1];
            Vec3 position = (Vec3) content[2];
            Entity entity = server.getLevel(dimension).getEntity(entityUUID);
            EntityDataAccessor<Object> key = (EntityDataAccessor<Object>) content[3];
            Object value = content[4];

            if (entity != null && region.contains(position) && region.contains(entity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {


                if (entity instanceof LivingEntity livingEntity && key.equals(ILivingEntity.getSLEEPING_POS())) {
                    Optional<BlockPos> sleepingPos = (Optional<BlockPos>) value;
                    if (sleepingPos.isPresent()) {
                        BlockPos bedPos = sleepingPos.get();
                        livingEntity.startSleeping(bedPos);
                        if (!livingEntity.isSleeping()) {
                            livingEntity.getEntityData().set((EntityDataAccessor<Optional<BlockPos>>) (Object) ILivingEntity.getSLEEPING_POS(), sleepingPos, true);
                            livingEntity.setPose(Pose.SLEEPING);
                            livingEntity.setPos(bedPos.getX() + 0.5D, bedPos.getY() + 0.6875D, bedPos.getZ() + 0.5D);
                            livingEntity.setDeltaMovement(Vec3.ZERO);
                            livingEntity.refreshDimensions();
                        }
                    } else if (livingEntity.isSleeping()) {
                        livingEntity.stopSleeping();
                    } else {
                        livingEntity.clearSleepingPos();
                    }

                    List<SynchedEntityData.DataValue<?>> entries = entity.getEntityData().packDirty();
                    for (ServerPlayer player : PlayerLookup.tracking(entity)) {
                        if (entries != null) {
                            player.connection.send(new ClientboundSetEntityDataPacket(entity.getId(), entries));
                        }
                    }
                    if (entity instanceof ServerPlayer) {
                        ((ServerPlayer) entity).doTick();
                    }
                    return true;
                }

                if (key.equals(IEntity.getDATA_POSE())) {
                    entity.getEntityData().set(key, value, true);
                    entity.refreshDimensions();

                    List<SynchedEntityData.DataValue<?>> entries = entity.getEntityData().packDirty();
                    for (ServerPlayer player : PlayerLookup.tracking(entity)) {
                        if (entries != null) {
                            player.connection.send(new ClientboundSetEntityDataPacket(entity.getId(), entries));
                        }
                    }
                    return true;
                }

                try {
                    if (key.equals(ILivingEntity.getHEALTH()) && (int) value == 0) {

                        //TemporalDisjunctionMod.LOGGER.info("value append");
                        value = 1;

                    }
                } catch (ClassCastException e) {
                    //TemporalDisjunctionMod.LOGGER.info("class cast error : " + entity.getType());
                    if (key.equals(ILivingEntity.getHEALTH()) && (float) value == 0) {

                        //TemporalDisjunctionMod.LOGGER.info("value append");
                        value = 1.0f;

                    }

                }

                if (entity instanceof LivingEntity livingEntity
                        && ((LivingEntityAccessor) livingEntity).getRewindReviveTicks() > 0
                        && key.equals(ILivingEntity.getHEALTH())) {
                    try {
                        if ((int) value <= 0) {
                            value = 1;
                        }
                    } catch (ClassCastException e) {
                        if ((float) value <= 0.0f) {
                            value = 1.0f;
                        }
                    }
                }


                entity.getEntityData().set(key, value, true);

                List<SynchedEntityData.DataValue<?>> entries = entity.getEntityData().packDirty();
                for (ServerPlayer player : PlayerLookup.tracking(entity)) {
                    if (entries != null)
                        player.connection.send(new ClientboundSetEntityDataPacket(entity.getId(), entries));
                }
                if(entity instanceof ServerPlayer) {
                    ((ServerPlayer) entity).doTick();

                }
                return true;
            }

        } else if (type == MemoryType.ENTITY_FIRE_TICKS) {
            UUID entityUUID = (UUID) content[0];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[1];
            Vec3 position = (Vec3) content[2];
            int fireTicks = (int) content[3];

            Entity entity = server.getLevel(dimension).getEntity(entityUUID);
            if (entity != null
                    && region.contains(position)
                    && region.contains(entity.position())
                    && region.dimension.equals(dimension.identifier().toString())
                    && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                entity.setRemainingFireTicks(fireTicks);
                return true;
            }

        } else if (type == MemoryType.ENTITY_TARGET_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            UUID entityUUID = (UUID) content[1];
            Vec3 position = (Vec3) content[2];
            UUID oldTargetUUID = (UUID) content[3];
            UUID oldLastHurtByMobUUID = (UUID) content[4];
            EntityReference<LivingEntity> oldPersistentAngerTarget = (EntityReference<LivingEntity>) content[5];
            long oldPersistentAngerEndTime = (long) content[6];
            Integer oldLastHurtByMobTimestamp = content.length > 7 ? (Integer) content[7] : null;

            ServerLevel level = server.getLevel(dimension);
            if (level == null) {
                return false;
            }
            Entity entity = level.getEntity(entityUUID);
            if (entity instanceof Mob mob
                    && region.contains(position)
                    && region.contains(entity.position())
                    && region.dimension.equals(dimension.identifier().toString())
                    && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                LivingEntity oldTarget = oldTargetUUID == null ? null : getLivingEntity(level, oldTargetUUID);
                LivingEntity oldLastHurtByMob = oldLastHurtByMobUUID == null ? null : getLivingEntity(level, oldLastHurtByMobUUID);

                mob.setTarget(oldTarget);
                mob.setLastHurtByMob(oldLastHurtByMob);
                if (oldLastHurtByMobTimestamp != null) {
                    ((ILivingEntity) mob).temporaldisjunction$setLastHurtByMobTimestamp(oldLastHurtByMobTimestamp);
                }
                if (mob instanceof NeutralMob neutralMob) {
                    neutralMob.setPersistentAngerTarget(oldPersistentAngerTarget);
                    neutralMob.setPersistentAngerEndTime(oldPersistentAngerEndTime);
                }
                return true;
            }

        }  else if (type == MemoryType.WORLD_BORDER_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            String id = (String) content[1];
            Vec3 pos = (Vec3) content[2];


            if (region.dimension.equals(dimension.identifier().toString()) && region.containsIgnoreY(pos)) {

                ServerLevel world = server.getLevel(dimension);
                WorldBorder worldBorder = world.getWorldBorder();

                if (id.equals("init")) {
                    long sizeLerpTime = (long) content[3];
                    double sizeLerpTarget = (double) content[4];
                    double size = (double) content[5];
                    int maxRadius = (int) content[6];
                    int warningBlocks = (int) content[7];
                    int warningTime = (int) content[8];

                    world.getWorldBorder().setCenter(pos.x, pos.z);
                    if (sizeLerpTime > 0) {
                        worldBorder.lerpSizeBetween(sizeLerpTarget, size, sizeLerpTime, world.getGameTime());

                    } else {
                        worldBorder.setSize(size);
                    }

                    worldBorder.setAbsoluteMaxSize(maxRadius);
                    worldBorder.setWarningBlocks(warningBlocks);
                    worldBorder.setWarningTime(warningTime);

                } else if (id.equals("center")) {
                    world.getWorldBorder().setCenter(pos.x, pos.z);
                } else if (id.equals("interpolate")) {
                    long sizeLerpTime = (long) content[3];
                    double sizeLerpTarget = (double) content[4];
                    double size = (double) content[5];

                    if (sizeLerpTime > 0) {
                        worldBorder.lerpSizeBetween(sizeLerpTarget, size, sizeLerpTime, world.getGameTime());

                    } else {
                        worldBorder.setSize(size);
                    }

                } else if (id.equals("size")) {

                    double size = (double) content[3];
                    worldBorder.setSize(size);

                } else if (id.equals("warningblocks")) {

                    int warningBlocks = (int) content[3];


                    worldBorder.setWarningBlocks(warningBlocks);

                } else if (id.equals("warningtime")) {

                    int warningTime = (int) content[3];


                    worldBorder.setWarningTime(warningTime);

                }
                return true;
            }
        } else if (type == MemoryType.ENTITY_MOUNT) {

            UUID entityUUID = (UUID) content[0];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[1];
            Vec3 position = (Vec3) content[2];
            Entity entity = server.getLevel(dimension).getEntity(entityUUID);

            UUID mountEntityUUID = (UUID) content[3];
            Vec3 mountPosition = (Vec3) content[4];
            Entity mountEntity = server.getLevel(dimension).getEntity(mountEntityUUID);

            if (entity != null && region.contains(position) && region.contains(mountPosition) && mountEntity != null && region.contains(entity.position()) && region.contains(mountEntity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity) && !TemporalDisjunctionUnit.isEntityImmune(mountEntity)) {

                mountEntity.stopRiding();
                mountEntity.tick();
                entity.tick();

                return true;

            }
        } else if (type == MemoryType.ENTITY_DISMOUNT) {
            UUID entityUUID = (UUID) content[0];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[1];
            Vec3 position = (Vec3) content[2];
            Entity entity = server.getLevel(dimension).getEntity(entityUUID);

            UUID disMountEntityUUID = (UUID) content[3];
            Vec3 disMountPosition = (Vec3) content[4];
            Entity disMountEntity = server.getLevel(dimension).getEntity(disMountEntityUUID);


            if (entity != null && region.contains(position) && region.contains(disMountPosition) && disMountEntity != null && region.contains(entity.position()) && region.contains(disMountEntity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity) && !TemporalDisjunctionUnit.isEntityImmune(disMountEntity)) {

                disMountEntity.startRiding(entity, true, false);
                disMountEntity.tick();
                entity.tick();

                return true;


            }
        } else if (type == MemoryType.ENTITY_EQUIP) {

            UUID entityUUID = (UUID) content[0];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[1];
            Vec3 position = (Vec3) content[2];
            Entity entity = server.getLevel(dimension).getEntity(entityUUID);

            if (entity instanceof LivingEntity && region.contains(position) && region.contains(entity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                ((LivingEntity) entity).setItemSlot((EquipmentSlot) content[3], (ItemStack) content[4]);
                entity.tick();
                return true;
            }
        } else if (type == MemoryType.RECIPE_BOOK_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID uuid = (UUID) content[2];

            ServerPlayer player = server.getPlayerList().getPlayer(uuid);

            if (player != null && region.contains(player.position()) && region.contains(pos) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                String type = (String) content[3];

                Collection<RecipeHolder<?>> recipes = (Collection<RecipeHolder<?>>) content[4];


                if (type.equals("lock"))
                    player.awardRecipes(recipes);

                else if (type.equals("unlock"))
                    player.resetRecipes(recipes);

                return true;
            }
        } else if (type == MemoryType.ADVANCEMENT_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID uuid = (UUID) content[2];

            ServerPlayer player = server.getPlayerList().getPlayer(uuid);

            if (player != null && region.contains(player.position()) && region.contains(pos) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                String type = (String) content[3];
                AdvancementHolder advancement = (AdvancementHolder) content[4];
                String criterionName = (String) content[5];

                if (type.equals("revoke"))
                    player.getAdvancements().award(advancement, criterionName);

                else if (type.equals("grant"))
                    player.getAdvancements().revoke(advancement, criterionName);
                return true;

            }
        } else if (type == MemoryType.PLAYER_JOIN) {
            UUID playerUUID = (UUID) content[0];
            Vec3 joinPos = (Vec3) content[1];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[2];

            ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);

            if (player != null && region.contains(player.position()) && region.contains(joinPos) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                player.connection.disconnect(Component.translatable("rewind.temporaldisjunction.connection"));
                return true;
            }
        } else if (type == MemoryType.BLOCK_UPDATE) {
            BlockPos pos = (BlockPos) content[0];

            BlockState oldState = (BlockState) content[1];


            ResourceKey<Level> dimension = (ResourceKey<Level>) content[2];

            if (region.contains(new Vec3(pos.getX(), pos.getY(), pos.getZ())) && region.dimension.equals(dimension.identifier().toString())) {
                ServerLevel level = server.getLevel(dimension);
                if (level == null) {
                    return false;
                }
                BlockState currentState = level.getBlockState(pos);
                if (!currentState.equals(oldState)) {
                    level.setBlock(pos, oldState, 18);
                    region.markRewoundBlockChanged(pos);
                }
                return true;
            }


        } else if (type == MemoryType.ENTITY_ATTRIBUTE_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID uuid = (UUID) content[2];
            Holder<Attribute> entityAttribute = (Holder<Attribute>) content[3];

            String type = (String) content[4];

            Entity entity = server.getLevel(dimension).getEntity(uuid);


            if (region.contains(pos) && entity instanceof LivingEntity && region.contains(entity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                LivingEntity living = (LivingEntity) entity;
                var attributeInstance = living.getAttribute(entityAttribute);
                if (attributeInstance == null) {
                    return true;
                }
                if (type.equals("add")) {
                    AttributeModifier modifier = (AttributeModifier) content[5];
                    attributeInstance.removeModifier(modifier.id());

                } else if (type.equals("removePersistent")) {
                    AttributeModifier modifier = (AttributeModifier) content[5];
                    attributeInstance.removeModifier(modifier.id());
                    attributeInstance.addPermanentModifier(modifier);

                } else if (type.equals("removeTemporary")) {

                    AttributeModifier modifier = (AttributeModifier) content[5];
                    attributeInstance.removeModifier(modifier.id());
                    attributeInstance.addTransientModifier(modifier);


                } else if (type.equals("setbasevalue")) {
                    double oldBaseValue = (double) content[5];
                    attributeInstance.setBaseValue(oldBaseValue);
                }
                return true;
            }


        } else if (type == MemoryType.STATUS_EFFECT_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            UUID uuid = (UUID) content[1];
            Vec3 pos = (Vec3) content[2];
            Entity entity = server.getLevel(dimension).getEntity(uuid);

            if (entity instanceof LivingEntity && region.contains(pos) && region.contains(entity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                String action = (String) content[3];
                MobEffectInstance instance = (MobEffectInstance) content[4];

                if (action.equals("apply")) {

                    ((LivingEntity) entity).removeEffect(instance.getEffect());


                } else if (action.equals("remove")) {

                    if (instance.getDuration() == 0)
                        ((StatusEffectInstanceAccessor) instance).setDuration(1);

                    ((LivingEntity) entity).addEffect(instance);


                } else if (action.equals("upgrade")) {
                    ((LivingEntity) entity).removeEffect(instance.getEffect());
                    ((LivingEntity) entity).addEffect(instance);
                }

                return true;
            }
        } else if (type == MemoryType.TITLE_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID uuid = (UUID) content[2];
            String type = (String) content[3];

            ServerPlayer player = server.getPlayerList().getPlayer(uuid);

            if (region.contains(pos) && player != null && region.contains(player.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                if (type.equals("titlefade")) {
                    int fadeInTicks = (int) content[4];
                    int fadeOutTicks = (int) content[5];
                    int remainTicks = (int) content[6];
                    ClientboundSetTitlesAnimationPacket packet = new ClientboundSetTitlesAnimationPacket(fadeInTicks, remainTicks, fadeOutTicks);
                    player.connection.send(packet);
                } else if (type.equals("clearoverlay")) {

                    Component lastOverlayMessage = (Component) content[4];

                    ClientboundSetActionBarTextPacket packet = new ClientboundSetActionBarTextPacket(
                            lastOverlayMessage != null ? lastOverlayMessage : Component.empty()
                    );
                    player.connection.send(packet);
                } else if (type.equals("cleartitle")) {
                    Component lastTitle = (Component) content[4];
                    Component lastSubtitle = (Component) content[5];
                    int fadeInTicks = content.length > 6 ? (int) content[6] : -1;
                    int remainTicks = content.length > 7 ? (int) content[7] : -1;
                    int fadeOutTicks = content.length > 8 ? (int) content[8] : -1;

                    if (fadeInTicks >= 0 && remainTicks >= 0 && fadeOutTicks >= 0) {
                        ClientboundSetTitlesAnimationPacket animationPacket = new ClientboundSetTitlesAnimationPacket(
                                fadeInTicks,
                                remainTicks,
                                fadeOutTicks
                        );
                        player.connection.send(animationPacket);
                    }

                    if (lastTitle == null && lastSubtitle == null) {
                        player.connection.send(new ClientboundClearTitlesPacket(false));
                        return true;
                    }

                    if (lastTitle != null) {
                        ClientboundSetTitleTextPacket packet1 = new ClientboundSetTitleTextPacket(lastTitle);
                        player.connection.send(packet1);
                    }
                    if (lastSubtitle != null) {
                        ClientboundSetSubtitleTextPacket packet2 = new ClientboundSetSubtitleTextPacket(lastSubtitle);
                        player.connection.send(packet2);
                    }

//                     player.connection.send(packet);


//                     player.connection.send(new ClientboundSetTitlesAnimationPacket(fadeInTicks,remainTicks,fadeOutTicks));

                    //TemporalDisjunctionMod.LOGGER.info("title & subtitle sent");
                }
                return true;
            }
        } else if (type == MemoryType.HAND_SWING) {
            UUID entityUUID = (UUID) content[0];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[1];
            Vec3 position = (Vec3) content[2];
            Entity entity = server.getLevel(dimension).getEntity(entityUUID);

            if (entity instanceof LivingEntity && region.contains(position) && region.contains(entity.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                InteractionHand hand = (InteractionHand) content[3];
                boolean bl = (boolean) content[4];


                ((LivingEntity) entity).swing(hand, bl);

                if (entity.getType() == EntityType.PLAYER) {

                    FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());

                    packet.writeEnum(hand);
                    packet.writeBoolean(bl);

                    ServerPlayNetworking.send((ServerPlayer) entity, new PlayerHandSwingS2CPacket(packet));

                } else if (entity.getType() == EntityType.IRON_GOLEM) {

                    server.getLevel(dimension).broadcastEntityEvent(entity, (byte) 4);

                }

                return true;
            }
        } else if (type == MemoryType.SET_WORLD_SPAWN) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            BlockPos spawnPos = (BlockPos) content[1];
            LevelData.RespawnData oldRespawnData = (LevelData.RespawnData) content[2];

            if (region.contains(new Vec3(spawnPos.getX(), spawnPos.getY(), spawnPos.getZ())) && region.dimension.equals(dimension.identifier().toString())) {
                server.getLevel(dimension).setRespawnData(oldRespawnData);
                return true;
            }

        } else if (type == MemoryType.HUNGER_UPDATE) {
            UUID playerUUID = (UUID) content[0];
            Vec3 pos = (Vec3) content[1];
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[2];
            int prevFoodLevel = (int) content[3];
            float prevSaturationLevel = (float) content[4];
            ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);

            if (player != null && region.contains(pos) && region.contains(player.position()) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                player.getFoodData().setFoodLevel(prevFoodLevel);
                player.getFoodData().setSaturation(prevSaturationLevel);
                player.doTick();
                return true;
            }


        } else if (type == MemoryType.SET_PLAYER_SPAWN) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            UUID playerUUID = (UUID) content[1];
            ServerPlayer.RespawnConfig newRespawn = null;
            ServerPlayer.RespawnConfig oldRespawn;
            boolean sendMessage;
            if (content.length > 4) {
                newRespawn = (ServerPlayer.RespawnConfig) content[2];
                oldRespawn = (ServerPlayer.RespawnConfig) content[3];
                sendMessage = (boolean) content[4];
            } else {
                oldRespawn = (ServerPlayer.RespawnConfig) content[2];
                sendMessage = (boolean) content[3];
            }


            ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);
            Vec3 eventPos = newRespawn == null
                    ? player != null ? player.position() : Vec3.ZERO
                    : Vec3.atLowerCornerOf(newRespawn.respawnData().pos());

            if (player != null && region.contains(eventPos) && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                player.setRespawnPosition(oldRespawn, sendMessage);
                return true;
            }


        } else if (type == MemoryType.PLAYER_DIMENSION_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 moveWorldPos = (Vec3) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);

            if (region.contains(moveWorldPos) && player != null && region.dimension.equals(dimension.identifier().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                player.teleportTo(server.getLevel(dimension), player.getX(), player.getY(), player.getZ(), Set.of(), player.getYRot(), player.getXRot(), false);
                return true;
            }

        } else if (type == MemoryType.EXP_UPDATE) {

            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);

            int totalExperiencePoints = (int) content[3];
            int level = (int) content[4];
            if (region.contains(pos) && region.dimension.equals(dimension.identifier().toString()) && player != null && region.contains(player.position()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                player.setExperienceLevels(level);
                player.setExperiencePoints(totalExperiencePoints);
                return true;
            }

        } else if (type == MemoryType.OPEN_SCREEN) {

            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);

            if (region.contains(pos) && region.dimension.equals(dimension.identifier().toString()) && player != null && region.contains(player.position()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                player.closeContainer();
                ServerPlayNetworking.send(player, new PlayerCloseScreenS2CPacket(new FriendlyByteBuf(Unpooled.buffer())));
                return true;
            }
        } else if (type == MemoryType.BLOCK_ENTITY_INVENTORY_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            BlockPos pos = (BlockPos) content[1];
            int slot = (int) content[2];
            ItemStack prevStack = (ItemStack) content[3];

            BlockEntity blockEntity = server.getLevel(dimension).getBlockEntity(pos);

            if (region.contains(new Vec3(pos.getX(), pos.getY(), pos.getZ())) && region.dimension.equals(dimension.identifier().toString()) && blockEntity instanceof Container) {
                ((Container) blockEntity).setItem(slot, prevStack);
                ((Container) blockEntity).setChanged();
                return true;
            }


        }
//        else if (type == MemoryType.SCREEN_PROPERTY_UPDATE) {
//            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
//            Vec3 pos = (Vec3) content[1];
//            UUID playerUUID = (UUID) content[2];
//            ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);
//            int id = (int) content[3];
//            int value = (int) content[4];
//            String screenInteractionHandlerClass = (String) content[5];
//
//
//            if (region.contains(pos) && region.dimension.equals(dimension.identifier().toString()) && player != null && region.contains(player.getPos())) {
//
//
//                if (screenInteractionHandlerClass.equals(player.containerMenu.getClass().getName())) {
//
//                    player.containerMenu.setProperty(id, value);
//                    player.containerMenu.syncState();
//
//                }
//            }
//
//        }

        else if (type == MemoryType.ENTITY_INVENTORY_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID entityUUID = (UUID) content[2];
            int slot = (int) content[3];
            ItemStack prevStack = (ItemStack) content[4];
            Entity entity = server.getLevel(dimension).getEntity(entityUUID);
            if (entity != null && region.contains(pos) && region.contains(entity.position()) && !TemporalDisjunctionUnit.isEntityImmune(entity) && region.dimension.equals(dimension.identifier().toString())) {
                if (entity instanceof Container) {
                    ((Container) entity).setItem(slot, prevStack.copy());
                    ((Container) entity).setChanged();
                } else if (entity instanceof AbstractHorse) {
                    Container inventory = ((IHorseBaseEntity) entity).getInventory();
                    inventory.setItem(slot, prevStack.copy());
                    inventory.setChanged();
                }
                return true;
            }

        } else if (type == MemoryType.ENDER_CHEST_INVENTORY_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);
            int slot = (int) content[3];
            ItemStack prevStack = (ItemStack) content[4];

            if (region.contains(pos) && region.dimension.equals(dimension.identifier().toString()) && player != null
                    && region.contains(player.position()) && !TemporalDisjunctionUnit.isPlayerImmune(player)) {
                player.getEnderChestInventory().setItem(slot, prevStack);
                player.containerMenu.broadcastChanges();
                return true;
            }

        } else if (type == MemoryType.PLAYER_INVENTORY_UPDATE) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);
            Inventory inventory = (Inventory) content[3];
            int slot = (int) content[4];
            ItemStack prevStack = (ItemStack) content[5];

            if (region.contains(pos) && region.dimension.equals(dimension.identifier().toString()) && player != null
                    && region.contains(player.position()) && !TemporalDisjunctionUnit.isPlayerImmune(player)) {

                if (inventory.hashCode() != player.getInventory().hashCode()) {
                    inventory = player.getInventory();
                }

                inventory.setItem(slot, prevStack);

//                player.sendMessage(Component.literal("set inventory slot: " + slot + ", stack:" + prevStack.getItem().getName().getString() +
//                        "inv = " + inventory.getClass().getName()));

                inventory.setChanged();

                player.containerMenu.broadcastChanges();

//                if(lastScreenInteractionHandler.getClass().getName().equals(player.containerMenu.getClass().getName()))
//                ((IServerPlayer)player).getScreenInteractionHandlerSyncInteractionHandler().updateSlot(player.containerMenu,slot,prevStack); //issue here?

                //update items player
//                player.getInventory().updateItems();
                return true;

            }

        } else if (type == MemoryType.CLOSE_SCREEN) {
            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);
            String type = (String) content[3];


            if (region.contains(pos) && region.dimension.equals(dimension.identifier().toString()) && player != null && region.contains(player.position()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {


                if (type.equals("handled")) {

                    BlockPos blockPos = (BlockPos) content[4];
                    BlockEntity blockEntity = player.level().getBlockEntity(blockPos);
                    if (blockEntity instanceof MenuProvider) {
                        player.openMenu((MenuProvider) blockEntity);
                    }


                } else if (type.equals("entity")) {

                    Entity entity = server.getLevel(dimension).getEntity((UUID) content[4]);

                    if (entity instanceof MenuProvider) {
                        player.openMenu((MenuProvider) entity);
                    }

                } else if (type.equals("sign")) {

                    BlockEntity blockEntity = server.getLevel(dimension).getBlockEntity((BlockPos) content[4]);

                    if (blockEntity instanceof SignBlockEntity) {
                        player.openTextEdit((SignBlockEntity) blockEntity, true);
                    }

                } else if (type.equals("horse")) {
                    UUID horseUUID = (UUID) content[4];
                    Entity horse = server.getLevel(dimension).getEntity(horseUUID);
                    if (horse instanceof AbstractHorse) {
                        player.openHorseInventory((AbstractHorse) horse, ((IHorseBaseEntity) horse).getInventory());
                    }

                } else if (type.equals("villager")) {
                    UUID villagerUUID = (UUID) content[4];
                    Entity villager = server.getLevel(dimension).getEntity(villagerUUID);
                    if (villager instanceof Villager) {
                        IVillagerEntity villagerAccessor = (IVillagerEntity) villager;
                        villagerAccessor.invokeResetSpecialPrices();
                        villagerAccessor.invokeUpdateSpecialPrices(player);
                        villagerAccessor.invokeBeginTradeWith(player);
                        ((Villager) villager).openTradingScreen(player, villager.getDisplayName(), ((Villager) villager).getVillagerData().level());
                    }
                } else if (type.equals("enderchest")) {

                    player.openMenu(new SimpleMenuProvider((containerId, inventory, playerx) -> ChestMenu.threeRows(containerId, inventory, player.getEnderChestInventory()), IEnderChestBlock.getCONTAINER_NAME()));

                } else if (type.equals("client")) {

                    String screen = (String) content[4];

                    FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
                    packet.writeUtf(screen);
                    if (screen.equals("minecartcommandblock_screen")) {
                        packet.writeUUID((UUID) content[5]);
                    } else if (screen.equals("structureblock_screen")) {
                        packet.writeBlockPos((BlockPos) content[5]);
                    }
                    ServerPlayNetworking.send(player, new PlayerOpenClientScreenS2CPacket(packet));

                }
                return true;
            }

        } else if (type == MemoryType.BLOCK_ENTITY_UPDATE) {

            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            BlockPos pos = (BlockPos) content[1];

            Vec3 vector = new Vec3(pos.getX(), pos.getY(), pos.getZ());


            if (region.contains(vector) && region.dimension.equals(dimension.identifier().toString())) {


                ServerLevel level = server.getLevel(dimension);
                if (level == null) {
                    return false;
                }

                BlockEntity blockEntity = level.getBlockEntity(pos);

                if (blockEntity != null) {
                    CompoundTag nbt = (CompoundTag) content[2];
                    blockEntity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), nbt));
                    blockEntity.setChanged();
                    level.sendBlockUpdated(blockEntity.getBlockPos(), blockEntity.getBlockState(), blockEntity.getBlockState(), 3);
                }
                return true;

            }
        } else if (type == MemoryType.CREATIVE_INVENTORY_SELECT_TAB) {

            ResourceKey<Level> dimension = (ResourceKey<Level>) content[0];
            Vec3 pos = (Vec3) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);

            CompoundTag tab = (CompoundTag) content[3];


            if (region.contains(pos) && region.dimension.equals(dimension.identifier().toString()) && player != null && region.contains(player.position()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());

                packet.writeNbt(tab);

                ServerPlayNetworking.send(player, new CreativeInventorySelectTabS2CPacket(packet));
                return true;

            }

        }

        return false;
    }



    private void refreshVillagerMerchantViews(MinecraftServer server, Villager villager, MerchantOffers offers) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.containerMenu instanceof MerchantMenu merchantMenu)) {
                continue;
            }

            if (((IMerchantScreenHandler) merchantMenu).getMerchant() != villager) {
                continue;
            }

            player.connection.send(new ClientboundMerchantOffersPacket(
                    player.containerMenu.containerId,
                    offers,
                    villager.getVillagerData().level(),
                    villager.getVillagerXp(),
                    true,
                    true
            ));
        }
    }



    private void recomputeVillagerSpecialPricesForOpenMenus(MinecraftServer server, Villager villager) {
        IVillagerEntity villagerAccessor = (IVillagerEntity) villager;
        villagerAccessor.invokeResetSpecialPrices();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.containerMenu instanceof MerchantMenu merchantMenu)) {
                continue;
            }

            if (((IMerchantScreenHandler) merchantMenu).getMerchant() != villager) {
                continue;
            }

            villagerAccessor.invokeUpdateSpecialPrices(player);

            player.connection.send(new ClientboundMerchantOffersPacket(
                    player.containerMenu.containerId,
                    villager.getOffers(),
                    villager.getVillagerData().level(),
                    villager.getVillagerXp(),
                    true,
                    true
            ));
        }
    }

    private LivingEntity getLivingEntity(ServerLevel level, UUID uuid) {
        Entity entity = level.getEntity(uuid);
        return entity instanceof LivingEntity livingEntity ? livingEntity : null;
    }
}
