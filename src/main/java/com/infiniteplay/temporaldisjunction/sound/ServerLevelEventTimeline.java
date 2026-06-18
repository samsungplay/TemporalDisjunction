package com.infiniteplay.temporaldisjunction.sound;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.packets.RewindLevelEventS2CPacket;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;

public final class ServerLevelEventTimeline {
    private static final String GLOBAL_TIMELINE = "<global>";
    private static final ConcurrentMap<String, ConcurrentMap<String, ConcurrentMap<Long, List<RewindLevelEvent>>>> events =
            new ConcurrentHashMap<>();
    private static final ConcurrentMap<String, java.util.Set<UUID>> replayedByRegion = new ConcurrentHashMap<>();
    private static final ConcurrentMap<Fingerprint, Long> recentFingerprints = new ConcurrentHashMap<>();
    public static final LongAdder capturedEvents = new LongAdder();
    public static final LongAdder replayedEvents = new LongAdder();

    private ServerLevelEventTimeline() {
    }

    public static void capture(ServerLevel level, int eventId, BlockPos position, int data, boolean global) {
        if (eventId == net.minecraft.world.level.block.LevelEvent.SOUND_PLAY_JUKEBOX_SONG
                || eventId == net.minecraft.world.level.block.LevelEvent.SOUND_STOP_JUKEBOX_SONG) {
            ServerSoundSessionTimeline.handleJukeboxEvent(level, eventId, position, data);
            return;
        }
        if (RewindEngine.isReplaying() || RewindEngine.maxSaveTime < 0) {
            return;
        }
        String dimension = level.dimension().identifier().toString();
        Vec3 center = Vec3.atCenterOf(position);
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(center, dimension);
        if (region != null && region.isRewind) {
            return;
        }
        String timeline = region == null ? GLOBAL_TIMELINE : region.id;
        long timelineTime = region == null ? level.getGameTime() : region.time;

        long tick = level.getGameTime();
        Fingerprint fingerprint = new Fingerprint(dimension, tick, eventId, position.immutable(), data, global);
        if (recentFingerprints.putIfAbsent(fingerprint, tick) != null) {
            return;
        }
        recentFingerprints.entrySet().removeIf(entry -> entry.getValue() < tick - 1L);

        RewindLevelEvent event = new RewindLevelEvent(
                UUID.randomUUID(),
                level.dimension(),
                position.immutable(),
                eventId,
                data,
                global,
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
        Map<String, ConcurrentMap<Long, List<RewindLevelEvent>>> dimensionEvents = events.get(dimension);
        if (dimensionEvents == null) {
            return;
        }
        List<RewindLevelEvent> crossed = new ArrayList<>();
        Map<Long, List<RewindLevelEvent>> regionEvents = dimensionEvents.get(region.id);
        Map<Long, List<RewindLevelEvent>> globalEvents = dimensionEvents.get(GLOBAL_TIMELINE);
        if (regionEvents != null && regionEvents.get(regionTime) != null) {
            crossed.addAll(List.copyOf(regionEvents.get(regionTime)));
        }
        if (globalEvents != null && globalEvents.get(regionTime) != null) {
            crossed.addAll(List.copyOf(globalEvents.get(regionTime)));
        }
        if (crossed.isEmpty()) {
            return;
        }

        String regionKey = dimension + '\u0000' + region.id;
        java.util.Set<UUID> replayed =
                replayedByRegion.computeIfAbsent(regionKey, ignored -> ConcurrentHashMap.newKeySet());
        for (RewindLevelEvent event : crossed) {
            if (!region.contains(Vec3.atCenterOf(event.position())) || !replayed.add(event.eventId())) {
                continue;
            }
            ServerLevel level = TemporalDisjunctionMod.instance.serverInstance.getLevel(event.dimension());
            if (level == null) {
                continue;
            }
            RewindLevelEventS2CPacket packet = RewindLevelEventS2CPacket.from(event);
            for (ServerPlayer player : level.players()) {
                if (event.global()
                        || player.position().distanceToSqr(Vec3.atCenterOf(event.position())) <= 64.0D * 64.0D) {
                    ServerPlayNetworking.send(player, packet);
                }
            }
            replayedEvents.increment();
        }
    }

    public static void clear() {
        events.clear();
        replayedByRegion.clear();
        recentFingerprints.clear();
    }

    private static void removeExpired(String dimension, String timeline, long newestTime) {
        Map<String, ConcurrentMap<Long, List<RewindLevelEvent>>> dimensionEvents = events.get(dimension);
        if (dimensionEvents == null || RewindEngine.maxSaveTime < 0) {
            return;
        }
        Map<Long, List<RewindLevelEvent>> timelineEvents = dimensionEvents.get(timeline);
        if (timelineEvents == null) {
            return;
        }
        long minimumTime = newestTime - RewindEngine.maxSaveTime;
        timelineEvents.keySet().removeIf(time -> time < minimumTime);
    }

    private record Fingerprint(
            String dimension,
            long tick,
            int eventId,
            BlockPos position,
            int data,
            boolean global
    ) {
    }
}
