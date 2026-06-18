package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.client.*;
import com.infiniteplay.temporaldisjunction.packets.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

public class TemporalDisjunctionModClient implements ClientModInitializer {

    public static ScheduledExecutorService packetExecutor = Executors.newScheduledThreadPool(8);

    public static String currentServerAddress = "localhost";

    public static float MAX_TIME_MULTIPLIER_MAGNITUDE = 5.0f;


    @Override
    public void onInitializeClient() {


        ClientTickEvents.END_CLIENT_TICK.register(ClientRewindSoundManager::tick);

        ItemTooltipCallback.EVENT.register(((itemStack, tooltipContext, tooltipType, list) -> {
            if (itemStack.is(ModItems.MTDU)) {
                list.add(Component.translatable("screen.temporaldisjunction.mtdu").withStyle(ChatFormatting.DARK_AQUA));
                list.add(Component.translatable("itemtooltip.temporaldisjunction.mtdu_config_line_1").withStyle(ChatFormatting.GOLD));
                list.add(Component.translatable("itemtooltip.temporaldisjunction.mtdu_config_line_2").withStyle(ChatFormatting.GOLD));
                list.add(Component.translatable("itemtooltip.temporaldisjunction.permanent_temporal_insulation").withStyle(ChatFormatting.GRAY));
            } else if (itemStack.is(ModItems.TEMPORAL_INSULATOR_HELMET)) {
                list.add(Component.translatable("itemtooltip.temporaldisjunction.permanent_temporal_insulation").withStyle(ChatFormatting.GRAY));
            } else if (itemStack.is(ModItems.TEMPORAL_INSULATOR_CHESTPLATE)) {
                list.add(Component.translatable("itemtooltip.temporaldisjunction.permanent_temporal_insulation").withStyle(ChatFormatting.GRAY));
            } else if (itemStack.is(ModItems.TEMPORAL_INSULATOR_LEGGINGS)) {
                list.add(Component.translatable("itemtooltip.temporaldisjunction.permanent_temporal_insulation").withStyle(ChatFormatting.GRAY));
            } else if (itemStack.is(ModItems.TEMPORAL_INSULATOR_BOOTS)) {
                list.add(Component.translatable("itemtooltip.temporaldisjunction.permanent_temporal_insulation").withStyle(ChatFormatting.GRAY));
            }
        }));

        UseItemCallback.EVENT.register((user, world, hand) -> {

            Minecraft client = Minecraft.getInstance();

            ItemStack stack = user.getItemInHand(hand);

            if (client.player != null && stack.is(ModItems.MTDU) && hand == InteractionHand.MAIN_HAND && user.getUUID().equals(client.player.getUUID())) {
                int slot = user.getInventory().getSelectedSlot();
                int fieldExtensionLevel = EnchantmentUtils.getLevel(stack, ModEnchantmentEffects.FIELD_EXTENSION);
                float maxFieldSize = EnchantmentUtils.getMaxFieldSize(fieldExtensionLevel);
                int temporalIntensityLevel = EnchantmentUtils.getLevel(stack, ModEnchantmentEffects.TEMPORAL_INTENSITY);
                float minTimeMultiplier = EnchantmentUtils.getMinMultiplier(temporalIntensityLevel);
                float maxTimeMultiplier = EnchantmentUtils.getMaxMultiplier(temporalIntensityLevel);
                float timeMultiplier = stack.getOrDefault(ModComponents.TIME_MULTIPLIER, 1.0f);
                Mirror mirror = Mirror.valueOf(stack.getOrDefault(ModComponents.MIRROR, "NONE"));
                Rotation rotation = Rotation.valueOf(stack.getOrDefault(ModComponents.ROTATION, "NONE"));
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

            return InteractionResult.PASS;
        });


        LevelRenderEvents.BEFORE_TRANSLUCENT_TERRAIN.register(context -> {

            for (String dimension : TemporalDisjunctionUnitClient.dimensionRegionsClientMap.keySet()) {
                for (DisjunctionField field : TemporalDisjunctionUnitClient.dimensionRegionsClientMap.get(dimension).values()) {
                    if (!field.shouldShowBoundingBox) {
                        continue;
                    }
                    Vec3 lowerBounds = field.getLowerBounds();
                    Vec3 upperBounds = field.getUpperBounds();
                    Vec3 camPos = context.gameRenderer().getMainCamera().position();
                    PoseStack matrices = context.poseStack();

                    double minX = lowerBounds.x - camPos.x;
                    double minY = lowerBounds.y - camPos.y;
                    double minZ = lowerBounds.z - camPos.z;

                    double maxX = upperBounds.x + 1 - camPos.x;
                    double maxY = upperBounds.y + 1 - camPos.y;
                    double maxZ = upperBounds.z + 1 - camPos.z;

                    float[] rgba = ModUtils.getRegionColorForTimeMultiplier(
                            field.getRawTimeMultiplier(), MAX_TIME_MULTIPLIER_MAGNITUDE, 0.5f
                    );

                    matrices.pushPose();

                    float zFightingCounterOffset = 0.01f;
                    float time = Util.getMillis() / 1000.0f;

                    // Base field volume.
                    TemporalRenderUtils.drawFilledCube(
                            matrices,
                            context.bufferSource(),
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

                    matrices.popPose();

                }
            }
        });





        ClientPlayNetworking.registerGlobalReceiver(SlotS2CPacket.ID, (packet, context) -> {

            FriendlyByteBuf buf = packet.asBuf();
            int slot = buf.readInt();

            context.client().player.getInventory().setSelectedSlot(slot);


        });

        ClientPlayNetworking.registerGlobalReceiver(RegionUpdateQuickS2CPacket.ID, (packet, context) -> {
            FriendlyByteBuf buf = packet.asBuf();
            String id = buf.readUtf();
            Vec3 lowerBounds = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            Vec3 upperBounds = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            TemporalDisjunctionUnitClient.updateRegionClientQuick(lowerBounds, upperBounds, id);

        });

        ClientPlayNetworking.registerGlobalReceiver(RegionUpdateS2CPacket.ID, (packet, context) -> {

            FriendlyByteBuf buf = packet.asBuf();

            String id = buf.readUtf();
            Vec3 lowerBounds = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            Vec3 upperBounds = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            float timeMultiplier = buf.readFloat();
            boolean showBoundingBox = buf.readBoolean();
            String newDimension = buf.readUtf();

            TemporalDisjunctionUnitClient.updateRegionClient(lowerBounds, upperBounds, timeMultiplier, id, showBoundingBox, newDimension);


        });

        ClientPlayNetworking.registerGlobalReceiver(RegionClockS2CPacket.ID, (packet, context) -> {
            FriendlyByteBuf buf = packet.asBuf();
            String id = buf.readUtf();
            String dimension = buf.readUtf();
            long time = buf.readLong();
            long timeOfDay = buf.readLong();

            TemporalDisjunctionUnitClient.updateRegionClockClient(id, dimension, time, timeOfDay);
        });


        ClientPlayNetworking.registerGlobalReceiver(RegionEnqueueS2CPacket.ID, (packet, context) -> {

            FriendlyByteBuf buf = packet.asBuf();

            String id = buf.readUtf();

            Vec3 lowerBounds = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());

            Vec3 upperBounds = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());


            float timeMultiplier = buf.readFloat();

            String dimension = buf.readUtf();

            boolean isRewind = buf.readBoolean();

            boolean showBoundingBox = buf.readBoolean();


            TemporalDisjunctionUnitClient.encapsulateRegionClient(lowerBounds, upperBounds, timeMultiplier, dimension, id, isRewind, showBoundingBox);


        });

        ClientPlayNetworking.registerGlobalReceiver(GlobalTimeConfigS2CPacket.ID, (packet, context) -> {

            FriendlyByteBuf buf = packet.asBuf();

            MAX_TIME_MULTIPLIER_MAGNITUDE = buf.readFloat();

        });

        ClientPlayNetworking.registerGlobalReceiver(TDUBlockEntitySyncS2CPacket.ID, (packet, context) -> {
            FriendlyByteBuf buf = packet.asBuf();
            BlockPos blockPos = buf.readBlockPos();
            if (context.client() != null && context.client().level != null) {
                BlockEntity blockEntity = context.client().level.getBlockEntity(blockPos);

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


        ClientPlayNetworking.registerGlobalReceiver(RewindOneShotSoundS2CPacket.ID, (packet, context) ->
                context.client().submit(() -> ClientRewindSoundManager.playOneShot(context.client(), packet)));

        ClientPlayNetworking.registerGlobalReceiver(RewindLevelEventS2CPacket.ID, (packet, context) ->
                context.client().submit(() -> {
                    if (context.client().level == null) {
                        return;
                    }
                    if (packet.global()) {
                        context.client().level.globalLevelEvent(
                                packet.levelEventId(), packet.position(), packet.data()
                        );
                    } else {
                        context.client().level.levelEvent(
                                null, packet.levelEventId(), packet.position(), packet.data()
                        );
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(RewindSoundSessionStartS2CPacket.ID, (packet, context) ->
                context.client().submit(() -> ClientRewindSoundManager.startSession(context.client(), packet)));
        ClientPlayNetworking.registerGlobalReceiver(RewindSoundSessionStopS2CPacket.ID, (packet, context) ->
                context.client().submit(() -> ClientRewindSoundManager.stopSession(context.client(), packet.sessionId())));
        ClientPlayNetworking.registerGlobalReceiver(RewindSoundSessionSeekS2CPacket.ID, (packet, context) ->
                context.client().submit(() -> ClientRewindSoundManager.seekSession(context.client(), packet)));

        ClientPlayNetworking.registerGlobalReceiver(RegionDequeueS2CPacket.ID, (packet, context) -> {

            String id = packet.asBuf().readUtf();

            TemporalDisjunctionUnitClient.deEncapsulateRegionClient(id);


        });


        ClientPlayNetworking.registerGlobalReceiver(PlayerOpenClientScreenS2CPacket.ID, (packet, context) -> {


            FriendlyByteBuf buf = packet.asBuf();

            String screen = buf.readUtf();

            BlockPos blockPos = screen.equals("structureblock_screen") ? buf.readBlockPos() : null;

            Minecraft client = context.client();

            client.submit(() -> {

                if (client.player == null || client.level == null) {
                    return;
                }

                if (screen.equals("death_screen")) {
                    client.setScreen(new DeathScreen(Component.literal("Test"), false, client.player));

                } else if (screen.equals("creativeinventory_screen")) {
                    client.setScreen(new CreativeModeInventoryScreen(client.player, FeatureFlags.VANILLA_SET, true));

                } else if (screen.equals("inventory_screen")) {
                    client.setScreen(new InventoryScreen(client.player));

                } else if (blockPos != null) {
                    BlockEntity blockEntity = client.level.getBlockEntity(blockPos);
                    if (blockEntity instanceof StructureBlockEntity) {
                        client.player.openStructureBlock((StructureBlockEntity) blockEntity);
                    }

                }


            });

        });

        ClientPlayNetworking.registerGlobalReceiver(RegionClearS2CPacket.ID, (packet, context) -> {

            TemporalDisjunctionUnitClient.clearClient();


        });

        ClientPlayNetworking.registerGlobalReceiver(PlayerHandSwingS2CPacket.ID, (packet, context) -> {

            FriendlyByteBuf buf = packet.asBuf();
            InteractionHand hand = buf.readEnum(InteractionHand.class);

            boolean bl = buf.readBoolean();

            if (Minecraft.getInstance() != null && Minecraft.getInstance().player != null) {
                LocalPlayer player = Minecraft.getInstance().player;

                player.swing(hand);

            }

        });

        ClientPlayNetworking.registerGlobalReceiver(PlayerCloseScreenS2CPacket.ID, (packet, context) -> {

            context.client().submit(() -> {

                context.client().setScreen((Screen) null);

            });


        });


        ClientPlayNetworking.registerGlobalReceiver(CreativeInventorySelectTabS2CPacket.ID, (packet, context) -> {

            FriendlyByteBuf buf = packet.asBuf();

            CompoundTag tab = buf.readNbt();


            Minecraft client = context.client();

            if (client.player != null) {
                client.submit(() -> {

                    if (client.screen instanceof CreativeModeInventoryScreen) {


                        ((ICreativeInventoryScreen) client.screen).invokeSetSelectedTab(tab.read("itemGroup", BuiltInRegistries.CREATIVE_MODE_TAB.byNameCodec()).get());
                    }


                });
            }


        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommands.literal("tempoClientStats").executes(context -> {


                try {

//					ServerPlayer player = context.getSource().getPlayer();
//
//					player.sendMessage(Text.literal("Engine total  size: " + Engine.size()), false);
//

//
                    Permission permission = new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS);
                    if (context.getSource().getPlayer().permissions().hasPermission(permission)) {

                        LocalPlayer player = context.getSource().getPlayer();

                        AbstractClientPlayer otherPlayer = context.getSource().getLevel().players().stream().filter(player1 -> !player.getUUID().equals(player1.getUUID())).findFirst().orElse(null);

//
                        if (otherPlayer != null)
                            context.getSource().sendFeedback(Component.literal("HMM: " + ((LivingEntityAccessor) otherPlayer).hasTemporalInsulation() + " " + TemporalDisjunctionUnitClient.isEntityImmune(otherPlayer)) );
//
//					player.sendMessage(Text.literal("Free memory, in megabytes: " + (double) (presumableFreeMemory / (1024 * 1024))), false);

                        context.getSource().sendFeedback(Component.literal("Sound map size:" + TemporalDisjunctionMod.soundDurationMap.size()));
//					context.getSource().sendFeedback(Text.literal("attributes" + attributeContainerMap.size() + " / " + attributeInstanceMap.size() ),false);
//					context.getSource().sendFeedback(Text.literal("velocity " + entityVelocityMap.size()),false);
//;
//					context.getSource().sendFeedback(Text.literal("sound map "+ soundMap.size()),false);
                        context.getSource().sendFeedback(Component.literal("map 5:" + TemporalDisjunctionMod.entityVelocityMap.size()));
                        context.getSource().sendFeedback(Component.literal("map 8:" + TemporalDisjunctionMod.attributeContainerMap.size()));
                        context.getSource().sendFeedback(Component.literal("map 9:" + TemporalDisjunctionMod.attributeInstanceMap.size()));
                        context.getSource().sendFeedback(Component.literal("map 10:" + RewindEngine.size()));
                        context.getSource().sendFeedback(Component.literal("Total Disjunction Field Indices (Client) " + TemporalDisjunctionUnitClient.clientIndex.size()));
                        context.getSource().sendFeedback(Component.literal(
                                "Reverse cache ready/preparing, missing assets, playback failures: "
                                        + ReverseSoundCache.isReady() + "/"
                                        + ReverseSoundCache.isPreparing() + ", "
                                        + ClientRewindSoundManager.missingReverseAssets.sum() + ", "
                                        + ClientRewindSoundManager.playbackFailures.sum()
                        ));

                        if (RewindEngine.latestMemoryBundle != null)
                            context.getSource().sendFeedback(Component.literal("map 11 bundle type: " + RewindEngine.latestMemoryBundle.type.name()));

//
                    } else {
                        context.getSource().sendFeedback(Component.literal("Not enough permission to execute the command"));

                    }

                } catch (Exception e) {
                    e.printStackTrace();
                }


                return 1;
            }));
        });

    }

    public static void adjustSoundsIn(DisjunctionField region) {
        ClientRewindSoundManager.onRegionChanged(region);
    }

}
