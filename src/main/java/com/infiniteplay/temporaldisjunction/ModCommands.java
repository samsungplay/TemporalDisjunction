package com.infiniteplay.temporaldisjunction;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import net.minecraft.command.argument.MessageArgumentType;
import net.minecraft.command.argument.Vec3ArgumentType;
import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.concurrent.ConcurrentHashMap;

import static com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod.*;

public class ModCommands {

    private static final Permission.Level MODERATOR_PERMISSION = new Permission.Level(PermissionLevel.fromLevel(2));

    public static void initialize(CommandDispatcher<ServerCommandSource> dispatcher) {
        register(dispatcher);
        FieldTimeCommand.register(dispatcher);
        FieldWeatherCommand.register(dispatcher);
    }

    private static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("clearRewindData").executes(context -> {
            if (context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                RewindEngine.entireMap.clear();
                context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.rewind_data_cleared"), false);
            } else {
                context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
            }

            return 1;

        }));

        dispatcher.register(CommandManager.literal("setRewindSaveLimit").then(CommandManager
                .argument("seconds", LongArgumentType.longArg()).executes(context -> {
                    if (context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                        int seconds = (int) LongArgumentType.getLong(context, "seconds");
                        if (seconds < 0) {
                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.negative_max_rewind_save_limit").formatted(Formatting.RED), false);
                            return -1;
                        }
                        RewindEngine.setMaxSaveTime(seconds);
                        context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.max_rewind_save_limit_feedback", RewindEngine.maxSaveTime / 20), false);
                    } else {
                        context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
                    }
                    return 1;

                })));

        dispatcher.register(CommandManager.literal("setRewindMaxEventsPerTickLimit").then(CommandManager
                .argument("count", LongArgumentType.longArg()).executes(context -> {
                    if (context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                        int count = (int) LongArgumentType.getLong(context, "count");
                        if (count < 0) {
                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.max_events_per_tick_negative").formatted(Formatting.RED), false);
                            return -1;
                        }
                        RewindEngine.setMaxEntriesPerKey(count);
                        context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.max_events_per_tick_feedback", RewindEngine.maxEntriesPerKey), false);
                    } else {
                        context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
                    }
                    return 1;

                })));


        dispatcher.register(CommandManager.literal("tempoDebugStats").executes(context -> {

            try {


                if (context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                    long allocatedMemory = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory());
                    long presumableFreeMemory = Runtime.getRuntime().maxMemory() - allocatedMemory;

//
//					player.sendMessage(Text.literal("Free memory, in megabytes: " + (double) (presumableFreeMemory / (1024 * 1024))), false);

                    context.getSource().sendFeedback(() -> Text.literal("Rewind total ticks: " + RewindEngine.size()), false);
                    context.getSource().sendFeedback(() -> Text.literal("Rewind total events count: " + RewindEngine.totalSize()), false);
                    context.getSource().sendFeedback(() -> Text.literal("attributes: " + attributeContainerMap.size() + " / " + attributeInstanceMap.size()), false);
                    context.getSource().sendFeedback(() -> Text.literal("velocity: " + entityVelocityMap.size()), false);

                    context.getSource().sendFeedback(() -> Text.literal("block entity: " + trackedBlockEntities.size()), false);
                    context.getSource().sendFeedback(() -> Text.literal("sound map: " + soundDurationMap.size()), false);
                    context.getSource().sendFeedback(() -> Text.literal("clock map: " + SharedRegionClockManager.clockMap.size()), false);
                    context.getSource().sendFeedback(() -> Text.literal("custom accumulators count: " + SharedRegionClockManager.clockMap.values().stream().mapToInt(clock -> clock.customAccumulators.size()).sum()), false);
                    context.getSource().sendFeedback(() -> Text.literal("average tick duration: " + Math.round(SharedRegionClockManager.averageTickDuration / 1000000.0) + "ms"), false);
                    context.getSource().sendFeedback(() -> Text.literal("Total Disjunction Fields Count: " + TemporalDisjunctionUnit.dimensionRegionsServerMap.size()), false);
                    if (context.getSource().getPlayer() != null) {
                        context.getSource().sendFeedback(() -> Text.literal("current loaded chunk: " + context.getSource().getPlayer().getEntityWorld().getChunkManager().getLoadedChunkCount()), false);


                    }
                    context.getSource().sendFeedback(() -> Text.literal("Total Disjunction Field Indices: " + TemporalDisjunctionUnit.serverIndex.size()), false);
                    context.getSource().sendFeedback(() -> Text.literal("Free memory, in megabytes: " + (double) (presumableFreeMemory / (1024 * 1024))), false);
                    context.getSource().sendFeedback(() -> Text.literal("Max Rewind Save Limit: " + RewindEngine.maxSaveTime + " tick(s)"), false);


                } else {
                    context.getSource().sendFeedback(() -> Text.literal("Not enough permission to execute the command"), false);

                }

            } catch (Exception e) {
                e.printStackTrace();
            }


            return 1;

        }));


        dispatcher.register(CommandManager.literal("tempoStats").executes(context -> {

            try {


                if (context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                    long allocatedMemory = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory());
                    long presumableFreeMemory = Runtime.getRuntime().maxMemory() - allocatedMemory;
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.rewind_total_seconds", RewindEngine.size() / 20.0f), false);
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.rewind_total_events", RewindEngine.totalSize()), false);
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.rewind_average_events", RewindEngine.averageSize()), false);
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.max_time_multiplier", (float) 50_000_000L / MAX_NANOSECONDS_PER_TICK), false);
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.average_tick_ms", Math.round(SharedRegionClockManager.averageTickDuration / 1000000.0)), false);
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.free_ram", (double) (presumableFreeMemory / (1024 * 1024))), false);
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.total_disjunction_fields", TemporalDisjunctionUnit.dimensionRegionsServerMap.values().stream().mapToLong(ConcurrentHashMap::size).sum()), false);
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.max_rewind_save_limit", RewindEngine.maxSaveTime / 20), false);
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.max_rewind_events_per_tick", RewindEngine.maxEntriesPerKey), false);

                } else {
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);

                }

            } catch (Exception e) {
                e.printStackTrace();
            }


            return 1;

        }));

        dispatcher.register(CommandManager.literal("setMaxTimeMultiplierMagnitude").then(CommandManager
                .argument("magnitude", FloatArgumentType.floatArg())
                .executes(context -> {

                    if (context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                        float magnitude = FloatArgumentType.getFloat(context, "magnitude");
                        if (TemporalDisjunctionUnit.updateMaxTimeMultiplierMagnitude(magnitude)) {
                            context.getSource().sendFeedback(() ->
                                    Text.translatable("command.temporaldisjunction.set_max_time_multiplier_success", magnitude), false);
                        } else {
                            context.getSource().sendFeedback(() ->
                                    Text.translatable("command.temporaldisjunction.set_max_time_multiplier_fail").formatted(Formatting.RED), false);
                        }
                    } else {
                        context.getSource().sendFeedback(() ->
                                Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
                    }

                    return 1;
                })));


        dispatcher.register(CommandManager.literal("tempoGenerate").then(CommandManager
                .argument("lowerBounds", Vec3ArgumentType.vec3()).then(
                        CommandManager.argument("upperBounds", Vec3ArgumentType.vec3()).then(
                                CommandManager.argument("timeMultiplier", DoubleArgumentType.doubleArg()).then(
                                        CommandManager.argument("name", MessageArgumentType.message()).executes(context -> {
                                            if (!context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                                                context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
                                            }

                                            Vec3d pos1 = Vec3ArgumentType.getVec3(context, "lowerBounds");
                                            Vec3d pos2 = Vec3ArgumentType.getVec3(context, "upperBounds");
                                            Box box = new Box(pos1, pos2);
                                            if (box.getLengthX() > 512 || box.getLengthZ() > 512) {
                                                context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_size_exceeded").formatted(Formatting.RED), false);
                                                return -1;
                                            }
                                            double timeMultiplier = DoubleArgumentType.getDouble(context, "timeMultiplier");
                                            String name = MessageArgumentType.getMessage(context, "name").getString();
                                            DisjunctionField field = TemporalDisjunctionUnit.encapsulateRegionServer(new Vec3d(pos1.getX(), pos1.getY(), pos1.getZ()), new Vec3d(pos2.getX(), pos2.getY(), pos2.getZ()), (float) timeMultiplier, context.getSource().getWorld().getRegistryKey().getValue().toString(), name);
                                            if (field == null) {
                                                context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_already_exists", name).formatted(Formatting.RED), false);
                                            } else {
                                                context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_generated", name), false);
                                            }
                                            return 1;
                                        })
                                )
                        )
                ))


        );


        dispatcher.register(CommandManager.literal("tempoDelete").then(CommandManager
                .argument("name", MessageArgumentType.message()).executes(context -> {

                    if (!context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                        context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
                    }

                    try {
                        String name = MessageArgumentType.getMessage(context, "name").getString();
                        DisjunctionField field = TemporalDisjunctionUnit.deEncapsulateRegionServer(name);
                        if (field == null) {
                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_not_exist", name).formatted(Formatting.RED), false);
                        } else {
                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_deleted", name), false);
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }

                    return 1;

                })));
        dispatcher.register(CommandManager.literal("tempoDeleteAll").executes(context -> {

            if (!context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
                return -1;
            }
            try {
                int cnt = TemporalDisjunctionUnit.clearServer();
                if (cnt >= 1)
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.fields_deleted_count", cnt), false);
                else
                    context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_fields_deleted").formatted(Formatting.RED), false);
            } catch (Exception e) {
                e.printStackTrace();
            }

            return 1;
        }));


        dispatcher.register(CommandManager.literal("tempoSetCenterPos").then(CommandManager.argument("pos", Vec3ArgumentType.vec3()).then(
                        CommandManager.argument("name", MessageArgumentType.message()).executes(
                                context -> {
                                    if (!context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                                        context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
                                    }
                                    try {
                                        String name = MessageArgumentType.getMessage(context, "name").getString();
                                        boolean ok = TemporalDisjunctionUnit.setRegionCenterPosition(name, Vec3ArgumentType.getVec3(context, "pos"), context.getSource().getWorld().getRegistryKey().getValue().toString());
                                        if (ok) {
                                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.set_center_success", name), false);
                                        } else {
                                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.set_center_fail").formatted(Formatting.RED), false);
                                        }
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                    return 1;
                                }
                        )
                )


        ));

        dispatcher.register(CommandManager.literal("tempoSetBounds").then(CommandManager.argument("lowerCorner", Vec3ArgumentType.vec3()).then(
                        CommandManager.argument("upperCorner", Vec3ArgumentType.vec3()).then(
                                CommandManager.argument("name", MessageArgumentType.message()).executes(context -> {
                                    if (!context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                                        context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
                                    }
                                    try {
                                        Vec3d lowerBounds = Vec3ArgumentType.getVec3(context, "lowerCorner");
                                        Vec3d upperBounds = Vec3ArgumentType.getVec3(context, "upperCorner");
                                        Box box = new Box(lowerBounds, upperBounds);
                                        if (box.getLengthX() > 512 || box.getLengthZ() > 512) {
                                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_size_exceeded").formatted(Formatting.RED), false);
                                            return -1;
                                        }
                                        String name = MessageArgumentType.getMessage(context, "name").getString();
                                        boolean ok = TemporalDisjunctionUnit.setRegionBounds(name, lowerBounds, upperBounds, context.getSource().getWorld().getRegistryKey().getValue().toString());
                                        if (ok) {
                                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.set_bounds_success", name), false);
                                        } else {
                                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.set_bounds_fail").formatted(Formatting.RED), false);
                                        }
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                    return 1;
                                })
                        )
                )


        ));


        dispatcher.register(CommandManager.literal("tempoSetTimeMultiplier").then(CommandManager.argument("timeMultiplier", FloatArgumentType.floatArg()).then(
                        CommandManager.argument("name", MessageArgumentType.message()).executes(
                                context -> {
                                    if (!context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                                        context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
                                    }
                                    try {
                                        String name = MessageArgumentType.getMessage(context, "name").getString();
                                        float timeMultiplier = FloatArgumentType.getFloat(context, "timeMultiplier");

                                        boolean ok = TemporalDisjunctionUnit.setTimeMultiplier(name, timeMultiplier);
                                        if (ok) {
                                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.set_time_multiplier_success", name, timeMultiplier), false);
                                        } else {
                                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.set_time_multiplier_fail").formatted(Formatting.RED), false);
                                        }
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                    return 1;
                                }
                        )
                )


        ));

        dispatcher.register(CommandManager.literal("tempoSetShowBoundingBox").then(CommandManager.argument("show", BoolArgumentType.bool()).then(
                        CommandManager.argument("name", MessageArgumentType.message()).executes(
                                context -> {
                                    if (!context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                                        context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
                                    }
                                    try {
                                        String name = MessageArgumentType.getMessage(context, "name").getString();
                                        boolean show = BoolArgumentType.getBool(context, "show");
                                        boolean ok = TemporalDisjunctionUnit.setRegionShowBoundingBox(name, show);
                                        if (ok) {
                                            context.getSource().sendFeedback(() -> show ? Text.translatable("command.temporaldisjunction.show_bb_success", name) : Text.translatable("command.temporaldisjunction.hide_bb_success", name), false);
                                        } else {
                                            context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.show_bb_fail", name).formatted(Formatting.RED), false);
                                        }
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                    return 1;
                                }
                        )
                )


        ));

        dispatcher.register(CommandManager.literal("tempoFindName").executes(context -> {
            if (!context.getSource().getPermissions().hasPermission(MODERATOR_PERMISSION)) {
                context.getSource().sendFeedback(() -> Text.translatable("command.temporaldisjunction.no_op").formatted(Formatting.RED), false);
            }
            ServerPlayerEntity player = context.getSource().getPlayer();
            if (player == null) {
                return -1;
            }

            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(player.getEntityPos(), player.getEntityWorld().getRegistryKey().getValue().toString());

            if (region != null) {
                player.sendMessage(Text.translatable("command.temporaldisjunction.find_name_in", region.id), false);
            } else {
                player.sendMessage(Text.translatable("command.temporaldisjunction.find_name_none").formatted(Formatting.RED), false);
            }


            return 1;

        }));
    }

}
