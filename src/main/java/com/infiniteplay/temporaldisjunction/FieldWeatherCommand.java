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
import net.minecraft.util.valueproviders.IntProvider;

public class FieldWeatherCommand {
    private static final int DEFAULT_DURATION = -1;

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("fieldWeather").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(ctx -> executeClear(
                                                ctx.getSource(),
                                                DEFAULT_DURATION,
                                                StringArgumentType.getString(ctx, "name")
                                        ))
                                )
                                .then(Commands.argument("duration", TimeArgument.time(1))
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeClear(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "duration"),
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                        )
                        .then(Commands.literal("rain")
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(ctx -> executeRain(
                                                ctx.getSource(),
                                                DEFAULT_DURATION,
                                                StringArgumentType.getString(ctx, "name")
                                        ))
                                )
                                .then(Commands.argument("duration", TimeArgument.time(1))
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeRain(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "duration"),
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                        )
                        .then(Commands.literal("thunder")
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(ctx -> executeThunder(
                                                ctx.getSource(),
                                                DEFAULT_DURATION,
                                                StringArgumentType.getString(ctx, "name")
                                        ))
                                )
                                .then(Commands.argument("duration", TimeArgument.time(1))
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> executeThunder(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "duration"),
                                                        StringArgumentType.getString(ctx, "name")
                                                ))
                                        )
                                )
                        )
        );
    }

    private static int processDuration(CommandSourceStack source, int duration, IntProvider provider) {
        return duration == DEFAULT_DURATION ? provider.sample(source.getServer().overworld().getRandom()) : duration;
    }

    private static int executeClear(CommandSourceStack source, int duration, String fieldID) {
        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);
        if (field == null) {
            source.sendFailure(Component.translatable("command.temporaldisjunction.field_id_missing", fieldID).withStyle(ChatFormatting.RED));
            return 0;
        }

        rememberWeather(source, field);
        int actual = processDuration(source, duration, ServerLevel.RAIN_DELAY);
        field.clearWeatherTime = actual;
        field.rainTime = 0;
        field.thunderTime = 0;
        field.isRaining = false;
        field.isThundering = false;

        source.sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_weather_set_clear", fieldID), true);
        return actual;
    }

    private static int executeRain(CommandSourceStack source, int duration, String fieldID) {
        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);
        if (field == null) {
            source.sendFailure(Component.translatable("command.temporaldisjunction.field_id_missing", fieldID).withStyle(ChatFormatting.RED));
            return 0;
        }

        rememberWeather(source, field);
        int actual = processDuration(source, duration, ServerLevel.RAIN_DURATION);
        field.clearWeatherTime = 0;
        field.rainTime = actual;
        field.thunderTime = actual;
        field.isRaining = true;
        field.isThundering = false;

        source.sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_weather_set_rain", fieldID), true);
        return actual;
    }

    private static int executeThunder(CommandSourceStack source, int duration, String fieldID) {
        DisjunctionField field = TemporalDisjunctionUnit.queryRegionServer(fieldID);
        if (field == null) {
            source.sendFailure(Component.translatable("command.temporaldisjunction.field_id_missing", fieldID).withStyle(ChatFormatting.RED));
            return 0;
        }

        rememberWeather(source, field);
        int actual = processDuration(source, duration, ServerLevel.THUNDER_DURATION);
        field.clearWeatherTime = 0;
        field.rainTime = actual;
        field.thunderTime = actual;
        field.isRaining = true;
        field.isThundering = true;

        source.sendSuccess(() -> Component.translatable("command.temporaldisjunction.field_weather_set_thunder", fieldID), true);
        return actual;
    }

    private static void rememberWeather(CommandSourceStack source, DisjunctionField field) {
        for (ServerLevel level : source.getServer().getAllLevels()) {
            if (level.dimension().identifier().toString().equals(field.dimension)) {
                field.rememberWeather(level);
                return;
            }
        }
    }
}
