package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.client.IMinecraftClient;
import it.unimi.dsi.fastutil.floats.FloatUnaryOperator;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class TemporalDisjunctionUnitClient {


    public static Map<String, ConcurrentHashMap<String, DisjunctionField>> dimensionRegionsClientMap = new ConcurrentHashMap<>();

    public static DisjunctionFieldIndex clientIndex = new DisjunctionFieldIndex();
    private static long interval2;


    public static boolean isItemImmuneToRewindEffects(ItemStack stack) {
        return EnchantmentUtils.hasEnchantment(stack, ModEnchantmentEffects.TEMPORAL_INSULATION) ||
                stack.is(ModItems.MTDU) ||
                stack.is(ModItems.TEMPORAL_INSULATOR_HELMET) ||
                stack.is(ModItems.TEMPORAL_INSULATOR_CHESTPLATE) ||
                stack.is(ModItems.TEMPORAL_INSULATOR_LEGGINGS) ||
                stack.is(ModItems.TEMPORAL_INSULATOR_BOOTS);
    }


    @Environment(EnvType.CLIENT)
    public static void clearClient() {

        for (String dimension : dimensionRegionsClientMap.keySet()) {
            for (DisjunctionField region : dimensionRegionsClientMap.get(dimension).values()) {
                onRegionUpdatedClient(
                        region, true, null, false
                );
                //TemporalDisjunctionMod.LOGGER.info("[Client] Quantum Region Deleted ! Lower bounds: " + region.getLowerBounds() + ", Upper bounds: " + region.getUpperBounds() + ", Dimension: " + dimension);
            }
        }


        dimensionRegionsClientMap.clear();
        clientIndex.clear();

    }


    @Environment(EnvType.CLIENT)
    public static void updateRegionClientQuick(Vec3 lowerBounds, Vec3 upperBounds, String id) {
        for (String dimension : dimensionRegionsClientMap.keySet()) {
            DisjunctionField region = dimensionRegionsClientMap.get(dimension).get(id);
            if (region != null) {
                AABB prevAABB = region.box;
                region.setLowerBounds(lowerBounds);
                region.setUpperBounds(upperBounds);
                onRegionUpdatedClient(region, false, prevAABB, true);
                return;
            }
        }
    }

    private static void updateDimension(DisjunctionField field, String dimension) {
        dimensionRegionsClientMap.get(field.dimension).remove(field.id);
        dimensionRegionsClientMap.putIfAbsent(dimension, new ConcurrentHashMap<>());
        dimensionRegionsClientMap.get(dimension).put(field.id, field);
        field.dimension = dimension;
    }

    @Environment(EnvType.CLIENT)
    public static void updateRegionClient(Vec3 lowerBounds, Vec3 upperBounds, float timeMultiplier, String id, boolean showBoundingBox, String newDimension) {
        for (String dimension : dimensionRegionsClientMap.keySet()) {
            DisjunctionField region = dimensionRegionsClientMap.get(dimension).get(id);
            if (region != null) {
                AABB prevAABB = region.box;

                boolean boundsChanged = !region.getLowerBounds().equals(lowerBounds) || !region.getUpperBounds().equals(upperBounds);
                boolean multiplierChanged = !Mth.equal(region.getTimeMultiplier(), Math.abs(timeMultiplier));
                region.setLowerBounds(lowerBounds);
                region.setUpperBounds(upperBounds);
                region.setTimeMultiplier(Math.abs(timeMultiplier));
                region.isRewind = timeMultiplier < 0;
                if(!region.dimension.equals(newDimension)) {
                    updateDimension(region, newDimension);
                }

                if (((DisjunctionFieldClient) region).renderTickCounter == null || multiplierChanged) {
                    ((DisjunctionFieldClient) region).renderTickCounter = new DeltaTracker.Timer(20.0f * Math.abs(timeMultiplier), Util.getMillis(), FloatUnaryOperator.identity());
                }

                region.shouldShowBoundingBox = showBoundingBox;

                onRegionUpdatedClient(region, false, boundsChanged ? prevAABB : null, true);
                return;
            }

        }
    }




    @Environment(EnvType.CLIENT)
    public static DisjunctionFieldClient queryRegionClient(String id) {
        for (String dimension : dimensionRegionsClientMap.keySet()) {
            DisjunctionField region = dimensionRegionsClientMap.get(dimension).get(id);
            if (region != null) {
                return (DisjunctionFieldClient) region;
            }
        }
        return null;
    }

    @Environment(EnvType.CLIENT)
    public static void updateRegionClockClient(String id, String dimension, long time, long timeOfDay) {
        DisjunctionField region = dimensionRegionsClientMap
                .getOrDefault(dimension, new ConcurrentHashMap<>())
                .get(id);
        if (region == null) {
            return;
        }

        region.time = time;
        region.timeOfDay = timeOfDay;
        ((DisjunctionFieldClient) region).syncedTimeOfDay = timeOfDay;
        ((DisjunctionFieldClient) region).clockSyncMillis = Util.getMillis();
        ClientRewindSoundManager.onRegionClockUpdated(region);
    }

    @Environment(EnvType.CLIENT)
    public static void deEncapsulateRegionClient(String id) {


        for (String dimension : dimensionRegionsClientMap.keySet()) {

            DisjunctionField region = dimensionRegionsClientMap.get(dimension).get(id);
            if (region != null) {
                dimensionRegionsClientMap.get(dimension).remove(region.id);
                onRegionUpdatedClient(region, true, null, true);
                //TemporalDisjunctionMod.LOGGER.info("[Client] Quantum Region Deleted ! Lower bounds: " + region.getLowerBounds() + ", Upper bounds: " + region.getUpperBounds() + ", Dimension: " + dimension);
                return;
            }

        }

    }


    @Environment(EnvType.CLIENT)
    private static void onRegionUpdatedClient(DisjunctionField region, boolean wasRemoved, @Nullable AABB prevAABB, boolean shouldUpdateIndex) {
        if(shouldUpdateIndex) {
            if(!wasRemoved) {
                if(prevAABB == null) {
                    clientIndex.insert(region);
                }
                else {
                    clientIndex.update(region);
                }
            }
            else {

                clientIndex.remove(region);

            }
        }
        TemporalDisjunctionModClient.adjustSoundsIn(wasRemoved ? new DisjunctionField(region.getLowerBounds(), region.getUpperBounds(), 1.0f, region.dimension, region.isClient) : region);

    }


    @Environment(EnvType.CLIENT)
    public static void encapsulateRegionClient(Vec3 lowerBounds, Vec3 upperBounds, float timeMultiplier, String dimension, String regionID, boolean isRewind, boolean showBoundingBox) {


        DisjunctionFieldClient region = new DisjunctionFieldClient(lowerBounds, upperBounds, Math.abs(timeMultiplier), dimension, true);

        if (timeMultiplier < 0)
            region.isRewind = true;

        region.id = regionID;

        dimensionRegionsClientMap.putIfAbsent(dimension, new ConcurrentHashMap<>());


        region.renderTickCounter = new DeltaTracker.Timer(20.0f * Math.abs(timeMultiplier), Util.getMillis(), FloatUnaryOperator.identity());

        region.isRewind = isRewind;

        region.shouldShowBoundingBox = showBoundingBox;

        dimensionRegionsClientMap.get(dimension).put(region.id, region);
        onRegionUpdatedClient(region, false, null, true);

        //TemporalDisjunctionMod.LOGGER.info("[Client] Quantum Region Added! Lower bounds: " + lowerBounds + ", Upper bounds: " + upperBounds + ", Dimension: " + dimension + ", Is Rewind?: " + isRewind);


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
        return candidates.get(0);


    }



    @Environment(EnvType.CLIENT)
    public static DisjunctionField getDisjunctionFieldOfClientIgnoreY(Vec3 position) {


        if (Minecraft.getInstance().level == null)
            return null;


        String dimension = Minecraft.getInstance().level.dimension().identifier().toString();

        List<DisjunctionField> candidates = clientIndex.queryIgnoreY(position, dimension);

        if (candidates.isEmpty())
            return null;
        else
            return filterRegion(candidates);
    }


    @Environment(EnvType.CLIENT)
    public static DisjunctionField getDisjunctionFieldOfClient(Vec3 position) {


        if (Minecraft.getInstance().level == null)
            return null;

        String dimension = Minecraft.getInstance().level.dimension().identifier().toString();

        List<DisjunctionField> candidates = clientIndex.query(position, dimension);
        if (candidates.isEmpty())
            return null;
        else
            return filterRegion(candidates);
    }



    static final double THRESHOLD = .0001;

    @Environment(EnvType.CLIENT)
    public static @Nullable Long getRegionClockTimeForRender(Holder<WorldClock> clock) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return null;
        }

        boolean isDefaultClock = client.level.dimensionType()
                .defaultClock()
                .filter(defaultClock -> defaultClock.is(clock))
                .isPresent();
        if (!isDefaultClock) {
            return null;
        }

        Vec3 position = client.gameRenderer.getMainCamera().position();
        DisjunctionField region = getDisjunctionFieldOfClient(position);
        if (region == null) {
            return null;
        }

        DisjunctionFieldClient clientRegion = (DisjunctionFieldClient) region;
        long syncMillis = clientRegion.clockSyncMillis;
        if (syncMillis == 0L) {
            return region.timeOfDay;
        }

        double elapsedTicks = (Util.getMillis() - syncMillis) / 50.0D;
        long deltaTicks = (long) Math.floor(elapsedTicks * region.getRawTimeMultiplier());
        return clientRegion.syncedTimeOfDay + deltaTicks;
    }

    @Environment(EnvType.CLIENT)
    public static DeltaTracker getRenderTickCounterOf(Vec3 position) {


        if (Minecraft.getInstance().level == null)
            return null;

        String dimension = Minecraft.getInstance().level.dimension().identifier().toString();

        List<DisjunctionField> candidates = clientIndex.query(position, dimension);


        if (candidates.isEmpty())
            return null;
        else {
            DisjunctionField region = filterRegion(candidates);
            if (region != null)
                return Math.abs(region.getTimeMultiplier() - 1.0f) < THRESHOLD ? ((IMinecraftClient) Minecraft.getInstance()).getRenderTickCounter() : ((DisjunctionFieldClient) region).renderTickCounter;
            else
                return null;
        }

    }


    @Environment(EnvType.CLIENT)
    public static void tickRenderTickerCounters(boolean paused) {


        for (ConcurrentHashMap<String, DisjunctionField> stringDisjunctionFieldConcurrentHashMap : dimensionRegionsClientMap.values()) {

            for (DisjunctionField region : stringDisjunctionFieldConcurrentHashMap.values()) {

                if (((DisjunctionFieldClient) region).renderTickCounter != null) {

                    ((DisjunctionFieldClient) region).renderTickCounter.updatePauseState(paused);
                    ((DisjunctionFieldClient) region).renderTickCounter.updateFrozenState(false);
                }


            }

        }


    }


    @Environment(EnvType.CLIENT)
    public static void updateRenderTickerCounters(long snapshot) {


        for (ConcurrentHashMap<String, DisjunctionField> stringDisjunctionFieldConcurrentHashMap : dimensionRegionsClientMap.values()) {


            for (DisjunctionField region : stringDisjunctionFieldConcurrentHashMap.values()) {

                if (((DisjunctionFieldClient) region).renderTickCounter != null) {
                    region.renderCalls = ((DisjunctionFieldClient) region).renderTickCounter.advanceGameTime(snapshot);
                    if(Util.getMillis() - interval2 > 50) {
//                        System.out.println("renderCalls(updating) = " + region.renderCalls + " : " + region.id + " " + System.identityHashCode(region));
                        interval2 = Util.getMillis();
                    }
                }


            }

        }


    }

    @Environment(EnvType.CLIENT)
    public static int getMaxRenderCalls() {
        int maxRenderCalls = 0;
        for (ConcurrentHashMap<String, DisjunctionField> regions : dimensionRegionsClientMap.values()) {
            for (DisjunctionField region : regions.values()) {
                maxRenderCalls = Math.max(maxRenderCalls, region.renderCalls);
            }
        }
        return Math.min(maxRenderCalls, 20);
    }

    @Environment(EnvType.CLIENT)
    public static float getTimeMultiplierClientOf(Vec3 position) {

        if (Minecraft.getInstance().level == null)
            return TemporalDisjunctionMod.DEFAULT_TIME_MULTIPLIER;


        String dimension = Minecraft.getInstance().level.dimension().identifier().toString();

        List<DisjunctionField> candidates = clientIndex.query(position, dimension);

        if (candidates.isEmpty())
            return TemporalDisjunctionMod.DEFAULT_TIME_MULTIPLIER;
        else
            return filterRegion(candidates).getTimeMultiplier();


    }

    @Environment(EnvType.CLIENT)
    public static int getRenderCallsOf(Vec3 position) {

        if (Minecraft.getInstance().level == null)
            return TemporalDisjunctionMod.i;


        String dimension = Minecraft.getInstance().level.dimension().identifier().toString();

        List<DisjunctionField> candidates = clientIndex.query(position, dimension);

        if (candidates.isEmpty())
            return TemporalDisjunctionMod.i;
        else {
            DisjunctionField region = filterRegion(candidates);
            if (region != null) {

                if(Util.getMillis() - interval > 50) {
//                    System.out.println("renderCalls = " + region.renderCalls + " : " + region.id + " " + System.identityHashCode(region));
                    interval = Util.getMillis();
                }

                return Math.abs(region.getTimeMultiplier() - 1.0f) < THRESHOLD ? TemporalDisjunctionMod.i : region.renderCalls;
            }
            else
                return TemporalDisjunctionMod.i;
        }
    }

    private static long interval = 0;
    @Environment(EnvType.CLIENT)
    public static boolean shouldTickClient(int k, Vec3 position) {


        int renderCalls = getRenderCallsOf(position);





        return k < Math.min(renderCalls, 20);


    }

    @Environment(EnvType.CLIENT)
    public static boolean shouldTickClient(int k, BlockPos position) {

        Vec3 pos = Vec3.atLowerCornerOf(position);

        return shouldTickClient(k, pos);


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
