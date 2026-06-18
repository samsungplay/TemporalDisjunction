package com.infiniteplay.temporaldisjunction;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

public class ModComponents {

    public static DataComponentType<Float> TIME_MULTIPLIER;

    public static DataComponentType<String> OFFSET;

    public static DataComponentType<String> SIZE;

    public static DataComponentType<Boolean> SHOW_BOUNDING_BOX;

    public static DataComponentType<Boolean> PREV_SHOW_BOUNDING_BOX;

    public static DataComponentType<String> MIRROR;

    public static DataComponentType<String> ROTATION;

    public static DataComponentType<String> FIELD_ID;

    public static DataComponentType<String> PREV_BOUNDS;
    public static DataComponentType<Float> PREV_TIME_MULTIPLIER;




    public static void initialize() {
        TIME_MULTIPLIER = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath("temporaldisjunction", "time_multiplier"),
                DataComponentType.<Float>builder().persistent(Codec.FLOAT).build()
        );

        OFFSET = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath("temporaldisjunction", "offset"),
                DataComponentType.<String>builder().persistent(Codec.STRING).build()
        );

        SIZE = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath("temporaldisjunction", "size"),
                DataComponentType.<String>builder().persistent(Codec.STRING).build()
        );


        SHOW_BOUNDING_BOX = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath("temporaldisjunction", "show_bounding_box"),
                DataComponentType.<Boolean>builder().persistent(Codec.BOOL).build()
        );

        MIRROR = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath("temporaldisjunction", "mirror"),
                DataComponentType.<String>builder().persistent(Codec.STRING).build()
        );

        ROTATION = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath("temporaldisjunction", "rotation"),
                DataComponentType.<String>builder().persistent(Codec.STRING).build()
        );

        FIELD_ID = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath("temporaldisjunction", "field_id"),
                DataComponentType.<String>builder().persistent(Codec.STRING).build()
        );

        PREV_BOUNDS = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath("temporaldisjunction", "prev_bounds"),
                DataComponentType.<String>builder().persistent(Codec.STRING).build()
        );

        PREV_TIME_MULTIPLIER = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath("temporaldisjunction", "prev_time_multiplier"),
                DataComponentType.<Float>builder().persistent(Codec.FLOAT).build()
        );


        PREV_SHOW_BOUNDING_BOX = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath("temporaldisjunction", "prev_show_bounding_box"),
                DataComponentType.<Boolean>builder().persistent(Codec.BOOL).build()
        );





    }
}
