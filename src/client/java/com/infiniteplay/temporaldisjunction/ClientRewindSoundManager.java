package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.packets.RewindOneShotSoundS2CPacket;
import com.infiniteplay.temporaldisjunction.packets.RewindSoundSessionSeekS2CPacket;
import com.infiniteplay.temporaldisjunction.packets.RewindSoundSessionStartS2CPacket;
import com.infiniteplay.temporaldisjunction.sound.SoundAnchor;
import com.infiniteplay.temporaldisjunction.sound.SoundSessionType;
import com.infiniteplay.temporaldisjunction.mixin.client.ISoundManager;
import com.infiniteplay.temporaldisjunction.mixin.client.ISoundSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.Set;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class ClientRewindSoundManager {
    private static final Set<UUID> playedEvents = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, ActiveSession> activeSessions = new ConcurrentHashMap<>();
    private static final Set<UUID> pendingClockReseeks = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Integer> inactiveStreamTicks = new ConcurrentHashMap<>();
    public static final LongAdder playbackFailures = new LongAdder();
    public static final LongAdder missingReverseAssets = new LongAdder();

    private ClientRewindSoundManager() {
    }

    public static void playOneShot(Minecraft client, RewindOneShotSoundS2CPacket packet) {
        TemporalDisjunctionMod.LOGGER.info(
                "rewind_sound client_received event={} sound={} cacheReady={} position={}",
                packet.eventId(), packet.soundEventId(), ReverseSoundCache.isReady(), packet.position()
        );
        if (!playedEvents.add(packet.eventId()) || client.level == null) {
            return;
        }
        if (packet.direction() == RewindOneShotSoundS2CPacket.Direction.REVERSE
                && !ReverseSoundCache.isReady()) {
            missingReverseAssets.increment();
            playedEvents.remove(packet.eventId());
            TemporalDisjunctionMod.LOGGER.warn(
                    "rewind_sound dropped_cache_not_ready event={} sound={} preparing={}",
                    packet.eventId(), packet.soundEventId(), ReverseSoundCache.isPreparing()
            );
            return;
        }

        try {
            RewindOneShotSoundInstance sound = new RewindOneShotSoundInstance(
                    packet.soundEventId(),
                    packet.source(),
                    packet.volume(),
                    packet.pitch(),
                    packet.seed(),
                    packet.position().x,
                    packet.position().y,
                    packet.position().z
            );
            sound.resolve(client.getSoundManager());
            if (packet.direction() == RewindOneShotSoundS2CPacket.Direction.REVERSE
                    && (sound.getSound() == null
                    || ReverseSoundCache.get(sound.getSound().getPath()).isEmpty())) {
                missingReverseAssets.increment();
                TemporalDisjunctionMod.LOGGER.warn(
                        "rewind_sound missing_concrete_asset event={} sound={} concrete={}",
                        packet.eventId(), packet.soundEventId(),
                        sound.getSound() == null ? "<unresolved>" : sound.getSound().getPath()
                );
                return;
            }
            client.getSoundManager().play(sound);
            TemporalDisjunctionMod.LOGGER.info(
                    "rewind_sound client_play_requested event={} concrete={}",
                    packet.eventId(), sound.getSound().getPath()
            );
        } catch (RuntimeException exception) {
            playbackFailures.increment();
            TemporalDisjunctionMod.LOGGER.warn(
                    "Failed rewind sound playback event={} sound={}",
                    packet.eventId(),
                    packet.soundEventId(),
                    exception
            );
        }
    }

    public static void clear() {
        playedEvents.clear();
        Minecraft client = Minecraft.getInstance();
        activeSessions.values().forEach(session -> {
            if (session.sound != null) {
                client.getSoundManager().stop(session.sound);
            }
        });
        activeSessions.clear();
        pendingClockReseeks.clear();
        inactiveStreamTicks.clear();
    }

    public static void startSession(Minecraft client, RewindSoundSessionStartS2CPacket packet) {
        TemporalDisjunctionMod.LOGGER.info(
                "rewind_sound session_received id={} type={} sound={} reverse={} cacheReady={} position={}",
                packet.sessionId(), packet.sessionType(), packet.soundEventId(), packet.reverse(),
                ReverseSoundCache.isReady(), packet.anchor().position()
        );
        ActiveSession existing = activeSessions.get(packet.sessionId());
        if (existing != null) {
            if (existing.reverse == packet.reverse()
                    && existing.currentRegionTime == packet.currentRegionTime()) {
                seekSession(client, new RewindSoundSessionSeekS2CPacket(
                        packet.sessionId(), packet.anchor(), packet.volume(), packet.pitch(),
                        packet.currentRegionTime(), packet.reverse()
                ));
                return;
            }
            seekSession(
                    client,
                    new RewindSoundSessionSeekS2CPacket(
                            packet.sessionId(), packet.anchor(), packet.volume(), packet.pitch(),
                            packet.currentRegionTime(), packet.reverse()
                    ),
                    true
            );
            return;
        }
        if (packet.sessionType() == SoundSessionType.STREAM) {
            client.getSoundManager().stop(packet.soundEventId(), packet.source());
        }
        stopSession(client, packet.sessionId());
        ActiveSession session = new ActiveSession(
                packet.sessionId(), packet.sessionType(), packet.anchor(), packet.soundEventId(), packet.source(),
                packet.volume(), packet.pitch(), packet.seed(), packet.startRegionTime(),
                packet.currentRegionTime(), packet.globalTimeline(), packet.reverse(),
                playbackMultiplier(client.level, packet.anchor()), PlaybackState.PENDING_ASSET, null
        );
        activeSessions.put(packet.sessionId(), session);
        playSession(client, session);
    }

    public static void stopSession(Minecraft client, UUID sessionId) {
        ActiveSession session = activeSessions.remove(sessionId);
        pendingClockReseeks.remove(sessionId);
        inactiveStreamTicks.remove(sessionId);
        if (session != null && session.sound != null) {
            client.getSoundManager().stop(session.sound);
        }
    }

    public static void seekSession(Minecraft client, RewindSoundSessionSeekS2CPacket packet) {
        seekSession(client, packet, false);
    }

    private static void seekSession(
            Minecraft client,
            RewindSoundSessionSeekS2CPacket packet,
            boolean forceStreamReseek
    ) {
        ActiveSession current = activeSessions.get(packet.sessionId());
        if (current == null) {
            return;
        }
        float multiplier = playbackMultiplier(client.level, packet.anchor());
        boolean requiresStreamReseek = current.type == SoundSessionType.STREAM
                && (current.reverse != packet.reverse() || forceStreamReseek);
        if (current.reverse == packet.reverse() && !requiresStreamReseek) {
            if (current.sound != null) {
                current.sound.updateVolumeAndPitch(
                        packet.volume(),
                        packet.pitch() * multiplier
                );
                Vec3 position = resolvePosition(client.level, packet.anchor());
                if (position != null) {
                    current.sound.updatePosition(position.x, position.y, position.z);
                }
                updateChannel(client, current.sound, packet.volume(), packet.pitch() * multiplier);
            }
            activeSessions.put(packet.sessionId(), new ActiveSession(
                current.sessionId, current.type, packet.anchor(), current.soundEventId, current.source,
                packet.volume(), packet.pitch(), current.seed, current.startRegionTime,
                packet.currentRegionTime(), current.globalTimeline, current.reverse, multiplier,
                current.state, current.sound
            ));
            return;
        }
        if (current.sound != null) {
            client.getSoundManager().stop(current.sound);
        }
        ActiveSession updated = new ActiveSession(
                current.sessionId, current.type, packet.anchor(), current.soundEventId, current.source,
                packet.volume(), packet.pitch(), current.seed, current.startRegionTime,
                packet.currentRegionTime(), current.globalTimeline, packet.reverse(), multiplier,
                PlaybackState.PENDING_ASSET, null
        );
        activeSessions.put(updated.sessionId, updated);
        playSession(client, updated);
    }

    public static void onRegionChanged(DisjunctionField region) {
        Minecraft client = Minecraft.getInstance();
        for (ActiveSession session : List.copyOf(activeSessions.values())) {
            Vec3 position = resolvePosition(client.level, session.anchor);
            if (position == null || !region.contains(position)) {
                continue;
            }
            float multiplier = Math.max(0.01F, region.getTimeMultiplier());
            boolean directionChanged = session.reverse != region.isRewind;
            boolean multiplierChanged = Math.abs(session.playbackMultiplier - multiplier) > 0.0001F;
            if (!directionChanged && !multiplierChanged) {
                continue;
            }
            if (directionChanged) {
                if (region.id != null) {
                    pendingClockReseeks.add(session.sessionId);
                    continue;
                }
            }
            seekSession(client, new RewindSoundSessionSeekS2CPacket(
                    session.sessionId, session.anchor, session.volume, session.pitch,
                    region.time, region.isRewind
            ));
        }
    }

    public static void onRegionClockUpdated(DisjunctionField region) {
        Minecraft client = Minecraft.getInstance();
        for (UUID sessionId : Set.copyOf(pendingClockReseeks)) {
            ActiveSession session = activeSessions.get(sessionId);
            if (session == null) {
                pendingClockReseeks.remove(sessionId);
                continue;
            }
            Vec3 position = resolvePosition(client.level, session.anchor);
            if (position == null || !region.contains(position)) {
                continue;
            }
            pendingClockReseeks.remove(sessionId);
            seekSession(
                    client,
                    new RewindSoundSessionSeekS2CPacket(
                            session.sessionId, session.anchor, session.volume, session.pitch,
                            region.time, region.isRewind
                    ),
                    true
            );
        }
    }

    public static void tick(Minecraft client) {
        ClientLevel level = client.level;
        if (level == null) {
            return;
        }
        for (ActiveSession session : activeSessions.values()) {
            Vec3 position = resolvePosition(level, session.anchor);
            if (position == null) {
                if (session.anchor.type() == SoundAnchor.Type.ENTITY_UUID) {
                    stopSession(client, session.sessionId);
                }
                continue;
            }
            if (session.sound != null) {
                session.sound.updatePosition(position.x, position.y, position.z);
            }
            if (session.type != SoundSessionType.STREAM) {
                continue;
            }
            if (session.sound == null) {
                int inactiveTicks = inactiveStreamTicks.merge(session.sessionId, 1, Integer::sum);
                if (inactiveTicks < 20) {
                    continue;
                }
                inactiveStreamTicks.remove(session.sessionId);
                DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(position);
                long currentTime = region == null ? level.getGameTime() : region.time;
                boolean reverse = region != null && region.isRewind;
                seekSession(
                        client,
                        new RewindSoundSessionSeekS2CPacket(
                                session.sessionId, session.anchor, session.volume, session.pitch,
                                currentTime, reverse
                        ),
                        true
                );
                continue;
            }
            if (client.getSoundManager().isActive(session.sound)) {
                inactiveStreamTicks.remove(session.sessionId);
                continue;
            }
            int inactiveTicks = inactiveStreamTicks.merge(session.sessionId, 1, Integer::sum);
            if (inactiveTicks < 5) {
                continue;
            }
            inactiveStreamTicks.remove(session.sessionId);
            DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(position);
            long currentTime = region == null ? level.getGameTime() : region.time;
            boolean reverse = region != null && region.isRewind;
            TemporalDisjunctionMod.LOGGER.warn(
                    "rewind_sound recovering_inactive_stream id={} reverse={} time={}",
                    session.sessionId, reverse, currentTime
            );
            seekSession(
                    client,
                    new RewindSoundSessionSeekS2CPacket(
                            session.sessionId, session.anchor, session.volume, session.pitch,
                            currentTime, reverse
                    ),
                    true
            );
        }
    }

    private static void playSession(Minecraft client, ActiveSession session) {
        if (!ReverseSoundCache.isReady()) {
            missingReverseAssets.increment();
            TemporalDisjunctionMod.LOGGER.warn(
                    "rewind_sound session_cache_not_ready id={} type={} sound={}",
                    session.sessionId, session.type, session.soundEventId
            );
            return;
        }
        Vec3 position = resolvePosition(client.level, session.anchor);
        if (position == null) {
            position = session.anchor.position();
        }
        SessionSoundInstance sound = new SessionSoundInstance(
                session.sessionId, session.soundEventId, session.source, session.volume,
                session.pitch * session.playbackMultiplier,
                session.seed, position.x, position.y, position.z, session.reverse, 0L
        );
        sound.resolve(client.getSoundManager());
        if (sound.getSound() == null) {
            playbackFailures.increment();
            TemporalDisjunctionMod.LOGGER.warn(
                    "rewind_sound session_unresolved id={} type={} sound={}",
                    session.sessionId, session.type, session.soundEventId
            );
            return;
        }
        ReverseSoundCache.CacheEntry cache = ReverseSoundCache.getEntry(sound.getSound().getPath()).orElse(null);
        if (cache == null || cache.durationFrames() <= 0L) {
            missingReverseAssets.increment();
            TemporalDisjunctionMod.LOGGER.warn(
                    "rewind_sound session_missing_asset id={} type={} sound={} concrete={}",
                    session.sessionId, session.type, session.soundEventId, sound.getSound().getPath()
            );
            return;
        }
        long elapsedTicks = Math.max(0L, Math.abs(session.currentRegionTime - session.startRegionTime));
        double framesPerTick = cache.sampleRate() / 20.0D;
        long phase = Math.floorMod((long) (elapsedTicks * framesPerTick * Math.max(0.01F, session.pitch)),
                cache.durationFrames());
        long offset = session.reverse
                ? Math.floorMod(cache.durationFrames() - phase, cache.durationFrames())
                : phase;
        SessionSoundInstance phasedSound = new SessionSoundInstance(
                session.sessionId, session.soundEventId, session.source, session.volume,
                session.pitch * session.playbackMultiplier,
                session.seed, position.x, position.y, position.z, session.reverse, offset
        );
        activeSessions.put(session.sessionId, session.withSound(
                phasedSound,
                session.reverse ? PlaybackState.PLAYING_REVERSE : PlaybackState.PLAYING_FORWARD
        ));
        client.getSoundManager().play(phasedSound);
        TemporalDisjunctionMod.LOGGER.info(
                "rewind_sound session_play_requested id={} type={} concrete={} reverse={} frameOffset={}",
                session.sessionId, session.type, sound.getSound().getPath(), session.reverse, offset
        );
    }

    private static Vec3 resolvePosition(ClientLevel level, SoundAnchor anchor) {
        if (level == null) {
            return anchor.position();
        }
        if (anchor.type() == SoundAnchor.Type.ENTITY_UUID) {
            for (var entity : level.entitiesForRendering()) {
                if (entity.getUUID().equals(anchor.entityId())) {
                    return entity.position();
                }
            }
            return null;
        }
        return anchor.position();
    }

    private static float playbackMultiplier(ClientLevel level, SoundAnchor anchor) {
        Vec3 position = resolvePosition(level, anchor);
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(
                position == null ? anchor.position() : position
        );
        return region == null ? 1.0F : Math.max(0.01F, region.getTimeMultiplier());
    }

    public static boolean isCurrentPlayback(SessionSoundInstance sound) {
        ActiveSession session = activeSessions.get(sound.sessionId());
        return session != null && session.sound == sound;
    }

    private static void updateChannel(
            Minecraft client,
            SessionSoundInstance sound,
            float volume,
            float pitch
    ) {
        var soundEngine = ((ISoundManager) client.getSoundManager()).getSoundSystem();
        ChannelAccess.ChannelHandle handle = ((ISoundSystem) soundEngine).getSources().get(sound);
        if (handle != null) {
            handle.execute(source -> {
                if (!isCurrentPlayback(sound)) {
                    return;
                }
                source.setVolume(volume);
                source.setPitch(pitch);
            });
        }
    }

    private record ActiveSession(
            UUID sessionId,
            SoundSessionType type,
            SoundAnchor anchor,
            net.minecraft.resources.Identifier soundEventId,
            net.minecraft.sounds.SoundSource source,
            float volume,
            float pitch,
            long seed,
            long startRegionTime,
            long currentRegionTime,
            boolean globalTimeline,
            boolean reverse,
            float playbackMultiplier,
            PlaybackState state,
            SessionSoundInstance sound
    ) {
        private ActiveSession withSound(SessionSoundInstance value, PlaybackState newState) {
            return new ActiveSession(
                    sessionId, type, anchor, soundEventId, source, volume, pitch, seed,
                    startRegionTime, currentRegionTime, globalTimeline, reverse, playbackMultiplier,
                    newState, value
            );
        }
    }

    public enum PlaybackState {
        PENDING_ASSET,
        PLAYING_FORWARD,
        PLAYING_REVERSE,
        PAUSED,
        STOPPED
    }

}
