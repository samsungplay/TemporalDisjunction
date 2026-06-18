package com.infiniteplay.temporaldisjunction;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.Identifier;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public class SoundRewindManager {

    public static boolean isPreloadingSounds = false;

    public static Optional<Path> getOggAssetPath(String namespace, String soundPath) {
        Path assets = FabricLoader.getInstance().getGameDir().resolve("assets");
        Path indexJson = assets.resolve("indexes")
                .resolve("26.json");


        try (JsonReader reader = new JsonReader(Files.newBufferedReader(indexJson))) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonObject objects = root.getAsJsonObject("objects");
            String logical = namespace + "/sounds/" + soundPath + ".ogg";

            if (objects.has(logical)) {
                String hash = objects.getAsJsonObject(logical).get("hash").getAsString();
                return Optional.of(assets.resolve("objects")
                        .resolve(hash.substring(0, 2))
                        .resolve(hash));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        return Optional.empty();
    }

    public static void rewindAllSounds(Minecraft client,
                                       Runnable onRewindStart,
                                       Consumer<Float> onRewindProgress, Runnable onRewindComplete) {
        isPreloadingSounds = true;
        ReverseSoundCache.prepareAll(
                client,
                onRewindStart,
                onRewindProgress,
                () -> {
                    isPreloadingSounds = false;
                    onRewindComplete.run();
                }
        );
    }
}
