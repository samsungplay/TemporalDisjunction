package com.infiniteplay.temporaldisjunction.sound;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.LivingEntityAccessor;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class ServerAuxiliarySoundTimeline {
    private static final String GLOBAL_TIMELINE = "<global>";
    private static final Map<String, Map<String, Map<Long, List<AuxiliaryEvent>>>> events =
            new ConcurrentHashMap<>();
    private static final Map<String, java.util.Set<UUID>> replayedByRegion = new ConcurrentHashMap<>();
    public static final LongAdder capturedEntityEvents = new LongAdder();
    public static final LongAdder capturedFireworks = new LongAdder();

    private ServerAuxiliarySoundTimeline() {
    }

    public static void captureEntityEvent(ServerLevel level, Entity entity, byte eventId) {
        capture(level, entity.position(), new EntityEvent(
                UUID.randomUUID(),
                level.dimension(),
                entity.getUUID(),
                new Vec3(entity.getX(), entity.getY(), entity.getZ()),
                eventId
        ));
        capturedEntityEvents.increment();
    }

    public static void captureFireworks(
            ServerLevel level,
            double x,
            double y,
            double z,
            double velocityX,
            double velocityY,
            double velocityZ,
            List<FireworkExplosion> explosions
    ) {
        Vec3 position = new Vec3(x, y, z);
        capture(level, position, new FireworkEvent(
                UUID.randomUUID(),
                level.dimension(),
                position,
                new Vec3(velocityX, velocityY, velocityZ),
                List.copyOf(explosions)
        ));
        capturedFireworks.increment();
    }

    public static void replayCrossing(String dimension, long regionTime, DisjunctionField region) {
        Map<String, Map<Long, List<AuxiliaryEvent>>> dimensionEvents = events.get(dimension);
        if (dimensionEvents == null) {
            return;
        }
        List<AuxiliaryEvent> crossed = new ArrayList<>();
        Map<Long, List<AuxiliaryEvent>> regionEvents = dimensionEvents.get(region.id);
        Map<Long, List<AuxiliaryEvent>> globalEvents = dimensionEvents.get(GLOBAL_TIMELINE);
        if (regionEvents != null && regionEvents.get(regionTime) != null) {
            crossed.addAll(List.copyOf(regionEvents.remove(regionTime)));
        }
        if (globalEvents != null && globalEvents.get(regionTime) != null) {
            crossed.addAll(List.copyOf(globalEvents.remove(regionTime)));
        }
        if (crossed.isEmpty()) {
            return;
        }

        String regionKey = dimension + '\u0000' + region.id;
        java.util.Set<UUID> replayed =
                replayedByRegion.computeIfAbsent(regionKey, ignored -> ConcurrentHashMap.newKeySet());
        for (AuxiliaryEvent event : crossed) {
            if (!event.isInside(region) || !replayed.add(event.eventId())) {
                continue;
            }
            event.replay();
        }
    }

    public static void clear() {
        events.clear();
        replayedByRegion.clear();
    }

    private static void capture(ServerLevel level, Vec3 position, AuxiliaryEvent event) {
        if (RewindEngine.isReplaying() || RewindEngine.maxSaveTime < 0) {
            return;
        }
        String dimension = level.dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(position, dimension);
        if (region != null && region.isRewind) {
            return;
        }
        String timeline = region == null ? GLOBAL_TIMELINE : region.id;
        long timelineTime = region == null ? level.getGameTime() : region.time;
        Map<Long, List<AuxiliaryEvent>> timelineEvents = events
                .computeIfAbsent(dimension, ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(timeline, ignored -> new ConcurrentHashMap<>());
        timelineEvents.computeIfAbsent(timelineTime, ignored -> java.util.Collections.synchronizedList(new ArrayList<>()))
                .add(event);
        if (region == null) {
            Map<String, DisjunctionField> regions =
                    TemporalDisjunctionUnit.dimensionRegionsServerMap.get(dimension);
            if (regions != null) {
                for (DisjunctionField activeRegion : regions.values()) {
                    if (activeRegion.isRewind) {
                        continue;
                    }
                    events.get(dimension)
                            .computeIfAbsent(activeRegion.id, ignored -> new ConcurrentHashMap<>())
                            .computeIfAbsent(
                                    activeRegion.time,
                                    ignored -> java.util.Collections.synchronizedList(new ArrayList<>())
                            )
                            .add(event);
                    removeExpired(dimension, activeRegion.id, activeRegion.time);
                }
            }
        }
        removeExpired(dimension, timeline, timelineTime);
    }

    private sealed interface AuxiliaryEvent permits EntityEvent, FireworkEvent {
        UUID eventId();
        boolean isInside(DisjunctionField region);
        void replay();
    }

    private record EntityEvent(
            UUID replayId,
            ResourceKey<Level> dimension,
            UUID entityId,
            Vec3 lastPosition,
            byte statusId
    ) implements AuxiliaryEvent {
        @Override
        public UUID eventId() {
            return replayId;
        }

        @Override
        public boolean isInside(DisjunctionField region) {
            return region.contains(lastPosition);
        }

        @Override
        public void replay() {
            ServerLevel level = TemporalDisjunctionMod.instance.serverInstance.getLevel(dimension);
            Entity entity = level == null ? null : level.getEntity(entityId);
            if (entity != null) {
                if (statusId == (byte) 60
                        && entity instanceof LivingEntity livingEntity
                        && ((LivingEntityAccessor) livingEntity).getRewindReviveTicks() > 0) {
                    return;
                }
                level.broadcastEntityEvent(entity, statusId);
            }
        }
    }

    private record FireworkEvent(
            UUID replayId,
            ResourceKey<Level> dimension,
            Vec3 position,
            Vec3 velocity,
            List<FireworkExplosion> explosions
    ) implements AuxiliaryEvent {
        @Override
        public UUID eventId() {
            return replayId;
        }

        @Override
        public boolean isInside(DisjunctionField region) {
            return region.contains(position);
        }

        @Override
        public void replay() {
            ServerLevel level = TemporalDisjunctionMod.instance.serverInstance.getLevel(dimension);
            if (level != null) {
                level.createFireworks(
                        position.x, position.y, position.z,
                        velocity.x, velocity.y, velocity.z,
                        explosions
                );
            }
        }
    }

    private static void removeExpired(String dimension, String timeline, long newestTime) {
        Map<String, Map<Long, List<AuxiliaryEvent>>> dimensionEvents = events.get(dimension);
        if (dimensionEvents == null || RewindEngine.maxSaveTime < 0) {
            return;
        }
        Map<Long, List<AuxiliaryEvent>> timelineEvents = dimensionEvents.get(timeline);
        if (timelineEvents == null) {
            return;
        }
        long minimumTime = newestTime - Math.max(0, RewindEngine.maxSaveTime);
        timelineEvents.keySet().removeIf(time -> time < minimumTime);
    }
}
