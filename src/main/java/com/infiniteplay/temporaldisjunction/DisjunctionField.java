package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.IServerWorld;
import com.infiniteplay.temporaldisjunction.mixin.IWorld;
import com.infiniteplay.temporaldisjunction.mixin.IWorldTickScheduler;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.fluid.Fluid;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.GameStateChangeS2CPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Pair;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.dimension.DimensionType;
import net.minecraft.world.level.ServerWorldProperties;
import net.minecraft.world.tick.ChunkTickScheduler;
import net.minecraft.world.tick.OrderedTick;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DisjunctionField {

    public boolean isRegionTimeUpdated;
    public String id;
    public boolean expanding;
    private Vec3d lowerBounds;
    private Vec3d upperBounds;
    private float timeMultiplier;

    public int renderCalls;
    public float pausedTickDelta;

    public long time;

    public long timeOfDay;

    public Box box;

    public float rainGradientPrev, rainGradient, thunderGradientPrev, thunderGradient;

    public int clearWeatherTime, rainTime, thunderTime;

    public boolean isRaining, isThundering;

    public boolean isWeatherTimeInitialized = false;

    public String dimension;

    public boolean isClient = false;

    public List<Vec3d> hollowCube, hollowOutlineCube;

    public boolean shouldShowBoundingBox = true;

    public WorldBorder worldBorder;

    public boolean isSelected;

    float epsilon = 0.000000001f;

    private Map<String, Pair<Long, OrderedTick>> orderedTickMap = new ConcurrentHashMap<>();


    public boolean deleteOnExit = false;
    public World world;

    public void adjustOrderedTicks(ServerWorld world, float newTimeMultiplier) {
        world.getServer().submit(() -> {
            for (Pair<Long, OrderedTick> pair : orderedTickMap.values()) {
                long originalDelay = pair.getLeft();
                OrderedTick tick = pair.getRight();
                long delay = newTimeMultiplier <= 0 ? 1000000 : (int) (originalDelay / newTimeMultiplier);

                long chunkPos = ChunkPos.toLong(tick.pos());
                if (tick.type() instanceof Block) {
                    ChunkTickScheduler<Block> blockChunkTickScheduler = (ChunkTickScheduler<Block>) ((IWorldTickScheduler) world.getBlockTickScheduler()).getChunkTickSchedulers().get(chunkPos);
                    blockChunkTickScheduler.removeTicksIf(blockOrderedTick -> tick.pos().equals(blockOrderedTick.pos()));
                    blockChunkTickScheduler.scheduleTick(new OrderedTick<Block>((Block) tick.type(), tick.pos(), world.getTime() + delay, tick.priority(), tick.subTickOrder()));
                } else if (tick.type() instanceof Fluid) {
                    ChunkTickScheduler<Fluid> fluidChunkTickScheduler = (ChunkTickScheduler<Fluid>) ((IWorldTickScheduler) world.getFluidTickScheduler()).getChunkTickSchedulers().get(chunkPos);
                    fluidChunkTickScheduler.removeTicksIf(fluidOrderedTick -> tick.pos().equals(fluidOrderedTick.pos()));
                    fluidChunkTickScheduler.scheduleTick(new OrderedTick<Fluid>((Fluid) tick.type(), tick.pos(), world.getTime() + delay, tick.priority(), tick.subTickOrder()));
                }

                orderedTickMap.remove(tick.pos().toShortString());
            }
        });

    }

    public void saveOrderedTick(long originalDelay, OrderedTick tick) {
        orderedTickMap.put(tick.pos().toShortString(), new Pair<>(originalDelay, tick));
    }

    public boolean isDay(DimensionType dimensionType) {

        return !dimensionType.hasFixedTime() && FieldLightingProvider.calcAmbientDarkness(this) < 4;
    }


    public DisjunctionField(Vec3d lowerBounds, Vec3d upperBounds, float timeMultiplier, String dimension, boolean isClient) {
        this.lowerBounds = lowerBounds;
        this.upperBounds = upperBounds;
        this.timeMultiplier = timeMultiplier;
        if (this.timeMultiplier == 0) {
            this.timeMultiplier = timeMultiplier + epsilon;
        }
        this.box = new Box(lowerBounds.x, lowerBounds.y, lowerBounds.z, upperBounds.x, upperBounds.y, upperBounds.z);

        this.dimension = dimension;


//        this.hollowCube = ExampleMod.getHollowCube(lowerBounds,upperBounds);
//
//        this.hollowOutlineCube = ExampleMod.getHollowOutlineCube(lowerBounds,upperBounds,0.25f);


    }

    public float getRainGradient(float delta) {
        return MathHelper.lerp(delta, this.rainGradientPrev, this.rainGradient);
    }

    public void setRainGradient(float rainGradient) {
        this.rainGradientPrev = rainGradient;
        this.rainGradient = rainGradient;
    }

    private boolean canHaveWeather(DimensionType dimensionType) {
        return dimensionType.hasSkyLight() && !dimensionType.hasCeiling();
    }

    public float getThunderGradient(float delta) {
        return MathHelper.lerp(delta, this.thunderGradientPrev, this.thunderGradient) * this.getRainGradient(delta);
    }

    public boolean isRaining(DimensionType dimensionType) {
        return canHaveWeather(dimensionType) && getRainGradient(1.0f) > 0.2;
    }

    public boolean isThundering(DimensionType dimensionType) {
        return canHaveWeather(dimensionType) && getThunderGradient(1.0f) > 0.9;
    }


    private float lastValue = 0;

    public void sendPackets(Packet<?> packet, ServerWorld world) {

        if (!isRewind && packet instanceof GameStateChangeS2CPacket && (((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.RAIN_GRADIENT_CHANGED || ((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.RAIN_STARTED || ((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.RAIN_STOPPED || ((GameStateChangeS2CPacket) packet).getReason() == GameStateChangeS2CPacket.THUNDER_GRADIENT_CHANGED)) {
            long time = this.time;
            if (lastValue != 1.0 || ((GameStateChangeS2CPacket) packet).getValue() != 1.0) {
                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.GAME_STATE_UPDATE, world.getRegistryKey(), ((GameStateChangeS2CPacket) packet), clearWeatherTime, rainTime, thunderTime, id);
                RewindEngine.remember(world.getRegistryKey().getValue().toString(), time, memory);
                TemporalDisjunctionMod.LOGGER.info("Captured weather ticks memory for region " + id);
            }
            lastValue = ((GameStateChangeS2CPacket) packet).getValue();
        }

        for (ServerPlayerEntity player : world.getPlayers()) {

            if (contains(player.getEntityPos()))
                player.networkHandler.sendPacket(packet);

        }


    }

    public boolean equals(DisjunctionField other) {
        return this.box.equals(other.box);
    }


    public Vec3d getLowerBounds() {
        return lowerBounds;
    }

    public void setLowerBounds(Vec3d lowerBounds) {
        this.lowerBounds = lowerBounds;
        this.box = new Box(lowerBounds.x, lowerBounds.y, lowerBounds.z, upperBounds.x, upperBounds.y, upperBounds.z);
    }

    public Vec3d getUpperBounds() {
        return upperBounds;
    }

    public void setUpperBounds(Vec3d upperBounds) {
        this.upperBounds = upperBounds;
        this.box = new Box(lowerBounds.x, lowerBounds.y, lowerBounds.z, upperBounds.x, upperBounds.y, upperBounds.z);
    }

    public float getTimeMultiplier() {
        return Math.abs(timeMultiplier);
    }

    public float getRawTimeMultiplier() {
        return isRewind ? -getTimeMultiplier() : getTimeMultiplier();
    }

    public void setTimeMultiplier(float timeMultiplier) {
        this.timeMultiplier = timeMultiplier;
    }

    public boolean contains(Vec3d position) {

        return box.contains(position);
    }

    public boolean containsIgnoreY(Vec3d position) {

        Box box2 = new Box(lowerBounds.x, -1000000, lowerBounds.z, upperBounds.x, 1000000, upperBounds.z);
        return box2.contains(position);
    }

    public boolean isRewind = false;

    private boolean shouldRewindTick() {
        return isRewind;
    }

    public void rewindTick() {


        if (shouldRewindTick()) {

            RewindEngine.load(dimension, time, this);

        }

    }


    public void onEnterRegion(Entity entity) {


        if (entity instanceof ServerPlayerEntity) {
            ServerPlayNetworkHandler networkHandler = ((ServerPlayerEntity) entity).networkHandler;
            if (!isRaining && !isThundering)
                networkHandler.sendPacket(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_STOPPED, 0.0F));
            else
                networkHandler.sendPacket(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_STARTED, 0.0F));

            networkHandler.sendPacket(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_GRADIENT_CHANGED, rainGradient));
            networkHandler.sendPacket(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.THUNDER_GRADIENT_CHANGED, thunderGradient));

        }

    }

    public void onLeaveRegion(Entity entity1) {
        if (entity1 instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) entity1;
            boolean isRaining = player.getEntityWorld().isRaining();
            boolean isThundering = player.getEntityWorld().isThundering();


            if (!isRaining && !isThundering)
                player.networkHandler.sendPacket(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_STOPPED, 0.0F));
            else
                player.networkHandler.sendPacket(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_STARTED, 0.0F));


            player.networkHandler.sendPacket(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_GRADIENT_CHANGED, ((IWorld) player.getEntityWorld()).getRainGradient()));
            player.networkHandler.sendPacket(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.THUNDER_GRADIENT_CHANGED, ((IWorld) player.getEntityWorld()).getThunderGradient()));

        }


    }


}

