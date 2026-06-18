package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.ILevelTicks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.saveddata.WeatherData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class DisjunctionField {

    public boolean isRegionTimeUpdated;
    public String id;
    public boolean expanding;
    private Vec3 lowerBounds;
    private Vec3 upperBounds;
    private float timeMultiplier;

    public int renderCalls;
    public float pausedTickDelta;

    public long time;
    public long timeOfDay;

    public AABB box;

    public float rainGradientPrev, rainGradient, thunderGradientPrev, thunderGradient;

    public int clearWeatherTime, rainTime, thunderTime;

    public boolean isRaining, isThundering;

    public boolean isWeatherTimeInitialized = false;

    public String dimension;

    public boolean isClient = false;

    public List<Vec3> hollowCube, hollowOutlineCube;

    public boolean shouldShowBoundingBox = true;

    public WorldBorder worldBorder;

    public boolean isSelected;

    float epsilon = 0.000000001f;

    private final Map<String, SavedScheduledTick> orderedTickMap = new ConcurrentHashMap<>();
    private final Map<Long, List<ScheduledTickSnapshot>> scheduledTickSnapshots = new ConcurrentHashMap<>();
    private final Set<BlockPos> currentRewindFrontier = ConcurrentHashMap.newKeySet();
    private Set<BlockPos> latestRewindFrontier = ConcurrentHashMap.newKeySet();
    private boolean orderedTicksSuppressedForRewind = false;

    public boolean deleteOnExit = false;
    public Level world;

    public void adjustOrderedTicks(ServerLevel world, float newTimeMultiplier, boolean keepTracking) {
        Runnable task = () -> {
            if (newTimeMultiplier <= 0) {
                snapshotScheduledTicks(world);
                clearScheduledTicks(world);
                orderedTickMap.clear();
                orderedTicksSuppressedForRewind = true;
                return;
            }

            for (SavedScheduledTick savedTick : List.copyOf(orderedTickMap.values())) {
                long originalDelay = savedTick.originalDelay();
                ScheduledTick<?> tick = savedTick.tick();
                long elapsedTicks = Math.max(0L, world.getGameTime() - savedTick.scheduledAt());
                double elapsedRegionTicks = savedTick.timeMultiplier() <= 0
                        ? 0.0
                        : elapsedTicks * savedTick.timeMultiplier();
                double remainingRegionTicks = Math.max(0.0, originalDelay - elapsedRegionTicks);
                long delay = newTimeMultiplier <= 0
                        ? 1_000_000L
                        : Math.max(1L, (long) Math.ceil(remainingRegionTicks / newTimeMultiplier));
                BoundingBox tickPos = new BoundingBox(tick.pos());
                orderedTickMap.remove(orderedTickKey(tick.pos(), tick.type()));

                if (tick.type() instanceof Block block) {
                    world.getBlockTicks().clearArea(tickPos);
                    ScheduledTick<Block> adjustedTick = new ScheduledTick<>(block, tick.pos(), world.getGameTime() + delay, tick.priority(), tick.subTickOrder());
                    world.getBlockTicks().schedule(adjustedTick);
                    if (keepTracking) {
                        saveOrderedTick(originalDelay, world.getGameTime(), newTimeMultiplier, adjustedTick);
                    }
                } else if (tick.type() instanceof Fluid fluid) {
                    world.getFluidTicks().clearArea(tickPos);
                    ScheduledTick<Fluid> adjustedTick = new ScheduledTick<>(fluid, tick.pos(), world.getGameTime() + delay, tick.priority(), tick.subTickOrder());
                    world.getFluidTicks().schedule(adjustedTick);
                    if (keepTracking) {
                        saveOrderedTick(originalDelay, world.getGameTime(), newTimeMultiplier, adjustedTick);
                    }
                }
            }
            if (orderedTicksSuppressedForRewind) {
                restoreScheduledTickSnapshot(world, newTimeMultiplier);
                orderedTicksSuppressedForRewind = false;
            }
            wakeRewoundBlockChanges(world);
        };
        if (world.getServer().isSameThread()) {
            task.run();
        } else {
            world.getServer().submit(task);
        }
    }

    public void clearScheduledTicks(ServerLevel world) {
        int minX = Mth.floor(lowerBounds.x);
        int minY = Mth.floor(lowerBounds.y);
        int minZ = Mth.floor(lowerBounds.z);
        int maxX = Mth.ceil(upperBounds.x) - 1;
        int maxY = Mth.ceil(upperBounds.y) - 1;
        int maxZ = Mth.ceil(upperBounds.z) - 1;
        if (maxX < minX || maxY < minY || maxZ < minZ) {
            return;
        }

        BoundingBox area = new BoundingBox(
                minX,
                minY,
                minZ,
                maxX,
                maxY,
                maxZ
        );
        world.getBlockTicks().clearArea(area);
        world.getFluidTicks().clearArea(area);
        world.clearBlockEvents(area);
    }

    public void snapshotScheduledTicks(ServerLevel world) {
        List<ScheduledTickSnapshot> snapshots = new ArrayList<>();
        snapshotScheduledTicks(world.getBlockTicks(), world.getGameTime(), false, snapshots);
        snapshotScheduledTicks(world.getFluidTicks(), world.getGameTime(), true, snapshots);
        scheduledTickSnapshots.put(time, snapshots);
        pruneScheduledTickSnapshots();
    }

    public void beginRewindStep() {
        currentRewindFrontier.clear();
    }

    public void markRewoundBlockChanged(BlockPos pos) {
        currentRewindFrontier.add(pos.immutable());
    }

    public void endRewindStep() {
        if (!currentRewindFrontier.isEmpty()) {
            latestRewindFrontier = ConcurrentHashMap.newKeySet();
            latestRewindFrontier.addAll(currentRewindFrontier);
        }
        currentRewindFrontier.clear();
    }

    private <T> void snapshotScheduledTicks(LevelTicks<T> ticks, long gameTime, boolean fluid, List<ScheduledTickSnapshot> snapshots) {
        ILevelTicks<T> access = (ILevelTicks<T>) ticks;
        for (LevelChunkTicks<T> container : access.temporaldisjunction$getAllContainers().values()) {
            container.getAll()
                    .filter(tick -> contains(tick.pos()))
                    .forEach(tick -> snapshots.add(new ScheduledTickSnapshot(
                            fluid,
                            tick.type(),
                            tick.pos().immutable(),
                            Math.max(1L, (long) Math.ceil(Math.max(1L, tick.triggerTick() - gameTime) * Math.max(epsilon, getTimeMultiplier()))),
                            tick.priority(),
                            tick.subTickOrder()
                    )));
        }
    }

    private void pruneScheduledTickSnapshots() {
        if (RewindEngine.maxSaveTime < 0) {
            return;
        }
        long minTime = time - RewindEngine.maxSaveTime;
        scheduledTickSnapshots.keySet().removeIf(snapshotTime -> snapshotTime < minTime);
    }

    private void restoreScheduledTickSnapshot(ServerLevel world, float newTimeMultiplier) {
        List<ScheduledTickSnapshot> snapshots = scheduledTickSnapshots.get(snapshotTimeFor(time));
        if (snapshots == null) {
            snapshots = List.of();
        }

        clearScheduledTicks(world);
        for (ScheduledTickSnapshot snapshot : snapshots) {
            long delay = Math.max(1L, (long) Math.ceil(snapshot.remainingRegionTicks() / newTimeMultiplier));
            long triggerTick = world.getGameTime() + delay;

            if (snapshot.fluid()) {
                Fluid fluid = (Fluid) snapshot.type();
                world.getFluidTicks().schedule(new ScheduledTick<>(
                        fluid,
                        snapshot.pos(),
                        triggerTick,
                        snapshot.priority(),
                        snapshot.subTickOrder()
                ));
            } else {
                Block block = (Block) snapshot.type();
                world.getBlockTicks().schedule(new ScheduledTick<>(
                        block,
                        snapshot.pos(),
                        triggerTick,
                        snapshot.priority(),
                        snapshot.subTickOrder()
                ));
            }
        }
    }

    private long snapshotTimeFor(long targetTime) {
        long snapshotTime = Long.MIN_VALUE;
        for (long candidate : scheduledTickSnapshots.keySet()) {
            if (candidate <= targetTime && candidate > snapshotTime) {
                snapshotTime = candidate;
            }
        }
        return snapshotTime == Long.MIN_VALUE ? targetTime : snapshotTime;
    }

    private void wakeRewoundBlockChanges(ServerLevel world) {
        if (latestRewindFrontier.isEmpty()) {
            return;
        }

        Set<BlockPos> refreshPositions = new HashSet<>();
        latestRewindFrontier.forEach(pos -> {
            refreshPositions.add(pos);
            refreshPositions.add(pos.north());
            refreshPositions.add(pos.south());
            refreshPositions.add(pos.east());
            refreshPositions.add(pos.west());
            refreshPositions.add(pos.above());
            refreshPositions.add(pos.below());
        });
        latestRewindFrontier.clear();

        refreshPositions.stream()
                .sorted(DisjunctionField::compareBlockPos)
                .forEach(pos -> {
                    BlockState state = world.getBlockState(pos);
                    Block block = state.getBlock();
                    scheduleTimedSignalRecheck(world, pos, state, block);
                    world.updateNeighborsAt(pos, block, null);
                    world.updateNeighbourForOutputSignal(pos, block);
                });
    }

    private void scheduleTimedSignalRecheck(ServerLevel world, BlockPos pos, BlockState state, Block block) {
        if (!isTimedSignalBlock(block)) {
            return;
        }

        if (!state.hasProperty(BlockStateProperties.POWERED) || !state.getValue(BlockStateProperties.POWERED)) {
            return;
        }

        world.scheduleTick(pos, block, 1);
    }

    private boolean isTimedSignalBlock(Block block) {
        return block instanceof BasePressurePlateBlock
                || block instanceof ButtonBlock
                || block instanceof TripWireBlock
                || block instanceof TripWireHookBlock;
    }

    public void saveOrderedTick(long originalDelay, long scheduledAt, float timeMultiplier, ScheduledTick<?> tick) {
        orderedTickMap.put(orderedTickKey(tick.pos(), tick.type()), new SavedScheduledTick(originalDelay, scheduledAt, timeMultiplier, tick));
    }

    private static int compareBlockPos(BlockPos left, BlockPos right) {
        int x = Integer.compare(left.getX(), right.getX());
        if (x != 0) {
            return x;
        }
        int y = Integer.compare(left.getY(), right.getY());
        if (y != 0) {
            return y;
        }
        return Integer.compare(left.getZ(), right.getZ());
    }

    public boolean isDay(DimensionType dimensionType) {
        return !dimensionType.hasFixedTime() && FieldLightingProvider.calcAmbientDarkness(this) < 4;
    }

    public DisjunctionField(Vec3 lowerBounds, Vec3 upperBounds, float timeMultiplier, String dimension, boolean isClient) {
        this.lowerBounds = lowerBounds;
        this.upperBounds = upperBounds;
        this.timeMultiplier = timeMultiplier;
        if (this.timeMultiplier == 0) {
            this.timeMultiplier = timeMultiplier + epsilon;
        }
        this.box = new AABB(lowerBounds.x, lowerBounds.y, lowerBounds.z, upperBounds.x, upperBounds.y, upperBounds.z);
        this.dimension = dimension;
        this.isClient = isClient;
    }

    public float getRainGradient(float delta) {
        return Mth.lerp(delta, this.rainGradientPrev, this.rainGradient);
    }

    public void setRainGradient(float rainGradient) {
        this.rainGradientPrev = rainGradient;
        this.rainGradient = rainGradient;
    }

    private boolean canHaveWeather(DimensionType dimensionType) {
        return dimensionType.hasSkyLight() && !dimensionType.hasCeiling();
    }

    public float getThunderGradient(float delta) {
        return Mth.lerp(delta, this.thunderGradientPrev, this.thunderGradient) * this.getRainGradient(delta);
    }

    public boolean isRaining(DimensionType dimensionType) {
        return canHaveWeather(dimensionType) && getRainGradient(1.0f) > 0.2;
    }

    public boolean isThundering(DimensionType dimensionType) {
        return canHaveWeather(dimensionType) && getThunderGradient(1.0f) > 0.9;
    }

    public void sendPackets(Packet<?> packet, ServerLevel world) {
        for (ServerPlayer player : world.players()) {
            if (contains(player.position())) {
                player.connection.send(packet);
            }
        }
    }

    public void rememberWeather(ServerLevel world) {
        if (isRewind) {
            return;
        }

        rememberWeather(
                world,
                time,
                id,
                clearWeatherTime,
                rainTime,
                thunderTime,
                isRaining,
                isThundering,
                rainGradientPrev,
                rainGradient,
                thunderGradientPrev,
                thunderGradient
        );
    }

    public static void rememberGlobalWeather(ServerLevel world) {
        WeatherData weather = world.getWeatherData();
        rememberWeather(
                world,
                world.getGameTime(),
                null,
                weather.getClearWeatherTime(),
                weather.getRainTime(),
                weather.getThunderTime(),
                weather.isRaining(),
                weather.isThundering(),
                world.getRainLevel(0.0F),
                world.getRainLevel(1.0F),
                world.getThunderLevel(0.0F),
                world.getThunderLevel(1.0F)
        );
    }

    public static void rememberGlobalTime(ServerLevel world, long timeOfDay) {
        MemoryBundle memory = new MemoryBundle(
                MemoryBundle.MemoryType.TIME_SKIP,
                world.dimension(),
                timeOfDay,
                null
        );
        RewindEngine.rememberGlobal(world.dimension().identifier().toString(), world.getGameTime(), memory);
    }

    private static void rememberWeather(
            ServerLevel world,
            long time,
            String regionId,
            int clearWeatherTime,
            int rainTime,
            int thunderTime,
            boolean isRaining,
            boolean isThundering,
            float rainGradientPrev,
            float rainGradient,
            float thunderGradientPrev,
            float thunderGradient
    ) {
        MemoryBundle memory = new MemoryBundle(
                MemoryBundle.MemoryType.WEATHER_UPDATE,
                world.dimension(),
                regionId,
                clearWeatherTime,
                rainTime,
                thunderTime,
                isRaining,
                isThundering,
                rainGradientPrev,
                rainGradient,
                thunderGradientPrev,
                thunderGradient
        );
        if (regionId == null) {
            RewindEngine.rememberGlobal(world.dimension().identifier().toString(), time, memory);
        } else {
            RewindEngine.remember(world.dimension().identifier().toString(), time, memory);
        }
    }

    public void syncWeatherToPlayers(ServerLevel world) {
        sendPackets(new ClientboundGameEventPacket(
                isRaining ? ClientboundGameEventPacket.START_RAINING : ClientboundGameEventPacket.STOP_RAINING,
                0.0F
        ), world);
        sendPackets(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, rainGradient), world);
        sendPackets(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, thunderGradient), world);
    }

    public boolean equals(DisjunctionField other) {
        return this.box.equals(other.box);
    }

    public Vec3 getLowerBounds() {
        return lowerBounds;
    }

    public void setLowerBounds(Vec3 lowerBounds) {
        this.lowerBounds = lowerBounds;
        this.box = new AABB(lowerBounds.x, lowerBounds.y, lowerBounds.z, upperBounds.x, upperBounds.y, upperBounds.z);
    }

    public Vec3 getUpperBounds() {
        return upperBounds;
    }

    public void setUpperBounds(Vec3 upperBounds) {
        this.upperBounds = upperBounds;
        this.box = new AABB(lowerBounds.x, lowerBounds.y, lowerBounds.z, upperBounds.x, upperBounds.y, upperBounds.z);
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

    public boolean contains(Vec3 position) {
        return box.contains(position);
    }

    public boolean contains(BlockPos position) {
        return box.contains(Vec3.atLowerCornerOf(position));
    }

    public boolean containsIgnoreY(Vec3 position) {
        AABB box2 = new AABB(lowerBounds.x, -1_000_000, lowerBounds.z, upperBounds.x, 1_000_000, upperBounds.z);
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
        if (entity instanceof ServerPlayer player) {
            ServerGamePacketListenerImpl connection = player.connection;
            if (!isRaining && !isThundering) {
                connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.STOP_RAINING, 0.0F));
            } else {
                connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.START_RAINING, 0.0F));
            }

            connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, rainGradient));
            connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, thunderGradient));
        }
    }

    public void onLeaveRegion(Entity entity) {
        if (entity instanceof ServerPlayer player) {
            Level level = player.level();
            boolean isRaining = level.isRaining();
            boolean isThundering = level.isThundering();

            if (!isRaining && !isThundering) {
                player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.STOP_RAINING, 0.0F));
            } else {
                player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.START_RAINING, 0.0F));
            }

            player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, level.getRainLevel(1.0F)));
            player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, level.getThunderLevel(1.0F)));
        }
    }

    public void removeOrderedTick(BlockPos pos, Object type) {
        orderedTickMap.remove(orderedTickKey(pos, type));
    }

    private String orderedTickKey(BlockPos pos, Object type) {
        return pos.toShortString() + "@" + System.identityHashCode(type);
    }

    private record SavedScheduledTick(long originalDelay, long scheduledAt, float timeMultiplier, ScheduledTick<?> tick) {
    }

    private record ScheduledTickSnapshot(boolean fluid, Object type, BlockPos pos, long remainingRegionTicks, TickPriority priority, long subTickOrder) {
    }
}
