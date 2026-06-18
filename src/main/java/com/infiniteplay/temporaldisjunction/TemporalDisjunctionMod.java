package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.*;
import com.infiniteplay.temporaldisjunction.packets.*;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import com.infiniteplay.temporaldisjunction.sound.ServerSoundSessionTimeline;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetEnchantmentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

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


    public static boolean freeze = false;

    public static Object2ObjectMap<UUID, Vec3> entityVelocityMap = Object2ObjectMaps.synchronize(new Object2ObjectOpenHashMap<>());


    //block additions
    public static void logPlayer(Player player, String message) {

        player.sendSystemMessage(Component.literal(message));

    }


    public static Entity getEntity(UUID uuid) {


        Entity entity = null;

        for (ServerLevel world : instance.serverInstance.getAllLevels()) {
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

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                server.execute(() -> ServerSoundSessionTimeline.sync(handler.getPlayer())));


        LootTableEvents.MODIFY.register((registryKey, builder, lootTableSource, wrapperLookup) -> {


            if (lootTableSource.isBuiltin()) {
                //temporal essence
                if (EntityType.WARDEN.getDefaultLootTable().filter(registryKey::equals).isPresent() ||
                        BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE.equals(registryKey)) {
                    builder.withPool(
                            LootPool.lootPool()
                                    .setRolls(ConstantValue.exactly(1))
                                    .add(LootItem.lootTableItem(ModItems.TEMPORAL_ESSENCE))
                                    .when(LootItemRandomChanceCondition.randomChance(0.1f))
                                    .apply(
                                            SetItemCountFunction.setCount(
                                                    ConstantValue.exactly(1)
                                            )
                                    )
                    );

                }

                //temporal insulation enchantment book
                if (BuiltInLootTables.ANCIENT_CITY.equals(registryKey) ||
                        BuiltInLootTables.TRIAL_CHAMBERS_REWARD_UNIQUE.equals(registryKey) ||
                        BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE.equals(registryKey)) {

                    float prob = 0.1f;
                    if (BuiltInLootTables.TRIAL_CHAMBERS_REWARD_UNIQUE.equals(registryKey)) {
                        prob = 0.15f;
                    } else if (BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE.equals(registryKey)) {
                        prob = 0.33f;
                    }
                    builder.withPool(
                            LootPool.lootPool()
                                    .setRolls(ConstantValue.exactly(1))
                                    .add(LootItem.lootTableItem(Items.ENCHANTED_BOOK)
                                            .apply(new SetEnchantmentsFunction.Builder().withEnchantment(
                                                    EnchantmentUtils.getEnchantmentRegistryEntry(wrapperLookup, ModEnchantmentEffects.TEMPORAL_INSULATION),
                                                    ConstantValue.exactly(1)
                                            ))
                                    )
                                    .when(LootItemRandomChanceCondition.randomChance(prob))
                    );
                }

                //temporal intensity enchantment book
                if (BuiltInLootTables.END_CITY_TREASURE.equals(registryKey) ||
                        BuiltInLootTables.STRONGHOLD_LIBRARY.equals(registryKey) ||
                        BuiltInLootTables.RUINED_PORTAL.equals(registryKey) ||
                        BuiltInLootTables.TRIAL_CHAMBERS_REWARD_RARE.equals(registryKey) ||
                        BuiltInLootTables.TRIAL_CHAMBERS_REWARD_UNIQUE.equals(registryKey) ||
                        BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_RARE.equals(registryKey) ||
                        BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE.equals(registryKey)
                ) {

                    LootPool.Builder pool = LootPool.lootPool().setRolls(ConstantValue.exactly(1));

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

                        pool.add(LootItem.lootTableItem(Items.ENCHANTED_BOOK)
                                .setWeight(intWeight)
                                .apply(new SetEnchantmentsFunction.Builder().withEnchantment(
                                        EnchantmentUtils.getEnchantmentRegistryEntry(wrapperLookup, ModEnchantmentEffects.TEMPORAL_INTENSITY),
                                        ConstantValue.exactly(level)
                                )));
                    }

                    float prob = 0.15f;
                    if (BuiltInLootTables.STRONGHOLD_LIBRARY.equals(registryKey) || BuiltInLootTables.RUINED_PORTAL.equals(registryKey)
                            || BuiltInLootTables.TRIAL_CHAMBERS_REWARD_RARE.equals(registryKey)) {
                        prob = 0.1f;
                    } else if (BuiltInLootTables.TRIAL_CHAMBERS_REWARD_UNIQUE.equals(registryKey)) {
                        prob = 0.15f;
                    } else if (BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_RARE.equals(registryKey)) {
                        prob = 0.2f;
                    } else if (BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE.equals(registryKey)) {
                        prob = 0.33f;
                    }
                    builder.withPool(
                            pool.when(LootItemRandomChanceCondition.randomChance(prob)));

                }

                //field extension book
                if (BuiltInLootTables.BASTION_TREASURE.equals(registryKey) ||
                        BuiltInLootTables.WOODLAND_MANSION.equals(registryKey) ||
                        BuiltInLootTables.DESERT_PYRAMID.equals(registryKey) ||
                        BuiltInLootTables.TRIAL_CHAMBERS_REWARD_RARE.equals(registryKey) ||
                        BuiltInLootTables.TRIAL_CHAMBERS_REWARD_UNIQUE.equals(registryKey) ||
                        BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_RARE.equals(registryKey) ||
                        BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE.equals(registryKey)
                ) {

                    LootPool.Builder pool = LootPool.lootPool().setRolls(ConstantValue.exactly(1));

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

                        pool.add(LootItem.lootTableItem(Items.ENCHANTED_BOOK)
                                .setWeight(intWeight)
                                .apply(new SetEnchantmentsFunction.Builder().withEnchantment(
                                        EnchantmentUtils.getEnchantmentRegistryEntry(wrapperLookup, ModEnchantmentEffects.FIELD_EXTENSION),
                                        ConstantValue.exactly(level)
                                )));
                    }

                    float prob = 0.15f;
                    if (BuiltInLootTables.WOODLAND_MANSION.equals(registryKey) || BuiltInLootTables.DESERT_PYRAMID.equals(registryKey)
                            || BuiltInLootTables.TRIAL_CHAMBERS_REWARD_RARE.equals(registryKey)) {
                        prob = 0.1f;
                    } else if (BuiltInLootTables.TRIAL_CHAMBERS_REWARD_UNIQUE.equals(registryKey)) {
                        prob = 0.15f;
                    } else if (BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_RARE.equals(registryKey)) {
                        prob = 0.2f;
                    } else if (BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE.equals(registryKey)) {
                        prob = 0.33f;
                    }
                    builder.withPool(
                            pool.when(LootItemRandomChanceCondition.randomChance(prob)));

                }

            }

        });





        instance = this;




        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register(new ServerBlockEntityEvents.Load() {
            @Override
            public void onLoad(BlockEntity blockEntity, ServerLevel serverWorld) {
                trackedBlockEntities.put(blockEntity.getBlockPos().hashCode(), blockEntity);
            }
        });

        ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(new ServerBlockEntityEvents.Unload() {
            @Override
            public void onUnload(BlockEntity blockEntity, ServerLevel serverWorld) {
                trackedBlockEntities.remove(blockEntity.getBlockPos().hashCode());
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
            FriendlyByteBuf buf = packet.asBuf();
            int slot = buf.readInt();
            BlockPos offset = buf.readBlockPos();
            BlockPos size = buf.readBlockPos();
            float timeMultiplier = buf.readFloat();
            Mirror mirror = buf.readEnum(Mirror.class);
            Rotation blockRotation = buf.readEnum(Rotation.class);
            boolean showBoundingBox = buf.readBoolean();
            ItemStack stack = context.player().getInventory().getItem(slot);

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

            FriendlyByteBuf packetByteBuf = packet.asBuf();

            String type = packetByteBuf.readUtf();
            MinecraftServer minecraftServer = context.server();




            if (type.equals("sign_close")) {
                String dimensionString = packetByteBuf.readUtf();

                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimensionString));

                Vec3 pos = new Vec3(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
                UUID uuid = packetByteBuf.readUUID();
                BlockPos blockPos = packetByteBuf.readBlockPos();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);

                if (region == null || !region.isRewind) {


                    long time = region == null ? minecraftServer.getLevel(dimension).getGameTime() : region.time;


                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CLOSE_SCREEN, dimension, pos, uuid, "sign", blockPos);

                    RewindEngine.remember(dimensionString, time, memory);


                }


            } else if (type.equals("clearoverlaymessage")) {
                String dimensionString = packetByteBuf.readUtf();
                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimensionString));
                Vec3 pos = new Vec3(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());

                UUID uuid = packetByteBuf.readUUID();

                CompoundTag nbt = packetByteBuf.readNbt();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);


                if (region == null || !region.isRewind) {
                    long time = region == null ? minecraftServer.getLevel(dimension).getGameTime() : region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TITLE_UPDATE, dimension, pos, uuid, "clearoverlay", nbt.read("overlayMessage", ComponentSerialization.CODEC).orElse(null));

                    RewindEngine.remember(dimensionString, time, memory);

                }

            }

            else if(type.equals("titlefade")) {

                String dimensionString = packetByteBuf.readUtf();
                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimensionString));
                Vec3 pos = new Vec3(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());

                UUID uuid = packetByteBuf.readUUID();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);

                if (region == null || !region.isRewind) {

                    long time = region == null ?  minecraftServer.getLevel(dimension).getGameTime(): region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TITLE_UPDATE, dimension, pos, uuid, "titlefade", packetByteBuf.readInt(), packetByteBuf.readInt(), packetByteBuf.readInt());

                    RewindEngine.remember(dimensionString, time, memory);
                }

            }

            else if (type.equals("cleartitle")) {
                String dimensionString = packetByteBuf.readUtf();
                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimensionString));
                Vec3 pos = new Vec3(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());

                UUID uuid = packetByteBuf.readUUID();

                CompoundTag nbt = packetByteBuf.readNbt();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);


                if (region == null || !region.isRewind) {
                    long time = region == null ? minecraftServer.getLevel(dimension).getGameTime() : region.time;

                    Optional<Component> titleOptional = nbt.read("title", ComponentSerialization.CODEC);
                    Optional<Component> subTitleOptional = nbt.read("subtitle", ComponentSerialization.CODEC);
                    int fadeInTicks = packetByteBuf.isReadable(Integer.BYTES) ? packetByteBuf.readInt() : -1;
                    int remainTicks = packetByteBuf.isReadable(Integer.BYTES) ? packetByteBuf.readInt() : -1;
                    int fadeOutTicks = packetByteBuf.isReadable(Integer.BYTES) ? packetByteBuf.readInt() : -1;


                    MemoryBundle memory = new MemoryBundle(
                            MemoryBundle.MemoryType.TITLE_UPDATE,
                            dimension,
                            pos,
                            uuid,
                            "cleartitle",
                            titleOptional.orElse(null),
                            subTitleOptional.orElse(null),
                            fadeInTicks,
                            remainTicks,
                            fadeOutTicks
                    );

                    RewindEngine.remember(dimensionString, time, memory);

                }

            } else if (type.equals("slot")) {
                String dimensionString = packetByteBuf.readUtf();

                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimensionString));

                int slot = packetByteBuf.readInt();
                UUID uuid = packetByteBuf.readUUID();
                Vec3 pos = new Vec3(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);
                if (region == null || !region.isRewind) {

                    long time = region == null ? minecraftServer.getLevel(dimension).getGameTime() : region.time;


                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.SLOT, dimension, pos, uuid, slot);

                    RewindEngine.remember(dimensionString, time, memory);

                    //LOGGER.info("slot memory saved");


                }


            } else if (type.equals("client_close")) {
                String dimensionString = packetByteBuf.readUtf();

                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimensionString));

                Vec3 pos = new Vec3(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
                UUID uuid = packetByteBuf.readUUID();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);

                String screen = packetByteBuf.readUtf();


                if (region == null || !region.isRewind) {

                    if (screen.equals("creativeinventory_screen") || screen.equals("inventory_screen")) {
                        long time = region == null ? minecraftServer.getLevel(dimension).getGameTime() : region.time;
                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CLOSE_SCREEN, dimension, pos, uuid, "client", screen);
                        RewindEngine.remember(dimensionString, time, memory);
                    } else if (screen.equals("structureblock_screen")) {

                        BlockPos blockPos = packetByteBuf.readBlockPos();
                        long time = region == null ? minecraftServer.getLevel(dimension).getGameTime() : region.time;
                        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.CLOSE_SCREEN, dimension, pos, uuid, "client", screen, blockPos);

                        RewindEngine.remember(dimensionString, time, memory);
                    }


                }

            } else if (type.equals("client_open")) {

                String dimensionString = packetByteBuf.readUtf();

                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimensionString));

                Vec3 pos = new Vec3(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
                UUID uuid = packetByteBuf.readUUID();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);


                if (region == null || !region.isRewind) {

                    long time = region == null ? minecraftServer.getLevel(dimension).getGameTime() : region.time;

                    MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.OPEN_SCREEN, dimension, pos, uuid);

                    RewindEngine.remember(dimensionString, time, memory);


                }

            }
//             else if (type.equals("screen_property")) {
//
//
//                String dimensionString = packetByteBuf.readUtf();
//
//                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimensionString));
//
//                Vec3 pos = new Vec3(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
//                UUID uuid = packetByteBuf.readUUID();
//                int id = packetByteBuf.readInt();
//                int value = packetByteBuf.readInt();
//                String screenHandlerClass = packetByteBuf.readUtf();
//
//
//                QuantumRegion region = QuantumEncapsulator.getQuantumRegionOf(pos, dimensionString);
//
//
//                if (region == null || !region.isRewind) {
//
//                    long time = region == null ? minecraftServer.getLevel(dimension).getGameTime() : region.time;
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


                String dimensionString = packetByteBuf.readUtf();

                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimensionString));

                Vec3 pos = new Vec3(packetByteBuf.readDouble(), packetByteBuf.readDouble(), packetByteBuf.readDouble());
                UUID uuid = packetByteBuf.readUUID();

                DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(pos, dimensionString);


                if (region == null || !region.isRewind) {

                    CompoundTag tab = packetByteBuf.readNbt();

                    long time = region == null ? minecraftServer.getLevel(dimension).getGameTime() : region.time;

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


            File file = new File(server.getWorldPath(LevelResource.ROOT).toFile(), "disjunction_fields.nbt");

            CompoundTag nbt = null;
            try {
                nbt = NbtIo.read(file.toPath());
                TemporalDisjunctionUnit.deserializeRegions(nbt);
                LOGGER.info("all regions deserialized & loaded to server");
            } catch (IOException e) {
                e.printStackTrace();
            }


        });


        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {


            CompoundTag nbt = TemporalDisjunctionUnit.serializeRegions();

            TemporalDisjunctionUnit.clearServer();

            RewindEngine.clear();

            attributeContainerMap.clear();
            attributeInstanceMap.clear();
            entityVelocityMap.clear();


            LOGGER.info("engine cleared");


            try {
                File file = new File(server.getWorldPath(LevelResource.ROOT).toFile(), "disjunction_fields.nbt");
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
//                                entity.teleport(context.getSource().getPlayer().getLevel(), context.getSource().getPlayer().getX(), context.getSource().getPlayer().getY(),
//                                        context.getSource().getPlayer().getZ(), Set.of(), 0, 0, false);
//                            }
//                            context.getSource().sendFeedback(() -> Component.literal("Command ran"), false);
//                        } else {
//                            context.getSource().sendFeedback(() -> Component.literal("Not enough permission to execute the command"), false);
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
