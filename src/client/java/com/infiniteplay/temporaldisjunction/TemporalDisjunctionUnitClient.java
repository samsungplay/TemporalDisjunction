package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.client.IMinecraftClient;
import it.unimi.dsi.fastutil.floats.FloatUnaryOperator;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class TemporalDisjunctionUnitClient {


    public static Map<String, ConcurrentHashMap<String, DisjunctionField>> dimensionRegionsClientMap = new ConcurrentHashMap<>();

    public static DisjunctionFieldIndex clientIndex = new DisjunctionFieldIndex();
    private static long interval2;


    public static boolean isItemImmuneToRewindEffects(ItemStack stack) {
        return EnchantmentUtils.hasEnchantment(stack, ModEnchantmentEffects.TEMPORAL_INSULATION) ||
                stack.isOf(ModItems.MTDU) ||
                stack.isOf(ModItems.TEMPORAL_INSULATOR_HELMET) ||
                stack.isOf(ModItems.TEMPORAL_INSULATOR_CHESTPLATE) ||
                stack.isOf(ModItems.TEMPORAL_INSULATOR_LEGGINGS) ||
                stack.isOf(ModItems.TEMPORAL_INSULATOR_BOOTS);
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
    public static void updateRegionClientQuick(Vec3d lowerBounds, Vec3d upperBounds, String id) {
        for (String dimension : dimensionRegionsClientMap.keySet()) {
            DisjunctionField region = dimensionRegionsClientMap.get(dimension).get(id);
            if (region != null) {
                Box prevBox = region.box;
                region.setLowerBounds(lowerBounds);
                region.setUpperBounds(upperBounds);
                onRegionUpdatedClient(region, false, prevBox, true);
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
    public static void updateRegionClient(Vec3d lowerBounds, Vec3d upperBounds, float timeMultiplier, String id, boolean showBoundingBox, String newDimension) {
        for (String dimension : dimensionRegionsClientMap.keySet()) {
            DisjunctionField region = dimensionRegionsClientMap.get(dimension).get(id);
            if (region != null) {
                Box prevBox = region.box;

                boolean boundsChanged = !region.getLowerBounds().equals(lowerBounds) || !region.getUpperBounds().equals(upperBounds);
                boolean multiplierChanged = !MathHelper.approximatelyEquals(region.getTimeMultiplier(), Math.abs(timeMultiplier));
                region.setLowerBounds(lowerBounds);
                region.setUpperBounds(upperBounds);
                region.setTimeMultiplier(Math.abs(timeMultiplier));
                region.isRewind = timeMultiplier < 0;
                if(!region.dimension.equals(newDimension)) {
                    updateDimension(region, newDimension);
                }

                if (((DisjunctionFieldClient) region).renderTickCounter == null || multiplierChanged) {
                    ((DisjunctionFieldClient) region).renderTickCounter = new RenderTickCounter.Dynamic(20.0f * Math.abs(timeMultiplier), Util.getMeasuringTimeMs(), FloatUnaryOperator.identity());
                }

                region.shouldShowBoundingBox = showBoundingBox;

                onRegionUpdatedClient(region, false, boundsChanged ? prevBox : null, true);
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
    private static void onRegionUpdatedClient(DisjunctionField region, boolean wasRemoved, @Nullable Box prevBox, boolean shouldUpdateIndex) {
        if(shouldUpdateIndex) {
            if(!wasRemoved) {
                if(prevBox == null) {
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
    public static void encapsulateRegionClient(Vec3d lowerBounds, Vec3d upperBounds, float timeMultiplier, String dimension, String regionID, boolean isRewind, boolean showBoundingBox) {


        DisjunctionFieldClient region = new DisjunctionFieldClient(lowerBounds, upperBounds, Math.abs(timeMultiplier), dimension, true);

        if (timeMultiplier < 0)
            region.isRewind = true;

        region.id = regionID;

        dimensionRegionsClientMap.putIfAbsent(dimension, new ConcurrentHashMap<>());


        region.renderTickCounter = new RenderTickCounter.Dynamic(20.0f * Math.abs(timeMultiplier), Util.getMeasuringTimeMs(), FloatUnaryOperator.identity());

        region.isRewind = isRewind;

        region.shouldShowBoundingBox = showBoundingBox;

        dimensionRegionsClientMap.get(dimension).put(region.id, region);
        onRegionUpdatedClient(region, false, null, true);

        //TemporalDisjunctionMod.LOGGER.info("[Client] Quantum Region Added! Lower bounds: " + lowerBounds + ", Upper bounds: " + upperBounds + ", Dimension: " + dimension + ", Is Rewind?: " + isRewind);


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



    @Environment(EnvType.CLIENT)
    public static DisjunctionField getDisjunctionFieldOfClientIgnoreY(Vec3d position) {


        if (MinecraftClient.getInstance().world == null)
            return null;


        String dimension = MinecraftClient.getInstance().world.getRegistryKey().getValue().toString();

        List<DisjunctionField> candidates = clientIndex.queryIgnoreY(position, dimension);

        if (candidates.isEmpty())
            return null;
        else
            return filterRegion(candidates);
    }


    @Environment(EnvType.CLIENT)
    public static DisjunctionField getDisjunctionFieldOfClient(Vec3d position) {


        if (MinecraftClient.getInstance().world == null)
            return null;

        String dimension = MinecraftClient.getInstance().world.getRegistryKey().getValue().toString();

        List<DisjunctionField> candidates = clientIndex.query(position, dimension);
        if (candidates.isEmpty())
            return null;
        else
            return filterRegion(candidates);
    }



    static final double THRESHOLD = .0001;

    @Environment(EnvType.CLIENT)
    public static RenderTickCounter getRenderTickCounterOf(Vec3d position) {


        if (MinecraftClient.getInstance().world == null)
            return null;

        String dimension = MinecraftClient.getInstance().world.getRegistryKey().getValue().toString();

        List<DisjunctionField> candidates = clientIndex.query(position, dimension);


        if (candidates.isEmpty())
            return null;
        else {
            DisjunctionField region = filterRegion(candidates);
            if (region != null)
                return Math.abs(region.getTimeMultiplier() - 1.0f) < THRESHOLD ? ((IMinecraftClient) MinecraftClient.getInstance()).getRenderTickCounter() : ((DisjunctionFieldClient) region).renderTickCounter;
            else
                return null;
        }

    }


    @Environment(EnvType.CLIENT)
    public static void tickRenderTickerCounters(boolean paused) {


        for (ConcurrentHashMap<String, DisjunctionField> stringDisjunctionFieldConcurrentHashMap : dimensionRegionsClientMap.values()) {

            for (DisjunctionField region : stringDisjunctionFieldConcurrentHashMap.values()) {

                if (((DisjunctionFieldClient) region).renderTickCounter != null) {

                    ((DisjunctionFieldClient) region).renderTickCounter.tick(paused);
                    ((DisjunctionFieldClient) region).renderTickCounter.setTickFrozen(false);
                }


            }

        }


    }


    @Environment(EnvType.CLIENT)
    public static void updateRenderTickerCounters(long snapshot) {


        for (ConcurrentHashMap<String, DisjunctionField> stringDisjunctionFieldConcurrentHashMap : dimensionRegionsClientMap.values()) {


            for (DisjunctionField region : stringDisjunctionFieldConcurrentHashMap.values()) {

                if (((DisjunctionFieldClient) region).renderTickCounter != null) {
                    region.renderCalls = ((DisjunctionFieldClient) region).renderTickCounter.beginRenderTick(snapshot, true);
                    if(Util.getMeasuringTimeMs() - interval2 > 50) {
//                        System.out.println("renderCalls(updating) = " + region.renderCalls + " : " + region.id + " " + System.identityHashCode(region));
                        interval2 = Util.getMeasuringTimeMs();
                    }
                }


            }

        }


    }

    @Environment(EnvType.CLIENT)
    public static float getTimeMultiplierClientOf(Vec3d position) {

        if (MinecraftClient.getInstance().world == null)
            return TemporalDisjunctionMod.DEFAULT_TIME_MULTIPLIER;


        String dimension = MinecraftClient.getInstance().world.getRegistryKey().getValue().toString();

        List<DisjunctionField> candidates = clientIndex.query(position, dimension);

        if (candidates.isEmpty())
            return TemporalDisjunctionMod.DEFAULT_TIME_MULTIPLIER;
        else
            return filterRegion(candidates).getTimeMultiplier();


    }

    @Environment(EnvType.CLIENT)
    public static int getRenderCallsOf(Vec3d position) {

        if (MinecraftClient.getInstance().world == null)
            return TemporalDisjunctionMod.i;


        String dimension = MinecraftClient.getInstance().world.getRegistryKey().getValue().toString();

        List<DisjunctionField> candidates = clientIndex.query(position, dimension);

        if (candidates.isEmpty())
            return TemporalDisjunctionMod.i;
        else {
            DisjunctionField region = filterRegion(candidates);
            if (region != null) {

                if(Util.getMeasuringTimeMs() - interval > 50) {
//                    System.out.println("renderCalls = " + region.renderCalls + " : " + region.id + " " + System.identityHashCode(region));
                    interval = Util.getMeasuringTimeMs();
                }

                return Math.abs(region.getTimeMultiplier() - 1.0f) < THRESHOLD ? TemporalDisjunctionMod.i : region.renderCalls;
            }
            else
                return TemporalDisjunctionMod.i;
        }
    }

    private static long interval = 0;
    @Environment(EnvType.CLIENT)
    public static boolean shouldTickClient(int k, Vec3d position) {


        int renderCalls = getRenderCallsOf(position);





        return k < Math.min(renderCalls, 20);


    }

    @Environment(EnvType.CLIENT)
    public static boolean shouldTickClient(int k, BlockPos position) {

        Vec3d pos = new Vec3d(position.getX(), position.getY(), position.getZ());

        return shouldTickClient(k, pos);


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
