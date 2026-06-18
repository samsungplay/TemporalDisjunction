package com.infiniteplay.temporaldisjunction;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;

public final class ServerParticleTimeline {
    private static final String GLOBAL_TIMELINE = "<global>";
    private static final ConcurrentMap<String, ConcurrentMap<String, ConcurrentMap<Long, List<RewindParticleEvent>>>> events =
            new ConcurrentHashMap<>();
    private static final ConcurrentMap<String, Set<UUID>> replayedByRegion = new ConcurrentHashMap<>();
    private static final ConcurrentMap<ParticleFingerprint, Long> recentFingerprints = new ConcurrentHashMap<>();

    public static final LongAdder capturedEvents = new LongAdder();
    public static final LongAdder deduplicatedEvents = new LongAdder();
    public static final LongAdder replayedEvents = new LongAdder();

    private ServerParticleTimeline() {
    }

    public static void captureBroadcast(
            ServerLevel level,
            ParticleOptions particle,
            boolean force,
            boolean alwaysShow,
            Vec3 position,
            int count,
            double offsetX,
            double offsetY,
            double offsetZ,
            double maxSpeed
    ) {
        capture(
                level,
                particle,
                force,
                alwaysShow,
                position,
                count,
                offsetX,
                offsetY,
                offsetZ,
                maxSpeed,
                null,
                RewindParticleEvent.Kind.BROADCAST
        );
    }

    public static void captureTargeted(
            ServerLevel level,
            ServerPlayer target,
            ParticleOptions particle,
            boolean force,
            boolean alwaysShow,
            Vec3 position,
            int count,
            double offsetX,
            double offsetY,
            double offsetZ,
            double maxSpeed
    ) {
        capture(
                level,
                particle,
                force,
                alwaysShow,
                position,
                count,
                offsetX,
                offsetY,
                offsetZ,
                maxSpeed,
                target.getUUID(),
                RewindParticleEvent.Kind.TARGETED
        );
    }

    public static void captureExplosion(
            ServerLevel level,
            ParticleOptions particle,
            Vec3 position
    ) {
        capture(
                level,
                particle,
                true,
                false,
                position,
                1,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                null,
                RewindParticleEvent.Kind.EXPLOSION
        );
    }

    private static void capture(
            ServerLevel level,
            ParticleOptions particle,
            boolean force,
            boolean alwaysShow,
            Vec3 position,
            int count,
            double offsetX,
            double offsetY,
            double offsetZ,
            double maxSpeed,
            UUID targetPlayer,
            RewindParticleEvent.Kind kind
    ) {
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
        long serverTick = level.getGameTime();

        ParticleFingerprint fingerprint = new ParticleFingerprint(
                dimension,
                serverTick,
                kind,
                quantize(position.x),
                quantize(position.y),
                quantize(position.z),
                particle.getType().hashCode(),
                force,
                alwaysShow,
                count,
                quantize(offsetX),
                quantize(offsetY),
                quantize(offsetZ),
                quantize(maxSpeed),
                targetPlayer
        );
        Long previous = recentFingerprints.putIfAbsent(fingerprint, serverTick);
        if (previous != null) {
            deduplicatedEvents.increment();
            return;
        }
        recentFingerprints.entrySet().removeIf(entry -> entry.getValue() < serverTick - 1L);

        RewindParticleEvent event = new RewindParticleEvent(
                UUID.randomUUID(),
                level.dimension(),
                new Vec3(position.x, position.y, position.z),
                particle,
                force,
                alwaysShow,
                count,
                offsetX,
                offsetY,
                offsetZ,
                maxSpeed,
                targetPlayer,
                kind,
                timelineTime
        );
        events.computeIfAbsent(dimension, ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(timeline, ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(timelineTime, ignored -> java.util.Collections.synchronizedList(new ArrayList<>()))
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

        capturedEvents.increment();
        removeExpired(dimension, timeline, timelineTime);
    }

    public static void replayCrossing(String dimension, long regionTime, DisjunctionField region) {
        Map<String, ConcurrentMap<Long, List<RewindParticleEvent>>> dimensionEvents = events.get(dimension);
        if (dimensionEvents == null) {
            return;
        }

        List<RewindParticleEvent> crossed = new ArrayList<>();
        Map<Long, List<RewindParticleEvent>> regionEvents = dimensionEvents.get(region.id);
        Map<Long, List<RewindParticleEvent>> globalEvents = dimensionEvents.get(GLOBAL_TIMELINE);
        if (regionEvents != null && regionEvents.get(regionTime) != null) {
            crossed.addAll(List.copyOf(regionEvents.get(regionTime)));
        }
        if (globalEvents != null && globalEvents.get(regionTime) != null) {
            crossed.addAll(List.copyOf(globalEvents.get(regionTime)));
        }
        if (crossed.isEmpty()) {
            return;
        }

        ServerLevel level = TemporalDisjunctionMod.instance.serverInstance.getLevel(crossed.getFirst().dimension());
        if (level == null) {
            return;
        }

        String regionKey = dimension + '\u0000' + region.id;
        Set<UUID> replayed = replayedByRegion.computeIfAbsent(regionKey, ignored -> ConcurrentHashMap.newKeySet());
        for (RewindParticleEvent event : crossed) {
            if (!region.contains(event.position()) || !replayed.add(event.eventId())) {
                continue;
            }

            if (event.kind() == RewindParticleEvent.Kind.TARGETED) {
                ServerPlayer target = event.targetPlayer() == null
                        ? null
                        : TemporalDisjunctionMod.instance.serverInstance.getPlayerList().getPlayer(event.targetPlayer());
                if (target != null
                        && target.level().dimension().equals(event.dimension())
                        && region.contains(target.position())) {
                    level.sendParticles(
                            target,
                            event.particle(),
                            event.force(),
                            event.alwaysShow(),
                            event.position().x,
                            event.position().y,
                            event.position().z,
                            event.count(),
                            event.offsetX(),
                            event.offsetY(),
                            event.offsetZ(),
                            event.maxSpeed()
                    );
                    replayedEvents.increment();
                }
                continue;
            }

            level.sendParticles(
                    event.particle(),
                    event.force(),
                    event.alwaysShow(),
                    event.position().x,
                    event.position().y,
                    event.position().z,
                    event.count(),
                    event.offsetX(),
                    event.offsetY(),
                    event.offsetZ(),
                    event.maxSpeed()
            );
            replayedEvents.increment();
        }
    }

    public static void clear() {
        events.clear();
        replayedByRegion.clear();
        recentFingerprints.clear();
    }

    private static void removeExpired(String dimension, String timeline, long newestTime) {
        Map<String, ConcurrentMap<Long, List<RewindParticleEvent>>> dimensionEvents = events.get(dimension);
        if (dimensionEvents == null || RewindEngine.maxSaveTime < 0) {
            return;
        }
        Map<Long, List<RewindParticleEvent>> timelineEvents = dimensionEvents.get(timeline);
        if (timelineEvents == null) {
            return;
        }
        long minimumTime = newestTime - RewindEngine.maxSaveTime;
        timelineEvents.keySet().removeIf(time -> time < minimumTime);
    }

    private static long quantize(double value) {
        return Math.round(value * 1000.0D);
    }

    private record ParticleFingerprint(
            String dimension,
            long serverTick,
            RewindParticleEvent.Kind kind,
            long x,
            long y,
            long z,
            int particleHash,
            boolean force,
            boolean alwaysShow,
            int count,
            long offsetX,
            long offsetY,
            long offsetZ,
            long maxSpeed,
            UUID targetPlayer
    ) {
    }
}
