package com.infiniteplay.temporaldisjunction;

import com.mojang.serialization.Codec;
import net.minecraft.component.ComponentType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModComponents {

    public static ComponentType<Float> TIME_MULTIPLIER;

    public static ComponentType<String> OFFSET;

    public static ComponentType<String> SIZE;

    public static ComponentType<Boolean> SHOW_BOUNDING_BOX;

    public static ComponentType<Boolean> PREV_SHOW_BOUNDING_BOX;

    public static ComponentType<String> MIRROR;

    public static ComponentType<String> ROTATION;

    public static ComponentType<String> FIELD_ID;

    public static ComponentType<String> PREV_BOUNDS;
    public static ComponentType<Float> PREV_TIME_MULTIPLIER;


    public static void initialize() {
        TIME_MULTIPLIER = Registry.register(
                Registries.DATA_COMPONENT_TYPE,
                Identifier.of("temporaldisjunction", "time_multiplier"),
                ComponentType.<Float>builder().codec(Codec.FLOAT).build()
        );

        OFFSET = Registry.register(
                Registries.DATA_COMPONENT_TYPE,
                Identifier.of("temporaldisjunction", "offset"),
                ComponentType.<String>builder().codec(Codec.STRING).build()
        );

        SIZE = Registry.register(
                Registries.DATA_COMPONENT_TYPE,
                Identifier.of("temporaldisjunction","size"),
                ComponentType.<String>builder().codec(Codec.STRING).build()
        );


        SHOW_BOUNDING_BOX = Registry.register(
                Registries.DATA_COMPONENT_TYPE,
                Identifier.of("temporaldisjunction", "show_bounding_box"),
                ComponentType.<Boolean>builder().codec(Codec.BOOL).build()
        );

        MIRROR = Registry.register(
                Registries.DATA_COMPONENT_TYPE,
                Identifier.of("temporaldisjunction","mirror"),
                ComponentType.<String>builder().codec(Codec.STRING).build()
        );

        ROTATION = Registry.register(
                Registries.DATA_COMPONENT_TYPE,
                Identifier.of("temporaldisjunction","rotation"),
                ComponentType.<String>builder().codec(Codec.STRING).build()
        );

        FIELD_ID = Registry.register(
                Registries.DATA_COMPONENT_TYPE,
                Identifier.of("temporaldisjunction","field_id"),
                ComponentType.<String>builder().codec(Codec.STRING).build()
        );

        PREV_BOUNDS = Registry.register(
                Registries.DATA_COMPONENT_TYPE,
                Identifier.of("temporaldisjunction","prev_bounds"),
                ComponentType.<String>builder().codec(Codec.STRING).build()
        );

        PREV_TIME_MULTIPLIER = Registry.register(
                Registries.DATA_COMPONENT_TYPE,
                Identifier.of("temporaldisjunction","prev_time_multiplier"),
                ComponentType.<Float>builder().codec(Codec.FLOAT).build()
        );


        PREV_SHOW_BOUNDING_BOX = Registry.register(
                Registries.DATA_COMPONENT_TYPE,
                Identifier.of("temporaldisjunction", "prev_show_bounding_box"),
                ComponentType.<Boolean>builder().codec(Codec.BOOL).build()
        );





    }
}
