package com.infiniteplay.temporaldisjunction.sound;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.packets.RewindOneShotSoundS2CPacket;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;

public final class ServerSoundTimeline {
    private static final String GLOBAL_TIMELINE = "<global>";
    private static final ConcurrentMap<String, ConcurrentMap<String, ConcurrentMap<Long, List<RewindSoundEvent>>>> events =
            new ConcurrentHashMap<>();
    private static final ConcurrentMap<String, Set<UUID>> replayedByRegion = new ConcurrentHashMap<>();
    private static final ConcurrentMap<SoundFingerprint, Long> recentFingerprints = new ConcurrentHashMap<>();

    public static final LongAdder capturedOneShots = new LongAdder();
    public static final LongAdder deduplicatedEvents = new LongAdder();
    public static final LongAdder replayedEvents = new LongAdder();
    public static final LongAdder replayPackets = new LongAdder();

    private ServerSoundTimeline() {
    }

    public static void capture(
            ServerLevel level,
            Entity sourceEntity,
            Entity anchorEntity,
            Vec3 position,
            Holder<SoundEvent> sound,
            SoundSource source,
            float volume,
            float pitch,
            long seed
    ) {
        if (RewindEngine.isReplaying() || RewindEngine.maxSaveTime < 0) {
            return;
        }

        Identifier soundId = sound.value().location();
        if (!SoundCapturePolicy.shouldCapture(soundId, source)) {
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
        UUID entityId = anchorEntity != null
                ? anchorEntity.getUUID()
                : sourceEntity == null ? null : sourceEntity.getUUID();
        SoundFingerprint fingerprint = SoundFingerprint.create(
                dimension, serverTick, soundId, seed, source, position, entityId
        );
        Long previous = recentFingerprints.putIfAbsent(fingerprint, serverTick);
        if (previous != null) {
            deduplicatedEvents.increment();
            return;
        }
        recentFingerprints.entrySet().removeIf(entry -> entry.getValue() < serverTick - 1L);

        RewindSoundEvent event = new RewindSoundEvent(
                UUID.randomUUID(),
                level.dimension(),
                new Vec3(position.x, position.y, position.z),
                soundId,
                source,
                volume,
                pitch,
                seed,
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
        capturedOneShots.increment();
        TemporalDisjunctionMod.LOGGER.info(
                "rewind_sound captured event={} sound={} region={} time={} position={}",
                event.eventId(), event.soundEventId(), timeline,
                event.regionTime(), event.position()
        );
        removeExpired(dimension, timeline, timelineTime);
    }

    public static void replayCrossing(String dimension, long regionTime, DisjunctionField region) {
        Map<String, ConcurrentMap<Long, List<RewindSoundEvent>>> dimensionEvents = events.get(dimension);
        if (dimensionEvents == null) {
            TemporalDisjunctionMod.LOGGER.debug(
                    "rewind_sound no_dimension_history region={} crossedTime={}",
                    region.id, regionTime
            );
            return;
        }
        List<RewindSoundEvent> crossed = new ArrayList<>();
        Map<Long, List<RewindSoundEvent>> regionEvents = dimensionEvents.get(region.id);
        Map<Long, List<RewindSoundEvent>> globalEvents = dimensionEvents.get(GLOBAL_TIMELINE);
        if (regionEvents != null && regionEvents.get(regionTime) != null) {
            crossed.addAll(List.copyOf(regionEvents.get(regionTime)));
        }
        if (globalEvents != null && globalEvents.get(regionTime) != null) {
            crossed.addAll(List.copyOf(globalEvents.get(regionTime)));
        }
        if (crossed.isEmpty()) {
            TemporalDisjunctionMod.LOGGER.debug(
                    "rewind_sound no_events region={} crossedTime={} regionTimes={} globalTimes={}",
                    region.id,
                    regionTime,
                    regionEvents == null ? Set.of() : regionEvents.keySet(),
                    globalEvents == null ? Set.of() : globalEvents.keySet()
            );
            return;
        }

        ServerLevel level = TemporalDisjunctionMod.instance.serverInstance.getLevel(crossed.getFirst().dimension());
        if (level == null) {
            return;
        }

        String regionKey = dimension + '\u0000' + region.id;
        Set<UUID> replayed = replayedByRegion.computeIfAbsent(regionKey, ignored -> ConcurrentHashMap.newKeySet());
        for (RewindSoundEvent event : crossed) {
            if (!region.contains(event.position()) || !replayed.add(event.eventId())) {
                continue;
            }
            RewindOneShotSoundS2CPacket packet = RewindOneShotSoundS2CPacket.reverse(event);
            double range = Math.max(16.0D, event.volume() * 16.0D);
            for (ServerPlayer player : level.players()) {
                if (player.position().distanceToSqr(event.position()) <= range * range) {
                    ServerPlayNetworking.send(player, packet);
                    replayPackets.increment();
                }
            }
            replayedEvents.increment();
            TemporalDisjunctionMod.LOGGER.info(
                    "rewind_sound replayed event={} sound={} region={} time={} packets={}",
                    event.eventId(), event.soundEventId(), region.id, regionTime, replayPackets.sum()
            );
        }
    }

    public static void clear() {
        events.clear();
        replayedByRegion.clear();
        recentFingerprints.clear();
    }

    private static void removeExpired(String dimension, String timeline, long newestTime) {
        Map<String, ConcurrentMap<Long, List<RewindSoundEvent>>> dimensionEvents = events.get(dimension);
        if (dimensionEvents == null || RewindEngine.maxSaveTime < 0) {
            return;
        }
        Map<Long, List<RewindSoundEvent>> timelineEvents = dimensionEvents.get(timeline);
        if (timelineEvents == null) {
            return;
        }
        long minimumTime = newestTime - RewindEngine.maxSaveTime;
        timelineEvents.keySet().removeIf(time -> time < minimumTime);
    }

    private record SoundFingerprint(
            String dimension,
            long serverTick,
            Identifier soundId,
            long seed,
            SoundSource source,
            long x,
            long y,
            long z,
            UUID entityId
    ) {
        private static SoundFingerprint create(
                String dimension,
                long serverTick,
                Identifier soundId,
                long seed,
                SoundSource source,
                Vec3 position,
                UUID entityId
        ) {
            return new SoundFingerprint(
                    dimension,
                    serverTick,
                    soundId,
                    seed,
                    source,
                    Math.round(position.x * 16.0D),
                    Math.round(position.y * 16.0D),
                    Math.round(position.z * 16.0D),
                    entityId
            );
        }
    }
}
