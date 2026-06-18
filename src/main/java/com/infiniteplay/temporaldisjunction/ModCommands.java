package com.infiniteplay.temporaldisjunction;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import net.minecraft.core.BlockPos;
import net.minecraft.commands.arguments.MessageArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ConcurrentHashMap;

import static com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod.*;

public class ModCommands {

    private static boolean hasModeratorPermission(CommandSourceStack source) {
        return Commands.LEVEL_GAMEMASTERS.check(source.permissions());
    }

    public static void initialize(CommandDispatcher<CommandSourceStack> dispatcher) {
        register(dispatcher);
        FieldTimeCommand.register(dispatcher);
        FieldWeatherCommand.register(dispatcher);
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("clearRewindData").executes(context -> {
            if (hasModeratorPermission(context.getSource())) {
                RewindEngine.clear();
                context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.rewind_data_cleared"), false);
            } else {
                context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
            }

            return 1;

        }));

        dispatcher.register(Commands.literal("setRewindSaveLimit").then(Commands
                .argument("seconds", LongArgumentType.longArg()).executes(context -> {
                    if (hasModeratorPermission(context.getSource())) {
                        int seconds = (int) LongArgumentType.getLong(context, "seconds");
                        if (seconds < 0) {
                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.negative_max_rewind_save_limit").withStyle(ChatFormatting.RED), false);
                            return -1;
                        }
                        RewindEngine.setMaxSaveTime(seconds);
                        context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.max_rewind_save_limit_feedback", RewindEngine.maxSaveTime / 20), false);
                    } else {
                        context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
                    }
                    return 1;

                })));

        dispatcher.register(Commands.literal("setRewindMaxEventsPerTickLimit").then(Commands
                .argument("count", LongArgumentType.longArg()).executes(context -> {
                    if (hasModeratorPermission(context.getSource())) {
                        int count = (int) LongArgumentType.getLong(context, "count");
                        if (count < 0) {
                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.max_events_per_tick_negative").withStyle(ChatFormatting.RED), false);
                            return -1;
                        }
                        RewindEngine.setMaxEntriesPerKey(count);
                        context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.max_events_per_tick_feedback", RewindEngine.maxEntriesPerKey), false);
                    } else {
                        context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
                    }
                    return 1;

                })));


        dispatcher.register(Commands.literal("tempoDebugStats").executes(context -> {

            try {


                if (hasModeratorPermission(context.getSource())) {
                    long allocatedMemory = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory());
                    long presumableFreeMemory = Runtime.getRuntime().maxMemory() - allocatedMemory;

//
//					player.sendSystemMessage(Component.literal("Free memory, in megabytes: " + (double) (presumableFreeMemory / (1024 * 1024))), false);

                    context.getSource().sendSuccess(() -> Component.literal("Rewind total ticks: " + RewindEngine.size()), false);
                    context.getSource().sendSuccess(() -> Component.literal("Rewind total events count: " + RewindEngine.totalSize()), false);
                    context.getSource().sendSuccess(() -> Component.literal("attributes: " + attributeContainerMap.size() + " / " + attributeInstanceMap.size()), false);
                    context.getSource().sendSuccess(() -> Component.literal("velocity: " + entityVelocityMap.size()), false);

                    context.getSource().sendSuccess(() -> Component.literal("block entity: " + trackedBlockEntities.size()), false);
                    context.getSource().sendSuccess(() -> Component.literal("sound map: " + soundDurationMap.size()), false);
                    context.getSource().sendSuccess(() -> Component.literal("clock map: " + SharedRegionClockManager.clockMap.size()), false);
                    context.getSource().sendSuccess(() -> Component.literal("custom accumulators count: " + SharedRegionClockManager.clockMap.values().stream().mapToInt(clock -> clock.customAccumulators.size()).sum()), false);
                    context.getSource().sendSuccess(() -> Component.literal("average tick duration: " + Math.round(SharedRegionClockManager.averageTickDuration / 1000000.0) + "ms"), false);
                    context.getSource().sendSuccess(() -> Component.literal("Total Disjunction Fields Count: " + TemporalDisjunctionUnit.dimensionRegionsServerMap.size()), false);
                    if (context.getSource().getPlayer() != null) {
                        context.getSource().sendSuccess(() -> Component.literal("current loaded chunk: " + context.getSource().getPlayer().level().getChunkSource().getLoadedChunksCount()), false);


                    }
                    context.getSource().sendSuccess(() -> Component.literal("Total Disjunction Field Indices: " + TemporalDisjunctionUnit.serverIndex.size()), false);
                    context.getSource().sendSuccess(() -> Component.literal("Free memory, in megabytes: " + (double) (presumableFreeMemory / (1024 * 1024))), false);
                    context.getSource().sendSuccess(() -> Component.literal("Max Rewind Save Limit: " + RewindEngine.maxSaveTime + " tick(s)"), false);


                } else {
                    context.getSource().sendSuccess(() -> Component.literal("Not enough permission to execute the command"), false);

                }

            } catch (Exception e) {
                e.printStackTrace();
            }


            return 1;

        }));

        dispatcher.register(Commands.literal("tempoPlayerSpawn").executes(context -> {
            ServerPlayer player = context.getSource().getPlayer();
            if (player == null) {
                context.getSource().sendSuccess(() -> Component.literal("Player spawn: command source is not a player").withStyle(ChatFormatting.RED), false);
                return -1;
            }

            sendPlayerSpawnInfo(context.getSource(), player);
            return 1;
        }));

        dispatcher.register(Commands.literal("tempoWorldSpawn").executes(context -> {
            sendWorldSpawnInfo(context.getSource());
            return 1;
        }));


        dispatcher.register(Commands.literal("tempoStats").executes(context -> {

            try {


                if (hasModeratorPermission(context.getSource())) {
                    long allocatedMemory = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory());
                    long presumableFreeMemory = Runtime.getRuntime().maxMemory() - allocatedMemory;
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.rewind_total_seconds", RewindEngine.size() / 20.0f), false);
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.rewind_total_events", RewindEngine.totalSize()), false);
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.rewind_average_events", RewindEngine.averageSize()), false);
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.max_time_multiplier", (float) 50_000_000L / MAX_NANOSECONDS_PER_TICK), false);
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.average_tick_ms", Math.round(SharedRegionClockManager.averageTickDuration / 1000000.0)), false);
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.free_ram", (double) (presumableFreeMemory / (1024 * 1024))), false);
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.total_disjunction_fields", TemporalDisjunctionUnit.dimensionRegionsServerMap.values().stream().mapToLong(ConcurrentHashMap::size).sum()), false);
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.max_rewind_save_limit", RewindEngine.maxSaveTime / 20), false);
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.max_rewind_events_per_tick", RewindEngine.maxEntriesPerKey), false);

                } else {
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);

                }

            } catch (Exception e) {
                e.printStackTrace();
            }


            return 1;

        }));

        dispatcher.register(Commands.literal("setMaxTimeMultiplierMagnitude").then(Commands
                .argument("magnitude", FloatArgumentType.floatArg())
                .executes(context -> {

                    if (hasModeratorPermission(context.getSource())) {
                        float magnitude = FloatArgumentType.getFloat(context, "magnitude");
                        if (TemporalDisjunctionUnit.updateMaxTimeMultiplierMagnitude(magnitude)) {
                            context.getSource().sendSuccess(() ->
                                    Component.translatable("command.temporaldisjunction.set_max_time_multiplier_success", magnitude), false);
                        } else {
                            context.getSource().sendSuccess(() ->
                                    Component.translatable("command.temporaldisjunction.set_max_time_multiplier_fail").withStyle(ChatFormatting.RED), false);
                        }
                    } else {
                        context.getSource().sendSuccess(() ->
                                Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
                    }

                    return 1;
                })));


        dispatcher.register(Commands.literal("tempoGenerate").then(Commands
                .argument("lowerBounds", Vec3Argument.vec3()).then(
                        Commands.argument("upperBounds", Vec3Argument.vec3()).then(
                                Commands.argument("timeMultiplier", DoubleArgumentType.doubleArg()).then(
                                        Commands.argument("name", MessageArgument.message()).executes(context -> {
                                            if (!hasModeratorPermission(context.getSource())) {
                                                context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
                                            }

                                            Vec3 pos1 = Vec3Argument.getVec3(context, "lowerBounds");
                                            Vec3 pos2 = Vec3Argument.getVec3(context, "upperBounds");
                                            AABB box = new AABB(pos1, pos2);
                                            if (box.getXsize() > 512 || box.getZsize() > 512) {
                                                context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_size_exceeded").withStyle(ChatFormatting.RED), false);
                                                return -1;
                                            }
                                            double timeMultiplier = DoubleArgumentType.getDouble(context, "timeMultiplier");
                                            String name = MessageArgument.getMessage(context, "name").getString();
                                            DisjunctionField field = TemporalDisjunctionUnit.encapsulateRegionServer(new Vec3(pos1.x, pos1.y, pos1.z), new Vec3(pos2.x, pos2.y, pos2.z), (float) timeMultiplier, context.getSource().getLevel().dimension().identifier().toString(), name);
                                            if (field == null) {
                                                context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_already_exists", name).withStyle(ChatFormatting.RED), false);
                                            } else {
                                                context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_generated", name), false);
                                            }
                                            return 1;
                                        })
                                )
                        )
                ))


        );


        dispatcher.register(Commands.literal("tempoDelete").then(Commands
                .argument("name", MessageArgument.message()).executes(context -> {

                    if (!hasModeratorPermission(context.getSource())) {
                        context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
                    }

                    try {
                        String name = MessageArgument.getMessage(context, "name").getString();
                        DisjunctionField field = TemporalDisjunctionUnit.deEncapsulateRegionServer(name);
                        if (field == null) {
                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_not_exist", name).withStyle(ChatFormatting.RED), false);
                        } else {
                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_deleted", name), false);
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }

                    return 1;

                })));
        dispatcher.register(Commands.literal("tempoDeleteAll").executes(context -> {

            if (!hasModeratorPermission(context.getSource())) {
                context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
                return -1;
            }
            try {
                int cnt = TemporalDisjunctionUnit.clearServer();
                if (cnt >= 1)
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.fields_deleted_count", cnt), false);
                else
                    context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_fields_deleted").withStyle(ChatFormatting.RED), false);
            } catch (Exception e) {
                e.printStackTrace();
            }

            return 1;
        }));

        dispatcher.register(Commands.literal("tempoRepairEntities")
                .executes(context -> repairEntities(context.getSource(), 64.0))
                .then(Commands.argument("radius", DoubleArgumentType.doubleArg(0.0, 256.0))
                        .executes(context -> repairEntities(context.getSource(), DoubleArgumentType.getDouble(context, "radius")))));


        dispatcher.register(Commands.literal("tempoSetCenterPos").then(Commands.argument("pos", Vec3Argument.vec3()).then(
                        Commands.argument("name", MessageArgument.message()).executes(
                                context -> {
                                    if (!hasModeratorPermission(context.getSource())) {
                                        context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
                                    }
                                    try {
                                        String name = MessageArgument.getMessage(context, "name").getString();
                                        boolean ok = TemporalDisjunctionUnit.setRegionCenterPosition(name, Vec3Argument.getVec3(context, "pos"), context.getSource().getLevel().dimension().identifier().toString());
                                        if (ok) {
                                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.set_center_success", name), false);
                                        } else {
                                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.set_center_fail").withStyle(ChatFormatting.RED), false);
                                        }
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                    return 1;
                                }
                        )
                )


        ));

        dispatcher.register(Commands.literal("tempoSetBounds").then(Commands.argument("lowerCorner", Vec3Argument.vec3()).then(
                        Commands.argument("upperCorner", Vec3Argument.vec3()).then(
                                Commands.argument("name", MessageArgument.message()).executes(context -> {
                                    if (!hasModeratorPermission(context.getSource())) {
                                        context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
                                    }
                                    try {
                                        Vec3 lowerBounds = Vec3Argument.getVec3(context, "lowerCorner");
                                        Vec3 upperBounds = Vec3Argument.getVec3(context, "upperCorner");
                                        AABB box = new AABB(lowerBounds, upperBounds);
                                        if (box.getXsize() > 512 || box.getZsize() > 512) {
                                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_size_exceeded").withStyle(ChatFormatting.RED), false);
                                            return -1;
                                        }
                                        String name = MessageArgument.getMessage(context, "name").getString();
                                        boolean ok = TemporalDisjunctionUnit.setRegionBounds(name, lowerBounds, upperBounds, context.getSource().getLevel().dimension().identifier().toString());
                                        if (ok) {
                                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.set_bounds_success", name), false);
                                        } else {
                                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.set_bounds_fail").withStyle(ChatFormatting.RED), false);
                                        }
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                    return 1;
                                })
                        )
                )


        ));


        dispatcher.register(Commands.literal("tempoSetTimeMultiplier").then(Commands.argument("timeMultiplier", FloatArgumentType.floatArg()).then(
                        Commands.argument("name", MessageArgument.message()).executes(
                                context -> {
                                    if (!hasModeratorPermission(context.getSource())) {
                                        context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
                                    }
                                    try {
                                        String name = MessageArgument.getMessage(context, "name").getString();
                                        float timeMultiplier = FloatArgumentType.getFloat(context, "timeMultiplier");

                                        boolean ok = TemporalDisjunctionUnit.setTimeMultiplier(name, timeMultiplier);
                                        if (ok) {
                                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.set_time_multiplier_success", name, timeMultiplier), false);
                                        } else {
                                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.set_time_multiplier_fail").withStyle(ChatFormatting.RED), false);
                                        }
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                    return 1;
                                }
                        )
                )


        ));

        dispatcher.register(Commands.literal("tempoSetShowBoundingBox").then(Commands.argument("show", BoolArgumentType.bool()).then(
                        Commands.argument("name", MessageArgument.message()).executes(
                                context -> {
                                    if (!hasModeratorPermission(context.getSource())) {
                                        context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
                                    }
                                    try {
                                        String name = MessageArgument.getMessage(context, "name").getString();
                                        boolean show = BoolArgumentType.getBool(context, "show");
                                        boolean ok = TemporalDisjunctionUnit.setRegionShowBoundingBox(name, show);
                                        if (ok) {
                                            context.getSource().sendSuccess(() -> show ? Component.translatable("command.temporaldisjunction.show_bb_success", name) : Component.translatable("command.temporaldisjunction.hide_bb_success", name), false);
                                        } else {
                                            context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.show_bb_fail", name).withStyle(ChatFormatting.RED), false);
                                        }
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                    return 1;
                                }
                        )
                )


        ));

        dispatcher.register(Commands.literal("tempoFindName").executes(context -> {
            if (!hasModeratorPermission(context.getSource())) {
                context.getSource().sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
            }
            ServerPlayer player = context.getSource().getPlayer();
            if (player == null) {
                return -1;
            }

            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.position(), player.level().dimension().identifier().toString());

            if (region != null) {
                player.sendSystemMessage(Component.translatable("command.temporaldisjunction.find_name_in", region.id), false);
            } else {
                player.sendSystemMessage(Component.translatable("command.temporaldisjunction.find_name_none").withStyle(ChatFormatting.RED), false);
            }


            return 1;

        }));
    }

    private static int repairEntities(CommandSourceStack source, double radius) {
        if (!hasModeratorPermission(source)) {
            source.sendSuccess(() -> Component.translatable("command.temporaldisjunction.no_op").withStyle(ChatFormatting.RED), false);
            return -1;
        }

        Vec3 center = source.getPosition();
        AABB area = new AABB(
                center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius
        );

        int repaired = 0;
        for (Entity entity : source.getLevel().getEntities((Entity) null, area, entity -> !(entity instanceof ServerPlayer))) {
            TemporalDisjunctionMod.entityVelocityMap.remove(entity.getUUID());
            entity.setNoGravity(false);
            entity.setTicksFrozen(0);
            entity.setDeltaMovement(Vec3.ZERO);
            entity.setOldPosAndRot();

            if (entity instanceof Mob mob) {
                mob.setNoAi(false);
                mob.setTarget(null);
                repaired++;
            } else if (entity instanceof LivingEntity livingEntity) {
                livingEntity.setPose(Pose.STANDING);
                livingEntity.refreshDimensions();
                livingEntity.setYBodyRot(livingEntity.getYRot());
                livingEntity.setYHeadRot(livingEntity.getYRot());
                repaired++;
            }
        }

        int finalRepaired = repaired;
        source.sendSuccess(() -> Component.literal("Repaired " + finalRepaired + " nearby entities."), false);
        return repaired;
    }

    private static void sendPlayerSpawnInfo(CommandSourceStack source, ServerPlayer player) {
        ServerPlayer.RespawnConfig respawnConfig = player.getRespawnConfig();
        if (respawnConfig == null) {
            source.sendSuccess(() -> Component.literal("Player spawn: unset"), false);
            return;
        }

        LevelData.RespawnData respawnData = respawnConfig.respawnData();
        source.sendSuccess(() -> Component.literal("Player spawn: " + formatBlockPos(respawnData.pos())), false);
    }

    private static void sendWorldSpawnInfo(CommandSourceStack source) {
        LevelData.RespawnData respawnData = source.getLevel().getRespawnData();
        String dimension = source.getLevel().dimension().identifier().toString();
        source.sendSuccess(() -> Component.literal("World spawn: " + dimension + " " + formatBlockPos(respawnData.pos())), false);
    }

    private static String formatBlockPos(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

}
