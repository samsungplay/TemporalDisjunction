package com.infiniteplay.temporaldisjunction;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.TimeArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

public class FieldTimeCommand {

    private static void snapshotTimeOfDay(CommandSourceStack source, DisjunctionField field) {
        for (ServerLevel level : source.getServer().getAllLevels()) {
            if (!level.dimension().identifier().toString().equals(field.dimension)) {
                continue;
            }

            MemoryBundle memory = new MemoryBundle(
                    MemoryBundle.MemoryType.TIME_SKIP,
                    level.dimension(),
                    field.timeOfDay,
                    field.id
            );
            RewindEngine.remember(field.dimension, field.time, memory);
            TemporalDisjunctionMod.LOGGER.info("Captured time skip memory for region " + field.id);
            return;
        }
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("fieldTime").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("set")
                                .then(Commands.literal("day")
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeSet(
                                                        ctx.getSource(),
                                                        1000,
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                                .then(Commands.literal("noon")
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeSet(
                                                        ctx.getSource(),
                                                        6000,
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                                .then(Commands.literal("night")
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeSet(
                                                        ctx.getSource(),
                                                        13000,
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                                .then(Commands.literal("midnight")
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeSet(
                                                        ctx.getSource(),
                                                        18000,
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                                .then(Commands.argument("time", TimeArgument.time())
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeSet(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "time"),
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                        )
                        .then(Commands.literal("add")
                                .then(Commands.argument("time", TimeArgument.time())
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeAdd(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "time"),
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                        )
                        .then(Commands.literal("query")
                                .then(Commands.literal("daytime")
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeQuery(
                                                        ctx.getSource(),
                                                        "daytime",
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                                .then(Commands.literal("gametime")
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeQuery(
                                                        ctx.getSource(),
                                                        "gametime",
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                                .then(Commands.literal("day")
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeQuery(
                                                        ctx.getSource(),
                                                        "day",
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                        )
        );
    }

    private static int getDayTime(DisjunctionField field) {
        return (int) Math.floorMod(field.timeOfDay, 24000L);
    }

    private static int executeQuery(CommandSourceStack source, String type, String fieldID) {
        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);

        if (field != null) {
            int time;
            if (type.equals("daytime")) {
                time = getDayTime(field);
            } else if (type.equals("gametime")) {
                time = (int) Math.floorMod(field.time, 2_147_483_647L);
            } else if (type.equals("day")) {
                time = (int) Math.floorMod(field.timeOfDay / 24000L, 2_147_483_647L);
            } else {
                time = 0;
            }
            source.sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_time_query", fieldID, time), false);
            return time;
        }

        source.sendFailure(Component.translatable("command.temporaldisjunction.field_id_missing", fieldID).withStyle(ChatFormatting.RED));
        return 0;
    }

    public static int executeSet(CommandSourceStack source, int time, String fieldID) {
        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);

        if (field != null) {
            snapshotTimeOfDay(source, field);
            field.timeOfDay = time;
            source.sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_time_set", fieldID, time), false);
            return getDayTime(field);
        }

        source.sendFailure(Component.translatable("command.temporaldisjunction.field_id_missing", fieldID).withStyle(ChatFormatting.RED));
        return 0;
    }

    public static int executeAdd(CommandSourceStack source, int time, String fieldID) {
        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);
        if (field != null) {
            snapshotTimeOfDay(source, field);
            field.timeOfDay = field.timeOfDay + time;
            int dayTime = getDayTime(field);
            source.sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_time_set", fieldID, dayTime), false);
            return dayTime;
        }

        source.sendFailure(Component.translatable("command.temporaldisjunction.field_id_missing", fieldID).withStyle(ChatFormatting.RED));
        return 0;
    }
}
