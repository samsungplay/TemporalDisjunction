package com.infiniteplay.temporaldisjunction;

import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributeFunction;
import net.minecraft.world.attribute.WorldEnvironmentAttributeAccess;
import net.minecraft.world.attribute.WeatherAttributes;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeAccess;

import java.util.HashSet;
import java.util.Set;
import java.util.function.LongSupplier;

public class FieldLightingProvider {

    public static float getSkyAngle(DisjunctionField region) {
        ServerWorld world = getWorld(region);
        if (world == null) {
            return 0.0f;
        }

        long timeOfDay = world.getDimension().hasFixedTime() ? world.getTimeOfDay() : region.timeOfDay;
        WorldEnvironmentAttributeAccess access = buildEnvironmentAccess(world, timeOfDay, region);
        Number value = (Number) access.getAttributeValue(EnvironmentAttributes.SUN_ANGLE_VISUAL, region.box.getCenter());
        return value.floatValue();
    }

    public static int calcAmbientDarkness(DisjunctionField region) {

        double d = 1.0D - (double)(region.rainGradient * 5.0F) / 16.0D;
        double e = 1.0D - (double)(region.thunderGradient * 5.0F) / 16.0D;
        float skyLightFactor = getSkyLightFactor(region);
        double f = skyLightFactor;
        int ambientDarkness = (int)((1.0D - f * d * e) * 11.0D);

        return ambientDarkness;
    }

    private static float getSkyLightFactor(DisjunctionField region) {
        ServerWorld world = getWorld(region);
        if (world != null) {
            long timeOfDay = world.getDimension().hasFixedTime() ? world.getTimeOfDay() : region.timeOfDay;
            WorldEnvironmentAttributeAccess access = buildEnvironmentAccess(world, timeOfDay, region);
            Number value = (Number) access.getAttributeValue(EnvironmentAttributes.SKY_LIGHT_FACTOR_VISUAL, region.box.getCenter());
            return value.floatValue();
        }
        return 0.0f;
    }

    private static ServerWorld getWorld(DisjunctionField region) {
        if (TemporalDisjunctionMod.instance.serverInstance == null) {
            return null;
        }
        return TemporalDisjunctionMod.instance.serverInstance.getWorld(
                RegistryKey.of(RegistryKeys.WORLD, Identifier.of(region.dimension))
        );
    }



    public static WorldEnvironmentAttributeAccess buildEnvironmentAccess(ServerWorld world, long timeOfDay, DisjunctionField region) {
        LongSupplier timeSupplier = () -> timeOfDay;
        WorldEnvironmentAttributeAccess.Builder builder = WorldEnvironmentAttributeAccess.builder();

        builder.addFromMap(world.getDimension().attributes());
        addBiomeModifiers(builder, world.getRegistryManager().getOrThrow(RegistryKeys.BIOME), world.getBiomeAccess());
        world.getDimension().timelines().forEach(timeline -> builder.addFromTimeline(timeline, timeSupplier));

        if (world.canHaveWeather()) {
            WeatherAttributes.WeatherAccess weatherAccess = region == null
                    ? WeatherAttributes.WeatherAccess.ofWorld(world)
                    : new WeatherAttributes.WeatherAccess() {
                        @Override
                        public float getRainGradient() {
                            return region.getRainGradient(1.0f);
                        }

                        @Override
                        public float getThunderGradient() {
                            return region.getThunderGradient(1.0f);
                        }
                    };
            WeatherAttributes.addWeatherAttributes(builder, weatherAccess);
        }

        return builder.build();
    }

    private static void addBiomeModifiers(
            WorldEnvironmentAttributeAccess.Builder builder,
            RegistryWrapper<Biome> biomeRegistry,
            BiomeAccess biomeAccess
    ) {
        Set<EnvironmentAttribute<?>> attributes = new HashSet<>();
        biomeRegistry.streamEntries().forEach(entry -> attributes.addAll(entry.value().getEnvironmentAttributes().keySet()));
        for (EnvironmentAttribute<?> attribute : attributes) {
            addBiomeModifier(builder, biomeAccess, attribute);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addBiomeModifier(
            WorldEnvironmentAttributeAccess.Builder builder,
            BiomeAccess biomeAccess,
            EnvironmentAttribute attribute
    ) {
        builder.positional(attribute, (value, pos, list) -> {
            if (list != null && attribute.isInterpolated()) {
                return list.interpolate(attribute, value);
            }
            Biome biome = biomeAccess.getBiomeForNoiseGen(pos.x, pos.y, pos.z).value();
            return biome.getEnvironmentAttributes().apply(attribute, value);
        });
    }
}
