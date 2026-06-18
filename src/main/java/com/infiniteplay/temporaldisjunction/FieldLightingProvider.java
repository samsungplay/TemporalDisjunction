package com.infiniteplay.temporaldisjunction;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.attribute.WeatherAttributes;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;

import java.util.stream.Stream;

public class FieldLightingProvider {

    public static float getSkyAngle(DisjunctionField region) {
        ServerLevel world = getWorld(region);
        if (world == null) {
            return 0.0f;
        }

        EnvironmentAttributeSystem attributes = buildEnvironmentAccess(world, region);
        return attributes.getValue(EnvironmentAttributes.SUN_ANGLE, region.box.getCenter());
    }

    public static int calcAmbientDarkness(DisjunctionField region) {
        ServerLevel world = getWorld(region);
        if (world == null) {
            return 15;
        }

        EnvironmentAttributeSystem attributes = buildEnvironmentAccess(world, region);
        float skyLightLevel = attributes.getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL);
        return (int) (15.0F - skyLightLevel);
    }

    public static EnvironmentAttributeSystem buildEnvironmentAccess(ServerLevel world, DisjunctionField region) {
        EnvironmentAttributeSystem.Builder builder = EnvironmentAttributeSystem.builder();

        builder.addConstantLayer(world.dimensionType().attributes());
        addBiomeModifiers(builder, world.registryAccess().lookupOrThrow(Registries.BIOME), world.getBiomeManager());

        ClockManager clockManager = createRegionClockManager(world, region);
        world.dimensionType().timelines().forEach(timeline -> builder.addTimelineLayer(timeline, clockManager));

        if (world.canHaveWeather()) {
            WeatherAttributes.addBuiltinLayers(builder, new WeatherAttributes.WeatherAccess() {
                @Override
                public float rainLevel() {
                    return region == null ? world.getRainLevel(1.0F) : region.getRainGradient(1.0F);
                }

                @Override
                public float thunderLevel() {
                    return region == null ? world.getThunderLevel(1.0F) : region.getThunderGradient(1.0F);
                }
            });
        }

        return builder.build();
    }

    private static ClockManager createRegionClockManager(ServerLevel world, DisjunctionField region) {
        ClockManager delegate = world.clockManager();
        if (region == null || world.dimensionType().hasFixedTime()) {
            return delegate;
        }

        return new ClockManager() {
            @Override
            public long getTotalTicks(Holder<WorldClock> clock) {
                return world.dimensionType().defaultClock()
                        .filter(defaultClock -> defaultClock.is(clock))
                        .map(defaultClock -> region.timeOfDay)
                        .orElseGet(() -> delegate.getTotalTicks(clock));
            }
        };
    }

    private static ServerLevel getWorld(DisjunctionField region) {
        if (TemporalDisjunctionMod.instance.serverInstance == null) {
            return null;
        }

        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, Identifier.parse(region.dimension));
        return TemporalDisjunctionMod.instance.serverInstance.getLevel(dimension);
    }

    private static void addBiomeModifiers(
            EnvironmentAttributeSystem.Builder builder,
            HolderLookup<Biome> biomeRegistry,
            BiomeManager biomeManager
    ) {
        Stream<EnvironmentAttribute<?>> attributes = biomeRegistry.listElements()
                .flatMap(entry -> entry.value().getAttributes().keySet().stream())
                .distinct();
        attributes.forEach(attribute -> addBiomeModifier(builder, biomeManager, attribute));
    }

    private static <Value> void addBiomeModifier(
            EnvironmentAttributeSystem.Builder builder,
            BiomeManager biomeManager,
            EnvironmentAttribute<Value> attribute
    ) {
        builder.addPositionalLayer(attribute, (value, pos, interpolator) -> {
            if (interpolator != null && attribute.isSpatiallyInterpolated()) {
                return interpolator.applyAttributeLayer(attribute, value);
            }

            Biome biome = biomeManager.getNoiseBiomeAtPosition(pos.x, pos.y, pos.z).value();
            return biome.getAttributes().applyModifier(attribute, value);
        });
    }
}
