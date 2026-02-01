package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.*;
import com.infiniteplay.temporaldisjunction.packets.*;
import com.mojang.brigadier.arguments.*;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.command.argument.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.*;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.LootTables;
import net.minecraft.loot.condition.RandomChanceLootCondition;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.function.SetCountLootFunction;
import net.minecraft.loot.function.SetEnchantmentsLootFunction;
import net.minecraft.loot.provider.number.ConstantLootNumberProvider;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkHolder;
import net.minecraft.server.world.ServerChunkLoadingManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.village.ZombieSiegeManager;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Predicate;

public class TemporalDisjunctionMod implements ModInitializer {


    public static InvertibleMap<Integer, UUID> attributeContainerMap = new InvertibleMap<>();
    public static InvertibleMap<Integer, UUID> attributeInstanceMap = new InvertibleMap<>();
    public static long MAX_NANOSECONDS_PER_TICK = 10_000_000;
    public static TemporalDisjunctionMod instance;
    public static final Logger LOGGER = LoggerFactory.getLogger("temporaldisjunction");
    public static boolean init = false;
    public static float DEFAULT_TIME_MULTIPLIER = 1.0f;
    public static int currentRenderK;
    public static int i;
    public static float baseTickProgress;
    public static Object2ObjectMap<String, Float> soundDurationMap = Object2ObjectMaps.synchronize(new Object2ObjectOpenHashMap<>());

    public MinecraftServer serverInstance;

    public static final Int2ObjectMap<BlockEntity> trackedBlockEntities = Int2ObjectMaps.synchronize(new Int2ObjectOpenHashMap<>());


    public static long tick;

    public static boolean isServerClosed;
    public static boolean isServerClosing = false;


    public static void log(String message) {
        if (instance.serverInstance != null && instance.serverInstance.getPlayerManager().getPlayerList().size() > 0) {
            instance.serverInstance.getPlayerManager().getPlayerList().get(0).sendMessage(Text.literal(message), false);
        }
    }

    public static boolean freeze = false;

    public static Object2ObjectMap<UUID, Vec3d> entityVelocityMap = Object2ObjectMaps.synchronize(new Object2ObjectOpenHashMap<>());


    //block additions
    public static void logPlayer(PlayerEntity player, String message) {

        player.sendMessage(Text.literal(message), false);

    }


    public static Entity getEntity(UUID uuid) {


        Entity entity = null;

        for (ServerWorld world : instance.serverInstance.getWorlds()) {
            entity = world.getEntity(uuid);

            if (entity != null) break;
        }

        return entity;


    }


    @Override
    public void onInitialize() {


        ModItems.initialize();
        ModBlocks.initialize();
        ModSounds.initialize();
        ModPackets.initialize();
        ModStatusEffects.initialize();
        ModComponents.initialize();
        ModBlockEntities.initialize();
        ;
        ModEnchantmentEffects.initialize();
        ModOreFeatures.initialize();





        LootTableEvents.MODIFY.register((registryKey, builder, lootTableSource, wrapperLookup) -> {


            if (lootTableSource.isBuiltin()) {
                //temporal essence
                if (EntityType.WARDEN.getLootTableKey().get() == registryKey ||
                        registryKey == LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE_CHEST) {
                    builder.pool(
                            LootPool.builder()
                                    .rolls(ConstantLootNumberProvider.create(1))
                                    .with(ItemEntry.builder(ModItems.TEMPORAL_ESSENCE))
                                    .conditionally(RandomChanceLootCondition.builder(0.1f))
                                    .apply(
                                            SetCountLootFunction.builder(
                                                    ConstantLootNumberProvider.create(1)
                                            ).build()
                                    )
                    );

                }

                //temporal insulation enchantment book
                if (LootTables.ANCIENT_CITY_CHEST == registryKey ||
                        registryKey == LootTables.TRIAL_CHAMBERS_REWARD_UNIQUE_CHEST ||
                        registryKey == LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE_CHEST) {

                    float prob = 0.1f;
                    if (registryKey == LootTables.TRIAL_CHAMBERS_REWARD_UNIQUE_CHEST) {
                        prob = 0.15f;
                    } else if (registryKey == LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE_CHEST) {
                        prob = 0.33f;
                    }
                    builder.pool(
                            LootPool.builder()
                                    .rolls(ConstantLootNumberProvider.create(1))
                                    .with(ItemEntry.builder(Items.ENCHANTED_BOOK)
                                            .apply(new SetEnchantmentsLootFunction.Builder().enchantment(
                                                    EnchantmentUtils.getEnchantmentRegistryEntry(wrapperLookup, ModEnchantmentEffects.TEMPORAL_INSULATION),
                                                    ConstantLootNumberProvider.create(1)
                                            ))
                                    )
                                    .conditionally(RandomChanceLootCondition.builder(prob))
                    );
                }

                //temporal intensity enchantment book
                if (LootTables.END_CITY_TREASURE_CHEST == registryKey ||
                        LootTables.STRONGHOLD_LIBRARY_CHEST == registryKey ||
                        registryKey == LootTables.RUINED_PORTAL_CHEST ||
                        registryKey == LootTables.TRIAL_CHAMBERS_REWARD_RARE_CHEST ||
                        registryKey == LootTables.TRIAL_CHAMBERS_REWARD_UNIQUE_CHEST ||
                        registryKey == LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_RARE_CHEST ||
                        registryKey == LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE_CHEST
                ) {

                    LootPool.Builder pool = LootPool.builder().rolls(ConstantLootNumberProvider.create(1));

                    final int maxLevel = 50;
                    final double decayRate = 0.2;


                    double[] weights = new double[maxLevel];
                    double total = 0.0;

                    for (int level = 1; level <= maxLevel; level++) {
                        double w = Math.exp(-decayRate * (level - 1));
                        weights[level - 1] = w;
                        total += w;
                    }

                    for (int level = 1; level <= maxLevel; level++) {
                        double normalized = weights[level - 1] / total;
                        int intWeight = Math.max(1, (int) (normalized * 1000));

                        pool.with(ItemEntry.builder(Items.ENCHANTED_BOOK)
                                .weight(intWeight)
                                .apply(new SetEnchantmentsLootFunction.Builder().enchantment(
                                        EnchantmentUtils.getEnchantmentRegistryEntry(wrapperLookup, ModEnchantmentEffects.TEMPORAL_INTENSITY),
                                        ConstantLootNumberProvider.create(level)
                                )));
                    }

                    float prob = 0.15f;
                    if (registryKey == LootTables.STRONGHOLD_LIBRARY_CHEST || registryKey == LootTables.RUINED_PORTAL_CHEST
                            || registryKey == LootTables.TRIAL_CHAMBERS_REWARD_RARE_CHEST) {
                        prob = 0.1f;
                    } else if (registryKey == LootTables.TRIAL_CHAMBERS_REWARD_UNIQUE_CHEST) {
                        prob = 0.15f;
                    } else if (registryKey == LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_RARE_CHEST) {
                        prob = 0.2f;
                    } else if (registryKey == LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE_CHEST) {
                        prob = 0.33f;
                    }
                    builder.pool(
                            pool.conditionally(RandomChanceLootCondition.builder(prob)));

                }

                //field extension book
                if (LootTables.BASTION_TREASURE_CHEST == registryKey ||
                        LootTables.WOODLAND_MANSION_CHEST == registryKey ||
                        registryKey == LootTables.DESERT_PYRAMID_CHEST ||
                        registryKey == LootTables.TRIAL_CHAMBERS_REWARD_RARE_CHEST ||
                        registryKey == LootTables.TRIAL_CHAMBERS_REWARD_UNIQUE_CHEST ||
                        registryKey == LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_RARE_CHEST ||
                        registryKey == LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE_CHEST
                ) {

                    LootPool.Builder pool = LootPool.builder().rolls(ConstantLootNumberProvider.create(1));

                    final int maxLevel = 50;
                    final double decayRate = 0.2;


                    double[] weights = new double[maxLevel];
                    double total = 0.0;

                    for (int level = 1; level <= maxLevel; level++) {
                        double w = Math.exp(-decayRate * (level - 1));
                        weights[level - 1] = w;
                        total += w;
                    }

                    for (int level = 1; level <= maxLevel; level++) {
                        double normalized = weights[level - 1] / total;
                        int intWeight = Math.max(1, (int) (normalized * 1000));

                        pool.with(ItemEntry.builder(Items.ENCHANTED_BOOK)
                                .weight(intWeight)
                                .apply(new SetEnchantmentsLootFunction.Builder().enchantment(
                                        EnchantmentUtils.getEnchantmentRegistryEntry(wrapperLookup, ModEnchantmentEffects.FIELD_EXTENSION),
                                        ConstantLootNumberProvider.create(level)
                                )));
                    }

                    float prob = 0.15f;
                    if (registryKey == LootTables.WOODLAND_MANSION_CHEST || registryKey == LootTables.DESERT_PYRAMID_CHEST
                            || registryKey == LootTables.TRIAL_CHAMBERS_REWARD_RARE_CHEST) {
                        prob = 0.1f;
                    } else if (registryKey == LootTables.TRIAL_CHAMBERS_REWARD_UNIQUE_CHEST) {
                        prob = 0.15f;
                    } else if (registryKey == LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_RARE_CHEST) {
                        prob = 0.2f;
                    } else if (registryKey == LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE_CHEST) {
                        prob = 0.33f;
                    }
                    builder.pool(
                            pool.conditionally(RandomChanceLootCondition.builder(prob)));

                }

            }

        });





        instance = this;




        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register(new ServerBlockEntityEvents.Load() {
            @Override
            public void onLoad(BlockEntity blockEntity, ServerWorld serverWorld) {
                trackedBlockEntities.put(blockEntity.getPos().hashCode(), blockEntity);
            }
        });

        ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(new ServerBlockEntityEvents.Unload() {
            @Override
            public void onUnload(BlockEntity blockEntity, ServerWorld serverWorld) {
                trackedBlockEntities.remove(blockEntity.getPos().hashCode());
            }
        });

        Runnable blockEntitiesTracker = () -> {

            if (serverInstance == null || isServerClosed)
                return;

            try {


                synchronized (trackedBlockEntities) {
                    for (BlockEntity blockEntity : trackedBlockEntities.values()) {

                        if (isServerClosed) {
                            return;
                        }

                        ((BlockEntityAccessor) blockEntity).trackBlockEntityEvents();

                    }
                }


            } catch (Exception e) {
                e.printStackTrace();
            }

        };


        Executors.newSingleThreadScheduledExecutor().scheduleAtFixedRate(() -> {
            if (serverInstance != null && !isServerClosed) {
                serverInstance.execute(blockEntitiesTracker);
            }
        }, 0, 100, TimeUnit.MILLISECONDS);


        ServerPlayNetworking.registerGlobalReceiver(MTDUSyncC2SPacket.ID, (packet, context) -> {
            PacketByteBuf buf = packet.asBuf();
            int slot = buf.readInt();
            BlockPos offset = buf.readBlockPos();
            BlockPos size = buf.readBlockPos();
            float timeMultiplier = buf.readFloat();
            BlockMirror mirror = buf.readEnumConstant(BlockMirror.class);
            BlockRotation blockRotation = buf.readEnumConstant(BlockRotation.class);
            boolean showBoundingBox = buf.readBoolean();
            ItemStack stack = context.player().getInventory().getStack(slot);

            if (stack != null && stack != ItemStack.EMPTY && stack.getItem() instanceof MTDUItem) {
                stack.set(ModComponents.OFFSET, ModUtils.toString(offset));
                stack.set(ModComponents.SIZE, ModUtils.toString(size));
                stack.set(ModComponents.TIME_MULTIPLIER, timeMultiplier);
                stack.set(ModComponents.MIRROR, mirror.name());
                stack.set(ModComponents.ROTATION, blockRotation.name());
                stack.set(ModComponents.SHOW_BOUNDING_BOX, showBoundingBox);
            }

        });

        ServerPlayNetworking.registerGlobalReceiver(WriteMemoryC2SPacket.ID, (packet, context) -> {

            PacketByteBuf packetByteBuf = packet.asBuf();

            String type = packetByteBuf.readString();
            MinecraftServer minecraftServer = context.server();




            if (type.equals("particles")) {

                ServerPlayerEntity serverPlayerEntity = minecraftServer.getPlayerManager().getPlayer(packetByteBuf.readUuid());

                String dimensionString = packetByteBuf.readString();

                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));

                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());


                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);


                if (region == null || !region.isRewind) {
                    long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.PARTICLES, pos, PacketByteBufs.copy(packetByteBuf), dimension);

                    if (MemoryBundle.shouldSave(serverPlayerEntity, minecraftServer, pos, memory)) {
                        RewindEngine.remember(dimensionString, time, memory);
//							memory.logOverLap();
                    }


                }

            } else if (type.equals("sound")) {
//				LOGGER.info("sound packet received");

                ServerPlayerEntity serverPlayerEntity = minecraftServer.getPlayerManager().getPlayer(packetByteBuf.readUuid());

                String dimensionString = packetByteBuf.readString();

                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));

                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());

                String soundClass = packetByteBuf.readString();
                Identifier id = packetByteBuf.readIdentifier();
                String soundCategory = packetByteBuf.readString();
                float volume = packetByteBuf.readFloat();
                float pitch = packetByteBuf.readFloat();
                boolean repeat = packetByteBuf.readBoolean();
                int repeatDelay = packetByteBuf.readInt();
                String attenuationType = packetByteBuf.readString();
                boolean looping = packetByteBuf.readBoolean();
                long soundDurationRemaining = packetByteBuf.readLong();


                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);

                if (region == null || !region.isRewind) {
                    long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.SOUND, dimension, pos, soundClass, id, soundCategory, volume, pitch, repeat, repeatDelay, attenuationType, looping, soundDurationRemaining);

                    if (MemoryBundle.shouldSave(serverPlayerEntity, minecraftServer, pos, memory)) {
                        RewindEngine.remember(dimensionString, time, memory);
//							//LOGGER.info("sound memory saved!");
//							memory.logOverLap();
                    }


                }


            }

            if (type.equals("sign_close")) {
                String dimensionString = packetByteBuf.readString();

                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));

                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
                UUID uuid = packetByteBuf.readUuid();
                BlockPos blockPos = packetByteBuf.readBlockPos();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);

                if (region == null || !region.isRewind) {


                    long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;


                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CLOSE_SCREEN, dimension, pos, uuid, "sign", blockPos);

                    RewindEngine.remember(dimensionString, time, memory);


                }


            } else if (type.equals("clearoverlaymessage")) {
                String dimensionString = packetByteBuf.readString();
                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));
                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());

                UUID uuid = packetByteBuf.readUuid();

                NbtCompound nbt = packetByteBuf.readNbt();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);


                if (region == null || !region.isRewind) {
                    long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TITLE_UPDATE, dimension, pos, uuid, "clearoverlay", nbt.get("overlayMessage", TextCodecs.CODEC).orElse(null));

                    RewindEngine.remember(dimensionString, time, memory);

                }

            }

            else if(type.equals("titlefade")) {

                String dimensionString = packetByteBuf.readString();
                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));
                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());

                UUID uuid = packetByteBuf.readUuid();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);

                if (region == null || !region.isRewind) {

                    long time = region == null ?  minecraftServer.getWorld(dimension).getTime(): region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TITLE_UPDATE, dimensionString, pos, uuid, "titlefade", packetByteBuf.readInt(), packetByteBuf.readInt(), packetByteBuf.readInt());

                    RewindEngine.remember(dimensionString, time, memory);
                }

            }

            else if (type.equals("cleartitle")) {
                String dimensionString = packetByteBuf.readString();
                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));
                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());

                UUID uuid = packetByteBuf.readUuid();

                NbtCompound nbt = packetByteBuf.readNbt();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);


                if (region == null || !region.isRewind) {
                    long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;

                    Optional<Text> titleOptional = nbt.get("title", TextCodecs.CODEC);
                    Optional<Text> subTitleOptional = nbt.get("subtitle", TextCodecs.CODEC);


                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TITLE_UPDATE, dimension, pos, uuid, "cleartitle", titleOptional.orElse(null), subTitleOptional.orElse(null));

                    RewindEngine.remember(dimensionString, time, memory);

                }

            } else if (type.equals("worldborder")) {
                String dimensionString = packetByteBuf.readString();
                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));
                String id = packetByteBuf.readString();
                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), 0, packetByteBuf.readDouble());

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOfIgnoreY(pos, dimensionString);

                if (region == null || !region.isRewind) {
                    if (minecraftServer.getWorld(dimension) == null) {
                        return;
                    }
                    long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;


                    if (id.equals("init")) {
                        long sizeLerpTime = packetByteBuf.readLong();
                        double sizeLerpTarget = packetByteBuf.readDouble();
                        double size = packetByteBuf.readDouble();
                        int maxRadius = packetByteBuf.readInt();
                        int warningBlocks = packetByteBuf.readInt();
                        int warningTime = packetByteBuf.readInt();

                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.WORLD_BORDER_UPDATE, dimension, id, pos, sizeLerpTime, sizeLerpTarget, size, maxRadius, warningBlocks, warningTime);

                        if (MemoryBundle.shouldSave(context.player(), minecraftServer, pos, memory)) {
                            RewindEngine.remember(dimensionString, time, memory);
//								memory.logOverLap();
                        }

                    } else if (id.equals("center")) {

                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.WORLD_BORDER_UPDATE, dimension, id, pos);

                        if (MemoryBundle.shouldSave(context.player(), minecraftServer, pos, memory)) {
                            RewindEngine.remember(dimensionString, time, memory);
//								memory.logOverLap();
                        }

                    } else if (id.equals("interpolate")) {
                        long sizeLerpTime = packetByteBuf.readLong();
                        double sizeLerpTarget = packetByteBuf.readDouble();
                        double size = packetByteBuf.readDouble();

                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.WORLD_BORDER_UPDATE, dimension, id, pos, sizeLerpTime, sizeLerpTarget, size);

                        if (MemoryBundle.shouldSave(context.player(), minecraftServer, pos, memory)) {
                            RewindEngine.remember(dimensionString, time, memory);
//								memory.logOverLap();
                        }

                    } else if (id.equals("size")) {

                        double size = packetByteBuf.readDouble();


                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.WORLD_BORDER_UPDATE, dimension, id, pos, size);

                        if (MemoryBundle.shouldSave(context.player(), minecraftServer, pos, memory)) {
                            RewindEngine.remember(dimensionString, time, memory);
//								memory.logOverLap();
                        }

                    } else if (id.equals("warningblocks")) {

                        int warningBlocks = packetByteBuf.readInt();


                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.WORLD_BORDER_UPDATE, dimension, id, pos, warningBlocks);
                        if (MemoryBundle.shouldSave(context.player(), minecraftServer, pos, memory)) {
                            RewindEngine.remember(dimensionString, time, memory);
//								memory.logOverLap();
                        }
                    } else if (id.equals("warningtime")) {

                        int warningTime = packetByteBuf.readInt();


                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.WORLD_BORDER_UPDATE, dimension, id, pos, warningTime);

                        if (MemoryBundle.shouldSave(context.player(), minecraftServer, pos, memory)) {
                            RewindEngine.remember(dimensionString, time, memory);
//								memory.logOverLap();
                        }

                    }


                }


            } else if (type.equals("slot")) {
                String dimensionString = packetByteBuf.readString();

                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));

                int slot = packetByteBuf.readInt();
                UUID uuid = packetByteBuf.readUuid();
                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);
                if (region == null || !region.isRewind) {

                    long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;


                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.SLOT, dimension, pos, uuid, slot);

                    RewindEngine.remember(dimensionString, time, memory);

                    //LOGGER.info("slot memory saved");


                }


            } else if (type.equals("client_close")) {
                String dimensionString = packetByteBuf.readString();

                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));

                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
                UUID uuid = packetByteBuf.readUuid();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);

                String screen = packetByteBuf.readString();


                if (region == null || !region.isRewind) {

                    if (screen.equals("creativeinventory_screen") || screen.equals("inventory_screen")) {
                        long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;
                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CLOSE_SCREEN, dimension, pos, uuid, "client", screen);
                        RewindEngine.remember(dimensionString, time, memory);
                    } else if (screen.equals("structureblock_screen")) {

                        BlockPos blockPos = packetByteBuf.readBlockPos();
                        long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;
                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CLOSE_SCREEN, dimension, pos, uuid, "client", screen, blockPos);

                        RewindEngine.remember(dimensionString, time, memory);
                    }


                }

            } else if (type.equals("client_open")) {

                String dimensionString = packetByteBuf.readString();

                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));

                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
                UUID uuid = packetByteBuf.readUuid();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);


                if (region == null || !region.isRewind) {

                    long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.OPEN_SCREEN, dimension, pos, uuid);

                    RewindEngine.remember(dimensionString, time, memory);


                }

            }
//             else if (type.equals("screen_property")) {
//
//
//                String dimensionString = packetByteBuf.readString();
//
//                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));
//
//                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
//                UUID uuid = packetByteBuf.readUuid();
//                int id = packetByteBuf.readInt();
//                int value = packetByteBuf.readInt();
//                String screenHandlerClass = packetByteBuf.readString();
//
//
//                QuantumRegion region = QuantumEncapsulator.getQuantumRegionOf(pos, dimensionString);
//
//
//                if (region == null || !region.isRewind) {
//
//                    long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;
//
//                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.SCREEN_PROPERTY_UPDATE, dimension, pos, uuid, id, value, screenHandlerClass);
//
//                    Engine.save(dimensionString, time, memory);
//
//                    //LOGGER.info("property memory saved");
//
//
//                }
//
//
//            }
            else if (type.equals("creativeinventory_selecttab")) {

                //LOGGER.info("?");


                String dimensionString = packetByteBuf.readString();

                RegistryKey<World> dimension = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(dimensionString));

                Vec3d pos = new Vec3d(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
                UUID uuid = packetByteBuf.readUuid();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);


                if (region == null || !region.isRewind) {

                    NbtCompound tab = packetByteBuf.readNbt();

                    long time = region == null ? minecraftServer.getWorld(dimension).getTime() : region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CREATIVE_INVENTORY_SELECT_TAB, dimension, pos, uuid, tab);

                    //LOGGER.info("creativeinventory_selecttab");

                    RewindEngine.remember(dimensionString, time, memory);


                }

            }


        });



        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            serverInstance = server;
            Config.init(server);
            init = true;
            isServerClosed = false;
            isServerClosing = false;


            RewindEngine.maxSaveTime = Config.getMaxRewindSaveLimit() * 20;
            RewindEngine.maxEntriesPerKey = Config.getMaxEventsPerTickLimit();
            TemporalDisjunctionUnit.updateMaxTimeMultiplierMagnitude(Config.getMaxTimeMultiplierMagnitude());


            File file = new File(server.getSavePath(WorldSavePath.ROOT).toFile(), "disjunction_fields.nbt");

            NbtCompound nbt = null;
            try {
                nbt = NbtIo.read(file.toPath());
                TemporalDisjunctionUnit.deserializeRegions(nbt);
                LOGGER.info("all regions deserialized & loaded to server");
            } catch (IOException e) {
                e.printStackTrace();
            }


        });


        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {


            NbtCompound nbt = TemporalDisjunctionUnit.serializeRegions();

            TemporalDisjunctionUnit.clearServer();

            RewindEngine.entireMap.clear();

            attributeContainerMap.clear();
            attributeInstanceMap.clear();
            entityVelocityMap.clear();


            LOGGER.info("engine cleared");


            try {
                File file = new File(server.getSavePath(WorldSavePath.ROOT).toFile(), "disjunction_fields.nbt");
                if (file.exists()) file.delete();
                NbtIo.write(nbt, file.toPath());
                Config.save(server);
                LOGGER.info("all regions serialized & saved to file path at : " + file.getAbsolutePath());
            } catch (IOException e) {
                e.printStackTrace();
            }

            serverInstance = null;
            init = false;

        });


        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {

            ModCommands.initialize(dispatcher);

//            dispatcher.register(CommandManager.literal("test").then(CommandManager
//                    .argument("entity", EntityArgumentType.entity()).executes(context -> {
//
//
//                        if (context.getSource().hasPermissionLevel(2)) {
//                            Entity entity = EntityArgumentType.getEntity(context, "entity");
//                            if (context.getSource().getPlayer() != null) {
//                                context.getSource().getPlayer().setCameraEntity(entity);
//                                entity.teleport(context.getSource().getPlayer().getWorld(), context.getSource().getPlayer().getX(), context.getSource().getPlayer().getY(),
//                                        context.getSource().getPlayer().getZ(), Set.of(), 0, 0, false);
//                            }
//                            context.getSource().sendFeedback(() -> Text.literal("Command ran"), false);
//                        } else {
//                            context.getSource().sendFeedback(() -> Text.literal("Not enough permission to execute the command"), false);
//                        }
//                        return 1;
//
//                    })));


        });


    }


    public static void handleTicks(CallbackInfo info) {
        if (freeze)
            info.cancel();
    }



}
