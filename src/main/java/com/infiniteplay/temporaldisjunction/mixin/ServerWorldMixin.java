package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.*;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.boss.dragon.EnderDragonFight;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.network.packet.s2c.play.GameStateChangeS2CPacket;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerChunkManager;
import net.minecraft.server.world.ServerEntityManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.world.SleepManager;
import net.minecraft.util.math.*;
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.profiler.Profiler;
import net.minecraft.util.profiler.Profilers;
import net.minecraft.village.raid.RaidManager;
import net.minecraft.world.*;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.dimension.DimensionType;
import net.minecraft.world.level.ServerWorldProperties;
import net.minecraft.world.rule.GameRules;
import net.minecraft.world.tick.TickManager;
import net.minecraft.world.tick.WorldTickScheduler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import static com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit.getDisjunctionFieldOf;

@Mixin(ServerWorld.class)
public abstract class ServerWorldMixin extends World {


    @Shadow
    private boolean inBlockTick;

    @Shadow
    @Final
    private ServerWorldProperties worldProperties;

    @Shadow
    @Final
    private MinecraftServer server;

    @Shadow
    @Final
    private SleepManager sleepManager;

    @Shadow
    @Final
    private List<ServerPlayerEntity> players;

    protected ServerWorldMixin(MutableWorldProperties properties, RegistryKey<World> registryRef, DynamicRegistryManager registryManager, RegistryEntry<DimensionType> dimensionEntry, boolean isClient, boolean debugWorld, long seed, int maxChainedNeighborUpdates) {
        super(properties, registryRef, registryManager, dimensionEntry, isClient, debugWorld, seed, maxChainedNeighborUpdates);
    }


    @Shadow
    public abstract void setTimeOfDay(long timeOfDay);


    @Shadow
    protected abstract void resetWeather();

    @Shadow
    protected abstract void tickTime();


    @Shadow
    public @NotNull
    abstract MinecraftServer getServer();

    @Shadow
    @Final
    protected RaidManager raidManager;

    @Shadow
    protected abstract void processSyncedBlockEvents();

    @Shadow
    public abstract LongSet getForcedChunks();

    @Shadow
    public abstract void resetIdleTimeout();

    @Shadow
    private int idleTimeout;

    @Shadow
    @Final
    private @Nullable EnderDragonFight enderDragonFight;

    @Shadow
    @Final
    private EntityList entityList;


    @Shadow
    public abstract void tickEntity(Entity entity);

    @Shadow
    @Final
    private ServerEntityManager<Entity> entityManager;


    @Shadow
    @Final
    private WorldTickScheduler<Block> blockTickScheduler;

    @Shadow
    protected abstract void tickBlock(BlockPos pos, Block block);

    @Shadow
    @Final
    private WorldTickScheduler<Fluid> fluidTickScheduler;

    @Shadow
    protected abstract void tickFluid(BlockPos pos, Fluid fluid);

    @Shadow
    @Final
    private ServerChunkManager chunkManager;


    @Shadow
    protected abstract BlockPos getLightningPos(BlockPos pos);

    @Shadow
    public abstract TickManager getTickManager();

    @Shadow
    public abstract GameRules getGameRules();

    @Shadow
    @Final
    public static IntProvider THUNDER_WEATHER_DURATION_PROVIDER;

    @Shadow
    @Final
    private static IntProvider CLEAR_THUNDER_WEATHER_DURATION_PROVIDER;

    @Shadow
    @Final
    public static IntProvider RAIN_WEATHER_DURATION_PROVIDER;

    @Shadow
    @Final
    public static IntProvider CLEAR_WEATHER_DURATION_PROVIDER;

    @Shadow
    public abstract WorldProperties.SpawnPoint getSpawnPoint();

    @Inject(at = @At(value = "HEAD"), method = "setBlockBreakingInfo(ILnet/minecraft/util/math/BlockPos;I)V")
    private void onSetBlockBreakingInfo(int entityId, BlockPos pos, int progress, CallbackInfo info) {

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(), pos.getY(), pos.getZ()), this.getRegistryKey().getValue().toString());


        if (region == null || !region.isRewind) {
            long time = region == null ? this.getTime() : region.time;
            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.BLOCK_BREAKING_INFO, this.getRegistryKey(), pos, progress);
            RewindEngine.remember(this.getRegistryKey().getValue().toString(), time, memory);
        }
    }


    @Inject(at = @At(value = "TAIL"), method = "addSyncedBlockEvent(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;II)V")
    private void onBlockAnimationEvent(BlockPos pos, Block block, int type, int data, CallbackInfo info) {


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(), pos.getY(), pos.getZ()), this.getRegistryKey().getValue().toString());


        if ((region == null || !region.isRewind) && !this.isClient()) {

            BlockState oldState = getBlockState(pos);
            if (oldState.isOf(Blocks.PISTON)) {
                ((IPistonBlock) oldState.getBlock()).setSticky(false);

            }

            long time = region == null ? this.getTime() : region.time;
            //0,2 = piston open
            //1,2 = piston close
//


            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.BLOCK_ANIMATION, this.getRegistryKey(), pos, type, data);

            RewindEngine.remember(this.getRegistryKey().getValue().toString(), time, memory);


        }

    }


    @Inject(at = @At(value = "HEAD"), method = "onBlockStateChanged", cancellable = true)
    private void onPlaced(BlockPos pos, BlockState old, BlockState new_, CallbackInfo info) {


        String dimension = this.getRegistryKey().getValue().toString();

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(), pos.getY(), pos.getZ()), dimension);

        boolean ok = true;


        if ((region == null || !region.isRewind) && ok) {
            long time = region == null ? this.getTime() : region.time;


//                BlockState oldCopy = null;
//                try {
//                    oldCopy = BlockStateArgumentType.blockState().parse(new StringReader(BlockArgumentParser.stringifyBlockState(old))).getBlockState();
//                } catch (CommandSyntaxException e) {
//                    e.printStackTrace();
//                    System.exit(0);
//                }


            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.BLOCK_UPDATE, new BlockPos(pos.getX(), pos.getY(), pos.getZ()), old, this.getRegistryKey());

            RewindEngine.remember(dimension, time, memory);


//                //TemporalDisjunctionMod.LOGGER.info("block state set; old:" + old.getBlock() + "new:" + new_.getBlock() + "," + pos.toShortString());

//                this.addParticle(ParticleTypes.FLAME,pos.getX(),pos.getY(),pos.getZ(),0.1,0.1,0.1);

        }


    }


    @Inject(at = @At(value = "HEAD"), method = "setSpawnPoint")
    private void onSetSpawnPos(WorldProperties.SpawnPoint spawnPoint, CallbackInfo info) {
        //TemporalDisjunctionMod.LOGGER.info("set server spawn pos event   fired!");
        BlockPos pos = spawnPoint.getPos();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(), pos.getY(), pos.getZ()), this.getRegistryKey().getValue().toString());

        if (region == null || !region.isRewind) {
            long time = region == null ? this.getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.SET_WORLD_SPAWN, this.getRegistryKey(), pos, getSpawnPoint().globalPos(), getSpawnPoint().pitch(), getSpawnPoint().yaw());

            RewindEngine.remember(this.getRegistryKey().getValue().toString(), time, memory);


        }


    }

    @Inject(at = @At(value = "TAIL"), method = "addEntity(Lnet/minecraft/entity/Entity;)Z")
    private void onEntitySpawn(Entity entity, CallbackInfoReturnable<Boolean> info) {


        DisjunctionField region = getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());

        if ((region == null || !region.isRewind) && entity.getType() != EntityType.PLAYER) {


//                //TemporalDisjunctionMod.LOGGER.info("Entity spawn : " + entity.getType() + "," + entity.getUuid());
            long time = region == null ? entity.getEntityWorld().getTime() : region.time;

            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.ENTITY_SPAWN, entity.getUuid(), entity.getEntityWorld().getRegistryKey(), entity.getEntityPos());
            RewindEngine.remember(entity.getEntityWorld().getRegistryKey().getValue().toString(), time, memory);

        }

    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/border/WorldBorder;tick()V")
    )
    private boolean modifyWorldBorderTick(WorldBorder worldBorder) {
        Vec3d center = new Vec3d(worldBorder.getCenterX(), 0, worldBorder.getCenterZ());
        return TemporalDisjunctionUnit.shouldTick(center, this.getRegistryKey().getValue().toString());
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;tickWeather()V")
    )
    private boolean modifyTickWeather(ServerWorld world) {
        //tick region weathers
        int l;
        TemporalDisjunctionUnit.dimensionRegionsServerMap.putIfAbsent(this.getRegistryKey().getValue().toString(), new ConcurrentHashMap<>());
        for (DisjunctionField region : TemporalDisjunctionUnit.dimensionRegionsServerMap.get(this.getRegistryKey().getValue().toString()).values()) {

            if (!region.isWeatherTimeInitialized) {

                region.clearWeatherTime = this.worldProperties.getClearWeatherTime();
                region.rainTime = this.worldProperties.getRainTime();
                region.thunderTime = this.worldProperties.getThunderTime();
                region.isRaining = this.worldProperties.isRaining();
                region.isThundering = this.worldProperties.isThundering();
                region.thunderGradientPrev = this.lastThunderGradient;
                region.thunderGradient = this.thunderGradient;
                region.rainGradientPrev = this.lastRainGradient;
                region.rainGradient = this.rainGradient;


                region.isWeatherTimeInitialized = true;
            }

            if (!region.isRewind && SharedRegionClockManager.getClock(region.getTimeMultiplier()).shouldRun()) {

                boolean bl = region.isRaining(this.getDimension());

                if (this.canHaveWeather()) {
                    if (this.getGameRules().getValue(GameRules.ADVANCE_WEATHER)) {
                        l = region.clearWeatherTime;
                        int j = region.thunderTime;
                        int k = region.rainTime;
                        boolean bl2 = region.isThundering;
                        boolean bl3 = region.isRaining;
                        if (l > 0) {
                            --l;
                            j = bl2 ? 0 : 1;
                            k = bl3 ? 0 : 1;
                            bl2 = false;
                            bl3 = false;
                        } else {
                            if (j > 0) {
                                --j;
                                if (j == 0) {
                                    bl2 = !bl2;
                                }
                            } else if (bl2) {
                                j = THUNDER_WEATHER_DURATION_PROVIDER.get(this.random);
                            } else {
                                j = CLEAR_THUNDER_WEATHER_DURATION_PROVIDER.get(this.random);
                            }

                            if (k > 0) {
                                --k;
                                if (k == 0) {
                                    bl3 = !bl3;
                                }
                            } else if (bl3) {
                                k = RAIN_WEATHER_DURATION_PROVIDER.get(this.random);
                            } else {
                                k = CLEAR_WEATHER_DURATION_PROVIDER.get(this.random);
                            }
                        }

                        region.thunderTime = j;
                        region.rainTime = k;
                        region.clearWeatherTime = l;

                        region.isThundering = bl2;
                        region.isRaining = bl3;


                    }

                    region.thunderGradientPrev = region.thunderGradient;

                    if (region.isThundering) {
                        region.thunderGradient = (float) ((double) region.thunderGradient + 0.01D);
                    } else {
                        region.thunderGradient = (float) ((double) region.thunderGradient - 0.01D);
                    }

                    region.thunderGradient = MathHelper.clamp(region.thunderGradient, 0.0F, 1.0F);
                    region.rainGradientPrev = region.rainGradient;
                    if (region.isRaining) {
                        region.rainGradient = (float) ((double) region.rainGradient + 0.01D);
                    } else {
                        region.rainGradient = (float) ((double) region.rainGradient - 0.01D);
                    }

                    region.rainGradient = MathHelper.clamp(region.rainGradient, 0.0F, 1.0F);

                }


                //dimension

                if (region.rainGradientPrev != region.rainGradient) {
                    region.sendPackets(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_GRADIENT_CHANGED, region.rainGradient), this.server.getWorld(this.getRegistryKey()));
                }

                if (region.thunderGradientPrev != region.thunderGradient) {
                    region.sendPackets(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.THUNDER_GRADIENT_CHANGED, region.thunderGradient), this.server.getWorld(this.getRegistryKey()));
                }

                if (bl != region.isRaining(this.getDimension())) {

                    if (bl) {
                        region.sendPackets(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_STOPPED, 0.0F), this.server.getWorld(this.getRegistryKey()));
                    } else {
                        region.sendPackets(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_STARTED, 0.0F), this.server.getWorld(this.getRegistryKey()));
                    }

                    region.sendPackets(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_GRADIENT_CHANGED, region.rainGradient), this.server.getWorld(this.getRegistryKey()));
                    region.sendPackets(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.THUNDER_GRADIENT_CHANGED, region.thunderGradient), this.server.getWorld(this.getRegistryKey()));
                }

            }
        }

        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @ModifyArgs(
            method = "wakeSleepingPlayers",
            at = @At(value = "INVOKE", target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V")
    )
    private void modifyWakeSleepingPlayers(Args args) {
        AtomicBoolean isWorldTimeUpdated = new AtomicBoolean(false);
        Consumer<ServerPlayerEntity> consumer =
                (player) -> {
                    ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;

                    Long time = TemporalDisjunctionUnit.getTimeOfNullable(serverPlayer.getEntityPos(), (ServerWorldAccess) this.server.getWorld(this.getRegistryKey()), this.getRegistryKey().getValue().toString());

                    if (time == null) {
                        if (this.getGameRules().getValue(GameRules.ADVANCE_TIME) && !isWorldTimeUpdated.get()) {
                            long m = this.properties.getTimeOfDay() + 24000L;

                            MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TIME_SKIP, this.getRegistryKey(), getTimeOfDay());

                            RewindEngine.remember(this.getRegistryKey().getValue().toString(), this.getTime(), memory);

                            this.setTimeOfDay(m - m % 24000L);
                            isWorldTimeUpdated.set(true);

                        }

                    } else {
                        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(serverPlayer.getEntityPos(), this.getRegistryKey().getValue().toString());
                        assert (region != null);

                        if (this.getGameRules().getValue(GameRules.ADVANCE_TIME) && !region.isRegionTimeUpdated) {
                            long m = region.timeOfDay + 24000L;

                            if (!region.isRewind) {
                                MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TIME_SKIP, this.getRegistryKey(), region.timeOfDay, region.id);
                                RewindEngine.remember(this.getRegistryKey().getValue().toString(), region.time, memory);
//                                TemporalDisjunctionMod.LOGGER.info("world time skip saved!!!!" + region.timeOfDay);
                            }

                            region.timeOfDay = m - m % 24000L;
                            region.isRegionTimeUpdated = true;

                            if (this.getGameRules().getValue(GameRules.ADVANCE_WEATHER) && region.isRaining(this.getDimension())) {
                                region.rainTime = 0;
                                region.isRaining = false;
                                region.thunderTime = 0;
                                region.isThundering = false;
                            }
                        }


                    }
                    serverPlayer.wakeUp(false, false);


                };

        args.set(0, consumer);

        for (DisjunctionField region : TemporalDisjunctionUnit.dimensionRegionsServerMap.get(this.getRegistryKey().getValue().toString()).values()) {
            region.isRegionTimeUpdated = false;
        }
    }

    @ModifyExpressionValue(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/SleepManager;canSkipNight(I)Z")
    )
    private boolean modifyCanSkipNight(boolean original) {
        if (!SharedRegionClockManager.getClock(1.0f).shouldRun()) {
            return false;
        }
        return original;
    }

    @ModifyExpressionValue(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/rule/GameRules;getValue(Lnet/minecraft/world/rule/GameRule;)Ljava/lang/Object;", ordinal = 1)
    )
    private Object onGetGameRuleBoolean(Object original) {
        return false;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;tickTime()V")
    )
    private boolean modifyTickTime(ServerWorld instance) {

        //tick region times

        TemporalDisjunctionUnit.dimensionRegionsServerMap.putIfAbsent(this.getRegistryKey().getValue().toString(), new ConcurrentHashMap<>());
        for (DisjunctionField region : TemporalDisjunctionUnit.dimensionRegionsServerMap.get(this.getRegistryKey().getValue().toString()).values()) {

            if (region.time == 0) {
                region.time = this.properties.getTime();
                region.timeOfDay = this.properties.getTimeOfDay();
            }


            if (SharedRegionClockManager.getClock(region.getTimeMultiplier()).shouldRun()) {
                if (!region.isRewind) {
                    region.time++;
                    if (this.worldProperties.getGameRules().getValue(GameRules.ADVANCE_TIME)) {
                        region.timeOfDay++;
                    }
                } else {
                    region.time--;
                    if (this.worldProperties.getGameRules().getValue(GameRules.ADVANCE_TIME)) {
                        region.timeOfDay--;
                        if (region.timeOfDay < 0) {
                            region.timeOfDay = 24000;
                        }
                    }
                    region.rewindTick();
                }
            }
        }

        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;processSyncedBlockEvents()V")
    )
    private boolean modifyProcessSyncedBlockEvents(ServerWorld instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/boss/dragon/EnderDragonFight;tick()V")
    )
    private boolean modifyEnderDragonFightTick(EnderDragonFight instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @ModifyArgs(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/EntityList;forEach(Ljava/util/function/Consumer;)V")
    )
    private void modifyEntityList(Args args) {

        Profiler profiler = Profilers.get();
        Consumer<Entity> entityConsumer = (entity) -> {

            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(entity.getEntityPos(), entity.getEntityWorld().getRegistryKey().getValue().toString());
            if (SharedRegionClockManager.getClock(0.5f).shouldRun() && (region == null || !region.isRewind)) {
                ((EntityEventAccessor) entity).trackEntityEvents(region);
            }

            if (entity instanceof PlayerEntity) {
                PlayerEntity player = (PlayerEntity) entity;


                if (TemporalDisjunctionUnit.isPlayerImmune(player) && SharedRegionClockManager.getClock(1.0f).shouldRun()) {
                    if (!entity.isRemoved()) {

                        profiler.push("checkDespawn");

                        entity.checkDespawn();
                        profiler.pop();
                        if (this.chunkManager.chunkLoadingManager.getLevelManager().shouldTickEntities(entity.getChunkPos().toLong())) {
                            Entity entity2 = entity.getVehicle();
                            if (entity2 != null) {
                                if (!entity2.isRemoved() && entity2.hasPassenger(entity)) {
                                    return;
                                }

                                entity.stopRiding();
                            }

                            profiler.push("tick");


                            this.tickEntity(this::tickEntity, entity);

                            profiler.pop();
                        }

                    }

                } else if (!TemporalDisjunctionUnit.isPlayerImmune(player)) {


                    boolean shouldTick1 = TemporalDisjunctionUnit.shouldTick(region);

                    if (shouldTick1) {
                        if (!entity.isRemoved()) {

                            profiler.push("checkDespawn");

                            entity.checkDespawn();
                            profiler.pop();
                            if (this.chunkManager.chunkLoadingManager.getLevelManager().shouldTickEntities(entity.getChunkPos().toLong())) {
                                Entity entity2 = entity.getVehicle();
                                if (entity2 != null) {
                                    if (!entity2.isRemoved() && entity2.hasPassenger(entity)) {
                                        return;
                                    }

                                    entity.stopRiding();
                                }

                                profiler.push("tick");


                                this.tickEntity(this::tickEntity, entity);

                                profiler.pop();
                            }

                        }
                    }

                }

            } else {

                if (TemporalDisjunctionUnit.isEntityImmune(entity) && SharedRegionClockManager.getClock(1.0f).shouldRun()) {


                    if (!entity.isRemoved()) {

                        profiler.push("checkDespawn");

                        entity.checkDespawn();
                        profiler.pop();
                        if (this.chunkManager.chunkLoadingManager.getLevelManager().shouldTickEntities(entity.getChunkPos().toLong())) {
                            Entity entity2 = entity.getVehicle();
                            if (entity2 != null) {
                                if (!entity2.isRemoved() && entity2.hasPassenger(entity)) {
                                    return;
                                }

                                entity.stopRiding();
                            }

                            profiler.push("tick");


                            this.tickEntity(this::tickEntity, entity);

                            profiler.pop();
                        }

                    }
                } else if (!TemporalDisjunctionUnit.isEntityImmune(entity) && TemporalDisjunctionUnit.shouldTick(region)) {


                    if (!entity.isRemoved()) {
                        profiler.push("checkDespawn");

                        entity.checkDespawn();
                        profiler.pop();
                        if (this.chunkManager.chunkLoadingManager.getLevelManager().shouldTickEntities(entity.getChunkPos().toLong())) {
                            Entity entity2 = entity.getVehicle();
                            if (entity2 != null) {
                                if (!entity2.isRemoved() && entity2.hasPassenger(entity)) {
                                    return;
                                }

                                entity.stopRiding();
                            }

                            profiler.push("tick");


                            this.tickEntity(this::tickEntity, entity);

                            profiler.pop();
                        }

                    }
                } else if (!TemporalDisjunctionUnit.isEntityImmune(entity) && region != null && region.isRewind && entity instanceof LivingEntity
                        && SharedRegionClockManager.getClock(region.getTimeMultiplier()).shouldRun()) {
                    ((ILivingEntity) entity).invokeTickStatusEffects();
                }

            }

        };

        args.set(0, entityConsumer);
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerEntityManager;tick()V")
    )
    private boolean modifyEntityManagerTick(ServerEntityManager<Entity> instance) {
        return SharedRegionClockManager.getClock(1.0f).shouldRun();
    }

    @Unique
    private ThreadLocal<DisjunctionField> snowRegion = new ThreadLocal<>();

    @Inject(
            method = "tickIceAndSnow",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/Biome;canSetIce(Lnet/minecraft/world/WorldView;Lnet/minecraft/util/math/BlockPos;)Z"),
            locals = LocalCapture.CAPTURE_FAILSOFT
    )
    private void beforeCanSetIce(BlockPos pos, CallbackInfo ci, BlockPos blockPos, BlockPos blockPos2, Biome biome) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(blockPos2.getX(), blockPos2.getY(), blockPos2.getZ()), this.getRegistryKey().getValue().toString());
        snowRegion.set(region);
    }

    @WrapWithCondition(
            method = "tickIceAndSnow",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)Z", ordinal = 0)
    )
    private boolean modifySetIce(ServerWorld instance, BlockPos blockPos, BlockState blockState) {
        DisjunctionField region = snowRegion.get();
        return TemporalDisjunctionUnit.shouldTick(region);
    }

    @ModifyExpressionValue(
            method = "tickIceAndSnow",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;isRaining()Z")
    )
    private boolean modifyIsRaining(boolean original) {
        DisjunctionField region = snowRegion.get();
        return region != null ? region.isRaining(this.getDimension()) : original;
    }

    @WrapWithCondition(
            method = "tickIceAndSnow",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)Z", ordinal = 1)
    )
    private boolean modifySetSnow(ServerWorld instance, BlockPos blockPos, BlockState blockState) {
        DisjunctionField region = snowRegion.get();

        return TemporalDisjunctionUnit.shouldTick(region);
    }

    @WrapWithCondition(
            method = "tickIceAndSnow",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)Z", ordinal = 2)
    )
    private boolean modifySetSnow2(ServerWorld instance, BlockPos blockPos, BlockState blockState) {
        DisjunctionField region = snowRegion.get();

        return TemporalDisjunctionUnit.shouldTick(region);
    }

    @WrapWithCondition(
            method = "tickIceAndSnow",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;precipitationTick(Lnet/minecraft/block/BlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/biome/Biome$Precipitation;)V")
    )
    private boolean modifyPrecipitationTick(Block instance, BlockState state, World world, BlockPos pos, Biome.Precipitation precipitation) {
        DisjunctionField region = snowRegion.get();
        return TemporalDisjunctionUnit.shouldTick(region);
    }

    @Inject(method = "tickIceAndSnow", at = @At(value = "RETURN"))
    private void onTickIceAndSnowEnd(BlockPos pos, CallbackInfo ci) {
        snowRegion.remove();
    }

    @WrapWithCondition(
            method = "tickChunk",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/block/BlockState;randomTick(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/random/Random;)V")
    )
    private boolean modifyBlockRandomTick(BlockState instance, ServerWorld serverWorld, BlockPos blockPos4, Random random) {

        return TemporalDisjunctionUnit.shouldTick(new Vec3d(blockPos4.getX(), blockPos4.getY(), blockPos4.getZ()), this.getRegistryKey().getValue().toString());
    }

    @WrapWithCondition(
            method = "tickChunk",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/fluid/FluidState;onRandomTick(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/random/Random;)V")
    )
    private boolean modifyFluidRandomTick(FluidState instance, ServerWorld world, BlockPos blockPos4, Random random) {

        return TemporalDisjunctionUnit.shouldTick(new Vec3d(blockPos4.getX(), blockPos4.getY(), blockPos4.getZ()), this.getRegistryKey().getValue().toString());
    }

    @ModifyExpressionValue(
            method = "tickThunder",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;isThundering()Z")
    )
    private boolean modifyIsThundering(boolean original) {
        return true;
    }

    @WrapOperation(
            method = "tickThunder",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;hasRain(Lnet/minecraft/util/math/BlockPos;)Z")
    )
    private boolean modifyHasRain(ServerWorld instance, BlockPos blockPos2, Operation<Boolean> original) {
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(blockPos2.getX(), blockPos2.getY(), blockPos2.getZ()), this.getRegistryKey().getValue().toString());
        boolean isThundering = region != null ? region.isThundering(this.getDimension()) : instance.isThundering();
        return isThundering && original.call(instance, blockPos2) && TemporalDisjunctionUnit.shouldTick(region);
    }


}

