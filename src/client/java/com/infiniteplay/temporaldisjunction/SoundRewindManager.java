package com.infiniteplay.temporaldisjunction;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.registry.Registries;
import net.minecraft.resource.Resource;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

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

    public static void rewindAllSounds(MinecraftClient client,
                                       Runnable onRewindStart,
                                       Consumer<Float> onRewindProgress, Runnable onRewindComplete) {


        if (isPreloadingSounds) {
            throw new IllegalStateException("Sounds are already preloading.");
        }
        isPreloadingSounds = true;
        File rewindDirectory = new File("rewindSounds");

        if (!rewindDirectory.exists())
            rewindDirectory.mkdir();

        AtomicInteger preloadedCount = new AtomicInteger();

        long totalCount = Registries.SOUND_EVENT.stream().count();


        new Thread(() -> {


//            ResourceManager rm = MinecraftClient.getInstance().getResourceManager();
//            for (String ns : rm.getAllNamespaces()) {
//                Identifier defId = Identifier.of(ns, "sounds.json");
//                Optional<Resource> resource = rm.getResource(defId);
//                if (resource.isEmpty()) continue;
//                Resource r = resource.get();
//                JsonObject root = null;
//                try {
//                    root = JsonParser.parseReader(new InputStreamReader(r.getInputStream())).getAsJsonObject();
//                } catch (IOException e) {
//                    throw new RuntimeException(e);
//                }
//                for (String key : root.keySet()) {
//                        JsonObject def = root.getAsJsonObject(key);
//                        JsonArray sounds = def.getAsJsonArray("sounds");
//                        for (JsonElement el : sounds) {
//                            String name = el.isJsonPrimitive() ? el.getAsString() : el.getAsJsonObject().get("name").getAsString();
//                            String namespace;
//                            String path;
//                            if (name.contains(":")) {
//                                String[] parts = name.split(":", 2);
//                                namespace = parts[0];
//                                path = parts[1];
//                            } else {
//                                namespace = ns;
//                                path = name;
//                            }
//
//                            getOggAssetPath(namespace, path).ifPresent(filePath ->
//                                    System.out.printf("%s:%s → %s%n", namespace, path, filePath)
//                            );
//                        }
//                    }
//
//            }


            Registries.SOUND_EVENT.getEntrySet().forEach((entry) -> {
                SoundEvent soundEvent = entry.getValue();
                Identifier id1 = soundEvent.id();
                String id = id1.toString().replace("/", "_").replace(":", "_");

                TemporalDisjunctionMod.LOGGER.info("Loading rewind sounds from path: " + "rewindSounds" + File.separator + id + "_rewind.ogg");



                WeightedSoundSet weightedSoundSet = client.getSoundManager().get(id1);
                if (weightedSoundSet != null) {
                    Sound sound = weightedSoundSet.getSound(SoundInstance.createRandom());
                    onRewindStart.run();

                    try {
                        if (!new File("rewindSounds" + File.separator + id + "_rewind.ogg").exists()) {
                            TemporalDisjunctionMod.LOGGER.info("now preloading: " + id);
                            Optional<Resource> resource = client.getResourceManager().getResource(sound.getLocation());
                            if (resource.isPresent()) {


                                Resource resource1 = resource.get();
                                IOUtil.rewindOggFile(resource1.getInputStream(), "rewindSounds" + File.separator + id);
                                TemporalDisjunctionMod.LOGGER.info("progress: " + (((float) preloadedCount.get() / (float) totalCount) * 100.0f) + " %");
                                float soundPreloadingProgress = (((float) preloadedCount.get() / (float) totalCount) * 100.0f);
                                onRewindProgress.accept(soundPreloadingProgress);
                                preloadedCount.addAndGet(1);
                            }
                        } else {

                            TemporalDisjunctionMod.LOGGER.info("progress: " + (((float) preloadedCount.get() / (float) totalCount) * 100.0f) + " %");
                            float soundPreloadingProgress = (((float) preloadedCount.get() / (float) totalCount) * 100.0f);
                            onRewindProgress.accept(soundPreloadingProgress);
                            preloadedCount.addAndGet(1);
                        }
                    } catch (IOException e) {
                        e.printStackTrace();
                    }


                }


//

            });

            onRewindComplete.run();

            isPreloadingSounds = false;
        }).start();
    }
}
