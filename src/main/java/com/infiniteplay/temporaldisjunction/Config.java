package com.infiniteplay.temporaldisjunction;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Properties;

public class Config {

    static Properties config;

    public static void init(MinecraftServer server) {
        File file = new File(server.getWorldPath(LevelResource.ROOT).toFile(), "temporal_disjunction_config.properties");
        if(!file.exists()) {
            try {
                file.createNewFile();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        config = new Properties();
        try (FileInputStream inputStream = new FileInputStream(file)) {
            config.load(inputStream);
        } catch (IOException e) {
            e.printStackTrace();
        }
        config.putIfAbsent("max-rewind-save-limit","100");
        config.putIfAbsent("max-time-multiplier-magnitude", "5.0");
        config.putIfAbsent("max-rewind-events-per-tick-limit", String.valueOf(Integer.MAX_VALUE));
    }



    public static void save(MinecraftServer server) {
        File file = new File(server.getWorldPath(LevelResource.ROOT).toFile(), "temporal_disjunction_config.properties");
        try (FileWriter writer = new FileWriter(file)) {
            config.store(writer, "comments");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void setMaxRewindSaveLimit(int limit) {
        config.put("max-rewind-save-limit", String.valueOf(limit));
    }

    public static int getMaxRewindSaveLimit() {
        return Integer.parseInt((String) config.get("max-rewind-save-limit"));
    }

    public static void setMaxEventsPerTickLimit(int limit) {
        config.put("max-rewind-events-per-tick-limit", String.valueOf(limit));
    }

    public static int getMaxEventsPerTickLimit() {
        return Integer.parseInt((String) config.get("max-rewind-events-per-tick-limit"));
    }

    public static float getMaxTimeMultiplierMagnitude() {
        return Float.parseFloat((String) config.get("max-time-multiplier-magnitude"));
    }

    public static void setMaxTimeMultiplierMagnitude(float magnitude) {
        config.put("max-time-multiplier-magnitude", String.valueOf(magnitude));
    }
}
