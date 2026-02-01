package com.infiniteplay.temporaldisjunction;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.command.argument.MessageArgumentType;
import net.minecraft.command.argument.TimeArgumentType;
import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.intprovider.IntProvider;

import static net.minecraft.server.command.CommandManager.*;

public class FieldWeatherCommand {
    private static final int DEFAULT_DURATION = -1;

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        Permission.Level permission = new Permission.Level(PermissionLevel.fromLevel(2));
        dispatcher.register(
                literal("fieldWeather").requires(source -> source.getPermissions().hasPermission(permission))
                        .then(literal("clear")
                                .then(argument("name", MessageArgumentType.message())
                                        .executes(ctx -> executeClear(ctx.getSource(), -1, MessageArgumentType.getMessage(ctx, "name").getString()))
                                )
                                .then(argument("duration", TimeArgumentType.time(1))
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeClear(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "duration"),
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                        )
                        .then(literal("rain")
                                .then(argument("name", MessageArgumentType.message())
                                        .executes(ctx -> executeRain(ctx.getSource(), -1, MessageArgumentType.getMessage(ctx, "name").getString()))
                                )
                                .then(argument("duration", TimeArgumentType.time(1))
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeRain(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "duration"),
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                        )
                        .then(literal("thunder")
                                .then(argument("name", MessageArgumentType.message())
                                        .executes(ctx -> executeThunder(ctx.getSource(), -1, MessageArgumentType.getMessage(ctx, "name").getString()))
                                )
                                .then(argument("duration", TimeArgumentType.time(1))
                                        .then(argument("name", MessageArgumentType.message())
                                                .executes(ctx -> executeThunder(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "duration"),
                                                        MessageArgumentType.getMessage(ctx, "name").getString()
                                                ))
                                        )
                                )
                        )
        );
    }

    private static int processDuration(ServerCommandSource source, int duration, IntProvider provider) {
        return duration == -1 ? provider.get(source.getServer().getOverworld().getRandom()) : duration;
    }

    private static int executeClear(ServerCommandSource source, int duration, String fieldID) {
        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);
        if (field == null) {
            source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_id_missing", fieldID).formatted(Formatting.RED), false);
            return 0;
        }

        int actual = processDuration(source, duration, ServerWorld.CLEAR_WEATHER_DURATION_PROVIDER);
        field.clearWeatherTime = actual;
        field.rainTime = 0;
        field.isRaining = false;
        field.isThundering = false;

        source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_weather_set_clear", fieldID), true);
        return actual;
    }

    private static int executeRain(ServerCommandSource source, int duration, String fieldID) {
        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);
        if (field == null) {
            source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_id_missing", fieldID).formatted(Formatting.RED), false);
            return 0;
        }

        int actual = processDuration(source, duration, ServerWorld.RAIN_WEATHER_DURATION_PROVIDER);
        field.clearWeatherTime = 0;
        field.rainTime = actual;
        field.isRaining = true;
        field.isThundering = false;

        source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_weather_set_rain", fieldID), true);
        return actual;
    }

    private static int executeThunder(ServerCommandSource source, int duration, String fieldID) {
        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);
        if (field == null) {
            source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_id_missing", fieldID).formatted(Formatting.RED), false);
            return 0;
        }

        int actual = processDuration(source, duration, ServerWorld.THUNDER_WEATHER_DURATION_PROVIDER);
        field.clearWeatherTime = 0;
        field.rainTime = actual;
        field.isRaining = true;
        field.isThundering = true;

        source.sendFeedback(() -> Text.translatable("command.temporaldisjunction.field_weather_set_thunder",fieldID), true);
        return actual;
    }
}
