package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.packets.*;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class TemporalDisjunctionUnit {


    public static Map<String, ConcurrentHashMap<String, DisjunctionField>> dimensionRegionsServerMap = new ConcurrentHashMap<>();

    public static DisjunctionFieldIndex serverIndex = new DisjunctionFieldIndex();

    private static FriendlyByteBuf newBuffer() {
        return new FriendlyByteBuf(Unpooled.buffer());
    }




    public static void deserializeRegions(CompoundTag nbt) {
        dimensionRegionsServerMap.clear();
        serverIndex.clear();
        if (nbt == null) {
            //TemporalDisjunctionMod.LOGGER.info("nbt == null!");
            return;
        }

        for (String id : nbt.keySet()) {


            CompoundTag subNbt = nbt.getCompound(id).get();


            Vec3 lowerBounds = new Vec3(subNbt.getDouble("lowerX").get(), subNbt.getDouble("lowerY").get(), subNbt.getDouble("lowerZ").get());

            Vec3 upperBounds = new Vec3(subNbt.getDouble("upperX").get(), subNbt.getDouble("upperY").get(), subNbt.getDouble("upperZ").get());


            float timeMultiplier = subNbt.getFloat("timeMultiplier").get();

            String dimension = subNbt.getString("dimension").get();
            boolean persistedRewind = subNbt.getBoolean("isRewind").get();
            boolean isRewind = false;

            DisjunctionField region = new DisjunctionField(lowerBounds, upperBounds, timeMultiplier, dimension, false);

            region.id = id;

            region.dimension = dimension;

            region.time = subNbt.getLong("regionTime").get();

            //NOTE: when updating these nbts you must be aware of old worlds breaking

            region.shouldShowBoundingBox = subNbt.getBoolean("showBoundingBox").get();

            region.timeOfDay = subNbt.getLong("regionTimeOfDay").get();
            region.clearWeatherTime = subNbt.getInt("clearWeatherTime").get();
            region.rainTime = subNbt.getInt("rainTime").get();
            region.thunderTime = subNbt.getInt("thunderTime").get();
            region.rainGradient = subNbt.getFloat("rainGradient").get();
            region.thunderGradient = subNbt.getFloat("thunderGradient").get();
            region.rainGradientPrev = subNbt.getFloat("rainGradientPrev").get();
            region.thunderGradientPrev = subNbt.getFloat("thunderGradientPrev").get();
            region.isRaining = subNbt.getBoolean("isRaining").get();
            region.isThundering = subNbt.getBoolean("isThundering").get();
            region.isWeatherTimeInitialized = subNbt.getBoolean("isWeatherTimeInitialized").get();
            region.isRewind = false;

            if (persistedRewind) {
                TemporalDisjunctionMod.LOGGER.warn("Recovered region {} in {} from persisted rewind state; loading it as non-rewind to avoid stuck entities after restart/crash.", id, dimension);
            }


            dimensionRegionsServerMap.putIfAbsent(dimension, new ConcurrentHashMap<>());
            dimensionRegionsServerMap.get(dimension).put(region.id, region);
            onRegionUpdatedServer(region, false, null, true);

        }
    }

    private static void updateDimension(DisjunctionField field, String dimension) {
        dimensionRegionsServerMap.get(field.dimension).remove(field.id);
        dimensionRegionsServerMap.putIfAbsent(dimension, new ConcurrentHashMap<>());
        dimensionRegionsServerMap.get(dimension).put(field.id, field);
        field.dimension = dimension;
    }

    public static boolean setTimeMultiplier(String regionID, float timeMultiplier) {

        DisjunctionField region = queryRegionServer(regionID);

        if (region != null)
            updateRegionServer(region.getLowerBounds(), region.getUpperBounds(), timeMultiplier, regionID, region.shouldShowBoundingBox, region.dimension);

        return region != null;
    }

    public static boolean setRegionShowBoundingBox(String regionID, boolean showBoundingBox) {
        DisjunctionField region = queryRegionServer(regionID);
        if (region != null)
            updateRegionServer(region.getLowerBounds(), region.getUpperBounds(), region.isRewind ? -region.getTimeMultiplier() : region.getTimeMultiplier(), regionID, showBoundingBox, region.dimension);
        return region != null;
    }

    public static boolean setRegionBounds(String regionID, Vec3 lowerBounds, Vec3 upperBounds, String newDimension) {

        DisjunctionField region = queryRegionServer(regionID);

        if (region != null)
            updateRegionServer(lowerBounds, upperBounds, region.isRewind ? -region.getTimeMultiplier() : region.getTimeMultiplier(), regionID, region.shouldShowBoundingBox, newDimension);

        return region != null;
    }

    public static boolean setRegionCenterPosition(String regionID, Vec3 center, String newDimension) {
        DisjunctionField region = queryRegionServer(regionID);

        if (region != null) {
            Vec3 offset = new Vec3(Math.abs(Mth.lerp(0.5f, region.box.minX, region.box.maxX) - region.box.minX), Math.abs(Mth.lerp(0.5f, region.box.minY, region.box.maxY) - region.box.minY), Math.abs(Mth.lerp(0.5f, region.box.minZ, region.box.maxZ) - region.box.minZ));
            updateRegionServer(center.subtract(offset), center.add(offset), region.isRewind ? -region.getTimeMultiplier() : region.getTimeMultiplier(), regionID, region.shouldShowBoundingBox, newDimension);
        }

        return region != null;
    }


    public static CompoundTag serializeRegions() {

        CompoundTag nbt = new CompoundTag();


        for (ConcurrentHashMap<String, DisjunctionField> stringDisjunctionFieldMap : dimensionRegionsServerMap.values()) {

            for (DisjunctionField region : stringDisjunctionFieldMap.values()) {
                if (region.deleteOnExit) {
                    continue;
                }

                CompoundTag subNbt = new CompoundTag();

                Vec3 lowerBounds = region.getLowerBounds();
                Vec3 upperBounds = region.getUpperBounds();

                float timeMultiplier = region.getTimeMultiplier();

                String dimension = region.dimension;

                subNbt.putDouble("lowerX", lowerBounds.x);
                subNbt.putDouble("lowerY", lowerBounds.y);
                subNbt.putDouble("lowerZ", lowerBounds.z);

                subNbt.putDouble("upperX", upperBounds.x);
                subNbt.putDouble("upperY", upperBounds.y);
                subNbt.putDouble("upperZ", upperBounds.z);

                subNbt.putFloat("timeMultiplier", timeMultiplier);

                subNbt.putString("dimension", dimension);

                subNbt.putBoolean("isRewind", false);

                subNbt.putLong("regionTime", region.time);
                subNbt.putBoolean("showBoundingBox", region.shouldShowBoundingBox);

                subNbt.putLong("regionTimeOfDay", region.timeOfDay);
                subNbt.putInt("clearWeatherTime", region.clearWeatherTime);
                subNbt.putInt("rainTime", region.rainTime);
                subNbt.putInt("thunderTime", region.thunderTime);
                subNbt.putFloat("rainGradient", region.rainGradient);
                subNbt.putFloat("rainGradientPrev", region.rainGradientPrev);
                subNbt.putFloat("thunderGradient", region.thunderGradient);
                subNbt.putFloat("thunderGradientPrev", region.thunderGradientPrev);
                subNbt.putBoolean("isRaining", region.isRaining);
                subNbt.putBoolean("isThundering", region.isThundering);
                subNbt.putBoolean("isWeatherTimeInitialized", region.isWeatherTimeInitialized);
                nbt.put(region.id, subNbt);

            }
        }

        return nbt;
    }

    public static void clearAllRegionsFor(ServerPlayer player) {
        ServerPlayNetworking.send(player, new RegionClearS2CPacket(newBuffer()));
    }

    public static int clearMTDURegionsFor(Player player) {
        int cleared = 0;

        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (clearMTDURegion(player.getInventory().getItem(slot))) {
                cleared++;
            }
        }

        return cleared;
    }

    public static boolean clearMTDURegion(ItemStack stack) {
        if (!stack.is(ModItems.MTDU)) {
            return false;
        }

        String fieldId = stack.getOrDefault(ModComponents.FIELD_ID, "");
        if (fieldId.isEmpty()) {
            return false;
        }

        boolean removed = deEncapsulateRegionServer(fieldId) != null;
        stack.set(ModComponents.FIELD_ID, "");
        return removed;
    }

    public static ClientboundSetTimePacket createTimeSyncPacketFor(ServerPlayer player, @Nullable ClientboundSetTimePacket original) {
        return original != null ? original : player.level().getServer().clockManager().createFullSyncPacket();
    }

    public static void sendTimeSync(ServerPlayer player) {
        player.connection.send(createTimeSyncPacketFor(player, null));
    }

    public static boolean isItemImmuneToRewindEffects(ItemStack stack) {
        return EnchantmentUtils.hasEnchantment(stack, ModEnchantmentEffects.TEMPORAL_INSULATION) ||
                stack.getItem() == ModItems.MTDU ||
                stack.getItem() == ModItems.TEMPORAL_INSULATOR_HELMET ||
                stack.getItem() == ModItems.TEMPORAL_INSULATOR_CHESTPLATE ||
                stack.getItem() == ModItems.TEMPORAL_INSULATOR_LEGGINGS ||
                stack.getItem() == ModItems.TEMPORAL_INSULATOR_BOOTS;
    }


    public static int clearServer() {

        int cnt = 0;
        List<DisjunctionField> removedRegions = new ArrayList<>();

        for (String dimension : dimensionRegionsServerMap.keySet()) {
            for (DisjunctionField region : dimensionRegionsServerMap.get(dimension).values()) {
                cnt++;
                removedRegions.add(region);
            }
        }
        dimensionRegionsServerMap.clear();
        serverIndex.clear();
        for (DisjunctionField region : removedRegions) {
            onRegionUpdatedServer(region, true, null, false);
        }

        if (TemporalDisjunctionMod.instance.serverInstance != null) {
            MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
            for (ServerPlayer player : PlayerLookup.all(server)) {
                ServerPlayNetworking.send(player, new RegionClearS2CPacket(newBuffer()));
            }
            for (DisjunctionField region : removedRegions) {
                sendTimeSyncToPlayersIn(region);
            }
        }

        return cnt;

    }



    public static void syncFieldsData(ServerPlayer player) {

        for (ConcurrentHashMap<String, DisjunctionField> stringDisjunctionFieldConcurrentHashMap : dimensionRegionsServerMap.values()) {

            for (DisjunctionField region : stringDisjunctionFieldConcurrentHashMap.values()) {
                Vec3 lowerBounds = region.getLowerBounds();
                Vec3 upperBounds = region.getUpperBounds();

                float timeMultiplier = region.getTimeMultiplier();

                String dimension = region.dimension;

                FriendlyByteBuf packet = newBuffer();

                packet.writeUtf(region.id);

                packet.writeDouble(lowerBounds.x);
                packet.writeDouble(lowerBounds.y);
                packet.writeDouble(lowerBounds.z);

                packet.writeDouble(upperBounds.x);
                packet.writeDouble(upperBounds.y);
                packet.writeDouble(upperBounds.z);

                packet.writeFloat(timeMultiplier);


                packet.writeUtf(dimension);

                packet.writeBoolean(region.isRewind);

                packet.writeBoolean(region.shouldShowBoundingBox);


                ServerPlayNetworking.send(player, new RegionEnqueueS2CPacket(packet));


            }
        }

        FriendlyByteBuf packet = newBuffer();
        packet.writeFloat((float) 50_000_000L / TemporalDisjunctionMod.MAX_NANOSECONDS_PER_TICK);
        ServerPlayNetworking.send(player, new GlobalTimeConfigS2CPacket(packet));
        RegionClockManager.sync(player);

    }




    public static void updateRegionServer(Vec3 lowerBounds, Vec3 upperBounds, float timeMultiplier, String id, boolean showBoundingBox, String newDimension) {

        for (String dimension : dimensionRegionsServerMap.keySet()) {
            DisjunctionField region = dimensionRegionsServerMap.get(dimension).get(id);
            if (region != null) {
                AABB prevBox = region.box;
                boolean boundsChanged = !region.getLowerBounds().equals(lowerBounds) || !region.getUpperBounds().equals(upperBounds);
                region.setLowerBounds(lowerBounds);
                region.setUpperBounds(upperBounds);
                region.setTimeMultiplier(Math.abs(timeMultiplier));
                region.isRewind = timeMultiplier < 0;
                if(!region.dimension.equals(newDimension)) {
                    updateDimension(region, newDimension);
                }

                FriendlyByteBuf packet = newBuffer();

                packet.writeUtf(region.id);

                packet.writeDouble(lowerBounds.x);
                packet.writeDouble(lowerBounds.y);
                packet.writeDouble(lowerBounds.z);

                packet.writeDouble(upperBounds.x);
                packet.writeDouble(upperBounds.y);
                packet.writeDouble(upperBounds.z);
                packet.writeFloat(timeMultiplier);
                packet.writeBoolean(showBoundingBox);
                packet.writeUtf(newDimension);

                onRegionUpdatedServer(region, false, boundsChanged ? prevBox : null, true);

                if (TemporalDisjunctionMod.instance.serverInstance != null) {
                    MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
                    for (ServerPlayer player : PlayerLookup.all(server)) {
                        ServerPlayNetworking.send(player, new RegionUpdateS2CPacket(packet));
                    }
                    RegionClockManager.sync(server);
                    sendTimeSyncToPlayersIn(region);
                    if (prevBox != null) {
                        sendTimeSyncToPlayersInPreviousBounds(region.dimension, prevBox);
                    }
                }

                return;
            }


        }
    }

    public static boolean updateMaxTimeMultiplierMagnitude(float magnitude) {
        if (magnitude >= 1.0f && magnitude <= 25.0f && TemporalDisjunctionMod.instance.serverInstance != null) {
            TemporalDisjunctionMod.MAX_NANOSECONDS_PER_TICK = (long) (50_000_000L / magnitude);
            MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
            FriendlyByteBuf packet = newBuffer();
            packet.writeFloat(magnitude);
            for (ServerPlayer player : PlayerLookup.all(server)) {
                ServerPlayNetworking.send(player, new GlobalTimeConfigS2CPacket(packet));
            }
            Config.setMaxTimeMultiplierMagnitude(magnitude);
            return true;
        }
        return false;
    }


    private static DisjunctionField encapsulateRegionServer(DisjunctionField field) {



        initializeRegionTime(field);

        dimensionRegionsServerMap.putIfAbsent(field.dimension, new ConcurrentHashMap<>());

        dimensionRegionsServerMap.get(field.dimension).put(field.id, field);


        //TemporalDisjunctionMod.LOGGER.info("[Server] Quantum Region Added! Lower bounds: " + lowerBounds + ", Upper bounds: " + upperBounds + ", Dimension: " + dimension);

        Vec3 lowerBounds = field.getLowerBounds();
        Vec3 upperBounds = field.getUpperBounds();
        float timeMultiplier = field.getTimeMultiplier();
        String dimension = field.dimension;

        //here on
        FriendlyByteBuf packet = newBuffer();

        packet.writeUtf(field.id);

        packet.writeDouble(lowerBounds.x);
        packet.writeDouble(lowerBounds.y);
        packet.writeDouble(lowerBounds.z);

        packet.writeDouble(upperBounds.x);
        packet.writeDouble(upperBounds.y);
        packet.writeDouble(upperBounds.z);

        packet.writeFloat(timeMultiplier);

        packet.writeUtf(dimension);

        packet.writeBoolean(field.isRewind);
        packet.writeBoolean(field.shouldShowBoundingBox);

        onRegionUpdatedServer(field, false, null, true);

        if (TemporalDisjunctionMod.instance.serverInstance != null) {
            MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
            for (ServerPlayer player : PlayerLookup.all(server)) {
                ServerPlayNetworking.send(player, new RegionEnqueueS2CPacket(packet));
            }
            RegionClockManager.sync(server);
            sendTimeSyncToPlayersIn(field);
        }

        return field;
    }

    private static void initializeRegionTime(DisjunctionField field) {
        if (field.time != 0 || TemporalDisjunctionMod.instance.serverInstance == null) {
            return;
        }

        ServerLevel level = TemporalDisjunctionMod.instance.serverInstance.getLevel(
                ResourceKey.create(Registries.DIMENSION, Identifier.parse(field.dimension))
        );
        if (level == null) {
            return;
        }

        field.time = field.isRewind ? level.getGameTime() + 1L : level.getGameTime();
        field.timeOfDay = level.getOverworldClockTime();
    }

    private static void sendTimeSyncToPlayersIn(DisjunctionField field) {
        if (TemporalDisjunctionMod.instance.serverInstance == null) {
            return;
        }

        ServerLevel level = TemporalDisjunctionMod.instance.serverInstance.getLevel(
                ResourceKey.create(Registries.DIMENSION, Identifier.parse(field.dimension))
        );
        if (level == null) {
            return;
        }

        for (ServerPlayer player : level.players()) {
            if (field.contains(player.position())) {
                sendTimeSync(player);
            }
        }
    }

    private static void sendTimeSyncToPlayersInPreviousBounds(String dimension, AABB bounds) {
        if (TemporalDisjunctionMod.instance.serverInstance == null) {
            return;
        }

        ServerLevel level = TemporalDisjunctionMod.instance.serverInstance.getLevel(
                ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimension))
        );
        if (level == null) {
            return;
        }

        for (ServerPlayer player : level.players()) {
            if (bounds.contains(player.position())) {
                sendTimeSync(player);
            }
        }
    }

    public static DisjunctionField encapsulateRegionServer(Vec3 lowerBounds, Vec3 upperBounds, float timeMultiplier, String dimension, String id) {
        DisjunctionField existingField = queryRegionServer(id);
        if (existingField != null) {
            return null;
        }
        DisjunctionField region = new DisjunctionField(lowerBounds, upperBounds, Math.abs(timeMultiplier), dimension, false);
        region.id = id;
        if (timeMultiplier < 0) {
            region.isRewind = true;
        }
        return encapsulateRegionServer(region);
    }

    public static DisjunctionField encapsulateRegionServer(Vec3 lowerBounds, Vec3 upperBounds, float timeMultiplier, String dimension) {

        DisjunctionField region = new DisjunctionField(lowerBounds, upperBounds, Math.abs(timeMultiplier), dimension, false);

        if (timeMultiplier < 0) {
            region.isRewind = true;
        }

        region.id = UUID.randomUUID().toString();
        return encapsulateRegionServer(region);

    }

    public static DisjunctionField encapsulateRegionServer(Vec3 lowerBounds, Vec3 upperBounds, float timeMultiplier, String dimension, boolean showBoundingBox) {

        DisjunctionField region = new DisjunctionField(lowerBounds, upperBounds, Math.abs(timeMultiplier), dimension, false);

        if (timeMultiplier < 0) {
            region.isRewind = true;
        }

        region.shouldShowBoundingBox = showBoundingBox;

        region.id = UUID.randomUUID().toString();
        return encapsulateRegionServer(region);

    }

    public static DisjunctionField encapsulateRegionServer(Vec3 lowerBounds, Vec3 upperBounds, float timeMultiplier, String dimension, String id, boolean showBoundingBox) {

        DisjunctionField existingField = queryRegionServer(id);
        if (existingField != null) {
            return null;
        }

        DisjunctionField region = new DisjunctionField(lowerBounds, upperBounds, Math.abs(timeMultiplier), dimension, false);

        if (timeMultiplier < 0) {
            region.isRewind = true;
        }
        region.id = id;
        region.shouldShowBoundingBox = showBoundingBox;

        return encapsulateRegionServer(region);

    }


    public static DisjunctionField queryRegionServer(String id) {
        for (String dimension : dimensionRegionsServerMap.keySet()) {
            DisjunctionField region = dimensionRegionsServerMap.get(dimension).get(id);
            if (region != null) {
                return region;
            }
        }

        return null;
    }


    public static DisjunctionField deEncapsulateRegionServer(String id) {


        for (String dimension : dimensionRegionsServerMap.keySet()) {
            DisjunctionField region = dimensionRegionsServerMap.get(dimension).get(id);

            if (region != null) {
                FriendlyByteBuf packet = newBuffer();

                packet.writeUtf(region.id);
                dimensionRegionsServerMap.get(dimension).remove(region.id);
                onRegionUpdatedServer(region, true, null, true);


                if (TemporalDisjunctionMod.instance.serverInstance != null) {
                    MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
                    for (ServerPlayer player : PlayerLookup.all(server)) {
                        ServerPlayNetworking.send(player, new RegionDequeueS2CPacket(packet));
                    }
                    sendTimeSyncToPlayersIn(region);
                }

                return region;
            }

        }

        return null;
    }




    private static void onRegionUpdatedServer(DisjunctionField region, boolean wasRemoved, @Nullable AABB prevBox, boolean shouldUpdateIndex) {

        if (shouldUpdateIndex) {
            if (!wasRemoved) {
                if (prevBox == null) {
                    serverIndex.insert(region);
                } else {
                    serverIndex.update(region);
                }
            } else {
                serverIndex.remove(region);
            }
        }

        if (TemporalDisjunctionMod.instance.serverInstance != null) {
            ServerLevel world = TemporalDisjunctionMod.instance.serverInstance.getLevel(
                    ResourceKey.create(Registries.DIMENSION, Identifier.parse(region.dimension))
            );
            if (world != null) {
                region.adjustOrderedTicks(world, wasRemoved ? 1.0f : region.getRawTimeMultiplier(), !wasRemoved);
            }
        }
    }



    public static DisjunctionField filterRegion(List<DisjunctionField> candidates) {

        assert !candidates.isEmpty();

        candidates.sort((o1, o2) -> {
            double o1Volume = o1.box.getXsize() * o1.box.getYsize() * o1.box.getZsize();
            double o2Volume = o2.box.getXsize() * o2.box.getYsize() * o2.box.getZsize();

            if (o1Volume < o2Volume) {
                return -1;
            } else if (o1Volume > o2Volume) {
                return 1;
            }
            return 0;

        });

        //return region with the narrowest bounds
        return candidates.getFirst();


    }


    public static boolean shouldTick(DisjunctionField region) {
        float time = 1.0f;

        if (region != null) {
            time = region.getTimeMultiplier();

            if (region.isRewind)
                return false;
        }

        return SharedRegionClockManager.getClock(time).shouldRun();
    }


    public static boolean shouldTick(Vec3 position, String dimension) {


//
        DisjunctionField region = getDisjunctionFieldOf(position, dimension);

        return shouldTick(region);
    }


    public static boolean shouldTick(BlockPos position, String dimension) {


        DisjunctionField region = getDisjunctionFieldOf(new Vec3(position.getX(), position.getY(), position.getZ()), dimension);

        return shouldTick(region);
    }

    public static DisjunctionField getDisjunctionFieldOf(Vec3 position, String dimension) {
        List<DisjunctionField> candidates = new ArrayList<>(serverIndex.query(position, dimension).stream()
                .filter(TemporalDisjunctionUnit::isAuthoritativeRegion)
                .toList());


        if (candidates.isEmpty())
            return null;
        else
            return filterRegion(candidates);
    }


    public static DisjunctionField getDisjunctionFieldOfIgnoreY(Vec3 position, String dimension) {

        List<DisjunctionField> candidates = new ArrayList<>(serverIndex.queryIgnoreY(position, dimension).stream()
                .filter(TemporalDisjunctionUnit::isAuthoritativeRegion)
                .toList());

        if (candidates.isEmpty())
            return null;
        else
            return filterRegion(candidates);
    }



    public static Long getTimeOfNullable(Vec3 position, ServerLevelAccessor world, String dimension) {


        List<DisjunctionField> candidates = new ArrayList<>(serverIndex.query(position, dimension).stream()
                .filter(TemporalDisjunctionUnit::isAuthoritativeRegion)
                .toList());

        if (candidates.isEmpty())
            return null;
        else
            return filterRegion(candidates).time;

    }

    private static boolean isAuthoritativeRegion(DisjunctionField region) {
        Map<String, DisjunctionField> regions = dimensionRegionsServerMap.get(region.dimension);
        return regions != null && regions.get(region.id) == region;
    }



    public static boolean isPlayerImmune(Player player) {

        return ((LivingEntityAccessor) player).hasTemporalInsulation() || player.hasEffect(ModStatusEffects.TEMPORAL_INSULATION);

    }

    public static boolean isEntityImmune(Entity entity) {
        if(entity instanceof ItemEntity) {
            return isItemImmuneToRewindEffects(((ItemEntity) entity).getItem());
        }
        if (!(entity instanceof LivingEntity)) {
            return false;
        }

        if (entity instanceof Player) {
            return isPlayerImmune((Player) entity);
        }
        return ((LivingEntityAccessor) entity).hasTemporalInsulation() || ((LivingEntity) entity).hasEffect(ModStatusEffects.TEMPORAL_INSULATION);
    }


}
