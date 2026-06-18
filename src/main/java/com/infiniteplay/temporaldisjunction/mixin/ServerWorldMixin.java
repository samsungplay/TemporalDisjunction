package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.*;
import com.infiniteplay.temporaldisjunction.sound.ServerSoundTimeline;
import com.infiniteplay.temporaldisjunction.sound.ServerLevelEventTimeline;
import com.infiniteplay.temporaldisjunction.sound.ServerAuxiliarySoundTimeline;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ExplosionParticleInfo;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.saveddata.WeatherData;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.WritableLevelData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.random.WeightedList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

@Mixin(ServerLevel.class)
public abstract class ServerWorldMixin extends Level{

    @Shadow @Final private MinecraftServer server;


    @Unique
    private final ConcurrentHashMap<ContainerEventKey, Integer> temporaldisjunction$containerEventData =
            new ConcurrentHashMap<>();

    @Unique
    private static final AtomicLong temporaldisjunction$explosionSoundSequence = new AtomicLong();



    @Shadow @Final public static IntProvider RAIN_DELAY;

    @Shadow @Final public static IntProvider RAIN_DURATION;

    @Shadow @Final private static IntProvider THUNDER_DELAY;

    @Shadow @Final public static IntProvider THUNDER_DURATION;

    protected ServerWorldMixin(WritableLevelData levelData, ResourceKey<Level> dimension, RegistryAccess registryAccess, Holder<DimensionType> dimensionTypeRegistration, boolean isClientSide, boolean isDebug, long biomeZoomSeed, int maxChainedNeighborUpdates) {
        super(levelData, dimension, registryAccess, dimensionTypeRegistration, isClientSide, isDebug, biomeZoomSeed, maxChainedNeighborUpdates);
    }

    @Shadow public abstract WeatherData getWeatherData();

    @Inject(method = "<init>", at = @At("TAIL"))
    private void temporaldisjunction$registerWorldBorder(
            MinecraftServer server, Executor executor, LevelStorageSource.LevelStorageAccess levelStorage, ServerLevelData levelData, ResourceKey dimension, LevelStem levelStem, boolean isDebug, long biomeZoomSeed, List customSpawners, boolean tickTime, CallbackInfo ci
    ) {
        WorldBorderMemoryTracker.register(temporaldisjunction$level());
    }

    @Inject(method = "playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V", at = @At("HEAD"))
    private void temporaldisjunction$capturePositionSound(
            Entity sourceEntity,
            double x,
            double y,
            double z,
            Holder<SoundEvent> sound,
            SoundSource source,
            float volume,
            float pitch,
            long seed,
            CallbackInfo ci
    ) {
        ServerSoundTimeline.capture(
                (ServerLevel) (Object) this,
                sourceEntity,
                null,
                new Vec3(x, y, z),
                sound,
                source,
                volume,
                pitch,
                seed
        );
    }

    @Inject(method = "playSeededSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V", at = @At("HEAD"))
    private void temporaldisjunction$captureEntitySound(
            Entity sourceEntity,
            Entity anchorEntity,
            Holder<SoundEvent> sound,
            SoundSource source,
            float volume,
            float pitch,
            long seed,
            CallbackInfo ci
    ) {
        ServerSoundTimeline.capture(
                (ServerLevel) (Object) this,
                sourceEntity,
                anchorEntity,
                anchorEntity.position(),
                sound,
                source,
                volume,
                pitch,
                seed
        );
    }

    @Inject(
            method = "explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/util/random/WeightedList;Lnet/minecraft/core/Holder;)V",
            at = @At("HEAD")
    )
    private void temporaldisjunction$captureExplosionSound(
            Entity sourceEntity,
            DamageSource damageSource,
            ExplosionDamageCalculator damageCalculator,
            double x,
            double y,
            double z,
            float radius,
            boolean fire,
            Level.ExplosionInteraction interaction,
            ParticleOptions smallParticle,
            ParticleOptions largeParticle,
            WeightedList<ExplosionParticleInfo> blockParticles,
            Holder<SoundEvent> explosionSound,
            CallbackInfo ci
    ) {
        ServerLevel level = (ServerLevel) (Object) this;
        long seed = temporaldisjunction$explosionSoundSeed(level, sourceEntity, x, y, z);
        RandomSource soundRandom = RandomSource.create(seed);
        float pitch = (1.0F + (soundRandom.nextFloat() - soundRandom.nextFloat()) * 0.2F) * 0.7F;
        ServerSoundTimeline.capture(
                level,
                sourceEntity,
                null,
                new Vec3(x, y, z),
                explosionSound,
                SoundSource.BLOCKS,
                4.0F,
                pitch,
                seed
        );
        ServerParticleTimeline.captureExplosion(
                level,
                temporaldisjunction$selectExplosionParticle(radius, interaction, smallParticle, largeParticle),
                new Vec3(x, y, z)
        );
    }

    @Unique
    private static long temporaldisjunction$explosionSoundSeed(
            ServerLevel level,
            Entity sourceEntity,
            double x,
            double y,
            double z
    ) {
        long seed = level.getGameTime();
        seed = seed * 31L + Double.doubleToLongBits(x);
        seed = seed * 31L + Double.doubleToLongBits(y);
        seed = seed * 31L + Double.doubleToLongBits(z);
        if (sourceEntity != null) {
            seed = seed * 31L + sourceEntity.getUUID().getMostSignificantBits();
            seed = seed * 31L + sourceEntity.getUUID().getLeastSignificantBits();
        }
        return seed * 31L + temporaldisjunction$explosionSoundSequence.getAndIncrement();
    }

    @Unique
    private ParticleOptions temporaldisjunction$selectExplosionParticle(
            float radius,
            Level.ExplosionInteraction interaction,
            ParticleOptions smallParticle,
            ParticleOptions largeParticle
    ) {
        boolean interactsWithBlocks = switch (interaction) {
            case NONE -> false;
            case MOB -> getGameRules().get(GameRules.MOB_GRIEFING);
            case BLOCK, TNT, TRIGGER -> true;
        };
        return radius < 2.0F || !interactsWithBlocks ? smallParticle : largeParticle;
    }

    @Inject(
            method = "sendParticles(Lnet/minecraft/core/particles/ParticleOptions;ZZDDDIDDDD)I",
            at = @At("HEAD")
    )
    private <T extends ParticleOptions> void temporaldisjunction$captureBroadcastParticles(
            T particle,
            boolean force,
            boolean alwaysShow,
            double x,
            double y,
            double z,
            int count,
            double offsetX,
            double offsetY,
            double offsetZ,
            double maxSpeed,
            CallbackInfoReturnable<Integer> cir
    ) {
        ServerParticleTimeline.captureBroadcast(
                temporaldisjunction$level(),
                particle,
                force,
                alwaysShow,
                new Vec3(x, y, z),
                count,
                offsetX,
                offsetY,
                offsetZ,
                maxSpeed
        );
    }

    @Inject(
            method = "sendParticles(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/particles/ParticleOptions;ZZDDDIDDDD)Z",
            at = @At("HEAD")
    )
    private <T extends ParticleOptions> void temporaldisjunction$captureTargetedParticles(
            ServerPlayer target,
            T particle,
            boolean force,
            boolean alwaysShow,
            double x,
            double y,
            double z,
            int count,
            double offsetX,
            double offsetY,
            double offsetZ,
            double maxSpeed,
            CallbackInfoReturnable<Boolean> cir
    ) {
        ServerParticleTimeline.captureTargeted(
                temporaldisjunction$level(),
                target,
                particle,
                force,
                alwaysShow,
                new Vec3(x, y, z),
                count,
                offsetX,
                offsetY,
                offsetZ,
                maxSpeed
        );
    }

    @Inject(method = "levelEvent(Lnet/minecraft/world/entity/Entity;ILnet/minecraft/core/BlockPos;I)V", at = @At("HEAD"))
    private void temporaldisjunction$captureLevelEvent(
            Entity sourceEntity,
            int eventId,
            BlockPos position,
            int data,
            CallbackInfo ci
    ) {
        ServerLevelEventTimeline.capture((ServerLevel) (Object) this, eventId, position, data, false);
    }

    @Inject(method = "globalLevelEvent(ILnet/minecraft/core/BlockPos;I)V", at = @At("HEAD"))
    private void temporaldisjunction$captureGlobalLevelEvent(
            int eventId,
            BlockPos position,
            int data,
            CallbackInfo ci
    ) {
        ServerLevelEventTimeline.capture((ServerLevel) (Object) this, eventId, position, data, true);
    }

    @Inject(method = "broadcastEntityEvent(Lnet/minecraft/world/entity/Entity;B)V", at = @At("HEAD"))
    private void temporaldisjunction$captureEntityAudioEvent(
            Entity entity,
            byte eventId,
            CallbackInfo ci
    ) {
        ServerAuxiliarySoundTimeline.captureEntityEvent((ServerLevel) (Object) this, entity, eventId);
    }

    @Shadow public abstract void tickNonPassenger(Entity entity);

    @Shadow public abstract LevelData.RespawnData getRespawnData();

    @Shadow public abstract void setRespawnData(LevelData.RespawnData respawnData);


    @Shadow
    public abstract GameRules getGameRules();

    @Inject(at = @At("HEAD"), method = "destroyBlockProgress")
    private void onSetBlockBreakingInfo(int entityId, BlockPos pos, int progress, CallbackInfo info) {
        ServerLevel level = temporaldisjunction$level();
        String dimension = temporaldisjunction$dimension();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(Vec3.atLowerCornerOf(pos), dimension);

        if (region == null || !region.isRewind) {
            long time = region == null ? level.getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.BLOCK_BREAKING_INFO,
                    level.dimension(),
                    pos,
                    progress
            );
            RewindEngine.remember(dimension, time, memory);
        }
    }

    @Inject(at = @At("HEAD"), method = "blockEvent", cancellable = true)
    private void temporaldisjunction$suppressBlockEventDuringRewind(BlockPos pos, Block block, int type, int data, CallbackInfo info) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atLowerCornerOf(pos),
                temporaldisjunction$dimension()
        );
        if (region != null && region.isRewind && block instanceof PistonBaseBlock) {
            info.cancel();
        }
    }

    @Inject(at = @At("TAIL"), method = "blockEvent")
    private void onBlockAnimationEvent(BlockPos pos, Block block, int type, int data, CallbackInfo info) {
        ServerLevel level = temporaldisjunction$level();
        String dimension = temporaldisjunction$dimension();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(Vec3.atLowerCornerOf(pos), dimension);
        int rewindData = data;

        if (temporaldisjunction$isContainerLidEvent(block, type)) {
            ContainerEventKey key = new ContainerEventKey(pos.immutable(), block);
            Integer previousData = temporaldisjunction$containerEventData.put(key, data);
            if (previousData != null) {
                rewindData = previousData;
            } else {
                rewindData = data > 0 ? data - 1 : 1;
            }
        }

        if (region == null || !region.isRewind) {
//            BlockState oldState = level.getBlockState(pos);
//            if (oldState.is(Blocks.PISTON)) {
//                ((IPistonBlock) oldState.getBlock()).setSticky(false);
//            }

            long time = region == null ? level.getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.BLOCK_ANIMATION,
                    level.dimension(),
                    pos,
                    block,
                    type,
                    rewindData
            );
            RewindEngine.remember(dimension, time, memory);
        }
    }

    @Unique
    private static boolean temporaldisjunction$isContainerLidEvent(Block block, int type) {
        return type == 1 && (block instanceof ChestBlock
                || block instanceof EnderChestBlock
                || block instanceof ShulkerBoxBlock);
    }

    @Unique
    private record ContainerEventKey(BlockPos pos, Block block) {
    }

    @Inject(at = @At("HEAD"), method = "setRespawnData")
    private void onSetSpawnPos(LevelData.RespawnData respawnData, CallbackInfo info) {
        if (RewindEngine.isReplaying()) {
            return;
        }

        ServerLevel level = temporaldisjunction$level();
        BlockPos pos = respawnData.pos();
        String dimension = temporaldisjunction$dimension();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(Vec3.atLowerCornerOf(pos), dimension);

        if (region == null || !region.isRewind) {
            long time = region == null ? level.getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.SET_WORLD_SPAWN,
                    level.dimension(),
                    pos,
                    getRespawnData()
            );
            RewindEngine.remember(dimension, time, memory);
        }
    }

    @Inject(at = @At("TAIL"), method = "addFreshEntity")
    private void onFreshEntitySpawn(Entity entity, CallbackInfoReturnable<Boolean> info) {
        snapshotEntitySpawn(entity, info.getReturnValueZ());
    }

    @Inject(at = @At("TAIL"), method = "addWithUUID")
    private void onUuidEntitySpawn(Entity entity, CallbackInfoReturnable<Boolean> info) {
        snapshotEntitySpawn(entity, info.getReturnValueZ());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/border/WorldBorder;tick()V")
    )
    private boolean modifyWorldBorderTick(WorldBorder worldBorder) {
        Vec3 center = new Vec3(worldBorder.getCenterX(), 0.0D, worldBorder.getCenterZ());
        return TemporalDisjunctionUnit.shouldTick(center, temporaldisjunction$dimension());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;advanceWeatherCycle()V")
    )
    private boolean modifyTickWeather(ServerLevel level) {
        tickRegionWeather(level);
        boolean shouldAdvanceGlobalWeather = SharedRegionClockManager.getClock(1.0f).shouldRun();
        if (shouldAdvanceGlobalWeather) {
            DisjunctionField.rememberGlobalWeather(level);
        }
        return shouldAdvanceGlobalWeather;
    }

    @Inject(method = "resetWeatherCycle", at = @At("HEAD"))
    private void temporaldisjunction$rememberGlobalWeatherBeforeSleepReset(CallbackInfo info) {
        DisjunctionField.rememberGlobalWeather(temporaldisjunction$level());
    }

    @ModifyExpressionValue(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/SleepStatus;areEnoughSleeping(I)Z")
    )
    private boolean modifyCanSkipNight(boolean original) {
        return original && SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @ModifyExpressionValue(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;", ordinal = 1)
    )
    private Object disableVanillaSleepTimeSkip(Object original) {
        return false;
    }

    @ModifyArgs(
            method = "wakeUpAllPlayers",
            at = @At(value = "INVOKE", target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V")
    )
    private void modifyWakeSleepingPlayers(Args args) {
        AtomicBoolean isWorldTimeUpdated = new AtomicBoolean(false);
        Consumer<ServerPlayer> consumer = player -> {
            ServerLevel level = temporaldisjunction$level();
            String dimension = temporaldisjunction$dimension();
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.position(), dimension);

            if ((Boolean) level.getGameRules().get(GameRules.ADVANCE_TIME)) {
                if (region == null) {
                    if (!isWorldTimeUpdated.get()) {
                        level.dimensionType().defaultClock().ifPresent(clock -> {
                            long timeOfDay = server.clockManager().getTotalTicks(clock);
                            for (ServerLevel clockLevel : server.getAllLevels()) {
                                if (clockLevel.dimensionType().defaultClock().filter(clock::equals).isPresent()) {
                                    DisjunctionField.rememberGlobalTime(clockLevel, timeOfDay);
                                }
                            }
                            server.clockManager().moveToTimeMarker(clock, ClockTimeMarkers.WAKE_UP_FROM_SLEEP);
                        });
                        isWorldTimeUpdated.set(true);
                    }
                } else if (!region.isRegionTimeUpdated) {
                    long nextDay = region.timeOfDay + 24000L;

                    if (!region.isRewind) {
                        MemoryBundle memory = new MemoryBundle(
                                MemoryBundle.MemoryType.TIME_SKIP,
                                level.dimension(),
                                region.timeOfDay,
                                region.id
                        );
                        RewindEngine.remember(dimension, region.time, memory);
                    }

                    region.timeOfDay = nextDay - nextDay % 24000L;
                    region.isRegionTimeUpdated = true;

                    if ((Boolean) level.getGameRules().get(GameRules.ADVANCE_WEATHER) && region.isRaining(level.dimensionType())) {
                        region.rememberWeather(level);
                        region.rainTime = 0;
                        region.isRaining = false;
                        region.thunderTime = 0;
                        region.isThundering = false;
                    }
                }
            }

            player.stopSleepInBed(false, false);
        };

        args.set(0, consumer);
        TemporalDisjunctionUnit.dimensionRegionsServerMap
                .getOrDefault(temporaldisjunction$dimension(), new ConcurrentHashMap<>())
                .values()
                .forEach(region -> region.isRegionTimeUpdated = false);
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;tickTime()V")
    )
    private boolean modifyTickTime(ServerLevel level) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @Inject(at = @At("TAIL"), method = "tick")
    private void temporaldisjunction$snapshotRegionScheduledTicks(BooleanSupplier shouldKeepTicking, CallbackInfo info) {
        ConcurrentHashMap<String, DisjunctionField> regions = TemporalDisjunctionUnit.dimensionRegionsServerMap.get(temporaldisjunction$dimension());
        if (regions == null || regions.isEmpty()) {
            return;
        }

        ServerLevel level = temporaldisjunction$level();
        for (DisjunctionField region : regions.values()) {
            if (!region.isRewind) {
                region.snapshotScheduledTicks(level);
            }
        }
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/dimension/end/EnderDragonFight;tick()V")
    )
    private boolean modifyEnderDragonFightTick(EnderDragonFight instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/entity/PersistentEntitySectionManager;tick()V")
    )
    private boolean modifyEntityManagerTick(PersistentEntitySectionManager<Entity> instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @Inject(at = @At("HEAD"), method = "tickNonPassenger", cancellable = true)
    private void modifyEntityTick(Entity entity, CallbackInfo info) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                entity.position(),
                entity.level().dimension().identifier().toString()
        );

        if (SharedRegionClockManager.getClock(0.5f).shouldRun() && (region == null || !region.isRewind)) {
            ((EntityEventAccessor) entity).trackEntityEvents(region);
        }

        if (entity instanceof Player && TemporalDisjunctionUnit.isPlayerImmune((Player) entity)) {
            if (!SharedRegionClockManager.getClock(1.0f).shouldRun()) {
                info.cancel();
            }
            return;
        }

        if (!(entity instanceof Player) && TemporalDisjunctionUnit.isEntityImmune(entity)) {
            if (!SharedRegionClockManager.getClock(1.0f).shouldRun()) {
                info.cancel();
            }
            return;
        }

        if (!TemporalDisjunctionUnit.shouldTick(region)) {
            if (region != null && region.isRewind && entity instanceof LivingEntity
                    && SharedRegionClockManager.getClock(region.getTimeMultiplier()).shouldRun()) {
                ((ILivingEntity) entity).invokeTickStatusEffects();
            }
            info.cancel();
        }
    }

    @Inject(at = @At("HEAD"), method = "tickPrecipitation", cancellable = true)
    private void onTickPrecipitationStart(BlockPos pos, CallbackInfo info) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOfIgnoreY(
                Vec3.atLowerCornerOf(pos),
                temporaldisjunction$dimension()
        );
        snowRegion.set(region);
        if (!TemporalDisjunctionUnit.shouldTick(region)) {
            snowRegion.remove();
            info.cancel();
        }
    }

    @ModifyExpressionValue(
            method = "tickPrecipitation",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z")
    )
    private boolean modifyIsRaining(boolean original) {
        DisjunctionField region = snowRegion.get();
        return region != null ? region.isRaining(temporaldisjunction$level().dimensionType()) : original;
    }

    @WrapWithCondition(
            method = "tickPrecipitation",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;handlePrecipitation(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/biome/Biome$Precipitation;)V")
    )
    private boolean modifyPrecipitationTick(Block block, BlockState state, Level level, BlockPos pos, net.minecraft.world.level.biome.Biome.Precipitation precipitation) {
        return TemporalDisjunctionUnit.shouldTick(snowRegion.get());
    }

    @Inject(method = "tickPrecipitation", at = @At("RETURN"))
    private void onTickPrecipitationEnd(BlockPos pos, CallbackInfo ci) {
        snowRegion.remove();
    }

    @WrapWithCondition(
            method = "tickChunk",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V")
    )
    private boolean modifyBlockRandomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        return TemporalDisjunctionUnit.shouldTick(Vec3.atLowerCornerOf(pos), temporaldisjunction$dimension());
    }

    @WrapWithCondition(
            method = "tickChunk",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V")
    )
    private boolean modifyFluidRandomTick(FluidState state, ServerLevel level, BlockPos pos, RandomSource random) {
        return TemporalDisjunctionUnit.shouldTick(Vec3.atLowerCornerOf(pos), temporaldisjunction$dimension());
    }

    @ModifyExpressionValue(
            method = "tickThunder",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z")
    )
    private boolean modifyThunderIsRaining(boolean original) {
        return true;
    }

    @ModifyExpressionValue(
            method = "tickThunder",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isThundering()Z")
    )
    private boolean modifyIsThundering(boolean original) {
        return true;
    }

    @WrapOperation(
            method = "tickThunder",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRainingAt(Lnet/minecraft/core/BlockPos;)Z")
    )
    private boolean modifyHasRain(ServerLevel level, BlockPos pos, Operation<Boolean> original) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atLowerCornerOf(pos),
                temporaldisjunction$dimension()
        );
        boolean isThundering = region != null ? region.isThundering(level.dimensionType()) : level.isThundering();
        return isThundering && original.call(level, pos) && TemporalDisjunctionUnit.shouldTick(region);
    }

    @Inject(at = @At("HEAD"), method = "tickBlock", cancellable = true)
    private void modifyScheduledBlockTick(BlockPos pos, Block block, CallbackInfo info) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atLowerCornerOf(pos),
                temporaldisjunction$dimension()
        );
        if (region != null) {
            region.removeOrderedTick(pos, block);
            if (region.isRewind) {
                info.cancel();
            }
        }
    }

    @Inject(at = @At("HEAD"), method = "tickFluid", cancellable = true)
    private void modifyScheduledFluidTick(BlockPos pos, Fluid fluid, CallbackInfo info) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atLowerCornerOf(pos),
                temporaldisjunction$dimension()
        );
        if (region != null) {
            region.removeOrderedTick(pos, fluid);
            if (region.isRewind) {
                info.cancel();
            }
        }
    }

    @Unique
    private final ThreadLocal<DisjunctionField> snowRegion = new ThreadLocal<>();

    @Unique
    private void snapshotEntitySpawn(Entity entity, boolean added) {
        if (!added || entity.getType() == EntityType.PLAYER) {
            return;
        }

        String dimension = entity.level().dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.position(), dimension);

        if (region == null || !region.isRewind) {
            long time = region == null ? entity.level().getGameTime() : region.time;
            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.ENTITY_SPAWN,
                    entity.getUUID(),
                    entity.level().dimension(),
                    entity.position()
            );
            RewindEngine.remember(dimension, time, memory);
        }
    }

    @Unique
    private void tickRegionWeather(ServerLevel level) {
        String dimension = temporaldisjunction$dimension();
        TemporalDisjunctionUnit.dimensionRegionsServerMap.putIfAbsent(dimension, new ConcurrentHashMap<>());

        for (DisjunctionField region : TemporalDisjunctionUnit.dimensionRegionsServerMap.get(dimension).values()) {
            initializeRegionWeather(region);

            if (!region.isRewind && SharedRegionClockManager.getClock(region.getTimeMultiplier()).shouldRun()) {
                boolean wasRaining = region.isRaining(level.dimensionType());
                region.rememberWeather(level);
                advanceRegionWeather(region, level);
                sendRegionWeatherChanges(region, level, wasRaining);
            }
        }
    }

    @Unique
    private void initializeRegionWeather(DisjunctionField region) {
        if (region.isWeatherTimeInitialized) {
            return;
        }

        WeatherData weather = getWeatherData();
        region.clearWeatherTime = weather.getClearWeatherTime();
        region.rainTime = weather.getRainTime();
        region.thunderTime = weather.getThunderTime();
        region.isRaining = weather.isRaining();
        region.isThundering = weather.isThundering();
        region.thunderGradientPrev = this.getThunderLevel(0.0F);
        region.thunderGradient = this.getThunderLevel(1.0F);
        region.rainGradientPrev = this.getRainLevel(0.0F);
        region.rainGradient = this.getRainLevel(1.0F);
        region.isWeatherTimeInitialized = true;
    }

    @Unique
    private void advanceRegionWeather(DisjunctionField region, ServerLevel level) {
        if (!temporaldisjunction$canHaveWeather(level)) {
            return;
        }

        if ((Boolean) level.getGameRules().get(GameRules.ADVANCE_WEATHER)) {
            int clear = region.clearWeatherTime;
            int thunder = region.thunderTime;
            int rain = region.rainTime;
            boolean thundering = region.isThundering;
            boolean raining = region.isRaining;

            if (clear > 0) {
                clear--;
                thunder = thundering ? 0 : 1;
                rain = raining ? 0 : 1;
                thundering = false;
                raining = false;
            } else {
                if (thunder > 0) {
                    thunder--;
                    if (thunder == 0) {
                        thundering = !thundering;
                    }
                } else if (thundering) {
                    thunder = THUNDER_DURATION.sample(this.random);
                } else {
                    thunder = THUNDER_DELAY.sample(this.random);
                }

                if (rain > 0) {
                    rain--;
                    if (rain == 0) {
                        raining = !raining;
                    }
                } else if (raining) {
                    rain = RAIN_DURATION.sample(this.random);
                } else {
                    rain = RAIN_DELAY.sample(this.random);
                }
            }

            region.clearWeatherTime = clear;
            region.thunderTime = thunder;
            region.rainTime = rain;
            region.isThundering = thundering;
            region.isRaining = raining;
        }

        region.thunderGradientPrev = region.thunderGradient;
        region.thunderGradient = Mth.clamp(region.thunderGradient + (region.isThundering ? 0.01F : -0.01F), 0.0F, 1.0F);
        region.rainGradientPrev = region.rainGradient;
        region.rainGradient = Mth.clamp(region.rainGradient + (region.isRaining ? 0.01F : -0.01F), 0.0F, 1.0F);
    }

    @Unique
    private void sendRegionWeatherChanges(DisjunctionField region, ServerLevel level, boolean wasRaining) {
        if (region.rainGradientPrev != region.rainGradient) {
            sendRegionWeatherPacket(region, level, ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, region.rainGradient);
        }

        if (region.thunderGradientPrev != region.thunderGradient) {
            sendRegionWeatherPacket(region, level, ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, region.thunderGradient);
        }

        if (wasRaining != region.isRaining(level.dimensionType())) {
            sendRegionWeatherPacket(
                    region,
                    level,
                    wasRaining ? ClientboundGameEventPacket.STOP_RAINING : ClientboundGameEventPacket.START_RAINING,
                    0.0F
            );
            sendRegionWeatherPacket(region, level, ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, region.rainGradient);
            sendRegionWeatherPacket(region, level, ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, region.thunderGradient);
        }
    }

    @Unique
    private void sendRegionWeatherPacket(
            DisjunctionField region,
            ServerLevel level,
            ClientboundGameEventPacket.Type event,
            float value
    ) {
        ClientboundGameEventPacket packet = new ClientboundGameEventPacket(event, value);
        for (ServerPlayer player : level.players()) {
            if (region.contains(player.position())) {
                player.connection.send(packet);
            }
        }
    }

    @Unique
    private boolean temporaldisjunction$canHaveWeather(ServerLevel level) {
        return level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling();
    }

    @Unique
    private ServerLevel temporaldisjunction$level() {
        return (ServerLevel) (Object) this;
    }

    @Unique
    private String temporaldisjunction$dimension() {
        return temporaldisjunction$level().dimension().identifier().toString();
    }
}
