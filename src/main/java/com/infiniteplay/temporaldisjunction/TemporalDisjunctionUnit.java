package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.packets.*;
import it.unimi.dsi.fastutil.floats.FloatUnaryOperator;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class TemporalDisjunctionUnit {


    public static Map<String, ConcurrentHashMap<String, DisjunctionField>> dimensionRegionsServerMap = new ConcurrentHashMap<>();

    public static DisjunctionFieldIndex serverIndex = new DisjunctionFieldIndex();






    public static void deserializeRegions(NbtCompound nbt) {


        if (nbt == null) {
            //TemporalDisjunctionMod.LOGGER.info("nbt == null!");
            return;
        }

        for (String id : nbt.getKeys()) {


            NbtCompound subNbt = nbt.getCompound(id).get();


            Vec3d lowerBounds = new Vec3d(subNbt.getDouble("lowerX").get(), subNbt.getDouble("lowerY").get(), subNbt.getDouble("lowerZ").get());

            Vec3d upperBounds = new Vec3d(subNbt.getDouble("upperX").get(), subNbt.getDouble("upperY").get(), subNbt.getDouble("upperZ").get());


            float timeMultiplier = subNbt.getFloat("timeMultiplier").get();

            String dimension = subNbt.getString("dimension").get();
            boolean isRewind = subNbt.getBoolean("isRewind").get();

            DisjunctionField region = new DisjunctionField(lowerBounds, upperBounds, isRewind ? -timeMultiplier : timeMultiplier, dimension, false);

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
            region.isRewind = isRewind;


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

    public static boolean setRegionBounds(String regionID, Vec3d lowerBounds, Vec3d upperBounds, String newDimension) {

        DisjunctionField region = queryRegionServer(regionID);

        if (region != null)
            updateRegionServer(lowerBounds, upperBounds, region.isRewind ? -region.getTimeMultiplier() : region.getTimeMultiplier(), regionID, region.shouldShowBoundingBox, newDimension);

        return region != null;
    }

    public static boolean setRegionCenterPosition(String regionID, Vec3d center, String newDimension) {
        DisjunctionField region = queryRegionServer(regionID);

        if (region != null) {
            Vec3d offset = new Vec3d(Math.abs(MathHelper.lerp(0.5f, region.box.minX, region.box.maxX) - region.box.minX), Math.abs(MathHelper.lerp(0.5f, region.box.minY, region.box.maxY) - region.box.minY), Math.abs(MathHelper.lerp(0.5f, region.box.minZ, region.box.maxZ) - region.box.minZ));
            updateRegionServer(center.subtract(offset), center.add(offset), region.isRewind ? -region.getTimeMultiplier() : region.getTimeMultiplier(), regionID, region.shouldShowBoundingBox, newDimension);
        }

        return region != null;
    }


    public static NbtCompound serializeRegions() {

        NbtCompound nbt = new NbtCompound();


        for (ConcurrentHashMap<String, DisjunctionField> stringDisjunctionFieldMap : dimensionRegionsServerMap.values()) {

            for (DisjunctionField region : stringDisjunctionFieldMap.values()) {
                NbtCompound subNbt = new NbtCompound();

                Vec3d lowerBounds = region.getLowerBounds();
                Vec3d upperBounds = region.getUpperBounds();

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

                subNbt.putBoolean("isRewind", region.isRewind);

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

    public static void clearAllRegionsFor(ServerPlayerEntity player) {
        ServerPlayNetworking.send(player, new RegionClearS2CPacket(PacketByteBufs.create()));
    }

    public static boolean isItemImmuneToRewindEffects(ItemStack stack) {
        return EnchantmentUtils.hasEnchantment(stack, ModEnchantmentEffects.TEMPORAL_INSULATION) ||
                stack.isOf(ModItems.MTDU) ||
                stack.isOf(ModItems.TEMPORAL_INSULATOR_HELMET) ||
                stack.isOf(ModItems.TEMPORAL_INSULATOR_CHESTPLATE) ||
                stack.isOf(ModItems.TEMPORAL_INSULATOR_LEGGINGS) ||
                stack.isOf(ModItems.TEMPORAL_INSULATOR_BOOTS);
    }


    public static int clearServer() {

        int cnt = 0;

        for (String dimension : dimensionRegionsServerMap.keySet()) {
            for (DisjunctionField region : dimensionRegionsServerMap.get(dimension).values()) {
                cnt++;
                onRegionUpdatedServer(region, true, null, false);
            }
        }
        dimensionRegionsServerMap.clear();
        serverIndex.clear();

        if (TemporalDisjunctionMod.instance.serverInstance != null) {
            MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
            for (ServerPlayerEntity player : PlayerLookup.all(server)) {
                ServerPlayNetworking.send(player, new RegionClearS2CPacket(PacketByteBufs.create()));
            }
        }

        return cnt;

    }



    public static void syncFieldsData(ServerPlayerEntity player) {

        for (ConcurrentHashMap<String, DisjunctionField> stringDisjunctionFieldConcurrentHashMap : dimensionRegionsServerMap.values()) {

            for (DisjunctionField region : stringDisjunctionFieldConcurrentHashMap.values()) {
                Vec3d lowerBounds = region.getLowerBounds();
                Vec3d upperBounds = region.getUpperBounds();

                float timeMultiplier = region.getTimeMultiplier();

                String dimension = region.dimension;

                PacketByteBuf packet = PacketByteBufs.create();

                packet.writeString(region.id);

                packet.writeDouble(lowerBounds.x);
                packet.writeDouble(lowerBounds.y);
                packet.writeDouble(lowerBounds.z);

                packet.writeDouble(upperBounds.x);
                packet.writeDouble(upperBounds.y);
                packet.writeDouble(upperBounds.z);

                packet.writeFloat(timeMultiplier);


                packet.writeString(dimension);

                packet.writeBoolean(region.isRewind);

                packet.writeBoolean(region.shouldShowBoundingBox);


                ServerPlayNetworking.send(player, new RegionEnqueueS2CPacket(packet));


            }
        }

        PacketByteBuf packet = PacketByteBufs.create();
        packet.writeFloat((float) 50_000_000L / TemporalDisjunctionMod.MAX_NANOSECONDS_PER_TICK);
        ServerPlayNetworking.send(player, new GlobalTimeConfigS2CPacket(packet));

    }




    public static void updateRegionServer(Vec3d lowerBounds, Vec3d upperBounds, float timeMultiplier, String id, boolean showBoundingBox, String newDimension) {

        for (String dimension : dimensionRegionsServerMap.keySet()) {
            DisjunctionField region = dimensionRegionsServerMap.get(dimension).get(id);
            if (region != null) {
                Box prevBox = region.box;
                boolean boundsChanged = !region.getLowerBounds().equals(lowerBounds) || !region.getUpperBounds().equals(upperBounds);
                region.setLowerBounds(lowerBounds);
                region.setUpperBounds(upperBounds);
                region.setTimeMultiplier(Math.abs(timeMultiplier));
                region.isRewind = timeMultiplier < 0;
                if(!region.dimension.equals(newDimension)) {
                    updateDimension(region, newDimension);
                }

                PacketByteBuf packet = PacketByteBufs.create();

                packet.writeString(region.id);

                packet.writeDouble(lowerBounds.x);
                packet.writeDouble(lowerBounds.y);
                packet.writeDouble(lowerBounds.z);

                packet.writeDouble(upperBounds.x);
                packet.writeDouble(upperBounds.y);
                packet.writeDouble(upperBounds.z);
                packet.writeFloat(timeMultiplier);
                packet.writeBoolean(showBoundingBox);
                packet.writeString(newDimension);

                onRegionUpdatedServer(region, false, boundsChanged ? prevBox : null, true);

                if (TemporalDisjunctionMod.instance.serverInstance != null) {
                    MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
                    for (ServerPlayerEntity player : PlayerLookup.all(server)) {
                        ServerPlayNetworking.send(player, new RegionUpdateS2CPacket(packet));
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
            PacketByteBuf packet = PacketByteBufs.create();
            packet.writeFloat(magnitude);
            for (ServerPlayerEntity player : PlayerLookup.all(server)) {
                ServerPlayNetworking.send(player, new GlobalTimeConfigS2CPacket(packet));
            }
            Config.setMaxTimeMultiplierMagnitude(magnitude);
            return true;
        }
        return false;
    }


    private static DisjunctionField encapsulateRegionServer(DisjunctionField field) {



        dimensionRegionsServerMap.putIfAbsent(field.dimension, new ConcurrentHashMap<>());

        dimensionRegionsServerMap.get(field.dimension).put(field.id, field);


        //TemporalDisjunctionMod.LOGGER.info("[Server] Quantum Region Added! Lower bounds: " + lowerBounds + ", Upper bounds: " + upperBounds + ", Dimension: " + dimension);

        Vec3d lowerBounds = field.getLowerBounds();
        Vec3d upperBounds = field.getUpperBounds();
        float timeMultiplier = field.getTimeMultiplier();
        String dimension = field.dimension;

        //here on
        PacketByteBuf packet = PacketByteBufs.create();

        packet.writeString(field.id);

        packet.writeDouble(lowerBounds.x);
        packet.writeDouble(lowerBounds.y);
        packet.writeDouble(lowerBounds.z);

        packet.writeDouble(upperBounds.x);
        packet.writeDouble(upperBounds.y);
        packet.writeDouble(upperBounds.z);

        packet.writeFloat(timeMultiplier);

        packet.writeString(dimension);

        packet.writeBoolean(field.isRewind);
        packet.writeBoolean(field.shouldShowBoundingBox);

        onRegionUpdatedServer(field, false, null, true);

        if (TemporalDisjunctionMod.instance.serverInstance != null) {
            MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
            for (ServerPlayerEntity player : PlayerLookup.all(server)) {
                ServerPlayNetworking.send(player, new RegionEnqueueS2CPacket(packet));
            }
        }

        return field;
    }

    public static DisjunctionField encapsulateRegionServer(Vec3d lowerBounds, Vec3d upperBounds, float timeMultiplier, String dimension, String id) {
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

    public static DisjunctionField encapsulateRegionServer(Vec3d lowerBounds, Vec3d upperBounds, float timeMultiplier, String dimension) {

        DisjunctionField region = new DisjunctionField(lowerBounds, upperBounds, Math.abs(timeMultiplier), dimension, false);

        if (timeMultiplier < 0) {
            region.isRewind = true;
        }

        region.id = UUID.randomUUID().toString();
        return encapsulateRegionServer(region);

    }

    public static DisjunctionField encapsulateRegionServer(Vec3d lowerBounds, Vec3d upperBounds, float timeMultiplier, String dimension, boolean showBoundingBox) {

        DisjunctionField region = new DisjunctionField(lowerBounds, upperBounds, Math.abs(timeMultiplier), dimension, false);

        if (timeMultiplier < 0) {
            region.isRewind = true;
        }

        region.shouldShowBoundingBox = showBoundingBox;

        region.id = UUID.randomUUID().toString();
        return encapsulateRegionServer(region);

    }

    public static DisjunctionField encapsulateRegionServer(Vec3d lowerBounds, Vec3d upperBounds, float timeMultiplier, String dimension, String id, boolean showBoundingBox) {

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
                PacketByteBuf packet = PacketByteBufs.create();

                packet.writeString(region.id);
                dimensionRegionsServerMap.get(dimension).remove(region.id);
                onRegionUpdatedServer(region, true, null, true);


                if (TemporalDisjunctionMod.instance.serverInstance != null) {
                    MinecraftServer server = TemporalDisjunctionMod.instance.serverInstance;
                    for (ServerPlayerEntity player : PlayerLookup.all(server)) {
                        ServerPlayNetworking.send(player, new RegionDequeueS2CPacket(packet));
                    }
                }

                return region;
            }

        }

        return null;
    }




    private static void onRegionUpdatedServer(DisjunctionField region, boolean wasRemoved, @Nullable Box prevBox, boolean shouldUpdateIndex) {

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
            ServerWorld world = TemporalDisjunctionMod.instance.serverInstance.getWorld(
                    RegistryKey.of(RegistryKeys.WORLD, Identifier.of(region.dimension))
            );
            if (world != null) {
                region.adjustOrderedTicks(world, wasRemoved ? 1.0f : region.getRawTimeMultiplier());
            }
        }
    }



    public static DisjunctionField filterRegion(List<DisjunctionField> candidates) {

        assert !candidates.isEmpty();

        candidates.sort((o1, o2) -> {
            double o1Volume = o1.box.getLengthX() * o1.box.getLengthY() * o1.box.getLengthZ();
            double o2Volume = o2.box.getLengthX() * o2.box.getLengthY() * o2.box.getLengthZ();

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


    public static boolean shouldTick(Vec3d position, String dimension) {


//
        DisjunctionField region = getDisjunctionFieldOf(position, dimension);

        return shouldTick(region);
    }


    public static boolean shouldTick(BlockPos position, String dimension) {


        DisjunctionField region = getDisjunctionFieldOf(new Vec3d(position.getX(), position.getY(), position.getZ()), dimension);

        return shouldTick(region);
    }

    public static DisjunctionField getDisjunctionFieldOf(Vec3d position, String dimension) {
        List<DisjunctionField> candidates = serverIndex.query(position, dimension);


        if (candidates.isEmpty())
            return null;
        else
            return filterRegion(candidates);
    }


    public static DisjunctionField getDisjunctionFieldOfIgnoreY(Vec3d position, String dimension) {

        List<DisjunctionField> candidates = serverIndex.queryIgnoreY(position, dimension);

        if (candidates.isEmpty())
            return null;
        else
            return filterRegion(candidates);
    }



    public static Long getTimeOfNullable(Vec3d position, ServerWorldAccess world, String dimension) {


        List<DisjunctionField> candidates = serverIndex.query(position, dimension);

        if (candidates.isEmpty())
            return null;
        else
            return filterRegion(candidates).time;

    }



    public static boolean isPlayerImmune(PlayerEntity player) {

        return ((LivingEntityAccessor) player).hasTemporalInsulation() || player.hasStatusEffect(ModStatusEffects.TEMPORAL_INSULATION);

    }

    public static boolean isEntityImmune(Entity entity) {
        if(entity instanceof ItemEntity) {
            return isItemImmuneToRewindEffects(((ItemEntity) entity).getStack());
        }
        if (!(entity instanceof LivingEntity)) {
            return false;
        }

        if (entity instanceof PlayerEntity) {
            return isPlayerImmune((PlayerEntity) entity);
        }
        return ((LivingEntityAccessor) entity).hasTemporalInsulation() || ((LivingEntity) entity).hasStatusEffect(ModStatusEffects.TEMPORAL_INSULATION);
    }


}
