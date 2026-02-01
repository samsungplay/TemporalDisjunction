package com.infiniteplay.temporaldisjunction;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.command.argument.MessageArgumentType;
import net.minecraft.command.argument.TimeArgumentType;
import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import static net.minecraft.server.command.CommandManager.*;

public class FieldTimeCommand {

    private static void snapshotTimeOfDay(DisjunctionField field, ServerWorld world) {
        MemoryBundle memory = new MemoryBundle(MemoryBundle.MemoryType.TIME_SKIP, world.getRegistryKey(), field.timeOfDay, field.id);
        RewindEngine.remember(world.getRegistryKey().getValue().toString(), field.time, memory);
        TemporalDisjunctionMod.LOGGER.info("Captured time skip memory for region " + field.id);
    }

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {

        Permission.Level permission = new Permission.Level(PermissionLevel.fromLevel(2));
        dispatcher.register(
                literal("fieldTime").requires(source -> source.getPermissions().hasPermission(permission))
                        .then(literal("set")
                                .then(literal("day")
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeSet(
                                                        ctx.getSource(),
                                                        1000,
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                                .then(literal("noon")
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeSet(
                                                        ctx.getSource(),
                                                        6000,
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                                .then(literal("night")
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeSet(
                                                        ctx.getSource(),
                                                        13000,
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                                .then(literal("midnight")
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeSet(
                                                        ctx.getSource(),
                                                        18000,
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                                .then(argument("time", TimeArgumentType.time())
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeSet(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "time"),
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                        )
                        .then(literal("add")
                                .then(argument("time", TimeArgumentType.time())
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeAdd(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "time"),
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                        )
                        .then(literal("query")
                                .then(literal("daytime")
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeQuery(
                                                        ctx.getSource(),
                                                        "daytime",
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                                .then(literal("gametime")
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeQuery(
                                                        ctx.getSource(),
                                                        "gametime",
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                                .then(literal("day")
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeQuery(
                                                        ctx.getSource(),
                                                        "day",
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                        )
        );


    }

    private static int getDayTime(DisjunctionField field) {
        return (int) (field.timeOfDay % 24000L);
    }

    private static int executeQuery(ServerCommandSource source, String type, String fieldID) {

        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);

        if (field != null) {
            int time;
            if (type.equals("daytime")) {
                time = getDayTime(field);
            } else if (type.equals("gametime")) {
                time = (int) (field.time % 2147483647L);
            } else if (type.equals("day")) {
                time = (int) (field.timeOfDay / 24000L % 2147483647L);
            } else {
                time = 0;
            }
            source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_time_query", fieldID, time), false);
            return time;
        } else {
            source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_id_missing", fieldID).formatted(Formatting.RED), false);
            return 0;
        }
    }

    public static int executeSet(ServerCommandSource source, int time, String fieldID) {
        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);

        if (field != null) {
            snapshotTimeOfDay(field, source.getWorld());
            field.timeOfDay = time;
            source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_time_set", fieldID, time), false);
            return getDayTime(field);
        } else {
            source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_id_missing", fieldID).formatted(Formatting.RED), false);
            return 0;
        }
    }

    public static int executeAdd(ServerCommandSource source, int time, String fieldID) {

        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);
        if (field != null) {
            snapshotTimeOfDay(field, source.getWorld());
            field.timeOfDay = field.timeOfDay + (long) time;
            int i = getDayTime(field);
            source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_time_set", fieldID, i), false);
            return i;
        } else {
            source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_id_missing").formatted(Formatting.RED), false);
            return 0;
        }
    }

}
