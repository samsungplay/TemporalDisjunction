package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.client.*;
import com.infiniteplay.temporaldisjunction.packets.*;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.StructureBlockBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.sound.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

public class TemporalDisjunctionModClient implements ClientModInitializer {

    public static Map<SoundInstance, Long> soundSeekMap = new HashMap<>();


    public static Map<SoundInstance, long[]> soundRewindPointsMap = new HashMap<>();

    public static Map<SoundInstance, long[]> soundForwardPointsMap = new HashMap<>();
    public static ScheduledExecutorService packetExecutor = Executors.newScheduledThreadPool(8);

    public static String currentServerAddress = "localhost";

    public static Map<SoundInstance, Boolean> loopingSoundPrevIsRewindMap = new ConcurrentHashMap<>();


    public static float MAX_TIME_MULTIPLIER_MAGNITUDE = 5.0f;


    @Override
    public void onInitializeClient() {


        soundSeekMap = Collections.synchronizedMap(soundSeekMap);
        soundRewindPointsMap = Collections.synchronizedMap(soundRewindPointsMap);
        soundForwardPointsMap = Collections.synchronizedMap(soundForwardPointsMap);

        ItemTooltipCallback.EVENT.register(((itemStack, tooltipContext, tooltipType, list) -> {
            if (itemStack.isOf(ModItems.MTDU)) {
                list.add(Text.translatable("screen.temporaldisjunction.mtdu").formatted(Formatting.DARK_AQUA));
                list.add(Text.translatable("itemtooltip.temporaldisjunction.mtdu_config_line_1").formatted(Formatting.GOLD));
                list.add(Text.translatable("itemtooltip.temporaldisjunction.mtdu_config_line_2").formatted(Formatting.GOLD));
                list.add(Text.translatable("itemtooltip.temporaldisjunction.permanent_temporal_insulation").formatted(Formatting.GRAY));
            } else if (itemStack.isOf(ModItems.TEMPORAL_INSULATOR_HELMET)) {
                list.add(Text.translatable("itemtooltip.temporaldisjunction.permanent_temporal_insulation").formatted(Formatting.GRAY));
            } else if (itemStack.isOf(ModItems.TEMPORAL_INSULATOR_CHESTPLATE)) {
                list.add(Text.translatable("itemtooltip.temporaldisjunction.permanent_temporal_insulation").formatted(Formatting.GRAY));
            } else if (itemStack.isOf(ModItems.TEMPORAL_INSULATOR_LEGGINGS)) {
                list.add(Text.translatable("itemtooltip.temporaldisjunction.permanent_temporal_insulation").formatted(Formatting.GRAY));
            } else if (itemStack.isOf(ModItems.TEMPORAL_INSULATOR_BOOTS)) {
                list.add(Text.translatable("itemtooltip.temporaldisjunction.permanent_temporal_insulation").formatted(Formatting.GRAY));
            }
        }));

        UseItemCallback.EVENT.register((user, world, hand) -> {

            MinecraftClient client = MinecraftClient.getInstance();

            ItemStack stack = user.getStackInHand(hand);

            if (client.player != null && stack.isOf(ModItems.MTDU) && hand == Hand.MAIN_HAND && user.getUuid().equals(client.player.getUuid())) {
                int slot = user.getInventory().getSelectedSlot();
                int fieldExtensionLevel = EnchantmentUtils.getLevel(stack, ModEnchantmentEffects.FIELD_EXTENSION);
                float maxFieldSize = EnchantmentUtils.getMaxFieldSize(fieldExtensionLevel);
                int temporalIntensityLevel = EnchantmentUtils.getLevel(stack, ModEnchantmentEffects.TEMPORAL_INTENSITY);
                float minTimeMultiplier = EnchantmentUtils.getMinMultiplier(temporalIntensityLevel);
                float maxTimeMultiplier = EnchantmentUtils.getMaxMultiplier(temporalIntensityLevel);
                float timeMultiplier = stack.getOrDefault(ModComponents.TIME_MULTIPLIER, 1.0f);
                BlockMirror mirror = BlockMirror.valueOf(stack.getOrDefault(ModComponents.MIRROR, "NONE"));
                BlockRotation rotation = BlockRotation.valueOf(stack.getOrDefault(ModComponents.ROTATION, "NONE"));
                boolean showBoundingBox = stack.getOrDefault(ModComponents.SHOW_BOUNDING_BOX, true);
                BlockPos size = ModUtils.fromString(stack.getOrDefault(ModComponents.SIZE, "3@3@3"));
                BlockPos offset = ModUtils.fromString(stack.getOrDefault(ModComponents.OFFSET, "0@0@0"));

                if (client != null) {
                    client.submit(() -> {
                        client.setScreen(new MTDUScreen(
                                slot,
                                minTimeMultiplier,
                                maxTimeMultiplier,
                                timeMultiplier,
                                maxFieldSize,
                                mirror,
                                rotation,
                                showBoundingBox,
                                size,
                                offset,
                                stack
                        ));
                    });

                }
            }

            return ActionResult.PASS;
        });


        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> {

            for (String dimension : TemporalDisjunctionUnitClient.dimensionRegionsClientMap.keySet()) {
                for (DisjunctionField field : TemporalDisjunctionUnitClient.dimensionRegionsClientMap.get(dimension).values()) {
                    if (!field.shouldShowBoundingBox) {
                        continue;
                    }
                    Vec3d lowerBounds = field.getLowerBounds();
                    Vec3d upperBounds = field.getUpperBounds();
                    Vec3d camPos = context.gameRenderer().getCamera().getCameraPos();
                    MatrixStack matrices = context.matrices();

                    double minX = lowerBounds.getX() - camPos.x;
                    double minY = lowerBounds.getY() - camPos.y;
                    double minZ = lowerBounds.getZ() - camPos.z;

                    double maxX = upperBounds.getX() + 1 - camPos.x;
                    double maxY = upperBounds.getY() + 1 - camPos.y;
                    double maxZ = upperBounds.getZ() + 1 - camPos.z;

                    float[] rgba = ModUtils.getRegionColorForTimeMultiplier(
                            field.getRawTimeMultiplier(), MAX_TIME_MULTIPLIER_MAGNITUDE, 0.5f
                    );

                    matrices.push();

                    float zFightingCounterOffset = 0.01f;
                    float time = Util.getMeasuringTimeMs() / 1000.0f;

                    // Base field volume.
                    TemporalRenderUtils.drawFilledCube(
                            matrices,
                            context.consumers(),
                            minX + zFightingCounterOffset,
                            minY + zFightingCounterOffset,
                            minZ + zFightingCounterOffset,
                            maxX + zFightingCounterOffset,
                            maxY + zFightingCounterOffset,
                            maxZ + zFightingCounterOffset,
                            rgba[0],
                            rgba[1],
                            rgba[2],
                            rgba[3]
                    );

                    // No extra effects; plain filled box only.

                    matrices.pop();

                }
            }
        });





        ClientPlayNetworking.registerGlobalReceiver(SlotS2CPacket.ID, (packet, context) -> {

            PacketByteBuf buf = packet.asBuf();
            int slot = buf.readInt();

            context.client().player.getInventory().setSelectedSlot(slot);


        });

        ClientPlayNetworking.registerGlobalReceiver(RegionUpdateQuickS2CPacket.ID, (packet, context) -> {
            PacketByteBuf buf = packet.asBuf();
            String id = buf.readString();
            Vec3d lowerBounds = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            Vec3d upperBounds = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            TemporalDisjunctionUnitClient.updateRegionClientQuick(lowerBounds, upperBounds, id);

        });

        ClientPlayNetworking.registerGlobalReceiver(RegionUpdateS2CPacket.ID, (packet, context) -> {

            PacketByteBuf buf = packet.asBuf();

            String id = buf.readString();
            Vec3d lowerBounds = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            Vec3d upperBounds = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            float timeMultiplier = buf.readFloat();
            boolean showBoundingBox = buf.readBoolean();
            String newDimension = buf.readString();

            TemporalDisjunctionUnitClient.updateRegionClient(lowerBounds, upperBounds, timeMultiplier, id, showBoundingBox, newDimension);


        });


        ClientPlayNetworking.registerGlobalReceiver(RegionEnqueueS2CPacket.ID, (packet, context) -> {

            PacketByteBuf buf = packet.asBuf();

            String id = buf.readString();

            Vec3d lowerBounds = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());

            Vec3d upperBounds = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());


            float timeMultiplier = buf.readFloat();

            String dimension = buf.readString();

            boolean isRewind = buf.readBoolean();

            boolean showBoundingBox = buf.readBoolean();


            TemporalDisjunctionUnitClient.encapsulateRegionClient(lowerBounds, upperBounds, timeMultiplier, dimension, id, isRewind, showBoundingBox);


        });

        ClientPlayNetworking.registerGlobalReceiver(GlobalTimeConfigS2CPacket.ID, (packet, context) -> {

            PacketByteBuf buf = packet.asBuf();

            MAX_TIME_MULTIPLIER_MAGNITUDE = buf.readFloat();

        });

        ClientPlayNetworking.registerGlobalReceiver(TDUBlockEntitySyncS2CPacket.ID, (packet, context) -> {
            PacketByteBuf buf = packet.asBuf();
            BlockPos blockPos = buf.readBlockPos();
            if (context.client() != null && context.client().world != null) {
                BlockEntity blockEntity = context.client().world.getBlockEntity(blockPos);

                if (blockEntity instanceof TemporalDisjunctionUnitBlockEntity) {
                    System.out.println("Block entity found & edited!");
                    float maxFieldSize = buf.readFloat();
                    int fieldExtensionLevel = buf.readInt();
                    int temporalIntensityLevel = buf.readInt();
                    float minTimeMultiplier = buf.readFloat();
                    float maxTimeMultiplier = buf.readFloat();

                    ((TemporalDisjunctionUnitBlockEntity) blockEntity).maxFieldSize = maxFieldSize;
                    ((TemporalDisjunctionUnitBlockEntity) blockEntity).fieldExtensionLevel = fieldExtensionLevel;
                    ((TemporalDisjunctionUnitBlockEntity) blockEntity).temporalIntensityLevel = temporalIntensityLevel;
                    ((TemporalDisjunctionUnitBlockEntity) blockEntity).minTimeMultiplier = minTimeMultiplier;
                    ((TemporalDisjunctionUnitBlockEntity) blockEntity).maxTimeMultiplier = maxTimeMultiplier;
                }
            }


        });


        ClientPlayNetworking.registerGlobalReceiver(SoundS2CPacket.ID, (packet, context) -> {


            PacketByteBuf packetByteBuf = packet.asBuf();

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


            long soundDurationRemaning = packetByteBuf.readLong();


            SoundInstance sound = null;
            if (soundClass.equals(PositionedSoundInstance.class.getName())) {
                SoundCategory soundCategory1 = null;

                try {
                    soundCategory1 = SoundCategory.valueOf(soundCategory.toUpperCase());
                } catch (IllegalArgumentException e) {

                    soundCategory1 = SoundCategory.valueOf(soundCategory.toUpperCase() + "S");

                }
                sound = new PositionedSoundInstance(id, soundCategory1, volume, pitch, SoundInstance.createRandom(), repeat, repeatDelay, SoundInstance.AttenuationType.valueOf(attenuationType.toUpperCase()), pos.x, pos.y, pos.z, looping);


            }


            if (sound != null) {
                SoundInstance finalSound = sound;
                context.client().submit(() -> {
                    if (soundDurationRemaning > 0) {
                        soundSeekMap.put(finalSound, soundDurationRemaning);
                    }

                    MinecraftClient.getInstance().getSoundManager().play(finalSound);


                });

            }

        });

        ClientPlayNetworking.registerGlobalReceiver(RegionDequeueS2CPacket.ID, (packet, context) -> {

            String id = packet.asBuf().readString();

            TemporalDisjunctionUnitClient.deEncapsulateRegionClient(id);


        });


        ClientPlayNetworking.registerGlobalReceiver(ParticleS2CPacket.ID, (packet, context) -> {
            PacketByteBuf buf = packet.asBuf();

            Vec3d pos = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());


            Vec3d velocity = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            NbtCompound nbt = buf.readNbt();
            ParticleEffect particleEffect = nbt.get("data", ParticleTypes.TYPE_CODEC).get();
            Particle particle = ((IParticleManager) context.client().particleManager).invokeCreateParticle(particleEffect, pos.x, pos.y, pos.z, velocity.x, velocity.y, velocity.z);
            particle.setMaxAge(3);
            context.client().submit(() -> {
                context.client().particleManager.addParticle(particle);
            });


        });


        ClientPlayNetworking.registerGlobalReceiver(PlayerOpenClientScreenS2CPacket.ID, (packet, context) -> {


            PacketByteBuf buf = packet.asBuf();

            String screen = buf.readString();

            BlockPos blockPos = screen.equals("structureblock_screen") ? buf.readBlockPos() : null;

            MinecraftClient client = context.client();

            client.submit(() -> {

                if (client.player == null || client.world == null) {
                    return;
                }

                if (screen.equals("death_screen")) {
                    client.setScreen(new DeathScreen(Text.literal("Test"), false, client.player));

                } else if (screen.equals("creativeinventory_screen")) {
                    client.setScreen(new CreativeInventoryScreen(client.player, FeatureFlags.VANILLA_FEATURES, true));

                } else if (screen.equals("inventory_screen")) {
                    client.setScreen(new InventoryScreen(client.player));

                } else if (blockPos != null) {
                    BlockEntity blockEntity = client.world.getBlockEntity(blockPos);
                    if (blockEntity instanceof StructureBlockBlockEntity) {
                        client.player.openStructureBlockScreen((StructureBlockBlockEntity) blockEntity);
                    }

                }


            });

        });

        ClientPlayNetworking.registerGlobalReceiver(RegionClearS2CPacket.ID, (packet, context) -> {

            TemporalDisjunctionUnitClient.clearClient();


        });

        ClientPlayNetworking.registerGlobalReceiver(PlayerHandSwingS2CPacket.ID, (packet, context) -> {

            PacketByteBuf buf = packet.asBuf();
            Hand hand = buf.readEnumConstant(Hand.class);

            boolean bl = buf.readBoolean();

            if (MinecraftClient.getInstance() != null && MinecraftClient.getInstance().player != null) {
                ClientPlayerEntity player = MinecraftClient.getInstance().player;

                player.swingHand(hand);

            }

        });

        ClientPlayNetworking.registerGlobalReceiver(PlayerCloseScreenS2CPacket.ID, (packet, context) -> {

            context.client().submit(() -> {

                context.client().setScreen((Screen) null);

            });


        });


        ClientPlayNetworking.registerGlobalReceiver(CreativeInventorySelectTabS2CPacket.ID, (packet, context) -> {

            PacketByteBuf buf = packet.asBuf();

            NbtCompound tab = buf.readNbt();


            MinecraftClient client = context.client();

            if (client.player != null) {
                client.submit(() -> {

                    if (client.currentScreen instanceof CreativeInventoryScreen) {


                        ((ICreativeInventoryScreen) client.currentScreen).invokeSetSelectedTab(tab.get("itemGroup", Registries.ITEM_GROUP.getCodec()).get());
                    }


                });
            }


        });

        ClientCommandRegistrationCallback.EVENT.register(new ClientCommandRegistrationCallback() {
            @Override
            public void register(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandRegistryAccess registryAccess) {

                dispatcher.register(ClientCommandManager.literal("tempoClientStats").executes(context -> {


                    try {

//					ServerPlayerEntity player = context.getSource().getPlayer();
//
//					player.sendMessage(Text.literal("Engine total  size: " + Engine.size()), false);
//

//
                        Permission.Level permission = new Permission.Level(PermissionLevel.fromLevel(2));
                        if (context.getSource().getPlayer().getPermissions().hasPermission(permission)) {

                            ClientPlayerEntity player = context.getSource().getPlayer();

                            AbstractClientPlayerEntity otherPlayer = context.getSource().getWorld().getPlayers().stream().filter(player1 -> !player.getUuid().equals(player1.getUuid())).findFirst().orElse(null);

//
                            if (otherPlayer != null)
                                context.getSource().sendFeedback(Text.literal("HMM: " + ((LivingEntityAccessor) otherPlayer).hasTemporalInsulation() + " " + TemporalDisjunctionUnitClient.isEntityImmune(otherPlayer)) );
//
//					player.sendMessage(Text.literal("Free memory, in megabytes: " + (double) (presumableFreeMemory / (1024 * 1024))), false);

                            context.getSource().sendFeedback(Text.literal("Sound map size:" + TemporalDisjunctionMod.soundDurationMap.size()));
                            context.getSource().sendFeedback(Text.literal("Sound map size 2:" + TemporalDisjunctionModClient.soundRewindPointsMap.size()));
//					context.getSource().sendFeedback(Text.literal("attributes" + attributeContainerMap.size() + " / " + attributeInstanceMap.size() ),false);
//					context.getSource().sendFeedback(Text.literal("velocity " + entityVelocityMap.size()),false);
//;
                            context.getSource().sendFeedback(Text.literal("Sound map size 3: " + TemporalDisjunctionModClient.soundSeekMap.size()));
//					context.getSource().sendFeedback(Text.literal("sound map "+ soundMap.size()),false);
                            context.getSource().sendFeedback(Text.literal("Sound map size 4: " + TemporalDisjunctionModClient.soundForwardPointsMap.size()));
                            context.getSource().sendFeedback(Text.literal("map 5:" + TemporalDisjunctionMod.entityVelocityMap.size()));
                            context.getSource().sendFeedback(Text.literal("map 8:" + TemporalDisjunctionMod.attributeContainerMap.size()));
                            context.getSource().sendFeedback(Text.literal("map 9:" + TemporalDisjunctionMod.attributeInstanceMap.size()));
                            context.getSource().sendFeedback(Text.literal("map 10:" + RewindEngine.size()));
                            context.getSource().sendFeedback(Text.literal("map 15: " + loopingSoundPrevIsRewindMap.size()));
                            context.getSource().sendFeedback(Text.literal("Total Disjunction Field Indices (Client) " + TemporalDisjunctionUnitClient.clientIndex.size()));

                            if (RewindEngine.latestMemoryBundle != null)
                                context.getSource().sendFeedback(Text.literal("map 11 bundle type: " + RewindEngine.latestMemoryBundle.type.name()));

//
                        } else {
                            context.getSource().sendFeedback(Text.literal("Not enough permission to execute the command"));

                        }

                    } catch (Exception e) {
                        e.printStackTrace();
                    }


                    return 1;

                }));
            }
        });

    }

    public static final ExecutorService adjustSoundExecutor = Executors.newSingleThreadExecutor();

    public static void adjustSoundsIn(DisjunctionField region) {
        adjustSoundExecutor.submit(() -> {


            SoundSystem soundSystem = ((ISoundManager) MinecraftClient.getInstance().getSoundManager()).getSoundSystem();

            Map<SoundInstance, Channel.SourceManager> sources = ((ISoundSystem) soundSystem).getSources();
            List<SoundInstance> sourceSet = new ArrayList<>(sources.keySet());


            for (int i = 0; i < sourceSet.size(); i++) {
                SoundInstance soundInstance = sourceSet.get(i);


                Vec3d pos = new Vec3d(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ());


                //adjust streamed sounds
                if (region.contains(pos) && soundInstance.getCategory() != SoundCategory.MUSIC && soundInstance.getCategory() != SoundCategory.UI
                        && soundInstance.getSound() != null && soundInstance.getSound().isStreamed()) {


                    Sound sound = soundInstance.getSound();
                    long[] forwardPoint = TemporalDisjunctionModClient.soundForwardPointsMap.getOrDefault(soundInstance, new long[]{
                            -5L
                    });
                    long[] rewindPoint = TemporalDisjunctionModClient.soundRewindPointsMap.getOrDefault(soundInstance, new long[]{
                            -5L
                    });

                    if (forwardPoint[0] != -5L) {
                        long stopTime = Util.getMeasuringTimeMs();
                        long forwardSeekPoint = forwardPoint[1];
                        long forwardStartPoint = forwardPoint[0];
                        long timePassed = stopTime - forwardStartPoint;
                        float timeMultiplier = forwardPoint[2] / 1000.0f;
                        long currentTime = forwardSeekPoint + (long) (timePassed * timeMultiplier);
//                        TemporalDisjunctionMod.LOGGER.info("forwarding sound " + soundInstance.getId() + " stopped approximately at time(seconds offset)=" + (float) (currentTime) / 1000.0f + "!");
                        TemporalDisjunctionModClient.soundForwardPointsMap.remove(soundInstance);

                        sources.get(soundInstance).run((source) -> {
                            AudioStream stream = ((ISource) source).getStream();
                            boolean shouldSkipPlaying = false;

                            if (stream instanceof OggAudioStream || stream instanceof RepeatingAudioStream) {
                                try {
                                    long fullTime = (long) (OggStreamDurationExtractor.getDuration(sound.getIdentifier(), (OggAudioStream) stream) * 1000);

                                    if (currentTime < fullTime) {
                                        soundSeekMap.put(soundInstance,
                                                region.isRewind ? (fullTime - (currentTime % fullTime)) :
                                                        currentTime);
                                    } else {
                                        shouldSkipPlaying = true;
                                    }

                                } catch (Exception e) {
                                    e.printStackTrace();
                                }

                            }

                            source.stop();


                            if (!shouldSkipPlaying) {

                                MinecraftClient.getInstance().getSoundManager().play(soundInstance);

                            }

                        });
                    } else if (rewindPoint[0] != -5L) {
                        long stopTime = Util.getMeasuringTimeMs();
                        long rewindSeekPoint = rewindPoint[1]; //note that this is counted from backwards!
                        long rewindStartPoint = rewindPoint[0];
                        long timePassed = stopTime - rewindStartPoint;
                        float timeMultiplier = rewindPoint[2] / 1000.0f;

                        TemporalDisjunctionModClient.soundRewindPointsMap.remove(soundInstance);

                        sources.get(soundInstance).run((source) -> {
                            AudioStream stream = ((ISource) source).getStream();
                            boolean shouldSkipPlaying = false;

                            if (stream instanceof OggAudioStream || stream instanceof RepeatingAudioStream) {
                                try {
                                    long fullTime = (long) (OggStreamDurationExtractor.getDuration(sound.getIdentifier(), (OggAudioStream) stream) * 1000);
                                    long currentTime = (fullTime - rewindSeekPoint) - (long) (timePassed * timeMultiplier);
//                                    TemporalDisjunctionMod.LOGGER.info("rewinding sound " + soundInstance.getId() + " stopped approximately at time(seconds offset, calculated as if the sound was not rewinding)=" + (float) (currentTime) / 1000.0f + "!");
                                    if (currentTime <= 0) {
                                        shouldSkipPlaying = true;
                                    } else {
                                        soundSeekMap.put(soundInstance, region.isRewind ? (fullTime - (currentTime % fullTime)) :
                                                currentTime);
                                    }
                                } catch (Exception e) {
                                    throw new RuntimeException(e);
                                }

                            }

                            source.stop();

                            if (!shouldSkipPlaying) {
                                MinecraftClient.getInstance().getSoundManager().play(soundInstance);

                            }

                        });
                    }


                }
            }
        });

    }

}
