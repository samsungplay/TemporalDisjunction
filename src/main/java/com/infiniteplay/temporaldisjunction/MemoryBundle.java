package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.*;
import com.infiniteplay.temporaldisjunction.packets.*;
import com.infiniteplay.temporaldisjunction.packets.ParticleS2CPacket;
import com.mojang.logging.LogUtils;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.*;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.scoreboard.*;
import net.minecraft.screen.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkHolder;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.NbtReadView;
import net.minecraft.storage.NbtWriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ErrorReporter;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.VillagerGossips;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;
import net.minecraft.world.WorldProperties;
import net.minecraft.world.border.WorldBorder;

import java.util.*;

public class MemoryBundle {

    public enum MemoryType {
        ENTITY_SPAWN, ENTITY_DESTROY, ENTITY_POSITION, ENTITY_DAMAGED, ENTITY_DATA, ENTITY_MOUNT, ENTITY_DISMOUNT, ENTITY_EQUIP, PLAYER_JOIN, BLOCK_UPDATE, HAND_SWING, SET_WORLD_SPAWN, SET_PLAYER_SPAWN, LEASH_UPDATE, HUNGER_UPDATE, EXP_UPDATE, PLAYER_DIMENSION_UPDATE, OPEN_SCREEN, PLAYER_INVENTORY_UPDATE, ENTITY_INVENTORY_UPDATE, CLOSE_SCREEN, CREATIVE_INVENTORY_SELECT_TAB,
        BLOCK_ENTITY_INVENTORY_UPDATE, SCREEN_PROPERTY_UPDATE, BLOCK_ENTITY_UPDATE, BLOCK_ANIMATION, BLOCK_BREAKING_INFO, GAME_STATE_UPDATE, TIME_SKIP, ADVANCEMENT_UPDATE, RECIPE_BOOK_UPDATE, SOUND, STATUS_EFFECT_UPDATE, PARTICLES, SET_CAMERA_ENTITY, WORLD_BORDER_UPDATE, TITLE_UPDATE, SCOREBOARD_UPDATE, TEAM_UPDATE, ENTITY_ATTRIBUTE_UPDATE, OFFERS_UPDATE, VILLAGER_EXP_UPDATE, VILLAGER_GOSSIPS_UPDATE, SLOT,
        ENDER_CHEST_INVENTORY_UPDATE
    }

    MemoryType type;
    Object[] content;

    public MemoryBundle(MemoryType type, Object... content) {
        this.type = type;
        this.content = content;

        for (int i = 0; i < content.length; i++) {
            Object cont = content[i];
            if (cont instanceof BlockPos) {
                BlockPos blockPos = (BlockPos) cont;
                content[i] = new BlockPos(blockPos.getX(), blockPos.getY(), blockPos.getZ());
            } else if (cont instanceof RegistryKey<?>) {
                content[i] = RegistryKey.of(RegistryKeys.WORLD, ((RegistryKey<?>) cont).getValue());
            } else if (cont instanceof UUID) {
                content[i] = UUID.fromString(cont.toString());
            }

        }

    }

    public static Set<String> clientOverlapList = new HashSet<>();

    public static ServerPlayerEntity getResponsiblePlayer(MemoryBundle memory, Vec3d eventPos, MinecraftServer server) {

        if (memory.type == MemoryType.SOUND) {

            RegistryKey<World> dimension = (RegistryKey<World>) memory.content[0];

            ServerWorld world = server.getWorld(dimension);

            if (world == null) {
                return null;
            }

            float volume = (float) memory.content[5];
            double distance = 16.0 * Math.max(1.0f, volume);
            double distanceSq = distance * distance;

            return PlayerLookup.tracking(world, BlockPos.ofFloored(eventPos)).stream()
                    .filter(player -> player.getEntityPos().squaredDistanceTo(eventPos) < distanceSq)
                    .min(Comparator.comparing(player -> player.getUuid()))
                    .orElse(null);


        } else if (memory.type == MemoryType.PARTICLES) {

            RegistryKey<World> dimension = (RegistryKey<World>) memory.content[2];
            ServerWorld world = server.getWorld(dimension);
            if (world == null) {
                return null;
            }
            return PlayerLookup.tracking(world, BlockPos.ofFloored(eventPos)).stream()
                    .sorted(Comparator.comparing(player -> player.getUuid())) // or distance
                    .filter(player -> player.getEntityPos().squaredDistanceTo(eventPos) < 512 * 512)
                    .findFirst()
                    .orElse(null);

        } else if (memory.type == MemoryType.BLOCK_ENTITY_UPDATE) {

            ServerWorld world = server.getWorld((RegistryKey<World>) memory.content[0]);
            if (world == null) {
                return null;
            }

            return PlayerLookup.tracking(world, BlockPos.ofFloored(eventPos)).stream()
                    .min(Comparator.comparing(player -> player.getUuid()))
                    .orElse(null);


        } else if (memory.type == MemoryType.WORLD_BORDER_UPDATE) {

            Collection<ServerPlayerEntity> players = PlayerLookup.all(server);

            if (!players.isEmpty())
                return players.stream().findFirst().get();


        }

        return null;

    }

    public static boolean shouldSave(ServerPlayerEntity fromPlayer, MinecraftServer server, Vec3d eventPos, MemoryBundle memory) {
        ServerPlayerEntity player = getResponsiblePlayer(memory, eventPos, server);
        return player != null && fromPlayer != null && fromPlayer.getUuid().equals(player.getUuid());
    }


    public void logOverLap() {

        String hash = "";
        if (type == MemoryType.BLOCK_ENTITY_UPDATE) {

            hash = this.type.name() + "@" + this.content[content.length - 1] + "@" + ((BlockPos) content[1]).toShortString() + "@" + ((RegistryKey<World>) content[0]).getValue().toString();

        } else if (type == MemoryType.SOUND) {


            hash = this.type.name() + "@" + this.content[content.length - 1] + "@" + ((Vec3d) content[1]).toString() + "@" + ((Identifier) content[3]).toString() + "@" + ((RegistryKey<World>) content[0]).getValue().toString();

        } else if (type == MemoryType.PARTICLES) {


            hash = this.type.name() + "@" + this.content[content.length - 1] + "@" + ((Vec3d) content[0]).toString() + "@" + (int) content[1] + "@" + ((RegistryKey<World>) content[3]).getValue().toString();
        } else if (type == MemoryType.WORLD_BORDER_UPDATE) {
            hash = this.type.name() + "@" + this.content[content.length - 1] + "@" + ((RegistryKey<World>) content[0]).getValue().toString();
        }

        clientOverlapList.add(hash);

    }

    public static boolean clientOverlaps(MemoryBundle memoryBundle) {
        String hash = "";
        if (memoryBundle.type == MemoryType.BLOCK_ENTITY_UPDATE) {

            hash = memoryBundle.type.name() + "@" + memoryBundle.content[memoryBundle.content.length - 1] + "@" + ((BlockPos) memoryBundle.content[1]).toShortString() + "@" + ((RegistryKey<World>) memoryBundle.content[0]).getValue().toString();
        } else if (memoryBundle.type == MemoryType.SOUND) {
            hash = memoryBundle.type.name() + "@" + memoryBundle.content[memoryBundle.content.length - 1] + "@" + ((Vec3d) memoryBundle.content[1]).toString() + "@" + ((Identifier) memoryBundle.content[3]).toString() + "@" + ((RegistryKey<World>) memoryBundle.content[0]).getValue().toString();

        } else if (memoryBundle.type == MemoryType.PARTICLES) {


            hash = memoryBundle.type.name() + "@" + memoryBundle.content[memoryBundle.content.length - 1] + "@" + ((Vec3d) memoryBundle.content[0]).toString() + "@" + (int) (memoryBundle.content[1]) + "@" + ((RegistryKey<World>) memoryBundle.content[3]).getValue().toString();

        } else if (memoryBundle.type == MemoryType.WORLD_BORDER_UPDATE) {
            hash = memoryBundle.type.name() + "@" + memoryBundle.content[memoryBundle.content.length - 1] + "@" + ((RegistryKey<World>) memoryBundle.content[0]).getValue().toString();
        }


        return clientOverlapList.contains(hash);
    }

    public boolean rewind(MinecraftServer server, DisjunctionField region, long time) {


        if (type == MemoryType.ENTITY_SPAWN) {
            UUID entityUUID = (UUID) content[0];
            RegistryKey<World> dimension = (RegistryKey<World>) content[1];
            Vec3d spawnPos = (Vec3d) content[2];

            Entity entity = server.getWorld(dimension).getEntity(entityUUID);

            if (region.contains(spawnPos) && entity != null && region.contains(entity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                entity.remove(Entity.RemovalReason.DISCARDED);


                EntitiesDestroyS2CPacket packet = new EntitiesDestroyS2CPacket(entity.getId());

                for (ServerPlayerEntity player : server.getWorld(dimension).getPlayers()) {
                    player.networkHandler.sendPacket(packet);
                }

                entity.tick();

                TemporalDisjunctionMod.entityVelocityMap.remove(entityUUID);

                //TemporalDisjunctionMod.LOGGER.info("entity rewind killed: " + entity.getUuid());
                return true;
            }

        } else if (type == MemoryType.TIME_SKIP) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            long timeOfDay = (long) content[1];
            String id = (String) content[2];

            if (region.dimension.equals(dimension.getValue().toString()) && id == null) {
                region.timeOfDay = timeOfDay;
            } else if (region.dimension.equals(dimension.getValue().toString()) && region.id.equals(id)) {
                region.timeOfDay = timeOfDay;
                return true;
            }

        } else if (type == MemoryType.SET_CAMERA_ENTITY) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID cameraEntityUUID = (UUID) content[2];
            UUID playerEntityUUID = (UUID) content[3];

            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerEntityUUID);

            if (player != null && region.contains(player.getEntityPos()) && region.contains(pos) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                Entity cameraEntity = server.getWorld(dimension).getEntity(cameraEntityUUID);
                if (cameraEntity != null) {
                    player.setCameraEntity(cameraEntity);
                }
                return true;
            }

        } else if (type == MemoryType.LEASH_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            UUID targetEntityUUID = (UUID) content[1];
            UUID previousLeashHolderUUID = (UUID) content[2];

            Entity targetEntity = server.getWorld(dimension).getEntity(targetEntityUUID);

            if (targetEntity instanceof MobEntity && !TemporalDisjunctionUnit.isEntityImmune(targetEntity) && region.contains(targetEntity.getEntityPos()) &&
                    region.dimension.equals(dimension.getValue().toString())) {
                MobEntity mobEntity = (MobEntity) targetEntity;
                if (previousLeashHolderUUID == null) {
                    mobEntity.detachLeashWithoutDrop();
                } else {
                    Entity previousLeashHolder = server.getWorld(dimension).getEntity(previousLeashHolderUUID);
                    if (previousLeashHolder != null) {
                        mobEntity.attachLeash(previousLeashHolder, true);
                    }
                }
                return true;
            }

        } else if (type == MemoryType.BLOCK_ANIMATION) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            BlockPos pos = (BlockPos) content[1];
            int type = (int) content[2];
            int data = (int) content[3];


            Vec3d vector = new Vec3d(pos.getX(), pos.getY(), pos.getZ());

            if (region.contains(vector) && region.dimension.equals(dimension.getValue().toString())) {
                server.getWorld(dimension).addSyncedBlockEvent(pos, server.getWorld(dimension).getBlockState(pos).getBlock(), type, data);
                return true;
            }

        } else if (type == MemoryType.BLOCK_BREAKING_INFO) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            BlockPos pos = (BlockPos) content[1];
            Vec3d vector = new Vec3d(pos.getX(), pos.getY(), pos.getZ());

            int progress = (int) content[2];

            if (region.contains(vector) && region.dimension.equals(dimension.getValue().toString())) {
                server.getWorld(dimension).setBlockBreakingInfo(Integer.MIN_VALUE, pos, progress);
                return true;
            }


        } else if (type == MemoryType.GAME_STATE_UPDATE) {

            RegistryKey<World> dimension = (RegistryKey<World>) content[0];

            GameStateChangeS2CPacket packet = (GameStateChangeS2CPacket) content[1];


            if (region.dimension.equals(dimension.getValue().toString())) {

                if (packet.getReason() == GameStateChangeS2CPacket.RAIN_GRADIENT_CHANGED) {
                    String id = (String) content[5];
                    if (id == null || region.id.equals(id)) {
                        region.sendPackets(packet, server.getWorld(dimension));
                        region.rainGradientPrev = region.rainGradient;
                        region.rainGradient = packet.getValue();
                        region.clearWeatherTime = (int) content[2];
                        region.rainTime = (int) content[3];
                        region.thunderTime = (int) content[4];
                        if (region.id.equals(id)) {
                            return true;
                        }
                    }
                } else if (packet.getReason() == GameStateChangeS2CPacket.THUNDER_GRADIENT_CHANGED) {
                    String id = (String) content[5];
                    if (id == null || region.id.equals(id)) {
                        region.sendPackets(packet, server.getWorld(dimension));
                        region.thunderGradientPrev = region.thunderGradient;
                        region.thunderGradient = packet.getValue();
                        region.clearWeatherTime = (int) content[2];
                        region.rainTime = (int) content[3];
                        region.thunderTime = (int) content[4];
                        if (region.id.equals(id)) {
                            return true;
                        }
                    }

                } else if (packet.getReason() == GameStateChangeS2CPacket.RAIN_STARTED) {
                    String id = (String) content[5];
                    if (id == null || region.id.equals(id)) {
                        region.sendPackets(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_STOPPED, 0.0f), server.getWorld(dimension));
                        region.isRaining = false;
                        region.isThundering = false;
                        region.clearWeatherTime = (int) content[2];
                        region.rainTime = (int) content[3];
                        region.thunderTime = (int) content[4];
                        if (region.id.equals(id)) {
                            return true;
                        }
                    }
                } else if (packet.getReason() == GameStateChangeS2CPacket.RAIN_STOPPED) {
                    String id = (String) content[5];
                    if (id == null || region.id.equals(id)) {
                        region.sendPackets(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_STARTED, 0.0f), server.getWorld(dimension));
                        region.isRaining = true;
                        if (region.thunderGradient > 0)
                            region.isThundering = true;
                        region.clearWeatherTime = (int) content[2];
                        region.rainTime = (int) content[3];
                        region.thunderTime = (int) content[4];
                        if (region.id.equals(id)) {
                            return true;
                        }
                    }
                } else if (packet.getReason() == GameStateChangeS2CPacket.GAME_MODE_CHANGED) {

                    ServerPlayerEntity player = server.getPlayerManager().getPlayer((UUID) content[2]);

                    Vec3d pos = (Vec3d) content[3];

                    if (player != null && region.contains(player.getEntityPos()) && region.contains(pos) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                        player.changeGameMode((GameMode) content[4]);

                        return true;

                    }
                }


            }

        } else if (type == MemoryType.OFFERS_UPDATE) {

            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID uuid = (UUID) content[2];

            Entity entity = server.getWorld(dimension).getEntity(uuid);

            if (region.dimension.equals(dimension.getValue().toString()) && region.contains(pos) && entity instanceof VillagerEntity && region.contains(entity.getEntityPos()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                TradeOfferList list = (TradeOfferList) content[3];

                ((VillagerEntity) entity).setOffers(list);


                if (((VillagerEntity) entity).getCustomer() != null) {
                    PlayerEntity player = ((VillagerEntity) entity).getCustomer();

                    if (player instanceof ServerPlayerEntity) {
                        if (player.currentScreenHandler instanceof MerchantScreenHandler) {
                            ((ServerPlayerEntity) player).networkHandler.sendPacket(new SetTradeOffersS2CPacket(player.currentScreenHandler.syncId, list, ((VillagerEntity) entity).getVillagerData().level(), ((VillagerEntity) entity).getExperience(), true, true));
                        }

                    }
                }

                //TemporalDisjunctionMod.LOGGER.info("offers rewind");
                return true;

            }

        } else if (type == MemoryType.VILLAGER_EXP_UPDATE) {

            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID uuid = (UUID) content[2];

            Entity entity = server.getWorld(dimension).getEntity(uuid);

            if (region.dimension.equals(dimension.getValue().toString()) && region.contains(pos) && entity instanceof VillagerEntity && region.contains(entity.getEntityPos()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                int amount = (int) content[3];

                ((VillagerEntity) entity).setExperience(amount);


                if (((VillagerEntity) entity).getCustomer() != null) {
                    PlayerEntity player = ((VillagerEntity) entity).getCustomer();

                    if (player instanceof ServerPlayerEntity) {
                        if (player.currentScreenHandler instanceof MerchantScreenHandler) {
                            ((ServerPlayerEntity) player).networkHandler.sendPacket(new SetTradeOffersS2CPacket(player.currentScreenHandler.syncId, ((VillagerEntity) entity).getOffers(), ((VillagerEntity) entity).getVillagerData().level(), ((VillagerEntity) entity).getExperience(), true, true));
                        }

                    }
                }

                //TemporalDisjunctionMod.LOGGER.info("exp rewind");
                return true;

            }

        } else if (type == MemoryType.VILLAGER_GOSSIPS_UPDATE) {

            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID uuid = (UUID) content[2];

            Entity entity = server.getWorld(dimension).getEntity(uuid);

            if (region.dimension.equals(dimension.getValue().toString()) && region.contains(pos) && entity instanceof VillagerEntity && region.contains(entity.getEntityPos()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                NbtCompound nbt = (NbtCompound) content[3];

                VillagerGossips rememberedGossips = nbt.get("gossips", VillagerGossips.CODEC).get();

                ((VillagerEntityAccessor) entity).setGossip(rememberedGossips);

                return true;
            }

        } else if (type == MemoryType.SLOT) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID uuid = (UUID) content[2];
            int slot = (int) content[3];

            ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);


            if (player != null && region.contains(player.getEntityPos()) && region.contains(pos) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                PacketByteBuf buf = PacketByteBufs.create();

                buf.writeInt(slot);

                player.getInventory().setSelectedSlot(slot);

                ServerPlayNetworking.send(player, new SlotS2CPacket(buf));

                return true;

            }
        } else if (type == MemoryType.SCOREBOARD_UPDATE) {

            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            EntityType entityType = (EntityType) content[1];
            UUID uuid = (UUID) content[2];

            Entity entity = entityType != EntityType.PLAYER ? server.getWorld(dimension).getEntity(uuid) : server.getPlayerManager().getPlayer(uuid);

            if (entity != null && region.contains(entity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                String type = (String) content[3];
                if (type.equals("set")) {
                    String objectiveName = (String) content[4];
                    int prevScore = (int) content[5];
                    Scoreboard scoreboard = server.getScoreboard();
                    ScoreboardObjective objective = scoreboard.getNullableObjective(objectiveName);
                    if (objective != null) {
                        ScoreAccess scoreAccess = scoreboard.getOrCreateScore(entity, objective);
                        scoreAccess.setScore(prevScore);
                    }

                } else if (type.equals("reset")) {
                    String objectiveName = (String) content[4];
                    Scoreboard scoreboard = server.getScoreboard();
                    ScoreboardObjective objective = scoreboard.getNullableObjective(objectiveName);
                    if (objective != null)
                        scoreboard.removeScore(entity, objective);
                }
                return true;
            }
        } else if (type == MemoryType.ENTITY_DESTROY) {
            UUID entityUUID = (UUID) content[0];
            RegistryKey<World> dimension = (RegistryKey<World>) content[1];
            NbtWriteView data = (NbtWriteView) content[2];
            EntityType entityType = (EntityType) content[3];
            Vec3d pos = (Vec3d) content[4];
            float yaw = (float) content[5];
            float pitch = (float) content[6];

            if (!region.contains(pos) || !region.dimension.equals(dimension.getValue().toString())) return false;


            if (entityType == EntityType.PLAYER) {

                ServerPlayerEntity playerEntity = server.getPlayerManager().getPlayer(entityUUID);
                if (playerEntity != null && region.contains(playerEntity.getEntityPos()) && !TemporalDisjunctionUnit.isEntityImmune(playerEntity)) {


                    playerEntity.teleport(server.getWorld(dimension), pos.getX(), pos.getY(), pos.getZ(), Set.of(), (float) (pitch * 360) / 256.0F, (float) (yaw * 360) / 256.0F, false);
//                    playerEntity.updateTrackedPosition(pos.getX(), pos.getY(), pos.getZ());
//                    playerEntity.refreshPositionAfterTeleport(pos);
//                    playerEntity.setPitch((float) (pitch * 360) / 256.0F);
//                    playerEntity.setYaw((float) (yaw * 360) / 256.0F);
//                    playerEntity.updateTrackedPositionAndAngles(pos, playerEntity.getYaw(), playerEntity.getPitch());
                    ((IEntity) playerEntity).setRemovalReason(null);
                    playerEntity.setHealth(1.0f);
                    ((ILivingEntity) playerEntity).setDeathTime(0);
                    ((ILivingEntity) playerEntity).setDead(false);
                    playerEntity.setPose(EntityPose.STANDING);
                    playerEntity.calculateDimensions();
                    playerEntity.closeHandledScreen();
                    ServerPlayNetworking.send(playerEntity, new PlayerCloseScreenS2CPacket(PacketByteBufs.create()));
                    playerEntity.tick();

                }

                return true;

            }


            Entity entity = entityType.create(server.getWorld(dimension), SpawnReason.COMMAND);

            ((IEntity) entity).setRemovalReason(null);


            entity.setUuid(entityUUID);

            ErrorReporter.Logging logging = new ErrorReporter.Logging(entity.getErrorReporterContext(), LogUtils.getLogger());

            entity.readData(NbtReadView.create(logging, entity.getRegistryManager(), data.getNbt()));

            entity.updatePositionAndAngles(pos.x, pos.y, pos.z, yaw, pitch);

//            if(entity instanceof LightningEntity) {
//                return;
//            }
            if (entity instanceof LivingEntity) {

                ((LivingEntity) entity).setHealth(1.0f);
                ((ILivingEntity) entity).setDeathTime(0);
                ((ILivingEntity) entity).setDead(false);
                entity.setPose(EntityPose.STANDING);
                entity.calculateDimensions();


//                entity.setPose(EntityPose.DYING);
//                entity.tick();
//                new Thread(() -> {
//                    try {
//                        Thread.sleep(50*20*3);
//                        server.submit(() -> {
//                            entity.setPose(EntityPose.STANDING);
//                            entity.tick();
//
//                        });
//
//                    } catch (InterruptedException e) {
//                        e.printStackTrace();
//                    }
//
//                }).start();
            }

            if (!TemporalDisjunctionUnit.isEntityImmune(entity)) {

                server.getWorld(dimension).spawnEntity(entity);
                server.submit(() -> {
                    entity.getEntityWorld().sendEntityStatus(entity, (byte) 127);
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
            RegistryKey<World> dimension = (RegistryKey<World>) content[1];
            Vec3d damagedPos = (Vec3d) content[2];
            Entity entity = server.getWorld(dimension).getEntity(entityUUID);

            if (region.contains(damagedPos) && entity instanceof LivingEntity && region.contains(entity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                entity.getEntityWorld().sendEntityDamage(entity, entity.getDamageSources().generic());
                return true;
            }


        } else if (type == MemoryType.TEAM_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            UUID entityUUID = (UUID) content[1];
            Vec3d pos = (Vec3d) content[2];
            String entityName = (String) content[3];

            Entity entity = server.getWorld(dimension).getEntity(entityUUID);

            if (region.contains(pos) && entity != null && region.contains(entity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                String type = (String) content[4];

                try {
                    if (type.equals("leave")) {

                        server.getScoreboard().addScoreHolderToTeam(entityName, (Team) content[5]);

                    } else if (type.equals("join")) {

                        server.getScoreboard().removeScoreHolderFromTeam(entityName, (Team) content[5]);

                    }
                } catch (IllegalStateException ignored) {

                }

                return true;
            }

        } else if (type == MemoryType.ENTITY_POSITION) {
            UUID entityUUID = (UUID) content[0];
            RegistryKey<World> dimension = (RegistryKey<World>) content[1];
            Vec3d position = (Vec3d) content[2];
            float pitch = (float) content[3];
            float yaw = (float) content[4];
            Vec3d velocity = (Vec3d) content[5];


            Entity entity = server.getWorld(dimension).getEntity(entityUUID);
            if (entity != null && region.contains(position) && region.contains(entity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                TemporalDisjunctionMod.entityVelocityMap.put(entityUUID, velocity);

                if (!entity.hasVehicle())
                    entity.teleport((ServerWorld) entity.getEntityWorld(), position.getX(), position.getY(), position.getZ(), Set.of(), yaw, pitch, false);

                return true;

            }

        } else if (type == MemoryType.ENTITY_DATA) {
            UUID entityUUID = (UUID) content[0];
            RegistryKey<World> dimension = (RegistryKey<World>) content[1];
            Vec3d position = (Vec3d) content[2];
            Entity entity = server.getWorld(dimension).getEntity(entityUUID);
            TrackedData<Object> key = (TrackedData<Object>) content[3];
            Object value = content[4];

            if (entity != null && region.contains(position) && region.contains(entity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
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


                entity.getDataTracker().set(key, value, true);
                entity.tick();

                List<DataTracker.SerializedEntry<?>> entries = entity.getDataTracker().getDirtyEntries();
                for (ServerPlayerEntity player : PlayerLookup.tracking(entity)) {
                    if (entries != null)
                        player.networkHandler.sendPacket(new EntityTrackerUpdateS2CPacket(entity.getId(), entries));
                }
                if(entity instanceof ServerPlayerEntity) {
                    ((ServerPlayerEntity) entity).playerTick();

                }
                return true;
            }

        } else if (type == MemoryType.WORLD_BORDER_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            String id = (String) content[1];
            Vec3d pos = (Vec3d) content[2];


            if (region.dimension.equals(dimension.getValue().toString()) && region.containsIgnoreY(pos)) {

                ServerWorld world = server.getWorld(dimension);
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
                        worldBorder.interpolateSize(sizeLerpTarget, size, sizeLerpTime, world.getTimeOfDay());

                    } else {
                        worldBorder.setSize(size);
                    }

                    worldBorder.setMaxRadius(maxRadius);
                    worldBorder.setWarningBlocks(warningBlocks);
                    worldBorder.setWarningTime(warningTime);

                } else if (id.equals("center")) {
                    world.getWorldBorder().setCenter(pos.x, pos.z);
                } else if (id.equals("interpolate")) {
                    long sizeLerpTime = (long) content[3];
                    double sizeLerpTarget = (double) content[4];
                    double size = (double) content[5];

                    if (sizeLerpTime > 0) {
                        worldBorder.interpolateSize(sizeLerpTarget, size, sizeLerpTime, world.getTimeOfDay());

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
            RegistryKey<World> dimension = (RegistryKey<World>) content[1];
            Vec3d position = (Vec3d) content[2];
            Entity entity = server.getWorld(dimension).getEntity(entityUUID);

            UUID mountEntityUUID = (UUID) content[3];
            Vec3d mountPosition = (Vec3d) content[4];
            Entity mountEntity = server.getWorld(dimension).getEntity(mountEntityUUID);

            if (entity != null && region.contains(position) && region.contains(mountPosition) && mountEntity != null && region.contains(entity.getEntityPos()) && region.contains(mountEntity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity) && !TemporalDisjunctionUnit.isEntityImmune(mountEntity)) {

                mountEntity.stopRiding();
                mountEntity.tick();
                entity.tick();

                return true;

            }
        } else if (type == MemoryType.ENTITY_DISMOUNT) {
            UUID entityUUID = (UUID) content[0];
            RegistryKey<World> dimension = (RegistryKey<World>) content[1];
            Vec3d position = (Vec3d) content[2];
            Entity entity = server.getWorld(dimension).getEntity(entityUUID);

            UUID disMountEntityUUID = (UUID) content[3];
            Vec3d disMountPosition = (Vec3d) content[4];
            Entity disMountEntity = server.getWorld(dimension).getEntity(disMountEntityUUID);


            if (entity != null && region.contains(position) && region.contains(disMountPosition) && disMountEntity != null && region.contains(entity.getEntityPos()) && region.contains(disMountEntity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity) && !TemporalDisjunctionUnit.isEntityImmune(disMountEntity)) {

                disMountEntity.startRiding(entity, true, false);
                disMountEntity.tick();
                entity.tick();

                return true;


            }
        } else if (type == MemoryType.ENTITY_EQUIP) {

            UUID entityUUID = (UUID) content[0];
            RegistryKey<World> dimension = (RegistryKey<World>) content[1];
            Vec3d position = (Vec3d) content[2];
            Entity entity = server.getWorld(dimension).getEntity(entityUUID);

            if (entity instanceof LivingEntity && region.contains(position) && region.contains(entity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                ((LivingEntity) entity).equipStack((EquipmentSlot) content[3], (ItemStack) content[4]);
                entity.tick();
                return true;
            }
        } else if (type == MemoryType.RECIPE_BOOK_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID uuid = (UUID) content[2];

            ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);

            if (player != null && region.contains(player.getEntityPos()) && region.contains(pos) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                String type = (String) content[3];

                Collection<RecipeEntry<?>> recipes = (Collection<RecipeEntry<?>>) content[4];


                if (type.equals("lock"))
                    player.getRecipeBook().unlockRecipes(recipes, player);

                else if (type.equals("unlock"))
                    player.getRecipeBook().lockRecipes(recipes, player)
                            ;

                return true;
            }
        } else if (type == MemoryType.ADVANCEMENT_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID uuid = (UUID) content[2];

            ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);

            if (player != null && region.contains(player.getEntityPos()) && region.contains(pos) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                String type = (String) content[3];
                AdvancementEntry advancement = (AdvancementEntry) content[4];
                String criterionName = (String) content[5];

                if (type.equals("revoke"))
                    player.getAdvancementTracker().grantCriterion(advancement, criterionName);

                else if (type.equals("grant"))
                    player.getAdvancementTracker().revokeCriterion(advancement, criterionName);
                return true;

            }
        } else if (type == MemoryType.PLAYER_JOIN) {
            UUID playerUUID = (UUID) content[0];
            Vec3d joinPos = (Vec3d) content[1];
            RegistryKey<World> dimension = (RegistryKey<World>) content[2];

            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerUUID);

            if (player != null && region.contains(player.getEntityPos()) && region.contains(joinPos) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                player.networkHandler.disconnect(Text.translatable("rewind.temporaldisjunction.connection"));
                return true;
            }
        } else if (type == MemoryType.BLOCK_UPDATE) {
            BlockPos pos = (BlockPos) content[0];

            BlockState oldState = (BlockState) content[1];


            RegistryKey<World> dimension = (RegistryKey<World>) content[2];

            if (region.contains(new Vec3d(pos.getX(), pos.getY(), pos.getZ())) && region.dimension.equals(dimension.getValue().toString())) {
                server.getWorld(dimension).setBlockState(pos, oldState);
                return true;
            }


        } else if (type == MemoryType.ENTITY_ATTRIBUTE_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID uuid = (UUID) content[2];
            RegistryEntry<EntityAttribute> entityAttribute = (RegistryEntry<EntityAttribute>) content[3];

            String type = (String) content[4];

            Entity entity = server.getWorld(dimension).getEntity(uuid);


            if (region.contains(pos) && entity instanceof LivingEntity && region.contains(entity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {

                LivingEntity living = (LivingEntity) entity;
                if (type.equals("add")) {
                    EntityAttributeModifier modifier = (EntityAttributeModifier) content[5];
                    living.getAttributeInstance(entityAttribute).removeModifier(modifier);

                } else if (type.equals("removePersistent")) {
                    EntityAttributeModifier modifier = (EntityAttributeModifier) content[5];
                    if (!living.getAttributeInstance(entityAttribute).hasModifier(modifier.id()))
                        living.getAttributeInstance(entityAttribute).addPersistentModifier(modifier);

                } else if (type.equals("removeTemporary")) {

                    EntityAttributeModifier modifier = (EntityAttributeModifier) content[5];
                    if (!living.getAttributeInstance(entityAttribute).hasModifier(modifier.id()))
                        living.getAttributeInstance(entityAttribute).addTemporaryModifier(modifier);


                } else if (type.equals("setbasevalue")) {
                    double oldBaseValue = (double) content[5];
                    living.getAttributeInstance(entityAttribute).setBaseValue(oldBaseValue);
                }
                return true;
            }


        } else if (type == MemoryType.STATUS_EFFECT_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            UUID uuid = (UUID) content[1];
            Vec3d pos = (Vec3d) content[2];
            Entity entity = server.getWorld(dimension).getEntity(uuid);

            if (entity instanceof LivingEntity && region.contains(pos) && region.contains(entity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                String action = (String) content[3];
                StatusEffectInstance instance = (StatusEffectInstance) content[4];

                if (action.equals("apply")) {

                    ((LivingEntity) entity).removeStatusEffect(instance.getEffectType());


                } else if (action.equals("remove")) {

                    if (instance.getDuration() == 0)
                        ((IStatusEffectInstance) instance).setDuration(1);

                    ((LivingEntity) entity).addStatusEffect(instance);


                } else if (action.equals("upgrade")) {
                    ((LivingEntity) entity).removeStatusEffect(instance.getEffectType());
                    ((LivingEntity) entity).addStatusEffect(instance);
                }

                return true;
            }
        } else if (type == MemoryType.TITLE_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID uuid = (UUID) content[2];
            String type = (String) content[3];

            ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);

            if (region.contains(pos) && player != null && region.contains(player.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                if (type.equals("titlefade")) {
                    int fadeInTicks = (int) content[4];
                    int fadeOutTicks = (int) content[5];
                    int remainTicks = (int) content[6];
                    TitleFadeS2CPacket packet = new TitleFadeS2CPacket(fadeOutTicks, remainTicks, fadeInTicks);
                    player.networkHandler.sendPacket(packet);
                } else if (type.equals("clearoverlay")) {

                    Text lastOverlayMessage = (Text) content[4];

                    if (lastOverlayMessage != null) {
                        OverlayMessageS2CPacket packet = new OverlayMessageS2CPacket(lastOverlayMessage);
                        player.networkHandler.sendPacket(packet);
                    }
                } else if (type.equals("cleartitle")) {
                    Text lastTitle = (Text) content[4];
                    Text lastSubtitle = (Text) content[5];

                    if (lastTitle != null) {
                        TitleS2CPacket packet1 = new TitleS2CPacket(lastTitle);
                        player.networkHandler.sendPacket(packet1);
                    }
                    if (lastSubtitle != null) {
                        SubtitleS2CPacket packet2 = new SubtitleS2CPacket(lastSubtitle);
                        player.networkHandler.sendPacket(packet2);
                    }

//                     player.networkHandler.sendPacket(packet);


//                     player.networkHandler.sendPacket(new TitleFadeS2CPacket(fadeInTicks,remainTicks,fadeOutTicks));

                    //TemporalDisjunctionMod.LOGGER.info("title & subtitle sent");
                }
                return true;
            }
        } else if (type == MemoryType.HAND_SWING) {
            UUID entityUUID = (UUID) content[0];
            RegistryKey<World> dimension = (RegistryKey<World>) content[1];
            Vec3d position = (Vec3d) content[2];
            Entity entity = server.getWorld(dimension).getEntity(entityUUID);

            if (entity instanceof LivingEntity && region.contains(position) && region.contains(entity.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(entity)) {
                Hand hand = (Hand) content[3];
                boolean bl = (boolean) content[4];


                ((LivingEntity) entity).swingHand(hand, bl);

                if (entity.getType() == EntityType.PLAYER) {

                    PacketByteBuf packet = PacketByteBufs.create();

                    packet.writeEnumConstant(hand);
                    packet.writeBoolean(bl);

                    ServerPlayNetworking.send((ServerPlayerEntity) entity, new PlayerHandSwingS2CPacket(packet));

                } else if (entity.getType() == EntityType.IRON_GOLEM) {

                    server.getWorld(dimension).sendEntityStatus(entity, (byte) 4);

                }

                return true;
            }
        } else if (type == MemoryType.SET_WORLD_SPAWN) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            BlockPos spawnPos = (BlockPos) content[1];
            GlobalPos oldGlobalPos = (GlobalPos) content[2];
            float oldPitch = (float) content[3];
            float oldYaw = (float) content[4];

            if (region.contains(new Vec3d(spawnPos.getX(), spawnPos.getY(), spawnPos.getZ())) && region.dimension.equals(dimension.getValue().toString())) {
                server.getWorld(dimension).setSpawnPoint(new WorldProperties.SpawnPoint(oldGlobalPos, oldYaw, oldPitch));
                return true;
            }

        } else if (type == MemoryType.PARTICLES) {


            try {
                Vec3d pos = (Vec3d) content[0];
                PacketByteBuf buf = (PacketByteBuf) content[1];

                RegistryKey<World> dimension = (RegistryKey<World>) content[2];

                if (region.contains(pos) && region.dimension.equals(dimension.getValue().toString())) {
//                int id = (int) content[2];


                    for (ServerPlayerEntity player : server.getWorld(dimension).getPlayers()) {

                        ServerPlayNetworking.send(player, new ParticleS2CPacket(buf));

                    }
                    return true;

                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else if (type == MemoryType.SOUND) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];

            if (region.contains(pos) && region.dimension.equals(dimension.getValue().toString())) {

                String soundClass = (String) content[2];
                Identifier id = (Identifier) content[3];
                String soundCategory = (String) content[4];
                float volume = (float) content[5];
                float pitch = (float) content[6];
                boolean repeat = (boolean) content[7];
                int repeatDelay = (int) content[8];
                String attenuationType = (String) content[9];
                boolean looping = (boolean) content[10];


                PacketByteBuf packet = PacketByteBufs.create();


                packet.writeDouble(pos.x);
                packet.writeDouble(pos.y);
                packet.writeDouble(pos.z);
                packet.writeString(soundClass);
                packet.writeIdentifier(id);

                packet.writeString(soundCategory);
                packet.writeFloat(volume);
                packet.writeFloat(pitch);
                packet.writeBoolean(repeat);
                packet.writeInt(repeatDelay);
                packet.writeString(attenuationType);
                packet.writeBoolean(looping);
                packet.writeLong((long) content[11]);


                for (ServerPlayerEntity player : server.getWorld(dimension).getPlayers()) {
                    ServerPlayNetworking.send(player, new SoundS2CPacket(packet));
                }

                return true;
            }

        } else if (type == MemoryType.HUNGER_UPDATE) {
            UUID playerUUID = (UUID) content[0];
            Vec3d pos = (Vec3d) content[1];
            RegistryKey<World> dimension = (RegistryKey<World>) content[2];
            int prevFoodLevel = (int) content[3];
            float prevSaturationLevel = (float) content[4];
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerUUID);

            if (player != null && region.contains(pos) && region.contains(player.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                player.getHungerManager().setFoodLevel(prevFoodLevel);
                player.getHungerManager().setSaturationLevel(prevSaturationLevel);
                player.playerTick();
                return true;
            }


        } else if (type == MemoryType.SET_PLAYER_SPAWN) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            UUID playerUUID = (UUID) content[1];
            ServerPlayerEntity.Respawn oldRespawn = (ServerPlayerEntity.Respawn) content[2];
            boolean sendMessage = (boolean) content[3];


            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerUUID);

            if (player != null && region.contains(player.getEntityPos()) && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                player.setSpawnPoint(oldRespawn, sendMessage);
                return true;
            }


        } else if (type == MemoryType.PLAYER_DIMENSION_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d moveWorldPos = (Vec3d) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerUUID);

            if (region.contains(moveWorldPos) && player != null && region.dimension.equals(dimension.getValue().toString()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                player.teleport(server.getWorld(dimension), player.getX(), player.getY(), player.getZ(), Set.of(), player.getYaw(), player.getPitch(), false);
                return true;
            }

        } else if (type == MemoryType.EXP_UPDATE) {

            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerUUID);

            int totalExperiencePoints = (int) content[3];
            int level = (int) content[4];
            if (region.contains(pos) && region.dimension.equals(dimension.getValue().toString()) && player != null && region.contains(player.getEntityPos()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                player.setExperienceLevel(level);
                player.setExperiencePoints(totalExperiencePoints);
                return true;
            }

        } else if (type == MemoryType.OPEN_SCREEN) {

            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerUUID);

            if (region.contains(pos) && region.dimension.equals(dimension.getValue().toString()) && player != null && region.contains(player.getEntityPos()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {
                player.closeHandledScreen();
                ServerPlayNetworking.send(player, new PlayerCloseScreenS2CPacket(PacketByteBufs.create()));
                return true;
            }
        } else if (type == MemoryType.BLOCK_ENTITY_INVENTORY_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            BlockPos pos = (BlockPos) content[1];
            int slot = (int) content[2];
            ItemStack prevStack = (ItemStack) content[3];

            BlockEntity blockEntity = server.getWorld(dimension).getBlockEntity(pos);

            if (region.contains(new Vec3d(pos.getX(), pos.getY(), pos.getZ())) && region.dimension.equals(dimension.getValue().toString()) && blockEntity instanceof Inventory) {
                ((Inventory) blockEntity).setStack(slot, prevStack);
                ((Inventory) blockEntity).markDirty();
                return true;
            }


        }
//        else if (type == MemoryType.SCREEN_PROPERTY_UPDATE) {
//            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
//            Vec3d pos = (Vec3d) content[1];
//            UUID playerUUID = (UUID) content[2];
//            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerUUID);
//            int id = (int) content[3];
//            int value = (int) content[4];
//            String screenHandlerClass = (String) content[5];
//
//
//            if (region.contains(pos) && region.dimension.equals(dimension.getValue().toString()) && player != null && region.contains(player.getPos())) {
//
//
//                if (screenHandlerClass.equals(player.currentScreenHandler.getClass().getName())) {
//
//                    player.currentScreenHandler.setProperty(id, value);
//                    player.currentScreenHandler.syncState();
//
//                }
//            }
//
//        }

        else if (type == MemoryType.ENTITY_INVENTORY_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID entityUUID = (UUID) content[2];
            int slot = (int) content[3];
            ItemStack prevStack = (ItemStack) content[4];
            Entity entity = server.getWorld(dimension).getEntity(entityUUID);
            if (entity != null && region.contains(pos) && region.contains(entity.getEntityPos()) && !TemporalDisjunctionUnit.isEntityImmune(entity) && region.dimension.equals(dimension.getValue().toString())) {
                if (entity instanceof Inventory) {
                    ((Inventory) entity).setStack(slot, prevStack);
                    ((Inventory) entity).markDirty();
                } else if (entity instanceof AbstractHorseEntity) {
                    Inventory inventory = ((AbstractHorseEntity) entity).items;
                    inventory.setStack(slot, prevStack);
                    inventory.markDirty();
                } else if (entity instanceof InventoryOwner) {
                    Inventory inventory = ((InventoryOwner) entity).getInventory();
                    inventory.setStack(slot, prevStack);
                    inventory.markDirty();
                }
                return true;
            }

        } else if (type == MemoryType.ENDER_CHEST_INVENTORY_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerUUID);
            int slot = (int) content[3];
            ItemStack prevStack = (ItemStack) content[4];

            if (region.contains(pos) && region.dimension.equals(dimension.getValue().toString()) && player != null
                    && region.contains(player.getEntityPos()) && !TemporalDisjunctionUnit.isPlayerImmune(player)) {
                player.getEnderChestInventory().setStack(slot, prevStack);
                player.currentScreenHandler.syncState();
                return true;
            }

        } else if (type == MemoryType.PLAYER_INVENTORY_UPDATE) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerUUID);
            Inventory inventory = (Inventory) content[3];
            int slot = (int) content[4];
            ItemStack prevStack = (ItemStack) content[5];

            if (region.contains(pos) && region.dimension.equals(dimension.getValue().toString()) && player != null
                    && region.contains(player.getEntityPos()) && !TemporalDisjunctionUnit.isPlayerImmune(player)) {

                if (inventory instanceof PlayerInventory && inventory.hashCode() != player.getInventory().hashCode()) {
                    inventory = player.getInventory();
                }

                inventory.setStack(slot, prevStack);

//                player.sendMessage(Text.literal("set inventory slot: " + slot + ", stack:" + prevStack.getItem().getName().getString() +
//                        "inv = " + inventory.getClass().getName()));

                inventory.markDirty();

                player.currentScreenHandler.syncState();

//                if(lastScreenHandler.getClass().getName().equals(player.currentScreenHandler.getClass().getName()))
//                ((IServerPlayerEntity)player).getScreenHandlerSyncHandler().updateSlot(player.currentScreenHandler,slot,prevStack); //issue here?

                //update items player
//                player.getInventory().updateItems();
                return true;

            }

        } else if (type == MemoryType.CLOSE_SCREEN) {
            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerUUID);
            String type = (String) content[3];


            if (region.contains(pos) && region.dimension.equals(dimension.getValue().toString()) && player != null && region.contains(player.getEntityPos()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {


                if (type.equals("handled")) {

                    BlockPos blockPos = (BlockPos) content[4];
                    BlockEntity blockEntity = player.getEntityWorld().getBlockEntity(blockPos);
                    if (blockEntity instanceof NamedScreenHandlerFactory) {
                        player.openHandledScreen((NamedScreenHandlerFactory) blockEntity);
                    }


                } else if (type.equals("entity")) {

                    Entity entity = server.getWorld(dimension).getEntity((UUID) content[4]);

                    if (entity instanceof NamedScreenHandlerFactory) {
                        player.openHandledScreen((NamedScreenHandlerFactory) entity);
                    }

                } else if (type.equals("sign")) {

                    BlockEntity blockEntity = server.getWorld(dimension).getBlockEntity((BlockPos) content[4]);

                    if (blockEntity instanceof SignBlockEntity) {
                        player.openEditSignScreen((SignBlockEntity) blockEntity, true);
                    }

                } else if (type.equals("horse")) {
                    UUID horseUUID = (UUID) content[4];
                    Entity horse = server.getWorld(dimension).getEntity(horseUUID);
                    if (horse instanceof AbstractHorseEntity) {
                        player.openHorseInventory((AbstractHorseEntity) horse, ((IHorseBaseEntity) horse).getItems());
                    }

                } else if (type.equals("villager")) {
                    UUID villagerUUID = (UUID) content[4];
                    Entity villager = server.getWorld(dimension).getEntity(villagerUUID);
                    if (villager instanceof VillagerEntity) {
                        ((IVillagerEntity) villager).invokeBeginTradeWith(player);
                    }
                } else if (type.equals("enderchest")) {

                    player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, inventory, playerx) -> GenericContainerScreenHandler.createGeneric9x3(syncId, inventory, player.getEnderChestInventory()), IEnderChestBlock.getCONTAINER_NAME()));

                } else if (type.equals("client")) {

                    String screen = (String) content[4];

                    PacketByteBuf packet = PacketByteBufs.create();
                    packet.writeString(screen);
                    if (screen.equals("minecartcommandblock_screen")) {
                        packet.writeUuid((UUID) content[5]);
                    } else if (screen.equals("structureblock_screen")) {
                        packet.writeBlockPos((BlockPos) content[5]);
                    }
                    ServerPlayNetworking.send(player, new PlayerOpenClientScreenS2CPacket(packet));

                }
                return true;
            }

        } else if (type == MemoryType.BLOCK_ENTITY_UPDATE) {

            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            BlockPos pos = (BlockPos) content[1];

            Vec3d vector = new Vec3d(pos.getX(), pos.getY(), pos.getZ());


            if (region.contains(vector) && region.dimension.equals(dimension.getValue().toString())) {


                BlockEntity blockEntity = server.getWorld(dimension).getBlockEntity(pos);

                if (blockEntity != null) {
                    NbtCompound nbt = (NbtCompound) content[2];
                    ErrorReporter.Logging logging = new ErrorReporter.Logging(blockEntity.getReporterContext(), LogUtils.getLogger());
                    blockEntity.read(NbtReadView.create(logging, blockEntity.getWorld().getRegistryManager(), nbt));
                    blockEntity.markDirty();
                    blockEntity.getWorld().updateListeners(blockEntity.getPos(), blockEntity.getCachedState(), blockEntity.getCachedState(), 3);
                }
                return true;

            }
        } else if (type == MemoryType.CREATIVE_INVENTORY_SELECT_TAB) {

            RegistryKey<World> dimension = (RegistryKey<World>) content[0];
            Vec3d pos = (Vec3d) content[1];
            UUID playerUUID = (UUID) content[2];
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerUUID);

            NbtCompound tab = (NbtCompound) content[3];


            if (region.contains(pos) && region.dimension.equals(dimension.getValue().toString()) && player != null && region.contains(player.getEntityPos()) && !TemporalDisjunctionUnit.isEntityImmune(player)) {

                PacketByteBuf packet = PacketByteBufs.create();

                packet.writeNbt(tab);

                ServerPlayNetworking.send(player, new CreativeInventorySelectTabS2CPacket(packet));
                return true;

            }

        }

        return false;
    }
}
