package com.infiniteplay.temporaldisjunction.sound;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.RewindEngine;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.packets.RewindSoundSessionSeekS2CPacket;
import com.infiniteplay.temporaldisjunction.packets.RewindSoundSessionStartS2CPacket;
import com.infiniteplay.temporaldisjunction.packets.RewindSoundSessionStopS2CPacket;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.LongAdder;
import java.util.stream.Stream;

public final class ServerSoundSessionTimeline {
    private static final String GLOBAL_TIMELINE = "<global>";
    private static final Map<String, RewindSoundSession> activeByProviderKey = new ConcurrentHashMap<>();
    private static final Map<UUID, RewindSoundSession> sessionsById = new ConcurrentHashMap<>();
    private static final Map<String, Map<String, Map<Long, List<Transition>>>> transitions =
            new ConcurrentHashMap<>();
    private static final List<PersistentSoundProvider> providers = new CopyOnWriteArrayList<>();
    private static final Set<String> reverseAnnouncements = ConcurrentHashMap.newKeySet();

    public static final LongAdder startedSessions = new LongAdder();
    public static final LongAdder stoppedSessions = new LongAdder();
    public static final LongAdder updatedSessions = new LongAdder();

    static {
        registerProvider(ServerSoundSessionTimeline::collectBuiltInEntitySessions);
    }

    private ServerSoundSessionTimeline() {
    }

    public static void registerProvider(PersistentSoundProvider provider) {
        providers.add(provider);
    }

    public static void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            Map<String, DesiredSoundSession> collected = new HashMap<>();
            for (PersistentSoundProvider provider : providers) {
                provider.collect(level).forEach(session -> collected.put(session.providerKey(), session));
            }

            Map<String, DesiredSoundSession> desired = new HashMap<>();
            for (DesiredSoundSession session : collected.values()) {
                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                        session.anchor().position(), level.dimension().identifier().toString()
                );
                if (region != null && region.isRewind) {
                    continue;
                }
                if (region == null && session.type() != SoundSessionType.STREAM) {
                    continue;
                }
                desired.put(session.providerKey(), session);
                RewindSoundSession active = activeByProviderKey.get(session.providerKey());
                if (active == null || !active.soundEventId().equals(session.soundEventId())) {
                    if (active != null) {
                        stop(active.providerKey(), active.anchor().position());
                    }
                    start(level, region, session);
                } else {
                    update(active, session, region == null ? level.getGameTime() : region.time);
                }
            }

            for (RewindSoundSession active : List.copyOf(activeByProviderKey.values())) {
                if (!active.dimension().equals(level.dimension()) || desired.containsKey(active.providerKey())) {
                    continue;
                }
                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                        active.anchor().position(), active.dimension().identifier().toString()
                );
                if (active.type() == SoundSessionType.STREAM) {
                    if (region != null && region.isRewind) {
                        announceReverseIfNeeded(active, region);
                    } else {
                        clearReverseAnnouncement(active, region);
                    }
                    continue;
                }
                if (region != null && region.isRewind) {
                    announceReverseIfNeeded(active, region);
                    continue;
                }
                clearReverseAnnouncement(active, region);
                stop(active.providerKey(), active.anchor().position());
            }
        }
    }

    public static void handleJukeboxEvent(ServerLevel level, int eventId, BlockPos position, int data) {
        String key = "jukebox:" + level.dimension().identifier() + ":" + position.asLong();
        if (eventId == LevelEvent.SOUND_STOP_JUKEBOX_SONG) {
            stop(key, Vec3.atCenterOf(position));
            return;
        }
        if (eventId != LevelEvent.SOUND_PLAY_JUKEBOX_SONG) {
            return;
        }

        var songs = level.registryAccess().lookupOrThrow(Registries.JUKEBOX_SONG);
        songs.get(data).ifPresent(song -> {
            JukeboxSong value = song.value();
            DesiredSoundSession desired = new DesiredSoundSession(
                    key,
                    SoundSessionType.STREAM,
                    SoundAnchor.block(position),
                    value.soundEvent().value().location(),
                    SoundSource.RECORDS,
                    4.0F,
                    1.0F,
                    stableSeed(key)
            );
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                    desired.anchor().position(), level.dimension().identifier().toString()
            );
            if (region == null || !region.isRewind) {
                stop(key, desired.anchor().position());
                start(level, region, desired);
            }
        });
    }

    public static void replayCrossing(String dimension, String regionId, long regionTime) {
        Map<String, Map<Long, List<Transition>>> dimensionTransitions = transitions.get(dimension);
        if (dimensionTransitions == null) {
            return;
        }
        List<Transition> crossed = new ArrayList<>();
        Map<Long, List<Transition>> regionTransitions = dimensionTransitions.get(regionId);
        Map<Long, List<Transition>> globalTransitions = dimensionTransitions.get(GLOBAL_TIMELINE);
        if (regionTransitions != null && regionTransitions.get(regionTime) != null) {
            crossed.addAll(List.copyOf(regionTransitions.get(regionTime)));
        }
        if (globalTransitions != null && globalTransitions.get(regionTime) != null) {
            crossed.addAll(List.copyOf(globalTransitions.get(regionTime)));
        }
        if (crossed.isEmpty()) {
            return;
        }

        for (Transition transition : crossed.reversed()) {
            RewindSoundSession session = transition.session();
            if (transition.type() == TransitionType.STOP) {
                activeByProviderKey.put(session.providerKey(), session);
                if (GLOBAL_TIMELINE.equals(session.regionId()) && session.type() == SoundSessionType.STREAM) {
                    reverseAnnouncements.add(session.sessionId() + "\u0000" + regionId);
                }
                broadcast(session, RewindSoundSessionStartS2CPacket.of(session, regionTime, true));
            } else {
                activeByProviderKey.remove(session.providerKey());
                String prefix = session.sessionId() + "\u0000";
                reverseAnnouncements.removeIf(key -> key.startsWith(prefix));
                broadcast(session, new RewindSoundSessionStopS2CPacket(session.sessionId()));
            }
        }
    }

    public static void sync(ServerPlayer player) {
        for (RewindSoundSession session : activeByProviderKey.values()) {
            if (!session.dimension().equals(player.level().dimension())) {
                continue;
            }
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                    session.anchor().position(), session.dimension().identifier().toString()
            );
            long currentTime = region == null ? player.level().getGameTime() : region.time;
            ServerPlayNetworking.send(
                    player,
                    RewindSoundSessionStartS2CPacket.of(session, currentTime, region != null && region.isRewind)
            );
        }
    }

    public static void clear() {
        activeByProviderKey.clear();
        sessionsById.clear();
        transitions.clear();
        reverseAnnouncements.clear();
    }

    private static void start(ServerLevel level, DisjunctionField region, DesiredSoundSession desired) {
        String timeline = region == null ? GLOBAL_TIMELINE : region.id;
        long time = region == null ? level.getGameTime() : region.time;
        RewindSoundSession session = new RewindSoundSession(
                UUID.randomUUID(), desired.providerKey(), desired.type(), level.dimension(), timeline,
                desired.anchor(), desired.soundEventId(), desired.source(), desired.volume(), desired.pitch(),
                desired.seed(), time, null
        );
        activeByProviderKey.put(session.providerKey(), session);
        sessionsById.put(session.sessionId(), session);
        rememberTransition(session, time, TransitionType.START);
        if (!(GLOBAL_TIMELINE.equals(timeline) && session.type() == SoundSessionType.STREAM)) {
            broadcast(session, RewindSoundSessionStartS2CPacket.of(session, time, false));
        }
        com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod.LOGGER.info(
                "rewind_sound session_started id={} type={} sound={} timeline={} time={} position={}",
                session.sessionId(), session.type(), session.soundEventId(), timeline, time, session.anchor().position()
        );
        startedSessions.increment();
    }

    private static void stop(String providerKey, Vec3 position) {
        RewindSoundSession active = activeByProviderKey.remove(providerKey);
        if (active == null) {
            return;
        }
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                position, active.dimension().identifier().toString()
        );
        long time = region == null
                ? levelTime(active)
                : region.time;
        RewindSoundSession stopped = active.stopped(time);
        sessionsById.put(stopped.sessionId(), stopped);
        rememberTransition(stopped, time, TransitionType.STOP);
        broadcast(stopped, new RewindSoundSessionStopS2CPacket(stopped.sessionId()));
        com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod.LOGGER.info(
                "rewind_sound session_stopped id={} type={} sound={} timeline={} time={}",
                stopped.sessionId(), stopped.type(), stopped.soundEventId(), stopped.regionId(), time
        );
        stoppedSessions.increment();
    }

    private static void announceReverseIfNeeded(RewindSoundSession session, DisjunctionField region) {
        if (!GLOBAL_TIMELINE.equals(session.regionId()) || session.type() != SoundSessionType.STREAM) {
            return;
        }
        String key = session.sessionId() + "\u0000" + region.id;
        if (reverseAnnouncements.add(key)) {
            broadcast(session, RewindSoundSessionStartS2CPacket.of(session, region.time, true));
            com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod.LOGGER.info(
                    "rewind_sound session_reverse_announced id={} type={} sound={} region={} time={}",
                    session.sessionId(), session.type(), session.soundEventId(), region.id, region.time
            );
        }
    }

    private static void clearReverseAnnouncement(RewindSoundSession session, DisjunctionField region) {
        if (!GLOBAL_TIMELINE.equals(session.regionId()) || session.type() != SoundSessionType.STREAM) {
            return;
        }
        String prefix = session.sessionId() + "\u0000";
        boolean announced = reverseAnnouncements.removeIf(key -> key.startsWith(prefix));
        if (announced) {
            long currentTime = GLOBAL_TIMELINE.equals(session.regionId())
                    ? levelTime(session)
                    : region == null ? levelTime(session) : region.time;
            broadcast(session, new RewindSoundSessionSeekS2CPacket(
                    session.sessionId(), session.anchor(), session.volume(), session.pitch(), currentTime, false
            ));
        }
    }

    private static long levelTime(RewindSoundSession session) {
        MinecraftServer server = com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod.instance.serverInstance;
        ServerLevel level = server == null ? null : server.getLevel(session.dimension());
        return level == null ? session.startRegionTime() : level.getGameTime();
    }

    private static void update(
            RewindSoundSession active,
            DesiredSoundSession desired,
            long currentRegionTime
    ) {
        boolean changed = Math.abs(active.volume() - desired.volume()) > 0.02F
                || Math.abs(active.pitch() - desired.pitch()) > 0.02F
                || active.anchor().type() != desired.anchor().type()
                || !java.util.Objects.equals(active.anchor().entityId(), desired.anchor().entityId())
                || !java.util.Objects.equals(active.anchor().blockPosition(), desired.anchor().blockPosition());
        if (!changed) {
            return;
        }
        RewindSoundSession updated = active.withUpdate(desired.anchor(), desired.volume(), desired.pitch());
        activeByProviderKey.put(updated.providerKey(), updated);
        sessionsById.put(updated.sessionId(), updated);
        broadcast(updated, new RewindSoundSessionSeekS2CPacket(
                updated.sessionId(), updated.anchor(), updated.volume(), updated.pitch(), currentRegionTime, false
        ));
        updatedSessions.increment();
    }

    private static void rememberTransition(
            RewindSoundSession session,
            long time,
            TransitionType type
    ) {
        transitions.computeIfAbsent(session.dimension().identifier().toString(), ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(session.regionId(), ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(time, ignored -> java.util.Collections.synchronizedList(new ArrayList<>()))
                .add(new Transition(type, session));
        Map<Long, List<Transition>> regionTransitions = transitions
                .get(session.dimension().identifier().toString())
                .get(session.regionId());
        long minimumTime = time - Math.max(0, RewindEngine.maxSaveTime);
        regionTransitions.keySet().removeIf(transitionTime -> transitionTime < minimumTime);
    }

    private static void broadcast(RewindSoundSession session, net.minecraft.network.protocol.common.custom.CustomPacketPayload packet) {
        MinecraftServer server = com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod.instance.serverInstance;
        ServerLevel level = server == null ? null : server.getLevel(session.dimension());
        if (level == null) {
            return;
        }
        double range = session.type() == SoundSessionType.STREAM ? 96.0D : 48.0D;
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(session.anchor().position()) <= range * range) {
                ServerPlayNetworking.send(player, packet);
            }
        }
    }

    private static Stream<DesiredSoundSession> collectBuiltInEntitySessions(ServerLevel level) {
        List<DesiredSoundSession> sessions = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity.isRemoved() || entity.isSilent()) {
                continue;
            }
            SoundAnchor anchor = SoundAnchor.entity(entity.getUUID(), entity.position());
            String baseKey = "entity:" + entity.getUUID() + ":";
            if (entity instanceof AbstractMinecart minecart) {
                float speed = (float) minecart.getDeltaMovement().horizontalDistance();
                sessions.add(new DesiredSoundSession(
                        baseKey + "minecart", SoundSessionType.LOOP, anchor,
                        SoundEvents.MINECART_RIDING.location(), SoundSource.NEUTRAL,
                        Math.min(0.7F, speed * 1.4F), Math.min(1.0F, Math.max(0.01F, speed * 2.0F)),
                        stableSeed(baseKey + "minecart")
                ));
            } else if (entity instanceof Bee bee) {
                float speed = (float) bee.getDeltaMovement().horizontalDistance();
                boolean angry = bee.isAngry();
                sessions.add(new DesiredSoundSession(
                        baseKey + "bee", SoundSessionType.LOOP, anchor,
                        (angry ? SoundEvents.BEE_LOOP_AGGRESSIVE : SoundEvents.BEE_LOOP).location(),
                        SoundSource.NEUTRAL, Math.min(1.2F, speed * 2.4F),
                        Math.max(bee.isBaby() ? 1.1F : 0.7F, Math.min(bee.isBaby() ? 1.5F : 1.1F, speed)),
                        stableSeed(baseKey + "bee")
                ));
            } else if (entity instanceof Guardian guardian && guardian.getTarget() != null) {
                float scale = guardian.getAttackAnimationScale(0.0F);
                sessions.add(new DesiredSoundSession(
                        baseKey + "guardian_attack", SoundSessionType.LOOP, anchor,
                        SoundEvents.GUARDIAN_ATTACK.location(), SoundSource.HOSTILE,
                        scale * scale, 0.7F + 0.5F * scale, stableSeed(baseKey + "guardian_attack")
                ));
            } else if (entity instanceof Sniffer sniffer && sniffer.canPlayDiggingSound() && sniffer.getTarget() == null) {
                sessions.add(new DesiredSoundSession(
                        baseKey + "sniffer_digging", SoundSessionType.LOOP, anchor,
                        SoundEvents.SNIFFER_DIGGING.location(), SoundSource.NEUTRAL,
                        1.0F, 1.0F, stableSeed(baseKey + "sniffer_digging")
                ));
            }
            if (entity instanceof LivingEntity living && living.isFallFlying()) {
                float speed = (float) Math.sqrt(living.getDeltaMovement().lengthSqr());
                sessions.add(new DesiredSoundSession(
                        baseKey + "elytra", SoundSessionType.LOOP, anchor,
                        SoundEvents.ELYTRA_FLYING.location(), SoundSource.PLAYERS,
                        Math.min(1.0F, speed / 2.0F), 1.0F, stableSeed(baseKey + "elytra")
                ));
            }
            if (entity instanceof HappyGhast happyGhast && !happyGhast.getPassengers().isEmpty()) {
                float speed = (float) happyGhast.getDeltaMovement().length();
                sessions.add(new DesiredSoundSession(
                        baseKey + "happy_ghast_riding", SoundSessionType.LOOP, anchor,
                        SoundEvents.HAPPY_GHAST_RIDING.location(), happyGhast.getSoundSource(),
                        Math.min(5.0F, speed * 5.0F), 1.0F, stableSeed(baseKey + "happy_ghast_riding")
                ));
            } else if (entity instanceof AbstractNautilus nautilus
                    && !nautilus.getPassengers().isEmpty()
                    && nautilus.isUnderWater()) {
                float speed = (float) nautilus.getDeltaMovement().length();
                sessions.add(new DesiredSoundSession(
                        baseKey + "nautilus_riding", SoundSessionType.LOOP, anchor,
                        SoundEvents.NAUTILUS_RIDING.location(), nautilus.getSoundSource(),
                        Math.min(5.0F, speed * 5.0F), 1.0F, stableSeed(baseKey + "nautilus_riding")
                ));
            }
        }
        return sessions.stream();
    }

    private static long stableSeed(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                .getMostSignificantBits();
    }

    private enum TransitionType {
        START,
        STOP
    }

    private record Transition(TransitionType type, RewindSoundSession session) {
    }
}
